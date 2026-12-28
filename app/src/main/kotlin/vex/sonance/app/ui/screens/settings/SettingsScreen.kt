package vex.sonance.app.ui.screens.settings

import android.content.Context
import android.net.ConnectivityManager
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import java.util.Locale
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.AudioQuality
import vex.sonance.app.constants.AudioQualityCellularKey
import vex.sonance.app.constants.AudioQualityKey
import vex.sonance.app.constants.AudioQualityWifiKey
import vex.sonance.app.constants.DataSaverEnabledKey
import vex.sonance.app.constants.EnableBitPerfectUsbDacKey
import vex.sonance.app.constants.PreferExtensionAudioKey
import vex.sonance.app.constants.SonanceThemeKey
import vex.sonance.app.db.entities.FormatEntity
import vex.sonance.app.extensions.ExtensionManager
import vex.sonance.app.playback.AudioQualityClassifier
import vex.sonance.app.playback.AudioQualityInfo
import vex.sonance.app.playback.QualityTier
import vex.sonance.app.ui.buddy.CatHouseSettingsCard
import vex.sonance.app.ui.buddy.LocalOpenKamarKucing
import vex.sonance.app.ui.buddy.LocalOpenKamarKucingHouse
import vex.sonance.app.ui.component.MusicAccountCardsRow
import vex.sonance.app.ui.component.SonanceCard
import vex.sonance.app.ui.component.SonanceDivider
import vex.sonance.app.ui.component.SonanceNavRow
import vex.sonance.app.ui.component.SonanceSectionHeader
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageInputField
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.screens.Screens
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.SonanceThemeId
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.utils.IconUtils
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.BackupRestoreViewModel

private data class AudioOutputSummary(
  val title: String,
  val detail: String,
  val badge: String,
  val isHighlighted: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  highlightKey: String? = null,
  backupRestoreViewModel: BackupRestoreViewModel = hiltViewModel(),
) {
  val colors = SonanceStageTokens.colors
  val context = LocalContext.current
  val listState = rememberLazyListState()
  val reducedMotion = rememberStageReducedMotion()
  var searchQuery by rememberSaveable { mutableStateOf("") }
  val searchLower = searchQuery.trim().lowercase()

  val (audioQuality) = rememberEnumPreference(AudioQualityKey, defaultValue = AudioQuality.AUTO)
  val (audioQualityWifi) =
    rememberEnumPreference(AudioQualityWifiKey, defaultValue = AudioQuality.LOSSLESS)
  val (audioQualityCellular) =
    rememberEnumPreference(AudioQualityCellularKey, defaultValue = AudioQuality.MEDIUM)
  val isMetered =
    remember(context) {
      runCatching {
          (context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager)
            ?.isActiveNetworkMetered
        }
        .getOrNull() ?: false
    }
  val (preferExtensionAudio) = rememberPreference(PreferExtensionAudioKey, defaultValue = true)
  val (dataSaverEnabled) = rememberPreference(DataSaverEnabledKey, defaultValue = false)
  val (bitPerfectDac) = rememberPreference(EnableBitPerfectUsbDacKey, defaultValue = false)
  val sonanceThemeStr by rememberPreference(SonanceThemeKey, SonanceThemeId.OBSIDIAN.name)

  val activeThemeId = remember(sonanceThemeStr) { SonanceThemeId.fromString(sonanceThemeStr) }
  val activeIcon = remember(activeThemeId) { IconUtils.iconForTheme(activeThemeId) }

  var hasEnabledAddons by remember { mutableStateOf(true) }
  val extensionManager = remember { ExtensionManager(context) }
  LaunchedEffect(preferExtensionAudio) {
    hasEnabledAddons = extensionManager.hasEnabledAddons()
  }

  val playerConnection = LocalPlayerConnection.current
  val database = LocalDatabase.current
  val activeMediaMetadata by
    playerConnection?.mediaMetadata?.collectAsState() ?: remember { mutableStateOf(null) }
  val currentLiveFormat by
    playerConnection?.currentLiveAudioFormat?.collectAsState() ?: remember { mutableStateOf(null) }
  val isAddonStream by
    playerConnection?.isCurrentStreamFromExtension?.collectAsState()
      ?: remember { mutableStateOf(false) }
  var currentFormatEntity by remember { mutableStateOf<FormatEntity?>(null) }
  LaunchedEffect(activeMediaMetadata?.id) {
    currentFormatEntity = null
    val activeId = activeMediaMetadata?.id
    if (!activeId.isNullOrBlank()) {
      database.format(activeId).collect { currentFormatEntity = it }
    }
  }
  val liveQualityInfo =
    remember(activeMediaMetadata?.id, currentLiveFormat, currentFormatEntity, isAddonStream) {
      val hasActiveTrack = activeMediaMetadata != null
      if (hasActiveTrack && (currentLiveFormat != null || currentFormatEntity != null)) {
        AudioQualityClassifier.classify(
          liveFormat = currentLiveFormat,
          formatEntity = currentFormatEntity,
          isAddonSource = isAddonStream,
        )
      } else {
        null
      }
    }

  val audioSummary =
    resolveAudioOutputSummary(
      audioQuality = audioQuality,
      audioQualityWifi = audioQualityWifi,
      audioQualityCellular = audioQualityCellular,
      isMetered = isMetered,
      areExtensionsEnabled = preferExtensionAudio && hasEnabledAddons,
      dataSaverEnabled = dataSaverEnabled,
      bitPerfectDac = bitPerfectDac,
      liveQualityInfo = liveQualityInfo,
    )

  val allSettings = getAllSearchableSettings()
  val matchedSettings =
    remember(searchLower, allSettings) {
      if (searchLower.isEmpty()) emptyList()
      else
        allSettings.filter {
          it.title.lowercase().contains(searchLower) ||
            it.description?.lowercase()?.contains(searchLower) == true
        }
    }

  val canGoBack =
    navController.previousBackStackEntry != null &&
      navController.previousBackStackEntry?.destination?.route !in
        Screens.MainScreens.map { it.route }

  Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

    Column(modifier = Modifier.fillMaxSize()) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier =
          Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .windowInsetsPadding(
              LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal)
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.weight(1f),
        ) {
          if (canGoBack) {
            StageKeyButton(
              contentDescription = stringResource(R.string.cd_back),
              onClick = { navController.navigateUp() },
              size = 42.dp,
              shape = CircleShape,
            ) {
              Icon(
                painter = painterResource(R.drawable.arrow_back),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            }
          }
          Column {
            Text(
              text = stringResource(R.string.app_name).uppercase(),
              style = SonanceStageTokens.type.microTag,
              color = colors.accent,
            )
            Text(
              text = stringResource(R.string.settings),
              style = SonanceStageTokens.type.stageDisplay,
              color = colors.inkPrimary,
            )
          }
        }

        Surface(
          shape = SonanceStageTokens.shapes.tag,
          color = if (audioSummary.isHighlighted) colors.accent.copy(alpha = 0.16f) else colors.tray,
          border =
            BorderStroke(
              1.dp,
              if (audioSummary.isHighlighted) colors.accent.copy(alpha = 0.55f) else colors.border,
            ),
        ) {
          Text(
            text = audioSummary.badge,
            style = SonanceStageTokens.type.microTag,
            color = if (audioSummary.isHighlighted) colors.accent else colors.inkSecondary,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
          )
        }
      }

      LazyColumn(
        state = listState,
        modifier =
          Modifier
            .weight(1f)
            .fillMaxWidth()
            .windowInsetsPadding(
              LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal)
            ),
        contentPadding =
          PaddingValues(
            start = SonanceStageTokens.spacing.screenHorizontal,
            top = 4.dp,
            end = SonanceStageTokens.spacing.screenHorizontal,
            bottom =
              LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding() + 28.dp,
          ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        item(key = "search_bar", contentType = "search_bar") {
          StageInputField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = stringResource(R.string.search_settings),
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp),
              )
            },
            trailingIcon =
              if (searchQuery.isNotEmpty()) {
                {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Surface(
                      shape = SonanceStageTokens.shapes.tag,
                      color = colors.accent.copy(alpha = 0.14f),
                      modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    ) {
                      Text(
                        text = "${matchedSettings.size}",
                        style = SonanceStageTokens.type.numericTabular,
                        color = colors.accent,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                      )
                    }
                    StageKeyButton(
                      contentDescription = "Clear",
                      onClick = { searchQuery = "" },
                      size = 30.dp,
                      shape = SonanceStageTokens.shapes.tag,
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Clear,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                      )
                    }
                  }
                }
              } else null,
          )
        }

        if (searchLower.isNotEmpty()) {
          stageSearchResultsItems(
            query = searchQuery,
            matched = matchedSettings,
            onClearQuery = { searchQuery = "" },
            onNavigate = { setting ->
              val encodedTitle = Uri.encode(setting.title)
              val separator = if ('?' in setting.route) "&" else "?"
              navController.navigate("${setting.route}${separator}highlightKey=$encodedTitle")
            },
          )
        } else {
          item(key = "overview_hub", contentType = "overview_hub") {
            StageOverviewHub(
              audioSummary = audioSummary,
              activeThemeId = activeThemeId,
              activeIconPreviewRes = activeIcon.previewRes,
              reducedMotion = reducedMotion,
              navController = navController,
            )
          }
          settingsCategoriesContent(
            navController = navController,
            reducedMotion = reducedMotion,
            activeIconPreviewRes = activeIcon.previewRes,
            backupRestoreViewModel = backupRestoreViewModel,
          )
        }
      }
    }
  }
}

private fun resolveAudioOutputSummary(
  audioQuality: AudioQuality,
  audioQualityWifi: AudioQuality,
  audioQualityCellular: AudioQuality,
  isMetered: Boolean,
  areExtensionsEnabled: Boolean,
  dataSaverEnabled: Boolean,
  bitPerfectDac: Boolean,
  liveQualityInfo: AudioQualityInfo? = null,
): AudioOutputSummary {
  if (
    liveQualityInfo != null &&
      (liveQualityInfo.codec.isNotBlank() || liveQualityInfo.bitrateBps > 0)
  ) {
    val codecLabel = liveQualityInfo.codec.uppercase(Locale.US)
    val bitDepth = liveQualityInfo.bitDepth?.takeIf { it > 0 }
    val sampleKhz =
      liveQualityInfo.sampleRateHz
        ?.takeIf { it > 0 }
        ?.let { hz ->
          if (hz % 1000 == 0) "${hz / 1000} kHz"
          else String.format(Locale.US, "%.1f kHz", hz / 1000f)
        }
    val bitrateKbps = liveQualityInfo.bitrateBps.takeIf { it > 0 }?.let { "${it / 1000} kbps" }
    val isLosslessTrack = liveQualityInfo.tier == QualityTier.LOSSLESS
    val isHiResTrack =
      isLosslessTrack && ((bitDepth ?: 0) >= 24 || (liveQualityInfo.sampleRateHz ?: 0) > 48_000)

    val title =
      if (isLosslessTrack) {
        if (bitDepth != null) "$bitDepth-bit Lossless" else "Lossless (${codecLabel.ifBlank { "FLAC" }})"
      } else {
        listOfNotNull(codecLabel.takeIf { it.isNotBlank() }, bitrateKbps)
          .joinToString(" ")
          .ifBlank { "Standar Audio" }
      }

    val detail =
      if (isLosslessTrack) {
        listOfNotNull(
            codecLabel.takeIf { it.isNotBlank() },
            sampleKhz,
            if (bitPerfectDac) "USB DAC" else null,
          )
          .joinToString(" / ")
          .ifBlank { "FLAC aktif" }
      } else {
        listOfNotNull(
            sampleKhz,
            when {
              bitPerfectDac -> "USB DAC"
              liveQualityInfo.tier == QualityTier.HIGH -> "Kualitas Tinggi"
              else -> "Standar YouTube Music"
            },
          )
          .joinToString(" / ")
      }

    val badge =
      when {
        isHiResTrack -> "HI-RES"
        isLosslessTrack -> "LOSSLESS"
        bitPerfectDac -> "DAC"
        else -> "AUDIO"
      }

    return AudioOutputSummary(
      title = title,
      detail = detail,
      badge = badge,
      isHighlighted = isLosslessTrack || bitPerfectDac,
    )
  }

  val selectedNetworkQuality = if (isMetered) audioQualityCellular else audioQualityWifi
  val effectiveQuality =
    when {
      (!areExtensionsEnabled || (dataSaverEnabled && isMetered)) &&
        (selectedNetworkQuality == AudioQuality.LOSSLESS || selectedNetworkQuality == AudioQuality.HIGH) ->
        AudioQuality.MEDIUM
      selectedNetworkQuality == AudioQuality.HIGH -> AudioQuality.MEDIUM
      else -> selectedNetworkQuality
    }

  val isLosslessActive =
    (areExtensionsEnabled &&
      (effectiveQuality == AudioQuality.LOSSLESS || audioQuality == AudioQuality.LOSSLESS)) ||
      bitPerfectDac

  val title =
    when {
      bitPerfectDac -> "USB DAC Bit-Exact"
      isLosslessActive -> "Lossless (FLAC)"
      effectiveQuality == AudioQuality.LOW -> "Low (~64 kbps)"
      else -> "Standar (~130 kbps)"
    }
  val detail =
    when {
      bitPerfectDac -> "Jalur langsung tanpa resampling"
      dataSaverEnabled && isMetered -> "Hemat Kuota aktif (Paket Data)"
      dataSaverEnabled -> "Hemat Kuota aktif (Wi-Fi penuh)"
      isLosslessActive -> "Adaptif 16/24-bit"
      else -> "Standar YouTube Music"
    }
  val badge =
    when {
      bitPerfectDac -> "HI-RES"
      isLosslessActive -> "LOSSLESS"
      else -> "AUDIO"
    }
  return AudioOutputSummary(
    title = title,
    detail = detail,
    badge = badge,
    isHighlighted = isLosslessActive || bitPerfectDac,
  )
}

private fun LazyListScope.stageSearchResultsItems(
  query: String,
  matched: List<SearchableSetting>,
  onClearQuery: () -> Unit,
  onNavigate: (SearchableSetting) -> Unit,
) {
  if (matched.isEmpty()) {
    item(key = "search_empty", contentType = "search_empty") {
      val colors = SonanceStageTokens.colors
      Surface(
        shape = SonanceStageTokens.shapes.sleeve,
        color = colors.sleeve,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth().padding(28.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(32.dp),
          )
          Text(
            text = "Tidak ada setelan yang cocok untuk \"$query\"",
            style = SonanceStageTokens.type.labelStrong,
            color = colors.inkPrimary,
          )
          StageActionButton(
            label = "Reset Pencarian",
            onClick = onClearQuery,
            tone = StageButtonTone.Secondary,
            minHeight = 38.dp,
          )
        }
      }
    }
  } else {
    item(key = "search_count", contentType = "section_header") {
      SonanceSectionHeader(title = "${matched.size} hasil ditemukan")
    }
    items(
      items = matched,
      key = { "${it.route}:${it.title}" },
      contentType = { "search_result" },
    ) { setting ->
      val colors = SonanceStageTokens.colors
      StageSurfaceRow(onClick = { onNavigate(setting) }) {
        Icon(
          painter = painterResource(R.drawable.settings),
          contentDescription = null,
          tint = colors.accent,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = setting.title,
            style = SonanceStageTokens.type.labelStrong,
            color = colors.inkPrimary,
          )
          val detail = setting.description?.takeIf { it.isNotBlank() } ?: setting.category
          Text(
            text = detail,
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
          )
        }
        Icon(
          painter = painterResource(R.drawable.navigate_next),
          contentDescription = null,
          tint = colors.inkMuted,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@Composable
private fun StageOverviewHub(
  audioSummary: AudioOutputSummary,
  activeThemeId: SonanceThemeId,
  activeIconPreviewRes: Int,
  reducedMotion: Boolean,
  navController: NavController,
) {
  BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
    val stack = maxWidth < 340.dp
    if (stack) {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        AudioOutputHubCard(
          audioSummary = audioSummary,
          reducedMotion = reducedMotion,
          onClick = { navController.navigate("settings/player") },
          modifier = Modifier.fillMaxWidth(),
        )
        ThemeHubCard(
          activeThemeId = activeThemeId,
          activeIconPreviewRes = activeIconPreviewRes,
          reducedMotion = reducedMotion,
          onClick = { navController.navigate("settings/appearance/theme") },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    } else {
      Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        AudioOutputHubCard(
          audioSummary = audioSummary,
          reducedMotion = reducedMotion,
          onClick = { navController.navigate("settings/player") },
          modifier = Modifier.weight(1.36f).fillMaxHeight(),
        )
        ThemeHubCard(
          activeThemeId = activeThemeId,
          activeIconPreviewRes = activeIconPreviewRes,
          reducedMotion = reducedMotion,
          onClick = { navController.navigate("settings/appearance/theme") },
          modifier = Modifier.weight(1f).fillMaxHeight(),
        )
      }
    }
  }
}

@Composable
private fun AudioOutputHubCard(
  audioSummary: AudioOutputSummary,
  reducedMotion: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val haptics = LocalHapticFeedback.current
  val interaction = remember { MutableInteractionSource() }
  val isHovered by interaction.collectIsHoveredAsState()
  val isPressed by interaction.collectIsPressedAsState()
  val isFocused by interaction.collectIsFocusedAsState()
  val scale by
    animateFloatAsState(
      targetValue = if (isPressed) 0.97f else if (isHovered) 1.015f else 1f,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "audioHubScale",
    )

  Surface(
    modifier =
      modifier
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(
          if (isFocused) Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.stageHero)
          else Modifier
        ),
    shape = SonanceStageTokens.shapes.stageHero,
    color = if (isHovered) colors.elevated else colors.sleeve,
    border =
      BorderStroke(
        1.dp,
        if (audioSummary.isHighlighted || isHovered) colors.accent.copy(alpha = 0.55f) else colors.borderStrong,
      ),
    onClick = {
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      onClick()
    },
    interactionSource = interaction,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(11.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.audio_output_label).uppercase(),
          style = SonanceStageTokens.type.microTag,
          color = if (audioSummary.isHighlighted) colors.accent else colors.inkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Icon(
          painter = painterResource(R.drawable.equalizer),
          contentDescription = null,
          tint = if (audioSummary.isHighlighted) colors.accent else colors.inkMuted,
          modifier = Modifier.size(15.dp),
        )
      }

      Spacer(Modifier.height(6.dp))

      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = audioSummary.title,
          style = SonanceStageTokens.type.sectionTitle,
          color = colors.inkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = audioSummary.detail,
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun ThemeHubCard(
  activeThemeId: SonanceThemeId,
  activeIconPreviewRes: Int,
  reducedMotion: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val haptics = LocalHapticFeedback.current
  val interaction = remember { MutableInteractionSource() }
  val isHovered by interaction.collectIsHoveredAsState()
  val isPressed by interaction.collectIsPressedAsState()
  val isFocused by interaction.collectIsFocusedAsState()
  val scale by
    animateFloatAsState(
      targetValue = if (isPressed) 0.97f else if (isHovered) 1.015f else 1f,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "themeHubScale",
    )

  Surface(
    modifier =
      modifier
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(
          if (isFocused) Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.sleeveMirror)
          else Modifier
        ),
    shape = SonanceStageTokens.shapes.sleeveMirror,
    color = if (isHovered) colors.elevated else colors.sleeve,
    border = BorderStroke(1.dp, if (isHovered) colors.borderStrong else colors.border),
    onClick = {
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      onClick()
    },
    interactionSource = interaction,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(11.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Box(
          modifier =
            Modifier
              .size(30.dp)
              .clip(SonanceStageTokens.shapes.control)
              .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.control)
        ) {
          Image(
            painter = painterResource(activeIconPreviewRes),
            contentDescription = activeThemeId.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
        Icon(
          painter = painterResource(R.drawable.navigate_next),
          contentDescription = null,
          tint = colors.inkMuted,
          modifier = Modifier.size(16.dp),
        )
      }

      Spacer(Modifier.height(10.dp))

      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = stringResource(R.string.theme).uppercase(),
          style = SonanceStageTokens.type.microTag,
          color = colors.accent,
        )
        Text(
          text = activeThemeId.displayName,
          style = SonanceStageTokens.type.labelStrong,
          color = colors.inkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

private fun LazyListScope.settingsCategoriesContent(
  navController: NavController,
  reducedMotion: Boolean,
  activeIconPreviewRes: Int,
  backupRestoreViewModel: BackupRestoreViewModel,
) {
  item(key = "sonance_account_header", contentType = "section_header") {
    SonanceSectionHeader(title = stringResource(R.string.sonance_account_section))
  }
  item(key = "sonance_account_card", contentType = "account_backup_card") {
    val context = LocalContext.current
    val driveCoordinator = backupRestoreViewModel.driveSyncCoordinator
    val driveAccountState by driveCoordinator.accountState.collectAsState()
    val driveUiState by driveCoordinator.uiState.collectAsState()
    SonanceAccountBackupCard(
      activeIconPreviewRes = activeIconPreviewRes,
      accountState = driveAccountState,
      uiState = driveUiState,
      onSignInClick = { driveCoordinator.beginSignIn(context) },
      onSyncNowClick = { driveCoordinator.syncToDriveNow() },
      onRestoreClick = { driveCoordinator.restoreLatestFromDrive() },
      onManageClick = { navController.navigate("settings/backup_restore") },
      onDismissStatus = { driveCoordinator.clearStatusMessage() },
    )
  }

  item(key = "sound_header", contentType = "section_header") {
    SonanceSectionHeader(title = stringResource(R.string.sound_and_playback))
  }
  item(key = "sound_card", contentType = "settings_card") {
    SonanceCard {
      SonanceNavRow(
        icon = painterResource(R.drawable.sonance_equalizer),
        title = stringResource(R.string.equalizer_dsp),
        subtitle = stringResource(R.string.equalizer_dsp_desc),
        onClick = { navController.navigate("settings/equalizer") },
      )
      SonanceDivider()
      SonanceNavRow(
        icon = painterResource(R.drawable.extension),
        title = stringResource(R.string.audio_extensions),
        subtitle = stringResource(R.string.audio_extensions_desc),
        onClick = { navController.navigate("settings/extensions") },
      )
    }
  }

  item(key = "appearance_header", contentType = "section_header") {
    SonanceSectionHeader(title = stringResource(R.string.appearance))
  }
  item(key = "appearance_card", contentType = "settings_card") {
    SonanceCard {
      SonanceNavRow(
        icon = painterResource(R.drawable.palette),
        title = stringResource(R.string.appearance),
        subtitle = stringResource(R.string.appearance_summary_desc),
        onClick = { navController.navigate("settings/appearance") },
      )
    }
  }

  item(key = "music_accounts_header", contentType = "section_header") {
    SonanceSectionHeader(title = stringResource(R.string.music_accounts))
  }
  item(key = "music_accounts_row", contentType = "music_accounts_row") {
    MusicAccountCardsRow(onNavigate = { navController.navigate(it) })
  }

  item(key = "activity_header", contentType = "section_header") {
    SonanceSectionHeader(title = stringResource(R.string.activity_and_connected))
  }
  item(key = "activity_tiles", contentType = "quick_tiles") {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
      val stack = maxWidth < 330.dp
      if (stack) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          StageQuickTile(
            icon = painterResource(R.drawable.history),
            title = stringResource(R.string.listening_summary),
            subtitle = stringResource(R.string.listening_summary_tile_desc),
            shape = SonanceStageTokens.shapes.sleeve,
            reducedMotion = reducedMotion,
            onClick = { navController.navigate("settings/listening_summary") },
            modifier = Modifier.fillMaxWidth(),
          )
          StageQuickTile(
            icon = painterResource(R.drawable.ic_sonance_wrapped),
            title = stringResource(R.string.sonance_rewind),
            subtitle = stringResource(R.string.sonance_rewind_tile_desc),
            shape = SonanceStageTokens.shapes.sleeveMirror,
            reducedMotion = reducedMotion,
            onClick = { navController.navigate("wrapped") },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          StageQuickTile(
            icon = painterResource(R.drawable.history),
            title = stringResource(R.string.listening_summary),
            subtitle = stringResource(R.string.listening_summary_tile_desc),
            shape = SonanceStageTokens.shapes.sleeve,
            reducedMotion = reducedMotion,
            onClick = { navController.navigate("settings/listening_summary") },
            modifier = Modifier.weight(1.16f).fillMaxHeight(),
          )
          StageQuickTile(
            icon = painterResource(R.drawable.ic_sonance_wrapped),
            title = stringResource(R.string.sonance_rewind),
            subtitle = stringResource(R.string.sonance_rewind_tile_desc),
            shape = SonanceStageTokens.shapes.sleeveMirror,
            reducedMotion = reducedMotion,
            onClick = { navController.navigate("wrapped") },
            modifier = Modifier.weight(0.84f).fillMaxHeight(),
          )
        }
      }
    }
  }

  item(key = "integrations_card", contentType = "settings_card") {
    SonanceCard {
      SonanceNavRow(
        icon = painterResource(R.drawable.account),
        title = stringResource(R.string.integrations_and_servers),
        subtitle = stringResource(R.string.integrations_and_servers_desc),
        onClick = { navController.navigate("settings/account") },
      )
      SonanceDivider()
      SonanceNavRow(
        icon = painterResource(R.drawable.group),
        title = stringResource(R.string.listen_together),
        subtitle = stringResource(R.string.listen_together_desc),
        onClick = { navController.navigate(Screens.ListenTogether.route) },
      )
    }
  }

  item(key = "system_header", contentType = "section_header") {
    SonanceSectionHeader(title = stringResource(R.string.system_section))
  }
  item(key = "system_card", contentType = "settings_card") {
    SonanceCard {
      SonanceNavRow(
        icon = painterResource(R.drawable.settings),
        title = stringResource(R.string.advanced_settings),
        subtitle = stringResource(R.string.advanced_settings_desc),
        onClick = { navController.navigate("settings/advanced") },
      )
      SonanceDivider()
      SonanceNavRow(
        icon = painterResource(R.drawable.info),
        title = stringResource(R.string.about),
        subtitle = stringResource(R.string.setting_desc_about),
        onClick = { navController.navigate("settings/about") },
      )
    }
  }

  item(key = "cat_house_card", contentType = "cat_house_card") {
    val openKamarKucing = LocalOpenKamarKucing.current
    val openKamarKucingHouse = LocalOpenKamarKucingHouse.current
    Column {
      Spacer(Modifier.height(10.dp))
      CatHouseSettingsCard(
        reducedMotion = reducedMotion,
        onClick = openKamarKucing,
        onRecoveryClick = openKamarKucingHouse,
      )
    }
  }
}

@Composable
private fun StageQuickTile(
  icon: Painter,
  title: String,
  subtitle: String,
  shape: Shape,
  reducedMotion: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember(title) { MutableInteractionSource() }
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isPressed by interactionSource.collectIsPressedAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue = if (isPressed) 0.97f else if (isHovered) 1.015f else 1f,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "quickTileScale",
    )

  Surface(
    modifier =
      modifier
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(if (isFocused) Modifier.border(2.dp, colors.accent, shape) else Modifier),
    shape = shape,
    color = if (isPressed || isHovered) colors.elevated else colors.sleeve,
    border = BorderStroke(1.dp, if (isHovered) colors.borderStrong else colors.border),
    onClick = {
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      onClick()
    },
    interactionSource = interactionSource,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(11.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Surface(
        modifier = Modifier.size(28.dp),
        shape = SonanceStageTokens.shapes.control,
        color = colors.accent.copy(alpha = 0.14f),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            painter = icon,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(15.dp),
          )
        }
      }

      Spacer(Modifier.height(6.dp))

      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = SonanceStageTokens.type.labelStrong,
          color = colors.inkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
