package vex.sonance.app.podcast

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import vex.sonance.app.models.MediaMetadata
import vex.sonance.innertube.NewPipeExtractor
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YouTubeClient
import vex.sonance.innertube.models.response.PlayerResponse

data class VideoTrackOption(
  val label: String, // e.g. "1080p", "720p", "480p", "360p"
  val height: Int,
  val videoUrl: String,
  val audioUrl: String? = null,
  val isMuxed: Boolean = true,
)

data class ResolvedSongVideo(
  val kind: SongVideoKind,
  val resolvedVideoId: String,
  val tracks: List<VideoTrackOption>,
  val channelAuthor: String? = null,
  val isAudioOnlyFallback: Boolean = false,
)

private data class OfficialArtistContext(
  val targetArtistNames: List<String>,
  val officialChannelIds: Set<String>,
  val artistPageVideos: List<SongVideoCandidate>,
)

/**
 * Resolves playable video streams for podcasts and music tracks.
 * For music tracks, prioritizes verified official singer channel uploads in order:
 * 1) Music Video -> 2) Visualizer -> 3) Lyric Video -> 4) Official Audio / Audio-only fallback.
 */
object PodcastVideoProvider {
  private const val TAG = "PodcastVideoProvider"
  private const val MIN_VIDEO_HEIGHT = 144
  private const val MAX_CACHE_ENTRIES = 80

  private val INNERTUBE_CLIENTS =
    listOf(
      YouTubeClient.VISIONOS,
      YouTubeClient.TVHTML5,
      YouTubeClient.ANDROID_VR_1_65_10,
    )

  private val songVideoCache = ConcurrentHashMap<String, ResolvedSongVideo>()
  private val artistChannelIdCache = ConcurrentHashMap<String, Set<String>>()

  suspend fun resolveVideoTracks(videoId: String): List<VideoTrackOption> =
    withContext(Dispatchers.IO) {
      val (tracks, _) = resolveDirectVideoStreams(videoId)
      tracks
    }

  suspend fun resolveSongVideo(
    videoId: String,
    title: String,
    artists: List<MediaMetadata.Artist>,
    durationSec: Long?,
    isPodcastEpisode: Boolean,
  ): ResolvedSongVideo =
    withContext(Dispatchers.IO) {
      if (isPodcastEpisode) {
        val (tracks, author) = resolveDirectVideoStreams(videoId)
        return@withContext ResolvedSongVideo(
          kind = SongVideoKind.MUSIC_VIDEO,
          resolvedVideoId = videoId,
          tracks = tracks,
          channelAuthor = author,
          isAudioOnlyFallback = false,
        )
      }

      val cleanTitle = SongVideoSelector.cleanBaseTitle(title).ifBlank { title.trim() }
      val cacheKey =
        "$videoId|${SongVideoSelector.normalizeText(cleanTitle)}|${artists.joinToString(",") { SongVideoSelector.compactKey(it.name) }}"
      songVideoCache[cacheKey]?.let {
        return@withContext it
      }

      val artistContext = buildOfficialArtistContext(artists)
      val primaryArtist = artistContext.targetArtistNames.firstOrNull().orEmpty()
      val seenCandidates = LinkedHashMap<String, SongVideoCandidate>()
      artistContext.artistPageVideos.forEach { seenCandidates[it.videoId] = it }

      val audioFallbackHolders = mutableListOf<ResolvedSongVideo>()

      suspend fun tryResolveTier(
        tier: SongVideoKind,
        queries: List<String>,
      ): ResolvedSongVideo? {
        for (query in queries) {
          if (query.isBlank()) continue
          val results =
            YouTube.search(query, YouTube.SearchFilter.FILTER_VIDEO)
              .getOrNull()
              ?.items
              ?.filterIsInstance<SongItem>()
              .orEmpty()
          results.forEach { item ->
            if (!seenCandidates.containsKey(item.id)) {
              seenCandidates[item.id] = SongVideoSelector.fromSongItem(item)
            }
          }

          val ranked =
            SongVideoSelector.rankCandidates(
                candidates = seenCandidates.values.toList(),
                requestedTitle = title,
                targetArtistNames = artistContext.targetArtistNames,
                officialChannelIds = artistContext.officialChannelIds,
                requestedDurationSec = durationSec,
              )
              .filter { it.kind == tier }
              .take(3)

          for (rankedCandidate in ranked) {
            val resolved =
              resolveVerifiedCandidate(
                rankedCandidate = rankedCandidate,
                requestedBaseTitle = cleanTitle,
                artistContext = artistContext,
              )
            if (resolved != null) {
              if (resolved.kind == tier) return resolved
              if (resolved.kind == SongVideoKind.AUDIO_FALLBACK) {
                audioFallbackHolders.add(resolved)
              }
            }
          }
        }

        val rankedFromCache =
          SongVideoSelector.rankCandidates(
              candidates = seenCandidates.values.toList(),
              requestedTitle = title,
              targetArtistNames = artistContext.targetArtistNames,
              officialChannelIds = artistContext.officialChannelIds,
              requestedDurationSec = durationSec,
            )
            .filter { it.kind == tier }
            .take(3)

        for (rankedCandidate in rankedFromCache) {
          val resolved =
            resolveVerifiedCandidate(
              rankedCandidate = rankedCandidate,
              requestedBaseTitle = cleanTitle,
              artistContext = artistContext,
            )
          if (resolved != null) {
            if (resolved.kind == tier) return resolved
            if (resolved.kind == SongVideoKind.AUDIO_FALLBACK) {
              audioFallbackHolders.add(resolved)
            }
          }
        }
        return null
      }

      val resolved =
        if (cleanTitle.isNotBlank() && artistContext.targetArtistNames.isNotEmpty()) {
          // 1. Official Music Video
          tryResolveTier(
            tier = SongVideoKind.MUSIC_VIDEO,
            queries =
              listOf(
                "$cleanTitle $primaryArtist official music video",
                "$cleanTitle $primaryArtist official video",
              ),
          )
            // 2. Official Visualizer
            ?: tryResolveTier(
              tier = SongVideoKind.VISUALIZER,
              queries = listOf("$cleanTitle $primaryArtist official visualizer"),
            )
            // 3. Official Lyric Video
            ?: tryResolveTier(
              tier = SongVideoKind.LYRIC_VIDEO,
              queries = listOf("$cleanTitle $primaryArtist official lyric video"),
            )
            // 4. Official Audio video / Topic art track
            ?: audioFallbackHolders.firstOrNull()
            ?: tryResolveTier(
              tier = SongVideoKind.AUDIO_FALLBACK,
              queries = listOf("$cleanTitle $primaryArtist official audio"),
            )
        } else {
          null
        }
          ?: resolveOriginalTrackAudioFallback(videoId)

      if (songVideoCache.size >= MAX_CACHE_ENTRIES) {
        songVideoCache.clear()
      }
      songVideoCache[cacheKey] = resolved
      resolved
    }

  private suspend fun resolveOriginalTrackAudioFallback(videoId: String): ResolvedSongVideo {
    val isPlayableYouTubeId =
      videoId.isNotBlank() &&
        !videoId.startsWith("addon_") &&
        !videoId.startsWith("local_") &&
        !videoId.startsWith("spotify_")

    if (isPlayableYouTubeId) {
      val (tracks, author) = resolveDirectVideoStreams(videoId)
      if (tracks.isNotEmpty()) {
        return ResolvedSongVideo(
          kind = SongVideoKind.AUDIO_FALLBACK,
          resolvedVideoId = videoId,
          tracks = tracks,
          channelAuthor = author,
          isAudioOnlyFallback = false,
        )
      }
    }

    return ResolvedSongVideo(
      kind = SongVideoKind.AUDIO_FALLBACK,
      resolvedVideoId = videoId,
      tracks = emptyList(),
      channelAuthor = null,
      isAudioOnlyFallback = true,
    )
  }

  private suspend fun buildOfficialArtistContext(
    artists: List<MediaMetadata.Artist>
  ): OfficialArtistContext {
    val targetNames = artists.mapNotNull { it.name.trim().takeIf(String::isNotBlank) }.distinct()
    val officialIds = linkedSetOf<String>()
    val artistVideos = mutableListOf<SongVideoCandidate>()

    val knownUcIds =
      artists.mapNotNull { it.id?.trim()?.takeIf { id -> id.startsWith("UC") } }.distinct().take(2)
    officialIds.addAll(knownUcIds)

    val cacheLookupIds =
      if (knownUcIds.isNotEmpty()) {
        knownUcIds
      } else {
        val primaryName = targetNames.firstOrNull().orEmpty()
        if (primaryName.isBlank()) {
          emptyList()
        } else {
          val key = SongVideoSelector.compactKey(primaryName)
          artistChannelIdCache[key]?.toList()
            ?: run {
              val searchArtist =
                YouTube.search(primaryName, YouTube.SearchFilter.FILTER_ARTIST)
                  .getOrNull()
                  ?.items
                  ?.filterIsInstance<ArtistItem>()
                  .orEmpty()
                  .firstOrNull { item ->
                    SongVideoSelector.isOfficialChannelNameMatch(
                      channelName = item.title,
                      targetArtistNames = listOf(primaryName),
                      allowTopicChannel = false,
                    )
                  }
              val resolvedSet = buildSet {
                searchArtist?.id?.takeIf { it.startsWith("UC") }?.let(::add)
                searchArtist?.channelId?.takeIf { it.startsWith("UC") }?.let(::add)
              }
              if (resolvedSet.isNotEmpty()) {
                artistChannelIdCache[key] = resolvedSet
              }
              resolvedSet.toList()
            }
        }
      }

    officialIds.addAll(cacheLookupIds)

    for (artistId in cacheLookupIds.take(1)) {
      val artistPage = YouTube.artist(artistId).getOrNull() ?: continue
      artistPage.artist.id.takeIf { it.startsWith("UC") }?.let { officialIds.add(it) }
      artistPage.artist.channelId?.takeIf { it.startsWith("UC") }?.let { officialIds.add(it) }
      artistPage.sections.forEach { section ->
        section.items.filterIsInstance<SongItem>().forEach { item ->
          if (item.isVideoSong || section.title.contains("video", ignoreCase = true)) {
            artistVideos.add(SongVideoSelector.fromSongItem(item, fromArtistPage = true))
          }
        }
      }
    }

    return OfficialArtistContext(
      targetArtistNames = targetNames,
      officialChannelIds = officialIds,
      artistPageVideos = artistVideos,
    )
  }

  private suspend fun resolveVerifiedCandidate(
    rankedCandidate: RankedSongVideoCandidate,
    requestedBaseTitle: String,
    artistContext: OfficialArtistContext,
  ): ResolvedSongVideo? {
    val candidate = rankedCandidate.candidate
    var verifiedAuthor: String? = null
    var verifiedKind: SongVideoKind = rankedCandidate.kind
    var resolvedTracks: List<VideoTrackOption> = emptyList()

    for (client in INNERTUBE_CLIENTS) {
      try {
        val response = YouTube.player(videoId = candidate.videoId, client = client).getOrNull()
        val details = response?.videoDetails
        val streamingData = response?.streamingData

        if (details != null) {
          val refinedKind =
            SongVideoSelector.classifyKind(
              candidateTitle = details.title ?: candidate.title,
              requestedBaseTitle = requestedBaseTitle,
              musicVideoType = details.musicVideoType ?: candidate.musicVideoType,
              uploaderAuthor = details.author,
            )
          val isOfficial =
            SongVideoSelector.isVerifiedPlayerUploader(
              channelId = details.channelId,
              author = details.author,
              videoMusicType = details.musicVideoType,
              candidate = candidate,
              kind = refinedKind,
              targetArtistNames = artistContext.targetArtistNames,
              officialChannelIds = artistContext.officialChannelIds,
            )
          if (!isOfficial) {
            Timber.tag(TAG)
              .d(
                "Rejected non-official candidate ${candidate.videoId} (${details.author} / ${details.channelId})"
              )
            return null
          }
          verifiedAuthor = details.author
          verifiedKind = refinedKind
        }

        if (streamingData != null) {
          val tracks = selectBestPerResolution(extractTracksFromStreamingData(streamingData))
          if (tracks.isNotEmpty()) {
            resolvedTracks = tracks
            break
          }
        }
      } catch (e: Exception) {
        Timber.tag(TAG).w(e, "InnerTube failed for candidate ${candidate.videoId}")
      }
    }

    if (resolvedTracks.isEmpty()) {
      val npTracks = selectBestPerResolution(resolveViaNewPipe(candidate.videoId))
      if (npTracks.isNotEmpty()) {
        resolvedTracks = npTracks
      }
    }

    if (resolvedTracks.isEmpty()) return null

    Timber.tag(TAG)
      .d(
        "Resolved ${verifiedKind.label}: '${candidate.title}' (${candidate.videoId}) by '${verifiedAuthor.orEmpty()}'"
      )
    return ResolvedSongVideo(
      kind = verifiedKind,
      resolvedVideoId = candidate.videoId,
      tracks = resolvedTracks,
      channelAuthor = verifiedAuthor,
      isAudioOnlyFallback = false,
    )
  }

  private suspend fun resolveDirectVideoStreams(videoId: String): Pair<List<VideoTrackOption>, String?> {
    val (innerTubeTracks, author) = resolveViaInnerTube(videoId)
    val results = innerTubeTracks.ifEmpty { resolveViaNewPipe(videoId) }
    return selectBestPerResolution(results) to author
  }

  private suspend fun resolveViaInnerTube(videoId: String): Pair<List<VideoTrackOption>, String?> {
    for (client in INNERTUBE_CLIENTS) {
      try {
        val response = YouTube.player(videoId = videoId, client = client).getOrNull()
        val streamingData = response?.streamingData ?: continue
        val tracks = extractTracksFromStreamingData(streamingData)
        if (tracks.isNotEmpty()) {
          Timber.tag(TAG)
            .d("Resolved ${tracks.size} video streams via InnerTube ${client.clientName}")
          return tracks to response.videoDetails?.author
        }
      } catch (e: Exception) {
        Timber.tag(TAG).w(e, "InnerTube failed to resolve video tracks for $videoId")
      }
    }
    return emptyList<VideoTrackOption>() to null
  }

  private fun extractTracksFromStreamingData(
    streamingData: PlayerResponse.StreamingData
  ): List<VideoTrackOption> {
    val bestAudioUrl =
      streamingData.adaptiveFormats
        .filter { it.mimeType.startsWith("audio/") && !it.url.isNullOrBlank() }
        .maxByOrNull { it.bitrate ?: 0 }
        ?.url

    return buildList {
      streamingData.formats.orEmpty().forEach { format ->
        val url = format.url ?: return@forEach
        val height = format.height ?: return@forEach
        if (height >= MIN_VIDEO_HEIGHT) {
          add(
            VideoTrackOption(
              label = "${height}p",
              height = height,
              videoUrl = url,
              audioUrl = null,
              isMuxed = true,
            )
          )
        }
      }

      streamingData.adaptiveFormats
        .filter {
          (it.width != null || it.mimeType.startsWith("video/")) && !it.url.isNullOrBlank()
        }
        .forEach { format ->
          val url = format.url ?: return@forEach
          val height = format.height ?: return@forEach
          if (height >= MIN_VIDEO_HEIGHT) {
            add(
              VideoTrackOption(
                label = "${height}p",
                height = height,
                videoUrl = url,
                audioUrl = bestAudioUrl,
                isMuxed = false,
              )
            )
          }
        }
    }
  }

  private fun resolveViaNewPipe(videoId: String): List<VideoTrackOption> =
    try {
      NewPipeExtractor.getVideoTracks(videoId).map { track ->
        VideoTrackOption(
          label = track.label,
          height = track.height,
          videoUrl = track.videoUrl,
          audioUrl = track.audioUrl,
          isMuxed = track.isMuxed,
        )
      }
    } catch (e: Exception) {
      Timber.tag(TAG).w(e, "NewPipe failed to resolve video tracks for $videoId")
      emptyList()
    }

  private fun selectBestPerResolution(tracks: List<VideoTrackOption>): List<VideoTrackOption> =
    tracks
      .groupBy { it.height }
      .mapNotNull { (_, group) ->
        group.firstOrNull { it.videoUrl.contains("mp4", ignoreCase = true) && it.isMuxed }
          ?: group.firstOrNull { it.videoUrl.contains("mp4", ignoreCase = true) }
          ?: group.firstOrNull()
      }
      .sortedByDescending { it.height }
}
