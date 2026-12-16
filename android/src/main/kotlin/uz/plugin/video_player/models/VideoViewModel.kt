package uz.plugin.video_player.models

import android.annotation.SuppressLint
import androidx.media3.ui.AspectRatioFrameLayout


class VideoViewModel(map: Map<*, *>) {
    private var url: String = ""
    private var resizeMode: String = ""
    private var keyRequestHeaders: Map<String, String> = emptyMap()

    init {
        // Support both 'url' and 'assets' keys for backward compatibility
        this.url = (map["url"] as? String) ?: (map["assets"] as? String) ?: ""
        this.resizeMode = (map["resizeMode"] as? String) ?: ""
        this.keyRequestHeaders = (map["keyRequestHeaders"] as? Map<*, *>)
            ?.mapNotNull { (key, value) ->
                if (key is String && value is String) key to value else null
            }
            ?.toMap()
            ?: emptyMap()
    }

    fun getUrl(): String {
        return url
    }

    /** Headers sent only with HLS AES-128 key requests. */
    fun getKeyRequestHeaders(): Map<String, String> {
        return keyRequestHeaders
    }

    @SuppressLint("UnsafeOptInUsageError")
    fun getResizeMode(): Int {
        return when (resizeMode) {
            "fit" -> AspectRatioFrameLayout.RESIZE_MODE_FIT
            // Same as iOS: fill = aspect-fill (crop), zoom = stretch.
            "fill" -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            "zoom" -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
    }
}