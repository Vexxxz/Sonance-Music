package vex.sonance.core.mapping

import vex.sonance.app.db.entities.Playlist as DbPlaylist
import vex.sonance.app.db.entities.PlaylistEntity
import vex.sonance.app.db.entities.Song as DbSong
import vex.sonance.app.db.entities.SongEntity
import vex.sonance.domain.models.AlbumRef
import vex.sonance.domain.models.ArtistRef
import vex.sonance.domain.models.Playlist as DomainPlaylist
import vex.sonance.domain.models.Song as DomainSong

private const val LOCAL_ALBUM_PREFIX = "LOCAL_ALBUM_"

/** Maps a database [DbSong] relation aggregate to a [DomainSong]. */
fun DbSong.toDomain(): DomainSong =
  DomainSong(
    id = song.id,
    title = song.title,
    artists = artists.map { ArtistRef(id = it.id, name = it.name) },
    album =
      album?.let { AlbumRef(id = it.id, title = it.title) }
        ?: song.albumId?.let { AlbumRef(id = it, title = song.albumName.orEmpty()) },
    durationSeconds = song.duration,
    thumbnailUrl = thumbnailUrl,
    isExplicit = song.explicit,
    isLocal = song.isLocal,
    liked = song.liked,
    totalPlayTimeMs = song.totalPlayTime,
  )

/**
 * Maps a standalone [SongEntity] row to a [DomainSong], resolving local MediaStore artwork when
 * needed.
 */
fun SongEntity.toDomain(): DomainSong =
  DomainSong(
    id = id,
    title = title,
    artists = emptyList(),
    album = albumId?.let { AlbumRef(id = it, title = albumName.orEmpty()) },
    durationSeconds = duration,
    thumbnailUrl = resolveSongEntityThumbnail(),
    isExplicit = explicit,
    isLocal = isLocal,
    liked = liked,
    totalPlayTimeMs = totalPlayTime,
  )

/** Maps a database [DbPlaylist] relation aggregate to a [DomainPlaylist]. */
fun DbPlaylist.toDomain(): DomainPlaylist =
  DomainPlaylist(
    id = playlist.id,
    name = playlist.name,
    songCount = songCount,
    thumbnailUrl = thumbnails.firstOrNull() ?: playlist.thumbnailUrl,
  )

/** Maps a [PlaylistEntity] row to a [DomainPlaylist]. */
fun PlaylistEntity.toDomain(songCount: Int = 0): DomainPlaylist =
  DomainPlaylist(
    id = id,
    name = name,
    songCount = songCount,
    thumbnailUrl = thumbnailUrl,
  )

private fun SongEntity.resolveSongEntityThumbnail(): String? {
  if (thumbnailUrl != null) return thumbnailUrl
  if (!isLocal) return null

  val mediaStoreAlbumId = albumId?.removePrefix(LOCAL_ALBUM_PREFIX)?.toLongOrNull()
  return if (mediaStoreAlbumId != null && mediaStoreAlbumId > 0) {
    "content://media/external/audio/albumart/$mediaStoreAlbumId"
  } else {
    id
  }
}
