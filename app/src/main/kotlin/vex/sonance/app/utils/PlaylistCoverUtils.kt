package vex.sonance.app.utils

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import com.yalantis.ucrop.UCrop
import java.io.File
import vex.sonance.app.db.entities.PlaylistSong

private const val PLAYLIST_COVERS_DIR = "playlist_covers"

fun createPlaylistTempCropTarget(context: Context): Pair<File, Uri> {
  val file = File(context.cacheDir, "playlist_cover_crop_${System.currentTimeMillis()}.jpg")
  val providerUri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
  return file to providerUri
}

fun buildPlaylistCoverCropIntent(
  context: Context,
  sourceUri: Uri,
  destUri: Uri,
  toolbarTitle: String,
  darkTheme: Boolean,
  surfaceColor: Int,
  onSurfaceColor: Int,
): Intent {
  val options =
    UCrop.Options().apply {
      setCompressionFormat(Bitmap.CompressFormat.JPEG)
      setCompressionQuality(90)
      setHideBottomControls(true)
      setToolbarTitle(toolbarTitle)
      setStatusBarLight(!darkTheme)
      setToolbarColor(surfaceColor)
      setToolbarWidgetColor(onSurfaceColor)
      setRootViewBackgroundColor(surfaceColor)
      setLogoColor(surfaceColor)
    }

  return UCrop.of(sourceUri, destUri)
    .withAspectRatio(1f, 1f)
    .withOptions(options)
    .getIntent(context)
    .apply {
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
    }
}

/**
 * Copies [sourceUri] into app internal storage (`filesDir/playlist_covers`) so the cover survives
 * cache cleanups and retains read permission across app restarts.
 */
fun persistPlaylistCoverImage(context: Context, sourceUri: Uri): String? {
  return try {
    val dir = File(context.filesDir, PLAYLIST_COVERS_DIR).apply { mkdirs() }
    val destFile = File(dir, "cover_${System.currentTimeMillis()}.jpg")
    context.contentResolver.openInputStream(sourceUri)?.use { input ->
      destFile.outputStream().use { output -> input.copyTo(output) }
    } ?: return null
    if (destFile.length() == 0L) {
      destFile.delete()
      return null
    }
    Uri.fromFile(destFile).toString()
  } catch (_: Exception) {
    null
  }
}

fun deleteLocalPlaylistCoverFile(uriString: String?) {
  if (uriString.isNullOrBlank()) return
  try {
    val parsed = Uri.parse(uriString)
    val path = parsed.path ?: return
    val file = File(path)
    if (file.exists() && file.parentFile?.name == PLAYLIST_COVERS_DIR) {
      file.delete()
    }
  } catch (_: Exception) {}
}

fun isLocalCustomPlaylistCover(uriString: String?): Boolean {
  if (uriString.isNullOrBlank()) return false
  return uriString.contains(PLAYLIST_COVERS_DIR) ||
    uriString.contains("studio_square_thumbnail") ||
    uriString.contains("content://com.echomusic.music") ||
    uriString.startsWith("file://")
}

/**
 * Picks up to [limit] distinct album/track thumbnails from the first distinct artists in [songs].
 * Falls back to remaining distinct album/track thumbnails when a playlist has fewer than [limit]
 * artists.
 */
fun computeFirstArtistThumbnails(songs: List<PlaylistSong>, limit: Int = 4): List<String> {
  if (songs.isEmpty() || limit <= 0) return emptyList()
  val seenArtists = HashSet<String>()
  val result = ArrayList<String>(limit)

  for (ps in songs) {
    val thumb =
      ps.song.album?.thumbnailUrl?.takeIf { it.isNotBlank() }
        ?: ps.song.song.thumbnailUrl?.takeIf { it.isNotBlank() }
        ?: continue
    val artistKey =
      ps.song.artists.firstOrNull()?.let { artist ->
        artist.id.takeIf { it.isNotBlank() } ?: artist.name.trim().lowercase()
      } ?: ps.song.song.id
    if (seenArtists.add(artistKey) && thumb !in result) {
      result.add(thumb)
      if (result.size >= limit) return result
    }
  }

  for (ps in songs) {
    val thumb =
      ps.song.album?.thumbnailUrl?.takeIf { it.isNotBlank() }
        ?: ps.song.song.thumbnailUrl?.takeIf { it.isNotBlank() }
        ?: continue
    if (thumb !in result) {
      result.add(thumb)
      if (result.size >= limit) break
    }
  }

  return result
}
