package vex.sonance.app.localmedia

import java.util.Locale

object SupportedLocalAudio {
  private val supportedExtensions =
    setOf(
      "aac",
      "flac",
      "m4a",
      "m4b",
      "m4p",
      "mka",
      "mp3",
      "oga",
      "ogg",
      "opus",
      "wav",
      "weba",
    )

  private val blockedExtensions =
    setOf(
      "3ga",
      "3gp",
      "amr",
      "ape",
      "cue",
      "dff",
      "dsd",
      "dsf",
      "iso",
      "mid",
      "midi",
      "mp4",
      "tta",
      "webm",
      "wv",
      "wvc",
    )

  private val supportedMimeTypes =
    setOf(
      "audio/aac",
      "audio/aac-adts",
      "audio/flac",
      "audio/mp4",
      "audio/mpeg",
      "audio/ogg",
      "audio/opus",
      "audio/wav",
      "audio/wave",
      "audio/webm",
      "audio/x-aac",
      "audio/x-flac",
      "audio/x-m4a",
      "audio/x-mka",
      "audio/x-matroska",
      "audio/x-mpeg",
      "audio/x-wav",
      "application/ogg",
    )

  fun isSupported(displayName: String?, mimeType: String?): Boolean {
    val extension = extractExtension(displayName)
    if (extension in blockedExtensions) return false
    if (extension in supportedExtensions) return true

    return normalizeMimeType(mimeType) in supportedMimeTypes
  }

  fun isSupportedExport(displayName: String?, mimeType: String?): Boolean {
    val extension = extractExtension(displayName)
    if (extension == "webm") return true
    return isSupported(displayName, mimeType)
  }

  fun isSupportedMimeType(mimeType: String?): Boolean {
    val normalized = normalizeMimeType(mimeType)
    return normalized in supportedMimeTypes || normalized == "audio/*"
  }

  private fun extractExtension(displayName: String?): String =
    displayName
      ?.substringAfterLast('.', missingDelimiterValue = "")
      ?.lowercase(Locale.ROOT)
      .orEmpty()

  private fun normalizeMimeType(mimeType: String?): String =
    mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
}
