package vex.sonance.app.generate

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import vex.sonance.app.constants.LastFMUsernameKey
import vex.sonance.app.db.daos.SongPlayStatsDao
import vex.sonance.app.db.daos.TasteProfileDao
import vex.sonance.app.db.entities.TasteProfileEntity
import vex.sonance.app.utils.lastfm.LastFmTasteApi

data class TasteProfile(
  val topArtistNames: List<String>,
  val topTrackKeys: List<String>,
  val topGenres: List<String>,
  val fetchedAtMillis: Long,
)

const val TASTE_PROFILE_TTL_MILLIS = 60L * 60 * 1000 // 1 hour

/**
 * Provides cached user taste profiles backed by in-memory cache, Room persistence, Last.fm remote
 * lookup, and local listening history fallback.
 */
@Singleton
open class TasteProfileProvider
@Inject
constructor(
  private val tasteProfileDao: TasteProfileDao,
  private val lastFmTasteApi: LastFmTasteApi,
  private val dataStore: DataStore<Preferences>,
  private val songPlayStatsDao: SongPlayStatsDao,
) {
  private val mutex = Mutex()
  @Volatile private var inMemoryCache: TasteProfile? = null

  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
  }

  open suspend fun get(forceRefresh: Boolean = false): TasteProfile? =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        val now = System.currentTimeMillis()

        if (!forceRefresh) {
          readFreshMemoryCache(now)?.let {
            return@withLock it
          }
          readDatabaseCache(now, allowStale = false)?.let {
            inMemoryCache = it
            return@withLock it
          }
        }

        fetchRemoteProfile(now)?.let { profile ->
          inMemoryCache = profile
          persistProfile(profile, now)
          return@withLock profile
        }

        readDatabaseCache(now, allowStale = true)?.let {
          inMemoryCache = it
          return@withLock it
        }

        buildLocalHistoryFallback(now)?.also { inMemoryCache = it }
      }
    }

  suspend fun clear() =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        inMemoryCache = null
        try {
          tasteProfileDao.clear()
        } catch (e: Exception) {
          Timber.e(e, "Failed to clear taste profile")
        }
      }
    }

  private fun readFreshMemoryCache(now: Long): TasteProfile? = inMemoryCache?.takeIf {
    (now - it.fetchedAtMillis) < TASTE_PROFILE_TTL_MILLIS
  }

  private suspend fun readDatabaseCache(now: Long, allowStale: Boolean): TasteProfile? {
    return try {
      val dbEntity = tasteProfileDao.get() ?: return null
      if (!allowStale && (now - dbEntity.updatedAtMillis) >= TASTE_PROFILE_TTL_MILLIS) return null
      dbEntity.toTasteProfile()
    } catch (e: Exception) {
      if (!allowStale) Timber.d(e, "Error reading taste profile from database")
      null
    }
  }

  private suspend fun fetchRemoteProfile(now: Long): TasteProfile? {
    val username = runCatching {
      dataStore.data.map { it[LastFMUsernameKey] }.first()
    }
      .getOrNull()
      ?.trim()
      .orEmpty()
    if (username.isBlank()) return null

    return try {
      coroutineScope {
        val artistsDeferred = async { lastFmTasteApi.getUserTopArtists(username, limit = 30) }
        val tracksDeferred = async { lastFmTasteApi.getUserTopTracks(username, limit = 50) }
        val tagsDeferred = async { lastFmTasteApi.getUserTopTags(username, limit = 15) }

        val artistsResult = artistsDeferred.await()
        val tracksResult = tracksDeferred.await()
        val tagsResult = tagsDeferred.await()

        if (!artistsResult.isSuccess && !tracksResult.isSuccess && !tagsResult.isSuccess) {
          return@coroutineScope null
        }

        val fetchedArtists = artistsResult.getOrNull().orEmpty().map { it.trim().lowercase() }
        val fetchedTracks =
          tracksResult.getOrNull().orEmpty().map { trackKeyOf(it.name, it.artist) }
        val fetchedGenres = tagsResult.getOrNull().orEmpty().map { it.name.trim().lowercase() }

        if (fetchedArtists.isEmpty() && fetchedTracks.isEmpty()) return@coroutineScope null

        TasteProfile(
          topArtistNames = fetchedArtists,
          topTrackKeys = fetchedTracks,
          topGenres = fetchedGenres,
          fetchedAtMillis = now,
        )
      }
    } catch (e: Exception) {
      Timber.d(e, "Last.fm taste fetch failed for $username")
      null
    }
  }

  private suspend fun persistProfile(profile: TasteProfile, now: Long) {
    try {
      tasteProfileDao.upsert(
        TasteProfileEntity(
          id = 1,
          topArtistsJson = json.encodeToString(profile.topArtistNames),
          topTracksJson = json.encodeToString(profile.topTrackKeys),
          topGenresJson = json.encodeToString(profile.topGenres),
          confidence = 1.0f,
          updatedAtMillis = now,
        )
      )
    } catch (e: Exception) {
      Timber.e(e, "Failed to persist taste profile to database")
    }
  }

  private suspend fun buildLocalHistoryFallback(now: Long): TasteProfile? {
    val thirtyDaysAgo = now - 30L * 86_400_000L
    val localStats = songPlayStatsDao.mostPlayedSince(thirtyDaysAgo, limit = 50)
    if (localStats.isEmpty()) return null
    return TasteProfile(
      topArtistNames = localStats.map { it.artist.trim().lowercase() }.distinct(),
      topTrackKeys = localStats.map { it.trackKey },
      topGenres = emptyList(),
      fetchedAtMillis = now,
    )
  }

  private fun TasteProfileEntity.toTasteProfile(): TasteProfile =
    TasteProfile(
      topArtistNames = decodeJsonStringList(topArtistsJson).map { it.lowercase() },
      topTrackKeys = decodeJsonStringList(topTracksJson),
      topGenres = decodeJsonStringList(topGenresJson).map { it.lowercase() },
      fetchedAtMillis = updatedAtMillis,
    )

  private fun decodeJsonStringList(raw: String): List<String> = runCatching {
    json.decodeFromString<List<String>>(raw)
  }
    .getOrDefault(emptyList())
}
