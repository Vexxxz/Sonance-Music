/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.screens.settings

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import androidx.work.WorkInfo
import androidx.work.WorkManager
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import vex.sonance.app.BuildConfig
import vex.sonance.app.R
import vex.sonance.app.constants.SonanceThemeKey
import vex.sonance.app.system.updater.UPDATE_DOWNLOAD_WORK_NAME
import vex.sonance.app.system.updater.cancelUpdateDownload
import vex.sonance.app.system.updater.checkForUpdate
import vex.sonance.app.system.updater.clearDownloadedApks
import vex.sonance.app.system.updater.enqueueUpdateDownload
import vex.sonance.app.system.updater.formatByteProgress
import vex.sonance.app.system.updater.getAutoUpdateCheckSetting
import vex.sonance.app.system.updater.getUpdateNotificationsSetting
import vex.sonance.app.system.updater.launchApkInstaller
import vex.sonance.app.system.updater.progressToPercent
import vex.sonance.app.system.updater.resolveExactProgress
import vex.sonance.app.system.updater.resolvePendingUpdateApkSuspend
import vex.sonance.app.system.updater.saveAutoUpdateCheckSetting
import vex.sonance.app.system.updater.saveUpdateNotificationsSetting
import vex.sonance.app.ui.component.AnimatedDownloadProgressBar
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsNavRow
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.component.StageSettingsToggleRow
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.SonanceThemeId
import vex.sonance.app.ui.utils.parseSimpleMarkdown
import vex.sonance.app.utils.IconUtils
import vex.sonance.app.utils.rememberPreference

/** Settings screen for checking app updates, downloading APKs, and configuring update alerts. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateSettings(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
  @Suppress("UNUSED_PARAMETER") highlightKey: String? = null,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  val sonanceThemeStr by rememberPreference(SonanceThemeKey, SonanceThemeId.OBSIDIAN.name)
  val activeIcon =
    remember(sonanceThemeStr) {
      IconUtils.iconForTheme(SonanceThemeId.fromString(sonanceThemeStr))
    }

  var isChecking by remember { mutableStateOf(false) }
  var statusMessage by remember { mutableStateOf<String?>(null) }
  var statusIsError by remember { mutableStateOf(false) }
  var updateAvailable by remember { mutableStateOf(false) }
  var updateTag by remember { mutableStateOf("") }
  var updateSize by remember { mutableStateOf("") }
  var updateDesc by remember { mutableStateOf<String?>(null) }
  var updateApkUrl by remember { mutableStateOf<String?>(null) }

  var isDownloading by remember { mutableStateOf(false) }
  var downloadProgress by remember { mutableFloatStateOf(0f) }
  var downloadedBytes by remember { mutableLongStateOf(0L) }
  var totalBytes by remember { mutableLongStateOf(-1L) }
  var downloadedFile by remember { mutableStateOf<File?>(null) }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner, context) {
    val lifecycleObserver = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME && !isDownloading) {
        scope.launch {
          val pending = resolvePendingUpdateApkSuspend(context, downloadedFile?.absolutePath)
          if (pending == null && downloadedFile != null) {
            downloadedFile = null
            downloadProgress = 0f
            updateAvailable = false
          }
        }
      }
    }
    lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
    onDispose { lifecycleOwner.lifecycle.removeObserver(lifecycleObserver) }
  }

  DisposableEffect(context) {
    val liveData =
      WorkManager.getInstance(context).getWorkInfosForUniqueWorkLiveData(UPDATE_DOWNLOAD_WORK_NAME)
    val observer =
      Observer<List<WorkInfo>> { workInfos ->
        val workInfo = workInfos.firstOrNull() ?: return@Observer
        when (workInfo.state) {
          WorkInfo.State.ENQUEUED,
          WorkInfo.State.BLOCKED,
          WorkInfo.State.RUNNING -> {
            isDownloading = true
            downloadProgress = workInfo.progress.getFloat("progress", -1f)
            downloadedBytes = workInfo.progress.getLong("downloaded_bytes", 0L)
            totalBytes = workInfo.progress.getLong("total_bytes", -1L)
          }
          WorkInfo.State.SUCCEEDED -> {
            isDownloading = false
            downloadedBytes = 0L
            totalBytes = -1L
            val filePath = workInfo.outputData.getString("file_path")
            scope.launch {
              val pending = resolvePendingUpdateApkSuspend(context, filePath)
              if (pending != null) {
                downloadedFile = pending
                downloadProgress = 1f
              } else {
                downloadedFile = null
                downloadProgress = 0f
              }
            }
          }
          WorkInfo.State.FAILED,
          WorkInfo.State.CANCELLED -> {
            isDownloading = false
            downloadProgress = 0f
            downloadedBytes = 0L
            totalBytes = -1L
            if (workInfo.state == WorkInfo.State.FAILED) {
              Toast.makeText(context, context.getString(R.string.download_failed), Toast.LENGTH_SHORT).show()
            }
          }
        }
      }
    liveData.observeForever(observer)
    onDispose { liveData.removeObserver(observer) }
  }

  val triggerCheck = {
    if (!isChecking) {
      isChecking = true
      statusMessage = null
      statusIsError = false
      scope.launch {
        checkForUpdate(
          context = context,
          onSuccess = { tag, isAvailable, _, size, _, desc, _, apkUrl ->
            isChecking = false
            if (isAvailable && apkUrl != null) {
              updateAvailable = true
              updateTag = tag
              updateSize = size
              updateDesc = desc
              updateApkUrl = apkUrl
              statusMessage = null
              statusIsError = false
            } else {
              updateAvailable = false
              downloadedFile = null
              downloadProgress = 0f
              scope.launch(Dispatchers.IO) { clearDownloadedApks(context) }
              statusMessage = "Sonance sudah versi terbaru (v${BuildConfig.VERSION_NAME})"
              statusIsError = false
            }
          },
          onError = {
            isChecking = false
            statusMessage = "Tidak bisa memeriksa versi baru sekarang"
            statusIsError = true
          },
        )
      }
    }
  }

  StageSettingsScaffold(
    kicker = stringResource(R.string.settings_and_notes),
    title = stringResource(R.string.update_settings_title),
    navController = navController,
  ) {
    UpdateVersionCard(
      iconRes = activeIcon.previewRes,
      isChecking = isChecking,
      onCheckUpdates = triggerCheck,
    )

    statusMessage?.let { msg ->
      StageStatusStrip(
        message = msg,
        isError = statusIsError,
        onDismiss = { statusMessage = null },
      )
    }

    if (updateAvailable || isDownloading || downloadedFile != null) {
      AvailableUpdateSection(
        tag = updateTag,
        size = updateSize,
        description = updateDesc,
        downloadedFile = downloadedFile,
        isDownloading = isDownloading,
        downloadProgress = downloadProgress,
        downloadedBytes = downloadedBytes,
        totalBytes = totalBytes,
        onInstall = { file -> launchApkInstaller(context, file) },
        onDownload = {
          val url = updateApkUrl ?: return@AvailableUpdateSection
          downloadedFile = null
          downloadProgress = 0f
          enqueueUpdateDownload(context, url, updateTag, updateSize)
          isDownloading = true
        },
        onCancelDownload = { cancelUpdateDownload(context) },
      )
    }

    UpdatePreferencesSection(
      context = context,
      onOpenChangelog = { navController.navigate("settings/changelog") },
    )
  }
}

@Composable
private fun UpdateVersionCard(
  iconRes: Int,
  isChecking: Boolean,
  onCheckUpdates: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val buildArchLabel = if (BuildConfig.DEBUG) "Debug" else BuildConfig.ARCHITECTURE.uppercase()

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(SonanceStageTokens.shapes.sleeve)
        .background(colors.tray)
        .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.sleeve)
        .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(
        modifier =
          Modifier.size(50.dp)
            .clip(SonanceStageTokens.shapes.control)
            .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.control),
      ) {
        Image(
          painter = painterResource(iconRes),
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = stringResource(R.string.app_name),
          style = SonanceStageTokens.type.title.copy(fontWeight = FontWeight.Bold),
          color = colors.inkPrimary,
        )
        Text(
          text = "Versi ${BuildConfig.VERSION_NAME} Stable ($buildArchLabel)",
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
        )
      }
    }

    StageActionButton(
      label =
        if (isChecking) stringResource(R.string.checking_update)
        else stringResource(R.string.check_updates_action),
      onClick = onCheckUpdates,
      enabled = !isChecking,
      modifier = Modifier.fillMaxWidth(),
      fillWidth = true,
      tone = StageButtonTone.Primary,
      leading = {
        if (isChecking) {
          CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = colors.inkMuted,
          )
        } else {
          Icon(
            painter = painterResource(R.drawable.update),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = colors.onAccent,
          )
        }
      },
    )
  }
}

@Composable
private fun AvailableUpdateSection(
  tag: String,
  size: String,
  description: String?,
  downloadedFile: File?,
  isDownloading: Boolean,
  downloadProgress: Float,
  downloadedBytes: Long,
  totalBytes: Long,
  onInstall: (File) -> Unit,
  onDownload: () -> Unit,
  onCancelDownload: () -> Unit,
) {
  val colors = SonanceStageTokens.colors

  StageSettingsGroup(
    title = stringResource(R.string.new_release),
    badge = size.takeIf { it.isNotBlank() }?.let { "$it MB" },
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .clip(SonanceStageTokens.shapes.row)
          .background(colors.sleeve)
          .border(1.dp, colors.accent.copy(alpha = 0.55f), SonanceStageTokens.shapes.row)
          .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text =
          if (tag.isNotBlank()) stringResource(R.string.update_version_available, tag)
          else stringResource(R.string.new_release),
        style = SonanceStageTokens.type.title.copy(fontWeight = FontWeight.Bold),
        color = colors.accent,
      )

      if (!description.isNullOrBlank()) {
        Text(
          text = parseSimpleMarkdown(description, colors.accent),
          style = SonanceStageTokens.type.body,
          color = colors.inkSecondary,
        )
      }

      when {
        downloadedFile != null ->
          StageActionButton(
            label = stringResource(R.string.install_now),
            onClick = { onInstall(downloadedFile) },
            modifier = Modifier.fillMaxWidth(),
            fillWidth = true,
            tone = StageButtonTone.Primary,
          )
        isDownloading ->
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val exactProgress = resolveExactProgress(downloadProgress, downloadedBytes, totalBytes)
            AnimatedDownloadProgressBar(
              progress = exactProgress,
              accentColor = colors.accent,
              trackColor = colors.border,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              val bytesText = formatByteProgress(downloadedBytes, totalBytes)
              val label =
                listOfNotNull(
                  if (exactProgress >= 0f)
                    stringResource(R.string.downloading_percent, progressToPercent(exactProgress))
                  else stringResource(R.string.downloading_update),
                  bytesText.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
              Text(
                text = label,
                style = SonanceStageTokens.type.caption,
                color = colors.inkSecondary,
                modifier = Modifier.weight(1f),
              )
              Spacer(Modifier.width(8.dp))
              StageActionButton(
                label = "Batal",
                onClick = onCancelDownload,
                tone = StageButtonTone.Danger,
              )
            }
          }
        else ->
          StageActionButton(
            label = stringResource(R.string.download_and_install),
            onClick = onDownload,
            modifier = Modifier.fillMaxWidth(),
            fillWidth = true,
            tone = StageButtonTone.Primary,
          )
      }
    }
  }
}

@Composable
private fun UpdatePreferencesSection(
  context: Context,
  onOpenChangelog: () -> Unit,
) {
  var autoUpdateEnabled by remember { mutableStateOf(getAutoUpdateCheckSetting(context)) }
  var updateNotificationsEnabled by remember {
    mutableStateOf(getUpdateNotificationsSetting(context))
  }

  StageSettingsGroup(title = stringResource(R.string.settings_and_notes)) {
    StageSettingsToggleRow(
      iconRes = R.drawable.sync,
      title = stringResource(R.string.auto_check_updates),
      subtitle = stringResource(R.string.auto_check_updates_desc),
      checked = autoUpdateEnabled,
      onCheckedChange = { enabled ->
        autoUpdateEnabled = enabled
        saveAutoUpdateCheckSetting(context, enabled)
      },
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.notification,
      title = stringResource(R.string.update_notifications),
      subtitle = stringResource(R.string.update_notifications_desc),
      checked = updateNotificationsEnabled,
      onCheckedChange = { enabled ->
        updateNotificationsEnabled = enabled
        saveUpdateNotificationsSetting(context, enabled)
      },
    )
    StageSettingsNavRow(
      iconRes = R.drawable.new_release,
      title = stringResource(R.string.release_notes),
      subtitle = stringResource(R.string.release_notes_desc),
      onClick = onOpenChangelog,
    )
  }
}
