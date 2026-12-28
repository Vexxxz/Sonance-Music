package vex.sonance.app.extensions

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.runBlocking
import vex.sonance.app.constants.InnerTubeCookieKey
import vex.sonance.app.constants.YtmSyncKey
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.innertube.utils.hasSupportedYouTubeAuthCookie

fun Context.isSyncEnabled(): Boolean = runBlocking {
  dataStore.get(YtmSyncKey, true) && isUserLoggedIn()
}

fun Context.isUserLoggedIn(): Boolean = runBlocking {
  val cookie = dataStore[InnerTubeCookieKey].orEmpty()
  hasSupportedYouTubeAuthCookie(cookie) && isInternetConnected()
}

fun Context.isInternetConnected(): Boolean {
  val connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
  val networkCapabilities =
    connectivityManager.getNetworkCapabilities(connectivityManager.activeNetwork)
  return networkCapabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ?: false
}
