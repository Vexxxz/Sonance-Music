/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.screens.settings.integrations

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import kotlinx.coroutines.flow.collectLatest
import vex.sonance.app.R
import vex.sonance.app.constants.ListenTogetherAutoApprovalKey
import vex.sonance.app.constants.ListenTogetherServerUrlKey
import vex.sonance.app.constants.ListenTogetherUsernameKey
import vex.sonance.app.listentogether.ListenTogetherEvent
import vex.sonance.app.listentogether.ListenTogetherServer
import vex.sonance.app.listentogether.ListenTogetherServers
import vex.sonance.app.listentogether.LogEntry
import vex.sonance.app.listentogether.LogLevel
import vex.sonance.app.listentogether.RoomRole
import vex.sonance.app.ui.component.DefaultDialog
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageInputField
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsNavRow
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.component.StageSettingsToggleRow
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.ListenTogetherViewModel

private const val ROOM_CODE_LENGTH = 8

private enum class ListenTogetherDialog {
  SERVER_URL,
  USERNAME,
  CREATE_ROOM,
  JOIN_ROOM,
  LOGS,
  BLOCKED_USERS,
}

/** Settings screen for Listen Together room preferences, blocked users, and session diagnostics. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListenTogetherSettings(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
  viewModel: ListenTogetherViewModel = hiltViewModel(),
  highlightKey: String? = null,
) {
  val context = LocalContext.current
  val highlightMatch = highlightKey?.lowercase()

  val roomState by viewModel.roomState.collectAsState()
  val role by viewModel.role.collectAsState()
  val logs by viewModel.logs.collectAsState()
  val blockedUsernames by viewModel.blockedUsernames.collectAsState()
  val servers by ListenTogetherServers.serversFlow.collectAsState()

  var serverUrl by
    rememberPreference(ListenTogetherServerUrlKey, ListenTogetherServers.defaultServerUrl)
  var username by rememberPreference(ListenTogetherUsernameKey, "")
  var autoApproval by rememberPreference(ListenTogetherAutoApprovalKey, false)

  var activeDialog by rememberSaveable { mutableStateOf<ListenTogetherDialog?>(null) }
  var roomCodeInput by rememberSaveable { mutableStateOf("") }

  LaunchedEffect(Unit) {
    viewModel.events.collectLatest { event -> handleListenTogetherEvent(context, event) }
  }

  ListenTogetherDialogs(
    activeDialog = activeDialog,
    servers = servers,
    serverUrl = serverUrl,
    username = username,
    roomCodeInput = roomCodeInput,
    logs = logs,
    blockedUsernames = blockedUsernames,
    onRoomCodeChange = { roomCodeInput = it },
    onSelectServerUrl = {
      serverUrl = it
      activeDialog = null
    },
    onSaveUsername = {
      username = it
      activeDialog = null
    },
    onCreateRoom = { chosenUsername ->
      username = chosenUsername
      viewModel.createRoom(chosenUsername)
      activeDialog = null
    },
    onJoinRoom = { chosenUsername, code ->
      username = chosenUsername
      viewModel.joinRoom(code, chosenUsername)
      roomCodeInput = ""
      activeDialog = null
    },
    onClearLogs = viewModel::clearLogs,
    onUnblockUser = viewModel::unblockUser,
    onDismiss = { activeDialog = null },
  )

  val canEditApproval = roomState == null || role != RoomRole.GUEST

  StageSettingsScaffold(
    kicker = stringResource(R.string.listen_together),
    title = stringResource(R.string.listen_together),
    navController = navController,
  ) {
    StageSettingsGroup(title = stringResource(R.string.settings)) {
      StageSettingsNavRow(
        iconRes = R.drawable.person,
        title = stringResource(R.string.listen_together_blocked_users),
        subtitle =
          if (blockedUsernames.isNotEmpty()) {
            stringResource(R.string.listen_together_blocked_users_count, blockedUsernames.size)
          } else {
            stringResource(R.string.listen_together_no_blocked_users)
          },
        valueBadge = blockedUsernames.size.takeIf { it > 0 }?.toString(),
        enabled = blockedUsernames.isNotEmpty(),
        onClick = {
          if (blockedUsernames.isNotEmpty()) {
            activeDialog = ListenTogetherDialog.BLOCKED_USERS
          }
        },
      )

      StageSettingsNavRow(
        iconRes = R.drawable.person,
        title = stringResource(R.string.listen_together_username),
        subtitle = username.ifEmpty { stringResource(R.string.not_set) },
        selected = highlightMatch?.contains("username") == true,
        onClick = {
          if (roomState == null) {
            activeDialog = ListenTogetherDialog.USERNAME
          } else {
            Toast.makeText(
                context,
                context.getString(R.string.listen_together_cannot_edit_username_in_room),
                Toast.LENGTH_SHORT,
              )
              .show()
          }
        },
      )

      StageSettingsToggleRow(
        iconRes = R.drawable.done,
        title = stringResource(R.string.listen_together_auto_approval),
        subtitle = stringResource(R.string.listen_together_auto_approval_desc),
        checked = autoApproval,
        onCheckedChange = { autoApproval = it },
        enabled = canEditApproval,
      )
    }
  }
}

@Composable
private fun ListenTogetherDialogs(
  activeDialog: ListenTogetherDialog?,
  servers: List<ListenTogetherServer>,
  serverUrl: String,
  username: String,
  roomCodeInput: String,
  logs: List<LogEntry>,
  blockedUsernames: Set<String>,
  onRoomCodeChange: (String) -> Unit,
  onSelectServerUrl: (String) -> Unit,
  onSaveUsername: (String) -> Unit,
  onCreateRoom: (String) -> Unit,
  onJoinRoom: (String, String) -> Unit,
  onClearLogs: () -> Unit,
  onUnblockUser: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  when (activeDialog) {
    ListenTogetherDialog.SERVER_URL ->
      ServerChooserDialog(
        servers = servers,
        currentUrl = serverUrl,
        onSelect = { onSelectServerUrl(it.url) },
        onUseCustom = onSelectServerUrl,
        onDismiss = onDismiss,
      )
    ListenTogetherDialog.USERNAME ->
      UsernameDialog(initialUsername = username, onSave = onSaveUsername, onDismiss = onDismiss)
    ListenTogetherDialog.CREATE_ROOM ->
      CreateRoomDialog(initialUsername = username, onCreate = onCreateRoom, onDismiss = onDismiss)
    ListenTogetherDialog.JOIN_ROOM ->
      JoinRoomDialog(
        initialUsername = username,
        roomCodeInput = roomCodeInput,
        onRoomCodeChange = onRoomCodeChange,
        onJoin = onJoinRoom,
        onDismiss = onDismiss,
      )
    ListenTogetherDialog.LOGS ->
      LogsDialog(logs = logs, onClear = onClearLogs, onDismiss = onDismiss)
    ListenTogetherDialog.BLOCKED_USERS ->
      BlockedUsersDialog(
        blockedUsernames = blockedUsernames,
        onUnblock = onUnblockUser,
        onDismiss = onDismiss,
      )
    null -> Unit
  }
}

@Composable
private fun UsernameDialog(
  initialUsername: String,
  onSave: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  var tempUsername by rememberSaveable(initialUsername) { mutableStateOf(initialUsername) }

  DefaultDialog(
    onDismiss = onDismiss,
    icon = {
      Icon(
        painterResource(R.drawable.person),
        contentDescription = null,
        tint = colors.accent,
      )
    },
    title = {
      Text(
        text = stringResource(R.string.listen_together_username),
        style = SonanceStageTokens.type.title.copy(fontSize = 18.sp),
        color = colors.inkPrimary,
      )
    },
    buttons = {
      StageActionButton(
        label = stringResource(R.string.reset),
        onClick = { onSave("") },
        tone = StageButtonTone.Ghost,
      )
      Spacer(modifier = Modifier.width(8.dp))
      StageActionButton(
        label = stringResource(android.R.string.ok),
        onClick = { onSave(tempUsername.trim()) },
        tone = StageButtonTone.Primary,
      )
    },
  ) {
    StageInputField(
      value = tempUsername,
      onValueChange = { tempUsername = it },
      placeholder = stringResource(R.string.listen_together_username),
      leadingIcon = {
        Icon(
          painterResource(R.drawable.person),
          contentDescription = null,
          tint = colors.inkSecondary,
          modifier = Modifier.size(18.dp),
        )
      },
      trailingIcon =
        if (tempUsername.isNotBlank()) {
          {
            StageKeyButton(onClick = { tempUsername = "" }, size = 28.dp) {
              Icon(
                painterResource(R.drawable.close),
                contentDescription = null,
                modifier = Modifier.size(15.dp),
              )
            }
          }
        } else null,
      singleLine = true,
    )
  }
}

@Composable
private fun CreateRoomDialog(
  initialUsername: String,
  onCreate: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val context = LocalContext.current
  var createUsername by rememberSaveable(initialUsername) { mutableStateOf(initialUsername) }
  val trimmed = createUsername.trim()

  DefaultDialog(
    onDismiss = onDismiss,
    icon = {
      Icon(painterResource(R.drawable.add), contentDescription = null, tint = colors.accent)
    },
    title = {
      Text(
        text = stringResource(R.string.listen_together_create_room),
        style = SonanceStageTokens.type.title.copy(fontSize = 18.sp),
        color = colors.inkPrimary,
      )
    },
    buttons = {
      StageActionButton(
        label = stringResource(android.R.string.cancel),
        onClick = onDismiss,
        tone = StageButtonTone.Ghost,
      )
      Spacer(modifier = Modifier.width(8.dp))
      StageActionButton(
        label = stringResource(R.string.create),
        onClick = {
          if (trimmed.isNotBlank()) {
            onCreate(trimmed)
          } else {
            Toast.makeText(context, R.string.error_username_empty, Toast.LENGTH_SHORT).show()
          }
        },
        enabled = trimmed.isNotBlank(),
        tone = StageButtonTone.Primary,
      )
    },
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text(
        text = stringResource(R.string.listen_together_create_room_desc),
        style = SonanceStageTokens.type.body,
        color = colors.inkSecondary,
      )
      StageInputField(
        value = createUsername,
        onValueChange = { createUsername = it },
        placeholder = stringResource(R.string.listen_together_username),
        leadingIcon = {
          Icon(
            painterResource(R.drawable.person),
            contentDescription = null,
            tint = colors.inkSecondary,
            modifier = Modifier.size(18.dp),
          )
        },
        singleLine = true,
      )
    }
  }
}

@Composable
private fun JoinRoomDialog(
  initialUsername: String,
  roomCodeInput: String,
  onRoomCodeChange: (String) -> Unit,
  onJoin: (username: String, roomCode: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val context = LocalContext.current
  var joinUsername by rememberSaveable(initialUsername) { mutableStateOf(initialUsername) }
  val trimmed = joinUsername.trim()
  val canJoin = trimmed.isNotBlank() && roomCodeInput.length == ROOM_CODE_LENGTH

  DefaultDialog(
    onDismiss = onDismiss,
    icon = {
      Icon(painterResource(R.drawable.group_add), contentDescription = null, tint = colors.accent)
    },
    title = {
      Text(
        text = stringResource(R.string.listen_together_join_room),
        style = SonanceStageTokens.type.title.copy(fontSize = 18.sp),
        color = colors.inkPrimary,
      )
    },
    buttons = {
      StageActionButton(
        label = stringResource(android.R.string.cancel),
        onClick = onDismiss,
        tone = StageButtonTone.Ghost,
      )
      Spacer(modifier = Modifier.width(8.dp))
      StageActionButton(
        label = stringResource(R.string.join),
        onClick = {
          if (canJoin) {
            onJoin(trimmed, roomCodeInput)
          } else {
            Toast.makeText(context, R.string.error_username_empty, Toast.LENGTH_SHORT).show()
          }
        },
        enabled = canJoin,
        tone = StageButtonTone.Primary,
      )
    },
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      StageInputField(
        value = joinUsername,
        onValueChange = { joinUsername = it },
        placeholder = stringResource(R.string.listen_together_username),
        leadingIcon = {
          Icon(
            painterResource(R.drawable.person),
            contentDescription = null,
            tint = colors.inkSecondary,
            modifier = Modifier.size(18.dp),
          )
        },
        singleLine = true,
      )
      StageInputField(
        value = roomCodeInput,
        onValueChange = { raw ->
          onRoomCodeChange(raw.uppercase().filter(Char::isLetterOrDigit).take(ROOM_CODE_LENGTH))
        },
        placeholder = stringResource(R.string.listen_together_room_code),
        leadingIcon = {
          Icon(
            painterResource(R.drawable.key),
            contentDescription = null,
            tint = colors.inkSecondary,
            modifier = Modifier.size(18.dp),
          )
        },
        singleLine = true,
      )
    }
  }
}

/** Displays scrollable Listen Together session logs with copy and clear actions. */
@Composable
fun LogsDialog(logs: List<LogEntry>, onClear: () -> Unit, onDismiss: () -> Unit) {
  val colors = SonanceStageTokens.colors
  val listState = rememberLazyListState()
  val context = LocalContext.current

  LaunchedEffect(logs.size) {
    if (logs.isNotEmpty()) listState.animateScrollToItem(logs.size - 1)
  }

  DefaultDialog(
    onDismiss = onDismiss,
    icon = {
      Icon(painterResource(R.drawable.bug_report), contentDescription = null, tint = colors.accent)
    },
    title = {
      Text(
        text = stringResource(R.string.listen_together_logs),
        style = SonanceStageTokens.type.title.copy(fontSize = 18.sp),
        color = colors.inkPrimary,
      )
    },
    buttons = {
      StageActionButton(
        label = stringResource(R.string.copy),
        onClick = { copyLogsToClipboard(context, logs) },
        enabled = logs.isNotEmpty(),
        tone = StageButtonTone.Ghost,
      )
      StageActionButton(
        label = stringResource(R.string.clear),
        onClick = onClear,
        tone = StageButtonTone.Danger,
      )
      Spacer(modifier = Modifier.width(6.dp))
      StageActionButton(
        label = stringResource(android.R.string.ok),
        onClick = onDismiss,
        tone = StageButtonTone.Primary,
      )
    },
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(340.dp)
          .clip(SonanceStageTokens.shapes.control)
          .background(colors.tray)
          .border(1.dp, colors.border, SonanceStageTokens.shapes.control)
          .padding(10.dp),
    ) {
      if (logs.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text(
            text = stringResource(R.string.listen_together_no_logs),
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
          )
        }
      } else {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
          items(logs) { log -> LogEntryItem(log) }
        }
      }
    }
  }
}

@Composable
private fun ServerChooserDialog(
  servers: List<ListenTogetherServer>,
  currentUrl: String,
  onSelect: (ListenTogetherServer) -> Unit,
  onUseCustom: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  var customUrl by rememberSaveable(currentUrl) { mutableStateOf(currentUrl) }
  val trimmedCustomUrl = customUrl.trim()

  DefaultDialog(
    onDismiss = onDismiss,
    icon = {
      Icon(painterResource(R.drawable.cloud), contentDescription = null, tint = colors.accent)
    },
    title = {
      Text(
        text = stringResource(R.string.listen_together_choose_server),
        style = SonanceStageTokens.type.title.copy(fontSize = 18.sp),
        color = colors.inkPrimary,
      )
    },
    buttons = {
      StageActionButton(
        label = stringResource(android.R.string.cancel),
        onClick = onDismiss,
        tone = StageButtonTone.Ghost,
      )
    },
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      servers.forEach { server ->
        ServerOptionCard(
          server = server,
          isSelected = server.url == currentUrl,
          onClick = { onSelect(server) },
        )
      }

      HorizontalDivider(color = colors.border)

      Text(
        text = stringResource(R.string.listen_together_custom_server),
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
      )
      StageInputField(
        value = customUrl,
        onValueChange = { customUrl = it },
        placeholder = stringResource(R.string.listen_together_server_url),
        leadingIcon = {
          Icon(
            painterResource(R.drawable.link),
            contentDescription = null,
            tint = colors.inkSecondary,
            modifier = Modifier.size(18.dp),
          )
        },
        singleLine = true,
      )
      StageActionButton(
        label = stringResource(R.string.listen_together_use_custom_server),
        onClick = { onUseCustom(trimmedCustomUrl) },
        enabled = trimmedCustomUrl.isNotBlank(),
        modifier = Modifier.fillMaxWidth(),
        fillWidth = true,
        tone = StageButtonTone.Primary,
      )
    }
  }
}

@Composable
private fun ServerOptionCard(
  server: ListenTogetherServer,
  isSelected: Boolean,
  onClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  StageSurfaceRow(
    onClick = onClick,
    selected = isSelected,
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = server.name,
        style = SonanceStageTokens.type.labelStrong,
        color = if (isSelected) colors.accent else colors.inkPrimary,
      )
      Text(
        text = "${server.location} - ${server.operator}",
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
      )
      Text(
        text = server.url,
        style = SonanceStageTokens.type.microTag,
        color = colors.inkMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    if (isSelected) {
      Icon(
        painter = painterResource(R.drawable.done),
        contentDescription = null,
        tint = colors.accent,
      )
    }
  }
}

/** Renders a single formatted log line with timestamp, severity badge, and optional details. */
@Composable
fun LogEntryItem(log: LogEntry) {
  val colors = SonanceStageTokens.colors
  Column(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
      Text(
        text = log.timestamp,
        style = SonanceStageTokens.type.microTag.copy(fontFamily = FontFamily.Monospace),
        color = colors.inkMuted,
      )
      Spacer(modifier = Modifier.width(8.dp))
      LogLevelBadge(level = log.level)
    }

    Text(
      text = log.message,
      style = SonanceStageTokens.type.caption.copy(fontFamily = FontFamily.Monospace),
      color = colors.inkPrimary,
    )
    log.details?.let { details ->
      Text(
        text = details,
        style = SonanceStageTokens.type.microTag.copy(fontFamily = FontFamily.Monospace),
        color = colors.inkSecondary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun LogLevelBadge(level: LogLevel) {
  val colors = SonanceStageTokens.colors
  val (containerColor, contentColor) =
    when (level) {
      LogLevel.ERROR -> colors.error.copy(alpha = 0.16f) to colors.error
      LogLevel.WARNING -> colors.warning.copy(alpha = 0.16f) to colors.warning
      LogLevel.DEBUG -> colors.elevated to colors.inkSecondary
      LogLevel.INFO -> colors.accent.copy(alpha = 0.16f) to colors.accent
    }

  Text(
    text = level.name,
    style = SonanceStageTokens.type.microTag,
    color = contentColor,
    modifier =
      Modifier.clip(SonanceStageTokens.shapes.tag)
        .background(containerColor)
        .padding(horizontal = 5.dp, vertical = 1.dp),
  )
}

/** Modal list showing usernames blocked from Listen Together rooms with unblock actions. */
@Composable
fun BlockedUsersDialog(
  blockedUsernames: Set<String>,
  onUnblock: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val listState = rememberLazyListState()

  DefaultDialog(
    onDismiss = onDismiss,
    icon = {
      Icon(painterResource(R.drawable.person), contentDescription = null, tint = colors.accent)
    },
    title = {
      Text(
        text = stringResource(R.string.listen_together_blocked_users),
        style = SonanceStageTokens.type.title.copy(fontSize = 18.sp),
        color = colors.inkPrimary,
      )
    },
    buttons = {
      StageActionButton(
        label = stringResource(android.R.string.ok),
        onClick = onDismiss,
        tone = StageButtonTone.Primary,
      )
    },
  ) {
    Box(modifier = Modifier.fillMaxWidth().height(280.dp)) {
      if (blockedUsernames.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text(
            text = stringResource(R.string.listen_together_no_blocked_users),
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
          )
        }
      } else {
        LazyColumn(
          state = listState,
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(blockedUsernames.toList()) { username ->
            BlockedUserRow(username = username, onUnblock = { onUnblock(username) })
          }
        }
      }
    }
  }
}

@Composable
private fun BlockedUserRow(username: String, onUnblock: () -> Unit) {
  val colors = SonanceStageTokens.colors
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .clip(SonanceStageTokens.shapes.control)
        .background(colors.tray)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.control)
        .padding(horizontal = 12.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
      Icon(
        painter = painterResource(R.drawable.person),
        contentDescription = null,
        modifier = Modifier.size(20.dp),
        tint = colors.accent,
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = username,
        style = SonanceStageTokens.type.body,
        color = colors.inkPrimary,
      )
    }
    StageActionButton(
      label = stringResource(R.string.unblock),
      onClick = onUnblock,
      tone = StageButtonTone.Secondary,
    )
  }
}

private fun handleListenTogetherEvent(context: Context, event: ListenTogetherEvent) {
  val message =
    when (event) {
      is ListenTogetherEvent.JoinApproved -> "Joined room: ${event.roomCode}"
      is ListenTogetherEvent.JoinRejected -> "Join rejected: ${event.reason}"
      is ListenTogetherEvent.JoinRequestReceived -> "${event.username} wants to join"
      is ListenTogetherEvent.Kicked -> "Kicked: ${event.reason}"
      is ListenTogetherEvent.ConnectionError -> "Connection error: ${event.error}"
      is ListenTogetherEvent.ServerError -> "Error: ${event.message}"
      else -> null
    } ?: return
  Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}

private fun copyLogsToClipboard(context: Context, logs: List<LogEntry>) {
  val textToCopy =
    logs.joinToString("\n") { log ->
      buildString {
        append(log.timestamp)
        append(" [").append(log.level.name).append("] ")
        append(log.message)
        log.details?.let { append(" -- ").append(it) }
      }
    }
  val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
  cm.setPrimaryClip(ClipData.newPlainText("ListenTogetherLogs", textToCopy))
  Toast.makeText(context, R.string.copied_to_clipboard, Toast.LENGTH_SHORT).show()
}
