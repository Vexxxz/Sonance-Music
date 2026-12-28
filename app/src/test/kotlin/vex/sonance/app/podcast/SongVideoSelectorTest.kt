package vex.sonance.app.podcast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vex.sonance.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_ATV
import vex.sonance.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_OMV
import vex.sonance.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_UGC

class SongVideoSelectorTest {
  @Test
  fun priorityWaterfallRanksMusicVideoThenVisualizerThenLyricsThenAudio() {
    val candidates =
      listOf(
        SongVideoCandidate(
          videoId = "aud1",
          title = "Hati-Hati di Jalan (Official Audio)",
          artistNames = listOf("Tulus"),
          artistIds = listOf("UC_TULUS"),
          durationSec = 242,
          musicVideoType = MUSIC_VIDEO_TYPE_ATV,
        ),
        SongVideoCandidate(
          videoId = "lyr1",
          title = "Tulus - Hati-Hati di Jalan (Official Lyric Video)",
          artistNames = listOf("Tulus"),
          artistIds = listOf("UC_TULUS"),
          durationSec = 242,
          musicVideoType = MUSIC_VIDEO_TYPE_UGC,
        ),
        SongVideoCandidate(
          videoId = "vis1",
          title = "Tulus - Hati-Hati di Jalan (Official Visualizer)",
          artistNames = listOf("Tulus"),
          artistIds = listOf("UC_TULUS"),
          durationSec = 242,
          musicVideoType = MUSIC_VIDEO_TYPE_UGC,
        ),
        SongVideoCandidate(
          videoId = "mv1",
          title = "Tulus - Hati-Hati di Jalan (Official Music Video)",
          artistNames = listOf("Tulus"),
          artistIds = listOf("UC_TULUS"),
          durationSec = 250,
          musicVideoType = MUSIC_VIDEO_TYPE_OMV,
        ),
      )

    val ranked =
      SongVideoSelector.rankCandidates(
        candidates = candidates,
        requestedTitle = "Hati-Hati di Jalan",
        targetArtistNames = listOf("Tulus"),
        officialChannelIds = setOf("UC_TULUS"),
        requestedDurationSec = 242L,
      )

    assertEquals(
      listOf(
        SongVideoKind.MUSIC_VIDEO,
        SongVideoKind.VISUALIZER,
        SongVideoKind.LYRIC_VIDEO,
        SongVideoKind.AUDIO_FALLBACK,
      ),
      ranked.map { it.kind },
    )
    assertEquals(listOf("mv1", "vis1", "lyr1", "aud1"), ranked.map { it.candidate.videoId })
  }

  @Test
  fun rejectsUnofficialThirdPartyFanLyricAndCoverChannels() {
    val candidates =
      listOf(
        SongVideoCandidate(
          videoId = "fanLyrics1",
          title = "Billie Eilish - BIRDS OF A FEATHER (Lyrics)",
          artistNames = listOf("7clouds"),
          artistIds = listOf("UC_7CLOUDS"),
          durationSec = 210,
          musicVideoType = MUSIC_VIDEO_TYPE_UGC,
        ),
        SongVideoCandidate(
          videoId = "fanLyrics2",
          title = "Billie Eilish - BIRDS OF A FEATHER (Official Lyric Video)",
          artistNames = listOf("Billie Eilish Lyrics ID"),
          artistIds = listOf("UC_FAN_LYRICS"),
          durationSec = 210,
          musicVideoType = MUSIC_VIDEO_TYPE_UGC,
        ),
        SongVideoCandidate(
          videoId = "fanRemix",
          title = "Billie Eilish - BIRDS OF A FEATHER (Slowed + Reverb)",
          artistNames = listOf("Billie Eilish"),
          artistIds = listOf("UC_BILLIE"),
          durationSec = 240,
          musicVideoType = MUSIC_VIDEO_TYPE_UGC,
        ),
        SongVideoCandidate(
          videoId = "officialVis",
          title = "Billie Eilish - BIRDS OF A FEATHER (Official Visualizer)",
          artistNames = listOf("Billie Eilish"),
          artistIds = listOf("UC_BILLIE"),
          durationSec = 211,
          musicVideoType = MUSIC_VIDEO_TYPE_UGC,
        ),
      )

    val ranked =
      SongVideoSelector.rankCandidates(
        candidates = candidates,
        requestedTitle = "BIRDS OF A FEATHER",
        targetArtistNames = listOf("Billie Eilish"),
        officialChannelIds = setOf("UC_BILLIE"),
        requestedDurationSec = 210L,
      )

    assertEquals(listOf("officialVis"), ranked.map { it.candidate.videoId })
    assertEquals(SongVideoKind.VISUALIZER, ranked.single().kind)
  }

  @Test
  fun verifiesUploaderAuthorNamesAccuratelyAndRestrictsTopicToAudioOnly() {
    assertTrue(
      SongVideoSelector.isOfficialChannelNameMatch(
        channelName = "TaylorSwiftVEVO",
        targetArtistNames = listOf("Taylor Swift"),
        allowTopicChannel = false,
      )
    )
    assertTrue(
      SongVideoSelector.isOfficialChannelNameMatch(
        channelName = "Billie Eilish Official",
        targetArtistNames = listOf("Billie Eilish"),
        allowTopicChannel = false,
      )
    )
    assertFalse(
      SongVideoSelector.isOfficialChannelNameMatch(
        channelName = "Taylor Swift Fans Indonesia",
        targetArtistNames = listOf("Taylor Swift"),
        allowTopicChannel = false,
      )
    )
    assertFalse(
      SongVideoSelector.isOfficialChannelNameMatch(
        channelName = "Tulus - Topic",
        targetArtistNames = listOf("Tulus"),
        allowTopicChannel = false,
      )
    )
    assertTrue(
      SongVideoSelector.isOfficialChannelNameMatch(
        channelName = "Tulus - Topic",
        targetArtistNames = listOf("Tulus"),
        allowTopicChannel = true,
      )
    )
  }
}
