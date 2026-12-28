package vex.sonance.app.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlin.math.roundToInt
import vex.sonance.app.R
import vex.sonance.app.constants.AmbientArtScaleKey
import vex.sonance.app.constants.AmbientShowArtKey
import vex.sonance.app.constants.AmbientShowArtistKey
import vex.sonance.app.constants.AmbientShowLyricsKey
import vex.sonance.app.constants.AmbientShowTitleKey
import vex.sonance.app.constants.AmbientSpacingKey
import vex.sonance.app.constants.LyricsAnimationStyle
import vex.sonance.app.constants.LyricsAnimationStyleKey
import vex.sonance.app.constants.LyricsLineSpacingKey
import vex.sonance.app.constants.LyricsTextSizeKey
import vex.sonance.app.ui.component.StageSettingsChoiceDialog
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsNavRow
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.component.StageSettingsSliderRow
import vex.sonance.app.ui.component.StageSettingsToggleRow
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference

/** Reusable configuration body for ambient mode layout and typography controls. */
@Composable
fun AmbientSettingsContent(modifier: Modifier = Modifier) {
  var showLyrics by rememberPreference(AmbientShowLyricsKey, true)
  var lyricsAnimationStyle by
    rememberEnumPreference(LyricsAnimationStyleKey, LyricsAnimationStyle.echomusic_1)
  var showAnimationDialog by remember { mutableStateOf(false) }

  if (showAnimationDialog) {
    StageSettingsChoiceDialog(
      title = stringResource(R.string.lyrics_animation_style),
      values = LyricsAnimationStyle.entries,
      current = lyricsAnimationStyle,
      valueText = { it.name },
      onSelect = { style ->
        lyricsAnimationStyle = style
        showAnimationDialog = false
      },
      onDismiss = { showAnimationDialog = false },
    )
  }

  Column(
    modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    AmbientDisplaySection(
      showLyrics = showLyrics,
      onShowLyricsChange = { showLyrics = it },
    )

    if (showLyrics) {
      AmbientLyricsSection(
        animationStyleName = lyricsAnimationStyle.name,
        onOpenAnimationPicker = { showAnimationDialog = true },
      )
    }
  }
}

/** Dedicated settings screen wrapping [AmbientSettingsContent]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AmbientSettingsScreen(navController: NavController) {
  StageSettingsScaffold(
    kicker = "TAMPILAN AMBIENT",
    title = stringResource(R.string.ambient_mode_title),
    subtitle = "Atur proporsi sampul album, lirik layar penuh, dan tipografi mode lanskap.",
    navController = navController,
  ) {
    AmbientSettingsContent()
  }
}

@Composable
private fun AmbientDisplaySection(
  showLyrics: Boolean,
  onShowLyricsChange: (Boolean) -> Unit,
) {
  var showArt by rememberPreference(AmbientShowArtKey, true)
  var artScale by rememberPreference(AmbientArtScaleKey, 0.85f)
  var showTitle by rememberPreference(AmbientShowTitleKey, false)
  var showArtist by rememberPreference(AmbientShowArtistKey, false)
  var spacing by rememberPreference(AmbientSpacingKey, 32f)

  StageSettingsGroup(title = stringResource(R.string.ambient_display_section)) {
    StageSettingsToggleRow(
      iconRes = R.drawable.image,
      title = stringResource(R.string.ambient_show_art),
      subtitle = stringResource(R.string.ambient_show_art_desc),
      checked = showArt,
      onCheckedChange = { showArt = it },
      shape = SonanceStageTokens.shapes.sleeve,
    )
    if (showArt) {
      StageSettingsSliderRow(
        title = stringResource(R.string.ambient_art_scale),
        valueText = "${(artScale * 100).roundToInt()}%",
        value = artScale,
        valueRange = 0.3f..1.0f,
        onValueChange = { artScale = it },
      )
    }
    StageSettingsSliderRow(
      title = stringResource(R.string.ambient_art_lyrics_spacing),
      valueText = "${spacing.roundToInt()} dp",
      value = spacing,
      valueRange = 0f..100f,
      onValueChange = { spacing = it },
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.music_note,
      title = stringResource(R.string.ambient_show_title),
      checked = showTitle,
      onCheckedChange = { showTitle = it },
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.person,
      title = stringResource(R.string.ambient_show_artist),
      checked = showArtist,
      onCheckedChange = { showArtist = it },
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.lyrics,
      title = stringResource(R.string.ambient_show_lyrics),
      subtitle = stringResource(R.string.ambient_show_lyrics_desc),
      checked = showLyrics,
      onCheckedChange = onShowLyricsChange,
      shape = SonanceStageTokens.shapes.sleeveMirror,
    )
  }
}

@Composable
private fun AmbientLyricsSection(
  animationStyleName: String,
  onOpenAnimationPicker: () -> Unit,
) {
  var lyricsTextSize by rememberPreference(LyricsTextSizeKey, 24f)
  var lyricsLineSpacing by rememberPreference(LyricsLineSpacingKey, 1.3f)

  StageSettingsGroup(title = stringResource(R.string.ambient_lyrics_section)) {
    StageSettingsSliderRow(
      title = stringResource(R.string.ambient_lyrics_text_size),
      valueText = "${lyricsTextSize.roundToInt()} sp",
      value = lyricsTextSize,
      valueRange = 12f..48f,
      onValueChange = { lyricsTextSize = it },
      shape = SonanceStageTokens.shapes.sleeve,
    )
    StageSettingsSliderRow(
      title = stringResource(R.string.ambient_lyrics_line_spacing),
      valueText = "%.1fx".format(lyricsLineSpacing),
      value = lyricsLineSpacing,
      valueRange = 0.5f..2.5f,
      onValueChange = { lyricsLineSpacing = it },
    )
    StageSettingsNavRow(
      iconRes = R.drawable.music_note,
      title = stringResource(R.string.ambient_lyrics_animation),
      valueBadge = animationStyleName.uppercase(),
      onClick = onOpenAnimationPicker,
      shape = SonanceStageTokens.shapes.sleeveMirror,
    )
  }
}
