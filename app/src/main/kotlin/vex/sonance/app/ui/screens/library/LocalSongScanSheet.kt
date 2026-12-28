package vex.sonance.app.ui.screens.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import vex.sonance.app.R
import vex.sonance.app.localmedia.LocalFolderFilterMode
import vex.sonance.app.localmedia.LocalSongScanConfig
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageLibraryKeycap
import vex.sonance.app.ui.component.StageSegmentedTabs
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.component.rememberLibraryReducedMotion
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.viewmodels.LocalSongsScanState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LocalSongScanSheet(
  hasStoragePermission: Boolean,
  scanState: LocalSongsScanState,
  minimumDurationSeconds: Int,
  onMinimumDurationSecondsChange: (Int) -> Unit,
  filterMode: LocalFolderFilterMode,
  onFilterModeChange: (LocalFolderFilterMode) -> Unit,
  excludedFolders: Set<String>,
  onExcludedFoldersChange: (Set<String>) -> Unit,
  onAddExcludedFolder: () -> Unit,
  includedFolders: Set<String>,
  onIncludedFoldersChange: (Set<String>) -> Unit,
  onAddIncludedFolder: () -> Unit,
  sheetState: SheetState,
  onDismiss: () -> Unit,
  onPrimaryAction: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberLibraryReducedMotion()
  val sanitizedExcludedFolders = rememberSortedFolders(excludedFolders)
  val sanitizedIncludedFolders = rememberSortedFolders(includedFolders)

  val durationLabel =
    if (minimumDurationSeconds <= 0) {
      stringResource(R.string.dark_theme_off)
    } else {
      pluralStringResource(R.plurals.seconds, minimumDurationSeconds, minimumDurationSeconds)
    }

  val lastSummary = scanState.lastSummary
  val hasError = scanState.errorMessage != null
  val statusText =
    when {
      scanState.isScanning -> stringResource(R.string.scanning_device)
      hasError -> stringResource(R.string.local_songs_scan_failed)
      !hasStoragePermission -> stringResource(R.string.local_songs_permission_body)
      lastSummary != null ->
        stringResource(
          R.string.local_songs_scan_summary,
          lastSummary.scannedSongs,
          lastSummary.removedSongs,
        )
      else -> stringResource(R.string.local_songs_ready_desc)
    }

  val isIncludeEmpty =
    filterMode == LocalFolderFilterMode.INCLUDE && sanitizedIncludedFolders.isEmpty()

  val primaryButtonText =
    when {
      !hasStoragePermission -> stringResource(R.string.allow)
      isIncludeEmpty -> stringResource(R.string.local_songs_scan_folders_add)
      else -> stringResource(R.string.scan_device)
    }

  val contentAlpha by
    animateFloatAsState(
      targetValue = if (scanState.isScanning) 0.65f else 1f,
      animationSpec =
        SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "scanSheetAlpha",
    )

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.elevated,
    contentColor = colors.inkPrimary,
    shape = SonanceStageTokens.shapes.sheet,
  ) {
    Column(
      horizontalAlignment = Alignment.Start,
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = SonanceStageTokens.spacing.screenHorizontal)
          .padding(bottom = 28.dp),
    ) {
      Text(
        text = stringResource(R.string.local_songs_scan_title),
        style = SonanceStageTokens.type.stageHeadline,
        color = colors.inkPrimary,
        modifier = Modifier.padding(bottom = 12.dp),
      )

      ScanningProgressBanner(visible = scanState.isScanning, reducedMotion = reducedMotion)

      ScanStatusSummaryCard(
        hasStoragePermission = hasStoragePermission,
        statusText = statusText,
        contentAlpha = contentAlpha,
      )

      Spacer(modifier = Modifier.height(12.dp))

      ScanFilterSectionCard(
        contentAlpha = contentAlpha,
        isScanning = scanState.isScanning,
        minimumDurationSeconds = minimumDurationSeconds,
        durationLabel = durationLabel,
        onMinimumDurationSecondsChange = onMinimumDurationSecondsChange,
        filterMode = filterMode,
        onFilterModeChange = onFilterModeChange,
        sanitizedExcludedFolders = sanitizedExcludedFolders,
        excludedFolders = excludedFolders,
        onExcludedFoldersChange = onExcludedFoldersChange,
        onAddExcludedFolder = onAddExcludedFolder,
        sanitizedIncludedFolders = sanitizedIncludedFolders,
        includedFolders = includedFolders,
        onIncludedFoldersChange = onIncludedFoldersChange,
        onAddIncludedFolder = onAddIncludedFolder,
      )

      Spacer(modifier = Modifier.height(16.dp))

      StageActionButton(
        label = if (scanState.isScanning) stringResource(R.string.scanning_device) else primaryButtonText,
        onClick = {
          if (hasStoragePermission && isIncludeEmpty) {
            onAddIncludedFolder()
          } else {
            onPrimaryAction()
          }
        },
        tone = StageButtonTone.Primary,
        enabled = !scanState.isScanning,
        disabledReason = if (scanState.isScanning) "Pemindaian sedang berjalan" else null,
        isLoading = scanState.isScanning,
        leadingIconRes = if (hasStoragePermission) R.drawable.sync else R.drawable.security,
        fillWidth = true,
      )

      if (hasError) {
        Spacer(modifier = Modifier.height(12.dp))
        StageStatusStrip(
          message = scanState.errorMessage.orEmpty(),
          isError = true,
        )
      }
    }
  }
}

@Composable
private fun rememberSortedFolders(folders: Set<String>): List<String> =
  remember(folders) {
    LocalSongScanConfig.deduplicateFolderEntries(folders)
      .toList()
      .sortedWith(String.CASE_INSENSITIVE_ORDER)
  }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScanningProgressBanner(
  visible: Boolean,
  reducedMotion: Boolean,
) {
  val colors = SonanceStageTokens.colors
  AnimatedVisibility(
    visible = visible,
    enter =
      if (reducedMotion) EnterTransition.None
      else expandVertically() + fadeIn(),
    exit =
      if (reducedMotion) ExitTransition.None
      else shrinkVertically() + fadeOut(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
      modifier =
        Modifier.fillMaxWidth()
          .padding(bottom = 12.dp)
          .clip(SonanceStageTokens.shapes.control)
          .background(colors.sleeve)
          .border(1.dp, colors.accent, SonanceStageTokens.shapes.control)
          .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
      CircularWavyProgressIndicator(
        modifier = Modifier.size(20.dp),
        color = colors.accent,
      )
      Spacer(modifier = Modifier.width(12.dp))
      Text(
        text = stringResource(R.string.scanning_device),
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
      )
    }
  }
}

@Composable
private fun ScanStatusSummaryCard(
  hasStoragePermission: Boolean,
  statusText: String,
  contentAlpha: Float,
) {
  val colors = SonanceStageTokens.colors
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .alpha(contentAlpha)
        .clip(SonanceStageTokens.shapes.sleeve)
        .background(colors.sleeve)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.sleeve)
  ) {
    ScanSheetInfoRow(
      iconRes = R.drawable.storage,
      title = stringResource(R.string.permission_storage_title),
      description = stringResource(R.string.permission_storage_desc),
      trailing = { StoragePermissionStatusTag(hasStoragePermission = hasStoragePermission) },
    )

    HorizontalDivider(thickness = 1.dp, color = colors.border.copy(alpha = 0.6f))

    ScanSheetInfoRow(
      iconRes = R.drawable.info,
      title = stringResource(R.string.local_songs_latest_scan),
      description = statusText,
      trailing = null,
    )
  }
}

@Composable
private fun StoragePermissionStatusTag(hasStoragePermission: Boolean) {
  val colors = SonanceStageTokens.colors
  val tint = if (hasStoragePermission) colors.success else colors.error

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    modifier =
      Modifier.clip(SonanceStageTokens.shapes.tag)
        .background(tint.copy(alpha = 0.14f))
        .border(1.dp, tint, SonanceStageTokens.shapes.tag)
        .padding(horizontal = 10.dp, vertical = 6.dp),
  ) {
    Icon(
      painter = painterResource(if (hasStoragePermission) R.drawable.done else R.drawable.close),
      contentDescription = null,
      tint = tint,
      modifier = Modifier.size(13.dp),
    )
    Text(
      text =
        stringResource(
          if (hasStoragePermission) R.string.permission_status_allowed else R.string.not_allowed
        ),
      style = SonanceStageTokens.type.microTag,
      color = colors.inkPrimary,
    )
  }
}

@Composable
private fun ScanFilterSectionCard(
  contentAlpha: Float,
  isScanning: Boolean,
  minimumDurationSeconds: Int,
  durationLabel: String,
  onMinimumDurationSecondsChange: (Int) -> Unit,
  filterMode: LocalFolderFilterMode,
  onFilterModeChange: (LocalFolderFilterMode) -> Unit,
  sanitizedExcludedFolders: List<String>,
  excludedFolders: Set<String>,
  onExcludedFoldersChange: (Set<String>) -> Unit,
  onAddExcludedFolder: () -> Unit,
  sanitizedIncludedFolders: List<String>,
  includedFolders: Set<String>,
  onIncludedFoldersChange: (Set<String>) -> Unit,
  onAddIncludedFolder: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Column(
    verticalArrangement = Arrangement.spacedBy(14.dp),
    modifier =
      Modifier.fillMaxWidth()
        .alpha(contentAlpha)
        .clip(SonanceStageTokens.shapes.sleeve)
        .background(colors.sleeve)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.sleeve)
        .padding(16.dp),
  ) {
    Text(
      text = stringResource(R.string.local_songs_scan_filters_title),
      style = SonanceStageTokens.type.sectionTitle,
      color = colors.inkPrimary,
    )
    Text(
      text = stringResource(R.string.local_songs_scan_filters_note),
      style = SonanceStageTokens.type.caption,
      color = colors.inkSecondary,
    )

    LocalSongScanSettingCard(
      iconRes = R.drawable.timer,
      title = stringResource(R.string.local_songs_scan_duration_title),
      description = stringResource(R.string.local_songs_scan_duration_desc),
    ) {
      Text(
        text = durationLabel,
        style = SonanceStageTokens.type.numericTabular,
        color = colors.accent,
      )
      Slider(
        value = minimumDurationSeconds.toFloat(),
        onValueChange = { onMinimumDurationSecondsChange(it.roundToInt()) },
        valueRange = 0f..180f,
        steps = 11,
        enabled = !isScanning,
        colors =
          SliderDefaults.colors(
            thumbColor = colors.accent,
            activeTrackColor = colors.accent,
            inactiveTrackColor = colors.border,
            activeTickColor = colors.onAccent,
            inactiveTickColor = colors.inkMuted,
          ),
        modifier = Modifier.fillMaxWidth(),
      )
    }

    HorizontalDivider(thickness = 1.dp, color = colors.border.copy(alpha = 0.6f))

    LocalSongScanSettingCard(
      iconRes = R.drawable.tune,
      title = stringResource(R.string.local_songs_folder_filter_mode_title),
      description = stringResource(R.string.local_songs_folder_filter_mode_desc),
    ) {
      val excludeLabel = stringResource(R.string.local_songs_folder_filter_exclude)
      val includeLabel = stringResource(R.string.local_songs_folder_filter_include)
      StageSegmentedTabs(
        items = LocalFolderFilterMode.entries,
        selectedItem = filterMode,
        onSelect = { if (!isScanning) onFilterModeChange(it) },
        labelProvider = { mode ->
          when (mode) {
            LocalFolderFilterMode.EXCLUDE -> excludeLabel
            LocalFolderFilterMode.INCLUDE -> includeLabel
          }
        },
        modifier = Modifier.fillMaxWidth(),
      )
    }

    HorizontalDivider(thickness = 1.dp, color = colors.border.copy(alpha = 0.6f))

    if (filterMode == LocalFolderFilterMode.EXCLUDE) {
      LocalSongFolderFilterCard(
        title = stringResource(R.string.local_songs_scan_folders_title),
        description = stringResource(R.string.local_songs_scan_folders_desc),
        emptyText = stringResource(R.string.local_songs_scan_folders_empty),
        sanitizedFolders = sanitizedExcludedFolders,
        isScanning = isScanning,
        onAddFolder = onAddExcludedFolder,
        onRemoveFolder = { folderPath ->
          onExcludedFoldersChange(removeNormalizedFolder(excludedFolders, folderPath))
        },
      )
    } else {
      LocalSongFolderFilterCard(
        title = stringResource(R.string.local_songs_scan_included_folders_title),
        description = stringResource(R.string.local_songs_scan_included_folders_desc),
        emptyText = stringResource(R.string.local_songs_scan_included_folders_empty),
        sanitizedFolders = sanitizedIncludedFolders,
        isScanning = isScanning,
        onAddFolder = onAddIncludedFolder,
        onRemoveFolder = { folderPath ->
          onIncludedFoldersChange(removeNormalizedFolder(includedFolders, folderPath))
        },
      )
    }
  }
}

private fun removeNormalizedFolder(folders: Set<String>, targetPath: String): Set<String> =
  folders
    .filterNot {
      LocalSongScanConfig.normalizeFolderEntry(it).equals(targetPath, ignoreCase = true)
    }
    .toSet()

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocalSongFolderFilterCard(
  title: String,
  description: String,
  emptyText: String,
  sanitizedFolders: List<String>,
  isScanning: Boolean,
  onAddFolder: () -> Unit,
  onRemoveFolder: (String) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  LocalSongScanSettingCard(
    iconRes = R.drawable.snippet_folder,
    title = title,
    description = description,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier =
        Modifier.heightIn(min = 42.dp)
          .clip(SonanceStageTokens.shapes.control)
          .background(colors.tray)
          .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.control)
          .clickable(enabled = !isScanning, role = Role.Button, onClick = onAddFolder)
          .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
      Icon(
        painter = painterResource(R.drawable.add),
        contentDescription = null,
        tint = colors.accent,
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = stringResource(R.string.local_songs_scan_folders_add),
        style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.SemiBold),
        color = colors.inkPrimary,
      )
    }

    if (sanitizedFolders.isEmpty()) {
      Text(
        text = emptyText,
        style = SonanceStageTokens.type.caption,
        color = colors.inkMuted,
      )
    } else {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        sanitizedFolders.forEach { folderPath ->
          LocalSongFolderChip(
            folderPath = folderPath,
            enabled = !isScanning,
            onRemove = { onRemoveFolder(folderPath) },
          )
        }
      }
    }
  }
}

@Composable
private fun LocalSongScanSettingCard(
  iconRes: Int,
  title: String,
  description: String,
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Column(
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(38.dp)
            .clip(CircleShape)
            .background(colors.tray)
            .border(1.dp, colors.border, CircleShape),
      ) {
        Icon(
          painter = painterResource(iconRes),
          contentDescription = null,
          tint = colors.accent,
          modifier = Modifier.size(18.dp),
        )
      }

      Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.weight(1f),
      ) {
        Text(
          text = title,
          style = SonanceStageTokens.type.labelStrong,
          color = colors.inkPrimary,
        )
        Text(
          text = description,
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
        )
      }
    }

    content()
  }
}

@Composable
private fun LocalSongFolderChip(
  folderPath: String,
  enabled: Boolean,
  onRemove: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier =
      Modifier.clip(SonanceStageTokens.shapes.tag)
        .background(colors.tray)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.tag)
        .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
  ) {
    Icon(
      painter = painterResource(R.drawable.snippet_folder),
      contentDescription = null,
      tint = colors.inkSecondary,
      modifier = Modifier.size(15.dp),
    )
    Text(
      text = folderPath,
      style = SonanceStageTokens.type.caption,
      color = colors.inkPrimary,
    )
    StageLibraryKeycap(
      iconRes = R.drawable.close,
      contentDescription = stringResource(R.string.close),
      size = 24.dp,
      iconSize = 13.dp,
      enabled = enabled,
      onClick = onRemove,
    )
  }
}

@Composable
private fun ScanSheetInfoRow(
  iconRes: Int,
  title: String,
  description: String,
  trailing: (@Composable () -> Unit)?,
) {
  val colors = SonanceStageTokens.colors
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(38.dp)
          .clip(CircleShape)
          .background(colors.tray)
          .border(1.dp, colors.border, CircleShape),
    ) {
      Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        tint = colors.accent,
        modifier = Modifier.size(18.dp),
      )
    }
    Column(
      verticalArrangement = Arrangement.spacedBy(2.dp),
      modifier = Modifier.weight(1f),
    ) {
      Text(
        text = title,
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
      )
      Text(
        text = description,
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
      )
    }
    trailing?.invoke()
  }
}
