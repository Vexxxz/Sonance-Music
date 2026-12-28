package vex.sonance.app.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Observes active network connectivity changes and exposes a conflated status
 * [kotlinx.coroutines.flow.Flow].
 */
class NetworkConnectivityObserver(context: Context) {
  private val connectivityManager =
    context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

  private val _networkStatus = Channel<Boolean>(Channel.CONFLATED)
  val networkStatus = _networkStatus.receiveAsFlow()

  private val networkCallback =
    object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        _networkStatus.trySend(true)
      }

      override fun onCapabilitiesChanged(
        network: Network,
        networkCapabilities: NetworkCapabilities,
      ) {
        val hasInternet =
          networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        if (hasInternet) {
          _networkStatus.trySend(true)
        } else {
          _networkStatus.trySend(isCurrentlyConnected())
        }
      }

      override fun onLost(network: Network) {
        // Another active network (e.g. cellular when Wi-Fi drops) may still be up.
        _networkStatus.trySend(isCurrentlyConnected())
      }
    }

  init {
    val request =
      NetworkRequest.Builder()
        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)
        .build()

    try {
      connectivityManager.registerNetworkCallback(request, networkCallback)
    } catch (_: Exception) {
      _networkStatus.trySend(true)
    }

    _networkStatus.trySend(isCurrentlyConnected())
  }

  fun unregister() {
    connectivityManager.unregisterNetworkCallback(networkCallback)
  }

  fun isCurrentlyConnected(): Boolean =
    try {
      val capabilities =
        connectivityManager.getNetworkCapabilities(connectivityManager.activeNetwork)
      capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } catch (_: Exception) {
      false
    }
}
