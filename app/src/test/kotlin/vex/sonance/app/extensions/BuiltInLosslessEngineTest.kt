package vex.sonance.app.extensions

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import vex.sonance.app.constants.AudioQuality

class BuiltInLosslessEngineTest {
  private lateinit var server: HttpServer
  private lateinit var baseUrl: String

  @Before
  fun setUp() {
    server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    baseUrl = "http://127.0.0.1:${server.address.port}"
  }

  @After
  fun tearDown() {
    server.stop(0)
  }

  @Test
  fun testFlacHeaderInspectorParsesStreamInfo() {
    val flacHeader = buildFlacHeader(sampleRate = 96_000, channels = 2, bitDepth = 24)
    val parsed = FlacHeaderInspector.parseHeader(flacHeader)

    assertEquals("flac", parsed.format)
    assertEquals("flac", parsed.codec)
    assertEquals("flac", parsed.container)
    assertEquals(96_000, parsed.sampleRate)
    assertEquals(24, parsed.bitDepth)
    assertEquals(2, parsed.channels)
  }

  @Test
  fun testFlacHeaderInspectorDetectsMp4AndMp3() {
    val mp4 = byteArrayOf(0, 0, 0, 24, 0x66, 0x74, 0x79, 0x70, 0x4D, 0x34, 0x41, 0x20)
    val mp3 = byteArrayOf(0x49, 0x44, 0x33, 0x03, 0x00)

    assertEquals("mp4", FlacHeaderInspector.parseHeader(mp4).format)
    assertEquals("mp3", FlacHeaderInspector.parseHeader(mp3).format)
    assertNull(FlacHeaderInspector.parseHeader(byteArrayOf(0x3C, 0x68, 0x74, 0x6D)).format)
  }

  @Test
  fun testSha256PowSolverMatchesDifficulty() {
    val challenge = "sonance-test-challenge"
    val nonce = BuiltInLosslessEngine.solveSha256Pow(challenge, difficulty = 3)
    assertNotNull(nonce)
    val hashHex =
      MessageDigest.getInstance("SHA-256")
        .digest((challenge + nonce).toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
    assertTrue("Expected leading 000 in $hashHex", hashHex.startsWith("000"))
  }

  @Test
  fun testTidalManifestResolutionAndHeaderInspection() = runBlocking {
    val flacBytes = buildFlacHeader(sampleRate = 44_100, channels = 2, bitDepth = 16)
    server.createContext("/tidal/search/") { ex ->
      respondJson(
        ex,
        200,
        """{"data":{"items":[{"id":48717877,"title":"Satu Bulan","artists":[{"name":"Bernadya"}],"duration":205,"album":{"cover":"abcd-1234"}}]}}""",
      )
    }
    server.createContext("/tidal/track/") { ex ->
      val manifestJson =
        """{"mimeType":"audio/flac","codecs":"flac","encryptionType":"NONE","urls":["$baseUrl/cdn/track.flac"]}"""
      val b64 = Base64.getEncoder().encodeToString(manifestJson.toByteArray(Charsets.UTF_8))
      respondJson(
        ex,
        200,
        """{"version":"2.0","data":{"trackId":48717877,"manifestMimeType":"application/vnd.tidal.bts","manifest":"$b64"}}""",
      )
    }
    server.createContext("/cdn/track.flac") { ex ->
      ex.responseHeaders.add("Content-Type", "audio/flac")
      ex.responseHeaders.add("Content-Range", "bytes 0-${flacBytes.size - 1}/${flacBytes.size}")
      ex.sendResponseHeaders(206, flacBytes.size.toLong())
      ex.responseBody.use { it.write(flacBytes) }
    }
    server.start()

    val engine =
      BuiltInLosslessEngine(
        httpClient = OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).build(),
        endpoints =
          BuiltInEngineEndpoints(
            tidalMirrors = listOf("$baseUrl/tidal"),
            sourcesRegistryUrl = "",
            monochromeBaseUrl = "",
            luoyueBaseUrl = "",
            gdStudioBaseUrl = "",
            neteaseDetailUrl = "",
            qobuzDlBaseUrl = "",
            instableBaseUrl = "",
            lastBabeBaseUrl = "",
            deezerBaseUrl = "",
            qijieyaMetingUrl = "",
          ),
        inspectStreams = true,
      )

    val stream =
      engine.resolveStream(
        candidateQueries = listOf("Satu Bulan Bernadya"),
        title = "Satu Bulan",
        artist = "Bernadya",
        durationMs = 205_000L,
        quality = AudioQuality.LOSSLESS,
        requireQualityMatch = false,
      )

    assertNotNull(stream)
    assertEquals("$baseUrl/cdn/track.flac", stream?.url)
    assertEquals("flac", stream?.format)
    assertEquals(44_100, stream?.sampleRate)
    assertEquals(16, stream?.bitDepth)
  }

  @Test
  fun testFailsOverToMonochromeWhenTidalRejectsOrMismatches() = runBlocking {
    val flacBytes = buildFlacHeader(sampleRate = 192_000, channels = 2, bitDepth = 24)
    server.createContext("/tidal/search/") { ex ->
      // Wrong remix/live candidate that must be rejected by selectBestMatch
      respondJson(
        ex,
        200,
        """{"data":{"items":[{"id":1,"title":"Style (Karaoke Version)","artists":[{"name":"Taylor Swift"}],"duration":231}]}}""",
      )
    }
    server.createContext("/mono/search/tracks") { ex ->
      respondJson(
        ex,
        200,
        """{"tracks":[{"id":"mono_99","title":"Style","artistNames":["Taylor Swift"],"duration":231000,"artwork":"https://example.com/art.jpg"}]}""",
      )
    }
    server.createContext("/mono/track/mono_99") { ex ->
      ex.responseHeaders.add("Content-Type", "audio/flac")
      ex.responseHeaders.add("Content-Range", "bytes 0-${flacBytes.size - 1}/${flacBytes.size}")
      ex.sendResponseHeaders(206, flacBytes.size.toLong())
      ex.responseBody.use { it.write(flacBytes) }
    }
    server.start()

    val engine =
      BuiltInLosslessEngine(
        httpClient = OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).build(),
        endpoints =
          BuiltInEngineEndpoints(
            tidalMirrors = listOf("$baseUrl/tidal"),
            sourcesRegistryUrl = "",
            monochromeBaseUrl = "$baseUrl/mono",
            luoyueBaseUrl = "",
            gdStudioBaseUrl = "",
            neteaseDetailUrl = "",
            qobuzDlBaseUrl = "",
            instableBaseUrl = "",
            lastBabeBaseUrl = "",
            deezerBaseUrl = "",
            qijieyaMetingUrl = "",
          ),
        inspectStreams = true,
      )

    val stream =
      engine.resolveStream(
        candidateQueries = listOf("Style Taylor Swift"),
        title = "Style",
        artist = "Taylor Swift",
        durationMs = 231_000L,
        quality = AudioQuality.LOSSLESS,
        requireQualityMatch = false,
      )

    assertNotNull(stream)
    assertEquals("$baseUrl/mono/track/mono_99", stream?.url)
    assertEquals(192_000, stream?.sampleRate)
    assertEquals(24, stream?.bitDepth)
  }

  @Test
  fun testSearchAndResolveDirectRoundTrip() = runBlocking {
    val flacBytes = buildFlacHeader(sampleRate = 48_000, channels = 2, bitDepth = 24)
    server.createContext("/qobuz/api/get-music") { ex ->
      respondJson(
        ex,
        200,
        """{"data":{"tracks":{"items":[{"id":"777","title":"Dan","performer":{"name":"Sheila On 7"},"duration":280}]}}}""",
      )
    }
    server.createContext("/qobuz/api/download-music") { ex ->
      respondJson(ex, 200, """{"data":{"url":"https://invalid.example.invalid/unused.flac"}}""")
    }
    server.createContext("/mono/search/tracks") { ex ->
      respondJson(
        ex,
        200,
        """{"tracks":[{"id":"abc_1","title":"Dan","artistNames":["Sheila On 7"],"duration":280000}]}""",
      )
    }
    server.createContext("/mono/track/abc_1") { ex ->
      ex.responseHeaders.add("Content-Type", "audio/flac")
      ex.responseHeaders.add("Content-Range", "bytes 0-${flacBytes.size - 1}/${flacBytes.size}")
      ex.sendResponseHeaders(206, flacBytes.size.toLong())
      ex.responseBody.use { it.write(flacBytes) }
    }
    server.start()

    val engine =
      BuiltInLosslessEngine(
        httpClient = OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).build(),
        endpoints =
          BuiltInEngineEndpoints(
            tidalMirrors = emptyList(),
            sourcesRegistryUrl = "",
            monochromeBaseUrl = "$baseUrl/mono",
            luoyueBaseUrl = "",
            gdStudioBaseUrl = "",
            neteaseDetailUrl = "",
            qobuzDlBaseUrl = "$baseUrl/qobuz",
            instableBaseUrl = "",
            lastBabeBaseUrl = "",
            deezerBaseUrl = "",
            qijieyaMetingUrl = "",
          ),
        inspectStreams = true,
      )

    val results = engine.search("Dan Sheila On 7")
    val monoTrack = results.firstOrNull { it.id == "src_monochrome_abc_1" }
    assertNotNull(monoTrack)

    val directStream = engine.resolveDirect(monoTrack!!.id, AudioQuality.LOSSLESS)
    assertNotNull(directStream)
    assertEquals(48_000, directStream?.sampleRate)
    assertEquals(24, directStream?.bitDepth)
    assertEquals("monochrome", engine.lastDiagnostics.value?.resolvedProvider)
  }

  @Test
  fun testDiagnosticsCaptureProbeHttp403AndMatchRejection() = runBlocking {
    server.createContext("/tidal/search/") { ex ->
      respondJson(
        ex,
        200,
        """{"data":{"items":[{"id":1,"title":"Satu Bulan (Karaoke)","artists":[{"name":"Bernadya"}],"duration":205}]}}""",
      )
    }
    server.createContext("/mono/search/tracks") { ex ->
      respondJson(
        ex,
        200,
        """{"tracks":[{"id":"m1","title":"Satu Bulan","artistNames":["Bernadya"],"duration":205000}]}""",
      )
    }
    server.createContext("/mono/track/m1") { ex ->
      ex.sendResponseHeaders(403, -1)
      ex.close()
    }
    server.start()

    val engine =
      BuiltInLosslessEngine(
        httpClient = OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).build(),
        endpoints =
          BuiltInEngineEndpoints(
            tidalMirrors = listOf("$baseUrl/tidal"),
            sourcesRegistryUrl = "",
            monochromeBaseUrl = "$baseUrl/mono",
            luoyueBaseUrl = "",
            gdStudioBaseUrl = "",
            neteaseDetailUrl = "",
            qobuzDlBaseUrl = "",
            instableBaseUrl = "",
            lastBabeBaseUrl = "",
            deezerBaseUrl = "",
            qijieyaMetingUrl = "",
          ),
        inspectStreams = true,
      )

    val stream =
      engine.resolveStream(
        candidateQueries = listOf("Satu Bulan Bernadya"),
        title = "Satu Bulan",
        artist = "Bernadya",
        durationMs = 205_000L,
        quality = AudioQuality.LOSSLESS,
        requireQualityMatch = false,
      )

    assertNull(stream)
    val report = engine.lastDiagnostics.value
    assertNotNull(report)
    assertNull(report?.resolvedProvider)
    assertTrue(report?.resolvedSummary?.startsWith("Fallback to YouTube") == true)
    val tidalStatus = report?.providerStatuses?.firstOrNull { it.providerId == "tidal" }
    val monoStatus = report?.providerStatuses?.firstOrNull { it.providerId == "monochrome" }
    assertEquals("no match (1 candidates)", tidalStatus?.detail)
    assertEquals("HTTP 403", monoStatus?.detail)

    engine.clearDiagnostics()
    assertNull(engine.lastDiagnostics.value)
  }

  @Test
  fun testSlowProbeTimeoutDoesNotDropValidMonochromeStream() = runBlocking {
    server.createContext("/mono/search/tracks") { ex ->
      respondJson(
        ex,
        200,
        """{"tracks":[{"id":"slow_1","title":"Beauty And A Beat","artistNames":["Justin Bieber"],"duration":228000}]}""",
      )
    }
    server.createContext("/mono/track/slow_1") { ex ->
      // Simulate slow cold-cache upstream > PROBE_TIMEOUT_MS
      Thread.sleep(7_200L)
      ex.sendResponseHeaders(200, 0)
      ex.close()
    }
    server.start()

    val engine =
      BuiltInLosslessEngine(
        httpClient = OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).build(),
        endpoints =
          BuiltInEngineEndpoints(
            tidalMirrors = emptyList(),
            sourcesRegistryUrl = "",
            monochromeBaseUrl = "$baseUrl/mono",
            luoyueBaseUrl = "",
            gdStudioBaseUrl = "",
            neteaseDetailUrl = "",
            qobuzDlBaseUrl = "",
            instableBaseUrl = "",
            lastBabeBaseUrl = "",
            deezerBaseUrl = "",
            qijieyaMetingUrl = "",
          ),
        inspectStreams = true,
      )

    val stream =
      engine.resolveStream(
        candidateQueries = listOf("Beauty And A Beat Justin Bieber"),
        title = "Beauty And A Beat",
        artist = "Justin Bieber",
        durationMs = 228_000L,
        quality = AudioQuality.LOSSLESS,
        requireQualityMatch = false,
      )

    assertNotNull("Probe timeout on slow CDN must not reject valid Monochrome stream", stream)
    assertEquals("$baseUrl/mono/track/slow_1", stream?.url)
    assertEquals("flac", stream?.format)
  }

  @Test
  fun testGdStudioNetEaseFlacAndDurationHydration() = runBlocking {
    val flacBytes = buildFlacHeader(sampleRate = 96_000, channels = 2, bitDepth = 24)
    server.createContext("/gd/api.php") { ex ->
      val q = ex.requestURI.query.orEmpty()
      if (q.contains("types=search") && q.contains("source=netease")) {
        respondJson(
          ex,
          200,
          """[
            {"id":"111","name":"Beauty And A Beat","artist":["Justin Bieber"],"url_id":"111","source":"netease"},
            {"id":"222","name":"Beauty And A Beat","artist":["Justin Bieber","Nicki Minaj"],"url_id":"222","source":"netease"}
          ]""",
        )
      } else if (q.contains("types=url") && q.contains("id=222")) {
        respondJson(
          ex,
          200,
          """{"url":"$baseUrl/cdn/netease_222.flac","br":1850,"size":42000000}""",
        )
      } else {
        respondJson(ex, 200, "[]")
      }
    }
    server.createContext("/netease/detail/") { ex ->
      respondJson(
        ex,
        200,
        """{"songs":[
          {"id":111,"duration":30000,"album":{"picUrl":"https://example.com/111.jpg"}},
          {"id":222,"duration":228000,"album":{"picUrl":"https://example.com/222.jpg"}}
        ]}""",
      )
    }
    server.createContext("/cdn/netease_222.flac") { ex ->
      ex.responseHeaders.add("Content-Type", "audio/flac")
      ex.responseHeaders.add("Content-Range", "bytes 0-${flacBytes.size - 1}/${flacBytes.size}")
      ex.sendResponseHeaders(206, flacBytes.size.toLong())
      ex.responseBody.use { it.write(flacBytes) }
    }
    server.start()

    val engine =
      BuiltInLosslessEngine(
        httpClient = OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).build(),
        endpoints =
          BuiltInEngineEndpoints(
            tidalMirrors = emptyList(),
            sourcesRegistryUrl = "",
            monochromeBaseUrl = "",
            luoyueBaseUrl = "",
            gdStudioBaseUrl = "$baseUrl/gd",
            neteaseDetailUrl = "$baseUrl/netease/detail/",
            qobuzDlBaseUrl = "",
            instableBaseUrl = "",
            lastBabeBaseUrl = "",
            deezerBaseUrl = "",
            qijieyaMetingUrl = "",
          ),
        inspectStreams = true,
      )

    val stream =
      engine.resolveStream(
        candidateQueries = listOf("Beauty And A Beat Justin Bieber"),
        title = "Beauty And A Beat",
        artist = "Justin Bieber",
        durationMs = 228_000L,
        quality = AudioQuality.LOSSLESS,
        requireQualityMatch = false,
      )

    assertNotNull(stream)
    assertEquals("$baseUrl/cdn/netease_222.flac", stream?.url)
    assertEquals(96_000, stream?.sampleRate)
    assertEquals(24, stream?.bitDepth)
    assertEquals(42_000_000L, stream?.contentLength)
    assertEquals(1_850_000, stream?.bitrate)
    assertEquals("netease", engine.lastDiagnostics.value?.resolvedProvider)
  }

  @Test
  fun testLuoyueNetEaseQuality6PriorityAndFallbackToQuality5() = runBlocking {
    val hiResFlac = buildFlacHeader(sampleRate = 96_000, channels = 2, bitDepth = 24)
    val sqFlac = buildFlacHeader(sampleRate = 44_100, channels = 2, bitDepth = 16)
    val requestedQualities = mutableListOf<String>()
    var seenSearchUserAgent: String? = null
    var seenProbeUserAgent: String? = null

    server.createContext("/luoyue/v2/music/netease") { ex ->
      val q = ex.requestURI.query.orEmpty()
      if (q.contains("word=")) {
        seenSearchUserAgent = ex.requestHeaders.getFirst("User-Agent")
        respondJson(
          ex,
          200,
          """{
            "code": 200,
            "data": [
              {"id": 2048982668, "song": "Idol", "singer": "YOASOBI", "interval": "3分33秒", "cover": "http://p4.music.126.net/cover.jpg"},
              {"id": 1406693645, "song": "Monokrom", "singer": "Tulus", "interval": "3分34秒", "cover": "http://p4.music.126.net/tulus.jpg"}
            ]
          }""",
        )
      } else if (q.contains("id=2048982668")) {
        val qual = q.substringAfter("quality=", "").substringBefore("&")
        requestedQualities.add("2048982668:$qual")
        if (qual == "6") {
          respondJson(
            ex,
            200,
            """{"code":200,"data":{"id":2048982668,"quality":"高解析度无损（Hi-Res）","kbps":"3221kbps","size":"81.88MB","url":"$baseUrl/cdn/idol_q6.flac"}}""",
          )
        } else {
          respondJson(ex, 200, """{"code":500,"data":[]}""")
        }
      } else if (q.contains("id=1406693645")) {
        val qual = q.substringAfter("quality=", "").substringBefore("&")
        requestedQualities.add("1406693645:$qual")
        if (qual == "6") {
          respondJson(ex, 200, """{"code":200,"data":{"id":1406693645,"url":null}}""")
        } else {
          respondJson(
            ex,
            200,
            """{"code":200,"data":{"id":1406693645,"quality":"SQ无损","kbps":"886kbps","size":"22.65MB","url":"$baseUrl/cdn/tulus_q5.flac"}}""",
          )
        }
      } else {
        respondJson(ex, 404, """{"code":404}""")
      }
    }
    server.createContext("/cdn/idol_q6.flac") { ex ->
      seenProbeUserAgent = ex.requestHeaders.getFirst("User-Agent")
      ex.responseHeaders.add("Content-Type", "audio/flac")
      ex.responseHeaders.add("Content-Range", "bytes 0-${hiResFlac.size - 1}/${hiResFlac.size}")
      ex.sendResponseHeaders(206, hiResFlac.size.toLong())
      ex.responseBody.use { it.write(hiResFlac) }
    }
    server.createContext("/cdn/tulus_q5.flac") { ex ->
      ex.responseHeaders.add("Content-Type", "audio/flac")
      ex.responseHeaders.add("Content-Range", "bytes 0-${sqFlac.size - 1}/${sqFlac.size}")
      ex.sendResponseHeaders(206, sqFlac.size.toLong())
      ex.responseBody.use { it.write(sqFlac) }
    }
    server.start()

    val engine =
      BuiltInLosslessEngine(
        httpClient = OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).build(),
        endpoints =
          BuiltInEngineEndpoints(
            tidalMirrors = emptyList(),
            sourcesRegistryUrl = "",
            monochromeBaseUrl = "",
            luoyueBaseUrl = "$baseUrl/luoyue",
            gdStudioBaseUrl = "",
            neteaseDetailUrl = "",
            qobuzDlBaseUrl = "",
            instableBaseUrl = "",
            lastBabeBaseUrl = "",
            deezerBaseUrl = "",
            qijieyaMetingUrl = "",
          ),
        inspectStreams = true,
      )

    val idolStream =
      engine.resolveStream(
        candidateQueries = listOf("Idol YOASOBI"),
        title = "Idol",
        artist = "YOASOBI",
        durationMs = 213_000L,
        quality = AudioQuality.LOSSLESS,
        requireQualityMatch = false,
      )

    assertNotNull(idolStream)
    assertEquals("$baseUrl/cdn/idol_q6.flac", idolStream?.url)
    assertEquals(96_000, idolStream?.sampleRate)
    assertEquals(24, idolStream?.bitDepth)
    assertEquals("luoyue", engine.lastDiagnostics.value?.resolvedProvider)
    assertEquals(listOf("2048982668:6"), requestedQualities)
    assertEquals(FlacHeaderInspector.DEFAULT_USER_AGENT, seenSearchUserAgent)
    assertEquals(FlacHeaderInspector.DEFAULT_USER_AGENT, seenProbeUserAgent)

    val tulusStream =
      engine.resolveStream(
        candidateQueries = listOf("Monokrom Tulus"),
        title = "Monokrom",
        artist = "Tulus",
        durationMs = 214_000L,
        quality = AudioQuality.LOSSLESS,
        requireQualityMatch = false,
      )

    assertNotNull(tulusStream)
    assertEquals("$baseUrl/cdn/tulus_q5.flac", tulusStream?.url)
    assertEquals(44_100, tulusStream?.sampleRate)
    assertEquals(16, tulusStream?.bitDepth)
    assertEquals(listOf("2048982668:6", "1406693645:6", "1406693645:5"), requestedQualities)
  }

  @Test
  fun testLuoyueParsingHelpers() {
    assertEquals(200, BuiltInLosslessEngine.parseIntervalSeconds("3分20秒"))
    assertEquals(214, BuiltInLosslessEngine.parseIntervalSeconds("03:34"))
    assertEquals(45, BuiltInLosslessEngine.parseIntervalSeconds("45秒"))
    assertEquals(23_362_273L, BuiltInLosslessEngine.parseSizeBytes("22.28MB"))
    assertEquals(934, BuiltInLosslessEngine.parseKbps("934kbps"))
  }

  @Test
  fun testFailureKindDistinguishesNotAvailableFromLoadFailed() = runBlocking {
    server.createContext("/tidal/search/") { ex ->
      respondJson(ex, 200, """{"data":{"items":[]}}""")
    }
    server.createContext("/mono/search/tracks") { ex ->
      respondJson(
        ex,
        200,
        """{"tracks":[{"id":"mono_404","title":"Lagu Uji","artistNames":["Artis Uji"],"duration":200000}]}""",
      )
    }
    server.createContext("/mono/track/mono_404") { ex ->
      respondJson(ex, 500, """{"error":"upstream fail"}""")
    }
    server.start()

    val notAvailableEngine =
      BuiltInLosslessEngine(
        httpClient = OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).build(),
        endpoints =
          BuiltInEngineEndpoints(
            tidalMirrors = listOf("$baseUrl/tidal"),
            sourcesRegistryUrl = "",
            monochromeBaseUrl = "",
            luoyueBaseUrl = "",
            gdStudioBaseUrl = "",
            neteaseDetailUrl = "",
            qobuzDlBaseUrl = "",
            instableBaseUrl = "",
            lastBabeBaseUrl = "",
            deezerBaseUrl = "",
            qijieyaMetingUrl = "",
          ),
        inspectStreams = true,
      )

    assertNull(
      notAvailableEngine.resolveStream(
        candidateQueries = listOf("Lagu Tidak Ada Artis"),
        title = "Lagu Tidak Ada",
        artist = "Artis",
        durationMs = 200_000L,
        quality = AudioQuality.LOSSLESS,
        requireQualityMatch = false,
      )
    )
    assertEquals(
      LosslessFailureKind.NOT_AVAILABLE,
      notAvailableEngine.lastDiagnostics.value?.failureKind,
    )

    val loadFailedEngine =
      BuiltInLosslessEngine(
        httpClient = OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).build(),
        endpoints =
          BuiltInEngineEndpoints(
            tidalMirrors = listOf("$baseUrl/tidal"),
            sourcesRegistryUrl = "",
            monochromeBaseUrl = "$baseUrl/mono",
            luoyueBaseUrl = "",
            gdStudioBaseUrl = "",
            neteaseDetailUrl = "",
            qobuzDlBaseUrl = "",
            instableBaseUrl = "",
            lastBabeBaseUrl = "",
            deezerBaseUrl = "",
            qijieyaMetingUrl = "",
          ),
        inspectStreams = true,
      )

    assertNull(
      loadFailedEngine.resolveStream(
        candidateQueries = listOf("Lagu Uji Artis Uji"),
        title = "Lagu Uji",
        artist = "Artis Uji",
        durationMs = 200_000L,
        quality = AudioQuality.LOSSLESS,
        requireQualityMatch = false,
      )
    )
    assertEquals(
      LosslessFailureKind.LOAD_FAILED,
      loadFailedEngine.lastDiagnostics.value?.failureKind,
    )
    assertEquals(
      "Lagu Uji: FLAC tidak tersedia",
      vex.sonance.app.playback.MusicServiceStreamResolver.formatLosslessFallbackMessage(
        "Lagu Uji",
        loadFailed = false,
      ),
    )
    assertEquals(
      "Lagu Uji: Gagal memuat FLAC",
      vex.sonance.app.playback.MusicServiceStreamResolver.formatLosslessFallbackMessage(
        "Lagu Uji",
        loadFailed = true,
      ),
    )
  }

  @Test
  fun testQijieyaMetingFlacRedirectResolution() = runBlocking {
    val flacBytes = buildFlacHeader(sampleRate = 96_000, channels = 2, bitDepth = 24)
    server.createContext("/meting/") { ex ->
      val q = ex.requestURI.query.orEmpty()
      if (q.contains("type=search")) {
        respondJson(
          ex,
          200,
          """[{"name":"Yellow","artist":"Coldplay","url":"$baseUrl/meting/?server=netease&type=url&id=17177324","pic":"$baseUrl/art.jpg"}]""",
        )
      } else if (q.contains("type=url") && q.contains("br=2000")) {
        ex.responseHeaders.add("Location", "$baseUrl/cdn/yellow.flac")
        ex.sendResponseHeaders(302, -1)
        ex.close()
      } else {
        ex.sendResponseHeaders(404, -1)
        ex.close()
      }
    }
    server.createContext("/netease/detail/") { ex ->
      respondJson(
        ex,
        200,
        """{"songs":[{"id":17177324,"duration":267000,"album":{"picUrl":"https://example.com/yellow.jpg"}}]}""",
      )
    }
    server.createContext("/cdn/yellow.flac") { ex ->
      ex.responseHeaders.add("Content-Type", "audio/flac")
      ex.responseHeaders.add("Content-Range", "bytes 0-${flacBytes.size - 1}/${flacBytes.size}")
      ex.sendResponseHeaders(206, flacBytes.size.toLong())
      ex.responseBody.use { it.write(flacBytes) }
    }
    server.start()

    val engine =
      BuiltInLosslessEngine(
        httpClient = OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).build(),
        endpoints =
          BuiltInEngineEndpoints(
            tidalMirrors = emptyList(),
            sourcesRegistryUrl = "",
            monochromeBaseUrl = "",
            luoyueBaseUrl = "",
            gdStudioBaseUrl = "",
            neteaseDetailUrl = "$baseUrl/netease/detail/",
            qobuzDlBaseUrl = "",
            instableBaseUrl = "",
            lastBabeBaseUrl = "",
            deezerBaseUrl = "",
            qijieyaMetingUrl = "$baseUrl/meting/",
          ),
        inspectStreams = true,
      )

    val stream =
      engine.resolveStream(
        candidateQueries = listOf("Yellow Coldplay"),
        title = "Yellow",
        artist = "Coldplay",
        durationMs = 267_000L,
        quality = AudioQuality.LOSSLESS,
        requireQualityMatch = false,
      )

    assertNotNull(stream)
    assertEquals("$baseUrl/cdn/yellow.flac", stream?.url)
    assertEquals("flac", stream?.format)
    assertEquals(96_000, stream?.sampleRate)
    assertEquals(24, stream?.bitDepth)
    assertEquals("qijieya", engine.lastDiagnostics.value?.resolvedProvider)
  }

  @Test
  fun testFastPriority1WinnerDoesNotWaitForStalledSiblingProvider() = runBlocking {
    val flacBytes = buildFlacHeader(sampleRate = 44_100, channels = 2, bitDepth = 16)
    val pool = java.util.concurrent.Executors.newCachedThreadPool()
    server.executor = pool
    server.createContext("/v2/music/netease") { ex ->
      val q = ex.requestURI.query.orEmpty()
      if (q.contains("word=")) {
        respondJson(
          ex,
          200,
          """{"code":200,"data":[{"id":"3313148103","song":"About You","singer":"The 1975","interval":"5分26秒"}]}""",
        )
      } else {
        respondJson(
          ex,
          200,
          """{"code":200,"data":{"url":"$baseUrl/cdn/about_you.flac","quality":"高解析度无损（Hi-Res）","size":"40.00MB","kbps":"1027kbps"}}""",
        )
      }
    }
    server.createContext("/cdn/about_you.flac") { ex ->
      ex.responseHeaders.add("Content-Type", "audio/flac")
      ex.responseHeaders.add("Content-Range", "bytes 0-${flacBytes.size - 1}/41941159")
      ex.sendResponseHeaders(206, flacBytes.size.toLong())
      ex.responseBody.use { it.write(flacBytes) }
    }
    server.createContext("/stalled/sources.json") { ex ->
      runCatching { Thread.sleep(6_000L) }
      runCatching { respondJson(ex, 200, """{"sources":[]}""") }
    }
    server.start()

    try {
      val engine =
        BuiltInLosslessEngine(
          httpClient = OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).build(),
          endpoints =
            BuiltInEngineEndpoints(
              tidalMirrors = emptyList(),
              sourcesRegistryUrl = "$baseUrl/stalled/sources.json",
              monochromeBaseUrl = "",
              luoyueBaseUrl = baseUrl,
              gdStudioBaseUrl = "",
              neteaseDetailUrl = "",
              qobuzDlBaseUrl = "",
              instableBaseUrl = "",
              lastBabeBaseUrl = "",
              deezerBaseUrl = "",
              qijieyaMetingUrl = "",
            ),
          inspectStreams = true,
        )

      val startMs = System.currentTimeMillis()
      val stream =
        engine.resolveStream(
          candidateQueries = listOf("About You The 1975"),
          title = "About You",
          artist = "The 1975",
          durationMs = 326_000L,
          quality = AudioQuality.LOSSLESS,
          requireQualityMatch = false,
        )
      val elapsedMs = System.currentTimeMillis() - startMs

      assertNotNull(stream)
      assertEquals("$baseUrl/cdn/about_you.flac", stream?.url)
      assertEquals("luoyue", engine.lastDiagnostics.value?.resolvedProvider)
      assertTrue(
        "Winner must return fast without waiting for stalled sibling (took ${elapsedMs}ms)",
        elapsedMs < 2_500L,
      )
    } finally {
      pool.shutdownNow()
    }
  }

  private fun respondJson(ex: com.sun.net.httpserver.HttpExchange, code: Int, body: String) {
    val bytes = body.toByteArray(Charsets.UTF_8)
    ex.responseHeaders.add("Content-Type", "application/json")
    ex.sendResponseHeaders(code, bytes.size.toLong())
    ex.responseBody.use { it.write(bytes) }
  }

  private fun buildFlacHeader(sampleRate: Int, channels: Int, bitDepth: Int): ByteArray {
    val buf = ByteArray(42)
    buf[0] = 0x66 // f
    buf[1] = 0x4C // L
    buf[2] = 0x61 // a
    buf[3] = 0x43 // C
    buf[4] = 0x00 // STREAMINFO
    buf[5] = 0x00
    buf[6] = 0x00
    buf[7] = 34 // length 34

    val sr = sampleRate and 0xFFFFF
    val ch = (channels - 1) and 0x07
    val bd = (bitDepth - 1) and 0x1F

    buf[18] = ((sr ushr 12) and 0xFF).toByte()
    buf[19] = ((sr ushr 4) and 0xFF).toByte()
    buf[20] = (((sr and 0x0F) shl 4) or (ch shl 1) or ((bd ushr 4) and 0x01)).toByte()
    buf[21] = ((bd and 0x0F) shl 4).toByte()
    return buf
  }
}
