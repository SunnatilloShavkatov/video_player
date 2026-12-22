package uz.plugin.video_player.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper

class NetworkChangeReceiver(
    context: Context,
    private val onConnected: () -> Unit,
    private val onDisconnected: () -> Unit,
) {
    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var isRegistered = false
    @Volatile
    private var isConnected = hasValidatedConnection()

    // Uses only what the callback delivers: querying ConnectivityManager here races with the change being reported.
    // onAvailable is always followed by onCapabilitiesChanged (API 26+).
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            notifyIfConnectionChanged(networkCapabilities.isValidated())
        }

        override fun onLost(network: Network) {
            notifyIfConnectionChanged(false)
        }
    }

    fun start() {
        if (isRegistered) {
            return
        }

        isConnected = hasValidatedConnection()
        try {
            connectivityManager.registerDefaultNetworkCallback(networkCallback)
            isRegistered = true
        } catch (_: Exception) {
            isRegistered = false
        }
    }

    fun stop() {
        if (!isRegistered) {
            return
        }

        try {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
            // Ignore unregister failures during shutdown races.
        }

        isRegistered = false
    }

    fun hasConnection(): Boolean = hasValidatedConnection()

    private fun notifyIfConnectionChanged(nowConnected: Boolean) {
        if (nowConnected == isConnected) {
            return
        }

        isConnected = nowConnected
        mainHandler.post {
            if (nowConnected) {
                onConnected()
            } else {
                onDisconnected()
            }
        }
    }

    private fun hasValidatedConnection(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.isValidated()
    }

    private fun NetworkCapabilities.isValidated(): Boolean =
        hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}
