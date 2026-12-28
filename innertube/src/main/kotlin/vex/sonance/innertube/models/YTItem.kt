package vex.sonance.innertube.models

import vex.sonance.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_ATV
import vex.sonance.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_PODCAST_EPISODE

sealed class YTItem {
  abstract val id: String
  abstract val title: String
  abstract val thumbnail: String?
  abstract val explicit: Boolean
  abstract val shareLink: String
}

data class Artist(
  val name: String,
  val id: String?,
)

data class Album(
  val name: String,
  val id: String,
)

data class SongItem(
  override val id: String,
  override val title: String,
  val artists: List<Artist>,
  val album: Album? = null,
  val duration: Int? = null,
  val musicVideoType: String? = null,
  val chartPosition: Int? = null,
  val chartChange: String? = null,
  override val thumbnail: String,
  override val explicit: Boolean = false,
  val endpoint: WatchEndpoint? = null,
  val setVideoId: String? = null,
  val libraryAddToken: String? = null,
  val libraryRemoveToken: String? = null,
  val historyRemoveToken: String? = null,
  /** Podcast episodes: publication date as YouTube shows it, e.g. "19 dic 2025". */
  val publishedText: String? = null,
  /** Podcast episodes: percentage already played, as tracked by YouTube for the account. */
  val playedPercent: Int? = null,
  /** Podcast episodes: the description, which often lists chapters. */
  val description: String? = null,
) : YTItem() {
  val isVideoSong: Boolean
    get() = musicVideoType != null && musicVideoType != MUSIC_VIDEO_TYPE_ATV

  val isPodcastEpisode: Boolean
    get() = musicVideoType == MUSIC_VIDEO_TYPE_PODCAST_EPISODE

  override val shareLink: String
    get() = "https://music.youtube.com/watch?v=$id"
}

data class AlbumItem(
  val browseId: String,
  val playlistId: String,
  override val id: String = browseId,
  override val title: String,
  val artists: List<Artist>?,
  val year: Int? = null,
  override val thumbnail: String,
  override val explicit: Boolean = false,
  val description: String? = null,
) : YTItem() {
  override val shareLink: String
    get() = "https://music.youtube.com/playlist?list=$playlistId"
}

data class PlaylistItem(
  override val id: String,
  override val title: String,
  val author: Artist?,
  val songCountText: String?,
  override val thumbnail: String?,
  val playEndpoint: WatchEndpoint?,
  val shuffleEndpoint: WatchEndpoint?,
  val radioEndpoint: WatchEndpoint?,
  val isEditable: Boolean = false,
  /** A podcast show: [id] is the show's playlist id, its items are episodes. */
  val isPodcast: Boolean = false,
) : YTItem() {
  override val explicit: Boolean
    get() = false

  override val shareLink: String
    get() = "https://music.youtube.com/playlist?list=$id"
}

data class ArtistItem(
  override val id: String,
  override val title: String,
  override val thumbnail: String?,
  val channelId: String? = null,
  val playEndpoint: WatchEndpoint? = null,
  val shuffleEndpoint: WatchEndpoint?,
  val radioEndpoint: WatchEndpoint?,
) : YTItem() {
  override val explicit: Boolean
    get() = false

  override val shareLink: String
    get() = "https://music.youtube.com/channel/$id"
}

fun <T : YTItem> List<T>.filterExplicit(enabled: Boolean = true): List<T> =
  if (enabled) filter { !it.explicit } else this

fun <T : YTItem> List<T>.filterVideoSongs(disableVideos: Boolean = false): List<T> =
  if (disableVideos) {
    // Keep podcast episodes, which carry a video type despite being audio content.
    filterNot { it is SongItem && it.isVideoSong && !it.isPodcastEpisode }
  } else {
    this
  }

/** Drops podcast episodes and shows so music-only views remain clean. */
fun <T : YTItem> List<T>.filterPodcasts(): List<T> = filterNot {
  (it is SongItem && it.isPodcastEpisode) || (it is PlaylistItem && it.isPodcast)
}

fun <T : YTItem> List<T>.filterYoutubeShorts(enabled: Boolean = false): List<T> =
  if (enabled) filterNot { it is PlaylistItem && it.id.startsWith("SS") } else this

fun <T : YTItem> List<T>.filterBlockedArtists(
  blockedArtists: Set<String> = vex.sonance.innertube.YouTube.blockedArtists
): List<T> {
  if (blockedArtists.isEmpty()) return this

  val blockedIds = blockedArtists.map { it.substringBefore("||") }.toSet()
  val blockedNames =
    blockedArtists.mapNotNull { if (it.contains("||")) it.substringAfter("||") else null }.toSet()

  return filterNot { item ->
    when (item) {
      is ArtistItem ->
        item.id in blockedIds || item.channelId in blockedIds || item.title in blockedNames
      is SongItem -> item.artists.any { it.id in blockedIds || it.name in blockedNames }
      is AlbumItem -> item.artists?.any { it.id in blockedIds || it.name in blockedNames } == true
      is PlaylistItem -> item.author?.id in blockedIds || item.author?.name in blockedNames
    }
  }
}
