package echo.music.iad1tya.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceColors
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AudioNormalizationKey
import echo.music.iad1tya.constants.VarispeedKey
import echo.music.iad1tya.constants.AudioOffload
import echo.music.iad1tya.constants.AudioQuality
import echo.music.iad1tya.constants.AudioQualityKey
import echo.music.iad1tya.constants.AutoDownloadOnLikeKey
import echo.music.iad1tya.constants.AutoLoadMoreKey
import echo.music.iad1tya.constants.AutoSkipNextOnErrorKey
import echo.music.iad1tya.constants.AutomixCrossfadeKey
import echo.music.iad1tya.constants.AutomixDebugOverlayKey
import echo.music.iad1tya.constants.CrossfadeDurationKey
import echo.music.iad1tya.constants.CrossfadeEnabledKey
import echo.music.iad1tya.constants.CrossfadeGaplessKey
import echo.music.iad1tya.constants.DisableLoadMoreWhenRepeatAllKey
import echo.music.iad1tya.constants.DownloadOnWifiOnlyKey
import echo.music.iad1tya.constants.DownloadWithMetadataKey
import echo.music.iad1tya.constants.EnableBitPerfectUsbDacKey
import echo.music.iad1tya.constants.EnableExportAsMp3Key
import echo.music.iad1tya.constants.EnableGoogleCastKey
import echo.music.iad1tya.constants.UsbDacVolumeModeKey
import echo.music.iad1tya.constants.HistoryDuration
import echo.music.iad1tya.constants.KeepScreenOn
import echo.music.iad1tya.constants.PauseOnMute
import echo.music.iad1tya.constants.PersistentQueueKey
import echo.music.iad1tya.constants.PersistentShuffleAcrossQueuesKey
import echo.music.iad1tya.constants.PreloadLyricsEnabledKey
import echo.music.iad1tya.constants.PreloadNextSongEnabledKey
import echo.music.iad1tya.constants.PreloadNextSongLimitKey
import echo.music.iad1tya.constants.PreventDuplicateTracksInQueueKey
import echo.music.iad1tya.constants.RememberShuffleAndRepeatKey
import echo.music.iad1tya.constants.ResumeOnBluetoothConnectKey
import echo.music.iad1tya.constants.AutoplayOnAutomotiveConnectKey
import echo.music.iad1tya.constants.SeekExtraSeconds
import echo.music.iad1tya.constants.ShufflePlaylistFirstKey
import echo.music.iad1tya.constants.SimilarContent
import echo.music.iad1tya.constants.SkipSilenceInstantKey
import echo.music.iad1tya.constants.SkipSilenceKey
import echo.music.iad1tya.constants.StopMusicOnTaskClearKey
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.component.EnumDialog
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.Material3SettingsGroup
import echo.music.iad1tya.ui.component.Material3SettingsItem
import echo.music.iad1tya.ui.component.SonanceCard
import echo.music.iad1tya.ui.component.SonanceDivider
import echo.music.iad1tya.ui.component.SonanceNavRow
import echo.music.iad1tya.ui.component.SonanceSectionHeader
import echo.music.iad1tya.ui.component.SonanceSegmentedControl
import echo.music.iad1tya.ui.component.SonanceSliderTile
import echo.music.iad1tya.ui.component.SonanceToggleRow
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSettings(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  highlightKey: String? = null
) {
  val scrollState = androidx.compose.foundation.rememberScrollState()
  val palette = LocalSonancePalette.current

  val (audioQuality, onAudioQualityChange) =
    rememberEnumPreference(AudioQualityKey, defaultValue = AudioQuality.OPUS)
  val (audioQualityWifi, onAudioQualityWifiChange) =
    rememberEnumPreference(
      echo.music.iad1tya.constants.AudioQualityWifiKey,
      defaultValue = AudioQuality.LOSSLESS
    )
  val (audioQualityCellular, onAudioQualityCellularChange) =
    rememberEnumPreference(
      echo.music.iad1tya.constants.AudioQualityCellularKey,
      defaultValue = AudioQuality.MEDIUM
    )

  val (crossfadeEnabled, onCrossfadeEnabledChange) =
    rememberPreference(CrossfadeEnabledKey, defaultValue = false)
  val (crossfadeDuration, onCrossfadeDurationChange) =
    rememberPreference(CrossfadeDurationKey, defaultValue = 5f)
  val (automixCrossfade, onAutomixCrossfadeChange) =
    rememberPreference(AutomixCrossfadeKey, defaultValue = false)
  val (automixDebugOverlay, onAutomixDebugOverlayChange) =
    rememberPreference(AutomixDebugOverlayKey, defaultValue = false)
  val (crossfadeGapless, onCrossfadeGaplessChange) =
    rememberPreference(CrossfadeGaplessKey, defaultValue = true)
  val (persistentQueue, onPersistentQueueChange) =
    rememberPreference(PersistentQueueKey, defaultValue = true)
  val (skipSilence, onSkipSilenceChange) = rememberPreference(SkipSilenceKey, defaultValue = false)
  val (skipSilenceInstant, onSkipSilenceInstantChange) =
    rememberPreference(SkipSilenceInstantKey, defaultValue = false)
  val (varispeed, onVarispeedChange) = rememberPreference(VarispeedKey, defaultValue = false)
  val (audioNormalization, onAudioNormalizationChange) =
    rememberPreference(AudioNormalizationKey, defaultValue = true)
  val (audioLoudnessPreset, onAudioLoudnessPresetChange) =
    rememberEnumPreference(
      echo.music.iad1tya.constants.AudioLoudnessPresetKey,
      defaultValue = echo.music.iad1tya.constants.AudioLoudnessPreset.NORMAL
    )
  var showLoudnessPresetDialog by remember { mutableStateOf(false) }

  val (spatialAudio, onSpatialAudioChange) =
    rememberPreference(echo.music.iad1tya.constants.SpatialAudioKey, defaultValue = false)

  val (audioOffload, onAudioOffloadChange) =
    rememberPreference(key = AudioOffload, defaultValue = false)

  val (enableBitPerfectUsbDac, onEnableBitPerfectUsbDacChange) =
    rememberPreference(key = EnableBitPerfectUsbDacKey, defaultValue = false)

  val (usbDacVolumeMode, onUsbDacVolumeModeChange) =
    rememberPreference(key = UsbDacVolumeModeKey, defaultValue = "PURE_BIT_PERFECT")

  val (preloadNextSongEnabled, onPreloadNextSongEnabledChange) =
    rememberPreference(key = PreloadNextSongEnabledKey, defaultValue = true)

  val (preloadNextSongLimit, onPreloadNextSongLimitChange) =
    rememberPreference(key = PreloadNextSongLimitKey, defaultValue = 10)

  val (preloadLyricsEnabled, onPreloadLyricsEnabledChange) =
    rememberPreference(key = PreloadLyricsEnabledKey, defaultValue = true)

  val (dataSaverEnabled, onDataSaverEnabledChange) =
    rememberPreference(key = echo.music.iad1tya.constants.DataSaverEnabledKey, defaultValue = false)

  val (enableExportAsMp3, onEnableExportAsMp3Change) =
    rememberPreference(key = EnableExportAsMp3Key, defaultValue = false)

  val context = androidx.compose.ui.platform.LocalContext.current

  val (enableGoogleCast, onEnableGoogleCastChange) =
    rememberPreference(key = EnableGoogleCastKey, defaultValue = true)

  val (showSeekButtons, onShowSeekButtonsChange) =
    rememberPreference(echo.music.iad1tya.constants.ShowSeekButtonsKey, defaultValue = false)

  val (seekExtraSeconds, onSeekExtraSeconds) =
    rememberPreference(SeekExtraSeconds, defaultValue = false)

  val (autoLoadMore, onAutoLoadMoreChange) =
    rememberPreference(AutoLoadMoreKey, defaultValue = true)
  val (disableLoadMoreWhenRepeatAll, onDisableLoadMoreWhenRepeatAllChange) =
    rememberPreference(DisableLoadMoreWhenRepeatAllKey, defaultValue = false)
  val (autoDownloadOnLike, onAutoDownloadOnLikeChange) =
    rememberPreference(AutoDownloadOnLikeKey, defaultValue = false)
  val (downloadOnWifiOnly, onDownloadOnWifiOnlyChange) =
    rememberPreference(DownloadOnWifiOnlyKey, defaultValue = false)
  val (downloadWithMetadata, onDownloadWithMetadataChange) =
    rememberPreference(DownloadWithMetadataKey, defaultValue = true)
  val (similarContentEnabled, similarContentEnabledChange) =
    rememberPreference(key = SimilarContent, defaultValue = true)
  val (autoSkipNextOnError, onAutoSkipNextOnErrorChange) =
    rememberPreference(AutoSkipNextOnErrorKey, defaultValue = false)
  val (persistentShuffleAcrossQueues, onPersistentShuffleAcrossQueuesChange) =
    rememberPreference(PersistentShuffleAcrossQueuesKey, defaultValue = false)
  val (rememberShuffleAndRepeat, onRememberShuffleAndRepeatChange) =
    rememberPreference(RememberShuffleAndRepeatKey, defaultValue = true)
  val (shufflePlaylistFirst, onShufflePlaylistFirstChange) =
    rememberPreference(ShufflePlaylistFirstKey, defaultValue = false)
  val (preventDuplicateTracksInQueue, onPreventDuplicateTracksInQueueChange) =
    rememberPreference(PreventDuplicateTracksInQueueKey, defaultValue = false)
  val (stopMusicOnTaskClear, onStopMusicOnTaskClearChange) =
    rememberPreference(StopMusicOnTaskClearKey, defaultValue = true)
  val (pauseOnMute, onPauseOnMuteChange) = rememberPreference(PauseOnMute, defaultValue = false)
  val (resumeOnBluetoothConnect, onResumeOnBluetoothConnectChange) =
    rememberPreference(ResumeOnBluetoothConnectKey, defaultValue = false)
  val (autoplayOnAutomotiveConnect, onAutoplayOnAutomotiveConnectChange) =
    rememberPreference(AutoplayOnAutomotiveConnectKey, defaultValue = false)
  val (keepScreenOn, onKeepScreenOnChange) = rememberPreference(KeepScreenOn, defaultValue = false)
  val (historyDuration, onHistoryDurationChange) =
    rememberPreference(HistoryDuration, defaultValue = 1f)

  var showAudioQualityWifiDialog by remember { mutableStateOf(false) }
  var showAudioQualityCellularDialog by remember { mutableStateOf(false) }
  var showPlaybackEngineDialog by remember { mutableStateOf(false) }

  val (playbackEngine, onPlaybackEngineChange) =
    rememberEnumPreference(
      echo.music.iad1tya.constants.PlaybackEngineKey,
      defaultValue = echo.music.iad1tya.constants.PlaybackEngine.AUTO
    )

  if (showAudioQualityWifiDialog) {
    EnumDialog(
      onDismiss = { showAudioQualityWifiDialog = false },
      onSelect = {
        onAudioQualityWifiChange(it)
        showAudioQualityWifiDialog = false
      },
      title = stringResource(R.string.audio_quality_wifi),
      current = audioQualityWifi,
      values = listOf(
        AudioQuality.LOSSLESS,
        AudioQuality.HIGH,
        AudioQuality.MEDIUM,
        AudioQuality.LOW,
      ),
      valueText = { it.label },
      valueDescription = { "${it.detail} (${it.hourly})" }
    )
  }

  if (showAudioQualityCellularDialog) {
    EnumDialog(
      onDismiss = { showAudioQualityCellularDialog = false },
      onSelect = {
        onAudioQualityCellularChange(it)
        showAudioQualityCellularDialog = false
      },
      title = stringResource(R.string.audio_quality_cellular),
      current = audioQualityCellular,
      values = listOf(
        AudioQuality.MEDIUM,
        AudioQuality.LOW,
        AudioQuality.HIGH,
        AudioQuality.LOSSLESS,
      ),
      valueText = { it.label },
      valueDescription = { "${it.detail} (${it.hourly})" }
    )
  }

  if (showLoudnessPresetDialog) {
    EnumDialog(
      onDismiss = { showLoudnessPresetDialog = false },
      onSelect = {
        onAudioLoudnessPresetChange(it)
        showLoudnessPresetDialog = false
      },
      title = stringResource(R.string.audio_loudness_preset),
      current = audioLoudnessPreset,
      values =
        listOf(
          echo.music.iad1tya.constants.AudioLoudnessPreset.QUIET,
          echo.music.iad1tya.constants.AudioLoudnessPreset.NORMAL,
          echo.music.iad1tya.constants.AudioLoudnessPreset.LOUD,
          echo.music.iad1tya.constants.AudioLoudnessPreset.AGGRESSIVE
        ),
      valueText = {
        when (it) {
          echo.music.iad1tya.constants.AudioLoudnessPreset.QUIET ->
            stringResource(R.string.loudness_preset_quiet)
          echo.music.iad1tya.constants.AudioLoudnessPreset.NORMAL ->
            stringResource(R.string.loudness_preset_normal)
          echo.music.iad1tya.constants.AudioLoudnessPreset.LOUD ->
            stringResource(R.string.loudness_preset_loud)
          echo.music.iad1tya.constants.AudioLoudnessPreset.AGGRESSIVE ->
            stringResource(R.string.loudness_preset_aggressive)
        }
      }
    )
  }

  if (showPlaybackEngineDialog) {
    EnumDialog(
      onDismiss = { showPlaybackEngineDialog = false },
      onSelect = {
        onPlaybackEngineChange(it)
        echo.music.iad1tya.utils.YTPlayerUtils.playbackEngine = it
        showPlaybackEngineDialog = false
      },
      title = "Playback Engine",
      current = playbackEngine,
      values =
        listOf(
          echo.music.iad1tya.constants.PlaybackEngine.POTOKEN,
          echo.music.iad1tya.constants.PlaybackEngine.BRAVEPIPE,
          echo.music.iad1tya.constants.PlaybackEngine.AUTO
        ),
      valueText = {
        when (it) {
          echo.music.iad1tya.constants.PlaybackEngine.POTOKEN -> "eXtended InnerTube"
          echo.music.iad1tya.constants.PlaybackEngine.BRAVEPIPE -> "BravePipe (NewPipe)"
          echo.music.iad1tya.constants.PlaybackEngine.AUTO -> "Auto (Try Both)"
        }
      },
      valueDescription = {
        when (it) {
          echo.music.iad1tya.constants.PlaybackEngine.POTOKEN ->
            "Uses WebView PoToken + CipherDeobfuscator. Most reliable and future-proof."
          echo.music.iad1tya.constants.PlaybackEngine.BRAVEPIPE ->
            "Uses NewPipe extractor for stream resolution. Lightweight but may break with YouTube updates."
          echo.music.iad1tya.constants.PlaybackEngine.AUTO ->
            "Tries PoToken first, falls back to BravePipe if it fails."
        }
      }
    )
  }

  Column(
    Modifier.windowInsetsPadding(
        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal)
      )
      .verticalScroll(scrollState)
      .padding(horizontal = 16.dp)
  ) {
    var showCrossfadeBetaDialog by remember { mutableStateOf(false) }

    if (showCrossfadeBetaDialog) {
      DefaultDialog(
        onDismiss = { showCrossfadeBetaDialog = false },
        title = { Text(stringResource(R.string.crossfade_beta_title)) },
        buttons = {
          TextButton(onClick = { showCrossfadeBetaDialog = false }) {
            Text(stringResource(R.string.cancel))
          }
          TextButton(
            onClick = {
              showCrossfadeBetaDialog = false
              onCrossfadeEnabledChange(true)
            }
          ) {
            Text(stringResource(R.string.enable))
          }
        }
      ) {
        Text(stringResource(R.string.crossfade_beta_message))
      }
    }

    Spacer(
      Modifier.windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top))
    )

    Spacer(modifier = Modifier.height(16.dp))

    // 1. TRANSMISI & RESOLUSI
    SonanceSectionHeader(title = "Kualitas Transmisi")
    SonanceCard {
      Column(modifier = Modifier.padding(16.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(palette.surface),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                painter = painterResource(R.drawable.wifi_proxy),
                contentDescription = null,
                tint = palette.textLow,
                modifier = Modifier.size(18.dp)
              )
            }
            Spacer(Modifier.width(12.dp))
            Text(
              text = "Jaringan Wi-Fi",
              style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp
              ),
              color = palette.textHigh
            )
          }
        }
        Spacer(Modifier.height(10.dp))
        SonanceSegmentedControl(
          options = listOf(
            AudioQuality.LOSSLESS to "Lossless",
            AudioQuality.HIGH to "256k",
            AudioQuality.MEDIUM to "160k",
            AudioQuality.LOW to "64k"
          ),
          selected = audioQualityWifi,
          onSelect = onAudioQualityWifiChange
        )

        Spacer(Modifier.height(18.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(palette.surface),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                painter = painterResource(R.drawable.network_node),
                contentDescription = null,
                tint = palette.textLow,
                modifier = Modifier.size(18.dp)
              )
            }
            Spacer(Modifier.width(12.dp))
            Text(
              text = "Data Seluler",
              style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp
              ),
              color = palette.textHigh
            )
          }
        }
        Spacer(Modifier.height(10.dp))
        SonanceSegmentedControl(
          options = listOf(
            AudioQuality.LOSSLESS to "Lossless",
            AudioQuality.HIGH to "256k",
            AudioQuality.MEDIUM to "160k",
            AudioQuality.LOW to "64k"
          ),
          selected = audioQualityCellular,
          onSelect = onAudioQualityCellularChange
        )
      }

      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.offline),
        title = "Mode Penghemat Data",
        subtitle = "Batasi konsumsi kuota & nonaktifkan pramuat latar",
        checked = dataSaverEnabled,
        onCheckedChange = onDataSaverEnabledChange
      )

      SonanceDivider()
      SonanceNavRow(
        icon = painterResource(R.drawable.tune),
        title = "Mesin Pemutar",
        value = when (playbackEngine) {
          echo.music.iad1tya.constants.PlaybackEngine.POTOKEN -> "InnerTube"
          echo.music.iad1tya.constants.PlaybackEngine.BRAVEPIPE -> "BravePipe"
          echo.music.iad1tya.constants.PlaybackEngine.AUTO -> "Otomatis"
        },
        onClick = { showPlaybackEngineDialog = true }
      )
    }

    // 2. TIMING & TRANSISI
    SonanceSectionHeader(title = "Transisi & Timing")
    SonanceCard {
      SonanceToggleRow(
        icon = painterResource(R.drawable.linear_scale),
        title = "Crossfade Antar Lagu",
        subtitle = "Peralihan volume halus saat lagu berganti",
        checked = crossfadeEnabled,
        onCheckedChange = {
          if (!crossfadeEnabled) {
            showCrossfadeBetaDialog = true
          } else {
            onCrossfadeEnabledChange(false)
            onAutomixCrossfadeChange(false)
          }
        }
      )

      if (crossfadeEnabled) {
        SonanceDivider()
        SonanceSliderTile(
          icon = painterResource(R.drawable.timer),
          title = "Durasi Crossfade",
          valueText = "${crossfadeDuration.toInt()} detik",
          value = crossfadeDuration,
          valueRange = 1f..15f,
          steps = 14,
          onValueChange = onCrossfadeDurationChange
        )

        SonanceDivider()
        SonanceToggleRow(
          icon = painterResource(R.drawable.album),
          title = "Gapless Playback",
          subtitle = "Pertahankan kesinambungan album tanpa hening",
          checked = crossfadeGapless,
          onCheckedChange = onCrossfadeGaplessChange
        )
      }

      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.graphic_eq),
        title = "Automix Cerdas",
        subtitle = "Penyelarasan beat dan transisi otomatis berbasis tempo",
        checked = automixCrossfade,
        onCheckedChange = {
          onAutomixCrossfadeChange(it)
          onCrossfadeEnabledChange(it)
        }
      )
    }

    // 3. PEMROSESAN SUARA (DSP)
    SonanceSectionHeader(title = "Pemrosesan Audio")
    SonanceCard {
      SonanceToggleRow(
        icon = painterResource(R.drawable.volume_up),
        title = "Output Bit-Perfect USB-DAC",
        subtitle = "Akses langsung driver UAC1/UAC2 tanpa mixer OS",
        checked = enableBitPerfectUsbDac,
        onCheckedChange = onEnableBitPerfectUsbDacChange
      )

      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.volume_up),
        title = "Normalisasi Volume",
        subtitle = "Samakan tingkat kekerasan seluruh daftar putar",
        checked = audioNormalization,
        onCheckedChange = onAudioNormalizationChange
      )

      if (audioNormalization) {
        SonanceDivider()
        SonanceNavRow(
          icon = painterResource(R.drawable.volume_up),
          title = "Preset Kenyaringan",
          value = when (audioLoudnessPreset) {
            echo.music.iad1tya.constants.AudioLoudnessPreset.QUIET -> "Tenang"
            echo.music.iad1tya.constants.AudioLoudnessPreset.NORMAL -> "Standar"
            echo.music.iad1tya.constants.AudioLoudnessPreset.LOUD -> "Keras"
            echo.music.iad1tya.constants.AudioLoudnessPreset.AGGRESSIVE -> "Maksimal"
          },
          onClick = { showLoudnessPresetDialog = true }
        )
      }

      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.fast_forward),
        title = "Lewati Bagian Hening",
        subtitle = "Deteksi dan lewati bagian lagu yang sunyi",
        checked = skipSilence,
        onCheckedChange = onSkipSilenceChange
      )

      SonanceDivider()
      SonanceNavRow(
        icon = painterResource(R.drawable.echoequlizer),
        title = "Sonance Equalizer",
        subtitle = "Penyetelan kurva parametrik & soundstage",
        onClick = { navController.navigate("settings/equalizer") }
      )
    }

    // 4. BUFFER & CACHE
    SonanceSectionHeader(title = "Buffer & Unduhan")
    SonanceCard {
      SonanceToggleRow(
        icon = painterResource(R.drawable.skip_next),
        title = "Pramuat Lagu Berikutnya",
        subtitle = "Muat audio ke memori lebih awal untuk kelancaran pemutaran",
        checked = preloadNextSongEnabled,
        onCheckedChange = onPreloadNextSongEnabledChange
      )

      if (preloadNextSongEnabled) {
        SonanceDivider()
        SonanceSliderTile(
          icon = painterResource(R.drawable.library_music),
          title = "Batas Pramuat",
          valueText = "$preloadNextSongLimit lagu",
          value = preloadNextSongLimit.toFloat(),
          valueRange = 1f..10f,
          steps = 9,
          onValueChange = { onPreloadNextSongLimitChange(it.roundToInt()) }
        )

        SonanceDivider()
        SonanceToggleRow(
          icon = painterResource(R.drawable.queue_music),
          title = "Pramuat Lirik",
          subtitle = "Sertakan lirik tersinkronisasi dalam cache",
          checked = preloadLyricsEnabled,
          onCheckedChange = onPreloadLyricsEnabledChange
        )
      }

      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.download),
        title = "Unduh Hanya di Wi-Fi",
        checked = downloadOnWifiOnly,
        onCheckedChange = onDownloadOnWifiOnlyChange
      )

      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.download),
        title = "Sertakan Metadata Saat Mengunduh",
        subtitle = "Sertakan sampul album dan tag ID3 lengkap",
        checked = downloadWithMetadata,
        onCheckedChange = onDownloadWithMetadataChange
      )
    }

    // 5. PERILAKU PEMUTAR
    SonanceSectionHeader(title = "Perilaku Pemutar")
    SonanceCard {
      SonanceToggleRow(
        icon = painterResource(R.drawable.queue_music),
        title = "Ingat Posisi Antrean",
        subtitle = "Lanjutkan riwayat lagu saat aplikasi dibuka kembali",
        checked = persistentQueue,
        onCheckedChange = onPersistentQueueChange
      )

      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.skip_next),
        title = "Lompat Otomatis Saat Terjadi Error",
        subtitle = "Langsung putar lagu berikutnya jika lagu saat ini gagal dimuat",
        checked = autoSkipNextOnError,
        onCheckedChange = onAutoSkipNextOnErrorChange
      )

      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.volume_off_pause),
        title = "Jeda Saat Audio Bisu",
        subtitle = "Hentikan pemutaran otomatis jika volume perangkat 0",
        checked = pauseOnMute,
        onCheckedChange = onPauseOnMuteChange
      )

      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.bluetooth),
        title = "Lanjutkan Saat Bluetooth Terhubung",
        checked = resumeOnBluetoothConnect,
        onCheckedChange = onResumeOnBluetoothConnectChange
      )

      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.screenshot),
        title = "Pertahankan Layar Tetap Aktif",
        subtitle = "Cegah layar mati saat pemutar lagu sedang dibuka penuh",
        checked = keepScreenOn,
        onCheckedChange = onKeepScreenOnChange
      )

      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.fast_forward),
        title = "Tombol Lompat 10 Detik",
        subtitle = "Sediakan tombol navigasi cepat di antarmuka pemutar",
        checked = showSeekButtons,
        onCheckedChange = onShowSeekButtonsChange
      )

      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.download),
        title = "Unduh Otomatis Lagu yang Disukai",
        checked = autoDownloadOnLike,
        onCheckedChange = onAutoDownloadOnLikeChange
      )

      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.similar),
        title = "Rekomendasi Serupa Otomatis",
        subtitle = "Muat lagu sejenis secara berlanjut saat antrean habis",
        checked = similarContentEnabled,
        onCheckedChange = similarContentEnabledChange
      )
    }
    Spacer(modifier = Modifier.height(16.dp))

    Spacer(
      Modifier.windowInsetsPadding(
        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom)
      )
    )
  }

  TopAppBar(
    title = { Text(stringResource(R.string.player_and_audio)) },
    navigationIcon = {
      IconButton(onClick = navController::navigateUp, onLongClick = navController::backToMain) {
        Icon(painterResource(R.drawable.arrow_back), contentDescription = null)
      }
    }
  )
}
