package vex.sonance.app.playback

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.annotation.DrawableRes
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaLibraryService
import vex.sonance.app.R
import vex.sonance.app.constants.MediaSessionConstants
import vex.sonance.app.db.entities.Playlist
import vex.sonance.app.db.entities.PlaylistEntity
import vex.sonance.app.db.entities.Song
import vex.sonance.app.spotify.SpotifyCuratedPlaylist
import vex.sonance.app.spotify.models.SpotifyShow
import vex.sonance.app.utils.PodcastProgress
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem

/**
 * Constructs browsable and playable Media3 [MediaItem] nodes, content-style hints, and episode
 * progress metadata for [MediaLibrarySessionCallback].
 */
@androidx.annotation.OptIn(UnstableApi::class)
internal class MediaLibraryItemFactory(
  private val context: Context,
  private val downloadUtil: DownloadUtil,
) {

  fun drawableUri(@DrawableRes id: Int): Uri =
    Uri.Builder()
      .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
      .authority(context.resources.getResourcePackageName(id))
      .appendPath(context.resources.getResourceTypeName(id))
      .appendPath(context.resources.getResourceEntryName(id))
      .build()

  fun rootMediaItem(): MediaItem =
    MediaItem.Builder()
      .setMediaId(MusicService.ROOT)
      .setMediaMetadata(
        MediaMetadata.Builder()
          .setTitle(context.getString(R.string.app_name))
          .setIsPlayable(false)
          .setIsBrowsable(true)
          .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
          .build()
      )
      .build()

  /**
   * Top-level tabs shown across Android Auto (at most four are displayed, so Songs/Artists/Albums
   * live under [MusicService.LIBRARY]).
   */
  fun rootChildren(): List<MediaItem> =
    listOf(
      browsableMediaItem(
        MusicService.HOME,
        context.getString(R.string.home),
        context.getString(R.string.home_desc),
        drawableUri(R.drawable.home_filled),
        MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
        singleItemStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_CATEGORY_GRID_ITEM,
        browsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
      ),
      browsableMediaItem(
        MusicService.LIBRARY,
        context.getString(R.string.filter_library),
        null,
        drawableUri(R.drawable.library_music),
        MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
        singleItemStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_CATEGORY_GRID_ITEM,
      ),
      browsableMediaItem(
        MusicService.PLAYLIST,
        context.getString(R.string.playlists),
        null,
        drawableUri(R.drawable.queue_music),
        MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS,
        singleItemStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_CATEGORY_GRID_ITEM,
        browsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
      ),
      browsableMediaItem(
        MusicService.PODCAST,
        context.getString(R.string.filter_podcasts),
        null,
        drawableUri(R.drawable.mic),
        MediaMetadata.MEDIA_TYPE_FOLDER_PODCASTS,
        singleItemStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_CATEGORY_GRID_ITEM,
      ),
    )

  fun libraryChildren(): List<MediaItem> =
    listOf(
      browsableMediaItem(
        MusicService.SONG,
        context.getString(R.string.songs),
        null,
        drawableUri(R.drawable.music_note),
        MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
      ),
      browsableMediaItem(
        MusicService.ARTIST,
        context.getString(R.string.artists),
        null,
        drawableUri(R.drawable.artist),
        MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS,
      ),
      browsableMediaItem(
        MusicService.ALBUM,
        context.getString(R.string.albums),
        null,
        drawableUri(R.drawable.album),
        MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS,
        browsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
      ),
      browsableMediaItem(
        MusicService.HISTORY,
        context.getString(R.string.history),
        null,
        drawableUri(R.drawable.history),
        MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
      ),
    )

  fun likedSongsMediaItem(songCount: Int): MediaItem =
    browsableMediaItem(
      "${MusicService.PLAYLIST}/${PlaylistEntity.LIKED_PLAYLIST_ID}",
      context.getString(R.string.liked_songs),
      context.resources.getQuantityString(R.plurals.n_song, songCount, songCount),
      drawableUri(R.drawable.favorite),
      MediaMetadata.MEDIA_TYPE_PLAYLIST,
      singleItemStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_CATEGORY_LIST_ITEM,
    )

  fun downloadedSongsMediaItem(songCount: Int): MediaItem =
    browsableMediaItem(
      "${MusicService.PLAYLIST}/${PlaylistEntity.DOWNLOADED_PLAYLIST_ID}",
      context.getString(R.string.downloaded_songs),
      context.resources.getQuantityString(R.plurals.n_song, songCount, songCount),
      drawableUri(R.drawable.download),
      MediaMetadata.MEDIA_TYPE_PLAYLIST,
      singleItemStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_CATEGORY_LIST_ITEM,
    )

  fun shuffleMediaItem(parentId: String): MediaItem =
    MediaItem.Builder()
      .setMediaId("$parentId/${MusicService.SHUFFLE_ACTION}")
      .setMediaMetadata(
        MediaMetadata.Builder()
          .setTitle(context.getString(R.string.shuffle))
          .setArtworkUri(drawableUri(R.drawable.shuffle))
          .setIsPlayable(true)
          .setIsBrowsable(false)
          .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
          .setExtras(playableMediaItemExtras())
          .build()
      )
      .build()

  fun browsableMediaItem(
    id: String,
    title: String,
    subtitle: String?,
    iconUri: Uri?,
    mediaType: Int = MediaMetadata.MEDIA_TYPE_MUSIC,
    singleItemStyle: Int = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_CATEGORY_LIST_ITEM,
    browsableStyle: Int = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
  ): MediaItem =
    MediaItem.Builder()
      .setMediaId(id)
      .setMediaMetadata(
        MediaMetadata.Builder()
          .setTitle(title)
          .setSubtitle(subtitle)
          .setArtist(subtitle)
          .setArtworkUri(iconUri)
          .setIsPlayable(false)
          .setIsBrowsable(true)
          .setMediaType(mediaType)
          .setExtras(
            contentStyleExtras(
              browsableStyle = browsableStyle,
              playableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
              singleItemStyle = singleItemStyle,
            )
          )
          .build()
      )
      .build()

  fun Song.toLibraryMediaItem(
    path: String,
    isPlayable: Boolean = true,
    isBrowsable: Boolean = false,
  ): MediaItem =
    MediaItem.Builder()
      .setMediaId("$path/$id")
      .setMediaMetadata(
        MediaMetadata.Builder()
          .setTitle(song.title)
          .setSubtitle(artists.joinToString { it.name })
          .setArtist(artists.joinToString { it.name })
          .setArtworkUri(song.thumbnailUrl?.toUri())
          .setIsPlayable(isPlayable)
          .setIsBrowsable(isBrowsable)
          .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
          .setExtras(songExtras(id, song.explicit))
          .apply { if (isPlayable) setSupportedCommands(SONG_ACTIONS) }
          .build()
      )
      .build()

  fun SongItem.toLibraryMediaItem(path: String): MediaItem =
    MediaItem.Builder()
      .setMediaId("$path/$id")
      .setMediaMetadata(
        MediaMetadata.Builder()
          .setTitle(title)
          .setDisplayTitle(title)
          .setSubtitle(episodeSubtitle(id, artists.joinToString(", ") { it.name }))
          .setArtist(artists.joinToString(", ") { it.name })
          .setArtworkUri(thumbnail.toUri())
          .setIsPlayable(true)
          .setIsBrowsable(false)
          .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
          .setExtras(songExtras(id, explicit).withEpisodeCompletion(id, isPodcastEpisode))
          .setSupportedCommands(SONG_ACTIONS)
          .build()
      )
      .build()

  fun Playlist.toBrowsableMediaItem(): MediaItem =
    browsableMediaItem(
      "${MusicService.PLAYLIST}/$id",
      playlist.name,
      context.resources.getQuantityString(R.plurals.n_song, songCount, songCount),
      thumbnails.firstOrNull()?.toUri(),
      MediaMetadata.MEDIA_TYPE_PLAYLIST,
      singleItemStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
    )

  fun SpotifyCuratedPlaylist.toBrowsableMediaItem(): MediaItem =
    browsableMediaItem(
      "${MusicService.SPOTIFY_PLAYLIST}/$id",
      title,
      subtitle,
      coverUrl.toUri(),
      MediaMetadata.MEDIA_TYPE_PLAYLIST,
      singleItemStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
    )

  fun SpotifyShow.toBrowsableMediaItem(): MediaItem =
    browsableMediaItem(
      "${MusicService.SPOTIFY_SHOW}/$id",
      name,
      listOfNotNull(context.getString(R.string.podcast), publisher?.takeIf { it.isNotBlank() })
        .joinToString(" • "),
      (images.firstOrNull { it.width in 200..400 }?.url ?: images.firstOrNull()?.url)?.toUri(),
      MediaMetadata.MEDIA_TYPE_PODCAST,
      singleItemStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
    )

  fun PlaylistItem.toBrowsableMediaItem(): MediaItem =
    browsableMediaItem(
      "${MusicService.YOUTUBE_PLAYLIST}/$id",
      title,
      if (isPodcast) {
        listOfNotNull(context.getString(R.string.podcast), author?.name).joinToString(" • ")
      } else {
        author?.name ?: "YouTube Music"
      },
      thumbnail?.toUri(),
      MediaMetadata.MEDIA_TYPE_PLAYLIST,
      singleItemStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
    )

  fun AlbumItem.toBrowsableMediaItem(): MediaItem =
    browsableMediaItem(
      "${MusicService.YOUTUBE_PLAYLIST}/$playlistId",
      title,
      listOfNotNull(
          context.getString(R.string.album_label),
          artists?.joinToString { it.name }?.takeIf { it.isNotEmpty() },
        )
        .joinToString(" \u2022 "),
      thumbnail.toUri(),
      MediaMetadata.MEDIA_TYPE_ALBUM,
      singleItemStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
    )

  fun YTItem.toSearchMediaItem(parentId: String): MediaItem? =
    when (this) {
      is SongItem -> toLibraryMediaItem(parentId)
      is AlbumItem -> toBrowsableMediaItem()
      is PlaylistItem -> toBrowsableMediaItem()
      is ArtistItem ->
        browsableMediaItem(
          "${MusicService.YOUTUBE_ARTIST}/$id",
          title,
          context.getString(R.string.artist_label),
          thumbnail?.toUri(),
          MediaMetadata.MEDIA_TYPE_ARTIST,
          singleItemStyle = artistItemStyle(true),
        )
    }

  fun MediaItem.withGroupTitle(title: String): MediaItem {
    val extras =
      Bundle(mediaMetadata.extras ?: Bundle()).apply {
        putString(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE, title)
      }
    return buildUpon().setMediaMetadata(mediaMetadata.buildUpon().setExtras(extras).build()).build()
  }

  fun MediaItem.withSupportedCommands(vararg commands: String): MediaItem =
    buildUpon()
      .setMediaMetadata(mediaMetadata.buildUpon().setSupportedCommands(commands.toList()).build())
      .build()

  fun artistItemStyle(isAutomotive: Boolean): Int =
    if (isAutomotive) {
      MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_CATEGORY_LIST_ITEM
    } else {
      MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM
    }

  fun MediaLibraryService.LibraryParams?.withContentStyleHints(
    isAutomotive: Boolean
  ): MediaLibraryService.LibraryParams {
    val extras =
      Bundle(this?.extras ?: Bundle()).apply {
        if (isAutomotive) {
          putInt(
            MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
            MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
          )
          putInt(
            MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
            MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
          )
        }
      }

    return MediaLibraryService.LibraryParams.Builder()
      .setOffline(this?.isOffline ?: false)
      .setRecent(this?.isRecent ?: false)
      .setSuggested(this?.isSuggested ?: false)
      .setExtras(extras)
      .build()
  }

  fun <T> List<T>.paginate(page: Int, pageSize: Int): List<T> {
    if (page < 0 || pageSize < 1 || isEmpty()) return emptyList()
    if (pageSize == Int.MAX_VALUE) return this
    val fromIndex = page.toLong() * pageSize
    if (fromIndex >= size) return emptyList()
    return subList(fromIndex.toInt(), minOf(fromIndex.toInt() + pageSize, size))
  }

  private fun episodeSubtitle(id: String, artists: String): String {
    val progress = PodcastProgress.get(id) ?: return artists
    val mark =
      when {
        progress.finished -> "✓"
        progress.isInProgress -> {
          val fraction = progress.fraction ?: return artists
          val filled = (fraction * PROGRESS_CELLS).toInt().coerceIn(1, PROGRESS_CELLS - 1)
          "▰".repeat(filled) + "▱".repeat(PROGRESS_CELLS - filled)
        }
        else -> return artists
      }
    return if (artists.isEmpty()) mark else "$mark  $artists"
  }

  private fun Bundle.withEpisodeCompletion(id: String, isEpisode: Boolean): Bundle {
    val progress = PodcastProgress.get(id)
    if (!isEpisode && progress == null) return this
    when {
      progress?.finished == true ->
        putInt(
          MediaConstants.EXTRAS_KEY_COMPLETION_STATUS,
          MediaConstants.EXTRAS_VALUE_COMPLETION_STATUS_FULLY_PLAYED,
        )
      progress?.isInProgress == true -> {
        putInt(
          MediaConstants.EXTRAS_KEY_COMPLETION_STATUS,
          MediaConstants.EXTRAS_VALUE_COMPLETION_STATUS_PARTIALLY_PLAYED,
        )
        progress.fraction?.let {
          putDouble(MediaConstants.EXTRAS_KEY_COMPLETION_PERCENTAGE, it.toDouble())
        }
      }
      else ->
        putInt(
          MediaConstants.EXTRAS_KEY_COMPLETION_STATUS,
          MediaConstants.EXTRAS_VALUE_COMPLETION_STATUS_NOT_PLAYED,
        )
    }
    return this
  }

  private fun songExtras(songId: String, explicit: Boolean): Bundle =
    playableMediaItemExtras().apply {
      if (explicit) {
        putLong(
          MediaConstants.EXTRAS_KEY_IS_EXPLICIT,
          MediaConstants.EXTRAS_VALUE_ATTRIBUTE_PRESENT,
        )
      }
      if (downloadUtil.downloads.value[songId]?.state == Download.STATE_COMPLETED) {
        putLong(
          MediaConstants.EXTRAS_KEY_DOWNLOAD_STATUS,
          MediaConstants.EXTRAS_VALUE_STATUS_DOWNLOADED,
        )
      }
    }

  private fun playableMediaItemExtras(): Bundle =
    contentStyleExtras(singleItemStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM)

  private fun contentStyleExtras(
    browsableStyle: Int? = null,
    playableStyle: Int? = null,
    singleItemStyle: Int? = null,
  ): Bundle =
    Bundle().apply {
      browsableStyle?.let { putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, it) }
      playableStyle?.let { putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, it) }
      singleItemStyle?.let { putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_SINGLE_ITEM, it) }
    }

  companion object {
    private const val PROGRESS_CELLS = 6
    val SONG_ACTIONS =
      listOf(MediaSessionConstants.ACTION_ITEM_LIKE, MediaSessionConstants.ACTION_ITEM_PLAY_NEXT)
  }
}
