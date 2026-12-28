package com.elt7.pingestavel.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.telephony.TelephonyManager
import com.elt7.pingestavel.engine.NetworkKind

data class NetworkStatus(
    val kind: NetworkKind,
    val labelKey: String,
)

class NetworkMonitor(
    context: Context,
    private val onChanged: (NetworkStatus) -> Unit,
) {
    private val appContext = context.applicationContext
    private val connectivity =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = emit()
        override fun onLost(network: Network) = emit()
        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) = emit()
        override fun onUnavailable() = emit()
    }

    @Volatile
    private var registered = false

    fun start() {
        if (registered) return
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        try {
            connectivity.registerNetworkCallback(request, callback)
            registered = true
        } catch (_: Exception) {
            registered = false
        }
        emit()
    }

    fun stop() {
        if (!registered) return
        try {
            connectivity.unregisterNetworkCallback(callback)
        } catch (_: Exception) {
        }
        registered = false
    }

    fun current(): NetworkStatus = readStatus()

    private fun emit() {
        onChanged(readStatus())
    }

    private fun readStatus(): NetworkStatus {
        val network = connectivity.activeNetwork ?: return NetworkStatus(NetworkKind.NONE, "none")
        val caps = connectivity.getNetworkCapabilities(network)
            ?: return NetworkStatus(NetworkKind.NONE, "none")
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
            return NetworkStatus(NetworkKind.NONE, "none")
        }
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ->
                NetworkStatus(NetworkKind.WIFI, "wifi")
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ->
                NetworkStatus(NetworkKind.CELLULAR, cellularLabel())
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ->
                NetworkStatus(NetworkKind.OTHER, "ethernet")
            else -> NetworkStatus(NetworkKind.OTHER, "other")
        }
    }

    /**
     * Best-effort radio generation using [android.net.NetworkInfo.subtype],
     * which is available with ACCESS_NETWORK_STATE. Falls back to a generic
     * cellular label when the subtype is unknown.
     */
    @Suppress("DEPRECATION")
    private fun cellularLabel(): String {
        val subtype = connectivity.activeNetworkInfo?.subtype ?: return "cellular"
        return when (subtype) {
            TelephonyManager.NETWORK_TYPE_NR -> "5g"
            TelephonyManager.NETWORK_TYPE_LTE -> "4g"
            TelephonyManager.NETWORK_TYPE_HSPAP,
            TelephonyManager.NETWORK_TYPE_HSPA,
            TelephonyManager.NETWORK_TYPE_HSDPA,
            TelephonyManager.NETWORK_TYPE_HSUPA,
            TelephonyManager.NETWORK_TYPE_UMTS,
            TelephonyManager.NETWORK_TYPE_EVDO_0,
            TelephonyManager.NETWORK_TYPE_EVDO_A,
            TelephonyManager.NETWORK_TYPE_EVDO_B,
            TelephonyManager.NETWORK_TYPE_EHRPD,
            -> "3g"
            else -> "cellular"
        }
    }
}
