package com.example.obd.elm327

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.Socket
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class LocalNetworkPermissionStatus {
  GRANTED,
  GRANTED_IMPLICITLY_LEGACY_SDK,
  DENIED_OR_REVOKED,
}

data class WifiBindingState(
  val isWifiConnected: Boolean = false,
  val hasInternet: Boolean = false,
  val isBoundToWifiNetwork: Boolean = false,
  val wifiLocalIp: String? = null,
  val wifiGatewayIp: String? = null,
  val permissionStatus: LocalNetworkPermissionStatus =
    LocalNetworkPermissionStatus.GRANTED_IMPLICITLY_LEGACY_SDK,
)

class WifiNetworkBinder(private val context: Context) {

  private val connectivityManager =
    context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

  private val _state = MutableStateFlow(WifiBindingState())
  val state: StateFlow<WifiBindingState> = _state.asStateFlow()

  @Volatile private var activeWifiNetwork: Network? = null
  private var callbackRegistered = false

  private val networkCallback =
    object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        activeWifiNetwork = network
        refreshState()
      }

      override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
          activeWifiNetwork = network
        }
        refreshState()
      }

      override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
        if (activeWifiNetwork == null || activeWifiNetwork == network) {
          refreshState()
        }
      }

      override fun onLost(network: Network) {
        if (activeWifiNetwork == network) {
          activeWifiNetwork = findCurrentWifiNetwork()
        }
        refreshState()
      }
    }

  fun startMonitoring() {
    refreshPermissionStatus()
    activeWifiNetwork = findCurrentWifiNetwork()
    refreshState()
    if (!callbackRegistered) {
      runCatching {
        // Notice: Do NOT require NET_CAPABILITY_INTERNET or NET_CAPABILITY_VALIDATED.
        // ELM327 Wi-Fi adapters typically provide no internet gateway.
        val request =
          NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        connectivityManager.registerNetworkCallback(request, networkCallback)
        callbackRegistered = true
      }
    }
  }

  fun stopMonitoring() {
    if (callbackRegistered) {
      runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
      callbackRegistered = false
    }
  }

  fun refreshPermissionStatus(): LocalNetworkPermissionStatus {
    val targetSdk = context.applicationInfo.targetSdkVersion
    val status =
      if (targetSdk >= 37) {
        val granted =
          ContextCompat.checkSelfPermission(context, ACCESS_LOCAL_NETWORK_PERMISSION) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) LocalNetworkPermissionStatus.GRANTED
        else LocalNetworkPermissionStatus.DENIED_OR_REVOKED
      } else {
        LocalNetworkPermissionStatus.GRANTED_IMPLICITLY_LEGACY_SDK
      }
    _state.value = _state.value.copy(permissionStatus = status)
    return status
  }

  fun requiresRuntimeLocalNetworkPermission(): Boolean =
    context.applicationInfo.targetSdkVersion >= 37

  fun refreshState() {
    val wifi = activeWifiNetwork ?: findCurrentWifiNetwork()
    activeWifiNetwork = wifi
    val caps = wifi?.let { runCatching { connectivityManager.getNetworkCapabilities(it) }.getOrNull() }
    val linkProps = wifi?.let { runCatching { connectivityManager.getLinkProperties(it) }.getOrNull() }
    val hasInternet =
      caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

    val localIpv4 =
      linkProps?.linkAddresses
        ?.mapNotNull { it.address as? Inet4Address }
        ?.firstOrNull { !it.isLoopbackAddress }
        ?.hostAddress

    val gatewayIpv4 =
      linkProps?.routes
        ?.mapNotNull { it.gateway as? Inet4Address }
        ?.firstOrNull { !it.isAnyLocalAddress && !it.isLoopbackAddress }
        ?.hostAddress

    _state.value =
      _state.value.copy(
        isWifiConnected = wifi != null,
        hasInternet = hasInternet,
        isBoundToWifiNetwork = wifi != null,
        wifiLocalIp = localIpv4,
        wifiGatewayIp = gatewayIpv4,
      )
  }

  @Suppress("DEPRECATION")
  private fun findCurrentWifiNetwork(): Network? {
    return runCatching {
        val active = connectivityManager.activeNetwork
        val activeCaps = active?.let { connectivityManager.getNetworkCapabilities(it) }
        if (active != null && activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
          return@runCatching active
        }
        connectivityManager.allNetworks.firstOrNull { net ->
          val caps = connectivityManager.getNetworkCapabilities(net)
          caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }
      }
      .getOrNull()
  }

  /**
   * Opens a TCP socket explicitly bound to the active Wi-Fi network (even when the Wi-Fi hotspot has
   * no internet connectivity) so Android does not route local 192.168.x.x traffic over cellular.
   */
  fun openBoundTcpSocket(host: String, port: Int, timeoutMs: Int): Socket {
    val perm = refreshPermissionStatus()
    if (perm == LocalNetworkPermissionStatus.DENIED_OR_REVOKED) {
      throw SecurityException("ACCESS_LOCAL_NETWORK permission denied or revoked.")
    }

    val cleanHost = host.trim()
    require(cleanHost.isNotEmpty()) { "Adapter IP address cannot be blank." }
    require(port in 1..65535) { "TCP port must be between 1 and 65535." }

    val wifi = activeWifiNetwork ?: findCurrentWifiNetwork()
    val socket =
      if (wifi != null) {
        runCatching { wifi.socketFactory.createSocket() }.getOrElse { Socket() }
      } else {
        Socket()
      }

    try {
      socket.tcpNoDelay = true
      socket.keepAlive = true
      socket.soTimeout = timeoutMs
      if (wifi != null) {
        runCatching { wifi.bindSocket(socket) }
      }
      socket.connect(InetSocketAddress(cleanHost, port), timeoutMs)
      return socket
    } catch (e: Exception) {
      runCatching { socket.close() }
      throw e
    }
  }

  fun createWifiSettingsIntent(): Intent =
    Intent(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          Settings.Panel.ACTION_WIFI
        } else {
          Settings.ACTION_WIFI_SETTINGS
        }
      )
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

  companion object {
    const val ACCESS_LOCAL_NETWORK_PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"
    val INTERNET_PERMISSION = Manifest.permission.INTERNET
  }
}
