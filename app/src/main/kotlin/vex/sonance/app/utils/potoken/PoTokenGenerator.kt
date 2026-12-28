package vex.sonance.app.utils.potoken

import android.webkit.CookieManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import vex.sonance.app.utils.cipher.CipherDeobfuscator

/**
 * Generates and caches BotGuard Proof-of-Origin (PoToken) values using a sandboxed [PoTokenWebView]
 * with timeout and bad-WebView fallback protection.
 */
class PoTokenGenerator {
  private val TAG = "PoTokenGenerator"

  private val webViewSupported by lazy { runCatching { CookieManager.getInstance() }.isSuccess }
  private var webViewBadImpl = false

  private val webPoTokenGenLock = Mutex()
  private var webPoTokenSessionId: String? = null
  private var webPoTokenStreamingPot: String? = null
  private var webPoTokenGenerator: PoTokenWebView? = null

  fun initialize() {
    if (webViewBadImpl) return
    GlobalScope.launch(Dispatchers.Default) {
      // Keep Chromium WebView loading off the cold-start critical path.
      delay(3_000L)
      if (!webViewSupported || webViewBadImpl) return@launch
      withContext(Dispatchers.Main) {
        try {
          webPoTokenGenLock.withLock {
            if (webPoTokenGenerator == null) {
              Timber.tag(TAG).d("Pre-initializing PoTokenWebView in background...")
              val sessionId = "init-${System.currentTimeMillis()}"
              webPoTokenSessionId = sessionId
              val generator = PoTokenWebView.getNewPoTokenGenerator(CipherDeobfuscator.appContext)
              webPoTokenGenerator = generator
              webPoTokenStreamingPot = generator.generatePoToken(sessionId)
            }
          }
        } catch (e: Exception) {
          Timber.tag(TAG).e(e, "Failed to pre-initialize PoTokenWebView")
        }
      }
    }
  }

  fun getWebClientPoToken(videoId: String, sessionId: String): PoTokenResult? {
    Timber.tag(TAG).d("getWebClientPoToken called: videoId=$videoId, sessionId=$sessionId")
    if (!webViewSupported || webViewBadImpl) {
      Timber.tag(TAG)
        .d("WebView not available: supported=$webViewSupported, badImpl=$webViewBadImpl")
      return null
    }

    return try {
      Timber.tag(TAG)
        .d("Calling runBlocking to generate poToken (timeout=${POTOKEN_TIMEOUT_MS}ms)...")
      runBlocking {
        withTimeout(POTOKEN_TIMEOUT_MS) {
          getWebClientPoToken(videoId, sessionId, forceRecreate = false)
        }
      }
    } catch (_: TimeoutCancellationException) {
      Timber.tag(TAG)
        .w("poToken generation timed out after ${POTOKEN_TIMEOUT_MS}ms; proceeding without PoToken")
      cleanupAfterTimeout()
      null
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "poToken generation exception: ${e.javaClass.simpleName}: ${e.message}")
      when (e) {
        is BadWebViewException -> {
          Timber.tag(TAG).e(e, "Could not obtain poToken because WebView is broken")
          webViewBadImpl = true
          null
        }
        else -> throw e
      }
    }
  }

  private fun cleanupAfterTimeout() {
    GlobalScope.launch(Dispatchers.Default) {
      withTimeoutOrNull(2_000L) {
        webPoTokenGenLock.withLock {
          try {
            withTimeoutOrNull(1_500L) {
              withContext(Dispatchers.Main) { webPoTokenGenerator?.close() }
            }
          } catch (closeEx: Exception) {
            Timber.tag(TAG).e(closeEx, "Exception closing PoTokenWebView during timeout cleanup")
          }
          webPoTokenGenerator = null
          webPoTokenStreamingPot = null
          webPoTokenSessionId = null
        }
      }
    }
  }

  private companion object {
    const val POTOKEN_TIMEOUT_MS = 8_000L
  }

  private suspend fun getWebClientPoToken(
    videoId: String,
    sessionId: String,
    forceRecreate: Boolean,
  ): PoTokenResult {
    Timber.tag(TAG).d("Web poToken requested: videoId=$videoId, sessionId=$sessionId")

    val (poTokenGenerator, streamingPot, hasBeenRecreated) =
      webPoTokenGenLock.withLock {
        val shouldRecreate =
          forceRecreate ||
            webPoTokenGenerator == null ||
            webPoTokenGenerator!!.isExpired ||
            webPoTokenSessionId != sessionId

        if (shouldRecreate) {
          Timber.tag(TAG).d("Creating new PoTokenWebView (forceRecreate=$forceRecreate)")
          webPoTokenSessionId = sessionId
          withContext(Dispatchers.Main) { webPoTokenGenerator?.close() }

          val generator = PoTokenWebView.getNewPoTokenGenerator(CipherDeobfuscator.appContext)
          webPoTokenGenerator = generator
          // Streaming poToken must be generated once before any player token.
          webPoTokenStreamingPot = generator.generatePoToken(sessionId)
          Timber.tag(TAG).d("Streaming poToken generated for sessionId=${sessionId.take(20)}...")
        }

        Triple(webPoTokenGenerator!!, webPoTokenStreamingPot!!, shouldRecreate)
      }

    val playerPot =
      try {
        poTokenGenerator.generatePoToken(videoId)
      } catch (throwable: Throwable) {
        if (hasBeenRecreated) throw throwable
        Timber.tag(TAG).e(throwable, "Failed to obtain poToken, retrying")
        return getWebClientPoToken(videoId = videoId, sessionId = sessionId, forceRecreate = true)
      }

    Timber.tag(TAG)
      .d(
        "poToken generated successfully: session=${streamingPot.take(20)}..., video=${playerPot.take(20)}..."
      )

    // Both GVS (`pot=`) and WEB_REMIX PLAYER context bind to the session-scoped token.
    return PoTokenResult(
      playerRequestPoToken = streamingPot,
      streamingDataPoToken = streamingPot,
    )
  }
}
