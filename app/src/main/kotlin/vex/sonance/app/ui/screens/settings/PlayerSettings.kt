/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.screens.settings

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlin.math.roundToInt
import vex.sonance.app.R
import vex.sonance.app.constants.AudioLoudnessPreset
import vex.sonance.app.constants.AudioLoudnessPresetKey
import vex.sonance.app.constants.AudioNormalizationKey
import vex.sonance.app.constants.AudioQuality
import vex.sonance.app.constants.AudioQualityCellularKey
import vex.sonance.app.constants.AudioQualityWifiKey
import vex.sonance.app.constants.AutoDownloadOnLikeKey
import vex.sonance.app.constants.AutoSkipNextOnErrorKey
import vex.sonance.app.constants.AutomixCrossfadeKey
import vex.sonance.app.constants.CrossfadeDurationKey
import vex.sonance.app.constants.CrossfadeEnabledKey
import vex.sonance.app.constants.CrossfadeGaplessKey
import vex.sonance.app.constants.DataSaverEnabledKey
import vex.sonance.app.constants.DownloadOnWifiOnlyKey
import vex.sonance.app.constants.DownloadWithMetadataKey
import vex.sonance.app.constants.EnableBitPerfectUsbDacKey
import vex.sonance.app.constants.KeepScreenOn
import vex.sonance.app.constants.PauseOnMute
import vex.sonance.app.constants.PersistentQueueKey
import vex.sonance.app.constants.PlaybackEngine
import vex.sonance.app.constants.PlaybackEngineKey
import vex.sonance.app.constants.PreferExtensionAudioKey
import vex.sonance.app.constants.PreloadLyricsEnabledKey
import vex.sonance.app.constants.PreloadNextSongEnabledKey
import vex.sonance.app.constants.PreloadNextSongLimitKey
import vex.sonance.app.constants.ResumeOnBluetoothConnectKey
import vex.sonance.app.constants.ShowSeekButtonsKey
import vex.sonance.app.constants.SimilarContent
import vex.sonance.app.constants.SkipSilenceKey
import vex.sonance.app.constants.StopMusicOnTaskClearKey
import vex.sonance.app.extensions.ExtensionManager
import vex.sonance.app.ui.component.DefaultDialog
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageSettingsChoiceDialog
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsNavRow
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.component.StageSettingsSliderRow
import vex.sonance.app.ui.component.StageSettingsToggleRow
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.YTPlayerUtils
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference

/**
 * Player and audio settings covering streaming quality, transitions, DSP, preloading, and behavior.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSettings(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
  highlightKey: String? = null,
) {
  val context = LocalContext.current
  val highlightMatch = highlightKey?.lowercase()

  val (preferExtensionAudio) = rememberPreference(PreferExtensionAudioKey, defaultValue = true)
  val (dataSaverEnabled, onDataSaverEnabledChange) =
    rememberPreference(DataSaverEnabledKey, defaultValue = false)

  var hasEnabledAddons by remember { mutableStateOf(true) }
  val extensionManager = remember { ExtensionManager(context) }
  LaunchedEffect(preferExtensionAudio) {
    hasEnabledAddons = extensionManager.hasEnabledAddons()
  }

  val areExtensionsEnabled = preferExtensionAudio && hasEnabledAddons
  val lockedWifiLossless = !areExtensionsEnabled
  val lockedCellularLossless = !areExtensionsEnabled || dataSaverEnabled

  val (audioQualityWifi, onAudioQualityWifiChange) =
    rememberEnumPreference(AudioQualityWifiKey, defaultValue = AudioQuality.LOSSLESS)
  val (audioQualityCellular, onAudioQualityCellularChange) =
    rememberEnumPreference(AudioQualityCellularKey, defaultValue = AudioQuality.MEDIUM)

  LaunchedEffect(areExtensionsEnabled, dataSaverEnabled, audioQualityWifi, audioQualityCellular) {
    val normalizedWifi = normalizeQuality(audioQualityWifi, lockedWifiLossless)
    if (normalizedWifi != audioQualityWifi) {
      onAudioQualityWifiChange(normalizedWifi)
    }
    val normalizedCellular = normalizeQuality(audioQualityCellular, lockedCellularLossless)
    if (normalizedCellular != audioQualityCellular) {
      onAudioQualityCellularChange(normalizedCellular)
    }
  }

  val (crossfadeEnabled, onCrossfadeEnabledChange) =
    rememberPreference(CrossfadeEnabledKey, defaultValue = false)
  val (crossfadeDuration, onCrossfadeDurationChange) =
    rememberPreference(CrossfadeDurationKey, defaultValue = 5f)
  val (automixCrossfade, onAutomixCrossfadeChange) =
    rememberPreference(AutomixCrossfadeKey, defaultValue = false)
  val (crossfadeGapless, onCrossfadeGaplessChange) =
    rememberPreference(CrossfadeGaplessKey, defaultValue = true)

  val (enableBitPerfectUsbDac, onEnableBitPerfectUsbDacChange) =
    rememberPreference(EnableBitPerfectUsbDacKey, defaultValue = false)
  val (audioNormalization, onAudioNormalizationChange) =
    rememberPreference(AudioNormalizationKey, defaultValue = true)
  val (audioLoudnessPreset, onAudioLoudnessPresetChange) =
    rememberEnumPreference(AudioLoudnessPresetKey, defaultValue = AudioLoudnessPreset.NORMAL)
  val (skipSilence, onSkipSilenceChange) = rememberPreference(SkipSilenceKey, defaultValue = false)

  val (playbackEngine, onPlaybackEngineChange) =
    rememberEnumPreference(PlaybackEngineKey, defaultValue = PlaybackEngine.AUTO)

  var showLoudnessPresetDialog by remember { mutableStateOf(false) }
  var showPlaybackEngineDialog by remember { mutableStateOf(false) }
  var showCrossfadeBetaDialog by remember { mutableStateOf(false) }
  var showCellularLosslessWarning by remember { mutableStateOf(false) }

  PlayerSettingsDialogs(
    showLoudnessPresetDialog = showLoudnessPresetDialog,
    onDismissLoudnessPreset = { showLoudnessPresetDialog = false },
    audioLoudnessPreset = audioLoudnessPreset,
    onSelectLoudnessPreset = {
      onAudioLoudnessPresetChange(it)
      showLoudnessPresetDialog = false
    },
    showPlaybackEngineDialog = showPlaybackEngineDialog,
    onDismissPlaybackEngine = { showPlaybackEngineDialog = false },
    playbackEngine = playbackEngine,
    onSelectPlaybackEngine = {
      onPlaybackEngineChange(it)
      YTPlayerUtils.playbackEngine = it
      showPlaybackEngineDialog = false
    },
    showCrossfadeBetaDialog = showCrossfadeBetaDialog,
    onDismissCrossfadeBeta = { showCrossfadeBetaDialog = false },
    onEnableCrossfade = {
      showCrossfadeBetaDialog = false
      onCrossfadeEnabledChange(true)
    },
    showCellularLosslessWarning = showCellularLosslessWarning,
    onDismissCellularLosslessWarning = { showCellularLosslessWarning = false },
    onConfirmCellularLossless = {
      showCellularLosslessWarning = false
      onAudioQualityCellularChange(AudioQuality.LOSSLESS)
    },
  )

  StageSettingsScaffold(
    kicker = stringResource(R.string.audio_processing),
    title = stringResource(R.string.player_and_audio),
    navController = navController,
  ) {
    StreamingQualitySection(
      context = context,
      navController = navController,
      audioQualityWifi = audioQualityWifi,
      onAudioQualityWifiChange = onAudioQualityWifiChange,
      audioQualityCellular = audioQualityCellular,
      onAudioQualityCellularChange = onAudioQualityCellularChange,
      dataSaverEnabled = dataSaverEnabled,
      onDataSaverEnabledChange = onDataSaverEnabledChange,
      areExtensionsEnabled = areExtensionsEnabled,
      lockedWifiLossless = lockedWifiLossless,
      lockedCellularLossless = lockedCellularLossless,
      onShowCellularLosslessWarning = { showCellularLosslessWarning = true },
      playbackEngine = playbackEngine,
      onOpenPlaybackEngineDialog = { showPlaybackEngineDialog = true },
      highlightMatch = highlightMatch,
    )

    SongTransitionsSection(
      crossfadeEnabled = crossfadeEnabled,
      onToggleCrossfade = {
        if (!crossfadeEnabled) {
          showCrossfadeBetaDialog = true
        } else {
          onCrossfadeEnabledChange(false)
          onAutomixCrossfadeChange(false)
        }
      },
      crossfadeDuration = crossfadeDuration,
      onCrossfadeDurationChange = onCrossfadeDurationChange,
      crossfadeGapless = crossfadeGapless,
      onCrossfadeGaplessChange = onCrossfadeGaplessChange,
      automixCrossfade = automixCrossfade,
      onToggleAutomix = {
        onAutomixCrossfadeChange(it)
        onCrossfadeEnabledChange(it)
      },
      highlightMatch = highlightMatch,
    )

    AudioProcessingSection(
      enableBitPerfectUsbDac = enableBitPerfectUsbDac,
      onEnableBitPerfectUsbDacChange = onEnableBitPerfectUsbDacChange,
      audioNormalization = audioNormalization,
      onAudioNormalizationChange = onAudioNormalizationChange,
      audioLoudnessPreset = audioLoudnessPreset,
      onOpenLoudnessPresetDialog = { showLoudnessPresetDialog = true },
      skipSilence = skipSilence,
      onSkipSilenceChange = onSkipSilenceChange,
      highlightMatch = highlightMatch,
    )

    PreloadAndDownloadsSection(dataSaverEnabled = dataSaverEnabled)

    PlayerBehaviorSection()
  }
}

private fun normalizeQuality(quality: AudioQuality, lockedLossless: Boolean): AudioQuality =
  when {
    quality == AudioQuality.HIGH -> AudioQuality.MEDIUM
    lockedLossless && quality == AudioQuality.LOSSLESS -> AudioQuality.MEDIUM
    else -> quality
  }

private fun handleQualitySelection(
  context: Context,
  selected: AudioQuality,
  currentSelected: AudioQuality,
  isCellular: Boolean,
  dataSaverEnabled: Boolean,
  areExtensionsEnabled: Boolean,
  onConfirmCellularLossless: () -> Unit,
  onUpdate: (AudioQuality) -> Unit,
) {
  if (selected == AudioQuality.LOSSLESS && isCellular && dataSaverEnabled) {
    Toast.makeText(
        context,
        context.getString(R.string.extension_data_saver_toast),
        Toast.LENGTH_SHORT,
      )
      .show()
    return
  }
  if (selected == AudioQuality.LOSSLESS && !areExtensionsEnabled) {
    Toast.makeText(
        context,
        "Kualitas Lossless butuh Ekstensi Audio aktif.",
        Toast.LENGTH_SHORT,
      )
      .show()
    return
  }
  if (selected == AudioQuality.LOSSLESS && isCellular && currentSelected != AudioQuality.LOSSLESS) {
    onConfirmCellularLossless()
    return
  }
  onUpdate(selected)
}

@Composable
private fun PlayerSettingsDialogs(
  showLoudnessPresetDialog: Boolean,
  onDismissLoudnessPreset: () -> Unit,
  audioLoudnessPreset: AudioLoudnessPreset,
  onSelectLoudnessPreset: (AudioLoudnessPreset) -> Unit,
  showPlaybackEngineDialog: Boolean,
  onDismissPlaybackEngine: () -> Unit,
  playbackEngine: PlaybackEngine,
  onSelectPlaybackEngine: (PlaybackEngine) -> Unit,
  showCrossfadeBetaDialog: Boolean,
  onDismissCrossfadeBeta: () -> Unit,
  onEnableCrossfade: () -> Unit,
  showCellularLosslessWarning: Boolean,
  onDismissCellularLosslessWarning: () -> Unit,
  onConfirmCellularLossless: () -> Unit,
) {
  val colors = SonanceStageTokens.colors

  if (showLoudnessPresetDialog) {
    val presetLabels =
      mapOf(
        AudioLoudnessPreset.QUIET to stringResource(R.string.loudness_preset_quiet),
        AudioLoudnessPreset.NORMAL to stringResource(R.string.loudness_preset_normal),
        AudioLoudnessPreset.LOUD to stringResource(R.string.loudness_preset_loud),
        AudioLoudnessPreset.AGGRESSIVE to stringResource(R.string.loudness_preset_aggressive),
      )
    StageSettingsChoiceDialog(
      title = stringResource(R.string.audio_loudness_preset),
      values = AudioLoudnessPreset.entries,
      current = audioLoudnessPreset,
      valueText = { presetLabels[it].orEmpty() },
      onSelect = onSelectLoudnessPreset,
      onDismiss = onDismissLoudnessPreset,
    )
  }

  if (showPlaybackEngineDialog) {
    val engineOptions = listOf(PlaybackEngine.POTOKEN, PlaybackEngine.BRAVEPIPE, PlaybackEngine.AUTO)
    DefaultDialog(
      onDismiss = onDismissPlaybackEngine,
      title = {
        Text(
          text = stringResource(R.string.playback_engine),
          style = SonanceStageTokens.type.title.copy(fontSize = 18.sp),
          color = colors.inkPrimary,
        )
      },
      buttons = {
        StageActionButton(
          label = stringResource(R.string.cancel),
          onClick = onDismissPlaybackEngine,
          tone = StageButtonTone.Ghost,
        )
      },
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        engineOptions.forEach { engine ->
          val titleText =
            when (engine) {
              PlaybackEngine.POTOKEN -> stringResource(R.string.player_engine_extended)
              PlaybackEngine.BRAVEPIPE -> stringResource(R.string.player_engine_bravepipe)
              PlaybackEngine.AUTO -> stringResource(R.string.player_engine_auto)
            }
          val descText =
            when (engine) {
              PlaybackEngine.POTOKEN -> stringResource(R.string.player_engine_extended_desc)
              PlaybackEngine.BRAVEPIPE -> stringResource(R.string.player_engine_bravepipe_desc)
              PlaybackEngine.AUTO -> stringResource(R.string.player_engine_auto_desc)
            }
          StageSurfaceRow(
            onClick = { onSelectPlaybackEngine(engine) },
            selected = engine == playbackEngine,
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = titleText,
                style = SonanceStageTokens.type.labelStrong,
                color = if (engine == playbackEngine) colors.accent else colors.inkPrimary,
              )
              Text(
                text = descText,
                style = SonanceStageTokens.type.caption,
                color = colors.inkSecondary,
              )
            }
          }
        }
      }
    }
  }

  if (showCrossfadeBetaDialog) {
    DefaultDialog(
      onDismiss = onDismissCrossfadeBeta,
      title = {
        Text(
          text = stringResource(R.string.crossfade_beta_title),
          style = SonanceStageTokens.type.title.copy(fontSize = 18.sp),
          color = colors.inkPrimary,
        )
      },
      buttons = {
        StageActionButton(
          label = stringResource(R.string.cancel),
          onClick = onDismissCrossfadeBeta,
          tone = StageButtonTone.Ghost,
        )
        StageActionButton(
          label = stringResource(R.string.enable),
          onClick = onEnableCrossfade,
          tone = StageButtonTone.Primary,
        )
      },
    ) {
      Text(
        text = stringResource(R.string.crossfade_beta_message),
        style = SonanceStageTokens.type.body,
        color = colors.inkSecondary,
      )
    }
  }

  if (showCellularLosslessWarning) {
    DefaultDialog(
      onDismiss = onDismissCellularLosslessWarning,
      title = {
        Text(
          text = stringResource(R.string.cellular_lossless_warning_title),
          style = SonanceStageTokens.type.title.copy(fontSize = 18.sp),
          color = colors.inkPrimary,
        )
      },
      buttons = {
        StageActionButton(
          label = stringResource(R.string.cancel),
          onClick = onDismissCellularLosslessWarning,
          tone = StageButtonTone.Ghost,
        )
        StageActionButton(
          label = stringResource(R.string.cellular_lossless_warning_confirm),
          onClick = onConfirmCellularLossless,
          tone = StageButtonTone.Primary,
        )
      },
    ) {
      Text(
        text = stringResource(R.string.cellular_lossless_warning_desc),
        style = SonanceStageTokens.type.body,
        color = colors.inkSecondary,
      )
    }
  }
}

@Composable
private fun StreamingQualitySection(
  context: Context,
  navController: NavController,
  audioQualityWifi: AudioQuality,
  onAudioQualityWifiChange: (AudioQuality) -> Unit,
  audioQualityCellular: AudioQuality,
  onAudioQualityCellularChange: (AudioQuality) -> Unit,
  dataSaverEnabled: Boolean,
  onDataSaverEnabledChange: (Boolean) -> Unit,
  areExtensionsEnabled: Boolean,
  lockedWifiLossless: Boolean,
  lockedCellularLossless: Boolean,
  onShowCellularLosslessWarning: () -> Unit,
  playbackEngine: PlaybackEngine,
  onOpenPlaybackEngineDialog: () -> Unit,
  highlightMatch: String?,
) {
  val colors = SonanceStageTokens.colors
  val disabledWifiOptions =
    remember(lockedWifiLossless) {
      if (lockedWifiLossless) setOf(AudioQuality.LOSSLESS) else emptySet()
    }
  val disabledCellularOptions =
    remember(lockedCellularLossless) {
      if (lockedCellularLossless) setOf(AudioQuality.LOSSLESS) else emptySet()
    }
  val qualityOptions = remember {
    listOf(
      AudioQuality.LOSSLESS to "Lossless",
      AudioQuality.MEDIUM to "Standar",
      AudioQuality.LOW to "Low",
    )
  }

  StageSettingsGroup(title = stringResource(R.string.streaming_quality_section)) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .clip(SonanceStageTokens.shapes.row)
          .background(colors.sleeve)
          .border(1.dp, colors.border, SonanceStageTokens.shapes.row)
          .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      QualitySelectorBlock(
        iconRes = R.drawable.wifi_proxy,
        label = stringResource(R.string.streaming_quality_wifi),
        options = qualityOptions,
        selected = normalizeQuality(audioQualityWifi, lockedWifiLossless),
        disabledOptions = disabledWifiOptions,
        onSelect = {
          handleQualitySelection(
            context = context,
            selected = it,
            currentSelected = audioQualityWifi,
            isCellular = false,
            dataSaverEnabled = dataSaverEnabled,
            areExtensionsEnabled = areExtensionsEnabled,
            onConfirmCellularLossless = onShowCellularLosslessWarning,
            onUpdate = onAudioQualityWifiChange,
          )
        },
      )

      QualitySelectorBlock(
        iconRes = R.drawable.network_node,
        label = stringResource(R.string.streaming_quality_cellular),
        options = qualityOptions,
        selected = normalizeQuality(audioQualityCellular, lockedCellularLossless),
        disabledOptions = disabledCellularOptions,
        onSelect = {
          handleQualitySelection(
            context = context,
            selected = it,
            currentSelected = audioQualityCellular,
            isCellular = true,
            dataSaverEnabled = dataSaverEnabled,
            areExtensionsEnabled = areExtensionsEnabled,
            onConfirmCellularLossless = onShowCellularLosslessWarning,
            onUpdate = onAudioQualityCellularChange,
          )
        },
      )

      if (dataSaverEnabled) {
        QualityNoticeBanner(
          iconRes = R.drawable.offline,
          text = stringResource(R.string.data_saver_lossless_banner),
          onClick = { onDataSaverEnabledChange(false) },
        )
      } else if (!areExtensionsEnabled) {
        QualityNoticeBanner(
          iconRes = R.drawable.extension,
          text = stringResource(R.string.extension_disabled_lossless_banner),
          onClick = { navController.navigate("settings/extensions") },
        )
      }
    }

    StageSettingsToggleRow(
      iconRes = R.drawable.offline,
      title = stringResource(R.string.data_saver_mode),
      subtitle = stringResource(R.string.data_saver_mode_desc),
      checked = dataSaverEnabled,
      onCheckedChange = onDataSaverEnabledChange,
      selected = highlightMatch?.contains("data saver") == true,
    )
    StageSettingsNavRow(
      iconRes = R.drawable.tune,
      title = stringResource(R.string.playback_engine),
      valueBadge =
        when (playbackEngine) {
          PlaybackEngine.POTOKEN -> "InnerTube"
          PlaybackEngine.BRAVEPIPE -> "BravePipe"
          PlaybackEngine.AUTO -> stringResource(R.string.player_engine_auto_short)
        },
      onClick = onOpenPlaybackEngineDialog,
    )
  }
}

@Composable
private fun QualityNoticeBanner(
  iconRes: Int,
  text: String,
  onClick: () -> Unit,
) {
  StageSurfaceRow(
    onClick = onClick,
    shape = SonanceStageTokens.shapes.control,
  ) {
    val colors = SonanceStageTokens.colors
    Icon(
      painter = painterResource(iconRes),
      contentDescription = null,
      tint = colors.accent,
      modifier = Modifier.size(18.dp),
    )
    Spacer(Modifier.width(10.dp))
    Text(
      text = text,
      style = SonanceStageTokens.type.caption,
      color = colors.inkSecondary,
      modifier = Modifier.weight(1f),
    )
  }
}

@Composable
private fun SongTransitionsSection(
  crossfadeEnabled: Boolean,
  onToggleCrossfade: () -> Unit,
  crossfadeDuration: Float,
  onCrossfadeDurationChange: (Float) -> Unit,
  crossfadeGapless: Boolean,
  onCrossfadeGaplessChange: (Boolean) -> Unit,
  automixCrossfade: Boolean,
  onToggleAutomix: (Boolean) -> Unit,
  highlightMatch: String?,
) {
  StageSettingsGroup(title = stringResource(R.string.song_transitions)) {
    StageSettingsToggleRow(
      iconRes = R.drawable.linear_scale,
      title = stringResource(R.string.crossfade_between_songs),
      subtitle = stringResource(R.string.crossfade_between_songs_desc),
      checked = crossfadeEnabled,
      onCheckedChange = { onToggleCrossfade() },
      selected = highlightMatch?.contains("crossfade") == true,
    )

    if (crossfadeEnabled) {
      StageSettingsSliderRow(
        title = stringResource(R.string.crossfade_duration),
        valueText = stringResource(R.string.crossfade_duration_sec, crossfadeDuration.toInt()),
        value = crossfadeDuration,
        valueRange = 1f..15f,
        steps = 14,
        onValueChange = onCrossfadeDurationChange,
      )
      StageSettingsToggleRow(
        iconRes = R.drawable.album,
        title = stringResource(R.string.gapless_playback),
        subtitle = stringResource(R.string.gapless_playback_desc),
        checked = crossfadeGapless,
        onCheckedChange = onCrossfadeGaplessChange,
      )
    }

    StageSettingsToggleRow(
      iconRes = R.drawable.graphic_eq,
      title = stringResource(R.string.automix),
      subtitle = stringResource(R.string.automix_desc),
      checked = automixCrossfade,
      onCheckedChange = onToggleAutomix,
    )
  }
}

@Composable
private fun AudioProcessingSection(
  enableBitPerfectUsbDac: Boolean,
  onEnableBitPerfectUsbDacChange: (Boolean) -> Unit,
  audioNormalization: Boolean,
  onAudioNormalizationChange: (Boolean) -> Unit,
  audioLoudnessPreset: AudioLoudnessPreset,
  onOpenLoudnessPresetDialog: () -> Unit,
  skipSilence: Boolean,
  onSkipSilenceChange: (Boolean) -> Unit,
  highlightMatch: String?,
) {
  StageSettingsGroup(title = stringResource(R.string.audio_processing)) {
    StageSettingsToggleRow(
      iconRes = R.drawable.tune,
      title = stringResource(R.string.bit_perfect_dac),
      subtitle = stringResource(R.string.bit_perfect_dac_desc),
      checked = enableBitPerfectUsbDac,
      onCheckedChange = onEnableBitPerfectUsbDacChange,
      selected = highlightMatch?.contains("dac") == true,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.volume_up,
      title = stringResource(R.string.audio_normalization),
      subtitle = stringResource(R.string.audio_normalization_desc_ui),
      checked = audioNormalization,
      onCheckedChange = onAudioNormalizationChange,
      selected = highlightMatch?.contains("normal") == true,
    )
    if (audioNormalization) {
      StageSettingsNavRow(
        iconRes = R.drawable.tune,
        title = stringResource(R.string.loudness_level),
        valueBadge =
          when (audioLoudnessPreset) {
            AudioLoudnessPreset.QUIET -> stringResource(R.string.loudness_quiet)
            AudioLoudnessPreset.NORMAL -> stringResource(R.string.loudness_normal)
            AudioLoudnessPreset.LOUD -> stringResource(R.string.loudness_loud)
            AudioLoudnessPreset.AGGRESSIVE -> stringResource(R.string.loudness_aggressive)
          },
        onClick = onOpenLoudnessPresetDialog,
      )
    }
    StageSettingsToggleRow(
      iconRes = R.drawable.fast_forward,
      title = stringResource(R.string.skip_silence),
      subtitle = stringResource(R.string.skip_silence_desc_ui),
      checked = skipSilence,
      onCheckedChange = onSkipSilenceChange,
      selected = highlightMatch?.contains("silence") == true,
    )
  }
}

@Composable
private fun PreloadAndDownloadsSection(dataSaverEnabled: Boolean) {
  val (preloadNextSongEnabled, onPreloadNextSongEnabledChange) =
    rememberPreference(PreloadNextSongEnabledKey, defaultValue = true)
  val (preloadNextSongLimit, onPreloadNextSongLimitChange) =
    rememberPreference(PreloadNextSongLimitKey, defaultValue = 10)
  val (preloadLyricsEnabled, onPreloadLyricsEnabledChange) =
    rememberPreference(PreloadLyricsEnabledKey, defaultValue = true)
  val (downloadOnWifiOnly, onDownloadOnWifiOnlyChange) =
    rememberPreference(DownloadOnWifiOnlyKey, defaultValue = false)
  val (downloadWithMetadata, onDownloadWithMetadataChange) =
    rememberPreference(DownloadWithMetadataKey, defaultValue = true)
  val (autoDownloadOnLike, onAutoDownloadOnLikeChange) =
    rememberPreference(AutoDownloadOnLikeKey, defaultValue = false)

  val pausedHint = stringResource(R.string.data_saver_preload_paused)

  StageSettingsGroup(title = stringResource(R.string.preload_and_downloads)) {
    StageSettingsToggleRow(
      iconRes = R.drawable.skip_next,
      title = stringResource(R.string.preload_next_song),
      subtitle = if (dataSaverEnabled) pausedHint else stringResource(R.string.preload_next_song_desc_ui),
      checked = preloadNextSongEnabled && !dataSaverEnabled,
      enabled = !dataSaverEnabled,
      onCheckedChange = onPreloadNextSongEnabledChange,
    )
    if (preloadNextSongEnabled && !dataSaverEnabled) {
      StageSettingsSliderRow(
        title = stringResource(R.string.preload_limit),
        valueText = stringResource(R.string.preload_count_songs, preloadNextSongLimit),
        value = preloadNextSongLimit.toFloat(),
        valueRange = 1f..10f,
        steps = 9,
        onValueChange = { onPreloadNextSongLimitChange(it.roundToInt()) },
      )
      StageSettingsToggleRow(
        iconRes = R.drawable.lyrics,
        title = stringResource(R.string.preload_lyrics),
        subtitle = stringResource(R.string.preload_lyrics_desc_ui),
        checked = preloadLyricsEnabled,
        onCheckedChange = onPreloadLyricsEnabledChange,
      )
    }
    StageSettingsToggleRow(
      iconRes = R.drawable.download,
      title = stringResource(R.string.wifi_only_downloads),
      checked = downloadOnWifiOnly,
      onCheckedChange = onDownloadOnWifiOnlyChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.album,
      title = stringResource(R.string.download_with_metadata),
      subtitle = stringResource(R.string.download_with_metadata_desc),
      checked = downloadWithMetadata,
      onCheckedChange = onDownloadWithMetadataChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.favorite,
      title = stringResource(R.string.auto_download_liked_songs),
      subtitle = if (dataSaverEnabled) pausedHint else null,
      checked = autoDownloadOnLike && !dataSaverEnabled,
      enabled = !dataSaverEnabled,
      onCheckedChange = onAutoDownloadOnLikeChange,
    )
  }
}

@Composable
private fun PlayerBehaviorSection() {
  val (persistentQueue, onPersistentQueueChange) =
    rememberPreference(PersistentQueueKey, defaultValue = true)
  val (similarContentEnabled, onSimilarContentEnabledChange) =
    rememberPreference(SimilarContent, defaultValue = true)
  val (autoSkipNextOnError, onAutoSkipNextOnErrorChange) =
    rememberPreference(AutoSkipNextOnErrorKey, defaultValue = false)
  val (pauseOnMute, onPauseOnMuteChange) = rememberPreference(PauseOnMute, defaultValue = false)
  val (resumeOnBluetoothConnect, onResumeOnBluetoothConnectChange) =
    rememberPreference(ResumeOnBluetoothConnectKey, defaultValue = false)
  val (keepScreenOn, onKeepScreenOnChange) = rememberPreference(KeepScreenOn, defaultValue = false)
  val (showSeekButtons, onShowSeekButtonsChange) =
    rememberPreference(ShowSeekButtonsKey, defaultValue = false)
  val (stopMusicOnTaskClear, onStopMusicOnTaskClearChange) =
    rememberPreference(StopMusicOnTaskClearKey, defaultValue = false)

  StageSettingsGroup(title = stringResource(R.string.player_behavior)) {
    StageSettingsToggleRow(
      iconRes = R.drawable.queue_music,
      title = stringResource(R.string.persistent_queue),
      subtitle = stringResource(R.string.persistent_queue_desc),
      checked = persistentQueue,
      onCheckedChange = onPersistentQueueChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.similar,
      title = stringResource(R.string.play_similar_auto),
      subtitle = stringResource(R.string.play_similar_auto_desc),
      checked = similarContentEnabled,
      onCheckedChange = onSimilarContentEnabledChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.skip_next,
      title = stringResource(R.string.auto_skip_next_on_error),
      subtitle = stringResource(R.string.skip_on_error_desc_ui),
      checked = autoSkipNextOnError,
      onCheckedChange = onAutoSkipNextOnErrorChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.volume_off_pause,
      title = stringResource(R.string.pause_on_mute_title),
      subtitle = stringResource(R.string.pause_on_mute_desc_ui),
      checked = pauseOnMute,
      onCheckedChange = onPauseOnMuteChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.bluetooth,
      title = stringResource(R.string.play_on_bluetooth),
      checked = resumeOnBluetoothConnect,
      onCheckedChange = onResumeOnBluetoothConnectChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.screenshot,
      title = stringResource(R.string.keep_screen_on_title),
      subtitle = stringResource(R.string.keep_screen_on_desc_ui),
      checked = keepScreenOn,
      onCheckedChange = onKeepScreenOnChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.fast_forward,
      title = stringResource(R.string.seek_buttons_10s),
      subtitle = stringResource(R.string.seek_buttons_10s_desc),
      checked = showSeekButtons,
      onCheckedChange = onShowSeekButtonsChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.clear_all,
      title = stringResource(R.string.stop_music_on_task_clear),
      subtitle = stringResource(R.string.stop_music_on_task_clear_desc),
      checked = stopMusicOnTaskClear,
      onCheckedChange = onStopMusicOnTaskClearChange,
    )
  }
}

@Composable
private fun QualitySelectorBlock(
  iconRes: Int,
  label: String,
  options: List<Pair<AudioQuality, String>>,
  selected: AudioQuality,
  disabledOptions: Set<AudioQuality> = emptySet(),
  onSelect: (AudioQuality) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier =
          Modifier.size(28.dp)
            .clip(SonanceStageTokens.shapes.tag)
            .background(colors.tray)
            .border(1.dp, colors.border, SonanceStageTokens.shapes.tag),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          painter = painterResource(iconRes),
          contentDescription = null,
          tint = colors.accent,
          modifier = Modifier.size(16.dp),
        )
      }
      Text(
        text = label,
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
      )
    }
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .clip(SonanceStageTokens.shapes.control)
          .background(colors.tray)
          .border(1.dp, colors.border, SonanceStageTokens.shapes.control)
          .padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      options.forEach { (item, optionLabel) ->
        val isSelected = item == selected
        val isDisabled = item in disabledOptions
        val interactionSource = remember(item) { MutableInteractionSource() }
        Box(
          modifier =
            Modifier.weight(1f)
              .clip(SonanceStageTokens.shapes.tag)
              .background(
                when {
                  isSelected -> colors.accent
                  isDisabled -> colors.disabledSurface
                  else -> Color.Transparent
                }
              )
              .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = { onSelect(item) },
              )
              .padding(horizontal = 8.dp, vertical = 9.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = optionLabel,
            style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.Bold),
            color =
              when {
                isSelected -> colors.onAccent
                isDisabled -> colors.disabledInk
                else -> colors.inkSecondary
              },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}
