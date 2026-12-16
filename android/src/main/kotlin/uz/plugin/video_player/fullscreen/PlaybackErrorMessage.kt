package uz.plugin.video_player.fullscreen

import android.content.Context
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import uz.plugin.video_player.R

/** User-facing, localized toast text for a playback [error] (no codes or technical details). */
@UnstableApi
internal fun Context.playbackErrorMessage(error: PlaybackException, hasConnection: Boolean): String {
    if (!hasConnection) return getString(R.string.video_player_error_no_internet)
    val status = generateSequence<Throwable>(error) { it.cause }
        .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
        .firstOrNull()?.responseCode
    return getString(
        when (status) {
            null -> R.string.video_player_error_retry
            401, 403 -> R.string.video_player_error_access_denied
            else -> R.string.video_player_error_http
        }
    )
}
