@file:OptIn(ExperimentalCoroutinesApi::class)

package vex.sonance.app.viewmodels

import android.content.Context
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vex.sonance.app.constants.AlbumFilter
import vex.sonance.app.constants.AlbumFilterKey
import vex.sonance.app.constants.AlbumSortDescendingKey
import vex.sonance.app.constants.AlbumSortType
import vex.sonance.app.constants.AlbumSortTypeKey
import vex.sonance.app.constants.ArtistFilter
import vex.sonance.app.constants.ArtistFilterKey
import vex.sonance.app.constants.ArtistSongSortDescendingKey
import vex.sonance.app.constants.ArtistSongSortType
import vex.sonance.app.constants.ArtistSongSortTypeKey
import vex.sonance.app.constants.ArtistSortDescendingKey
import vex.sonance.app.constants.ArtistSortType
import vex.sonance.app.constants.ArtistSortTypeKey
import vex.sonance.app.constants.ExportedSongIdsKey
import vex.sonance.app.constants.HideExplicitKey
import vex.sonance.app.constants.HideVideoSongsKey
import vex.sonance.app.constants.HideYoutubeShortsKey
import vex.sonance.app.constants.LibraryFilter
import vex.sonance.app.constants.PlaylistSortDescendingKey
import vex.sonance.app.constants.PlaylistSortType
import vex.sonance.app.constants.PlaylistSortTypeKey
import vex.sonance.app.constants.SongFilter
import vex.sonance.app.constants.SongFilterKey
import vex.sonance.app.constants.SongSortDescendingKey
import vex.sonance.app.constants.SongSortType
import vex.sonance.app.constants.SongSortTypeKey
import vex.sonance.app.constants.TopSize
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.Album
import vex.sonance.app.db.entities.Artist
import vex.sonance.app.db.entities.Playlist
import vex.sonance.app.extensions.filterExplicit
import vex.sonance.app.extensions.filterExplicitAlbums
import vex.sonance.app.extensions.filterVideoSongs
import vex.sonance.app.extensions.filterYoutubeShorts
import vex.sonance.app.extensions.toEnum
import vex.sonance.app.playback.DownloadUtil
import vex.sonance.app.utils.EpisodeDates
import vex.sonance.app.utils.PodcastShowStore
import vex.sonance.app.utils.SyncUtils
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.SongItem

private val ARTIST_REFRESH_INTERVAL: Duration = Duration.ofDays(10)
private val PLAYLIST_COUNT_REGEX = Regex("""\d[\d\s,.]*""")

private inline fun <T> Preferences.readOrDefault(key: Preferences.Key<T>, default: T): T =
  runCatching { this[key] }.getOrNull() ?: default

private inline fun <reified E : Enum<E>> Preferences.readEnumOrDefault(
  key: Preferences.Key<String>,
  default: E,
): E = runCatching { this[key] }.getOrNull().toEnum(default)

private fun Context.topSizePreferenceFlow(): Flow<Any> =
  dataStore.data
    .map { prefs -> runCatching { prefs[TopSize] }.getOrNull() ?: "50" }
    .distinctUntilChanged()

private suspend fun refreshStaleArtists(artists: List<Artist>, database: MusicDatabase) {
  val now = LocalDateTime.now()
  artists
    .asSequence()
    .map { it.artist }
    .filter { artist ->
      !artist.isLocal &&
        !artist.id.startsWith("LOCAL_ARTIST_") &&
        (artist.thumbnailUrl == null ||
          Duration.between(artist.lastUpdateTime, now) > ARTIST_REFRESH_INTERVAL)
    }
    .forEach { artist ->
      YouTube.artist(artist.id).onSuccess { artistPage ->
        database.query { update(artist, artistPage) }
      }
    }
}

private suspend fun hydrateEmptyAlbums(albums: List<Album>, database: MusicDatabase) {
  albums
    .filter { !it.album.isLocal && !it.id.startsWith("LOCAL_ALBUM_") && it.album.songCount == 0 }
    .forEach { album ->
      YouTube.album(album.id)
        .onSuccess { albumPage -> database.query { update(album.album, albumPage, album.artists) } }
        .onFailure { error ->
          reportException(error)
          if (error.message?.contains("NOT_FOUND") == true) {
            database.query { delete(album.album) }
          }
        }
    }
}

private suspend fun hydrateRemotePlaylistCounts(
  playlists: List<Playlist>,
  database: MusicDatabase,
) {
  playlists
    .filter { item ->
      val entity = item.playlist
      !entity.isLocal &&
        entity.browseId != null &&
        item.songCount == 0 &&
        (entity.remoteSongCount == null || entity.remoteSongCount == 0)
    }
    .forEach { item ->
      val browseId = item.playlist.browseId ?: return@forEach
      YouTube.playlist(browseId).onSuccess { playlistPage ->
        val textCount =
          playlistPage.playlist.songCountText?.let { raw ->
            PLAYLIST_COUNT_REGEX.find(raw)?.value?.filter(Char::isDigit)?.toIntOrNull()
          }
        val resolvedCount =
          textCount?.takeIf { it > 0 } ?: playlistPage.songs.size.takeIf { it > 0 }
        if (resolvedCount != null && resolvedCount > 0) {
          database.query { update(item.playlist.copy(remoteSongCount = resolvedCount)) }
        }
      }
    }
}

private data class SongsQuerySpec(
  val filter: SongFilter,
  val sortType: SongSortType,
  val descending: Boolean,
  val exportedSongIds: String,
  val hideExplicit: Boolean,
  val hideVideoSongs: Boolean,
)

private data class ArtistsQuerySpec(
  val filter: ArtistFilter,
  val sortType: ArtistSortType,
  val descending: Boolean,
)

private data class AlbumsQuerySpec(
  val filter: AlbumFilter,
  val sortType: AlbumSortType,
  val descending: Boolean,
  val hideExplicit: Boolean,
)

private data class PlaylistsQuerySpec(
  val sortType: PlaylistSortType,
  val descending: Boolean,
  val hideYoutubeShorts: Boolean,
)

private data class ArtistSongsQuerySpec(
  val sortType: ArtistSongSortType,
  val descending: Boolean,
  val hideExplicit: Boolean,
  val hideVideoSongs: Boolean,
)

/** Exposes filtered, sorted library songs and sync triggers for the Songs tab. */
@HiltViewModel
class LibrarySongsViewModel
@Inject
constructor(
  @ApplicationContext context: Context,
  database: MusicDatabase,
  downloadUtil: DownloadUtil,
  private val syncUtils: SyncUtils,
) : ViewModel() {
  val allSongs =
    context.dataStore.data
      .map { prefs ->
        SongsQuerySpec(
          filter = prefs.readEnumOrDefault(SongFilterKey, SongFilter.LIKED),
          sortType = prefs.readEnumOrDefault(SongSortTypeKey, SongSortType.CREATE_DATE),
          descending = prefs.readOrDefault(SongSortDescendingKey, true),
          exportedSongIds = prefs.readOrDefault(ExportedSongIdsKey, ""),
          hideExplicit = prefs.readOrDefault(HideExplicitKey, false),
          hideVideoSongs = prefs.readOrDefault(HideVideoSongsKey, false),
        )
      }
      .distinctUntilChanged()
      .flatMapLatest { spec ->
        val rawFlow =
          when (spec.filter) {
            SongFilter.LIBRARY -> database.songs(spec.sortType, spec.descending)
            SongFilter.LIKED -> database.likedSongs(spec.sortType, spec.descending)
            SongFilter.DOWNLOADED -> database.downloadedSongs(spec.sortType, spec.descending)
            SongFilter.UPLOADED -> database.uploadedSongs(spec.sortType, spec.descending)
            SongFilter.EXPORTED -> {
              val ids = spec.exportedSongIds.split(",").filter { it.isNotBlank() }
              database.getSongsByIdsFlow(ids)
            }
          }
        rawFlow.map { songs ->
          songs.filterExplicit(spec.hideExplicit).filterVideoSongs(spec.hideVideoSongs)
        }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  fun syncLikedSongs() {
    viewModelScope.launch(Dispatchers.IO) { syncUtils.syncLikedSongs() }
  }

  fun syncLibrarySongs() {
    viewModelScope.launch(Dispatchers.IO) { syncUtils.syncLibrarySongs() }
  }

  fun syncUploadedSongs() {
    viewModelScope.launch(Dispatchers.IO) { syncUtils.syncUploadedSongs() }
  }
}

/** Exposes library artists and keeps stale remote artist metadata refreshed. */
@HiltViewModel
class LibraryArtistsViewModel
@Inject
constructor(
  @ApplicationContext context: Context,
  database: MusicDatabase,
  private val syncUtils: SyncUtils,
) : ViewModel() {
  val allArtists =
    context.dataStore.data
      .map { prefs ->
        ArtistsQuerySpec(
          filter = prefs.readEnumOrDefault(ArtistFilterKey, ArtistFilter.LIKED),
          sortType = prefs.readEnumOrDefault(ArtistSortTypeKey, ArtistSortType.CREATE_DATE),
          descending = prefs.readOrDefault(ArtistSortDescendingKey, true),
        )
      }
      .distinctUntilChanged()
      .flatMapLatest { spec ->
        when (spec.filter) {
          ArtistFilter.LIKED -> database.artistsBookmarked(spec.sortType, spec.descending)
          ArtistFilter.LIBRARY -> database.artists(spec.sortType, spec.descending)
        }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  fun sync() {
    viewModelScope.launch(Dispatchers.IO) { syncUtils.syncArtistsSubscriptions() }
  }

  init {
    viewModelScope.launch(Dispatchers.IO) {
      allArtists.collect { artists -> refreshStaleArtists(artists, database) }
    }
  }
}

/** Exposes library albums and hydrates missing remote track lists on demand. */
@HiltViewModel
class LibraryAlbumsViewModel
@Inject
constructor(
  @ApplicationContext context: Context,
  database: MusicDatabase,
  private val syncUtils: SyncUtils,
) : ViewModel() {
  val allAlbums =
    context.dataStore.data
      .map { prefs ->
        AlbumsQuerySpec(
          filter = prefs.readEnumOrDefault(AlbumFilterKey, AlbumFilter.LIKED),
          sortType = prefs.readEnumOrDefault(AlbumSortTypeKey, AlbumSortType.CREATE_DATE),
          descending = prefs.readOrDefault(AlbumSortDescendingKey, true),
          hideExplicit = prefs.readOrDefault(HideExplicitKey, false),
        )
      }
      .distinctUntilChanged()
      .flatMapLatest { spec ->
        val rawFlow =
          when (spec.filter) {
            AlbumFilter.LIKED -> database.albumsLiked(spec.sortType, spec.descending)
            AlbumFilter.LIBRARY -> database.albums(spec.sortType, spec.descending)
            AlbumFilter.UPLOADED -> database.albumsUploaded(spec.sortType, spec.descending)
          }
        rawFlow.map { it.filterExplicitAlbums(spec.hideExplicit) }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  fun sync() {
    viewModelScope.launch(Dispatchers.IO) { syncUtils.syncLikedAlbums() }
  }

  init {
    viewModelScope.launch(Dispatchers.IO) {
      allAlbums.collect { albums -> hydrateEmptyAlbums(albums, database) }
    }
  }
}

/** Exposes saved playlists, syncs remote counts, and reads the Top playlist size preference. */
@HiltViewModel
class LibraryPlaylistsViewModel
@Inject
constructor(
  @ApplicationContext context: Context,
  database: MusicDatabase,
  private val syncUtils: SyncUtils,
) : ViewModel() {
  val allPlaylists =
    context.dataStore.data
      .map { prefs ->
        PlaylistsQuerySpec(
          sortType = prefs.readEnumOrDefault(PlaylistSortTypeKey, PlaylistSortType.CREATE_DATE),
          descending = prefs.readOrDefault(PlaylistSortDescendingKey, true),
          hideYoutubeShorts = prefs.readOrDefault(HideYoutubeShortsKey, false),
        )
      }
      .distinctUntilChanged()
      .flatMapLatest { spec ->
        database.playlists(spec.sortType, spec.descending).map {
          it.filterYoutubeShorts(spec.hideYoutubeShorts)
        }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  fun sync() {
    viewModelScope.launch(Dispatchers.IO) { syncUtils.syncSavedPlaylists() }
  }

  init {
    viewModelScope.launch(Dispatchers.IO) {
      allPlaylists.collect { playlists -> hydrateRemotePlaylistCounts(playlists, database) }
    }
  }

  val topValue = context.topSizePreferenceFlow()
}

/**
 * Followed podcast shows (saved playlists known as shows, see [PodcastShowStore]) and their latest
 * episodes, for the Library's Podcast tab and the Home Podcast chip.
 */
@HiltViewModel
class PodcastsViewModel
@Inject
constructor(
  database: MusicDatabase,
  podcastShows: PodcastShowStore,
) : ViewModel() {
  private val followed =
    combine(database.playlists(PlaylistSortType.NAME, false), podcastShows.ids) { playlists, ids ->
      playlists.filter { it.playlist.browseId in ids && it.playlist.bookmarkedAt != null }
    }

  val podcasts = followed.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  /** Latest episodes of the first [MAX_SHOWS] followed shows, newest first. */
  val newEpisodes = MutableStateFlow<List<SongItem>>(emptyList())
  private var newEpisodesFor: Set<String>? = null
  private var newEpisodesAtMs = 0L

  fun loadNewEpisodes() {
    viewModelScope.launch(Dispatchers.IO) {
      val showIds = followed.first().mapNotNull { it.playlist.browseId }.toSet()
      val now = System.currentTimeMillis()
      if (showIds == newEpisodesFor && now - newEpisodesAtMs < NEW_EPISODES_TTL_MS) return@launch

      val results =
        showIds
          .take(MAX_SHOWS)
          .map { id -> async { YouTube.podcast(id).getOrNull()?.songs?.take(PER_SHOW) } }
          .awaitAll()

      // Keep cached episodes when offline for the same followed show set.
      if (showIds.isNotEmpty() && results.all { it == null } && showIds == newEpisodesFor) {
        return@launch
      }

      newEpisodes.value =
        results
          .filterNotNull()
          .flatten()
          .sortedByDescending { EpisodeDates.parse(it.publishedText, now) ?: 0L }
          .take(MAX_EPISODES)

      if (results.none { it == null }) {
        newEpisodesFor = showIds
        newEpisodesAtMs = now
      }
    }
  }

  private companion object {
    const val MAX_SHOWS = 20
    const val PER_SHOW = 5
    const val MAX_EPISODES = 20
    const val NEW_EPISODES_TTL_MS = 30 * 60 * 1000L
  }
}

/** Exposes a single artist's local library songs with user sort and content filters. */
@HiltViewModel
class ArtistSongsViewModel
@Inject
constructor(
  @ApplicationContext context: Context,
  database: MusicDatabase,
  savedStateHandle: SavedStateHandle,
) : ViewModel() {
  private val artistId = savedStateHandle.get<String>("artistId")!!
  val artist = database.artist(artistId).stateIn(viewModelScope, SharingStarted.Lazily, null)

  val songs =
    context.dataStore.data
      .map { prefs ->
        ArtistSongsQuerySpec(
          sortType = prefs.readEnumOrDefault(ArtistSongSortTypeKey, ArtistSongSortType.CREATE_DATE),
          descending = prefs.readOrDefault(ArtistSongSortDescendingKey, true),
          hideExplicit = prefs.readOrDefault(HideExplicitKey, false),
          hideVideoSongs = prefs.readOrDefault(HideVideoSongsKey, false),
        )
      }
      .distinctUntilChanged()
      .flatMapLatest { spec ->
        database.artistSongs(artistId, spec.sortType, spec.descending).map {
          it.filterExplicit(spec.hideExplicit).filterVideoSongs(spec.hideVideoSongs)
        }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
}

/** Coordinates unified library collections (artists, albums, playlists) and full library sync. */
@HiltViewModel
class LibraryMixViewModel
@Inject
constructor(
  @ApplicationContext context: Context,
  database: MusicDatabase,
  private val syncUtils: SyncUtils,
) : ViewModel() {
  private val _isRefreshing = MutableStateFlow(false)
  val isRefreshing = _isRefreshing.asStateFlow()

  val syncAllLibrary = { viewModelScope.launch(Dispatchers.IO) { syncUtils.tryAutoSync() } }

  fun refresh() {
    viewModelScope.launch(Dispatchers.IO) {
      _isRefreshing.value = true
      try {
        syncUtils.performFullSyncSuspend()
      } finally {
        _isRefreshing.value = false
      }
    }
  }

  val topValue = context.topSizePreferenceFlow()

  var artists =
    database
      .artistsBookmarked(ArtistSortType.CREATE_DATE, true)
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  var albums =
    context.dataStore.data
      .map { prefs -> prefs.readOrDefault(HideExplicitKey, false) }
      .distinctUntilChanged()
      .flatMapLatest { hideExplicit ->
        database.albumsLiked(AlbumSortType.CREATE_DATE, true).map {
          it.filterExplicitAlbums(hideExplicit)
        }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  var playlists =
    context.dataStore.data
      .map { prefs -> prefs.readOrDefault(HideYoutubeShortsKey, false) }
      .distinctUntilChanged()
      .flatMapLatest { hideYoutubeShorts ->
        database.playlists(PlaylistSortType.CREATE_DATE, true).map {
          it.filterYoutubeShorts(hideYoutubeShorts)
        }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  init {
    viewModelScope.launch(Dispatchers.IO) {
      albums.collect { albumList -> hydrateEmptyAlbums(albumList, database) }
    }
    viewModelScope.launch(Dispatchers.IO) {
      artists.collect { artistList -> refreshStaleArtists(artistList, database) }
    }
    viewModelScope.launch(Dispatchers.IO) {
      playlists.collect { playlistList -> hydrateRemotePlaylistCounts(playlistList, database) }
    }
  }
}

/** Holds the active library filter selection across configuration changes. */
@HiltViewModel
class LibraryViewModel @Inject constructor() : ViewModel() {
  private val curScreen = mutableStateOf(LibraryFilter.LIBRARY)
  val filter: MutableState<LibraryFilter> = curScreen
}
