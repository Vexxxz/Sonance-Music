package vex.sonance.app.ui.screens.settings

import android.annotation.SuppressLint
import android.net.Uri
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.Keep
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.viewinterop.AndroidView
import vex.sonance.app.R
import vex.sonance.app.ui.component.TextFieldDialog

private const val DISCORD_LOGIN_URL = "https://discord.com/login"
private const val DISCORD_DESKTOP_USER_AGENT =
  "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
private const val MIN_DISCORD_TOKEN_LENGTH = 24

private val ALLOWED_DISCORD_AUTH_DOMAINS =
  listOf(
    "discord.com",
    "discordapp.com",
    "discord.gg",
    "hcaptcha.com",
    "challenges.cloudflare.com",
  )

private val TOKEN_EXTRACTION_SCRIPT =
  """
  (function() {
      try {
          var iframe = document.createElement('iframe');
          document.head.append(iframe);
          var pd = Object.getOwnPropertyDescriptor(iframe.contentWindow, 'localStorage');
          iframe.remove();
          Object.defineProperty(window, 'localStorage', pd);
          var t = window.localStorage.getItem('token');
          if (t) {
              DiscordInterface.onToken(t);
          }
      } catch(e) {
          DiscordInterface.onToken(null);
      }
  })();
  """
    .trimIndent()

/** Embedded Discord login WebView with a manual token entry fallback for Rich Presence auth. */
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DiscordTokenWebView(
  onDismiss: () -> Unit,
  onTokenExtracted: (String) -> Unit,
) {
  var showManualDialog by remember { mutableStateOf(false) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(stringResource(R.string.discord_login_title)) },
        navigationIcon = {
          IconButton(onClick = onDismiss) {
            Icon(painterResource(R.drawable.close), contentDescription = null)
          }
        },
        actions = {
          TextButton(onClick = { showManualDialog = true }) {
            Text(stringResource(R.string.discord_input_token))
          }
        },
      )
    }
  ) { paddingValues ->
    AndroidView(
      modifier = Modifier.fillMaxSize().padding(paddingValues),
      factory = { context -> createDiscordLoginWebView(context, onTokenExtracted) },
      onRelease = { webView ->
        webView.stopLoading()
        webView.loadUrl("about:blank")
        webView.destroy()
      },
      update = { _ -> },
    )
  }

  if (showManualDialog) {
    TextFieldDialog(
      initialTextFieldValue = TextFieldValue(""),
      title = { Text("Discord Token") },
      placeholder = { Text("Paste your Discord token here") },
      onDone = { rawToken ->
        showManualDialog = false
        rawToken.trim().takeIf { it.length >= MIN_DISCORD_TOKEN_LENGTH }?.let(onTokenExtracted)
      },
      onDismiss = { showManualDialog = false },
      singleLine = true,
      isInputValid = { it.trim().length >= MIN_DISCORD_TOKEN_LENGTH },
    )
  }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createDiscordLoginWebView(
  context: android.content.Context,
  onTokenExtracted: (String) -> Unit,
): WebView {
  var tokenReported = false

  return WebView(context).apply {
    layoutParams =
      ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
      )
    with(settings) {
      javaScriptEnabled = true
      domStorageEnabled = true
      allowFileAccess = false
      allowContentAccess = false
      mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
      loadWithOverviewMode = true
      useWideViewPort = true
      userAgentString = DISCORD_DESKTOP_USER_AGENT
    }

    addJavascriptInterface(
      DiscordTokenBridge { rawToken ->
        if (tokenReported) return@DiscordTokenBridge
        val cleaned =
          rawToken
            ?.takeUnless { it == "null" || it == "undefined" }
            ?.replace("\"", "")
            ?.trim()
            ?.takeIf { it.isNotBlank() } ?: return@DiscordTokenBridge
        tokenReported = true
        post { onTokenExtracted(cleaned) }
      },
      "DiscordInterface",
    )

    webChromeClient = WebChromeClient()
    webViewClient =
      object : WebViewClient() {
        override fun shouldOverrideUrlLoading(
          view: WebView?,
          request: WebResourceRequest?,
        ): Boolean {
          val uri = request?.url ?: return true
          return !isAllowedDiscordAuthUri(uri)
        }

        override fun onPageFinished(view: WebView, url: String) {
          super.onPageFinished(view, url)
          if (!tokenReported) extractTokenIfLoggedIn(view, url)
        }

        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
          super.doUpdateVisitedHistory(view, url, isReload)
          if (!tokenReported) extractTokenIfLoggedIn(view, url)
        }
      }

    loadUrl(DISCORD_LOGIN_URL)
  }
}

private fun extractTokenIfLoggedIn(view: WebView?, url: String?) {
  if (view == null || url == null) return
  val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return
  val schemeOk = parsed.scheme.equals("https", ignoreCase = true)
  val host = parsed.host?.lowercase().orEmpty()
  val isDiscordHost = host == "discord.com" || host.endsWith(".discord.com")
  val path = parsed.path.orEmpty()
  if (schemeOk && isDiscordHost && (path.startsWith("/channels") || path.startsWith("/app"))) {
    view.evaluateJavascript(TOKEN_EXTRACTION_SCRIPT, null)
  }
}

@Keep
private class DiscordTokenBridge(private val onTokenReceived: (String?) -> Unit) {
  @Keep
  @JavascriptInterface
  fun onToken(token: String?) {
    onTokenReceived(token)
  }
}

private fun isAllowedDiscordAuthUri(uri: Uri): Boolean {
  if (!uri.scheme.equals("https", ignoreCase = true)) return false
  val host = uri.host?.lowercase() ?: return false
  return ALLOWED_DISCORD_AUTH_DOMAINS.any { domain -> host == domain || host.endsWith(".$domain") }
}
