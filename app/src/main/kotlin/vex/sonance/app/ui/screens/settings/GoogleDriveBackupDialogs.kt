package vex.sonance.app.ui.screens.settings

import java.text.DateFormat
import java.util.Date
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vex.sonance.app.BuildConfig
import vex.sonance.app.R
import vex.sonance.app.backup.AutoBackupManager
import vex.sonance.app.backup.DriveSyncPrompt
import vex.sonance.app.backup.GoogleDriveAccountState
import vex.sonance.app.backup.GoogleDriveSyncCoordinator
import vex.sonance.app.backup.LocalProgressSummary
import vex.sonance.app.ui.component.SonanceCard
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StagePill
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsNavRow
import vex.sonance.app.ui.component.StageSettingsToggleRow
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.component.StageTone
import vex.sonance.app.ui.theme.SonanceStageTokens

@Composable
fun GoogleDriveGlobalSyncDialogs(coordinator: GoogleDriveSyncCoordinator) {
  val uiState by coordinator.uiState.collectAsState()
  val colors = SonanceStageTokens.colors

  if (uiState.isBusy) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.54f)).clickable(
          enabled = true,
          onClick = {},
        ),
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier =
          Modifier.padding(horizontal = 32.dp)
            .clip(SonanceStageTokens.shapes.sleeve)
            .background(colors.elevated)
            .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.sleeve)
            .padding(24.dp),
      ) {
        CircularProgressIndicator(color = colors.accent, modifier = Modifier.size(32.dp))
        Text(
          text = uiState.busyLabel ?: stringResource(R.string.drive_sync_working),
          style = SonanceStageTokens.type.labelStrong,
          color = colors.inkPrimary,
        )
        TextButton(onClick = { coordinator.cancelBusyWaitingIfUnfinished() }) {
          Text(text = stringResource(android.R.string.cancel))
        }
      }
    }
  }

  val conflict = uiState.prompt as? DriveSyncPrompt.Conflict
  if (conflict != null) {
    val remote = conflict.remote
    val local = conflict.local
    val remoteTime =
      if (remote.modifiedTimeMs > 0L) formatBackupTimestamp(remote.modifiedTimeMs)
      else stringResource(R.string.unknown)
    AlertDialog(
      onDismissRequest = { coordinator.dismissPrompt() },
      title = { Text(text = stringResource(R.string.drive_conflict_title)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = stringResource(R.string.drive_conflict_desc),
            style = SonanceStageTokens.type.body,
            color = colors.inkSecondary,
          )
          SyncComparisonCard(
            title = stringResource(R.string.drive_conflict_remote_label),
            detail =
              "${remote.catName.ifBlank { "Miaw" }} · Lv.${remote.catLevel} (${remote.catXp} XP)\n$remoteTime",
          )
          SyncComparisonCard(
            title = stringResource(R.string.drive_conflict_local_label),
            detail = formatLocalSummaryText(local),
          )
        }
      },
      confirmButton = {
        StageActionButton(
          label = stringResource(R.string.drive_use_cloud_button),
          onClick = { coordinator.resolveConflictUseDrive() },
          tone = StageButtonTone.Primary,
          fillWidth = true,
        )
      },
      dismissButton = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedButton(
            onClick = { coordinator.resolveConflictUploadLocal() },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(text = stringResource(R.string.drive_keep_local_button))
          }
          TextButton(
            onClick = { coordinator.dismissPrompt() },
            modifier = Modifier.align(Alignment.End),
          ) {
            Text(text = stringResource(android.R.string.cancel))
          }
        }
      },
    )
  }
}

@Composable
private fun SyncComparisonCard(title: String, detail: String) {
  val colors = SonanceStageTokens.colors
  Column(
    verticalArrangement = Arrangement.spacedBy(4.dp),
    modifier =
      Modifier.fillMaxWidth()
        .clip(SonanceStageTokens.shapes.control)
        .background(colors.tray)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.control)
        .padding(12.dp),
  ) {
    Text(
      text = title,
      style = SonanceStageTokens.type.labelStrong,
      color = colors.accent,
    )
    Text(
      text = detail,
      style = SonanceStageTokens.type.caption,
      color = colors.inkPrimary,
    )
  }
}

private enum class AccountCardPendingAction {
  BACKUP_NOW,
  RESTORE_NOW,
}

private enum class DriveSectionPendingAction {
  ENABLE_AUTO,
  DISABLE_AUTO,
  SYNC_NOW,
  RESTORE_NOW,
  SIGN_OUT,
}

private enum class LocalSectionPendingAction {
  ENABLE_AUTO,
  DISABLE_AUTO,
  BACKUP_NOW,
  RESTORE_NOW,
}

@Composable
private fun BackupActionConfirmDialog(
  title: String,
  message: String,
  confirmLabel: String,
  destructive: Boolean = false,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(text = title) },
    text = {
      Text(
        text = message,
        style = SonanceStageTokens.type.body,
        color = colors.inkSecondary,
      )
    },
    confirmButton = {
      StageActionButton(
        label = confirmLabel,
        onClick = {
          onDismiss()
          onConfirm()
        },
        tone = if (destructive) StageButtonTone.Danger else StageButtonTone.Primary,
      )
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(text = stringResource(android.R.string.cancel))
      }
    },
  )
}

@Composable
internal fun SonanceAccountBackupCard(
  @DrawableRes activeIconPreviewRes: Int,
  accountState: GoogleDriveAccountState,
  uiState: vex.sonance.app.backup.DriveSyncUiState,
  onSignInClick: () -> Unit,
  onSyncNowClick: () -> Unit,
  onRestoreClick: () -> Unit,
  onManageClick: () -> Unit,
  onDismissStatus: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val isConnected = accountState.isSignedIn && !accountState.needsReauth
  val iconBoxShape = RoundedCornerShape(14.dp)
  var pendingCardAction by remember { mutableStateOf<AccountCardPendingAction?>(null) }

  SonanceCard(modifier = modifier) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier =
          Modifier.fillMaxWidth().clip(SonanceStageTokens.shapes.control).clickable(
            role = Role.Button,
            onClick = onManageClick,
          ),
      ) {
        Box(
          modifier =
            Modifier.size(50.dp)
              .clip(iconBoxShape)
              .background(Color(0xFF0A0A0D))
              .border(1.dp, colors.borderStrong, iconBoxShape)
        ) {
          Image(
            painter = painterResource(activeIconPreviewRes),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = stringResource(R.string.sonance_auto_backup_card_title),
              style = SonanceStageTokens.type.stageHeadline,
              color = colors.inkPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (isConnected) {
              StagePill(
                text = stringResource(R.string.status_active).uppercase(),
                tone = StageTone.Success,
              )
            }
          }

          if (isConnected) {
            val identityLabel =
              accountState.accountEmail.ifBlank {
                accountState.accountName.ifBlank { "Google Account" }
              }
            val syncTimeLabel =
              if (accountState.lastDriveSyncMs > 0L) {
                stringResource(
                  R.string.auto_backup_last_time,
                  formatBackupTimestamp(accountState.lastDriveSyncMs),
                )
              } else {
                stringResource(R.string.drive_not_synced_yet)
              }
            val catSummary =
              if (accountState.lastRemoteCatLevel > 0) {
                " · ${accountState.lastRemoteCatName.ifBlank { "Miaw" }} Lv.${accountState.lastRemoteCatLevel}"
              } else {
                ""
              }
            Text(
              text = "$identityLabel\n$syncTimeLabel$catSummary",
              style = SonanceStageTokens.type.caption,
              color = colors.inkSecondary,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          } else {
            Text(
              text = stringResource(R.string.sonance_auto_backup_card_desc),
              style = SonanceStageTokens.type.body,
              color = colors.inkSecondary,
            )
          }
        }

        Icon(
          painter = painterResource(R.drawable.navigate_next),
          contentDescription = stringResource(R.string.backup_restore),
          tint = colors.inkMuted,
          modifier = Modifier.size(16.dp).align(Alignment.Top).padding(top = 2.dp),
        )
      }

      if (!isConnected) {
        GoogleSignInPillButton(
          label =
            if (accountState.needsReauth) stringResource(R.string.drive_reauth_title)
            else stringResource(R.string.drive_login_button),
          onClick = {
            if (accountState.effectiveClientId.isBlank()) {
              onManageClick()
            } else {
              onSignInClick()
            }
          },
        )
      } else {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          StageActionButton(
            label = stringResource(R.string.action_restore),
            onClick = { pendingCardAction = AccountCardPendingAction.RESTORE_NOW },
            tone = StageButtonTone.Secondary,
            leadingIconRes = R.drawable.restore,
            minHeight = 42.dp,
            modifier = Modifier.weight(1f),
          )
          StageActionButton(
            label = stringResource(R.string.action_backup_now),
            onClick = { pendingCardAction = AccountCardPendingAction.BACKUP_NOW },
            tone = StageButtonTone.Primary,
            leadingIconRes = R.drawable.backup,
            minHeight = 42.dp,
            modifier = Modifier.weight(1f),
          )
        }
      }

      if (!uiState.statusMessage.isNullOrBlank()) {
        StageStatusStrip(
          message = uiState.statusMessage,
          isError = uiState.isError,
          modifier = Modifier.fillMaxWidth().clickable { onDismissStatus() },
        )
      }
    }
  }

  when (pendingCardAction) {
    AccountCardPendingAction.BACKUP_NOW -> {
      BackupActionConfirmDialog(
        title = stringResource(R.string.backup_confirm_drive_now_title),
        message = stringResource(R.string.backup_confirm_drive_now_desc),
        confirmLabel = stringResource(R.string.action_backup_now),
        onConfirm = onSyncNowClick,
        onDismiss = { pendingCardAction = null },
      )
    }
    AccountCardPendingAction.RESTORE_NOW -> {
      BackupActionConfirmDialog(
        title = stringResource(R.string.backup_confirm_drive_restore_title),
        message = stringResource(R.string.backup_confirm_drive_restore_desc),
        confirmLabel = stringResource(R.string.action_restore),
        destructive = true,
        onConfirm = onRestoreClick,
        onDismiss = { pendingCardAction = null },
      )
    }
    null -> Unit
  }
}

@Composable
private fun GoogleSignInPillButton(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = CircleShape,
    color = Color.White,
    border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.08f)),
    modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
      Image(
        painter = painterResource(R.drawable.ic_google_g),
        contentDescription = null,
        modifier = Modifier.size(20.dp),
      )
      Spacer(Modifier.width(10.dp))
      Text(
        text = label,
        style =
          SonanceStageTokens.type.labelStrong.copy(
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
          ),
        color = Color(0xFF141416),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
internal fun GoogleDriveAutoBackupSection(
  accountState: GoogleDriveAccountState,
  uiState: vex.sonance.app.backup.DriveSyncUiState,
  onSaveClientId: (String) -> Unit,
  onSignInClick: (String?) -> Unit,
  onToggleAutoBackup: (Boolean) -> Unit,
  onSyncNowClick: () -> Unit,
  onRestoreClick: () -> Unit,
  onSignOutClick: () -> Unit,
  onDismissStatus: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  var clientIdDraft by rememberSaveable { mutableStateOf(accountState.customClientId) }
  var showClientSetup by rememberSaveable {
    mutableStateOf(accountState.effectiveClientId.isBlank())
  }
  var pendingDriveAction by remember { mutableStateOf<DriveSectionPendingAction?>(null) }
  LaunchedEffect(accountState.customClientId) {
    if (accountState.customClientId.isNotBlank() && clientIdDraft.isBlank()) {
      clientIdDraft = accountState.customClientId
    }
  }

  StageSettingsGroup(title = stringResource(R.string.drive_backup_section)) {
    if (!accountState.isSignedIn || accountState.needsReauth) {
      Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(40.dp)
                .clip(CircleShape)
                .background(colors.tray)
                .border(1.dp, colors.border, CircleShape),
          ) {
            Icon(
              painter = painterResource(R.drawable.cloud),
              contentDescription = null,
              tint = colors.accent,
              modifier = Modifier.size(20.dp),
            )
          }
          Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
            Text(
              text =
                if (accountState.needsReauth) stringResource(R.string.drive_reauth_title)
                else stringResource(R.string.drive_login_title),
              style = SonanceStageTokens.type.labelStrong,
              color = colors.inkPrimary,
            )
            Text(
              text = stringResource(R.string.drive_login_desc),
              style = SonanceStageTokens.type.caption,
              color = colors.inkSecondary,
            )
          }
        }

        if (showClientSetup || accountState.effectiveClientId.isBlank()) {
          OutlinedTextField(
            value = clientIdDraft,
            onValueChange = { clientIdDraft = it },
            label = { Text(text = stringResource(R.string.drive_client_id_label)) },
            placeholder = { Text(text = "1234567890-xxxx.apps.googleusercontent.com") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Text(
            text = stringResource(R.string.drive_client_id_hint),
            style = SonanceStageTokens.type.caption,
            color = colors.inkMuted,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            OutlinedButton(
              onClick = {
                onSaveClientId(clientIdDraft)
                if (clientIdDraft.isNotBlank()) showClientSetup = false
              },
              modifier = Modifier.weight(1f),
            ) {
              Text(text = stringResource(R.string.save))
            }
            StageActionButton(
              label = stringResource(R.string.drive_login_button),
              onClick = { onSignInClick(clientIdDraft.takeIf { it.isNotBlank() }) },
              tone = StageButtonTone.Primary,
              enabled = (clientIdDraft.ifBlank { accountState.effectiveClientId }).isNotBlank(),
              leadingIconRes = R.drawable.cloud,
              modifier = Modifier.weight(1.3f),
            )
          }
        } else {
          StageActionButton(
            label = stringResource(R.string.drive_login_button),
            onClick = { onSignInClick(null) },
            tone = StageButtonTone.Primary,
            leadingIconRes = R.drawable.cloud,
            fillWidth = true,
          )
          if (BuildConfig.GOOGLE_DRIVE_CLIENT_ID.isBlank()) {
            Text(
              text = stringResource(R.string.drive_configure_client_id),
              style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.SemiBold),
              color = colors.accent,
              modifier =
                Modifier.clickable(role = Role.Button) { showClientSetup = true }.padding(vertical = 4.dp),
            )
          }
        }
      }
    } else {
      val identityLabel =
        accountState.accountEmail.ifBlank { accountState.accountName.ifBlank { "Google Account" } }
      val syncTimeLabel =
        if (accountState.lastDriveSyncMs > 0L) {
          stringResource(R.string.auto_backup_last_time, formatBackupTimestamp(accountState.lastDriveSyncMs))
        } else {
          stringResource(R.string.drive_not_synced_yet)
        }
      val remoteCatSummary =
        if (accountState.lastRemoteCatLevel > 0) {
          " · ${accountState.lastRemoteCatName.ifBlank { "Miaw" }} Lv.${accountState.lastRemoteCatLevel}"
        } else {
          ""
        }

      StageSettingsNavRow(
        iconRes = R.drawable.cloud,
        title = identityLabel,
        subtitle = "$syncTimeLabel$remoteCatSummary",
        valueBadge = stringResource(R.string.status_active).uppercase(),
        onClick = { pendingDriveAction = DriveSectionPendingAction.SYNC_NOW },
      )
      StageSettingsToggleRow(
        iconRes = R.drawable.sync,
        title = stringResource(R.string.drive_auto_backup_toggle),
        subtitle = stringResource(R.string.drive_auto_backup_toggle_desc),
        checked = accountState.driveAutoBackupEnabled,
        onCheckedChange = { wantEnabled ->
          pendingDriveAction =
            if (wantEnabled) DriveSectionPendingAction.ENABLE_AUTO
            else DriveSectionPendingAction.DISABLE_AUTO
        },
      )
      StageSettingsNavRow(
        iconRes = R.drawable.backup,
        title = stringResource(R.string.drive_sync_now),
        subtitle = stringResource(R.string.drive_sync_now_desc),
        valueBadge = stringResource(R.string.action_sync_now),
        onClick = { pendingDriveAction = DriveSectionPendingAction.SYNC_NOW },
      )
      StageSettingsNavRow(
        iconRes = R.drawable.restore,
        title = stringResource(R.string.drive_restore_now),
        subtitle = stringResource(R.string.drive_restore_now_desc),
        valueBadge = stringResource(R.string.action_restore),
        onClick = { pendingDriveAction = DriveSectionPendingAction.RESTORE_NOW },
      )
      StageSettingsNavRow(
        iconRes = R.drawable.logout,
        title = stringResource(R.string.drive_sign_out),
        subtitle = stringResource(R.string.drive_sign_out_desc),
        onClick = { pendingDriveAction = DriveSectionPendingAction.SIGN_OUT },
      )
    }

    if (!uiState.statusMessage.isNullOrBlank()) {
      Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
        StageStatusStrip(
          message = uiState.statusMessage,
          isError = uiState.isError,
          modifier = Modifier.fillMaxWidth().clickable { onDismissStatus() },
        )
      }
    }
  }

  when (pendingDriveAction) {
    DriveSectionPendingAction.ENABLE_AUTO -> {
      BackupActionConfirmDialog(
        title = stringResource(R.string.backup_confirm_drive_auto_enable_title),
        message = stringResource(R.string.backup_confirm_drive_auto_enable_desc),
        confirmLabel = stringResource(R.string.action_enable),
        onConfirm = { onToggleAutoBackup(true) },
        onDismiss = { pendingDriveAction = null },
      )
    }
    DriveSectionPendingAction.DISABLE_AUTO -> {
      BackupActionConfirmDialog(
        title = stringResource(R.string.backup_confirm_drive_auto_disable_title),
        message = stringResource(R.string.backup_confirm_drive_auto_disable_desc),
        confirmLabel = stringResource(R.string.action_disable),
        destructive = true,
        onConfirm = { onToggleAutoBackup(false) },
        onDismiss = { pendingDriveAction = null },
      )
    }
    DriveSectionPendingAction.SYNC_NOW -> {
      BackupActionConfirmDialog(
        title = stringResource(R.string.backup_confirm_drive_now_title),
        message = stringResource(R.string.backup_confirm_drive_now_desc),
        confirmLabel = stringResource(R.string.action_sync_now),
        onConfirm = onSyncNowClick,
        onDismiss = { pendingDriveAction = null },
      )
    }
    DriveSectionPendingAction.RESTORE_NOW -> {
      BackupActionConfirmDialog(
        title = stringResource(R.string.backup_confirm_drive_restore_title),
        message = stringResource(R.string.backup_confirm_drive_restore_desc),
        confirmLabel = stringResource(R.string.action_restore),
        destructive = true,
        onConfirm = onRestoreClick,
        onDismiss = { pendingDriveAction = null },
      )
    }
    DriveSectionPendingAction.SIGN_OUT -> {
      BackupActionConfirmDialog(
        title = stringResource(R.string.backup_confirm_drive_sign_out_title),
        message = stringResource(R.string.backup_confirm_drive_sign_out_desc),
        confirmLabel = stringResource(R.string.disconnect),
        destructive = true,
        onConfirm = onSignOutClick,
        onDismiss = { pendingDriveAction = null },
      )
    }
    null -> Unit
  }
}

@Composable
internal fun LocalAutoBackupSection(
  enabled: Boolean,
  directoryUri: String,
  lastBackupMs: Long,
  hasAutoFileReady: Boolean,
  onToggleEnabled: (Boolean) -> Unit,
  onPickFolderClick: () -> Unit,
  onBackupNowClick: () -> Unit,
  onRestoreAutoFileClick: () -> Unit,
) {
  val folderLabel =
    remember(directoryUri) { AutoBackupManager.formatEffectiveFolderLabel(directoryUri) }
  val lastTimeText =
    if (lastBackupMs > 0L) {
      stringResource(R.string.auto_backup_last_time, formatBackupTimestamp(lastBackupMs))
    } else {
      stringResource(R.string.auto_backup_never)
    }
  var pendingLocalAction by remember { mutableStateOf<LocalSectionPendingAction?>(null) }

  StageSettingsGroup(title = stringResource(R.string.auto_backup_local_section)) {
    StageSettingsToggleRow(
      iconRes = R.drawable.backup,
      title = stringResource(R.string.auto_backup_local_toggle),
      subtitle = stringResource(R.string.auto_backup_local_toggle_desc),
      checked = enabled,
      onCheckedChange = { wantEnabled ->
        pendingLocalAction =
          if (wantEnabled) LocalSectionPendingAction.ENABLE_AUTO
          else LocalSectionPendingAction.DISABLE_AUTO
      },
    )
    StageSettingsNavRow(
      iconRes = R.drawable.folder_managed,
      title = stringResource(R.string.auto_backup_folder),
      subtitle =
        if (folderLabel.isBlank()) stringResource(R.string.not_set)
        else "$folderLabel · $lastTimeText",
      valueBadge = stringResource(R.string.action_change),
      onClick = onPickFolderClick,
    )
    if (enabled && folderLabel.isNotBlank()) {
      StageSettingsNavRow(
        iconRes = R.drawable.sync,
        title = stringResource(R.string.auto_backup_now),
        subtitle = AutoBackupManager.AUTO_BACKUP_FILENAME,
        valueBadge = stringResource(R.string.action_export),
        onClick = { pendingLocalAction = LocalSectionPendingAction.BACKUP_NOW },
      )
    }
    if (hasAutoFileReady) {
      StageSettingsNavRow(
        iconRes = R.drawable.restore,
        title = stringResource(R.string.auto_backup_restore_latest),
        subtitle = lastTimeText,
        valueBadge = stringResource(R.string.action_restore),
        onClick = { pendingLocalAction = LocalSectionPendingAction.RESTORE_NOW },
      )
    }
  }

  when (pendingLocalAction) {
    LocalSectionPendingAction.ENABLE_AUTO -> {
      BackupActionConfirmDialog(
        title = stringResource(R.string.backup_confirm_local_auto_enable_title),
        message = stringResource(R.string.backup_confirm_local_auto_enable_desc),
        confirmLabel = stringResource(R.string.action_enable),
        onConfirm = { onToggleEnabled(true) },
        onDismiss = { pendingLocalAction = null },
      )
    }
    LocalSectionPendingAction.DISABLE_AUTO -> {
      BackupActionConfirmDialog(
        title = stringResource(R.string.backup_confirm_local_auto_disable_title),
        message = stringResource(R.string.backup_confirm_local_auto_disable_desc),
        confirmLabel = stringResource(R.string.action_disable),
        destructive = true,
        onConfirm = { onToggleEnabled(false) },
        onDismiss = { pendingLocalAction = null },
      )
    }
    LocalSectionPendingAction.BACKUP_NOW -> {
      BackupActionConfirmDialog(
        title = stringResource(R.string.backup_confirm_local_now_title),
        message =
          stringResource(R.string.backup_confirm_local_now_desc, AutoBackupManager.AUTO_BACKUP_FILENAME),
        confirmLabel = stringResource(R.string.action_backup_now),
        onConfirm = onBackupNowClick,
        onDismiss = { pendingLocalAction = null },
      )
    }
    LocalSectionPendingAction.RESTORE_NOW -> {
      BackupActionConfirmDialog(
        title = stringResource(R.string.backup_confirm_local_restore_title),
        message = stringResource(R.string.backup_confirm_local_restore_desc),
        confirmLabel = stringResource(R.string.action_restore),
        destructive = true,
        onConfirm = onRestoreAutoFileClick,
        onDismiss = { pendingLocalAction = null },
      )
    }
    null -> Unit
  }
}

private fun formatBackupTimestamp(epochMs: Long): String =
  DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(epochMs))

private fun formatLocalSummaryText(summary: LocalProgressSummary): String =
  "${summary.catName} · Lv.${summary.catLevel} (${summary.catXp} XP)\n${summary.songCount} lagu · ${summary.playlistCount} playlist"
