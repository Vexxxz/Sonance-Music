package echo.music.iad1tya.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.CanvasThumbnailAnimationKey
import echo.music.iad1tya.constants.MusicFlowAnimatedBackgroundKey
import echo.music.iad1tya.constants.MusicFlowAutoNextKey
import echo.music.iad1tya.constants.MusicFlowAutoplayKey
import echo.music.iad1tya.constants.MusicFlowCellularPrefetchKey
import echo.music.iad1tya.constants.MusicFlowEnabledKey
import echo.music.iad1tya.constants.MusicFlowHideRecentKey
import echo.music.iad1tya.constants.MusicFlowLyricsKey
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.SonanceCard
import echo.music.iad1tya.ui.component.SonanceDivider
import echo.music.iad1tya.ui.component.SonanceSectionHeader
import echo.music.iad1tya.ui.component.SonanceToggleRow
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceColors
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.rememberPreference

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicFlowSettings(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
) {
  val scrollState = rememberScrollState()
  val (inheritedCanvas) = rememberPreference(CanvasThumbnailAnimationKey, defaultValue = false)

  val (enabled, onEnabledChange) = rememberPreference(MusicFlowEnabledKey, defaultValue = true)
  val (autoplay, onAutoplayChange) = rememberPreference(MusicFlowAutoplayKey, defaultValue = true)
  val (autoNext, onAutoNextChange) = rememberPreference(MusicFlowAutoNextKey, defaultValue = true)
  val (hideRecent, onHideRecentChange) = rememberPreference(MusicFlowHideRecentKey, defaultValue = true)

  val (animatedBg, onAnimatedBgChange) = rememberPreference(MusicFlowAnimatedBackgroundKey, defaultValue = inheritedCanvas)
  val (lyrics, onLyricsChange) = rememberPreference(MusicFlowLyricsKey, defaultValue = true)
  val (cellularPrefetch, onCellularPrefetchChange) = rememberPreference(MusicFlowCellularPrefetchKey, defaultValue = true)
  val palette = LocalSonancePalette.current

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = palette.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(R.string.music_flow),
            style = MaterialTheme.typography.titleLarge.copy(
              fontWeight = FontWeight.Bold,
              letterSpacing = 0.5.sp
            ),
            color = palette.textHigh
          )
        },
        navigationIcon = {
          IconButton(onClick = navController::navigateUp, onLongClick = navController::backToMain) {
            Icon(
              painter = painterResource(R.drawable.arrow_back),
              contentDescription = stringResource(R.string.back_button_desc),
              tint = palette.textHigh
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = palette.background,
          scrolledContainerColor = palette.surface,
        ),
        scrollBehavior = scrollBehavior,
      )
    }
  ) { paddingValues ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(
          LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal)
        )
        .verticalScroll(scrollState)
        .padding(
          start = 16.dp,
          top = paddingValues.calculateTopPadding() + 8.dp,
          end = 16.dp,
          bottom = 48.dp
        ),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      // 1. PENGATURAN UTAMA
      SonanceSectionHeader("Alur Pemutaran Music Flow")
      SonanceCard {
        SonanceToggleRow(
          icon = painterResource(R.drawable.swipe_vertical),
          title = stringResource(R.string.music_flow_enable),
          subtitle = stringResource(R.string.music_flow_enable_description),
          checked = enabled,
          onCheckedChange = onEnabledChange
        )
        SonanceDivider()
        SonanceToggleRow(
          icon = painterResource(R.drawable.play),
          title = stringResource(R.string.music_flow_autoplay),
          subtitle = stringResource(R.string.music_flow_autoplay_description),
          checked = autoplay,
          onCheckedChange = onAutoplayChange,
          enabled = enabled
        )
        SonanceDivider()
        SonanceToggleRow(
          icon = painterResource(R.drawable.skip_next),
          title = stringResource(R.string.music_flow_auto_next),
          subtitle = stringResource(R.string.music_flow_auto_next_description),
          checked = autoNext,
          onCheckedChange = onAutoNextChange,
          enabled = enabled
        )
        SonanceDivider()
        SonanceToggleRow(
          icon = painterResource(R.drawable.history),
          title = stringResource(R.string.music_flow_hide_recent),
          subtitle = stringResource(R.string.music_flow_hide_recent_description),
          checked = hideRecent,
          onCheckedChange = onHideRecentChange,
          enabled = enabled
        )
      }

      // 2. VISUAL DAN BUFFERING
      SonanceSectionHeader("Visual dan Buffering")
      SonanceCard {
        SonanceToggleRow(
          icon = painterResource(R.drawable.graphic_eq),
          title = stringResource(R.string.music_flow_animated_background),
          subtitle = stringResource(R.string.music_flow_animated_background_description),
          checked = animatedBg,
          onCheckedChange = onAnimatedBgChange,
          enabled = enabled
        )
        SonanceDivider()
        SonanceToggleRow(
          icon = painterResource(R.drawable.lyrics),
          title = stringResource(R.string.music_flow_lyrics),
          subtitle = stringResource(R.string.music_flow_lyrics_description),
          checked = lyrics,
          onCheckedChange = onLyricsChange,
          enabled = enabled
        )
        SonanceDivider()
        SonanceToggleRow(
          icon = painterResource(R.drawable.music_note),
          title = stringResource(R.string.music_flow_cellular_prefetch),
          subtitle = stringResource(R.string.music_flow_cellular_prefetch_description),
          checked = cellularPrefetch,
          onCheckedChange = onCellularPrefetchChange,
          enabled = enabled
        )
      }

      Spacer(
        Modifier.windowInsetsPadding(
          LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom)
        )
      )
    }
  }
}
