package uz.plugin.video_player.fullscreen

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.WindowManager
import android.widget.RelativeLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import uz.plugin.video_player.R
import uz.plugin.video_player.bottomsheet.PlayerBottomSheets
import uz.plugin.video_player.databinding.ActivityPlayerBinding
import uz.plugin.video_player.databinding.CustomPlaybackViewBinding
import uz.plugin.video_player.models.PlaybackState
import uz.plugin.video_player.models.PlayerConfiguration
import uz.plugin.video_player.models.QualityOption
import uz.plugin.video_player.player.PlaybackRecoveryManager
import uz.plugin.video_player.player.PlayerController
import uz.plugin.video_player.player.PlayerControllerDelegate
import uz.plugin.video_player.player.PlayerControlsCoordinator
import uz.plugin.video_player.player.PlayerGestureHandler
import uz.plugin.video_player.playerActivityFinish
import uz.plugin.video_player.playerActivitySessionLost
import uz.plugin.video_player.subtitles.SubtitleController
import uz.plugin.video_player.utils.applyBlackSystemBars
import uz.plugin.video_player.utils.setImmersive
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Full-screen player screen. Owns the Android lifecycle, PiP, orientation and the
 * playback result; everything else lives in focused components:
 * - PlayerController           ExoPlayer lifecycle + playback commands (player/)
 * - PlayerControlsCoordinator  controls state: play icon, spinner, title, resize (player/)
 * - PlayerGestureHandler       taps, double-tap seek, brightness/volume swipe, pinch (player/)
 * - PlaybackRecoveryManager    network-restore and foreground recovery (player/)
 * - SubtitleController         sidecar subtitle selection + size (subtitles/)
 * - PlayerBottomSheets         settings, quality, speed, subtitle pickers (bottomsheet/)
 * - PictureInPictureHandler    entering PiP, PiP view state, PiP-closed detection (fullscreen/)
 */
@UnstableApi
class VideoPlayerActivity : AppCompatActivity(), PlayerControllerDelegate {

    companion object {
        private const val TAG = "VideoPlayer"
        private const val SEEK_INCREMENT_MS = 10000L
        private const val ORIENTATION_RESTORE_DELAY_MS = 3000L
        private const val STATE_POSITION_SECONDS = "position_seconds"

        @Volatile
        private var currentInstance: WeakReference<VideoPlayerActivity>? = null

        @Volatile
        private var closeOnCreate = false

        /** A close() arrived after the launch but before onCreate: that onCreate finishes as cancelled. */
        fun requestCloseOnCreate() { closeOnCreate = true }

        fun clearCloseOnCreate() { closeOnCreate = false }

        /**
         * Programmatically close the active VideoPlayerActivity (called from plugin's close()). Returns whether a
         * player was open, i.e. whether its result is still to come.
         */
        fun closeCurrentIfActive(): Boolean {
            val activity = currentInstance?.get()
            currentInstance = null
            if (activity == null) return false
            if (!activity.isFinishing) {
                activity.finishWithResult()
            }
            return true
        }
    }

    private lateinit var playerConfiguration: PlayerConfiguration
    private lateinit var binding: ActivityPlayerBinding
    private lateinit var playerView: PlayerView
    private lateinit var views: PlayerViews
    private lateinit var playerController: PlayerController

    private lateinit var controls: PlayerControlsCoordinator
    private lateinit var gestureHandler: PlayerGestureHandler
    private lateinit var recoveryManager: PlaybackRecoveryManager
    private lateinit var subtitles: SubtitleController
    private lateinit var bottomSheets: PlayerBottomSheets
    private lateinit var pip: PictureInPictureHandler

    private val mainHandler = Handler(Looper.getMainLooper())
    private var orientationRestoreRunnable: Runnable? = null

    // Startup guard: playback starts once both the window and the surface are ready.
    private val isSurfaceReady = AtomicBoolean(false)
    private val isWindowReady = AtomicBoolean(false)
    private val isStarted = AtomicBoolean(false)

    private var playbackState: PlaybackState = PlaybackState.PLAYING
    private var shouldResumeOnForeground = false
    private var hasPlaybackEnded = false
    private var pendingErrorToastMessage: String? = null
    private var startPositionSeconds = 0L

    private val controllerOrNull: PlayerController?
        get() = if (::playerController.isInitialized) playerController else null

    // MARK: - Lifecycle

    @SuppressLint("AppCompatMethod")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (closeOnCreate) {
            closeOnCreate = false
            setResult(RESULT_CANCELED)
            finish()
            return
        }
        currentInstance = WeakReference(this)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = finishWithResult()
        })
        playerConfiguration = try {
            intent.readPlayerConfiguration()
        } catch (_: Exception) {
            finish()
            return
        } ?: run {
            // The key headers lived in the process that died; playing without them would fail the key fetch.
            setResult(playerActivitySessionLost)
            finish()
            return
        }
        startPositionSeconds = savedInstanceState?.getLong(STATE_POSITION_SECONDS) ?: playerConfiguration.lastPosition
        // Critical MTK EglMakeCurrent Crash Fix:
        // FLAG_SECURE and Window properties MUST be set BEFORE setContentView.
        // Doing it after introduces a race condition on SurfaceView's EGL context creation.
        if (!playerConfiguration.isScreenshotEnabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        window.applyBlackSystemBars()

        binding = ActivityPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        actionBar?.hide()
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(
                left = systemBars.left,
                top = systemBars.top,
                right = systemBars.right,
                bottom = systemBars.bottom,
            )
            WindowInsetsCompat.CONSUMED
        }

        playerView = binding.exoPlayerView
        views = bindPlayerViews()
        setUpComponents()
        bindControlActions()
        applyOrientation(resources.configuration)

        // 1. Window render pipeline ready
        window.decorView.post {
            isWindowReady.set(true)
            tryStartPlayback()
        }
        // 2. Surface ready
        playerView.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                isSurfaceReady.set(true)
                tryStartPlayback()
            }

            override fun onViewDetachedFromWindow(v: View) {}
        })
    }

    /** A recreated activity (font size, display change, process death) continues from here, not from the launch position. */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val seconds = controllerOrNull?.getPlayer()?.let { it.currentPosition / 1000 } ?: startPositionSeconds
        outState.putLong(STATE_POSITION_SECONDS, seconds)
    }

    override fun onPause() {
        super.onPause()
        if (!isInPictureInPictureMode) {
            cancelPendingRunnables()
        }
        val controller = controllerOrNull ?: return
        shouldResumeOnForeground = controller.shouldResumeOnHostResume()
        controller.pauseForTransientLoss()
        if (isInPictureInPictureMode) {
            if (shouldResumeOnForeground) {
                controller.resumeAfterTransientLoss()
            }
            bottomSheets.dismissAll()
        }
    }

    override fun onResume() {
        super.onResume()
        resumePlaybackIfNeeded()
        gestureHandler.syncBrightnessWithSystem()
    }

    override fun onRestart() {
        super.onRestart()
        resumePlaybackIfNeeded()
    }

    override fun onStop() {
        super.onStop()
        val controller = controllerOrNull ?: return
        if (isInPictureInPictureMode) {
            // In PiP mode, keep player alive but pause if not playing
            if (!controller.isPlaying()) controller.pause()
        } else if (controller.isPlaying()) {
            // Don't release on stop (orientation/fullscreen changes, backgrounding); onDestroy
            // releases. Preserve play intent so foreground return and network recovery resume.
            controller.pauseForTransientLoss()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (currentInstance?.get() === this) {
            currentInstance = null
        }
        if (isFinishing) intent.releaseKeyHeadersSession()
        // Finished in onCreate (bad configuration) before anything was set up.
        if (!::bottomSheets.isInitialized) return

        cancelPendingRunnables()
        try {
            // REDMI 10A/MTK FIX: Detach player from view and hide it BEFORE release
            playerView.player = null
            playerView.visibility = View.GONE
            controllerOrNull?.release()
        } catch (_: IllegalArgumentException) {
            // Ignore cleanup exceptions during shutdown races
        } finally {
            mainHandler.removeCallbacksAndMessages(null)
            recoveryManager.stop()
            bottomSheets.dismissAll()
        }
    }

    // MARK: - Setup

    private fun bindPlayerViews(): PlayerViews {
        // The controller layout is inflated by Media3 inside the PlayerView.
        val controller = CustomPlaybackViewBinding.bind(
            playerView.findViewById<RelativeLayout>(R.id.custom_playback)
        )
        return PlayerViews(
            close = controller.videoClose,
            pip = controller.videoPip,
            share = controller.ivShareMovie,
            more = controller.videoMore,
            title = controller.videoTitle,
            title1 = controller.videoTitle1,
            rewind = controller.videoRewind,
            forward = controller.videoForward,
            playPause = controller.videoPlayPause,
            progressBar = controller.videoProgressBar,
            zoom = controller.zoom,
            orientation = controller.orientation,
            customPlayback = controller.customPlayback,
            layoutBrightness = binding.layoutBrightness,
            brightnessSeekbar = binding.brightnessSeek,
            layoutVolume = binding.layoutVolume,
            volumeSeekBar = binding.volumeSeek,
        )
    }

    private fun setUpComponents() {
        controls = PlayerControlsCoordinator(playerView, views, playerConfiguration.title)

        val audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        gestureHandler = PlayerGestureHandler(this, playerView, views, audioManager) { forward ->
            if (forward) controllerOrNull?.seekForward(SEEK_INCREMENT_MS)
            else controllerOrNull?.seekBackward(SEEK_INCREMENT_MS)
        }
        gestureHandler.attach()

        recoveryManager = PlaybackRecoveryManager(this, { controllerOrNull }) {
            lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) || isInPictureInPictureMode
        }
        recoveryManager.start()

        subtitles = SubtitleController(this, playerView, playerConfiguration) { controllerOrNull }
        bottomSheets = PlayerBottomSheets(this, playerConfiguration, subtitles) { controllerOrNull }
        pip = PictureInPictureHandler(this, playerView, mainHandler) { finishWithResult() }
    }

    private fun bindControlActions() {
        val canShare = !playerConfiguration.playVideoFromAsset && playerConfiguration.movieShareLink.isNotBlank()
        views.share.visibility = if (canShare) View.VISIBLE else View.GONE
        views.close.setOnClickListener { finishWithResult() }
        views.share.setOnClickListener { shareMovieLink() }
        views.pip.setOnClickListener { pip.enterFromButton() }
        views.more.setOnClickListener { bottomSheets.showSettings() }
        views.rewind.setOnClickListener { controllerOrNull?.seekBackward(SEEK_INCREMENT_MS) }
        views.forward.setOnClickListener { controllerOrNull?.seekForward(SEEK_INCREMENT_MS) }
        views.playPause.setOnClickListener { togglePlayback() }
        views.zoom.setOnClickListener { controls.cycleResizeMode() }
        views.orientation.setOnClickListener { toggleOrientation() }
    }

    private fun tryStartPlayback() {
        if (isWindowReady.get() && isSurfaceReady.get() && isStarted.compareAndSet(false, true)) {
            startPlaybackSafely()
        }
    }

    private fun startPlaybackSafely() {
        try {
            val sourceUrl = if (playerConfiguration.playVideoFromAsset) {
                playerConfiguration.assetPath
            } else {
                playerConfiguration.videoUrl
            }
            playerController = PlayerController(this, this)
            playerController.initialize(
                sourceUrl,
                startPositionSeconds,
                playerConfiguration.subtitles,
                playerConfiguration.keyRequestHeaders.orEmpty(),
            )
            playerController.attachToView(playerView)
            subtitles.restore()
        } catch (error: Exception) {
            onStartFailed(error)
        } catch (error: OutOfMemoryError) {
            onStartFailed(error)
        }
    }

    private fun onStartFailed(error: Throwable) {
        Log.e(TAG, "Failed to start playback: ${error.javaClass.simpleName}")
        pendingErrorToastMessage = getString(R.string.video_player_error_retry)
        onPlaybackStateChanged(PlaybackState.ERROR)
    }

    // MARK: - Actions

    private fun togglePlayback() {
        val controller = controllerOrNull ?: return
        when {
            hasPlaybackEnded -> {
                hasPlaybackEnded = false
                controller.seekTo(0)
                controller.play()
            }
            playbackState == PlaybackState.ERROR -> controller.retryPlayback(shouldResumePlayback = true)
            controller.isPlaying() -> controller.pause()
            else -> controller.play()
        }
    }

    /** Force the other orientation, then hand control back to the sensor after a delay. */
    private fun toggleOrientation() {
        requestedOrientation = if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        orientationRestoreRunnable?.let { mainHandler.removeCallbacks(it) }
        orientationRestoreRunnable = Runnable {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR
        }.also { mainHandler.postDelayed(it, ORIENTATION_RESTORE_DELAY_MS) }
    }

    private fun shareMovieLink() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/html"
            putExtra(Intent.EXTRA_TEXT, playerConfiguration.movieShareLink)
        }
        // NO_USER_ACTION: the chooser must not count as leaving the app (onUserLeaveHint would enter PiP).
        startActivity(Intent.createChooser(intent, "Share using...").addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION))
    }

    /** Report position/duration in seconds to the plugin and close. */
    private fun finishWithResult() {
        val controller = controllerOrNull
        val result = Intent().apply {
            putExtra("position", (controller?.getCurrentPosition() ?: 0L) / 1000)
            putExtra("duration", (controller?.getDuration() ?: 0L) / 1000)
        }
        controller?.getPlayer()?.stop()
        setResult(playerActivityFinish, result)
        finish()
    }

    private fun resumePlaybackIfNeeded() {
        if (controllerOrNull == null || !shouldResumeOnForeground || isInPictureInPictureMode) return
        recoveryManager.resumeAfterForeground()
    }

    private fun cancelPendingRunnables() {
        gestureHandler.cancelPendingTaps()
        orientationRestoreRunnable?.let { mainHandler.removeCallbacks(it) }
        if (::pip.isInitialized) pip.cancelPending()
        orientationRestoreRunnable = null
    }

    // MARK: - Picture-in-Picture

    override fun onUserLeaveHint() {
        if (::pip.isInitialized) pip.onUserLeaveHint(isPlaying = controllerOrNull?.isPlaying() == true)
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pip.onModeChanged(isInPictureInPictureMode)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyOrientation(newConfig)
        bottomSheets.onOrientationChanged()
    }

    private fun applyOrientation(configuration: Configuration) {
        window.setImmersive(configuration.orientation == Configuration.ORIENTATION_LANDSCAPE, binding.root)
        controls.applyOrientation(configuration.orientation)
    }

    // MARK: - PlayerControllerDelegate

    override fun onPlayerReady() {
        playerView.showController()
    }

    override fun onPlaybackStateChanged(state: PlaybackState) {
        // ExoPlayer goes idle right after an error; keep ERROR so the play button retries.
        if (state == PlaybackState.IDLE && playbackState == PlaybackState.ERROR) return
        playbackState = state
        when (state) {
            PlaybackState.BUFFERING, PlaybackState.PLAYING, PlaybackState.PAUSED -> {
                hasPlaybackEnded = false
                pendingErrorToastMessage = null
                if (state == PlaybackState.BUFFERING) controls.showBuffering() else controls.showReady()
            }

            PlaybackState.ERROR -> {
                hasPlaybackEnded = false
                controls.showError()
                val message = pendingErrorToastMessage ?: getString(R.string.video_player_error_retry)
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                pendingErrorToastMessage = null
            }

            PlaybackState.IDLE -> Unit
        }
    }

    override fun onPlayerError(error: PlaybackException) {
        pendingErrorToastMessage = playbackErrorMessage(error, recoveryManager.hasConnection())
        Log.e(TAG, "Playback error: ${error.errorCodeName}")
    }

    override fun onTracksChanged(qualities: List<QualityOption>) {
        bottomSheets.availableQualities = listOf(QualityOption(playerConfiguration.autoText, -1, -1, -1, -1, -1)) + qualities
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) {
            playbackState = PlaybackState.PLAYING
            controls.setPlayIcon(isPlaying = true)
        } else if (!hasPlaybackEnded && playbackState != PlaybackState.ERROR) {
            playbackState = PlaybackState.PAUSED
            controls.setPlayIcon(isPlaying = false)
        }
    }

    override fun onPlaybackEnded() {
        hasPlaybackEnded = true
        // Seeking to the end goes from buffering straight to ended, without a ready state.
        controls.showReady()
        controls.setPlayIcon(isPlaying = false)
        playerView.showController()
    }
}
