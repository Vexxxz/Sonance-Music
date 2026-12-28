package vex.sonance.innertube.utils

import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.pages.LibraryPage
import vex.sonance.innertube.pages.PlaylistPage

private const val MAX_CONTINUATION_REQUESTS = 50
private const val MAX_CONSECUTIVE_EMPTY_RESPONSES = 2
private val SUPPORTED_SAPISID_COOKIES = listOf("SAPISID", "__Secure-3PAPISID", "__Secure-1PAPISID")

/**
 * Re-throws [CancellationException] caught by `runCatching` so structured concurrency cancellation
 * propagates to callers rather than turning into a failed [Result].
 */
private fun <T> Result<T>.rethrowCancellation(): Result<T> = also {
  val exception = exceptionOrNull()
  if (exception is CancellationException) throw exception
}

private suspend inline fun <TItem> collectContinuationPages(
  initialItems: List<TItem>,
  initialContinuation: String?,
  errorMessage: String,
  crossinline fetchPage: suspend (String) -> Result<Pair<List<TItem>, String?>>,
): List<TItem> {
  val items = initialItems.toMutableList()
  var continuation = initialContinuation
  val seenContinuations = mutableSetOf<String>()
  var requestCount = 0
  var consecutiveEmptyResponses = 0

  while (continuation != null && requestCount < MAX_CONTINUATION_REQUESTS) {
    if (!seenContinuations.add(continuation)) break
    requestCount++

    // Propagate transient failures instead of silently truncating the paginated list.
    val (pageItems, nextContinuation) =
      fetchPage(continuation).getOrElse {
        if (it is CancellationException) throw it
        throw IllegalStateException(errorMessage, it)
      }

    if (pageItems.isEmpty()) {
      consecutiveEmptyResponses++
      if (consecutiveEmptyResponses >= MAX_CONSECUTIVE_EMPTY_RESPONSES) break
    } else {
      consecutiveEmptyResponses = 0
      items += pageItems
    }

    continuation = nextContinuation
  }

  return items
}

@JvmName("completedLibrary")
suspend fun Result<PlaylistPage>.completed(): Result<PlaylistPage> = runCatching {
  val page = getOrThrow()
  val songs =
    collectContinuationPages(
      initialItems = page.songs,
      initialContinuation = page.songsContinuation,
      errorMessage = "Pagination failed while completing playlist",
    ) { token ->
      YouTube.playlistContinuation(token).map { it.songs to it.continuation }
    }
  PlaylistPage(
    playlist = page.playlist,
    songs = songs,
    songsContinuation = null,
    continuation = page.continuation,
  )
}
  .rethrowCancellation()

@JvmName("completedPlaylist")
suspend fun Result<LibraryPage>.completed(): Result<LibraryPage> = runCatching {
  val page = getOrThrow()
  val items =
    collectContinuationPages(
      initialItems = page.items,
      initialContinuation = page.continuation,
      errorMessage = "Pagination failed while completing library page",
    ) { token ->
      YouTube.libraryContinuation(token).map { it.items to it.continuation }
    }
  LibraryPage(items = items, continuation = null)
}
  .rethrowCancellation()

fun ByteArray.toHex(): String = joinToString(separator = "") { eachByte -> "%02x".format(eachByte) }

fun sha1(str: String): String = MessageDigest.getInstance("SHA-1").digest(str.toByteArray()).toHex()

fun parseCookieString(cookie: String): Map<String, String> =
  cookie
    .split(';')
    .asSequence()
    .map { it.trim() }
    .filter { it.isNotEmpty() }
    .mapNotNull { part ->
      val splitIndex = part.indexOf('=')
      if (splitIndex <= 0) null
      else part.substring(0, splitIndex).trim() to part.substring(splitIndex + 1).trim()
    }
    .toMap()

fun sanitizeCookieString(cookie: String): String =
  cookie
    .replace("\r", "")
    .replace("\n", "")
    .split(';')
    .map { it.trim() }
    .filter { part -> part.indexOf('=') > 0 }
    .joinToString("; ")

fun resolveSapisidValue(cookieMap: Map<String, String>): String? =
  SUPPORTED_SAPISID_COOKIES.firstNotNullOfOrNull { name ->
    cookieMap[name]?.takeIf(String::isNotBlank)
  }

fun hasSupportedYouTubeAuthCookie(cookie: String?): Boolean {
  if (cookie.isNullOrBlank()) return false
  return resolveSapisidValue(parseCookieString(cookie)) != null
}

fun sanitizeDataSyncId(dataSyncId: String): String {
  val trimmed = dataSyncId.trim()
  return trimmed.substringBefore("||").trim().ifBlank { trimmed.substringAfter("||", "").trim() }
}

fun String.parseTime(): Int? {
  val parts = split(":").map { it.toIntOrNull() ?: return null }
  return when (parts.size) {
    2 -> parts[0] * 60 + parts[1]
    3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
    else -> null
  }
}

fun isPrivateId(browseId: String): Boolean = browseId.contains("privately")
