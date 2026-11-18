package echo.music.iad1tya.ui.screens.settings

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.viewinterop.AndroidView
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.component.TextFieldDialog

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
        title = { Text("Discord Login") },
        navigationIcon = {
          IconButton(onClick = onDismiss) {
            Icon(painterResource(R.drawable.close), contentDescription = "Close")
          }
        },
        actions = {
          TextButton(onClick = { showManualDialog = true }) {
            Text("Input Token")
          }
        }
      )
    }
  ) { paddingValues ->
    AndroidView(
      modifier = Modifier
        .fillMaxSize()
        .padding(paddingValues),
      factory = { context ->
        WebView(context).apply {
          layoutParams =
            android.view.ViewGroup.LayoutParams(
              android.view.ViewGroup.LayoutParams.MATCH_PARENT,
              android.view.ViewGroup.LayoutParams.MATCH_PARENT
            )
          settings.javaScriptEnabled = true
          settings.domStorageEnabled = true
          settings.databaseEnabled = true
          settings.allowFileAccess = false
          settings.allowContentAccess = false
          settings.loadWithOverviewMode = true
          settings.useWideViewPort = true
          settings.userAgentString =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

          addJavascriptInterface(
            object : Any() {
              @JavascriptInterface
              fun onToken(token: String?) {
                if (!token.isNullOrBlank() && token != "null" && token != "undefined") {
                  val cleanToken = token.replace("\"", "").trim()
                  if (cleanToken.length >= 24) {
                    post { onTokenExtracted(cleanToken) }
                  }
                }
              }
            },
            "DiscordInterface"
          )

          webChromeClient = WebChromeClient()
          webViewClient =
            object : WebViewClient() {
              override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?,
              ): WebResourceResponse? {
                val headers = request?.requestHeaders
                val auth = headers?.get("Authorization") ?: headers?.get("authorization")
                if (!auth.isNullOrBlank()) {
                  val clean = auth.removePrefix("Bearer ").removePrefix("Bot ").trim().removeSurrounding("\"")
                  if (clean.length >= 24 && !clean.contains("undefined") && !clean.contains("null")) {
                    view?.post { onTokenExtracted(clean) }
                  }
                }
                return super.shouldInterceptRequest(view, request)
              }

              private fun injectTokenExtractor(view: WebView?) {
                view?.evaluateJavascript(
                  """
                  (function() {
                    if (window.__discordTokenHooked) return;
                    window.__discordTokenHooked = true;

                    function report(t) {
                      if (t && typeof t === 'string' && t.length >= 24 && t !== 'null' && t !== 'undefined') {
                        var clean = t.replace(/^(Bearer|Bot)\s+/i, '').replace(/"/g, '').trim();
                        if (clean.length >= 24) {
                          DiscordInterface.onToken(clean);
                        }
                      }
                    }

                    // 1. Hook fetch
                    var origFetch = window.fetch;
                    if (origFetch) {
                      window.fetch = function(url, init) {
                        try {
                          if (init && init.headers) {
                            var auth = null;
                            if (init.headers instanceof Headers) {
                              auth = init.headers.get('Authorization') || init.headers.get('authorization');
                            } else if (typeof init.headers === 'object') {
                              auth = init.headers['Authorization'] || init.headers['authorization'];
                            }
                            report(auth);
                          }
                        } catch(e) {}
                        return origFetch.apply(this, arguments).then(function(res) {
                          try {
                            if (url && (typeof url === 'string') && (url.indexOf('/api/v9/auth/login') !== -1 || url.indexOf('/api/v9/auth/mfa') !== -1)) {
                              res.clone().json().then(function(d) {
                                if (d && d.token) report(d.token);
                              }).catch(function(){});
                            }
                          } catch(e) {}
                          return res;
                        });
                      };
                    }

                    // 2. Hook XMLHttpRequest
                    var origSet = XMLHttpRequest.prototype.setRequestHeader;
                    XMLHttpRequest.prototype.setRequestHeader = function(h, v) {
                      if (h && h.toLowerCase() === 'authorization') {
                        report(v);
                      }
                      return origSet.apply(this, arguments);
                    };

                    // 3. Inspect IndexedDB
                    try {
                      var req = window.indexedDB.open('keyval-store');
                      req.onsuccess = function() {
                        try {
                          var db = req.result;
                          if (db.objectStoreNames.contains('keyval')) {
                            var tx = db.transaction('keyval', 'readonly');
                            var getReq = tx.objectStore('keyval').get('token');
                            getReq.onsuccess = function() {
                              report(getReq.result);
                            };
                          }
                        } catch(e) {}
                      };
                    } catch(e) {}
                  })();
                  """.trimIndent(),
                  null
                )
              }

              override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                injectTokenExtractor(view)
              }

              override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                injectTokenExtractor(view)
              }
            }
          loadUrl("https://discord.com/login")
        }
      },
      update = { webView -> }
    )
  }

  if (showManualDialog) {
    TextFieldDialog(
      initialTextFieldValue = TextFieldValue(""),
      title = { Text("Discord Token") },
      placeholder = { Text("Paste your Discord token here") },
      onDone = { token ->
        showManualDialog = false
        val cleanToken = token.trim()
        if (cleanToken.length >= 24) {
          onTokenExtracted(cleanToken)
        }
      },
      onDismiss = { showManualDialog = false },
      singleLine = true,
      isInputValid = { it.trim().length >= 24 }
    )
  }
}
