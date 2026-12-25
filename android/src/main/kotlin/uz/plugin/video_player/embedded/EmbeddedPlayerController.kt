package uz.plugin.video_player.embedded

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import uz.plugin.video_player.player.createRenderersFactory
import uz.plugin.video_player.player.hlsMediaSourceFactory
import uz.plugin.video_player.player.movieAudioAttributes
import uz.plugin.video_player.utils.UrlPolicy

/**
 * Embedded (inline) player: owns the ExoPlayer, its view and position polling.
 * Knows nothing about Flutter — events go to [Listener], and [VideoPlayerView]
 * maps them onto the per-view method channel. All time values are seconds.
 */
@SuppressLint("UnsafeOptInUsageError")
class EmbeddedPlayerController(context: Context, private val listener: Listener) : Player.Listener {

    interface Listener {
        /** One of "idle", "buffering", "ready", "ended", "playing", "paused", "error". */
        fun onStatus(status: String)
        fun onPosition(seconds: Double)
        fun onDurationReady(seconds: Double)
        fun onFinished()
    }

    private companion object {
        const val POSITION_INTERVAL_MS = 1000L

        /**
         * Flutter detaches the surface on the main thread before it disposes the view, and Media3 then waits up
         * to 2 s for the playback thread. That thread can hang inside the system audio service, so the wait is
         * capped: leaving a screen must not freeze the UI. A late playback thread finishes the detach by itself.
         */
        const val DETACH_SURFACE_TIMEOUT_MS = 500L
    }

    private val player = ExoPlayer.Builder(context, createRenderersFactory(context))
        .setAudioAttributes(movieAudioAttributes(), true)
        .setHandleAudioBecomingNoisy(true)
        .setDetachSurfaceTimeoutMs(DETACH_SURFACE_TIMEOUT_MS)
        .build()
    private val playerView = PlayerView(context).apply {
        layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        player = this@EmbeddedPlayerController.player
        useController = false
        keepScreenOn = false
    }
    private val container = FrameLayout(context).apply {
        layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        addView(playerView)
    }
    private val handler = Handler(Looper.getMainLooper())
    private var isReleased = false

    // Platform views can be resized without the PlayerView re-measuring; nudge it.
    private val layoutListener = View.OnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
        val resized = right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop
        // Posted: a layout requested during a layout pass is dropped.
        if (resized && !isReleased) handler.post(playerView::requestLayout)
    }

    private val positionTicker = object : Runnable {
        override fun run() {
            if (isReleased) return
            reportPosition()
            handler.postDelayed(this, POSITION_INTERVAL_MS)
        }
    }

    val view: View get() = container

    init {
        player.addListener(this)
        container.addOnLayoutChangeListener(layoutListener)
    }

    // MARK: - Loading

    /** HTTPS URL only (throws otherwise). HLS (".m3u8" in the URL path) sends [keyHeaders] with AES-128 key requests. */
    fun loadUrl(url: String, keyHeaders: Map<String, String>, resizeMode: Int) {
        UrlPolicy.requireHttps(url)
        val isHls = UrlPolicy.isHls(url)
        val mediaSource = if (isHls) {
            hlsMediaSourceFactory(DefaultDataSource.Factory(container.context), keyHeaders)
                .createMediaSource(MediaItem.fromUri(url.toUri()))
        } else {
            progressiveSource(url.toUri())
        }
        load(mediaSource, resizeMode)
    }

    /** Flutter asset path, e.g. "assets/video.mp4". */
    fun loadAsset(path: String, resizeMode: Int) {
        load(progressiveSource("asset:///flutter_assets/$path".toUri()), resizeMode)
    }

    private fun progressiveSource(uri: Uri): MediaSource =
        ProgressiveMediaSource.Factory(DefaultDataSource.Factory(container.context))
            .createMediaSource(MediaItem.fromUri(uri))

    private fun load(mediaSource: MediaSource, resizeMode: Int) {
        if (isReleased) return
        playerView.resizeMode = resizeMode
        player.setMediaSource(mediaSource)
        player.prepare()
        play()
    }

    // MARK: - Commands

    fun play() {
        // Idle with a source means the last load failed: play retries it.
        if (player.playbackState == Player.STATE_IDLE && player.mediaItemCount > 0) player.prepare()
        // Never start behind another screen or in the background; onHostStarted does it.
        if (isHostStopped) resumeOnHostStart = true else player.play()
    }

    fun pause() {
        // A pause from Dart while the host is stopped wins over resuming on start.
        resumeOnHostStart = false
        player.pause()
    }

    fun setMuted(muted: Boolean) {
        player.volume = if (muted) 0f else 1f
    }

    fun seekTo(seconds: Double) = player.seekTo((seconds * 1000).toLong())

    /** Duration in seconds, or 0.0 while unknown. */
    fun durationSeconds(): Double {
        val durationMs = player.duration
        return if (durationMs != C.TIME_UNSET && durationMs > 0) durationMs / 1000.0 else 0.0
    }

    // MARK: - Host visibility

    // Set in onHostStopped when the video was playing; consumed in onHostStarted.
    private var resumeOnHostStart = false
    private var isHostStopped = false

    /** Host screen covered (e.g. by the full-screen player) or app backgrounded. */
    fun onHostStopped() {
        if (isReleased || isHostStopped) return
        isHostStopped = true
        // playWhenReady covers playing and buffering-to-play
        resumeOnHostStart = player.playWhenReady && player.playbackState != Player.STATE_ENDED
        player.pause()
    }

    /** Host screen visible again: resume if [onHostStopped] paused a running video. */
    fun onHostStarted() {
        isHostStopped = false
        if (isReleased || !resumeOnHostStart) return
        resumeOnHostStart = false
        player.play()
    }

    // MARK: - Position

    private fun startPositionUpdates() {
        stopPositionUpdates()
        handler.post(positionTicker)
    }

    private fun stopPositionUpdates() {
        handler.removeCallbacks(positionTicker)
    }

    private fun reportPosition() {
        val positionMs = player.currentPosition
        if (positionMs != C.TIME_UNSET && positionMs >= 0) {
            listener.onPosition(positionMs / 1000.0)
        }
    }

    // MARK: - Player.Listener

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (isReleased) return
        val status = when (playbackState) {
            Player.STATE_IDLE -> {
                stopPositionUpdates()
                // The idle state that follows a failure must not hide "error".
                if (player.playerError != null) return
                "idle"
            }
            Player.STATE_BUFFERING -> "buffering"
            Player.STATE_READY -> {
                // Polling is driven by onIsPlayingChanged; report the current position once
                if (!player.isPlaying) reportPosition()
                durationSeconds().takeIf { it > 0 }?.let(listener::onDurationReady)
                "ready"
            }
            Player.STATE_ENDED -> {
                stopPositionUpdates()
                "ended"
            }
            else -> return
        }
        listener.onStatus(status)
        // Same order as iOS/macOS: status "ended" first, then "finished".
        if (playbackState == Player.STATE_ENDED) listener.onFinished()
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isReleased) return
        playerView.keepScreenOn = isPlaying
        // Poll position only while actually playing; stop when paused or buffering
        if (isPlaying) {
            startPositionUpdates()
        } else {
            stopPositionUpdates()
            reportPosition()
        }
        when {
            isPlaying -> listener.onStatus("playing")
            // Media3 reports this last: "paused" must not replace "buffering", "ended" or "error".
            player.playbackState == Player.STATE_READY -> listener.onStatus("paused")
        }
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        // While playing, the next poll tick reports the new position
        if (!isReleased && !player.isPlaying) reportPosition()
    }

    override fun onPlayerError(error: PlaybackException) {
        if (!isReleased) listener.onStatus("error")
    }

    // MARK: - Release

    /** Order matters: listeners first, then surface, then the player (EGLSurfaceTexture fix). */
    fun release() {
        if (isReleased) return
        isReleased = true
        playerView.keepScreenOn = false
        stopPositionUpdates()
        handler.removeCallbacksAndMessages(null)
        player.removeListener(this)
        container.removeOnLayoutChangeListener(layoutListener)
        runCatching { player.stop() }
        player.clearVideoSurface()
        playerView.player = null
        runCatching { player.release() }
    }
}
