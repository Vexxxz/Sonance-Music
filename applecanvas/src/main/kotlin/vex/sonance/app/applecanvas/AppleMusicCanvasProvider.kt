package vex.sonance.app.applecanvas

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.cache.HttpCache
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.KotlinxSerializationConverter
import io.ktor.serialization.kotlinx.json.json
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import vex.sonance.app.canvas.AppleMusicTokenProvider
import vex.sonance.app.canvas.CanvasArtwork

private object AppleCanvasLogger {
  fun d(msg: String) = println("AppleMusicCanvas: D: $msg")

  fun w(msg: String) = println("AppleMusicCanvas: W: $msg")

  fun e(t: Throwable, msg: String) {
    println("AppleMusicCanvas: E: $msg")
    t.printStackTrace()
  }
}

/**
 * Fetches Apple Music album motion artwork (HLS canvas) via the AMP catalog API (`editorialVideo`)
 * and caches results for 24 hours.
 */
object AppleMusicCanvasProvider {
  private const val AMP_BASE_URL = "https://amp-api.music.apple.com"
  private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
  private const val CACHE_TTL_MS = 1000L * 60 * 60 * 24 // 24 hours
  private const val MIN_MATCH_SCORE = 20
  private val ARTIST_SPLIT_REGEX =
    Regex(
      "(?:\\s*,\\s*|\\s*&\\s*|\\s+×\\s+|\\s+x\\s+|\\bfeat\\.?\\b|\\bft\\.?\\b|\\bfeaturing\\b|\\bwith\\b)",
      RegexOption.IGNORE_CASE,
    )
  private val NON_ALNUM_REGEX = Regex("[^a-z0-9\\s]")
  private val MULTI_SPACE_REGEX = Regex("\\s+")

  private val commonBlacklist = listOf("playlist", "set list", "essentials", "session")
  private val collectionBlacklist = listOf("dj mix", "mixed", "apple music", "today's hits")
  private val editionWords =
    listOf("deluxe", "expanded", "remastered", "remix", "version", "edit", "mix", "bonus")
  private val preferredVideoKeys =
    listOf(
      "motionSquareVideo1x1",
      "motionDetailSquare",
      "motionTallVideo3x4",
      "motionDetailTall",
      "motionDetailRaw",
      "motionDetailStatic",
    )

  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    explicitNulls = false
  }

  private val client by lazy {
    HttpClient(OkHttp) {
      install(ContentNegotiation) {
        json(json)
        register(ContentType.Text.JavaScript, KotlinxSerializationConverter(json))
      }
      install(HttpTimeout) {
        connectTimeoutMillis = 15_000
        requestTimeoutMillis = 25_000
        socketTimeoutMillis = 25_000
      }
      install(ContentEncoding) {
        gzip()
        deflate()
      }
      install(HttpCache)
      expectSuccess = false
    }
  }

  private data class CacheEntry(
    val value: CanvasArtwork?,
    val expiresAtMs: Long,
  )

  private val cache = ConcurrentHashMap<String, CacheEntry>()

  suspend fun getByAlbumArtist(
    album: String,
    artist: String,
    storefront: String = "us",
  ): CanvasArtwork? {
    AppleCanvasLogger.d("getByAlbumArtist: album='$album', artist='$artist'")
    val key = cacheKey("sa", album, artist, storefront)
    cache[key]
      ?.takeIf { it.expiresAtMs > System.currentTimeMillis() }
      ?.let {
        return it.value
      }

    return searchAndFetchMotion(album, artist, album, storefront, "albums")?.also {
      cache[key] = CacheEntry(it, System.currentTimeMillis() + CACHE_TTL_MS)
    }
  }

  suspend fun getBySongArtist(
    song: String,
    artist: String,
    album: String? = null,
    storefront: String = "us",
  ): CanvasArtwork? {
    val key = cacheKey("song", song, artist, album.orEmpty(), storefront)
    cache[key]
      ?.takeIf { it.expiresAtMs > System.currentTimeMillis() }
      ?.let {
        return it.value
      }

    return searchAndFetchMotion(song, artist, album, storefront, "songs")?.also {
      cache[key] = CacheEntry(it, System.currentTimeMillis() + CACHE_TTL_MS)
    }
  }

  suspend fun getByAlbumId(
    albumId: String,
    storefront: String = "us",
  ): CanvasArtwork? {
    val key = cacheKey("id", albumId, storefront)
    cache[key]
      ?.takeIf { it.expiresAtMs > System.currentTimeMillis() }
      ?.let {
        return it.value
      }

    val result = fetchMotionArtwork(albumId, storefront, fallbackArtist = null)
    cache[key] = CacheEntry(result, System.currentTimeMillis() + CACHE_TTL_MS)
    return result
  }

  private suspend fun searchAndFetchMotion(
    term: String,
    artist: String,
    album: String?,
    storefront: String,
    type: String,
  ): CanvasArtwork? = runCatching {
    AppleCanvasLogger.d("searching for $type: $term (album: $album) in $storefront")
    val baseQuery = if (term.contains(artist, ignoreCase = true)) term else "$artist $term"
    val query =
      if (!album.isNullOrBlank() && !baseQuery.contains(album, ignoreCase = true)) {
        "$baseQuery $album"
      } else {
        baseQuery
      }

    val root =
      fetchAmpJson(
        url = "$AMP_BASE_URL/v1/catalog/$storefront/search",
        failureLog = { status -> AppleCanvasLogger.w("search failed with status $status") },
      ) {
        parameter("term", query)
        parameter("types", type)
        parameter("limit", "10")
        parameter("extend", "editorialVideo")
        parameter("include", "albums")
      } ?: return@runCatching null

    val results =
      root["results"]?.jsonObject?.get(type)?.jsonObject?.get("data")?.jsonArray
        ?: return@runCatching null

    val scoredResults =
      results
        .mapNotNull { scoreSearchItem(it, term, artist, album, type) }
        .sortedByDescending { it.first }

    AppleCanvasLogger.d("Found ${scoredResults.size} scored results for term '$term'")

    for ((score, item) in scoredResults) {
      if (score < MIN_MATCH_SCORE) {
        AppleCanvasLogger.d("skipping result with low score: $score")
        continue
      }
      resolveMotionFromItem(item.jsonObject, storefront)?.let {
        return@runCatching it
      }
    }

    AppleCanvasLogger.d(
      "no canvas found in resolution/lookup for $term after ${scoredResults.size} results"
    )
    null
  }
    .onFailure {
      if (it is CancellationException) throw it
      AppleCanvasLogger.e(it, "error in searchAndFetchMotion for $term")
    }
    .getOrNull()

  private fun scoreSearchItem(
    item: JsonElement,
    term: String,
    artist: String,
    album: String?,
    type: String,
  ): Pair<Int, JsonElement>? {
    val obj = item.jsonObject
    val attributes = obj["attributes"]?.jsonObject ?: return null
    val resultArtistName = attributes["artistName"]?.jsonPrimitive?.contentOrNull.orEmpty()
    val resultName = attributes["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
    val resultCollectionName =
      attributes["collectionName"]?.jsonPrimitive?.contentOrNull
        ?: attributes["albumName"]?.jsonPrimitive?.contentOrNull
        ?: ""

    val nameLower = resultName.lowercase(Locale.ROOT)
    val collectionLower = resultCollectionName.lowercase(Locale.ROOT)
    val isBlacklisted =
      commonBlacklist.any { it in nameLower || it in collectionLower } ||
        collectionBlacklist.any { it in collectionLower }
    if (isBlacklisted) {
      AppleCanvasLogger.d(
        "  - Skipping blacklisted result: '$resultName' (Album: '$resultCollectionName')"
      )
      return null
    }

    if (!artistsMatchStrictly(resultArtistName, artist)) return null

    val normTerm = normalizeForMatch(term)
    val normResultName = normalizeForMatch(resultName)
    val normResultColl = normalizeForMatch(resultCollectionName)
    val normAlbum = album?.let(::normalizeForMatch).orEmpty()

    var score = if (normalizeForMatch(resultArtistName) == normalizeForMatch(artist)) 12 else 6

    val nameMatch = normResultName.isNotEmpty() && normResultName == normTerm
    val nameFuzzy = !nameMatch && tokensMatchStrictly(normTerm, normResultName)
    score +=
      when {
        nameMatch -> 16
        nameFuzzy -> 9
        else -> {
          val albumMatchesTerm =
            normAlbum.isNotEmpty() &&
              (normResultColl == normAlbum || tokensMatchStrictly(normAlbum, normResultColl))
          if (type == "songs" || !albumMatchesTerm) return null
          -4
        }
      }

    for (word in editionWords) {
      val inTerm = containsWholeWord(term, word)
      val inResult = containsWholeWord(resultName, word)
      if (inTerm && inResult) score += 5 else if (!inTerm && inResult) return null
    }

    if (normAlbum.isNotEmpty() && normResultColl.isNotEmpty()) {
      score +=
        when {
          normResultColl == normAlbum -> 20
          tokensMatchStrictly(normAlbum, normResultColl) -> 10
          else -> 0
        }
    }

    AppleCanvasLogger.d(
      "  - Result: '$resultName' by '$resultArtistName' (Album: '$resultCollectionName', ID: ${obj["id"]}) -> Score: $score"
    )
    return score to item
  }

  private fun normalizeForMatch(raw: String): String =
    raw.lowercase(Locale.ROOT).replace(NON_ALNUM_REGEX, " ").replace(MULTI_SPACE_REGEX, " ").trim()

  private fun containsWholeWord(text: String, word: String): Boolean =
    Regex("\\b${Regex.escape(word)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(text)

  private fun artistsMatchStrictly(actual: String, expected: String): Boolean {
    val actualList =
      actual.split(ARTIST_SPLIT_REGEX).map(::normalizeForMatch).filter { it.isNotBlank() }
    val expectedList =
      expected.split(ARTIST_SPLIT_REGEX).map(::normalizeForMatch).filter { it.isNotBlank() }
    if (actualList.isEmpty() || expectedList.isEmpty()) return false
    return expectedList.any { exp ->
      val expWords = exp.split(' ').filter { it.isNotBlank() }
      actualList.any { act ->
        if (act == exp) return@any true
        val actWords = act.split(' ').filter { it.isNotBlank() }
        if (expWords.size == 1 || actWords.size == 1) return@any expWords == actWords
        val (shorter, longer) =
          if (expWords.size <= actWords.size) expWords to actWords else actWords to expWords
        longer.containsAll(shorter) && shorter.size.toDouble() / longer.size.toDouble() >= 0.65
      }
    }
  }

  private fun tokensMatchStrictly(a: String, b: String): Boolean {
    if (a.isBlank() || b.isBlank()) return false
    if (a == b) return true
    val aWords = a.split(' ').filter { it.isNotBlank() }
    val bWords = b.split(' ').filter { it.isNotBlank() }
    if (aWords.isEmpty() || bWords.isEmpty()) return false
    val (shorter, longer) = if (aWords.size <= bWords.size) aWords to bWords else bWords to aWords
    if (shorter.size == 1) return aWords == bWords
    return longer.containsAll(shorter) && shorter.size.toDouble() / longer.size.toDouble() >= 0.7
  }

  private suspend fun resolveMotionFromItem(
    obj: JsonObject,
    storefront: String,
  ): CanvasArtwork? {
    val attributes = obj["attributes"]?.jsonObject ?: return null
    val resultName = attributes["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
    val resultArtistName = attributes["artistName"]?.jsonPrimitive?.contentOrNull.orEmpty()
    val itemType = obj["type"]?.jsonPrimitive?.contentOrNull

    val targetAlbumId = resolveAlbumId(obj, attributes, itemType, resultName)
    if (targetAlbumId == null || targetAlbumId.startsWith("pl.")) {
      AppleCanvasLogger.d(
        "skipping null or playlist albumId ($targetAlbumId) for $resultName ($resultArtistName)"
      )
      return null
    }

    AppleCanvasLogger.d("trying resolve for $targetAlbumId (from $itemType)")

    val ev = attributes["editorialVideo"]?.jsonObject
    val directHls = ev?.let(::extractEditorialVideoUrl)?.takeIf { it.isNotBlank() }
    if (directHls != null) {
      val name = attributes["name"]?.jsonPrimitive?.contentOrNull
      val collName = attributes["collectionName"]?.jsonPrimitive?.contentOrNull
      val resolvedAlbumName = if (itemType == "songs") collName else name
      AppleCanvasLogger.d("Found direct editorialVideo for $name (ID: $targetAlbumId)")
      return CanvasArtwork(
        name = name,
        artist = resultArtistName,
        albumId = targetAlbumId,
        albumName = resolvedAlbumName,
        animated = directHls,
      )
    }

    return fetchMotionArtwork(
      albumId = targetAlbumId,
      storefront = storefront,
      fallbackArtist = resultArtistName,
      titleOverride =
        if (itemType == "songs") attributes["name"]?.jsonPrimitive?.contentOrNull else null,
      artistOverride = if (itemType == "songs") resultArtistName else null,
    )
  }

  private fun resolveAlbumId(
    obj: JsonObject,
    attributes: JsonObject,
    itemType: String?,
    resultName: String,
  ): String? {
    if (itemType == "albums") return obj["id"]?.jsonPrimitive?.contentOrNull
    if (itemType != "songs") return null

    val relationships = obj["relationships"]?.jsonObject
    val fromRelationshipOrCollection =
      relationships
        ?.get("albums")
        ?.jsonObject
        ?.get("data")
        ?.jsonArray
        ?.firstOrNull()
        ?.jsonObject
        ?.get("id")
        ?.jsonPrimitive
        ?.contentOrNull ?: attributes["collectionId"]?.jsonPrimitive?.contentOrNull
    if (fromRelationshipOrCollection != null) return fromRelationshipOrCollection

    val fromUrl =
      attributes["url"]?.jsonPrimitive?.contentOrNull?.let { url ->
        url.substringAfter("/album/", "").substringBefore("?").substringAfterLast("/", "").takeIf {
          it.isNotBlank() && it.all(Char::isDigit)
        }
      }
    if (fromUrl == null) {
      AppleCanvasLogger.d("relationships keys for $resultName: ${relationships?.keys}")
    }
    return fromUrl
  }

  private suspend fun fetchMotionArtwork(
    albumId: String,
    storefront: String,
    fallbackArtist: String?,
    titleOverride: String? = null,
    artistOverride: String? = null,
  ): CanvasArtwork? {
    if (albumId.startsWith("pl.")) {
      AppleCanvasLogger.d("fetchMotionArtwork: ignoring playlist id $albumId")
      return null
    }
    return runCatching {
      AppleCanvasLogger.d("fetching album $albumId")
      val root =
        fetchAmpJson(
          url = "$AMP_BASE_URL/v1/catalog/$storefront/albums/$albumId",
          failureLog = { status ->
            AppleCanvasLogger.w("album fetch failed for $albumId: $status")
          },
        ) {
          parameter("extend", "editorialVideo")
          parameter("include", "tracks")
          parameter("platform", "web")
        } ?: return@runCatching null

      val albumObj = root["data"]?.jsonArray?.firstOrNull()?.jsonObject ?: return@runCatching null
      val attributes = albumObj["attributes"]?.jsonObject
      val albumName = attributes?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty()
      val artistName = attributes?.get("artistName")?.jsonPrimitive?.contentOrNull ?: fallbackArtist

      val nameLower = albumName.lowercase(Locale.ROOT)
      val isBlacklisted =
        commonBlacklist.any { it in nameLower } || collectionBlacklist.any { it in nameLower }
      if (isBlacklisted) {
        AppleCanvasLogger.d(
          "fetchMotionArtwork: ignoring blacklisted album '$albumName' ($albumId)"
        )
        return@runCatching null
      }

      val finalTitle = titleOverride ?: albumName
      val finalArtist = artistOverride ?: artistName
      val url =
        attributes?.get("editorialVideo")?.jsonObject?.let(::extractEditorialVideoUrl)?.takeIf {
          it.isNotBlank()
        }

      if (url != null) {
        AppleCanvasLogger.d(
          "found editorialVideo for $finalTitle (album: $albumName, id: $albumId)"
        )
        return@runCatching CanvasArtwork(
          name = finalTitle,
          artist = finalArtist,
          albumId = albumId,
          albumName = albumName,
          animated = url,
        )
      }

      AppleCanvasLogger.d("no editorialVideo for $albumId (available keys: ${attributes?.keys})")
      null
    }
      .onFailure {
        if (it is CancellationException) throw it
        AppleCanvasLogger.e(it, "error in fetchMotionArtwork for $albumId")
      }
      .getOrNull()
  }

  private suspend fun fetchAmpJson(
    url: String,
    failureLog: (HttpStatusCode) -> Unit,
    configureParams: HttpRequestBuilder.() -> Unit,
  ): JsonObject? {
    val token = AppleMusicTokenProvider.getToken()
    val response =
      client.get(url) {
        header("Authorization", "Bearer $token")
        header("Origin", "https://music.apple.com")
        header("Referer", "https://music.apple.com/")
        header("User-Agent", USER_AGENT)
        configureParams()
      }
    if (response.status == HttpStatusCode.Unauthorized) {
      AppleMusicTokenProvider.clearToken()
      return null
    }
    if (response.status != HttpStatusCode.OK) {
      failureLog(response.status)
      return null
    }
    return response.body<JsonObject>()
  }

  private fun extractEditorialVideoUrl(ev: JsonObject): String? {
    preferredVideoKeys
      .firstNotNullOfOrNull { key -> ev[key]?.jsonObject?.firstVideoUrl() }
      ?.let {
        return it
      }

    ev.values
      .firstNotNullOfOrNull { value -> (value as? JsonObject)?.firstVideoUrl() }
      ?.let {
        return it
      }

    AppleCanvasLogger.d("editorialVideo found but no video link in assets: ${ev.keys}")
    return null
  }

  private fun JsonObject.firstVideoUrl(): String? =
    (this["video"]?.jsonPrimitive?.contentOrNull
        ?: this["videoUrl"]?.jsonPrimitive?.contentOrNull
        ?: this["hlsUrl"]?.jsonPrimitive?.contentOrNull
        ?: this["url"]?.jsonPrimitive?.contentOrNull)
      ?.takeIf { it.isNotBlank() }

  private fun cacheKey(prefix: String, vararg parts: String): String =
    "$prefix|" + parts.joinToString("|") { it.trim().lowercase(Locale.ROOT) }
}
