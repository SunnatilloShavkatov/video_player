package uz.plugin.video_player.player

import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.hls.HlsDataSourceFactory
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import uz.plugin.video_player.utils.UrlPolicy
import java.io.IOException

/**
 * HLS source factory whose AES-128 key requests carry [keyRequestHeaders].
 *
 * HlsChunkSource loads keys through a data source created with [C.DATA_TYPE_DRM],
 * so the headers reach the key endpoint only — playlists and segments are fetched
 * through [dataSourceFactory] without them. Key URIs must be https. Key loads are retried for
 * about 45 s ([KeyLoadRetryPolicy]) before playback fails. With no headers this is a plain
 * `HlsMediaSource.Factory(dataSourceFactory)`.
 */
@UnstableApi
internal fun hlsMediaSourceFactory(
    dataSourceFactory: DataSource.Factory,
    keyRequestHeaders: Map<String, String>,
): HlsMediaSource.Factory {
    if (keyRequestHeaders.isEmpty()) {
        return HlsMediaSource.Factory(dataSourceFactory)
    }
    // The key URI comes from the playlist: send the headers (bearer tokens) only over https.
    val keyDataSourceFactory = ResolvingDataSource.Factory(DefaultHttpDataSource.Factory()) { dataSpec ->
        if (!UrlPolicy.isHttps(dataSpec.uri.toString())) {
            throw IOException("HLS key request blocked: key URI must be https")
        }
        dataSpec.withAdditionalHeaders(keyRequestHeaders)
    }
    return HlsMediaSource.Factory(HlsDataSourceFactory { dataType ->
        if (dataType == C.DATA_TYPE_DRM) {
            keyDataSourceFactory.createDataSource()
        } else {
            dataSourceFactory.createDataSource()
        }
    }).setLoadErrorHandlingPolicy(KeyLoadRetryPolicy())
}

/**
 * Keeps retrying a failed AES-128 key load (any error, 401 included) for about 45 s: the default
 * backoff is 0, 1, 2, 3, 4, then 5 s per attempt. A token whose `iat` is slightly ahead of the key
 * server's clock is rejected until that moment passes; the default 3 retries (~3 s) give up first.
 * Playlist and segment loads keep the default policy.
 */
@UnstableApi
internal class KeyLoadRetryPolicy : DefaultLoadErrorHandlingPolicy() {
    override fun getMinimumLoadableRetryCount(dataType: Int): Int =
        if (dataType == C.DATA_TYPE_DRM) KEY_LOAD_MIN_RETRY_COUNT else super.getMinimumLoadableRetryCount(dataType)

    companion object {
        const val KEY_LOAD_MIN_RETRY_COUNT = 12
    }
}
