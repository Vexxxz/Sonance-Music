package vex.sonance.app.models

import vex.sonance.app.db.entities.Song
import vex.sonance.app.db.entities.SongEntity
import vex.sonance.app.ui.utils.resize
import vex.sonance.innertube.models.SongItem

/** Converts this [MediaMetadata] into a Room [SongEntity] for library persistence. */
fun MediaMetadata.toSongEntity(): SongEntity =
  SongEntity(
    id = id,
    title = title,
    duration = duration,
    thumbnailUrl = thumbnailUrl,
    albumId = album?.id,
    albumName = album?.title,
    explicit = explicit,
    liked = liked,
    likedDate = likedDate,
    inLibrary = inLibrary,
    libraryAddToken = libraryAddToken,
    libraryRemoveToken = libraryRemoveToken,
    isVideo = isVideoSong,
  )

/** Converts a Room [Song] with relations into playback [MediaMetadata]. */
fun Song.toMediaMetadata(): MediaMetadata =
  MediaMetadata(
    id = song.id,
    title = song.title,
    artists = artists.map { MediaMetadata.Artist(id = it.id, name = it.name) },
    duration = song.duration,
    thumbnailUrl = song.thumbnailUrl,
    album =
      album?.let { MediaMetadata.Album(id = it.id, title = it.title) }
        ?: song.albumId?.let { albumId ->
          MediaMetadata.Album(id = albumId, title = song.albumName.orEmpty())
        },
    explicit = song.explicit,
    musicVideoType = if (song.isVideo) "MUSIC_VIDEO_TYPE_OMV" else null,
    suggestedBy = null,
    source = QueueItemSource.USER,
  )

/** Converts an InnerTube [SongItem] into playback [MediaMetadata] with resized artwork. */
fun SongItem.toMediaMetadata(): MediaMetadata =
  MediaMetadata(
    id = id,
    title = title,
    artists = artists.map { MediaMetadata.Artist(id = it.id, name = it.name) },
    duration = duration ?: -1,
    thumbnailUrl = thumbnail.resize(1200, 1200),
    album = album?.let { MediaMetadata.Album(id = it.id, title = it.name) },
    explicit = explicit,
    setVideoId = setVideoId,
    musicVideoType = musicVideoType,
    libraryAddToken = libraryAddToken,
    libraryRemoveToken = libraryRemoveToken,
    suggestedBy = null,
    source = QueueItemSource.USER,
  )
