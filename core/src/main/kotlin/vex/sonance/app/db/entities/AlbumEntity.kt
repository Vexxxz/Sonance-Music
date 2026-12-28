package vex.sonance.app.db.entities

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import vex.sonance.innertube.YouTube

@Immutable
@Entity(tableName = "album")
data class AlbumEntity(
  @PrimaryKey val id: String,
  val playlistId: String? = null,
  val title: String,
  val year: Int? = null,
  val thumbnailUrl: String? = null,
  val themeColor: Int? = null,
  val songCount: Int,
  val duration: Int,
  @ColumnInfo(defaultValue = "0") val explicit: Boolean = false,
  val lastUpdateTime: LocalDateTime = LocalDateTime.now(),
  val bookmarkedAt: LocalDateTime? = null,
  val likedDate: LocalDateTime? = null,
  val inLibrary: LocalDateTime? = null,
  val description: String? = null,
  @ColumnInfo(name = "isLocal", defaultValue = false.toString()) val isLocal: Boolean = false,
  @ColumnInfo(name = "isUploaded", defaultValue = false.toString()) val isUploaded: Boolean = false,
) {
  fun localToggleLike(): AlbumEntity =
    copy(bookmarkedAt = if (bookmarkedAt != null) null else LocalDateTime.now())

  fun toggleUploaded(): AlbumEntity = copy(isUploaded = !isUploaded)

  fun toggleLibrary(): AlbumEntity =
    copy(inLibrary = if (inLibrary != null) null else LocalDateTime.now())

  fun toggleLike(): AlbumEntity =
    localToggleLike().also {
      if (playlistId != null) {
        CoroutineScope(Dispatchers.IO).launch {
          YouTube.likePlaylist(playlistId, bookmarkedAt == null)
        }
      }
    }
}
