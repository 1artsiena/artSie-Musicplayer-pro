package com.example.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.example.model.NetworkTransportType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Observes active system network transport (Wi-Fi / unmetered vs mobile / metered vs offline)
 * using ACCESS_NETWORK_STATE so streaming quality and Wi-Fi-only download rules work dynamically.
 */
class NetworkTransportMonitor(context: Context) {

  private val appContext = context.applicationContext
  private val connectivityManager =
    appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

  private val _transportType = MutableStateFlow(currentTransportSnapshot())
  val transportType: StateFlow<NetworkTransportType> = _transportType.asStateFlow()

  private var registeredCallback: ConnectivityManager.NetworkCallback? = null

  init {
    registerCallbackIfPossible()
  }

  fun isWifiConnected(): Boolean = currentTransportSnapshot() == NetworkTransportType.WIFI_UNMETERED

  fun refresh(): NetworkTransportType {
    val latest = currentTransportSnapshot()
    _transportType.value = latest
    return latest
  }

  private fun currentTransportSnapshot(): NetworkTransportType {
    val cm = connectivityManager ?: return NetworkTransportType.OFFLINE
    val active = cm.activeNetwork ?: return NetworkTransportType.OFFLINE
    val caps = cm.getNetworkCapabilities(active) ?: return NetworkTransportType.OFFLINE
    return resolveTransportType(caps)
  }

  private fun registerCallbackIfPossible() {
    val cm = connectivityManager ?: return
    val callback = object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        refresh()
      }

      override fun onLost(network: Network) {
        refresh()
      }

      override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
        _transportType.value = currentTransportSnapshot()
      }
    }
    registeredCallback = callback
    runCatching {
      cm.registerDefaultNetworkCallback(callback)
    }
  }

  fun unregister() {
    val cm = connectivityManager ?: return
    val cb = registeredCallback ?: return
    registeredCallback = null
    runCatching { cm.unregisterNetworkCallback(cb) }
  }

  companion object {
    internal fun resolveTransportType(caps: NetworkCapabilities?): NetworkTransportType {
      if (caps == null) return NetworkTransportType.OFFLINE
      val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
      if (!hasInternet) return NetworkTransportType.OFFLINE
      val isWifiOrEthernet = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
      return if (isWifiOrEthernet) {
        NetworkTransportType.WIFI_UNMETERED
      } else {
        NetworkTransportType.MOBILE_METERED
      }
    }
  }
}
