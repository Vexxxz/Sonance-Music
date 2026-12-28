package vex.sonance.app.utils

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDateTime
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import vex.sonance.app.constants.DataSaverEnabledKey
import vex.sonance.app.constants.InnerTubeCookieKey
import vex.sonance.app.constants.LastFullSyncKey
import vex.sonance.app.constants.SYNC_COOLDOWN
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.ArtistEntity
import vex.sonance.app.db.entities.PlaylistEntity
import vex.sonance.app.db.entities.PlaylistSongMap
import vex.sonance.app.db.entities.SongEntity
import vex.sonance.app.extensions.isInternetConnected
import vex.sonance.app.extensions.isSyncEnabled
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.utils.completed
import vex.sonance.innertube.utils.hasSupportedYouTubeAuthCookie

sealed class SyncOperation {
  data object FullSync : SyncOperation()

  data object LikedSongs : SyncOperation()

  data object LibrarySongs : SyncOperation()

  data object UploadedSongs : SyncOperation()

  data object LikedAlbums : SyncOperation()

  data object UploadedAlbums : SyncOperation()

  data object ArtistsSubscriptions : SyncOperation()

  data object SavedPlaylists : SyncOperation()

  data object AutoSyncPlaylists : SyncOperation()

  data class SinglePlaylist(val browseId: String, val playlistId: String) : SyncOperation()

  data class LikeSong(val song: SongEntity) : SyncOperation()

  data object CleanupDuplicates : SyncOperation()

  data object ClearAllSynced : SyncOperation()
}

sealed class SyncStatus {
  data object Idle : SyncStatus()

  data object Syncing : SyncStatus()

  data class Error(val message: String) : SyncStatus()

  data object Completed : SyncStatus()
}

data class SyncState(
  val overallStatus: SyncStatus = SyncStatus.Idle,
  val likedSongs: SyncStatus = SyncStatus.Idle,
  val librarySongs: SyncStatus = SyncStatus.Idle,
  val uploadedSongs: SyncStatus = SyncStatus.Idle,
  val likedAlbums: SyncStatus = SyncStatus.Idle,
  val uploadedAlbums: SyncStatus = SyncStatus.Idle,
  val artists: SyncStatus = SyncStatus.Idle,
  val playlists: SyncStatus = SyncStatus.Idle,
  val currentOperation: String = "",
)

/**
 * Coordinates serialized background synchronization between the local [MusicDatabase] and the
 * authenticated YouTube Music library, exposing progress via [syncState].
 */
@Singleton
class SyncUtils
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val database: MusicDatabase,
) {
  private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
    if (throwable !is CancellationException) {
      Timber.e(throwable, "Sync coroutine exception")
    }
  }

  private val syncJob = SupervisorJob()
  private val syncScope = CoroutineScope(Dispatchers.IO + syncJob + exceptionHandler)

  private val syncChannel = Channel<SyncOperation>(Channel.BUFFERED)
  private var processingJob: Job? = null

  private val _syncState = MutableStateFlow(SyncState())
  val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

  companion object {
    private const val MAX_RETRIES = 3
    private const val INITIAL_RETRY_DELAY_MS = 1000L
    private const val DB_OPERATION_DELAY_MS = 50L
    private val PLAYLIST_COUNT_REGEX = Regex("""\d[\d\s,.]*""")
  }

  init {
    startProcessingQueue()
  }

  private fun startProcessingQueue() {
    processingJob = syncScope.launch {
      for (operation in syncChannel) {
        try {
          processOperation(operation)
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Timber.e(e, "Error processing sync operation: $operation")
        }
      }
    }
  }

  private suspend fun processOperation(operation: SyncOperation) {
    when (operation) {
      is SyncOperation.FullSync -> executeFullSync()
      is SyncOperation.LikedSongs -> executeSyncLikedSongs()
      is SyncOperation.LibrarySongs -> executeSyncLibrarySongs()
      is SyncOperation.UploadedSongs -> executeSyncUploadedSongs()
      is SyncOperation.LikedAlbums -> executeSyncLikedAlbums()
      is SyncOperation.UploadedAlbums -> executeSyncUploadedAlbums()
      is SyncOperation.ArtistsSubscriptions -> executeSyncArtistsSubscriptions()
      is SyncOperation.SavedPlaylists -> executeSyncSavedPlaylists()
      is SyncOperation.AutoSyncPlaylists -> executeSyncAutoSyncPlaylists()
      is SyncOperation.SinglePlaylist ->
        executeSyncPlaylist(operation.browseId, operation.playlistId)
      is SyncOperation.LikeSong -> executeLikeSong(operation.song)
      is SyncOperation.CleanupDuplicates -> executeCleanupDuplicatePlaylists()
      is SyncOperation.ClearAllSynced -> executeClearAllSyncedContent()
    }
  }

  private suspend fun <T> readPreferenceOrNull(key: Preferences.Key<T>): T? =
    try {
      context.dataStore.data
        .map { prefs ->
          try {
            prefs[key]
          } catch (_: Exception) {
            null
          }
        }
        .first()
    } catch (_: Exception) {
      null
    }

  private suspend fun isLoggedIn(): Boolean =
    try {
      hasSupportedYouTubeAuthCookie(readPreferenceOrNull(InnerTubeCookieKey))
    } catch (e: Exception) {
      Timber.e(e, "Error checking login status")
      false
    }

  private suspend fun requireLoggedIn(operationName: String): Boolean {
    if (isLoggedIn()) return true
    Timber.w("Skipping $operationName - user not logged in")
    return false
  }

  private suspend fun <T> withRetry(
    maxRetries: Int = MAX_RETRIES,
    initialDelay: Long = INITIAL_RETRY_DELAY_MS,
    block: suspend () -> T,
  ): Result<T> {
    var currentDelay = initialDelay
    repeat(maxRetries) { attempt ->
      try {
        return Result.success(block())
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Timber.w(e, "Attempt ${attempt + 1}/$maxRetries failed")
        if (attempt == maxRetries - 1) return Result.failure(e)
        delay(currentDelay)
        currentDelay *= 2
      }
    }
    return Result.failure(Exception("Max retries exceeded"))
  }

  private fun updateState(update: SyncState.() -> SyncState) {
    _syncState.value = _syncState.value.update()
  }

  private fun enqueue(operation: SyncOperation) {
    syncScope.launch { syncChannel.send(operation) }
  }

  fun performFullSync() = enqueue(SyncOperation.FullSync)

  suspend fun performFullSyncSuspend() {
    if (!requireLoggedIn("full sync")) return
    executeFullSync()
  }

  fun tryAutoSync() {
    syncScope.launch {
      if (!isLoggedIn()) {
        Timber.d("Skipping auto sync - user not logged in")
        return@launch
      }
      if (!context.isSyncEnabled() || !context.isInternetConnected()) return@launch
      if (readPreferenceOrNull(DataSaverEnabledKey) == true) {
        Timber.d("Skipping auto sync - Data Saver is active")
        return@launch
      }

      val lastSync = context.dataStore.get(LastFullSyncKey, 0L)
      val currentTime = LocalDateTime.now().toEpochSecond(ZoneOffset.UTC)
      if (lastSync > 0 && (currentTime - lastSync) < SYNC_COOLDOWN) return@launch

      syncChannel.send(SyncOperation.FullSync)
    }
  }

  fun runAllSyncs() = performFullSync()

  fun likeSong(s: SongEntity) = enqueue(SyncOperation.LikeSong(s))

  fun syncLikedSongs() = enqueue(SyncOperation.LikedSongs)

  fun syncLibrarySongs() = enqueue(SyncOperation.LibrarySongs)

  fun syncUploadedSongs() = enqueue(SyncOperation.UploadedSongs)

  fun syncLikedAlbums() = enqueue(SyncOperation.LikedAlbums)

  fun syncUploadedAlbums() = enqueue(SyncOperation.UploadedAlbums)

  fun syncArtistsSubscriptions() = enqueue(SyncOperation.ArtistsSubscriptions)

  fun syncSavedPlaylists() = enqueue(SyncOperation.SavedPlaylists)

  fun syncAutoSyncPlaylists() = enqueue(SyncOperation.AutoSyncPlaylists)

  fun syncPlaylist(browseId: String, playlistId: String) {
    syncScope.launch { executeSyncPlaylist(browseId, playlistId) }
  }

  fun syncAllAlbums() {
    syncScope.launch {
      syncChannel.send(SyncOperation.LikedAlbums)
      syncChannel.send(SyncOperation.UploadedAlbums)
    }
  }

  fun syncAllArtists() = enqueue(SyncOperation.ArtistsSubscriptions)

  fun cleanupDuplicatePlaylists() = enqueue(SyncOperation.CleanupDuplicates)

  fun clearAllSyncedContent() = enqueue(SyncOperation.ClearAllSynced)

  suspend fun syncLikedSongsSuspend() = executeSyncLikedSongs()

  suspend fun syncLibrarySongsSuspend() = executeSyncLibrarySongs()

  suspend fun syncUploadedSongsSuspend() = executeSyncUploadedSongs()

  suspend fun syncLikedAlbumsSuspend() = executeSyncLikedAlbums()

  suspend fun syncUploadedAlbumsSuspend() = executeSyncUploadedAlbums()

  suspend fun syncArtistsSubscriptionsSuspend() = executeSyncArtistsSubscriptions()

  suspend fun syncSavedPlaylistsSuspend() = executeSyncSavedPlaylists()

  suspend fun syncAutoSyncPlaylistsSuspend() = executeSyncAutoSyncPlaylists()

  suspend fun cleanupDuplicatePlaylistsSuspend() = executeCleanupDuplicatePlaylists()

  suspend fun clearAllSyncedContentSuspend() = executeClearAllSyncedContent()

  suspend fun syncAllAlbumsSuspend() {
    executeSyncLikedAlbums()
    executeSyncUploadedAlbums()
  }

  suspend fun syncAllArtistsSuspend() {
    executeSyncArtistsSubscriptions()
  }

  /**
   * Shared retry/error-reporting wrapper for library sync steps that fetch a [Result] from
   * [YouTube] and apply its payload to [database].
   */
  private suspend fun <T> runLibrarySync(
    actionLabel: String,
    syncingState: SyncState.() -> SyncState,
    errorState: SyncState.(String) -> SyncState,
    fetch: suspend () -> Result<T>,
    process: suspend (T) -> Unit,
  ) {
    updateState(syncingState)

    val retryResult = withRetry { fetch() }
    val innerResult = retryResult.getOrElse { e ->
      Timber.e(e, "Failed to sync $actionLabel after retries")
      updateState { errorState(e.message ?: "Unknown error") }
      return
    }

    val payload = innerResult.getOrElse { e ->
      Timber.e(e, "Failed to fetch $actionLabel from YouTube")
      updateState { errorState(e.message ?: "Unknown error") }
      return
    }

    try {
      process(payload)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Timber.e(e, "Error processing $actionLabel")
      updateState { errorState(e.message ?: "Unknown error") }
    }
  }

  private suspend fun recordLastFullSyncTimestamp() {
    context.dataStore.edit { settings ->
      settings[LastFullSyncKey] = LocalDateTime.now().toEpochSecond(ZoneOffset.UTC)
    }
  }

  private suspend fun executeFullSync() =
    withContext(Dispatchers.IO) {
      if (!requireLoggedIn("full sync")) return@withContext

      updateState {
        copy(overallStatus = SyncStatus.Syncing, currentOperation = "Starting full sync")
      }

      try {
        val steps: List<suspend () -> Unit> =
          listOf(
            ::executeSyncLikedSongs,
            ::executeSyncLibrarySongs,
            ::executeSyncUploadedSongs,
            ::executeSyncLikedAlbums,
            ::executeSyncUploadedAlbums,
            ::executeSyncArtistsSubscriptions,
            ::executeSyncSavedPlaylists,
            ::executeSyncAutoSyncPlaylists,
          )
        steps.forEachIndexed { index, step ->
          step()
          if (index < steps.lastIndex) delay(DB_OPERATION_DELAY_MS)
        }

        recordLastFullSyncTimestamp()
        updateState { copy(overallStatus = SyncStatus.Completed, currentOperation = "") }
        Timber.d("Full sync completed successfully")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Timber.e(e, "Error during full sync")
        updateState {
          copy(
            overallStatus = SyncStatus.Error(e.message ?: "Unknown error"),
            currentOperation = "",
          )
        }
      }
    }

  private suspend fun executeLikeSong(s: SongEntity) =
    withContext(Dispatchers.IO) {
      if (!requireLoggedIn("likeSong")) return@withContext

      withRetry { YouTube.likeVideo(s.id, s.liked) }
        .onFailure { e -> Timber.e(e, "Failed to like song on YouTube: ${s.id}") }
    }

  private suspend fun executeSyncLikedSongs() =
    withContext(Dispatchers.IO) {
      if (!requireLoggedIn("syncLikedSongs")) return@withContext

      runLibrarySync(
        actionLabel = "liked songs",
        syncingState = {
          copy(likedSongs = SyncStatus.Syncing, currentOperation = "Syncing liked songs")
        },
        errorState = { msg -> copy(likedSongs = SyncStatus.Error(msg)) },
        fetch = { YouTube.playlist("LM").completed() },
      ) { page ->
        val remoteSongs = page.songs
        val remoteIds = remoteSongs.map { it.id }.toSet()
        reconcileMissingLocalLikes(remoteIds)

        val now = LocalDateTime.now()
        remoteSongs.forEachIndexed { index, song ->
          upsertLikedSong(song, now.minusSeconds(index.toLong()))
        }

        updateState { copy(likedSongs = SyncStatus.Completed) }
        Timber.d("Synced ${remoteSongs.size} liked songs")
      }
    }

  private suspend fun reconcileMissingLocalLikes(remoteIds: Set<String>) {
    val localSongs = database.likedSongsByNameAsc().first()
    val lastSync = context.dataStore.get(LastFullSyncKey, 0L)

    localSongs
      .filterNot { it.id in remoteIds || it.song.isLocal }
      .forEach { song ->
        try {
          val likedDate = song.song.likedDate
          if (likedDate == null || likedDate.toEpochSecond(ZoneOffset.UTC) > lastSync) {
            withRetry { YouTube.likeVideo(song.id, true) }
              .onFailure { e -> Timber.e(e, "Failed to like song on YouTube: ${song.id}") }
          } else {
            database.update(song.song.localToggleLike())
          }
          delay(DB_OPERATION_DELAY_MS)
        } catch (e: Exception) {
          Timber.e(e, "Failed to update song: ${song.id}")
        }
      }
  }

  private suspend fun upsertLikedSong(song: SongItem, timestamp: LocalDateTime) {
    try {
      val dbSong = database.song(song.id).firstOrNull()
      val isVideoSong = song.isVideoSong
      database.transaction {
        if (dbSong == null) {
          insert(song.toMediaMetadata()) {
            it.copy(liked = true, likedDate = timestamp, isVideo = isVideoSong)
          }
        } else if (!dbSong.song.liked || dbSong.song.isVideo != isVideoSong) {
          val newLikedDate = if (!dbSong.song.liked) timestamp else dbSong.song.likedDate
          update(dbSong.song.copy(liked = true, likedDate = newLikedDate, isVideo = isVideoSong))
        }
      }
      delay(DB_OPERATION_DELAY_MS)
    } catch (e: Exception) {
      Timber.e(e, "Failed to process song: ${song.id}")
    }
  }

  private suspend fun executeSyncLibrarySongs() =
    withContext(Dispatchers.IO) {
      if (!requireLoggedIn("syncLibrarySongs")) return@withContext

      runLibrarySync(
        actionLabel = "library songs",
        syncingState = {
          copy(librarySongs = SyncStatus.Syncing, currentOperation = "Syncing library songs")
        },
        errorState = { msg -> copy(librarySongs = SyncStatus.Error(msg)) },
        fetch = { YouTube.library("FEmusic_liked_videos").completed() },
      ) { page ->
        val remoteSongs = page.items.filterIsInstance<SongItem>().reversed()
        val remoteIds = remoteSongs.map { it.id }.toSet()
        val localSongs = database.songsByNameAsc().first()

        localSongs
          .filterNot { it.id in remoteIds }
          .forEach { song ->
            try {
              database.update(song.song.toggleLibrary())
              delay(DB_OPERATION_DELAY_MS)
            } catch (e: Exception) {
              Timber.e(e, "Failed to update song: ${song.id}")
            }
          }

        remoteSongs.forEach { song ->
          try {
            val dbSong = database.song(song.id).firstOrNull()
            database.transaction {
              if (dbSong == null) {
                insert(song.toMediaMetadata()) { it.toggleLibrary() }
              } else if (dbSong.song.inLibrary == null) {
                update(dbSong.song.toggleLibrary())
              }
            }
            delay(DB_OPERATION_DELAY_MS)
          } catch (e: Exception) {
            Timber.e(e, "Failed to process song: ${song.id}")
          }
        }

        updateState { copy(librarySongs = SyncStatus.Completed) }
        Timber.d("Synced ${remoteSongs.size} library songs")
      }
    }

  private suspend fun executeSyncUploadedSongs() =
    withContext(Dispatchers.IO) {
      Timber.d("[UPLOAD_DEBUG] executeSyncUploadedSongs() started")
      if (!isLoggedIn()) {
        Timber.w("[UPLOAD_DEBUG] Skipping syncUploadedSongs - user not logged in")
        return@withContext
      }
      Timber.d("[UPLOAD_DEBUG] User is logged in, proceeding with sync")

      updateState {
        copy(uploadedSongs = SyncStatus.Syncing, currentOperation = "Syncing uploaded songs")
      }

      val retryResult = withRetry {
        Timber.d(
          "[UPLOAD_DEBUG] Calling YouTube.library(FEmusic_library_privately_owned_tracks, tabIndex=1)"
        )
        YouTube.library("FEmusic_library_privately_owned_tracks", tabIndex = 1).completed()
      }

      val innerResult = retryResult.getOrElse { e ->
        Timber.e(e, "[UPLOAD_DEBUG] Failed to sync uploaded songs after retries")
        updateState { copy(uploadedSongs = SyncStatus.Error(e.message ?: "Unknown error")) }
        return@withContext
      }

      Timber.d("[UPLOAD_DEBUG] withRetry succeeded, result isSuccess=${innerResult.isSuccess}")
      val page = innerResult.getOrElse { e ->
        Timber.e(e, "[UPLOAD_DEBUG] Failed to fetch uploaded songs from YouTube")
        updateState { copy(uploadedSongs = SyncStatus.Error(e.message ?: "Unknown error")) }
        return@withContext
      }

      try {
        processUploadedSongsPage(page.items)
        updateState { copy(uploadedSongs = SyncStatus.Completed) }
      } catch (e: Exception) {
        Timber.e(e, "[UPLOAD_DEBUG] Error processing uploaded songs")
        updateState { copy(uploadedSongs = SyncStatus.Error(e.message ?: "Unknown error")) }
      }
    }

  private suspend fun processUploadedSongsPage(items: List<Any>) {
    Timber.d("[UPLOAD_DEBUG] Page received, total items: ${items.size}")
    items.forEachIndexed { index, item ->
      Timber.d(
        "[UPLOAD_DEBUG] Page item $index: type=${item::class.simpleName}, id=${(item as? SongItem)?.id ?: "N/A"}"
      )
    }

    val remoteSongs = items.filterIsInstance<SongItem>().reversed()
    Timber.d("[UPLOAD_DEBUG] Filtered to ${remoteSongs.size} SongItems")
    remoteSongs.forEachIndexed { index, song ->
      Timber.d(
        "[UPLOAD_DEBUG] Remote song $index: id=${song.id}, title=${song.title}, artists=${song.artists.map { it.name }}"
      )
    }

    val remoteIds = remoteSongs.map { it.id }.toSet()
    val localSongs = database.uploadedSongsByNameAsc().first()
    Timber.d("[UPLOAD_DEBUG] Local uploaded songs count: ${localSongs.size}")

    val songsToRemove = localSongs.filterNot { it.id in remoteIds }
    Timber.d("[UPLOAD_DEBUG] Songs to remove from uploaded: ${songsToRemove.size}")
    songsToRemove.forEach { song ->
      try {
        Timber.d("[UPLOAD_DEBUG] Removing uploaded flag from: ${song.id}")
        database.update(song.song.toggleUploaded())
        delay(DB_OPERATION_DELAY_MS)
      } catch (e: Exception) {
        Timber.e(e, "[UPLOAD_DEBUG] Failed to update song: ${song.id}")
      }
    }

    remoteSongs.forEach { song ->
      try {
        val dbSong = database.song(song.id).firstOrNull()
        Timber.d(
          "[UPLOAD_DEBUG] Processing remote song ${song.id}: exists in db=${dbSong != null}, isUploaded=${dbSong?.song?.isUploaded}"
        )
        database.transaction {
          when {
            dbSong == null -> {
              Timber.d("[UPLOAD_DEBUG] Inserting new song: ${song.id}")
              insert(song.toMediaMetadata()) { it.toggleUploaded() }
            }
            !dbSong.song.isUploaded -> {
              Timber.d("[UPLOAD_DEBUG] Updating existing song to uploaded: ${song.id}")
              update(dbSong.song.toggleUploaded())
            }
            else -> Timber.d("[UPLOAD_DEBUG] Song already marked as uploaded: ${song.id}")
          }
        }
        delay(DB_OPERATION_DELAY_MS)
      } catch (e: Exception) {
        Timber.e(e, "[UPLOAD_DEBUG] Failed to process song: ${song.id}")
      }
    }

    Timber.d("[UPLOAD_DEBUG] Synced ${remoteSongs.size} uploaded songs successfully")
  }

  private suspend fun executeSyncLikedAlbums() =
    withContext(Dispatchers.IO) {
      if (!requireLoggedIn("syncLikedAlbums")) return@withContext

      runLibrarySync(
        actionLabel = "liked albums",
        syncingState = {
          copy(likedAlbums = SyncStatus.Syncing, currentOperation = "Syncing liked albums")
        },
        errorState = { msg -> copy(likedAlbums = SyncStatus.Error(msg)) },
        fetch = { YouTube.library("FEmusic_liked_albums").completed() },
      ) { page ->
        val remoteAlbums = page.items.filterIsInstance<AlbumItem>().reversed()
        val remoteIds = remoteAlbums.map { it.id }.toSet()

        database
          .albumsLikedByNameAsc()
          .first()
          .filterNot { it.id in remoteIds }
          .forEach { album ->
            try {
              database.update(album.album.localToggleLike())
              delay(DB_OPERATION_DELAY_MS)
            } catch (e: Exception) {
              Timber.e(e, "Failed to update album: ${album.id}")
            }
          }

        remoteAlbums.forEach { album ->
          try {
            val dbAlbum = database.album(album.id).firstOrNull()
            YouTube.album(album.browseId).onSuccess { albumPage ->
              if (dbAlbum == null) {
                database.insert(albumPage)
                database.album(album.id).firstOrNull()?.let { newDbAlbum ->
                  database.update(newDbAlbum.album.localToggleLike())
                }
              } else if (dbAlbum.album.bookmarkedAt == null) {
                database.update(dbAlbum.album.localToggleLike())
              }
            }
            delay(DB_OPERATION_DELAY_MS)
          } catch (e: Exception) {
            Timber.e(e, "Failed to process album: ${album.id}")
          }
        }

        updateState { copy(likedAlbums = SyncStatus.Completed) }
        Timber.d("Synced ${remoteAlbums.size} liked albums")
      }
    }

  private suspend fun executeSyncUploadedAlbums() =
    withContext(Dispatchers.IO) {
      if (!requireLoggedIn("syncUploadedAlbums")) return@withContext

      runLibrarySync(
        actionLabel = "uploaded albums",
        syncingState = {
          copy(uploadedAlbums = SyncStatus.Syncing, currentOperation = "Syncing uploaded albums")
        },
        errorState = { msg -> copy(uploadedAlbums = SyncStatus.Error(msg)) },
        fetch = { YouTube.library("FEmusic_library_privately_owned_releases").completed() },
      ) { page ->
        val remoteAlbums = page.items.filterIsInstance<AlbumItem>().reversed()
        val remoteIds = remoteAlbums.map { it.id }.toSet()

        database
          .albumsUploadedByNameAsc()
          .first()
          .filterNot { it.id in remoteIds }
          .forEach { album ->
            try {
              database.update(album.album.toggleUploaded())
              delay(DB_OPERATION_DELAY_MS)
            } catch (e: Exception) {
              Timber.e(e, "Failed to update album: ${album.id}")
            }
          }

        remoteAlbums.forEach { album ->
          try {
            val dbAlbum = database.album(album.id).firstOrNull()
            YouTube.album(album.browseId)
              .onSuccess { albumPage ->
                if (dbAlbum == null) {
                  database.insert(albumPage)
                  database.album(album.id).firstOrNull()?.let { newDbAlbum ->
                    database.update(newDbAlbum.album.toggleUploaded())
                  }
                } else if (!dbAlbum.album.isUploaded) {
                  database.update(dbAlbum.album.toggleUploaded())
                }
              }
              .onFailure { reportException(it) }
            delay(DB_OPERATION_DELAY_MS)
          } catch (e: Exception) {
            Timber.e(e, "Failed to process album: ${album.id}")
          }
        }

        updateState { copy(uploadedAlbums = SyncStatus.Completed) }
        Timber.d("Synced ${remoteAlbums.size} uploaded albums")
      }
    }

  private suspend fun executeSyncArtistsSubscriptions() =
    withContext(Dispatchers.IO) {
      if (!requireLoggedIn("syncArtistsSubscriptions")) return@withContext

      runLibrarySync(
        actionLabel = "artist subscriptions",
        syncingState = {
          copy(artists = SyncStatus.Syncing, currentOperation = "Syncing artist subscriptions")
        },
        errorState = { msg -> copy(artists = SyncStatus.Error(msg)) },
        fetch = { YouTube.library("FEmusic_library_corpus_artists").completed() },
      ) { page ->
        val remoteArtists = page.items.filterIsInstance<ArtistItem>()
        val remoteIds = remoteArtists.map { it.id }.toSet()

        database
          .artistsBookmarkedByNameAsc()
          .first()
          .filterNot { it.id in remoteIds }
          .forEach { artist ->
            try {
              database.update(artist.artist.localToggleLike())
              delay(DB_OPERATION_DELAY_MS)
            } catch (e: Exception) {
              Timber.e(e, "Failed to update artist: ${artist.id}")
            }
          }

        remoteArtists.forEach { upsertSubscribedArtist(it) }

        updateState { copy(artists = SyncStatus.Completed) }
        Timber.d("Synced ${remoteArtists.size} artist subscriptions")
      }
    }

  private suspend fun upsertSubscribedArtist(artist: ArtistItem) {
    try {
      val dbArtist = database.artist(artist.id).firstOrNull()
      val channelId =
        artist.channelId
          ?: if (artist.id.startsWith("UC")) {
            runCatching { YouTube.getChannelId(artist.id).takeIf { it.isNotEmpty() } }.getOrNull()
          } else {
            null
          }

      database.transaction {
        if (dbArtist == null) {
          insert(
            ArtistEntity(
              id = artist.id,
              name = artist.title,
              thumbnailUrl = artist.thumbnail,
              channelId = channelId,
              bookmarkedAt = LocalDateTime.now(),
            )
          )
        } else {
          val existing = dbArtist.artist
          val needsChannelIdUpdate = existing.channelId == null && channelId != null
          if (
            existing.bookmarkedAt == null ||
              needsChannelIdUpdate ||
              existing.name != artist.title ||
              existing.thumbnailUrl != artist.thumbnail
          ) {
            update(
              existing.copy(
                name = artist.title,
                thumbnailUrl = artist.thumbnail,
                channelId = channelId ?: existing.channelId,
                bookmarkedAt = existing.bookmarkedAt ?: LocalDateTime.now(),
                lastUpdateTime = LocalDateTime.now(),
              )
            )
          }
        }
      }
      delay(DB_OPERATION_DELAY_MS)
    } catch (e: Exception) {
      Timber.e(e, "Failed to process artist: ${artist.id}")
    }
  }

  private suspend fun executeSyncSavedPlaylists() =
    withContext(Dispatchers.IO) {
      if (!requireLoggedIn("syncSavedPlaylists")) return@withContext

      runLibrarySync(
        actionLabel = "saved playlists",
        syncingState = {
          copy(playlists = SyncStatus.Syncing, currentOperation = "Syncing saved playlists")
        },
        errorState = { msg -> copy(playlists = SyncStatus.Error(msg)) },
        fetch = { YouTube.library("FEmusic_liked_playlists").completed() },
      ) { page ->
        val remotePlaylists =
          page.items
            .filterIsInstance<PlaylistItem>()
            .filterNot { it.id == "LM" || it.id == "SE" }
            .reversed()
        val remoteIds = remotePlaylists.map { it.id }.toSet()

        val localPlaylists = database.playlistsByNameAsc().first()
        localPlaylists
          .filter { it.playlist.browseId != null && it.playlist.browseId !in remoteIds }
          .forEach { playlist ->
            try {
              database.update(playlist.playlist.localToggleLike())
              delay(DB_OPERATION_DELAY_MS)
            } catch (e: Exception) {
              Timber.e(e, "Failed to update playlist: ${playlist.id}")
            }
          }

        for (playlist in remotePlaylists) {
          try {
            val existing = localPlaylists.find { it.playlist.browseId == playlist.id }?.playlist
            val playlistEntity =
              if (existing == null) {
                PlaylistEntity(
                    name = playlist.title,
                    browseId = playlist.id,
                    thumbnailUrl = playlist.thumbnail,
                    isEditable = playlist.isEditable,
                    bookmarkedAt = LocalDateTime.now(),
                    remoteSongCount =
                      playlist.songCountText?.let { countText ->
                        PLAYLIST_COUNT_REGEX.find(countText)
                          ?.value
                          ?.filter { it.isDigit() }
                          ?.toIntOrNull()
                      },
                    playEndpointParams = playlist.playEndpoint?.params,
                    shuffleEndpointParams = playlist.shuffleEndpoint?.params,
                    radioEndpointParams = playlist.radioEndpoint?.params,
                  )
                  .also {
                    database.insert(it)
                    Timber.d(
                      "syncSavedPlaylists: Created new playlist ${playlist.title} (${playlist.id})"
                    )
                  }
              } else {
                database.update(existing, playlist)
                Timber.d(
                  "syncSavedPlaylists: Updated existing playlist ${playlist.title} (${playlist.id})"
                )
                existing
              }

            executeSyncPlaylist(playlist.id, playlistEntity.id)
            delay(DB_OPERATION_DELAY_MS)
          } catch (e: Exception) {
            Timber.e(e, "Failed to sync playlist ${playlist.title}")
          }
        }

        updateState { copy(playlists = SyncStatus.Completed) }
        Timber.d("Synced ${remotePlaylists.size} saved playlists")
      }
    }

  private suspend fun executeSyncAutoSyncPlaylists() =
    withContext(Dispatchers.IO) {
      if (!requireLoggedIn("syncAutoSyncPlaylists")) return@withContext

      try {
        val autoSyncPlaylists =
          database.playlistsByNameAsc().first().filter {
            it.playlist.isAutoSync && it.playlist.browseId != null
          }

        Timber.d("syncAutoSyncPlaylists: Found ${autoSyncPlaylists.size} playlists to sync")

        autoSyncPlaylists.forEach { playlist ->
          try {
            executeSyncPlaylist(playlist.playlist.browseId!!, playlist.playlist.id)
            delay(DB_OPERATION_DELAY_MS)
          } catch (e: Exception) {
            Timber.e(e, "Failed to sync playlist ${playlist.playlist.name}")
          }
        }
      } catch (e: Exception) {
        Timber.e(e, "Error syncing auto-sync playlists")
      }
    }

  private suspend fun executeSyncPlaylist(browseId: String, playlistId: String) =
    withContext(Dispatchers.IO) {
      Timber.d("syncPlaylist: Starting sync for browseId=$browseId, playlistId=$playlistId")

      val innerResult = withRetry {
        YouTube.playlist(browseId).completed()
      }
        .getOrElse { e ->
          Timber.e(e, "syncPlaylist: Failed after retries")
          return@withContext
        }

      val page = innerResult.getOrElse { e ->
        Timber.e(e, "syncPlaylist: Failed to fetch playlist from YouTube")
        return@withContext
      }

      try {
        val songs = page.songs.map(SongItem::toMediaMetadata)
        Timber.d("syncPlaylist: Fetched ${songs.size} songs from remote")

        if (songs.isEmpty()) {
          // Remote returned empty — could be a transient API hiccup; avoid wiping local songs.
          Timber.w(
            "syncPlaylist: Remote playlist returned empty, skipping clear to preserve local songs"
          )
          return@withContext
        }

        val remoteIds = songs.map { it.id }.toSet()
        val localSongs = database.playlistSongs(playlistId).first().sortedBy { it.map.position }
        val localIds = localSongs.map { it.song.id }

        if (
          remoteIds.containsAll(localIds) &&
            localIds.toSet() == remoteIds &&
            localIds == songs.map { it.id }
        ) {
          Timber.d("syncPlaylist: Local and remote are in sync, no changes needed")
          return@withContext
        }

        // Preserve locally added songs not yet propagated to YouTube via additive-only sync.
        val localIdSet = localIds.toSet()
        val localOnlySongs = localIdSet - remoteIds
        if (localOnlySongs.isNotEmpty()) {
          Timber.d(
            "syncPlaylist: Local has ${localOnlySongs.size} song(s) not in remote (freshly added). " +
              "Performing additive-only sync to preserve local songs."
          )
          val missingSongsFromLocal = songs.filter { it.id !in localIdSet }
          if (missingSongsFromLocal.isNotEmpty()) {
            val nextPosition = localSongs.maxOfOrNull { it.map.position + 1 } ?: 0
            database.withTransaction {
              insertPlaylistSongs(playlistId, missingSongsFromLocal, nextPosition)
            }
          }
          return@withContext
        }

        Timber.d(
          "syncPlaylist: Updating local playlist (remote: ${remoteIds.size}, local: ${localIds.size})"
        )
        database.withTransaction {
          database.clearPlaylist(playlistId)
          insertPlaylistSongs(playlistId, songs, startPosition = 0)
        }
        Timber.d("syncPlaylist: Successfully synced playlist")
      } catch (e: Exception) {
        Timber.e(e, "Error processing playlist sync")
      }
    }

  private suspend fun insertPlaylistSongs(
    playlistId: String,
    songs: List<MediaMetadata>,
    startPosition: Int,
  ) {
    songs.forEachIndexed { idx, song ->
      if (database.song(song.id).firstOrNull() == null) {
        database.insert(song)
      }
      database.insert(
        PlaylistSongMap(
          songId = song.id,
          playlistId = playlistId,
          position = startPosition + idx,
          setVideoId = song.setVideoId,
        )
      )
    }
  }

  private suspend fun executeCleanupDuplicatePlaylists() =
    withContext(Dispatchers.IO) {
      try {
        val browseIdGroups =
          database
            .playlistsByNameAsc()
            .first()
            .filter { it.playlist.browseId != null }
            .groupBy {
              it.playlist.browseId
            }

        for ((browseId, playlists) in browseIdGroups) {
          if (playlists.size <= 1) continue
          Timber.w("Found ${playlists.size} duplicate playlists for browseId: $browseId")
          val toKeep = playlists.maxByOrNull { it.songCount } ?: playlists.first()

          playlists
            .filter { it.id != toKeep.id }
            .forEach { duplicate ->
              try {
                Timber.d(
                  "Removing duplicate playlist: ${duplicate.playlist.name} (${duplicate.id})"
                )
                database.clearPlaylist(duplicate.id)
                database.delete(duplicate.playlist)
                delay(DB_OPERATION_DELAY_MS)
              } catch (e: Exception) {
                Timber.e(e, "Failed to remove duplicate playlist: ${duplicate.id}")
              }
            }
        }
      } catch (e: Exception) {
        Timber.e(e, "Error cleaning up duplicate playlists")
      }
    }

  private suspend fun executeClearAllSyncedContent() =
    withContext(Dispatchers.IO) {
      Timber.d("clearAllSyncedContent: Starting cleanup")
      updateState {
        copy(overallStatus = SyncStatus.Syncing, currentOperation = "Clearing synced content")
      }

      try {
        database.withTransaction {
          database.likedSongsByNameAsc().first().forEach {
            database.update(it.song.copy(liked = false, likedDate = null))
          }
          database.songsByNameAsc().first().forEach {
            if (it.song.inLibrary != null) {
              database.update(it.song.copy(inLibrary = null))
            }
          }
          database.albumsLikedByNameAsc().first().forEach {
            database.update(it.album.copy(bookmarkedAt = null))
          }
          database.artistsBookmarkedByNameAsc().first().forEach {
            database.update(it.artist.copy(bookmarkedAt = null))
          }
          database.playlistsByNameAsc().first().forEach {
            if (it.playlist.browseId != null) {
              database.clearPlaylist(it.playlist.id)
              database.delete(it.playlist)
            }
          }
          database.uploadedSongsByNameAsc().first().forEach {
            database.update(it.song.copy(isUploaded = false))
          }
          database.albumsUploadedByCreateDateAsc().first().forEach {
            database.update(it.album.copy(isUploaded = false))
          }
        }

        recordLastFullSyncTimestamp()
        updateState { copy(overallStatus = SyncStatus.Completed, currentOperation = "") }
        Timber.d("clearAllSyncedContent: Cleanup completed successfully")
      } catch (e: Exception) {
        Timber.e(e, "clearAllSyncedContent: Error during cleanup")
        updateState {
          copy(
            overallStatus = SyncStatus.Error(e.message ?: "Unknown error"),
            currentOperation = "",
          )
        }
      }
    }

  fun cancelAllSyncs() {
    processingJob?.cancel()
    startProcessingQueue()
    updateState { SyncState() }
  }
}
