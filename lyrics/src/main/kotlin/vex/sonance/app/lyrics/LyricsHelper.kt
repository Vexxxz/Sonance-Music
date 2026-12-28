package vex.sonance.app.lyrics

import android.content.Context
import android.util.LruCache
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import vex.sonance.app.constants.LyricsProviderOrderKey
import vex.sonance.app.db.entities.LyricsEntity.Companion.LYRICS_NOT_FOUND
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.playback.LyricsWithProvider
import vex.sonance.app.utils.NetworkConnectivityObserver
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.app.utils.reportException

/**
 * Coordinates priority-ordered lyrics lookup and in-flight request deduplication across providers.
 */
class LyricsHelper
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val networkConnectivity: NetworkConnectivityObserver,
) {
  private val cache = LruCache<String, List<LyricsResult>>(MAX_CACHE_SIZE)
  private val inFlightRequests = ConcurrentHashMap<String, Deferred<LyricsWithProvider>>()
  private val fetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var currentLyricsJob: Job? = null

  suspend fun getLyrics(mediaMetadata: MediaMetadata): LyricsWithProvider {
    currentLyricsJob?.cancel()

    cache.get(mediaMetadata.id)?.firstOrNull()?.let { cached ->
      return LyricsWithProvider(cached.lyrics, cached.providerName)
    }

    if (!isNetworkAvailable()) {
      return LyricsWithProvider(LYRICS_NOT_FOUND, UNKNOWN_PROVIDER)
    }

    // Shared fetches live in fetchScope so cancelling one caller on track change
    // does not abort other observers awaiting the same track.
    val created =
      fetchScope.async(start = CoroutineStart.LAZY) { fetchFirstSyncedLyrics(mediaMetadata) }
    val existing = inFlightRequests.putIfAbsent(mediaMetadata.id, created)
    val shared =
      existing
        ?: created.also { deferred ->
          deferred.invokeOnCompletion { inFlightRequests.remove(mediaMetadata.id, created) }
          deferred.start()
        }
    if (existing != null) created.cancel()
    return shared.await()
  }

  suspend fun getAllLyrics(
    mediaId: String,
    songTitle: String,
    songArtists: String,
    duration: Int,
    album: String? = null,
    callback: (LyricsResult) -> Unit,
  ) {
    currentLyricsJob?.cancel()

    val cacheKey = "${songArtists.trim()}-${songTitle.trim()}-$duration".replace(" ", "").lowercase()
    cache.get(cacheKey)?.let { cached ->
      cached.forEach(callback)
      return
    }

    if (!isNetworkAvailable()) return

    val collected = CopyOnWriteArrayList<LyricsResult>()
    val providers = resolveLyricsProviders()
    val job =
      CoroutineScope(SupervisorJob()).launch {
        providers
          .map { provider ->
            launch {
              try {
                provider.getAllLyrics(mediaId, songTitle, songArtists, duration, album) { lyrics ->
                  val result = LyricsResult(provider.name, lyrics)
                  collected += result
                  callback(result)
                }
              } catch (e: CancellationException) {
                throw e
              } catch (e: Exception) {
                reportException(e)
              }
            }
          }
          .joinAll()
        if (collected.isNotEmpty()) {
          cache.put(cacheKey, collected.toList())
        }
      }

    currentLyricsJob = job
    job.join()
  }

  fun cancelCurrentLyricsJob() {
    currentLyricsJob?.cancel()
    currentLyricsJob = null
  }

  private fun isNetworkAvailable(): Boolean =
    try {
      networkConnectivity.isCurrentlyConnected()
    } catch (_: Exception) {
      true
    }

  private fun resolveLyricsProviders(): List<LyricsProvider> {
    val orderString = context.dataStore[LyricsProviderOrderKey].orEmpty()
    return LyricsProviderRegistry.orderedProviderNames(orderString)
      .mapNotNull(LyricsProviderRegistry::getProviderByName)
      .filter { it.isEnabled(context) }
  }

  private suspend fun fetchFirstSyncedLyrics(mediaMetadata: MediaMetadata): LyricsWithProvider {
    val providers = resolveLyricsProviders()
    if (providers.isEmpty()) return LyricsWithProvider(LYRICS_NOT_FOUND, UNKNOWN_PROVIDER)

    return coroutineScope {
      val outcomes = ConcurrentHashMap<String, ProviderOutcome>()
      val lyricsByProvider = ConcurrentHashMap<String, String>()
      val wordSyncedProviders = ConcurrentHashMap.newKeySet<String>()
      val notifications = Channel<Unit>(providers.size)
      val order = providers.map { it.name }

      providers.forEach { provider ->
        launch {
          val usable =
            fetchLyricsFromProvider(provider, mediaMetadata)?.takeIf {
              it != LYRICS_NOT_FOUND && it.isNotBlank()
            }
          if (usable == null) {
            outcomes[provider.name] = ProviderOutcome.FAILED
          } else {
            lyricsByProvider[provider.name] = usable
            val hasWords = LyricsUtils.hasWordSyncedLyrics(usable)
            if (hasWords) wordSyncedProviders.add(provider.name)
            outcomes[provider.name] =
              if (hasWords || LyricsUtils.hasSyncedLyrics(usable)) ProviderOutcome.SYNCED
              else ProviderOutcome.UNSYNCED
          }
          notifications.send(Unit)
        }
      }

      var syncReadyAtMs: Long? = null
      while (true) {
        val bestWordNow = order.firstOrNull { it in wordSyncedProviders }
        val currentChoice = chooseSyncedPreferred(order, outcomes)

        if (bestWordNow != null) {
          val bestWordIdx = order.indexOf(bestWordNow)
          val hasHigherPendingWordProvider =
            order.take(bestWordIdx).any { it in WORD_CAPABLE_PROVIDERS && outcomes[it] == null }
          if (!hasHigherPendingWordProvider) {
            val lyrics = lyricsByProvider[bestWordNow] ?: break
            coroutineContext.cancelChildren()
            cache.put(mediaMetadata.id, listOf(LyricsResult(bestWordNow, lyrics)))
            return@coroutineScope LyricsWithProvider(lyrics, bestWordNow)
          }
          if (syncReadyAtMs == null) syncReadyAtMs = System.currentTimeMillis()
          val remaining = WORD_SYNC_GRACE_MS - (System.currentTimeMillis() - syncReadyAtMs)
          if (remaining <= 0L) {
            val resolved = order.firstOrNull { it in wordSyncedProviders } ?: bestWordNow
            val lyrics = lyricsByProvider[resolved] ?: break
            coroutineContext.cancelChildren()
            cache.put(mediaMetadata.id, listOf(LyricsResult(resolved, lyrics)))
            return@coroutineScope LyricsWithProvider(lyrics, resolved)
          }
          val signal = withTimeoutOrNull(remaining) { notifications.receiveCatching().getOrNull() }
          if (signal == null) {
            val resolved = order.firstOrNull { it in wordSyncedProviders } ?: bestWordNow
            val lyrics = lyricsByProvider[resolved] ?: break
            coroutineContext.cancelChildren()
            cache.put(mediaMetadata.id, listOf(LyricsResult(resolved, lyrics)))
            return@coroutineScope LyricsWithProvider(lyrics, resolved)
          }
          continue
        }

        when (currentChoice) {
          is ProviderChoice.Selected -> {
            val isSyncedChoice = outcomes[currentChoice.name] == ProviderOutcome.SYNCED
            val hasPendingWordCapable =
              order.any { it in WORD_CAPABLE_PROVIDERS && outcomes[it] == null }
            if (!isSyncedChoice || !hasPendingWordCapable) {
              val lyrics = lyricsByProvider[currentChoice.name] ?: break
              coroutineContext.cancelChildren()
              cache.put(mediaMetadata.id, listOf(LyricsResult(currentChoice.name, lyrics)))
              return@coroutineScope LyricsWithProvider(lyrics, currentChoice.name)
            }
            if (syncReadyAtMs == null) syncReadyAtMs = System.currentTimeMillis()
            val remaining = WORD_SYNC_GRACE_MS - (System.currentTimeMillis() - syncReadyAtMs)
            if (remaining <= 0L) {
              val lyrics = lyricsByProvider[currentChoice.name] ?: break
              coroutineContext.cancelChildren()
              cache.put(mediaMetadata.id, listOf(LyricsResult(currentChoice.name, lyrics)))
              return@coroutineScope LyricsWithProvider(lyrics, currentChoice.name)
            }
            val signal = withTimeoutOrNull(remaining) { notifications.receiveCatching().getOrNull() }
            if (signal == null) {
              val resolved =
                order.firstOrNull { it in wordSyncedProviders } ?: currentChoice.name
              val lyrics = lyricsByProvider[resolved] ?: lyricsByProvider[currentChoice.name] ?: break
              coroutineContext.cancelChildren()
              cache.put(mediaMetadata.id, listOf(LyricsResult(resolved, lyrics)))
              return@coroutineScope LyricsWithProvider(lyrics, resolved)
            }
          }
          ProviderChoice.None ->
            return@coroutineScope LyricsWithProvider(LYRICS_NOT_FOUND, UNKNOWN_PROVIDER)
          ProviderChoice.Pending -> {
            if (order.all { outcomes.containsKey(it) }) break
            notifications.receiveCatching().getOrNull() ?: break
          }
        }
      }

      LyricsWithProvider(LYRICS_NOT_FOUND, UNKNOWN_PROVIDER)
    }
  }

  /**
   * Selects the highest-priority provider with synced lyrics first, waiting on earlier pending
   * providers rather than settling early on an unsynced result. Falls back to the highest-priority
   * unsynced result once all providers finish without synced lyrics.
   */
  private fun chooseSyncedPreferred(
    order: List<String>,
    outcomes: Map<String, ProviderOutcome>,
  ): ProviderChoice {
    for (name in order) {
      when (outcomes[name]) {
        null -> return ProviderChoice.Pending
        ProviderOutcome.SYNCED -> return ProviderChoice.Selected(name)
        ProviderOutcome.UNSYNCED,
        ProviderOutcome.FAILED -> continue
      }
    }
    val unsyncedFallback = order.firstOrNull { outcomes[it] == ProviderOutcome.UNSYNCED }
    return if (unsyncedFallback != null) ProviderChoice.Selected(unsyncedFallback)
    else ProviderChoice.None
  }

  private suspend fun fetchLyricsFromProvider(
    provider: LyricsProvider,
    mediaMetadata: MediaMetadata,
  ): String? =
    withTimeoutOrNull(PROVIDER_TIMEOUT_MS) {
      try {
        provider
          .getLyrics(
            mediaMetadata.id,
            mediaMetadata.title,
            mediaMetadata.artists.joinToString { it.name },
            mediaMetadata.duration,
            mediaMetadata.album?.title,
          )
          .getOrElse { error ->
            if (error is CancellationException) throw error
            reportException(error)
            null
          }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        reportException(e)
        null
      }
    }

  companion object {
    private const val MAX_CACHE_SIZE = 20
    private const val PROVIDER_TIMEOUT_MS = 7_500L
    private const val WORD_SYNC_GRACE_MS = 1_500L
    private val WORD_CAPABLE_PROVIDERS =
      setOf("YouLyPlus", "Paxsenix", "Unison", "BetterLyrics", "SimpMusic")
    private const val UNKNOWN_PROVIDER = "Unknown"
  }
}

data class LyricsResult(
  val providerName: String,
  val lyrics: String,
)
