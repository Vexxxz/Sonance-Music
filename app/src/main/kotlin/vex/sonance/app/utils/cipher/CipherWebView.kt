package vex.sonance.app.utils.cipher

import android.content.Context
import android.os.Build
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.RequiresApi
import java.io.File
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import timber.log.Timber

/**
 * Sandboxed WebView wrapper that loads YouTube's `player.js` with injected export hooks and runs
 * signature deobfuscation and `n`-parameter transformation via [CipherBridge].
 */
class CipherWebView
private constructor(
  context: Context,
  private val sigInfo: FunctionNameExtractor.SigFunctionInfo?,
  private val nFuncInfo: FunctionNameExtractor.NFunctionInfo?,
  initContinuation: Continuation<CipherWebView>,
) {
  private val webView = WebView(context)

  private var initContinuation: Continuation<CipherWebView>? = initContinuation
  private val sigSlot = RequestSlot<String>()
  private val nSlot = RequestSlot<String>()

  /**
   * Single-shot continuation slot with an id-checked take. `arm()` returns the request id the JS
   * call must echo back; `takeIfCurrent(id)` ignores late callbacks from superseded requests;
   * `takeAny()` clears pending work on renderer-gone/timeout paths.
   */
  private class RequestSlot<T> {
    private var continuation: Continuation<T>? = null
    private var requestId = 0

    @Synchronized
    fun arm(cont: Continuation<T>): Int {
      continuation = cont
      return ++requestId
    }

    @Synchronized
    fun takeIfCurrent(id: Int): Continuation<T>? =
      if (id == requestId) continuation.also { continuation = null } else null

    @Synchronized fun takeAny(): Continuation<T>? = continuation.also { continuation = null }
  }

  /**
   * Set once the WebView's renderer process has died or timed out. A dead instance cannot be reused
   * and must be discarded and recreated.
   */
  @Volatile
  var isDead: Boolean = false
    private set

  @Volatile private var destroyed = false

  @Volatile
  var nFunctionAvailable: Boolean = false
    private set

  @Volatile
  var sigFunctionAvailable: Boolean = false
    private set

  @Volatile
  var discoveredNFuncName: String? = null
    private set

  @Volatile
  var usingHardcodedMode: Boolean = false
    private set

  init {
    Timber.tag(TAG).d("Initializing CipherWebView...")
    Timber.tag(TAG)
      .d(
        "  sigInfo: name=${sigInfo?.name}, constantArg=${sigInfo?.constantArg}, hardcoded=${sigInfo?.isHardcoded}"
      )
    Timber.tag(TAG)
      .d(
        "  nFuncInfo: name=${nFuncInfo?.name}, arrayIdx=${nFuncInfo?.arrayIndex}, hardcoded=${nFuncInfo?.isHardcoded}"
      )

    configureWebViewSettings()
    webView.addJavascriptInterface(this, JS_INTERFACE)
    webView.webChromeClient = createWebChromeClient()
    webView.webViewClient = createWebViewClient()
    Timber.tag(TAG).d("WebView settings configured")
  }

  private fun configureWebViewSettings() {
    val settings = webView.settings
    @Suppress("SetJavaScriptEnabled")
    settings.javaScriptEnabled = true
    settings.allowFileAccess = true
    @Suppress("DEPRECATION")
    settings.allowFileAccessFromFileURLs = true
    settings.blockNetworkLoads = true
  }

  private fun createWebChromeClient(): WebChromeClient =
    object : WebChromeClient() {
      override fun onConsoleMessage(m: ConsoleMessage): Boolean {
        val msg = m.message()
        val src = "${m.sourceId()}:${m.lineNumber()}"

        when (m.messageLevel()) {
          ConsoleMessage.MessageLevel.ERROR -> {
            if (!msg.contains("is not defined")) {
              Timber.tag(TAG).e("JS ERROR: $msg at $src")
            }
          }
          ConsoleMessage.MessageLevel.WARNING -> Timber.tag(TAG).w("JS WARN: $msg at $src")
          else -> Timber.tag(TAG).v("JS LOG: $msg")
        }
        return super.onConsoleMessage(m)
      }
    }

  private fun createWebViewClient(): WebViewClient =
    object : WebViewClient() {
      @RequiresApi(Build.VERSION_CODES.O)
      override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
        val didCrash = runCatching { detail.didCrash() }.getOrNull()
        Timber.tag(TAG).e("=== RENDER PROCESS GONE === didCrash=$didCrash")
        onRendererGone("WebView render process gone (didCrash=$didCrash)")
        return true
      }
    }

  private fun onRendererGone(reason: String) {
    isDead = true
    val e = CipherRendererGoneException(reason)
    takeInitContinuation()?.resumeSafely { it.resumeWithException(e) }
    sigSlot.takeAny()?.resumeSafely { it.resumeWithException(e) }
    nSlot.takeAny()?.resumeSafely { it.resumeWithException(e) }
    destroyWebView()
  }

  @Synchronized
  private fun takeInitContinuation(): Continuation<CipherWebView>? = initContinuation.also {
    initContinuation = null
  }

  private inline fun <T> T.resumeSafely(block: (T) -> Unit) {
    runCatching { block(this) }
  }

  private fun loadPreparedPlayerJs(cacheDir: File) {
    usingHardcodedMode = sigInfo?.isHardcoded == true || nFuncInfo?.isHardcoded == true

    val html = buildDiscoveryHtml()
    Timber.tag(TAG).d("Discovery HTML built (${html.length} chars)")

    webView.loadDataWithBaseURL(
      "file://${cacheDir.absolutePath}/",
      html,
      "text/html",
      "utf-8",
      null,
    )
    Timber.tag(TAG).d("WebView loading started...")
  }

  private fun buildDiscoveryHtml(): String =
    """<!DOCTYPE html>
<html><head><script>
function deobfuscateSig(funcName, constantArg, obfuscatedSig, reqId) {
    CipherBridge.logDebug("deobfuscateSig called: funcName=" + funcName + ", constantArg=" + constantArg + ", sigLen=" + obfuscatedSig.length + ", reqId=" + reqId);

    try {
        var func = window._cipherSigFunc;
        CipherBridge.logDebug("window._cipherSigFunc type: " + typeof func + ", length: " + (func ? func.length : "N/A"));

        if (typeof func !== 'function') {
            CipherBridge.onSigError(reqId, "Sig func not found on window (type: " + typeof func + ")");
            return;
        }

        var result;
        if (func.length === 1) {
            CipherBridge.logDebug("Calling wrapped sig func with just sig (func.length=1)");
            result = func(obfuscatedSig);
        } else if (constantArg !== null && constantArg !== undefined) {
            CipherBridge.logDebug("Calling sig func with constantArg: " + constantArg);
            result = func(constantArg, obfuscatedSig);
        } else {
            CipherBridge.logDebug("Calling sig func without constantArg");
            result = func(obfuscatedSig);
        }

        if (result === undefined || result === null) {
            CipherBridge.onSigError(reqId, "Function returned null/undefined");
            return;
        }

        CipherBridge.logDebug("Sig result type: " + typeof result + ", length: " + String(result).length);
        CipherBridge.onSigResult(reqId, String(result));
    } catch (error) {
        CipherBridge.onSigError(reqId, error + "\n" + (error.stack || ""));
    }
}

function transformN(nValue, reqId) {
    CipherBridge.logDebug("transformN called: nValue=" + nValue + ", reqId=" + reqId);

    try {
        var func = window._nTransformFunc;
        CipherBridge.logDebug("window._nTransformFunc type: " + typeof func);

        if (typeof func !== 'function') {
            CipherBridge.onNError(reqId, "N-transform func not available (type: " + typeof func + ")");
            return;
        }

        var result = func(nValue);
        CipherBridge.logDebug("N-transform raw result: " + (result ? String(result).substring(0, 50) : "null/undefined"));

        if (result === undefined || result === null) {
            CipherBridge.onNError(reqId, "N-transform returned null/undefined");
            return;
        }

        var resultStr = String(result);
        CipherBridge.logDebug("N-transform result: length=" + resultStr.length + ", value=" + resultStr.substring(0, 30));
        CipherBridge.onNResult(reqId, resultStr);
    } catch (error) {
        CipherBridge.onNError(reqId, error + "\n" + (error.stack || ""));
    }
}

function discoverAndInit() {
    CipherBridge.logDebug("========== DISCOVERY AND INIT ==========");

    var nFuncName = "";
    var sigFuncName = "";
    var info = "";

    if (typeof window._cipherSigFunc === 'function') {
        sigFuncName = "exported_sig_func";
        CipherBridge.logDebug("Signature function found on window._cipherSigFunc");
    } else {
        CipherBridge.logDebug("WARNING: window._cipherSigFunc not available (type=" + typeof window._cipherSigFunc + ")");
    }

    if (typeof window._nTransformFunc === 'function') {
        CipherBridge.logDebug("Testing exported window._nTransformFunc...");
        try {
            var testInput = "KdrqFlzJXl9EcCwlmEy";
            var testResult = window._nTransformFunc(testInput);

            CipherBridge.logDebug("N-func test input: " + testInput);
            CipherBridge.logDebug("N-func test result: " + (testResult ? String(testResult).substring(0, 50) : "null"));

            if (typeof testResult === 'string' && testResult !== testInput && testResult.length >= 5) {
                if (/^[a-zA-Z0-9_-]+$/.test(testResult)) {
                    nFuncName = "exported_n_func";
                    info = "export_valid,test=" + testResult.substring(0, 20);
                    CipherBridge.logDebug("N-function VALID: " + testResult);
                } else {
                    info = "export_bad_chars:" + testResult.substring(0, 20);
                    CipherBridge.logDebug("N-function has invalid characters");
                    window._nTransformFunc = null;
                }
            } else {
                info = "export_bad_result:type=" + typeof testResult + ",eq=" + (testResult === testInput);
                CipherBridge.logDebug("N-function test failed: " + info);
                window._nTransformFunc = null;
            }
        } catch(e) {
            info = "export_threw:" + e;
            CipherBridge.logDebug("N-function threw exception: " + e);
            window._nTransformFunc = null;
        }
    } else {
        CipherBridge.logDebug("window._nTransformFunc not exported, trying brute force discovery...");
    }

    if (!nFuncName) {
        try {
            var testInput = "T2Xw3pWQ_Wk0xbOg";
            var keys = Object.getOwnPropertyNames(window);
            var tested = 0;
            var candidates = [];
            var skipped = 0;

            CipherBridge.logDebug("Brute force: scanning " + keys.length + " window properties");

            for (var i = 0; i < keys.length; i++) {
                try {
                    var key = keys[i];
                    if (key.startsWith("webkit") || key.startsWith("on") ||
                        key === "CipherBridge" || key === "_cipherSigFunc" ||
                        key === "_nTransformFunc" || key === "window" || key === "self") {
                        skipped++;
                        continue;
                    }

                    var fn = window[key];
                    if (typeof fn !== 'function') continue;

                    if (fn.length !== 1) continue;

                    tested++;
                    var result = fn(testInput);

                    if (typeof result === 'string' && result !== testInput && result.length >= 5) {
                        if (/^[a-zA-Z0-9_-]+$/.test(result)) {
                            candidates.push({
                                name: key,
                                result: result.substring(0, 30),
                                len: result.length
                            });

                            if (!nFuncName) {
                                window._nTransformFunc = fn;
                                nFuncName = key;
                                CipherBridge.logDebug("N-function discovered: " + key + " -> " + result.substring(0, 30));
                            }
                        }
                    }
                } catch(e) {
                }
            }

            info = "brute_force:tested=" + tested + "/skipped=" + skipped + "/total=" + keys.length;
            if (candidates.length > 0) {
                info += ",candidates=" + candidates.length;
                CipherBridge.logDebug("Candidates found: " + JSON.stringify(candidates.slice(0, 5)));
            }
        } catch(e) {
            info = "brute_force_error:" + e;
            CipherBridge.logDebug("Brute force failed: " + e);
        }
    }

    CipherBridge.logDebug("Discovery complete:");
    CipherBridge.logDebug("  sigFuncName=" + sigFuncName);
    CipherBridge.logDebug("  nFuncName=" + nFuncName);
    CipherBridge.logDebug("  info=" + info);

    CipherBridge.onDiscoveryDone(sigFuncName, nFuncName, info);
    CipherBridge.onPlayerJsLoaded();
}
</script>
<script src="player.js"
    onload="discoverAndInit()"
    onerror="CipherBridge.onPlayerJsError('Failed to load player.js from file')">
</script>
</head><body></body></html>"""

  @JavascriptInterface
  fun logDebug(message: String) {
    Timber.tag(TAG).d("JS: $message")
  }

  @JavascriptInterface
  fun onDiscoveryDone(sigFuncName: String, nFuncName: String, info: String) {
    Timber.tag(TAG).d("=== DISCOVERY COMPLETE ===")
    Timber.tag(TAG).d("Sig function: ${sigFuncName.ifEmpty { "NOT FOUND" }}")
    Timber.tag(TAG).d("N function: ${nFuncName.ifEmpty { "NOT FOUND" }}")
    Timber.tag(TAG).d("Info: $info")

    sigFunctionAvailable = sigFuncName.isNotEmpty()
    if (nFuncName.isNotEmpty()) {
      discoveredNFuncName = nFuncName
      nFunctionAvailable = true
      Timber.tag(TAG).d("N-function AVAILABLE: $nFuncName")
    } else {
      Timber.tag(TAG).e("N-function NOT AVAILABLE")
      nFunctionAvailable = false
    }
  }

  @JavascriptInterface
  fun onNDiscoveryDone(funcName: String, info: String) {
    Timber.tag(TAG).d("Legacy onNDiscoveryDone: funcName=$funcName, info=$info")
    if (funcName.isNotEmpty()) {
      discoveredNFuncName = funcName
      nFunctionAvailable = true
    }
  }

  @JavascriptInterface
  fun onPlayerJsLoaded() {
    Timber.tag(TAG).d("=== PLAYER.JS LOAD COMPLETE ===")
    Timber.tag(TAG).d("sigFunctionAvailable=$sigFunctionAvailable")
    Timber.tag(TAG).d("nFunctionAvailable=$nFunctionAvailable")
    Timber.tag(TAG).d("discoveredNFuncName=$discoveredNFuncName")
    Timber.tag(TAG).d("usingHardcodedMode=$usingHardcodedMode")

    takeInitContinuation()?.resumeSafely { it.resume(this) }
  }

  @JavascriptInterface
  fun onPlayerJsError(error: String) {
    Timber.tag(TAG).e("=== PLAYER.JS LOAD FAILED ===")
    Timber.tag(TAG).e("Error: $error")
    takeInitContinuation()?.resumeSafely {
      it.resumeWithException(CipherException("Player JS load failed: $error"))
    }
  }

  suspend fun deobfuscateSignature(obfuscatedSig: String): String {
    Timber.tag(TAG).d("========== DEOBFUSCATE SIGNATURE ==========")
    Timber.tag(TAG).d("Input sig length: ${obfuscatedSig.length}")
    Timber.tag(TAG).d("Input sig preview: ${obfuscatedSig.take(50)}...")
    Timber.tag(TAG).d("sigInfo: name=${sigInfo?.name}, constantArg=${sigInfo?.constantArg}")

    if (sigInfo == null) {
      Timber.tag(TAG).e("Signature function info not available")
      throw CipherException("Signature function info not available")
    }
    throwIfDead()

    return try {
      withTimeout(EVAL_TIMEOUT_MS) {
        withContext(Dispatchers.Main) {
          suspendCancellableCoroutine { cont ->
            val requestId = sigSlot.arm(cont)
            val constArgJs = sigInfo.constantArg?.toString() ?: "null"
            val jsCall =
              "deobfuscateSig('${sigInfo.name}', $constArgJs, '${escapeJsString(obfuscatedSig)}', $requestId)"
            Timber.tag(TAG).d("Evaluating JS: ${jsCall.take(100)}...")
            webView.evaluateJavascript(jsCall, null)
          }
        }
      }
    } catch (_: TimeoutCancellationException) {
      Timber.tag(TAG)
        .e("Sig deobfuscation timed out after ${EVAL_TIMEOUT_MS}ms — treating renderer as gone")
      failAsRendererGone("Sig deobfuscation timed out after ${EVAL_TIMEOUT_MS}ms")
    }
  }

  @JavascriptInterface
  fun onSigResult(requestId: Int, result: String) {
    Timber.tag(TAG).d("========== SIGNATURE RESULT ==========")
    Timber.tag(TAG).d("Result length: ${result.length} (requestId=$requestId)")
    Timber.tag(TAG).d("Result preview: ${result.take(50)}...")
    sigSlot.takeIfCurrent(requestId)?.resumeSafely { it.resume(result) }
  }

  @JavascriptInterface
  fun onSigError(requestId: Int, error: String) {
    Timber.tag(TAG).e("========== SIGNATURE ERROR ==========")
    Timber.tag(TAG).e("Error: $error (requestId=$requestId)")
    sigSlot.takeIfCurrent(requestId)?.resumeSafely {
      it.resumeWithException(CipherException("Sig deobfuscation failed: $error"))
    }
  }

  suspend fun transformN(nValue: String): String {
    Timber.tag(TAG).d("========== N-TRANSFORM ==========")
    Timber.tag(TAG).d("Input n value: $nValue")
    Timber.tag(TAG).d("nFunctionAvailable: $nFunctionAvailable")
    Timber.tag(TAG).d("discoveredNFuncName: $discoveredNFuncName")

    if (!nFunctionAvailable) {
      Timber.tag(TAG).e("N-transform function not discovered")
      throw CipherException("N-transform function not discovered")
    }
    throwIfDead()

    return try {
      withTimeout(EVAL_TIMEOUT_MS) {
        withContext(Dispatchers.Main) {
          suspendCancellableCoroutine { cont ->
            val requestId = nSlot.arm(cont)
            val jsCall = "transformN('${escapeJsString(nValue)}', $requestId)"
            Timber.tag(TAG).d("Evaluating JS: $jsCall")
            webView.evaluateJavascript(jsCall, null)
          }
        }
      }
    } catch (_: TimeoutCancellationException) {
      Timber.tag(TAG)
        .e("N-transform timed out after ${EVAL_TIMEOUT_MS}ms — treating renderer as gone")
      failAsRendererGone("N-transform timed out after ${EVAL_TIMEOUT_MS}ms")
    }
  }

  @JavascriptInterface
  fun onNResult(requestId: Int, result: String) {
    Timber.tag(TAG).d("========== N-TRANSFORM RESULT ==========")
    Timber.tag(TAG).d("Result: $result (requestId=$requestId)")
    Timber.tag(TAG).d("Result length: ${result.length}")
    nSlot.takeIfCurrent(requestId)?.resumeSafely { it.resume(result) }
  }

  @JavascriptInterface
  fun onNError(requestId: Int, error: String) {
    Timber.tag(TAG).e("========== N-TRANSFORM ERROR ==========")
    Timber.tag(TAG).e("Error: $error (requestId=$requestId)")
    nSlot.takeIfCurrent(requestId)?.resumeSafely {
      it.resumeWithException(CipherException("N-transform failed: $error"))
    }
  }

  private fun throwIfDead() {
    if (isDead) {
      throw CipherRendererGoneException(
        "CipherWebView renderer is gone — instance must be recreated"
      )
    }
  }

  private fun failAsRendererGone(reason: String): Nothing {
    isDead = true
    sigSlot.takeAny()
    nSlot.takeAny()
    throw CipherRendererGoneException(reason)
  }

  fun close() {
    Timber.tag(TAG).d("Closing CipherWebView...")
    destroyWebView()
    Timber.tag(TAG).d("CipherWebView closed")
  }

  private fun destroyWebView() {
    if (destroyed) return
    destroyed = true
    runCatching {
      webView.clearHistory()
      webView.clearCache(true)
      webView.loadUrl("about:blank")
      webView.onPause()
      webView.removeAllViews()
      webView.destroy()
    }
      .onFailure { Timber.tag(TAG).w("WebView teardown threw: $it") }
  }

  private fun escapeJsString(s: String): String =
    s.replace("\\", "\\\\")
      .replace("'", "\\'")
      .replace("\"", "\\\"")
      .replace("\n", "\\n")
      .replace("\r", "\\r")
      .replace("\t", "\\t")

  companion object {
    private const val TAG = "Sonance_CipherWebView"
    private const val JS_INTERFACE = "CipherBridge"
    private const val CREATE_TIMEOUT_MS = 30_000L
    private const val EVAL_TIMEOUT_MS = 15_000L

    private fun buildSigExportStatement(sigInfo: FunctionNameExtractor.SigFunctionInfo?): String? {
      if (sigInfo == null) return null
      sigInfo.jsExpression?.let { rawExpr ->
        val expr = rawExpr.replace("INPUT", "sig")
        Timber.tag(TAG).d("Sig: expression-based export: $expr")
        return "window._cipherSigFunc = function(sig) { try { return $expr; } catch(e) { return null; } };"
      }

      val sigFuncName = sigInfo.name
      val sigConstArgs = sigInfo.constantArgs
      val preprocessFunc = sigInfo.preprocessFunc
      val preprocessArgs = sigInfo.preprocessArgs

      return when {
        !sigConstArgs.isNullOrEmpty() &&
          preprocessFunc != null &&
          !preprocessArgs.isNullOrEmpty() -> {
          val mainArgsStr = sigConstArgs.joinToString(", ")
          val prepArgsStr = preprocessArgs.joinToString(", ")
          Timber.tag(TAG)
            .d("Sig wrapper: $sigFuncName($mainArgsStr, $preprocessFunc($prepArgsStr, sig))")
          "window._cipherSigFunc = function(sig) { return $sigFuncName($mainArgsStr, $preprocessFunc($prepArgsStr, sig)); };"
        }
        !sigConstArgs.isNullOrEmpty() -> {
          val argsStr = sigConstArgs.joinToString(", ")
          Timber.tag(TAG).d("Sig function needs wrapper with constant args: $argsStr")
          "window._cipherSigFunc = function(sig) { return $sigFuncName($argsStr, sig); };"
        }
        else -> {
          if (sigInfo.isHardcoded) {
            Timber.tag(TAG).d("Will export sig function $sigFuncName in hardcoded mode (legacy)")
          }
          "window._cipherSigFunc = typeof $sigFuncName !== 'undefined' ? $sigFuncName : null;"
        }
      }
    }

    private fun buildNExportStatement(nFuncInfo: FunctionNameExtractor.NFunctionInfo?): String? {
      if (nFuncInfo == null) return null
      nFuncInfo.jsExpression?.let { rawExpr ->
        val expr = rawExpr.replace("INPUT", "n")
        Timber.tag(TAG).d("N: expression-based export: ${expr.take(80)}")
        return "window._nTransformFunc = function(n) { try { return $expr; } catch(e) { return n; } };"
      }

      val nFuncName = nFuncInfo.name
      val nConstArgs = nFuncInfo.constantArgs
      return if (!nConstArgs.isNullOrEmpty()) {
        val argsStr = nConstArgs.joinToString(", ")
        Timber.tag(TAG).d("N-function needs wrapper with constant args: $argsStr")
        "window._nTransformFunc = function(n) { return $nFuncName($argsStr, n); };"
      } else {
        val nExpr = nFuncInfo.arrayIndex?.let { "$nFuncName[$it]" } ?: nFuncName
        "window._nTransformFunc = typeof $nFuncName !== 'undefined' ? $nExpr : null;"
      }
    }

    private fun buildModifiedPlayerJsImpl(
      playerJs: String,
      sigInfo: FunctionNameExtractor.SigFunctionInfo?,
      nFuncInfo: FunctionNameExtractor.NFunctionInfo?,
    ): String {
      val isHardcoded = sigInfo?.isHardcoded == true || nFuncInfo?.isHardcoded == true

      Timber.tag(TAG).d("=== PREPARING PLAYER.JS FOR WEBVIEW ===")
      Timber.tag(TAG).d("Player.js size: ${playerJs.length} chars")
      Timber.tag(TAG).d("Export mode: ${if (isHardcoded) "HARDCODED" else "EXTRACTED"}")
      Timber.tag(TAG).d("Sig function: ${sigInfo?.name} (constantArg=${sigInfo?.constantArg})")
      Timber.tag(TAG).d("N function: ${nFuncInfo?.name} (arrayIdx=${nFuncInfo?.arrayIndex})")

      val exports =
        listOfNotNull(buildSigExportStatement(sigInfo), buildNExportStatement(nFuncInfo))
      Timber.tag(TAG).d("Export statements: ${exports.size}")
      exports.forEachIndexed { idx, stmt ->
        Timber.tag(TAG).v("  Export[$idx]: ${stmt.take(80)}...")
      }

      if (exports.isEmpty()) {
        Timber.tag(TAG).w("No exports to inject")
        return playerJs
      }

      val exportCode = "; " + exports.joinToString(" ")
      val modified = playerJs.replace("})(_yt_player);", "$exportCode })(_yt_player);")
      return if (modified == playerJs) {
        Timber.tag(TAG).w("Export injection point '})(_yt_player);' not found, appending exports")
        "$playerJs\n$exportCode"
      } else {
        Timber.tag(TAG).d("Exports injected into IIFE closure")
        modified
      }
    }

    suspend fun create(
      context: Context,
      playerJs: String,
      sigInfo: FunctionNameExtractor.SigFunctionInfo?,
      nFuncInfo: FunctionNameExtractor.NFunctionInfo? = null,
    ): CipherWebView {
      Timber.tag(TAG).d("=== CREATING CIPHER WEBVIEW ===")
      Timber.tag(TAG).d("playerJs size: ${playerJs.length} chars")
      Timber.tag(TAG).d("sigInfo: $sigInfo")
      Timber.tag(TAG).d("nFuncInfo: $nFuncInfo")

      val cacheDir =
        withContext(Dispatchers.IO) {
          val modifiedJs = buildModifiedPlayerJsImpl(playerJs, sigInfo, nFuncInfo)
          val dir = File(context.cacheDir, "cipher").apply { mkdirs() }
          val playerJsFile = File(dir, "player.js")
          playerJsFile.writeText(modifiedJs)
          Timber.tag(TAG)
            .d(
              "Player.js written to cache: ${playerJsFile.absolutePath} (${modifiedJs.length} chars)"
            )
          dir
        }

      var created: CipherWebView? = null
      try {
        return withTimeout(CREATE_TIMEOUT_MS) {
          withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
              val wv = CipherWebView(context, sigInfo, nFuncInfo, cont)
              created = wv
              wv.loadPreparedPlayerJs(cacheDir)
            }
          }
        }
      } catch (_: TimeoutCancellationException) {
        Timber.tag(TAG)
          .e(
            "CipherWebView init timed out after ${CREATE_TIMEOUT_MS}ms — treating renderer as gone"
          )
        destroyQuietly(created)
        throw CipherRendererGoneException(
          "CipherWebView init timed out after ${CREATE_TIMEOUT_MS}ms"
        )
      } catch (e: Exception) {
        destroyQuietly(created)
        throw e
      }
    }

    private suspend fun destroyQuietly(wv: CipherWebView?) {
      if (wv == null) return
      withContext(NonCancellable + Dispatchers.Main) {
        wv.isDead = true
        wv.takeInitContinuation()
        wv.destroyWebView()
      }
    }
  }
}

class CipherException(message: String) : Exception(message)

/**
 * The cipher WebView's render process died (kernel OOM kill, crash) or stopped responding. The
 * instance is unusable; callers must drop it and decide whether recreating is worth it (see
 * [RendererRecoveryPolicy]).
 */
class CipherRendererGoneException(message: String) : Exception(message)
