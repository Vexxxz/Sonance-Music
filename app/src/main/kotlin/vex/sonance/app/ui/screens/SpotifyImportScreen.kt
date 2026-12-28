/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
@file:OptIn(ExperimentalMaterial3Api::class)

package vex.sonance.app.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import vex.sonance.app.R
import vex.sonance.app.spotify.SpotifyAuth
import vex.sonance.app.spotifyimport.SpotifyImportUiState
import vex.sonance.app.spotifyimport.SpotifyImportViewModel
import vex.sonance.app.ui.component.DefaultDialog
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.utils.backToMain

private val SPOTIFY_GREEN = Color(0xFF1DB954)

/** Handles Spotify account connection via official WebView login and session management. */
@Composable
fun SpotifyImportScreen(
  navController: NavController,
  spotifyImportViewModel: SpotifyImportViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val state by spotifyImportViewModel.uiState.collectAsStateWithLifecycle()
  var showSpotifyLogin by remember { mutableStateOf(false) }

  LaunchedEffect(state.loginCompleted) {
    if (!state.loginCompleted) return@LaunchedEffect
    showSpotifyLogin = false
    val message =
      if (state.accountName.isNotBlank()) {
        context.getString(R.string.spotify_connected_as, state.accountName)
      } else {
        context.getString(R.string.spotify_sync_success)
      }
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    spotifyImportViewModel.consumeLoginCompleted()
    if (!navController.navigateUp()) {
      navController.backToMain()
    }
  }

  StageSettingsScaffold(
    kicker = stringResource(R.string.import_from_spotify),
    title = stringResource(R.string.filter_spotify),
    navController = navController,
  ) {
    if (state.isAuthenticated) {
      SpotifyConnectedContent(
        state = state,
        onLogout = spotifyImportViewModel::logout,
      )
    } else {
      SpotifyConnectOnboardingContent(
        isLoading = state.isLoading,
        onConnectClick = { showSpotifyLogin = true },
      )
    }
  }

  if (showSpotifyLogin) {
    SpotifyLoginDialog(
      onDismiss = { showSpotifyLogin = false },
      onCookiesCaptured = { spDc, spKey ->
        showSpotifyLogin = false
        spotifyImportViewModel.connectWithCookies(spDc = spDc, spKey = spKey)
      },
    )
  }

  state.errorMessage?.let { error ->
    SpotifyErrorDialog(message = error, onDismiss = spotifyImportViewModel::dismissError)
  }
}

@Composable
private fun SpotifyConnectOnboardingContent(
  isLoading: Boolean,
  onConnectClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors

  Column(
    modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    SpotifyGreenLogo(size = 76.dp)

    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = stringResource(R.string.spotify_connect),
        style = SonanceStageTokens.type.stageDisplay,
        color = colors.inkPrimary,
        textAlign = TextAlign.Center,
      )
      Text(
        text = stringResource(R.string.spotify_connect_subtitle),
        style = SonanceStageTokens.type.body,
        color = colors.inkSecondary,
        textAlign = TextAlign.Center,
      )
    }

    Column(
      modifier =
        Modifier.fillMaxWidth()
          .clip(SonanceStageTokens.shapes.sleeve)
          .background(colors.tray)
          .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.sleeve)
          .padding(horizontal = 18.dp, vertical = 18.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      SpotifyFeatureRow(
        iconRes = R.drawable.library_music,
        text = stringResource(R.string.spotify_feature_library),
      )
      SpotifyFeatureRow(
        iconRes = R.drawable.play,
        text = stringResource(R.string.spotify_feature_playback),
      )
      SpotifyFeatureRow(
        iconRes = R.drawable.ic_canvas,
        text = stringResource(R.string.spotify_feature_canvas),
      )
    }

    StageActionButton(
      label = stringResource(R.string.spotify_connect),
      onClick = onConnectClick,
      enabled = !isLoading,
      modifier = Modifier.fillMaxWidth(),
      fillWidth = true,
      tone = StageButtonTone.Primary,
      leading =
        if (isLoading) {
          {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
              color = colors.onAccent,
            )
          }
        } else null,
    )

    Text(
      text = stringResource(R.string.spotify_login_local_note),
      style = SonanceStageTokens.type.caption,
      color = colors.inkMuted,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(horizontal = 12.dp),
    )
  }
}

@Composable
private fun SpotifyFeatureRow(@DrawableRes iconRes: Int, text: String) {
  val colors = SonanceStageTokens.colors
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = null,
      tint = colors.accent,
      modifier = Modifier.size(20.dp),
    )
    Text(
      text = text,
      style = SonanceStageTokens.type.body,
      color = colors.inkPrimary,
      modifier = Modifier.weight(1f),
    )
  }
}

@Composable
private fun SpotifyConnectedContent(
  state: SpotifyImportUiState,
  onLogout: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors

  StageSettingsGroup(
    title = stringResource(R.string.spotify_account),
    modifier = modifier,
  ) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .clip(SonanceStageTokens.shapes.sleeve)
          .background(colors.tray)
          .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.sleeve)
          .padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (!state.accountAvatarUrl.isNullOrBlank()) {
        AsyncImage(
          model = state.accountAvatarUrl,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.size(46.dp)
              .clip(CircleShape)
              .border(1.dp, colors.borderStrong, CircleShape),
        )
      } else {
        SpotifyGreenLogo(size = 42.dp)
      }

      Spacer(Modifier.width(14.dp))

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = state.accountName.ifBlank { stringResource(R.string.spotify_account) },
          style = SonanceStageTokens.type.title.copy(fontWeight = FontWeight.SemiBold),
          color = colors.inkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.check),
            contentDescription = null,
            tint = SPOTIFY_GREEN,
            modifier = Modifier.size(13.dp),
          )
          Text(
            text = stringResource(R.string.spotify_connected_status),
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
          )
        }
      }
    }

    Row(
      modifier =
        Modifier.fillMaxWidth()
          .clip(SonanceStageTokens.shapes.row)
          .background(colors.sleeve)
          .border(1.dp, colors.border, SonanceStageTokens.shapes.row)
          .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        painter = painterResource(R.drawable.library_music),
        contentDescription = null,
        tint = colors.accent,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = stringResource(R.string.spotify_auto_sync_note),
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
        modifier = Modifier.weight(1f),
      )
    }

    StageSurfaceRow(
      onClick = onLogout,
      enabled = !state.isLoading,
    ) {
      Icon(
        painter = painterResource(R.drawable.logout),
        contentDescription = null,
        tint = colors.error,
        modifier = Modifier.size(20.dp),
      )
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = stringResource(R.string.action_logout),
          style = SonanceStageTokens.type.labelStrong,
          color = colors.error,
        )
        Text(
          text = stringResource(R.string.action_logout_desc),
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
        )
      }
      Spacer(Modifier.width(8.dp))
      StageActionButton(
        label = stringResource(R.string.action_logout),
        onClick = onLogout,
        enabled = !state.isLoading,
        tone = StageButtonTone.Danger,
      )
    }
  }
}

@Composable
private fun SpotifyGreenLogo(size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
  Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
    Box(modifier = Modifier.size(size * 0.84f).clip(CircleShape).background(Color(0xFF0A0A0A)))
    Icon(
      painter = painterResource(R.drawable.ic_spotify),
      contentDescription = null,
      tint = SPOTIFY_GREEN,
      modifier = Modifier.fillMaxSize(),
    )
  }
}

@Composable
private fun SpotifyLoginDialog(
  onDismiss: () -> Unit,
  onCookiesCaptured: (spDc: String, spKey: String) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  var activeWebView by remember { mutableStateOf<WebView?>(null) }
  var captured by remember { mutableStateOf(false) }
  var isPageLoading by remember { mutableStateOf(true) }

  DisposableEffect(Unit) {
    onDispose {
      activeWebView?.destroySpotifyLoginWebView()
      activeWebView = null
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
        dismissOnBackPress = true,
        dismissOnClickOutside = false,
      ),
  ) {
    BackHandler {
      val webView = activeWebView
      if (webView != null && webView.canGoBack()) {
        webView.goBack()
      } else {
        onDismiss()
      }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = colors.canvas) {
      Column(modifier = Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          StageKeyButton(onClick = onDismiss, size = 38.dp) {
            Icon(
              painter = painterResource(R.drawable.close),
              contentDescription = stringResource(android.R.string.cancel),
              modifier = Modifier.size(18.dp),
            )
          }
          SpotifyGreenLogo(size = 24.dp)
          Text(
            text = stringResource(R.string.spotify_login_title),
            style = SonanceStageTokens.type.title.copy(fontWeight = FontWeight.Bold),
            color = colors.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Box(
          modifier =
            Modifier.fillMaxWidth()
              .weight(1f)
              .padding(horizontal = 12.dp)
              .clip(SonanceStageTokens.shapes.sleeve)
              .background(Color(0xFF121212))
              .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.sleeve)
        ) {
          SpotifyLoginWebViewContainer(
            modifier = Modifier.fillMaxSize(),
            isCaptured = { captured },
            onLoadingChanged = { isPageLoading = it },
            onCapture = { url ->
              if (captured) return@SpotifyLoginWebViewContainer true
              val cookieManager = CookieManager.getInstance()
              val cookies = readSpotifyCookies(cookieManager, url)
              val spDc = cookies["sp_dc"].orEmpty()
              if (spDc.isBlank()) return@SpotifyLoginWebViewContainer false
              captured = true
              cookieManager.flush()
              onCookiesCaptured(spDc, cookies["sp_key"].orEmpty())
              true
            },
            onActiveWebViewChanged = { activeWebView = it },
          )

          if (isPageLoading) {
            LinearProgressIndicator(
              modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
              color = SPOTIFY_GREEN,
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.lock),
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = stringResource(R.string.spotify_webview_security_note),
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}

@Composable
private fun SpotifyLoginWebViewContainer(
  modifier: Modifier = Modifier,
  isCaptured: () -> Boolean,
  onLoadingChanged: (Boolean) -> Unit,
  onCapture: (String?) -> Boolean,
  onActiveWebViewChanged: (WebView) -> Unit,
) {
  AndroidView(
    modifier = modifier,
    factory = { context ->
      val container = FrameLayout(context)
      val spotifyWebView =
        WebView(context).apply {
          configureSpotifyWebViewSession()
          webViewClient = createSpotifyLoginWebViewClient(onLoadingChanged, onCapture)
          webChromeClient =
            SpotifyLoginWebChromeClient(
              container = container,
              parentWebView = this,
              onLoadingChanged = onLoadingChanged,
              captureCookies = onCapture,
              onActiveWebViewChanged = onActiveWebViewChanged,
            )
          onActiveWebViewChanged(this)
          CookieManager.getInstance().flush()
          if (!isCaptured()) {
            loadUrl(SpotifyAuth.LOGIN_URL)
          }
        }
      container.addView(
        spotifyWebView,
        FrameLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.MATCH_PARENT,
        ),
      )
      container
    },
  )
}

private fun WebView.configureSpotifyWebViewSession() {
  CookieManager.getInstance().apply {
    setAcceptCookie(true)
    setAcceptThirdPartyCookies(this@configureSpotifyWebViewSession, true)
  }
  configureSpotifyLoginWebView()
}

private fun createSpotifyLoginWebViewClient(
  onLoadingChanged: (Boolean) -> Unit,
  captureCookies: (String?) -> Boolean,
): WebViewClient =
  object : WebViewClient() {
    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
      shouldOverrideSpotifyLoginUrl(view, request.url?.toString(), captureCookies)

    @Deprecated("Deprecated in Java")
    override fun shouldOverrideUrlLoading(view: WebView, url: String?): Boolean =
      shouldOverrideSpotifyLoginUrl(view, url, captureCookies)

    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
      onLoadingChanged(true)
      captureCookies(url)
    }

    override fun onPageFinished(view: WebView, url: String?) {
      onLoadingChanged(false)
      captureCookies(url)
    }
  }

private fun WebView.destroySpotifyLoginWebView() {
  stopLoading()
  loadUrl("about:blank")
  (parent as? ViewGroup)?.removeView(this)
  destroy()
}

@SuppressLint("SetJavaScriptEnabled")
private fun WebView.configureSpotifyLoginWebView() {
  settings.apply {
    javaScriptEnabled = true
    domStorageEnabled = true
    databaseEnabled = true
    javaScriptCanOpenWindowsAutomatically = true
    setSupportMultipleWindows(true)
    allowFileAccess = false
    allowContentAccess = false
    setSupportZoom(true)
    builtInZoomControls = true
    displayZoomControls = false
    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW

    val defaultUa = WebSettings.getDefaultUserAgent(context)
    userAgentString = defaultUa.replace("; wv", "").replace(Regex("Version/\\d+\\.\\d+\\s*"), "")
  }
}

private class SpotifyLoginWebChromeClient(
  private val container: FrameLayout,
  private val parentWebView: WebView,
  private val onLoadingChanged: (Boolean) -> Unit,
  private val captureCookies: (String?) -> Boolean,
  private val onActiveWebViewChanged: (WebView) -> Unit,
) : WebChromeClient() {
  override fun onCreateWindow(
    view: WebView,
    isDialog: Boolean,
    isUserGesture: Boolean,
    resultMsg: Message,
  ): Boolean {
    val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
    closePopupWebViews()

    val popupWebView =
      WebView(view.context).apply {
        configureSpotifyWebViewSession()
        webViewClient = createSpotifyLoginWebViewClient(onLoadingChanged, captureCookies)
      }

    container.addView(
      popupWebView,
      FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
      ),
    )
    popupWebView.bringToFront()
    popupWebView.requestFocus()
    onActiveWebViewChanged(popupWebView)
    transport.webView = popupWebView
    resultMsg.sendToTarget()
    return true
  }

  override fun onCloseWindow(window: WebView) {
    window.destroySpotifyLoginWebView()
    onActiveWebViewChanged(parentWebView)
  }

  private fun closePopupWebViews() {
    for (index in container.childCount - 1 downTo 0) {
      val child = container.getChildAt(index) as? WebView ?: continue
      if (child !== parentWebView) {
        child.destroySpotifyLoginWebView()
      }
    }
    onActiveWebViewChanged(parentWebView)
  }
}

private fun shouldOverrideSpotifyLoginUrl(
  view: WebView,
  url: String?,
  captureCookies: (String?) -> Boolean,
): Boolean {
  if (captureCookies(url)) return true

  val targetUrl = url?.takeIf(String::isNotBlank) ?: return false
  if (targetUrl.isWebViewLoadableUrl()) return false

  targetUrl.intentBrowserFallbackUrl()?.let(view::loadUrl)
  return true
}

private fun String.isWebViewLoadableUrl(): Boolean {
  val scheme = runCatching { Uri.parse(this).scheme?.lowercase() }.getOrNull()
  return scheme == "https" || scheme == "http"
}

private fun String.intentBrowserFallbackUrl(): String? = runCatching {
  Intent.parseUri(this, Intent.URI_INTENT_SCHEME)
}
  .getOrNull()
  ?.getStringExtra("browser_fallback_url")
  ?.takeIf { it.isWebViewLoadableUrl() }

private fun readSpotifyCookies(
  cookieManager: CookieManager,
  currentUrl: String?,
): Map<String, String> {
  val urls =
    linkedSetOf(
      "https://open.spotify.com",
      "https://accounts.spotify.com",
      "https://spotify.com",
    )
  currentUrl?.toSpotifyCookieOrigin()?.let(urls::add)

  val cookies = linkedMapOf<String, String>()
  cookieManager.flush()
  urls.forEach { url ->
    cookieManager
      .getCookie(url)
      ?.split(";")
      ?.map(String::trim)
      ?.filter(String::isNotBlank)
      ?.forEach { part ->
        val separator = part.indexOf('=')
        if (separator <= 0) return@forEach
        val key = part.substring(0, separator).trim()
        val value = part.substring(separator + 1).trim()
        if (key.isNotBlank()) cookies[key] = value
      }
  }
  return cookies
}

private fun String.toSpotifyCookieOrigin(): String? {
  val uri = runCatching { Uri.parse(this) }.getOrNull() ?: return null
  val host = uri.host?.lowercase() ?: return null
  if (host != "spotify.com" && !host.endsWith(".spotify.com")) return null
  val scheme =
    uri.scheme?.takeIf {
      it.equals("https", ignoreCase = true) || it.equals("http", ignoreCase = true)
    } ?: "https"
  return "$scheme://$host"
}

@Composable
private fun SpotifyErrorDialog(message: String, onDismiss: () -> Unit) {
  val colors = SonanceStageTokens.colors
  DefaultDialog(
    onDismiss = onDismiss,
    title = {
      Text(
        text = stringResource(R.string.spotify_login_failed),
        style = SonanceStageTokens.type.title.copy(fontSize = 18.sp),
        color = colors.inkPrimary,
      )
    },
    buttons = {
      StageActionButton(
        label = stringResource(android.R.string.ok),
        onClick = onDismiss,
        tone = StageButtonTone.Primary,
      )
    },
  ) {
    Text(
      text = message,
      style = SonanceStageTokens.type.body,
      color = colors.inkSecondary,
    )
  }
}
