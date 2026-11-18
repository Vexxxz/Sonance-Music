package echo.music.iad1tya.ui.screens.settings

import android.app.Activity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.*
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.SonanceCard
import echo.music.iad1tya.ui.component.SonanceDivider
import echo.music.iad1tya.ui.component.SonanceSectionHeader
import echo.music.iad1tya.ui.component.SonanceSegmentedControl
import echo.music.iad1tya.ui.component.SonanceToggleRow
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceColors
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.rememberPreference

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HapticsSettings(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  activity: Activity,
  snackbarHostState: SnackbarHostState,
  highlightKey: String? = null
) {
  val scrollState = rememberScrollState()

  val (enableHaptics, onEnableHapticsChange) =
    rememberPreference(EnableHapticsKey, defaultValue = false)
  val (hapticIntensityName, onHapticIntensityChange) =
    rememberPreference(HapticIntensityKey, defaultValue = HapticIntensity.MEDIUM.name)
  val (enableClickHaptics, onEnableClickHapticsChange) =
    rememberPreference(EnableClickHapticsKey, defaultValue = true)
  val (enableLongPressHaptics, onEnableLongPressHapticsChange) =
    rememberPreference(EnableLongPressHapticsKey, defaultValue = true)
  val (enableScrollEdgeHaptics, onEnableScrollEdgeHapticsChange) =
    rememberPreference(EnableScrollEdgeHapticsKey, defaultValue = true)
  val (enableSliderHaptics, onEnableSliderHapticsChange) =
    rememberPreference(EnableSliderHapticsKey, defaultValue = true)

  val hapticIntensity =
    remember(hapticIntensityName) { HapticIntensity.fromName(hapticIntensityName) }

  val palette = LocalSonancePalette.current

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = palette.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(R.string.haptics),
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
              contentDescription = "Kembali",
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
      // 1. SAKLAR UTAMA GETARAN
      SonanceSectionHeader("Respon Taktil & Getaran")
      SonanceCard {
        SonanceToggleRow(
          icon = painterResource(R.drawable.vibration),
          title = stringResource(R.string.enable_haptics),
          subtitle = stringResource(R.string.enable_haptics_desc),
          checked = enableHaptics,
          onCheckedChange = onEnableHapticsChange
        )
      }

      // 2. INTENSITAS & GESTUR GETARAN
      if (enableHaptics) {
        SonanceSectionHeader("Intensitas Getaran")
        SonanceCard {
          Column(modifier = Modifier.padding(16.dp)) {
            Text(
              text = stringResource(R.string.haptics_intensity),
              style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp
              ),
              color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
              text = stringResource(R.string.haptics_intensity_desc),
              style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            SonanceSegmentedControl(
              options = listOf(
                HapticIntensity.LIGHT to stringResource(R.string.haptic_intensity_light),
                HapticIntensity.MEDIUM to stringResource(R.string.haptic_intensity_medium),
                HapticIntensity.STRONG to stringResource(R.string.haptic_intensity_strong),
              ),
              selected = hapticIntensity,
              onSelect = { onHapticIntensityChange(it.name) }
            )
          }
        }

        SonanceSectionHeader("Umpan Balik Sentuhan")
        SonanceCard {
          SonanceToggleRow(
            icon = painterResource(R.drawable.radio_button_checked),
            title = stringResource(R.string.haptic_click_feedback),
            subtitle = stringResource(R.string.haptic_click_feedback_desc),
            checked = enableClickHaptics,
            onCheckedChange = onEnableClickHapticsChange
          )
          SonanceDivider()
          SonanceToggleRow(
            icon = painterResource(R.drawable.drag_handle),
            title = stringResource(R.string.haptic_long_press_feedback),
            subtitle = stringResource(R.string.haptic_long_press_feedback_desc),
            checked = enableLongPressHaptics,
            onCheckedChange = onEnableLongPressHapticsChange
          )
          SonanceDivider()
          SonanceToggleRow(
            icon = painterResource(R.drawable.swipe),
            title = stringResource(R.string.haptic_scroll_edge_feedback),
            subtitle = stringResource(R.string.haptic_scroll_edge_feedback_desc),
            checked = enableScrollEdgeHaptics,
            onCheckedChange = onEnableScrollEdgeHapticsChange
          )
          SonanceDivider()
          SonanceToggleRow(
            icon = painterResource(R.drawable.sliders),
            title = stringResource(R.string.haptic_slider_feedback),
            subtitle = stringResource(R.string.haptic_slider_feedback_desc),
            checked = enableSliderHaptics,
            onCheckedChange = onEnableSliderHapticsChange
          )
        }
      }

      Spacer(
        Modifier.windowInsetsPadding(
          LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom)
        )
      )
    }
  }
}
