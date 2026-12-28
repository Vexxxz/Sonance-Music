package vex.sonance.app.ui.screens.wrapped

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Color palette applied to an individual Rewind story slide. */
@Immutable
data class SpotifySlideTheme(
  val background: Color,
  val headline: Color,
  val label: Color,
  val bodyText: Color,
  val logoTint: Color,
  val cardSurface: Color,
  val progressColor: Color,
)

private val STORY_SLIDE_THEMES =
  listOf(
    SpotifySlideTheme(
      background = Color(0xFF5925DC),
      headline = Color(0xFFFFFFFF),
      label = Color(0xFF00F5D4),
      bodyText = Color(0xFFE9D5FF),
      logoTint = Color(0xFFFFFFFF),
      cardSurface = Color(0xFF4318B0),
      progressColor = Color(0xFF00F5D4),
    ),
    SpotifySlideTheme(
      background = Color(0xFFFFC700),
      headline = Color(0xFF0A0A0A),
      label = Color(0xFF1E293B),
      bodyText = Color(0xFF1E293B),
      logoTint = Color(0xFF0A0A0A),
      cardSurface = Color(0xFFE5B300),
      progressColor = Color(0xFF0A0A0A),
    ),
    SpotifySlideTheme(
      background = Color(0xFF025940),
      headline = Color(0xFF34D399),
      label = Color(0xFFA7F3D0),
      bodyText = Color(0xFFE6FFFA),
      logoTint = Color(0xFFFFFFFF),
      cardSurface = Color(0xFF034431),
      progressColor = Color(0xFF34D399),
    ),
    SpotifySlideTheme(
      background = Color(0xFFE02424),
      headline = Color(0xFFFFDF00),
      label = Color(0xFFFFDF00),
      bodyText = Color(0xFFFFFFFF),
      logoTint = Color(0xFFFFDF00),
      cardSurface = Color(0xFFB91C1C),
      progressColor = Color(0xFFFFDF00),
    ),
    SpotifySlideTheme(
      background = Color(0xFF1E40AF),
      headline = Color(0xFFFFFFFF),
      label = Color(0xFF38BDF8),
      bodyText = Color(0xFFDBEAFE),
      logoTint = Color(0xFFFFFFFF),
      cardSurface = Color(0xFF1E3A8A),
      progressColor = Color(0xFF38BDF8),
    ),
    SpotifySlideTheme(
      background = Color(0xFF4C1D95),
      headline = Color(0xFF00F5D4),
      label = Color(0xFF00F5D4),
      bodyText = Color(0xFFF3E8FF),
      logoTint = Color(0xFF00F5D4),
      cardSurface = Color(0xFF3B0764),
      progressColor = Color(0xFF00F5D4),
    ),
    SpotifySlideTheme(
      background = Color(0xFFEA580C),
      headline = Color(0xFFFFFBEB),
      label = Color(0xFFFEF3C7),
      bodyText = Color(0xFFFFEDD5),
      logoTint = Color(0xFFFFFBEB),
      cardSurface = Color(0xFFC2410C),
      progressColor = Color(0xFFFFFBEB),
    ),
    SpotifySlideTheme(
      background = Color(0xFF701A75),
      headline = Color(0xFFA3E635),
      label = Color(0xFFA3E635),
      bodyText = Color(0xFFFDF4FF),
      logoTint = Color(0xFFA3E635),
      cardSurface = Color(0xFF4A044E),
      progressColor = Color(0xFFA3E635),
    ),
  )

internal fun resolveSlideTheme(
  slideIndex: Int,
  posterTheme: WrappedPosterTheme,
): SpotifySlideTheme =
  STORY_SLIDE_THEMES.getOrNull(slideIndex)
    ?: SpotifySlideTheme(
      background = posterTheme.composeBg,
      headline = posterTheme.composeHeadline,
      label = posterTheme.composeAccent,
      bodyText = posterTheme.composeSecondary,
      logoTint = posterTheme.composeHeadline,
      cardSurface = posterTheme.composeBg,
      progressColor = posterTheme.composeAccent,
    )

internal fun personaNarrative(vibe: String): String =
  when (vibe) {
    "Certified Audiophile" ->
      "Music is your fuel, sanctuary, and frequency. You don't just listen: you live inside the sound."
    "Musical Nomad" ->
      "You cross sonic borders effortlessly. Your taste spans worlds, moods, and eras without missing a beat."
    "Infinite Playlist Curator" ->
      "Your queue is bottomless. You unearth diamonds before the rest of the world catches on."
    "Devoted Superfan" ->
      "When an artist clicks with your soul, you stand by their discography faithfully on repeat."
    else -> "You move with the rhythm, always listening deeply to whatever moves your spirit."
  }
