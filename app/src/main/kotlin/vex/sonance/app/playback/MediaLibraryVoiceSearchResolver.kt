package vex.sonance.app.playback

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import java.text.Normalizer
import java.util.Collections
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import vex.sonance.app.constants.DataSaverEnabledKey
import vex.sonance.app.constants.HideExplicitKey
import vex.sonance.app.constants.HideVideoSongsKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.Song
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.WatchEndpoint
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.filterExplicit
import vex.sonance.innertube.models.filterVideoSongs
import vex.sonance.innertube.pages.PlaylistPage

/**
 * Resolves text browse searches and Google Assistant / Gemini voice playback requests across local
 * library items, curated Spotify suggestions, and YouTube Music endpoints.
 */
@androidx.annotation.OptIn(UnstableApi::class)
internal class MediaLibraryVoiceSearchResolver(
  private val context: Context,
  private val database: MusicDatabase,
  private val items: MediaLibraryItemFactory,
  private val spotifyRepo: MediaLibrarySpotifyRepository,
  private val serviceProvider: () -> MusicService?,
  private val showEpisodesLoader: suspend (PlaylistPage) -> List<SongItem>,
  private val hidePlayedEpisodes: List<SongItem>.() -> List<SongItem>,
) {
  val searchSongs: MutableMap<String, SongItem> =
    Collections.synchronizedMap(
      object : LinkedHashMap<String, SongItem>(SEARCH_SONG_CACHE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SongItem>?) =
          size > SEARCH_SONG_CACHE
      }
    )

  suspend fun buildTextSearchResults(query: String): List<MediaItem> {
    val parentId = "${MusicService.SEARCH}/${Uri.encode(query)}"
    val ranked = rankedOnlineResults(query)
    rememberSearchSongs(ranked)
    val library = rankedLibrarySongs(query)

    val exactLibrary = library.takeWhile { isExactMatch(it, query) }
    val exactIds = exactLibrary.map { it.id }.toSet()
    val online =
      ranked
        .filterNot { it.id in exactIds }
        .mapNotNull { with(items) { it.toSearchMediaItem(parentId) } }
    val otherLibrary =
      library
        .drop(exactLibrary.size)
        .filterNot { song -> ranked.any { it.id == song.id } }
        .take(SEARCH_LOCAL_LIMIT)

    fun List<Song>.rows(): List<MediaItem> = map {
      with(items) { it.toLibraryMediaItem(path = parentId, isPlayable = true, isBrowsable = false) }
    }

    return (exactLibrary.rows() +
        online.take(SEARCH_TOP_RESULTS) +
        otherLibrary.rows() +
        online.drop(SEARCH_TOP_RESULTS))
      .take(SEARCH_RESULT_LIMIT)
  }

  suspend fun voiceSearchQueue(
    rawQuery: String?,
    extras: Bundle?,
  ): MediaItemsWithStartPosition? {
    serviceProvider()?.awaitQueueRestored()

    val focus = extras?.getString(MediaStore.EXTRA_MEDIA_FOCUS)
    fun extra(key: String): String? = extras?.getString(key)?.trim()?.takeIf { it.isNotEmpty() }

    val title = extra(MediaStore.EXTRA_MEDIA_TITLE)
    val artist = extra(MediaStore.EXTRA_MEDIA_ARTIST)
    val album = extra(MediaStore.EXTRA_MEDIA_ALBUM)
    val playlist = extra(MEDIA_EXTRA_PLAYLIST)
    val kind =
      when (focus) {
        MediaStore.Audio.Playlists.ENTRY_CONTENT_TYPE -> "playlist"
        MediaStore.Audio.Albums.ENTRY_CONTENT_TYPE -> "album"
        MediaStore.Audio.Artists.ENTRY_CONTENT_TYPE -> "artist"
        MediaStore.Audio.Media.ENTRY_CONTENT_TYPE -> "song"
        else -> null
      }

    val query =
      when (kind) {
        "playlist" -> playlist
        "album" -> album
        "artist" -> artist
        else -> null
      }
        ?: rawQuery?.let(::withoutAppName)?.takeIf { it.isNotEmpty() }
        ?: listOfNotNull(title, artist).joinToString(" ")

    if (query.isBlank()) return currentOrSuggestedQueue()

    return when (kind) {
      "playlist" ->
        libraryPlaylistQueue(query, exact = false)
          ?: firstOfKind(query, YouTube.SearchFilter.FILTER_FEATURED_PLAYLIST)
      "album" -> firstOfKind(query, YouTube.SearchFilter.FILTER_ALBUM, artist)
      "artist" -> firstOfKind(query, YouTube.SearchFilter.FILTER_ARTIST)
      "song" ->
        bestVoiceMatches(query, artist).filterIsInstance<SongItem>().firstNotNullOfOrNull {
          queueOf(it)
        }
      else ->
        libraryPlaylistQueue(query, exact = true)
          ?: bestVoiceMatches(query, artist).firstNotNullOfOrNull { queueOf(it) }
          ?: rankedLibrarySongs(query).firstOrNull()?.let {
            MediaItemsWithStartPosition(listOf(it.toMediaItem()), 0, C.TIME_UNSET)
          }
    }
  }

  fun <T : YTItem> List<T>.withHideSettings(): List<T> =
    filterExplicit(context.dataStore.get(HideExplicitKey, false))
      .filterVideoSongs(
        context.dataStore.get(HideVideoSongsKey, false) ||
          context.dataStore.get(DataSaverEnabledKey, false)
      )

  fun searchSongId(mediaId: String): String? =
    mediaId.split("/", limit = 3).getOrNull(2)?.takeIf { it.isNotEmpty() }

  private suspend fun rankedOnlineResults(query: String): List<YTItem> =
    YouTube.searchSummary(query)
      .onFailure(::reportException)
      .getOrNull()
      ?.ranked
      .orEmpty()
      .withHideSettings()

  private suspend fun <T> retryWhenEmpty(search: suspend () -> List<T>): List<T> {
    var results = search()
    repeat(VOICE_SEARCH_RETRIES) {
      if (results.isEmpty()) {
        delay(VOICE_SEARCH_RETRY_MS)
        results = search()
      }
    }
    return results
  }

  private suspend fun rememberSearchSongs(results: List<YTItem>) {
    val songs = results.filterIsInstance<SongItem>()
    songs.forEach { searchSongs[it.id] = it }
    runCatching { database.query { songs.forEach { insert(it.toMediaMetadata()) } } }
  }

  private fun searchWords(text: String): List<String> =
    Normalizer.normalize(text, Normalizer.Form.NFD)
      .replace(Regex("\\p{M}+"), "")
      .lowercase()
      .split(Regex("[^\\p{L}\\p{N}]+"))
      .filter { it.isNotEmpty() }

  private fun isExactMatch(song: Song, query: String): Boolean =
    searchWords(song.song.title) == searchWords(query)

  private suspend fun rankedLibrarySongs(query: String): List<Song> {
    val words = searchWords(query)
    if (words.isEmpty()) return emptyList()
    val hideExplicit = context.dataStore.get(HideExplicitKey, false)
    val hideVideos =
      context.dataStore.get(HideVideoSongsKey, false) ||
        context.dataStore.get(DataSaverEnabledKey, false)
    return database
      .allSongs()
      .first()
      .filter { song ->
        if (hideExplicit && song.song.explicit) return@filter false
        if (hideVideos && song.song.isVideo) return@filter false
        val text = searchWords(song.song.title + " " + song.artists.joinToString(" ") { it.name })
        words.all { it in text }
      }
      .sortedBy { song ->
        val title = searchWords(song.song.title)
        when {
          title == words -> 0
          title.take(words.size) == words -> 1
          words.all { it in title } -> 2
          else -> 3
        }
      }
  }

  private suspend fun youtubeCollectionQueue(playlistId: String): MediaItemsWithStartPosition? {
    if (playlistId.startsWith("RD")) {
      val radio =
        YouTube.next(WatchEndpoint(playlistId = playlistId))
          .getOrNull()
          ?.items
          .orEmpty()
          .withHideSettings()
      if (radio.isNotEmpty()) {
        return MediaItemsWithStartPosition(radio.map { it.toMediaItem() }, 0, C.TIME_UNSET)
      }
    }

    val page = YouTube.playlist(playlistId).getOrNull() ?: return null
    if (page.playlist.isPodcast) {
      val episodes = showEpisodesLoader(page).hidePlayedEpisodes().asReversed()
      if (episodes.isEmpty()) return null
      return MediaItemsWithStartPosition(
        episodes.map { it.toMediaItem() },
        episodes.lastIndex,
        C.TIME_UNSET,
      )
    }

    var songs = page.songs
    var continuation = page.songsContinuation
    while (continuation != null && songs.size < VOICE_COLLECTION_LIMIT) {
      val more = YouTube.playlistContinuation(continuation).getOrNull() ?: break
      songs = songs + more.songs
      continuation = more.continuation
    }
    songs = songs.withHideSettings()
    if (songs.isEmpty()) return null
    return MediaItemsWithStartPosition(songs.map { it.toMediaItem() }, 0, C.TIME_UNSET)
  }

  private suspend fun bestVoiceMatches(query: String, artist: String? = null): List<YTItem> {
    val words = searchWords(query)
    val ranked = retryWhenEmpty { rankedOnlineResults(query) }
    val exact = ranked.filter { searchWords(it.title) == words }
    val ordered =
      exact.filterIsInstance<SongItem>().filterNot { it.isVideoSong } +
        exact.filterIsInstance<SongItem>() +
        exact +
        ranked.filterIsInstance<SongItem>().filter { song ->
          val title = searchWords(song.title)
          words.all { it in title }
        } +
        ranked
    return byArtistFirst(ordered.distinctBy { it.id }, artist)
  }

  private fun byArtistFirst(items: List<YTItem>, artist: String?): List<YTItem> {
    val wanted = artist?.let(::searchWords)?.takeIf { it.isNotEmpty() } ?: return items
    fun matches(item: YTItem): Boolean {
      val names =
        when (item) {
          is SongItem -> item.artists.map { it.name }
          is AlbumItem -> item.artists.orEmpty().map { it.name }
          is ArtistItem -> listOf(item.title)
          is PlaylistItem -> listOfNotNull(item.author?.name)
        }
      return names.any { searchWords(it) == wanted }
    }
    return items.filter(::matches) + items.filterNot(::matches)
  }

  /** Strips trailing "… on Sonance" app-name suffixes inserted by voice assistants. */
  private fun withoutAppName(text: String): String {
    val label = context.applicationInfo.loadLabel(context.packageManager).toString()
    val name = searchWords(label).joinToString("\\s*") { Regex.escape(it) }
    if (name.isEmpty()) return text.trim()
    return text.replace(Regex("""(?i)(\s+\S{1,4})?\s+$name[\s.!?]*$"""), "").trim()
  }

  private suspend fun firstOfKind(
    query: String,
    filter: YouTube.SearchFilter,
    artist: String? = null,
  ): MediaItemsWithStartPosition? {
    val results = retryWhenEmpty {
      YouTube.search(query, filter).getOrNull()?.items.orEmpty().withHideSettings()
    }
    return byArtistFirst(results, artist).firstNotNullOfOrNull { queueOf(it) }
  }

  private suspend fun queueOf(item: YTItem): MediaItemsWithStartPosition? =
    when (item) {
      is SongItem -> MediaItemsWithStartPosition(listOf(item.toMediaItem()), 0, C.TIME_UNSET)
      is AlbumItem -> youtubeCollectionQueue(item.playlistId)
      is PlaylistItem -> youtubeCollectionQueue(item.id)
      is ArtistItem ->
        item.radioEndpoint
          ?.let { YouTube.next(it).getOrNull()?.items?.withHideSettings() }
          ?.takeIf { it.isNotEmpty() }
          ?.let { songs ->
            MediaItemsWithStartPosition(songs.map { it.toMediaItem() }, 0, C.TIME_UNSET)
          }
    }

  private suspend fun libraryPlaylistQueue(
    query: String,
    exact: Boolean,
  ): MediaItemsWithStartPosition? {
    val words = searchWords(query)
    val match =
      database.playlistsByCreateDateAsc().first().firstOrNull {
        searchWords(it.playlist.name) == words
      } ?: database.searchPlaylists(query).first().firstOrNull().takeUnless { exact } ?: return null
    val songs = database.playlistSongs(match.id).first().map { it.song }
    if (songs.isEmpty()) return null
    return MediaItemsWithStartPosition(songs.map { it.toMediaItem() }, 0, C.TIME_UNSET)
  }

  private suspend fun currentOrSuggestedQueue(): MediaItemsWithStartPosition? {
    val service = serviceProvider()
    val current =
      if (service != null) {
        withContext(Dispatchers.Main) {
          val player = service.player
          if (player.mediaItemCount <= 0) {
            null
          } else {
            MediaItemsWithStartPosition(
              List(player.mediaItemCount) { player.getMediaItemAt(it) },
              player.currentMediaItemIndex.coerceAtLeast(0),
              player.currentPosition,
            )
          }
        }
      } else {
        null
      }
    if (current != null) return current

    val songs =
      spotifyRepo
        .suggestedHomeSongs()
        .filter {
          it.mediaMetadata.isPlayable == true && !it.mediaId.endsWith(MusicService.SHUFFLE_ACTION)
        }
        .map { song ->
          val id = song.mediaId.substringAfterLast("/")
          database.song(id).first()?.toMediaItem() ?: song
        }
    if (songs.isEmpty()) return null
    return MediaItemsWithStartPosition(songs.shuffled(), 0, C.TIME_UNSET)
  }

  companion object {
    private const val SEARCH_LOCAL_LIMIT = 3
    private const val SEARCH_TOP_RESULTS = 3
    private const val SEARCH_RESULT_LIMIT = 30
    private const val VOICE_SEARCH_RETRIES = 2
    private const val VOICE_COLLECTION_LIMIT = 200
    private const val SEARCH_SONG_CACHE = 300
    private const val VOICE_SEARCH_RETRY_MS = 1_500L
    private const val MEDIA_EXTRA_PLAYLIST = "android.intent.extra.playlist"
  }
}
