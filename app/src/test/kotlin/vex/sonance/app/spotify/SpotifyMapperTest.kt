package vex.sonance.app.spotify

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vex.sonance.app.spotify.models.SpotifySimpleArtist
import vex.sonance.app.spotify.models.SpotifyTrack

class SpotifyMapperTest {

  @Test
  fun singleWordRemixDoesNotMatchDifferentSongBySameArtist() {
    assertFalse(
      SpotifyMapper.hasAcceptableTitleMatch(
        spotifyTitle = "NO (TikTok Edit) - Remix",
        candidateTitle = "Esta No Esta",
        candidateArtist = "EDITKINGS, Cover",
        spotifyArtist = "EDITKINGS",
      )
    )
  }

  @Test
  fun singleWordTitleMatchesExactAndRenditionVariants() {
    assertTrue(
      SpotifyMapper.hasAcceptableTitleMatch(
        spotifyTitle = "NO (TikTok Edit) - Remix",
        candidateTitle = "NO (TikTok Edit)",
        candidateArtist = "EDITKINGS",
        spotifyArtist = "EDITKINGS",
      )
    )
    assertTrue(
      SpotifyMapper.hasAcceptableTitleMatch(
        spotifyTitle = "NO (TikTok Edit) - Remix",
        candidateTitle = "EDITKINGS - NO (Official Audio)",
        candidateArtist = "EDITKINGS",
        spotifyArtist = "EDITKINGS",
      )
    )
    assertTrue(
      SpotifyMapper.hasAcceptableTitleMatch(
        spotifyTitle = "NO",
        candidateTitle = "NO (2024)",
        candidateArtist = "EDITKINGS",
        spotifyArtist = "EDITKINGS",
      )
    )
  }

  @Test
  fun multiWordTitleRejectsDifferentSecondWord() {
    assertFalse(
      SpotifyMapper.hasAcceptableTitleMatch(
        spotifyTitle = "My Love",
        candidateTitle = "My Life",
        candidateArtist = "Artist",
        spotifyArtist = "Artist",
      )
    )
    assertFalse(
      SpotifyMapper.hasAcceptableTitleMatch(
        spotifyTitle = "Love",
        candidateTitle = "Bad Love",
        candidateArtist = "Artist",
        spotifyArtist = "Artist",
      )
    )
  }

  @Test
  fun buildCoreSearchQueryStripsRemixEditNoise() {
    val track =
      SpotifyTrack(
        id = "123",
        name = "NO (TikTok Edit) - Remix",
        artists = listOf(SpotifySimpleArtist(name = "EDITKINGS")),
      )
    assertTrue(SpotifyMapper.buildCoreSearchQuery(track).equals("EDITKINGS no", ignoreCase = true))
  }
}
