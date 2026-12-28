package vex.sonance.app.localmedia

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import androidx.datastore.preferences.core.edit
import androidx.documentfile.provider.DocumentFile
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vex.sonance.app.R
import vex.sonance.app.constants.ExportDirectoryUriKey
import vex.sonance.app.constants.SongSortType
import vex.sonance.app.db.entities.ArtistEntity
import vex.sonance.app.db.entities.FormatEntity
import vex.sonance.app.db.entities.Song
import vex.sonance.app.db.entities.SongEntity
import vex.sonance.app.utils.LocalAlbumArtFetcher
import vex.sonance.app.utils.dataStore

enum class ExportDirectoryAccessState {
  READY,
  NOT_CONFIGURED,
  PERMISSION_REQUIRED,
}

data class ExportedScanResult(
  val accessState: ExportDirectoryAccessState,
  val songs: List<Song>,
)

/**
 * Reads exported audio files directly from the configured export folder (SAF tree URI or file
 * directory) and maps them into playable local [Song] items.
 */
class ExportedAudioScanner
@Inject
constructor(
  @ApplicationContext private val context: Context,
) {
  fun checkAccess(directoryUri: String): ExportDirectoryAccessState {
    if (directoryUri.isBlank()) return ExportDirectoryAccessState.NOT_CONFIGURED
    val parsedUri = runCatching { Uri.parse(directoryUri) }.getOrNull()
      ?: return ExportDirectoryAccessState.PERMISSION_REQUIRED

    return if (parsedUri.scheme.equals("file", ignoreCase = true)) {
      val path = parsedUri.path ?: return ExportDirectoryAccessState.PERMISSION_REQUIRED
      val dir = File(path)
      if (dir.exists() && dir.isDirectory && dir.canRead()) {
        ExportDirectoryAccessState.READY
      } else {
        ExportDirectoryAccessState.PERMISSION_REQUIRED
      }
    } else {
      val hasPersistedRead = hasPersistedTreeReadPermission(parsedUri)
      val treeDir = DocumentFile.fromTreeUri(context, parsedUri)
      if (hasPersistedRead && treeDir != null && treeDir.exists() && treeDir.canRead()) {
        ExportDirectoryAccessState.READY
      } else {
        ExportDirectoryAccessState.PERMISSION_REQUIRED
      }
    }
  }

  suspend fun saveExportDirectoryUri(uri: Uri) {
    context.dataStore.edit { preferences -> preferences[ExportDirectoryUriKey] = uri.toString() }
  }

  suspend fun scan(directoryUri: String): ExportedScanResult =
    withContext(Dispatchers.IO) {
      val accessState = checkAccess(directoryUri)
      if (accessState != ExportDirectoryAccessState.READY) {
        return@withContext ExportedScanResult(accessState = accessState, songs = emptyList())
      }

      val parsedUri = Uri.parse(directoryUri)
      val unknownArtist = context.getString(R.string.unknown_artist)
      val songs =
        if (parsedUri.scheme.equals("file", ignoreCase = true)) {
          scanFileDirectory(File(parsedUri.path.orEmpty()), unknownArtist)
        } else {
          scanDocumentTree(parsedUri, unknownArtist)
        }

      ExportedScanResult(accessState = ExportDirectoryAccessState.READY, songs = songs)
    }

  private fun hasPersistedTreeReadPermission(targetUri: Uri): Boolean {
    val targetDocId = runCatching { DocumentsContract.getTreeDocumentId(targetUri) }.getOrNull()
    return context.contentResolver.persistedUriPermissions.any { permission ->
      if (!permission.isReadPermission) return@any false
      permission.uri == targetUri ||
        (targetDocId != null &&
          runCatching { DocumentsContract.getTreeDocumentId(permission.uri) }.getOrNull() ==
            targetDocId)
    }
  }

  private fun scanFileDirectory(folder: File, unknownArtist: String): List<Song> {
    val entries = folder.listFiles()?.toList().orEmpty()
    return entries.mapNotNull { file ->
      if (!file.isFile || file.length() <= 0L) return@mapNotNull null
      if (isTemporaryOrHiddenExportName(file.name)) return@mapNotNull null
      val inferredMime = inferMimeType(file.name)
      if (!SupportedLocalAudio.isSupportedExport(file.name, inferredMime)) return@mapNotNull null

      readAudioEntry(
        uri = Uri.fromFile(file),
        displayName = file.name,
        mimeType = inferredMime,
        sizeBytes = file.length(),
        lastModifiedMs = file.lastModified(),
        unknownArtist = unknownArtist,
      )
    }
  }

  private fun scanDocumentTree(treeUri: Uri, unknownArtist: String): List<Song> {
    val root = DocumentFile.fromTreeUri(context, treeUri) ?: return emptyList()
    return root.listFiles().mapNotNull { doc ->
      if (doc.isDirectory || doc.length() <= 0L) return@mapNotNull null
      val name = doc.name ?: return@mapNotNull null
      if (isTemporaryOrHiddenExportName(name)) return@mapNotNull null
      val mimeType = doc.type?.takeIf(String::isNotBlank) ?: inferMimeType(name)
      if (!SupportedLocalAudio.isSupportedExport(name, mimeType)) return@mapNotNull null

      readAudioEntry(
        uri = doc.uri,
        displayName = name,
        mimeType = mimeType,
        sizeBytes = doc.length(),
        lastModifiedMs = doc.lastModified(),
        unknownArtist = unknownArtist,
      )
    }
  }

  private fun readAudioEntry(
    uri: Uri,
    displayName: String,
    mimeType: String,
    sizeBytes: Long,
    lastModifiedMs: Long,
    unknownArtist: String,
  ): Song {
    var title: String? = null
    var artist: String? = null
    var album: String? = null
    var year: Int? = null
    var durationSec = 0

    val retriever = MediaMetadataRetriever()
    try {
      if (uri.scheme.equals("file", ignoreCase = true)) {
        uri.path?.let { retriever.setDataSource(it) }
      } else {
        retriever.setDataSource(context, uri)
      }
      title =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.trim()?.takeIf {
          it.isNotBlank()
        }
      artist =
        (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST))
          ?.trim()
          ?.takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
      album =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.trim()?.takeIf {
          it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true)
        }
      year =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
          ?.let { Regex("(19|20)\\d{2}").find(it)?.value?.toIntOrNull() }
      val durationMs =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
          ?: 0L
      if (durationMs > 0L) {
        durationSec = (durationMs / 1000L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
      }
    } catch (_: Exception) {
      // Metadata extraction is best-effort; fallback cleanly to filename/defaults.
    } finally {
      runCatching { retriever.release() }
    }

    val uriId = uri.toString()
    val fallbackTitle = displayName.substringBeforeLast('.').ifBlank { displayName }
    val resolvedTitle = title ?: fallbackTitle
    val resolvedArtist = artist ?: unknownArtist
    val artistNames =
      resolvedArtist.split(ArtistSeparators).map(String::trim).filter(String::isNotBlank).ifEmpty {
        listOf(unknownArtist)
      }
    val artists =
      artistNames.mapIndexed { index, name ->
        ArtistEntity(
          id = "EXPORT_ARTIST_${stableHash("$name|$index")}",
          name = name,
          isLocal = true,
        )
      }
    val modifiedDate =
      lastModifiedMs
        .takeIf { it > 0L }
        ?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), ZoneId.systemDefault()) }

    return Song(
      song =
        SongEntity(
          id = uriId,
          title = resolvedTitle,
          duration = durationSec,
          thumbnailUrl = LocalAlbumArtFetcher.embeddedArtUri(uri),
          albumName = album,
          year = year,
          dateModified = modifiedDate,
          inLibrary = modifiedDate,
          isLocal = true,
        ),
      artists = artists,
      album = null,
      format =
        FormatEntity(
          id = uriId,
          itag = 0,
          mimeType = mimeType,
          codecs = "",
          bitrate = 0,
          sampleRate = null,
          contentLength = sizeBytes,
          loudnessDb = null,
          playbackUrl = null,
        ),
    )
  }

  private fun stableHash(source: String): String =
    UUID.nameUUIDFromBytes(source.toByteArray(StandardCharsets.UTF_8)).toString().replace("-", "")

  companion object {
    private val ArtistSeparators = Regex("[,;/&]")

    fun isTemporaryOrHiddenExportName(name: String): Boolean {
      val trimmed = name.trim()
      return trimmed.isEmpty() ||
        trimmed.startsWith(".") ||
        trimmed.startsWith("export_") ||
        trimmed.endsWith(".tmp", ignoreCase = true)
    }

    fun inferMimeType(displayName: String): String =
      when (displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
        "flac" -> "audio/flac"
        "mp3" -> "audio/mpeg"
        "m4a", "m4b", "m4p" -> "audio/mp4"
        "aac" -> "audio/aac"
        "ogg", "oga" -> "audio/ogg"
        "opus" -> "audio/opus"
        "wav" -> "audio/wav"
        "webm", "weba" -> "audio/webm"
        "mka" -> "audio/x-matroska"
        else -> "audio/*"
      }

    fun sortExportedSongs(
      songs: List<Song>,
      sortType: SongSortType,
      descending: Boolean,
    ): List<Song> {
      val sorted =
        when (sortType) {
          SongSortType.CREATE_DATE ->
            songs.sortedWith(
              compareBy<Song> { it.song.dateModified ?: LocalDateTime.MIN }
                .thenBy { it.song.title.lowercase(Locale.ROOT) }
            )
          SongSortType.NAME -> songs.sortedBy { it.song.title.lowercase(Locale.ROOT) }
          SongSortType.ARTIST ->
            songs.sortedWith(
              compareBy<Song> { song ->
                song.artists.joinToString("") { it.name }.lowercase(Locale.ROOT)
              }
                .thenBy { it.song.title.lowercase(Locale.ROOT) }
            )
          SongSortType.PLAY_TIME ->
            songs.sortedWith(
              compareBy<Song> { it.song.duration }.thenBy { it.song.title.lowercase(Locale.ROOT) }
            )
        }
      return if (descending) sorted.asReversed() else sorted
    }
  }
}
