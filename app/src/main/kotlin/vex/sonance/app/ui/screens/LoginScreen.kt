package vex.sonance.app.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.datastore.preferences.core.edit
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import io.ktor.http.Url
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import vex.sonance.app.R
import vex.sonance.app.constants.AccountChannelHandleKey
import vex.sonance.app.constants.AccountEmailKey
import vex.sonance.app.constants.AccountNameKey
import vex.sonance.app.constants.DataSyncIdKey
import vex.sonance.app.constants.InnerTubeAuthUserKey
import vex.sonance.app.constants.InnerTubeCookieKey
import vex.sonance.app.constants.SavedAccountsKey
import vex.sonance.app.constants.VisitorDataKey
import vex.sonance.app.models.AccountData
import vex.sonance.app.ui.component.DefaultDialog
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.utils.backToMain
import vex.sonance.app.utils.InnerTubeXResolver
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.YouTubeAccountEntry
import vex.sonance.innertube.utils.hasSupportedYouTubeAuthCookie
import vex.sonance.innertube.utils.sanitizeCookieString
import vex.sonance.innertube.utils.sanitizeDataSyncId

private enum class LoginStage {
  Authenticating,
  CheckingAccounts,
  SelectingAccount,
  BrowsingAccounts,
  SwitchingAccount,
  Completing,
}

private enum class LoginNavigationAction {
  LOAD_IN_CURRENT_WEBVIEW,
  LOAD_IN_MAIN_WEBVIEW,
  BLOCK,
}

private data class CapturedAuthData(
  val cookie: String,
  val visitorData: String,
  val dataSyncId: String,
  val authUser: String,
)

private sealed interface AccountResolution {
  data class MultipleAccounts(val accounts: List<YouTubeAccountEntry>) : AccountResolution

  data object BrowseChannelInWebView : AccountResolution

  data class ReadyToFinalize(val authData: CapturedAuthData) : AccountResolution
}

private const val YOUTUBE_MUSIC_HOME = "https://music.youtube.com"
private const val GOOGLE_LOGIN_URL =
  "https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com"

private val REGIONAL_GOOGLE_ACCOUNTS = Regex("""accounts\.google\.(com?\.)?[a-z]{2}""")
private val SUPPORTED_AUX_GOOGLE_HOSTS =
  listOf("gstatic.com", "googleusercontent.com", "googleapis.com", "g.co")

/**
 * Hosts the YouTube Music authentication WebView, multi-channel selection, and credential capture.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
  navController: NavController,
  isSwitchingChannel: Boolean = false,
) {
  val context = LocalContext.current
  val stageColors = SonanceStageTokens.colors
  val coroutineScope = rememberCoroutineScope()

  var loginStage by remember {
    mutableStateOf(
      if (isSwitchingChannel) LoginStage.BrowsingAccounts else LoginStage.Authenticating
    )
  }
  var isLoading by remember { mutableStateOf(true) }
  var onYouTubeMusic by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  val popupWebViews = remember { mutableSetOf<WebView>() }
  var pendingAccounts by remember { mutableStateOf<List<YouTubeAccountEntry>?>(null) }
  var selectedAccount by remember { mutableStateOf<YouTubeAccountEntry?>(null) }

  fun navigateToSignInUrl(signinUrl: String?) {
    val url = signinUrl ?: return
    loginStage = LoginStage.SwitchingAccount
    webViewRef?.loadUrl(resolveAbsoluteYouTubeUrl(url))
  }

  fun launchFinalize(authData: CapturedAuthData) {
    coroutineScope.launch {
      val result = persistYouTubeLogin(context, authData, webViewRef)
      result
        .onSuccess { accountName ->
          Toast.makeText(context, "Masuk sebagai $accountName", Toast.LENGTH_SHORT).show()
          if (!navController.navigateUp()) {
            navController.backToMain()
          }
        }
        .onFailure {
          errorMessage = "Gagal memverifikasi akun YouTube Music. Coba ulangi."
          loginStage = LoginStage.Authenticating
        }
    }
  }

  fun handleYouTubeMusicReady(url: String?, completeSignIn: Boolean = false) {
    val pageUri = url?.toUri() ?: return
    val isMusicHost = pageUri.isYouTubeMusicHost()
    onYouTubeMusic = isMusicHost
    if (!isMusicHost) return

    when (loginStage) {
      LoginStage.Authenticating -> {
        loginStage = LoginStage.CheckingAccounts
        coroutineScope.launch {
          val authData = extractCapturedAuthData(webViewRef)
          if (authData == null) {
            errorMessage = "Gagal mengambil data login dari halaman YouTube Music."
            loginStage = LoginStage.Authenticating
            return@launch
          }
          when (val resolution = resolveAvailableAccounts(authData, isSwitchingChannel)) {
            is AccountResolution.MultipleAccounts -> {
              pendingAccounts = resolution.accounts
              selectedAccount =
                resolution.accounts.firstOrNull { it.isSelected }
                  ?: resolution.accounts.firstOrNull()
              loginStage = LoginStage.SelectingAccount
            }
            AccountResolution.BrowseChannelInWebView -> {
              loginStage = LoginStage.BrowsingAccounts
            }
            is AccountResolution.ReadyToFinalize -> {
              launchFinalize(resolution.authData)
            }
          }
        }
      }

      LoginStage.SwitchingAccount,
      LoginStage.BrowsingAccounts -> {
        if (loginStage == LoginStage.BrowsingAccounts && !completeSignIn) return
        loginStage = LoginStage.Completing
        coroutineScope.launch {
          val authData = extractCapturedAuthData(webViewRef)
          if (authData == null) {
            errorMessage = "Gagal mengambil data login dari halaman YouTube Music."
            loginStage = LoginStage.Authenticating
            return@launch
          }
          launchFinalize(authData)
        }
      }

      else -> Unit
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      popupWebViews.toList().forEach(WebView::disposeLoginWebView)
      popupWebViews.clear()
      webViewRef?.disposeLoginWebView()
      webViewRef = null
    }
  }

  Scaffold(
    containerColor = stageColors.canvas,
    topBar = {
      LoginTopBar(
        isSwitchingChannel = isSwitchingChannel,
        showCompleteAction =
          loginStage == LoginStage.BrowsingAccounts ||
            (loginStage == LoginStage.Authenticating && onYouTubeMusic),
        isLoading = isLoading,
        onNavigateBack = navController::navigateUp,
        onBackToMain = navController::backToMain,
        onComplete = { handleYouTubeMusicReady(webViewRef?.url, completeSignIn = true) },
      )
    },
    bottomBar = {
      if (loginStage == LoginStage.BrowsingAccounts) {
        ChannelSelectionBanner()
      }
    },
  ) { paddingValues ->
    Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
      LoginWebViewContainer(
        initialUrl = if (isSwitchingChannel) YOUTUBE_MUSIC_HOME else GOOGLE_LOGIN_URL,
        popupWebViews = popupWebViews,
        onWebViewCreated = { webViewRef = it },
        onLoadingChanged = { isLoading = it },
        onYouTubeMusicHostChanged = { onYouTubeMusic = it },
        onPageFinished = { url -> handleYouTubeMusicReady(url) },
        onError = { message ->
          errorMessage = message
          isLoading = false
        },
      )

      if (isLoading && loginStage != LoginStage.SelectingAccount) {
        CircularProgressIndicator(
          modifier = Modifier.align(Alignment.Center),
          color = stageColors.accent,
        )
      }

      if (loginStage == LoginStage.CheckingAccounts || loginStage == LoginStage.Completing) {
        LoginStageStatusCard(
          stage = loginStage,
          modifier = Modifier.align(Alignment.Center).padding(24.dp),
        )
      }

      errorMessage?.let { error ->
        LoginErrorCard(
          error = error,
          modifier = Modifier.align(Alignment.Center).padding(24.dp),
          onRetry = {
            errorMessage = null
            loginStage =
              if (isSwitchingChannel) LoginStage.BrowsingAccounts else LoginStage.Authenticating
            webViewRef?.reload()
          },
        )
      }

      val accounts = pendingAccounts
      if (loginStage == LoginStage.SelectingAccount && accounts != null) {
        AccountChannelPickerDialog(
          accounts = accounts,
          selectedAccount = selectedAccount,
          onSelectAccount = { selectedAccount = it },
          onDismiss = { navController.navigateUp() },
          onConfirm = {
            val account = selectedAccount ?: return@AccountChannelPickerDialog
            val directSyncId = account.selectionDataSyncId("")
            if (account.isSelected || directSyncId != null) {
              loginStage = LoginStage.Completing
              coroutineScope.launch {
                val authData = extractCapturedAuthData(webViewRef)
                if (authData == null) {
                  errorMessage = "Gagal mengambil data login dari halaman YouTube Music."
                  loginStage = LoginStage.Authenticating
                  return@launch
                }
                val resolvedSyncId = account.selectionDataSyncId(authData.dataSyncId)
                when {
                  resolvedSyncId != null ->
                    launchFinalize(authData.copy(dataSyncId = resolvedSyncId))
                  !account.signinUrl.isNullOrBlank() -> navigateToSignInUrl(account.signinUrl)
                  else -> {
                    errorMessage = "Channel tidak memiliki data sinkronisasi yang valid."
                    loginStage = LoginStage.Authenticating
                  }
                }
              }
            } else if (!account.signinUrl.isNullOrBlank()) {
              navigateToSignInUrl(account.signinUrl)
            } else {
              errorMessage = "Channel tidak dapat dipilih secara langsung."
              loginStage = LoginStage.Authenticating
            }
          },
        )
      }
    }
  }

  BackHandler(
    enabled =
      webViewRef?.canGoBack() == true &&
        errorMessage == null &&
        loginStage == LoginStage.Authenticating
  ) {
    webViewRef?.goBack()
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LoginTopBar(
  isSwitchingChannel: Boolean,
  showCompleteAction: Boolean,
  isLoading: Boolean,
  onNavigateBack: () -> Unit,
  @Suppress("UNUSED_PARAMETER") onBackToMain: () -> Unit,
  onComplete: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Surface(
    color = colors.tray,
    border = BorderStroke(1.dp, colors.border),
  ) {
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      StageKeyButton(
        contentDescription = "Kembali",
        onClick = onNavigateBack,
        size = 38.dp,
        shape = SonanceStageTokens.shapes.orb,
      ) {
        Icon(painterResource(R.drawable.arrow_back), contentDescription = null, modifier = Modifier.size(18.dp))
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
          text = "OTENTIKASI YOUTUBE MUSIC",
          style = SonanceStageTokens.type.microTag,
          color = colors.accent,
        )
        Text(
          text = if (isSwitchingChannel) "Ganti Channel YouTube" else "Masuk ke YouTube Music",
          style = SonanceStageTokens.type.stageTitle,
          color = colors.inkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (showCompleteAction) {
        StageActionButton(
          label = "Selesaikan",
          onClick = onComplete,
          enabled = !isLoading,
          disabledReason = if (isLoading) "Memuat..." else null,
          tone = StageButtonTone.Primary,
          minHeight = 36.dp,
          shape = SonanceStageTokens.shapes.tag,
        )
      }
    }
  }
}

@Composable
private fun ChannelSelectionBanner() {
  val colors = SonanceStageTokens.colors
  Surface(color = colors.tray, border = BorderStroke(1.dp, colors.border)) {
    Box(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(14.dp)) {
      StageStatusStrip(
        message = "Pilih channel yang ingin dipakai di halaman YouTube Music, lalu ketuk Selesaikan.",
      )
    }
  }
}

@Composable
private fun LoginStageStatusCard(
  stage: LoginStage,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  Surface(
    color = colors.tray.copy(alpha = 0.96f),
    shape = SonanceStageTokens.shapes.sleeve,
    border = BorderStroke(1.dp, colors.borderStrong),
    shadowElevation = 10.dp,
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      CircularProgressIndicator(
        modifier = Modifier.size(20.dp),
        strokeWidth = 2.dp,
        color = colors.accent,
      )
      Text(
        text =
          if (stage == LoginStage.CheckingAccounts) "Memeriksa akun YouTube…"
          else "Menyimpan sesi YouTube Music…",
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
      )
    }
  }
}

@Composable
private fun LoginErrorCard(
  error: String,
  modifier: Modifier = Modifier,
  onRetry: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Surface(
    color = colors.tray,
    shape = SonanceStageTokens.shapes.stageHero,
    border = BorderStroke(1.dp, colors.error.copy(alpha = 0.55f)),
    shadowElevation = 10.dp,
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      StageStatusStrip(message = error, isError = true)
      StageActionButton(
        label = stringResource(R.string.retry),
        onClick = onRetry,
        tone = StageButtonTone.Primary,
        minHeight = 42.dp,
      )
    }
  }
}

@Composable
private fun AccountChannelPickerDialog(
  accounts: List<YouTubeAccountEntry>,
  selectedAccount: YouTubeAccountEntry?,
  onSelectAccount: (YouTubeAccountEntry) -> Unit,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  DefaultDialog(
    onDismiss = onDismiss,
    title = { Text("Pilih Channel YouTube") },
    buttons = {
      StageActionButton(
        label = stringResource(android.R.string.cancel),
        onClick = onDismiss,
        tone = StageButtonTone.Ghost,
        minHeight = 40.dp,
        shape = SonanceStageTokens.shapes.tag,
      )
      StageActionButton(
        label = "Lanjutkan",
        onClick = onConfirm,
        enabled = selectedAccount != null,
        disabledReason = if (selectedAccount == null) "Pilih satu channel" else null,
        tone = StageButtonTone.Primary,
        minHeight = 40.dp,
        shape = SonanceStageTokens.shapes.tag,
      )
    },
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text =
          "Akun Google ini memiliki lebih dari satu channel. Pilih channel yang akan dipakai di YouTube Music.",
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
      )
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        accounts.forEach { account ->
          AccountChannelRow(
            account = account,
            isSelected = selectedAccount == account,
            onSelect = { onSelectAccount(account) },
          )
        }
      }
    }
  }
}

@Composable
private fun AccountChannelRow(
  account: YouTubeAccountEntry,
  isSelected: Boolean,
  onSelect: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  StageSurfaceRow(
    selected = isSelected,
    onClick = onSelect,
    shape = SonanceStageTokens.shapes.row,
  ) {
    if (!account.thumbnailUrl.isNullOrBlank()) {
      AsyncImage(
        model = account.thumbnailUrl,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(36.dp).clip(CircleShape),
      )
      Spacer(Modifier.width(10.dp))
    }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = account.name,
        style = SonanceStageTokens.type.labelStrong,
        color = if (isSelected) colors.accent else colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      val detail = account.channelHandle ?: account.byline
      if (!detail.isNullOrBlank()) {
        Text(
          text = detail,
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun LoginWebViewContainer(
  initialUrl: String,
  popupWebViews: MutableSet<WebView>,
  onWebViewCreated: (WebView) -> Unit,
  onLoadingChanged: (Boolean) -> Unit,
  onYouTubeMusicHostChanged: (Boolean) -> Unit,
  onPageFinished: (String?) -> Unit,
  onError: (String) -> Unit,
) {
  AndroidView(
    modifier = Modifier.fillMaxSize(),
    factory = { webViewContext ->
      WebView(webViewContext).apply {
        val webView = this
        onWebViewCreated(webView)
        CookieManager.getInstance().apply {
          setAcceptCookie(true)
          setAcceptThirdPartyCookies(webView, true)
          flush()
        }
        settings.configureForLogin(WebSettings.getDefaultUserAgent(webViewContext))

        webViewClient =
          object : WebViewClient() {
            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
              super.onPageStarted(view, url, favicon)
              onLoadingChanged(true)
            }

            override fun onPageFinished(view: WebView, url: String?) {
              onLoadingChanged(false)
              onPageFinished(url)
            }

            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
              super.doUpdateVisitedHistory(view, url, isReload)
              url?.toUri()?.let { uri -> onYouTubeMusicHostChanged(uri.isYouTubeMusicHost()) }
            }

            override fun onReceivedError(
              view: WebView,
              request: WebResourceRequest?,
              error: WebResourceError,
            ) {
              super.onReceivedError(view, request, error)
              if (request?.isForMainFrame != true) return
              Timber.e("LoginScreen WebView error: ${error.description} (${error.errorCode})")
              onError("Halaman gagal dimuat (${error.description})")
            }

            override fun shouldOverrideUrlLoading(
              view: WebView,
              request: WebResourceRequest,
            ): Boolean {
              if (!request.isForMainFrame) return false
              val action =
                loginNavigationAction(request.url.toString(), request.url.scheme, isPopup = false)
              if (action == LoginNavigationAction.BLOCK) {
                Timber.w("LoginScreen: blocked navigation to ${request.url.host}")
              }
              return action != LoginNavigationAction.LOAD_IN_CURRENT_WEBVIEW
            }
          }

        webChromeClient = createPopupWebChromeClient(popupWebViews)
        onLoadingChanged(true)
        loadUrl(initialUrl)
      }
    },
  )
}

private fun createPopupWebChromeClient(popupWebViews: MutableSet<WebView>): WebChromeClient =
  object : WebChromeClient() {
    override fun onCreateWindow(
      view: WebView,
      isDialog: Boolean,
      isUserGesture: Boolean,
      resultMsg: Message,
    ): Boolean {
      val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false

      fun disposePopup(popup: WebView) {
        view.post { if (popupWebViews.remove(popup)) popup.disposeLoginWebView() }
      }

      fun routePopupUrl(popup: WebView, url: String, scheme: String?): Boolean =
        when (loginNavigationAction(url, scheme, isPopup = true)) {
          LoginNavigationAction.LOAD_IN_CURRENT_WEBVIEW -> false
          LoginNavigationAction.LOAD_IN_MAIN_WEBVIEW -> {
            view.loadUrl(url)
            disposePopup(popup)
            true
          }
          LoginNavigationAction.BLOCK -> {
            disposePopup(popup)
            true
          }
        }

      val popup =
        WebView(view.context).apply {
          settings.configureForLogin(view.settings.userAgentString)
          webViewClient =
            object : WebViewClient() {
              override fun onPageStarted(popupView: WebView, url: String?, favicon: Bitmap?) {
                super.onPageStarted(popupView, url, favicon)
                url?.let { routePopupUrl(popupView, it, it.toUri().scheme) }
              }

              override fun shouldOverrideUrlLoading(
                popupView: WebView,
                request: WebResourceRequest,
              ): Boolean {
                if (!request.isForMainFrame) return false
                return routePopupUrl(popupView, request.url.toString(), request.url.scheme)
              }
            }
        }
      popupWebViews += popup
      transport.webView = popup
      resultMsg.sendToTarget()
      return true
    }
  }

private suspend fun extractCapturedAuthData(webView: WebView?): CapturedAuthData? {
  val view = webView ?: return null
  val rawCookie =
    withContext(Dispatchers.Main) {
      val cm = CookieManager.getInstance()
      cm.flush()
      val musicCookie = cm.getCookie(YOUTUBE_MUSIC_HOME)
      val currentCookie = view.url?.let(cm::getCookie)
      musicCookie?.takeIf(::hasSupportedYouTubeAuthCookie)
        ?: currentCookie?.takeIf(::hasSupportedYouTubeAuthCookie)
        ?: musicCookie
        ?: currentCookie
    }
  val cookie = rawCookie?.let(::sanitizeCookieString).orEmpty()
  if (!hasSupportedYouTubeAuthCookie(cookie)) {
    Timber.w("LoginScreen: auth cookie missing SAPISID/__Secure-*PAPISID")
    return null
  }

  var visitorData: String? = null
  var dataSyncId: String? = null
  var authUser: String? = null

  withTimeoutOrNull(5_000L) {
    repeat(10) { attempt ->
      visitorData =
        view.evalJsString(
          "(window.yt && window.yt.config_) ? window.yt.config_.VISITOR_DATA : null"
        )
      dataSyncId =
        view.evalJsString("(window.yt && window.yt.config_) ? window.yt.config_.DATASYNC_ID : null")
      authUser =
        view.evalJsString(
          "(window.yt && window.yt.config_) ? String(window.yt.config_.SESSION_INDEX ?? '') : null"
        )
      if (!visitorData.isNullOrBlank()) return@withTimeoutOrNull
      if (attempt < 9) delay(250L)
    }
  }

  val resolvedVisitor =
    visitorData?.takeIf { it.isNotBlank() }
      ?: withContext(Dispatchers.IO) { YouTube.visitorData().getOrNull() }
      ?: return null

  return CapturedAuthData(
    cookie = cookie,
    visitorData = resolvedVisitor,
    dataSyncId = dataSyncId?.let(::sanitizeDataSyncId).orEmpty(),
    authUser = sanitizeAuthUser(authUser),
  )
}

private suspend fun resolveAvailableAccounts(
  authData: CapturedAuthData,
  isSwitchingChannel: Boolean,
): AccountResolution {
  val accounts =
    try {
      withTemporaryYouTubeSession(authData) { YouTube.accountsList().getOrDefault(emptyList()) }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Timber.w(e, "LoginScreen: accountsList failed, continuing with active account")
      emptyList()
    }

  Timber.d("LoginScreen: discovered ${accounts.size} YouTube accounts")
  return when {
    accounts.size > 1 -> AccountResolution.MultipleAccounts(accounts)
    isSwitchingChannel -> AccountResolution.BrowseChannelInWebView
    else -> {
      val resolvedSyncId =
        authData.dataSyncId.ifBlank {
          accounts.singleOrNull()?.selectionDataSyncId(authData.dataSyncId).orEmpty()
        }
      AccountResolution.ReadyToFinalize(authData.copy(dataSyncId = resolvedSyncId))
    }
  }
}

private suspend fun <T> withTemporaryYouTubeSession(
  authData: CapturedAuthData,
  block: suspend () -> T,
): T =
  withContext(Dispatchers.IO) {
    val prevCookie = YouTube.cookie
    val prevVisitor = YouTube.visitorData
    val prevDataSyncId = YouTube.dataSyncId
    val prevAuthUser = YouTube.authUser
    var keepSession = false
    try {
      YouTube.cookie = authData.cookie
      YouTube.visitorData = authData.visitorData
      YouTube.dataSyncId = authData.dataSyncId.ifBlank { null }
      YouTube.authUser = authData.authUser
      val result = block()
      keepSession = true
      result
    } finally {
      if (!keepSession) {
        YouTube.cookie = prevCookie
        YouTube.visitorData = prevVisitor
        YouTube.dataSyncId = prevDataSyncId
        YouTube.authUser = prevAuthUser
      }
    }
  }

private suspend fun persistYouTubeLogin(
  context: Context,
  authData: CapturedAuthData,
  webViewRef: WebView?,
): Result<String> {
  val prevCookie = YouTube.cookie
  val prevVisitor = YouTube.visitorData
  val prevDataSyncId = YouTube.dataSyncId
  val prevAuthUser = YouTube.authUser

  return try {
    val accountInfo =
      withContext(Dispatchers.IO) {
        YouTube.cookie = authData.cookie
        YouTube.visitorData = authData.visitorData
        YouTube.dataSyncId = authData.dataSyncId.ifBlank { null }
        YouTube.authUser = authData.authUser
        YouTube.accountInfo().getOrThrow()
      }

    withContext(Dispatchers.IO) {
      val existingJson = context.dataStore.get(SavedAccountsKey, "[]")
      val existingAccounts = runCatching {
        Json.decodeFromString<List<AccountData>>(existingJson)
      }
        .getOrDefault(emptyList())
        .toMutableList()

      val newAccount =
        AccountData(
          name = accountInfo.name,
          email = accountInfo.email.orEmpty(),
          channelHandle = accountInfo.channelHandle.orEmpty(),
          cookie = authData.cookie,
          visitorData = authData.visitorData,
          dataSyncId = authData.dataSyncId,
          avatarUrl = accountInfo.thumbnailUrl.orEmpty(),
        )
      existingAccounts.removeAll { it.name == newAccount.name && it.email == newAccount.email }
      existingAccounts.add(newAccount)

      context.dataStore.edit { prefs ->
        prefs[InnerTubeCookieKey] = authData.cookie
        prefs[VisitorDataKey] = authData.visitorData
        prefs[DataSyncIdKey] = authData.dataSyncId
        prefs[InnerTubeAuthUserKey] = authData.authUser
        prefs[AccountNameKey] = accountInfo.name
        prefs[AccountEmailKey] = accountInfo.email.orEmpty()
        prefs[AccountChannelHandleKey] = accountInfo.channelHandle.orEmpty()
        prefs[SavedAccountsKey] = Json.encodeToString(existingAccounts)
      }

      InnerTubeXResolver.onSessionChanged()
    }

    withContext(Dispatchers.Main) {
      webViewRef?.apply {
        stopLoading()
        clearHistory()
        clearCache(true)
        clearFormData()
      }
    }
    Result.success(accountInfo.name)
  } catch (e: CancellationException) {
    YouTube.cookie = prevCookie
    YouTube.visitorData = prevVisitor
    YouTube.dataSyncId = prevDataSyncId
    YouTube.authUser = prevAuthUser
    throw e
  } catch (e: Exception) {
    YouTube.cookie = prevCookie
    YouTube.visitorData = prevVisitor
    YouTube.dataSyncId = prevDataSyncId
    YouTube.authUser = prevAuthUser
    Timber.e(e, "LoginScreen: validateAndSaveCredentials failed")
    Result.failure(e)
  }
}

private fun android.net.Uri.isYouTubeMusicHost(): Boolean =
  scheme == "https" && host.equals("music.youtube.com", ignoreCase = true)

private fun resolveAbsoluteYouTubeUrl(url: String): String =
  when {
    url.startsWith("http://") || url.startsWith("https://") -> url
    url.startsWith("/") -> "$YOUTUBE_MUSIC_HOME$url"
    else -> "$YOUTUBE_MUSIC_HOME/$url"
  }

private fun isTrustedYouTubeLoginUrl(value: String): Boolean {
  val url = runCatching { Url(value) }.getOrNull() ?: return false
  if (url.protocol.name != "https" || url.port != 443 || url.user != null || url.password != null) {
    return false
  }
  val host = url.host.lowercase()
  return host == "youtube.com" ||
    host.endsWith(".youtube.com") ||
    host == "google.com" ||
    host.endsWith(".google.com") ||
    REGIONAL_GOOGLE_ACCOUNTS.matches(host) ||
    SUPPORTED_AUX_GOOGLE_HOSTS.any { root -> host == root || host.endsWith(".$root") }
}

private fun loginNavigationAction(
  url: String,
  scheme: String?,
  isPopup: Boolean,
): LoginNavigationAction =
  when {
    isPopup && url.equals("about:blank", ignoreCase = true) ->
      LoginNavigationAction.LOAD_IN_CURRENT_WEBVIEW
    scheme.equals("https", ignoreCase = true) && isTrustedYouTubeLoginUrl(url) ->
      if (isPopup) LoginNavigationAction.LOAD_IN_MAIN_WEBVIEW
      else LoginNavigationAction.LOAD_IN_CURRENT_WEBVIEW
    else -> LoginNavigationAction.BLOCK
  }

@SuppressLint("SetJavaScriptEnabled")
private fun WebSettings.configureForLogin(userAgent: String) {
  javaScriptEnabled = true
  domStorageEnabled = true
  databaseEnabled = true
  mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
  allowFileAccess = false
  allowContentAccess = false
  setSupportZoom(true)
  builtInZoomControls = true
  displayZoomControls = false
  cacheMode = WebSettings.LOAD_DEFAULT
  javaScriptCanOpenWindowsAutomatically = true
  setSupportMultipleWindows(true)
  userAgentString = userAgent
}

private fun WebView.disposeLoginWebView() {
  stopLoading()
  (parent as? ViewGroup)?.removeView(this)
  removeAllViews()
  destroy()
}

private suspend fun WebView.evalJsString(expression: String): String? =
  withContext(Dispatchers.Main) {
    suspendCancellableCoroutine { cont ->
      evaluateJavascript(expression) { raw ->
        if (!cont.isActive) return@evaluateJavascript
        val parsed =
          raw
            ?.trim()
            ?.takeUnless { it.isEmpty() || it == "null" || it == "undefined" }
            ?.let { token ->
              if (token.startsWith("\"") && token.endsWith("\"") && token.length >= 2) {
                runCatching { Json.decodeFromString<String>(token) }
                  .getOrElse { _ -> token.removeSurrounding("\"") }
              } else {
                token
              }
            }
            ?.takeUnless { it.isBlank() || it == "null" || it == "undefined" }
        cont.resume(parsed)
      }
    }
  }

private fun sanitizeAuthUser(authUser: String?): String =
  authUser.orEmpty().filter { it.isDigit() }.ifBlank { "0" }
