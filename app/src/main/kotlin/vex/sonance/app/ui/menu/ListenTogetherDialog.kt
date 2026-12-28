package vex.sonance.app.ui.menu

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.R
import vex.sonance.app.constants.ListenTogetherUsernameKey
import vex.sonance.app.listentogether.ConnectionState
import vex.sonance.app.listentogether.JoinRequestPayload
import vex.sonance.app.listentogether.ListenTogetherEvent
import vex.sonance.app.listentogether.ListenTogetherManager
import vex.sonance.app.listentogether.RoomState
import vex.sonance.app.listentogether.SuggestionReceivedPayload
import vex.sonance.app.listentogether.UserInfo
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.ui.component.ListDialog
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.rememberPreference

/**
 * Interactive Listen Together session dialog supporting room creation, code-based joining, host
 * moderation (kick, block, transfer host), join request approvals, and track suggestions.
 */
@Composable
fun ListenTogetherDialog(visible: Boolean, mediaMetadata: MediaMetadata?, onDismiss: () -> Unit) {
  if (!visible) return

  val context = LocalContext.current
  val listenTogetherManager = LocalListenTogetherManager.current

  if (listenTogetherManager == null) {
    ListenTogetherNotConfiguredDialog(onDismiss = onDismiss)
    return
  }

  val connectionState by listenTogetherManager.connectionState.collectAsState()
  val roomState by listenTogetherManager.roomState.collectAsState()
  val userId by listenTogetherManager.userId.collectAsState()
  val pendingJoinRequests by listenTogetherManager.pendingJoinRequests.collectAsState()
  val pendingSuggestions by listenTogetherManager.pendingSuggestions.collectAsState()

  var savedUsername by rememberPreference(ListenTogetherUsernameKey, "")
  var roomCodeInput by rememberSaveable { mutableStateOf("") }
  var usernameInput by rememberSaveable { mutableStateOf(savedUsername) }
  var isCreatingRoom by rememberSaveable { mutableStateOf(false) }
  var isJoiningRoom by rememberSaveable { mutableStateOf(false) }
  var joinErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }
  var selectedUserForMenu by rememberSaveable { mutableStateOf<String?>(null) }
  var selectedUsername by rememberSaveable { mutableStateOf<String?>(null) }

  val waitingForApprovalText = stringResource(R.string.waiting_for_approval)
  val invalidRoomCodeText = stringResource(R.string.invalid_room_code)
  val joinRequestDeniedText = stringResource(R.string.join_request_denied)

  if (selectedUserForMenu != null && selectedUsername != null) {
    ManageRoomUserDialog(
      selectedUserId = selectedUserForMenu!!,
      selectedUsername = selectedUsername!!,
      listenTogetherManager = listenTogetherManager,
      onDismiss = {
        selectedUserForMenu = null
        selectedUsername = null
      },
    )
    return
  }

  LaunchedEffect(savedUsername) {
    if (usernameInput.isBlank() && savedUsername.isNotBlank()) {
      usernameInput = savedUsername
    }
  }

  LaunchedEffect(listenTogetherManager) {
    listenTogetherManager.events.collect { event ->
      when (event) {
        is ListenTogetherEvent.JoinRejected -> {
          val reason = event.reason
          joinErrorMessage =
            when {
              reason.isNullOrBlank() -> joinRequestDeniedText
              reason.contains("invalid", ignoreCase = true) -> invalidRoomCodeText
              else -> "$joinRequestDeniedText: $reason"
            }
          isJoiningRoom = false
          isCreatingRoom = false
        }
        is ListenTogetherEvent.JoinApproved -> {
          isJoiningRoom = false
          joinErrorMessage = null
        }
        is ListenTogetherEvent.RoomCreated -> {
          isCreatingRoom = false
          val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
          clipboard.setPrimaryClip(ClipData.newPlainText("ListenTogetherRoom", event.roomCode))
        }
        else -> Unit
      }
    }
  }

  val isInRoom = listenTogetherManager.isInRoom
  val isHost = roomState?.hostId == userId
  val stage = SonanceStageTokens.colors

  ListDialog(onDismiss = onDismiss) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
      ) {
        Icon(
          painter = painterResource(R.drawable.group),
          contentDescription = null,
          tint = stage.accent,
          modifier = Modifier.size(34.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
          text =
            when {
              isInRoom && isHost -> stringResource(R.string.hosting_room)
              isInRoom -> stringResource(R.string.in_room)
              else -> stringResource(R.string.listen_together)
            },
          style = SonanceStageTokens.type.stageHeadline,
          fontWeight = FontWeight.Bold,
          color = stage.inkPrimary,
        )
      }
    }

    item {
      RoomConnectionStatusCard(
        connectionState = connectionState,
        onConnect = { listenTogetherManager.connect() },
        onDisconnect = { listenTogetherManager.disconnect() },
        onForceReconnect = { listenTogetherManager.forceReconnect() },
      )
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }

    if (connectionState == ConnectionState.CONNECTED && !isInRoom) {
      item {
        Text(
          text = stringResource(R.string.listen_together_background_disconnect_note),
          style = SonanceStageTokens.type.microTag,
          color = stage.inkSecondary,
          modifier = Modifier.padding(horizontal = 24.dp),
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(12.dp))
      }
    }

    if (isInRoom) {
      roomState?.let { room ->
        activeRoomItems(
          context = context,
          room = room,
          userId = userId,
          isHost = isHost,
          pendingJoinRequests = pendingJoinRequests,
          pendingSuggestions = pendingSuggestions,
          listenTogetherManager = listenTogetherManager,
          onSelectUser = { uid, uname ->
            selectedUserForMenu = uid
            selectedUsername = uname
          },
          onDismiss = onDismiss,
        )
      }
    } else {
      joinOrCreateRoomItems(
        context = context,
        usernameInput = usernameInput,
        savedUsername = savedUsername,
        roomCodeInput = roomCodeInput,
        isJoiningRoom = isJoiningRoom,
        waitingForApprovalText = waitingForApprovalText,
        joinErrorMessage = joinErrorMessage,
        onUsernameChange = { usernameInput = it },
        onRoomCodeChange = {
          roomCodeInput = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(8)
        },
        onCreateRoom = { finalUsername ->
          savedUsername = finalUsername
          Toast.makeText(context, R.string.creating_room, Toast.LENGTH_SHORT).show()
          isCreatingRoom = true
          isJoiningRoom = false
          joinErrorMessage = null
          listenTogetherManager.connect()
          listenTogetherManager.createRoom(finalUsername)
        },
        onJoinRoom = { finalUsername ->
          savedUsername = finalUsername
          Toast.makeText(
              context,
              context.getString(R.string.joining_room, roomCodeInput),
              Toast.LENGTH_SHORT,
            )
            .show()
          isJoiningRoom = true
          isCreatingRoom = false
          joinErrorMessage = null
          listenTogetherManager.connect()
          listenTogetherManager.joinRoom(roomCodeInput, finalUsername)
        },
        onDismiss = onDismiss,
      )
    }
  }
}

@Composable
private fun ListenTogetherNotConfiguredDialog(onDismiss: () -> Unit) {
  val stage = SonanceStageTokens.colors
  ListDialog(onDismiss = onDismiss) {
    item {
      Column(
        modifier = Modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Icon(
          painter = painterResource(R.drawable.group),
          contentDescription = null,
          tint = stage.accent,
          modifier = Modifier.size(44.dp),
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
          text = stringResource(R.string.listen_together),
          style = SonanceStageTokens.type.stageHeadline,
          fontWeight = FontWeight.Bold,
          color = stage.inkPrimary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = stringResource(R.string.listen_together_not_configured),
          style = SonanceStageTokens.type.body,
          textAlign = TextAlign.Center,
          color = stage.inkSecondary,
        )
        Spacer(modifier = Modifier.height(20.dp))
        StageActionButton(
          label = stringResource(android.R.string.ok),
          onClick = onDismiss,
        )
      }
    }
  }
}

@Composable
private fun ManageRoomUserDialog(
  selectedUserId: String,
  selectedUsername: String,
  listenTogetherManager: ListenTogetherManager,
  onDismiss: () -> Unit,
) {
  val stage = SonanceStageTokens.colors
  ListDialog(onDismiss = onDismiss) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          painter = painterResource(R.drawable.group),
          contentDescription = null,
          tint = stage.accent,
          modifier = Modifier.size(34.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column {
          Text(
            text = stringResource(R.string.manage_user),
            style = SonanceStageTokens.type.stageHeadline,
            fontWeight = FontWeight.Bold,
            color = stage.inkPrimary,
          )
          Text(
            text = selectedUsername,
            style = SonanceStageTokens.type.body,
            color = stage.inkSecondary,
          )
        }
      }
    }
    item { Spacer(modifier = Modifier.height(12.dp)) }
    item {
      ModerationActionCard(
        containerColor = stage.error.copy(alpha = 0.14f),
        borderColor = stage.error.copy(alpha = 0.45f),
        iconRes = R.drawable.close,
        iconTint = stage.error,
        title = stringResource(R.string.kick_user),
        titleColor = stage.error,
        subtitle = stringResource(R.string.kick_user_desc),
        onClick = {
          listenTogetherManager.kickUser(selectedUserId, "Removed by host")
          onDismiss()
        },
      )
    }
    item { Spacer(modifier = Modifier.height(8.dp)) }
    item {
      ModerationActionCard(
        containerColor = stage.sleeve,
        borderColor = stage.border,
        iconRes = R.drawable.close,
        iconTint = stage.error,
        title = stringResource(R.string.permanently_kick_user),
        titleColor = stage.inkPrimary,
        subtitle = stringResource(R.string.permanently_kick_user_desc),
        onClick = {
          listenTogetherManager.blockUser(selectedUsername)
          listenTogetherManager.kickUser(selectedUserId, R.string.user_blocked_by_host.toString())
          onDismiss()
        },
      )
    }
    item { Spacer(modifier = Modifier.height(8.dp)) }
    item {
      ModerationActionCard(
        containerColor = stage.tray,
        borderColor = stage.accent.copy(alpha = 0.45f),
        iconRes = R.drawable.crown,
        iconTint = stage.accent,
        title = stringResource(R.string.transfer_ownership),
        titleColor = stage.accent,
        subtitle = stringResource(R.string.transfer_ownership_desc),
        onClick = {
          listenTogetherManager.transferHost(selectedUserId)
          onDismiss()
        },
      )
    }
    item { Spacer(modifier = Modifier.height(16.dp)) }
  }
}

@Composable
private fun ModerationActionCard(
  containerColor: Color,
  borderColor: Color,
  @DrawableRes iconRes: Int,
  iconTint: Color,
  title: String,
  titleColor: Color,
  subtitle: String,
  onClick: () -> Unit,
) {
  val stage = SonanceStageTokens.colors
  Surface(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).clickable(onClick = onClick),
    shape = SonanceStageTokens.shapes.sleeve,
    color = containerColor,
    border = BorderStroke(1.dp, borderColor),
    tonalElevation = 0.dp,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
      Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        tint = iconTint,
        modifier = Modifier.size(22.dp),
      )
      Spacer(modifier = Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = SonanceStageTokens.type.sectionTitle,
          fontWeight = FontWeight.SemiBold,
          color = titleColor,
        )
        Text(
          text = subtitle,
          style = SonanceStageTokens.type.caption,
          color = stage.inkSecondary,
        )
      }
    }
  }
}

@Composable
private fun RoomConnectionStatusCard(
  connectionState: ConnectionState,
  onConnect: () -> Unit,
  onDisconnect: () -> Unit,
  onForceReconnect: () -> Unit,
) {
  val stage = SonanceStageTokens.colors
  val statusColor =
    when (connectionState) {
      ConnectionState.CONNECTED -> stage.success
      ConnectionState.CONNECTING,
      ConnectionState.RECONNECTING -> stage.accent
      ConnectionState.ERROR -> stage.error
      ConnectionState.DISCONNECTED -> stage.inkMuted
    }
  val containerColor =
    if (connectionState == ConnectionState.DISCONNECTED) stage.sleeve
    else statusColor.copy(alpha = 0.14f)
  val borderColor =
    if (connectionState == ConnectionState.DISCONNECTED) stage.border
    else statusColor.copy(alpha = 0.42f)
  val statusText =
    when (connectionState) {
      ConnectionState.CONNECTED -> stringResource(R.string.listen_together_connected)
      ConnectionState.CONNECTING -> stringResource(R.string.listen_together_connecting)
      ConnectionState.RECONNECTING -> stringResource(R.string.listen_together_reconnecting)
      ConnectionState.ERROR -> stringResource(R.string.listen_together_error)
      ConnectionState.DISCONNECTED -> stringResource(R.string.listen_together_disconnected)
    }

  Surface(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    shape = SonanceStageTokens.shapes.sleeve,
    color = containerColor,
    border = BorderStroke(1.dp, borderColor),
    tonalElevation = 0.dp,
  ) {
    Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(
          painter =
            painterResource(
              when (connectionState) {
                ConnectionState.CONNECTED -> R.drawable.group
                ConnectionState.CONNECTING,
                ConnectionState.RECONNECTING -> R.drawable.sync
                ConnectionState.ERROR -> R.drawable.error
                ConnectionState.DISCONNECTED -> R.drawable.close
              }
            ),
          contentDescription = null,
          tint = statusColor,
          modifier = Modifier.size(15.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = statusText,
          style = SonanceStageTokens.type.sectionTitle,
          fontWeight = FontWeight.SemiBold,
          color =
            if (connectionState == ConnectionState.DISCONNECTED) stage.inkSecondary
            else statusColor,
        )
      }

      if (
        connectionState == ConnectionState.CONNECTING ||
          connectionState == ConnectionState.RECONNECTING
      ) {
        Spacer(modifier = Modifier.height(12.dp))
        LinearProgressIndicator(
          modifier = Modifier.fillMaxWidth(),
          color = stage.accent,
          trackColor = stage.borderStrong,
        )
      }

      Spacer(modifier = Modifier.height(12.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        if (
          connectionState == ConnectionState.DISCONNECTED ||
            connectionState == ConnectionState.ERROR
        ) {
          StageActionButton(
            label = stringResource(R.string.connect),
            onClick = onConnect,
            modifier = Modifier.weight(1f),
          )
        } else {
          StageActionButton(
            label = stringResource(R.string.disconnect),
            onClick = onDisconnect,
            modifier = Modifier.weight(1f),
          )
          StageActionButton(
            label = "Reconnect",
            onClick = onForceReconnect,
            tone = StageButtonTone.Secondary,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}

private fun LazyListScope.activeRoomItems(
  context: Context,
  room: RoomState,
  userId: String?,
  isHost: Boolean,
  pendingJoinRequests: List<JoinRequestPayload>,
  pendingSuggestions: List<SuggestionReceivedPayload>,
  listenTogetherManager: ListenTogetherManager,
  onSelectUser: (String, String) -> Unit,
  onDismiss: () -> Unit,
) {
  item {
    val stage = SonanceStageTokens.colors
    Surface(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      shape = SonanceStageTokens.shapes.sleeve,
      color = stage.tray,
      border = BorderStroke(1.dp, stage.accent.copy(alpha = 0.45f)),
      tonalElevation = 0.dp,
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(
          text = stringResource(R.string.room_code).uppercase(),
          style = SonanceStageTokens.type.microTag,
          color = stage.accent,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = room.roomCode,
          style =
            SonanceStageTokens.type.stageDisplay.copy(
              fontFeatureSettings = "tnum",
              letterSpacing = 6.sp,
            ),
          color = stage.inkPrimary,
          fontWeight = FontWeight.Bold,
        )
        if (isHost) {
          Spacer(modifier = Modifier.height(12.dp))
          val inviteLink =
            remember(room.roomCode) {
              "https://metroserverx.meowery.eu/listen?code=${room.roomCode}"
            }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            CopyClipButton(
              context = context,
              label = "Listen Together Link",
              clipValue = inviteLink,
              iconRes = R.drawable.link,
              buttonText = stringResource(R.string.copy_link),
            )
            Spacer(modifier = Modifier.width(8.dp))
            CopyClipButton(
              context = context,
              label = "Room Code",
              clipValue = room.roomCode,
              iconRes = R.drawable.content_copy,
              buttonText = stringResource(R.string.copy_code),
            )
          }
        }
      }
    }
  }

  item { Spacer(modifier = Modifier.height(16.dp)) }

  val connectedUsers = room.users.filter { it.isConnected }
  item {
    val stage = SonanceStageTokens.colors
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
      Text(
        text = stringResource(R.string.connected_users, connectedUsers.size).uppercase(),
        style = SonanceStageTokens.type.microTag,
        fontWeight = FontWeight.Bold,
        color = stage.accent,
        modifier = Modifier.padding(bottom = 12.dp),
      )
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        connectedUsers.forEach { user ->
          RoomUserAvatarColumn(
            user = user,
            isSelf = user.userId == userId,
            canManage = isHost && user.userId != userId,
            onClick = { onSelectUser(user.userId, user.username) },
          )
        }
      }
    }
  }

  if (isHost && pendingJoinRequests.isNotEmpty()) {
    item { PendingSectionHeader(stringResource(R.string.pending_requests)) }
    items(pendingJoinRequests) { request ->
      PendingJoinRequestRow(
        request = request,
        onApprove = { listenTogetherManager.approveJoin(request.userId) },
        onReject = { listenTogetherManager.rejectJoin(request.userId, "Rejected by host") },
      )
    }
  }

  if (isHost && pendingSuggestions.isNotEmpty()) {
    item { PendingSectionHeader(stringResource(R.string.pending_suggestions)) }
    items(pendingSuggestions) { suggestion ->
      PendingSuggestionRow(
        suggestion = suggestion,
        onApprove = { listenTogetherManager.approveSuggestion(suggestion.suggestionId) },
        onReject = {
          listenTogetherManager.rejectSuggestion(suggestion.suggestionId, "Rejected by host")
        },
      )
    }
  }

  item {
    Spacer(modifier = Modifier.height(20.dp))
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      StageActionButton(
        label = stringResource(R.string.cancel),
        onClick = onDismiss,
        tone = StageButtonTone.Ghost,
        modifier = Modifier.weight(1f),
      )
      StageActionButton(
        label = stringResource(R.string.leave_room),
        onClick = {
          listenTogetherManager.leaveRoom()
          onDismiss()
        },
        leadingIconRes = R.drawable.logout,
        tone = StageButtonTone.Danger,
        modifier = Modifier.weight(1f),
      )
    }
    Spacer(modifier = Modifier.height(16.dp))
  }
}

@Composable
private fun CopyClipButton(
  context: Context,
  label: String,
  clipValue: String,
  @DrawableRes iconRes: Int,
  buttonText: String,
) {
  StageActionButton(
    label = buttonText,
    leadingIconRes = iconRes,
    tone = StageButtonTone.Secondary,
    onClick = {
      val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
      clipboard.setPrimaryClip(ClipData.newPlainText(label, clipValue))
      Toast.makeText(context, R.string.copied_to_clipboard, Toast.LENGTH_SHORT).show()
    },
  )
}

@Composable
private fun RoomUserAvatarColumn(
  user: UserInfo,
  isSelf: Boolean,
  canManage: Boolean,
  onClick: () -> Unit,
) {
  val stage = SonanceStageTokens.colors
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier.width(72.dp).clickable(enabled = canManage, onClick = onClick),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Surface(
        modifier = Modifier.size(52.dp),
        shape = CircleShape,
        color =
          when {
            user.isHost -> stage.accent
            isSelf -> stage.secondary
            else -> stage.tray
          },
        border = BorderStroke(1.dp, stage.borderStrong),
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
          Text(
            text = user.username.take(1).uppercase(),
            style = SonanceStageTokens.type.sectionTitle,
            fontWeight = FontWeight.Bold,
            color =
              when {
                user.isHost -> stage.onAccent
                isSelf -> stage.onSecondary
                else -> stage.inkPrimary
              },
          )
        }
      }

      if (user.isHost || isSelf) {
        Surface(
          modifier = Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 4.dp).size(18.dp),
          shape = CircleShape,
          color = if (user.isHost) stage.accent else stage.secondary,
          border = BorderStroke(1.dp, stage.canvas),
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
              painter = painterResource(if (user.isHost) R.drawable.crown else R.drawable.person),
              contentDescription = null,
              tint = stage.onAccent,
              modifier = Modifier.size(11.dp),
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    Text(
      text = user.username,
      style = SonanceStageTokens.type.microTag,
      fontWeight = if (isSelf) FontWeight.Bold else FontWeight.Medium,
      color = if (user.isHost) stage.accent else stage.inkPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
    )

    if (user.isHost) {
      Text(
        text = stringResource(R.string.host_label),
        style = SonanceStageTokens.type.microTag,
        color = stage.accent.copy(alpha = 0.85f),
      )
    } else if (isSelf) {
      Text(
        text = stringResource(R.string.you_label),
        style = SonanceStageTokens.type.microTag,
        color = stage.secondary.copy(alpha = 0.85f),
      )
    }
  }
}

@Composable
private fun PendingSectionHeader(title: String) {
  val stage = SonanceStageTokens.colors
  Spacer(modifier = Modifier.height(16.dp))
  HorizontalDivider(color = stage.border, modifier = Modifier.padding(horizontal = 16.dp))
  Spacer(modifier = Modifier.height(12.dp))
  Text(
    text = title.uppercase(),
    style = SonanceStageTokens.type.microTag,
    fontWeight = FontWeight.Bold,
    color = stage.accent,
    modifier = Modifier.padding(horizontal = 16.dp),
  )
  Spacer(modifier = Modifier.height(8.dp))
}

@Composable
private fun PendingJoinRequestRow(
  request: JoinRequestPayload,
  onApprove: () -> Unit,
  onReject: () -> Unit,
) {
  val stage = SonanceStageTokens.colors
  Surface(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    shape = SonanceStageTokens.shapes.sleeve,
    color = stage.tray,
    border = BorderStroke(1.dp, stage.borderStrong),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.padding(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.weight(1f),
      ) {
        Surface(
          modifier = Modifier.size(36.dp),
          shape = CircleShape,
          color = stage.secondary,
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
              text = request.username.take(1).uppercase(),
              style = SonanceStageTokens.type.sectionTitle,
              fontWeight = FontWeight.Bold,
              color = stage.onSecondary,
            )
          }
        }
        Text(
          text = request.username,
          style = SonanceStageTokens.type.body,
          fontWeight = FontWeight.Medium,
          color = stage.inkPrimary,
        )
      }
      ApprovalActionButtons(onApprove = onApprove, onReject = onReject)
    }
  }
}

@Composable
private fun PendingSuggestionRow(
  suggestion: SuggestionReceivedPayload,
  onApprove: () -> Unit,
  onReject: () -> Unit,
) {
  val stage = SonanceStageTokens.colors
  Surface(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    shape = SonanceStageTokens.shapes.sleeve,
    color = stage.tray,
    border = BorderStroke(1.dp, stage.borderStrong),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.padding(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.weight(1f),
      ) {
        Icon(
          painter = painterResource(R.drawable.queue_music),
          contentDescription = null,
          tint = stage.accent,
          modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = suggestion.trackInfo.title,
            style = SonanceStageTokens.type.body,
            fontWeight = FontWeight.Medium,
            color = stage.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = suggestion.fromUsername,
            style = SonanceStageTokens.type.caption,
            color = stage.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      ApprovalActionButtons(onApprove = onApprove, onReject = onReject)
    }
  }
}

@Composable
private fun ApprovalActionButtons(onApprove: () -> Unit, onReject: () -> Unit) {
  val stage = SonanceStageTokens.colors
  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    StageKeyButton(onClick = onApprove) {
      Icon(
        painter = painterResource(R.drawable.check),
        contentDescription = stringResource(R.string.approve),
        tint = stage.accent,
        modifier = Modifier.size(18.dp),
      )
    }
    StageKeyButton(onClick = onReject) {
      Icon(
        painter = painterResource(R.drawable.close),
        contentDescription = stringResource(R.string.reject),
        tint = stage.error,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

private fun LazyListScope.joinOrCreateRoomItems(
  context: Context,
  usernameInput: String,
  savedUsername: String,
  roomCodeInput: String,
  isJoiningRoom: Boolean,
  waitingForApprovalText: String,
  joinErrorMessage: String?,
  onUsernameChange: (String) -> Unit,
  onRoomCodeChange: (String) -> Unit,
  onCreateRoom: (String) -> Unit,
  onJoinRoom: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  item {
    val stage = SonanceStageTokens.colors
    Surface(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      shape = SonanceStageTokens.shapes.sleeve,
      color = stage.sleeve,
      border = BorderStroke(1.dp, stage.border),
      tonalElevation = 0.dp,
    ) {
      Column(
        modifier = Modifier.padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          text = stringResource(R.string.listen_together_description),
          style = SonanceStageTokens.type.body,
          color = stage.inkSecondary,
          textAlign = TextAlign.Center,
        )

        val textFieldColors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = stage.accent,
            unfocusedBorderColor = stage.borderStrong,
            focusedLabelColor = stage.accent,
            unfocusedLabelColor = stage.inkSecondary,
            focusedContainerColor = stage.canvas,
            unfocusedContainerColor = stage.tray,
            focusedTextColor = stage.inkPrimary,
            unfocusedTextColor = stage.inkPrimary,
            cursorColor = stage.accent,
          )

        OutlinedTextField(
          value = usernameInput,
          onValueChange = onUsernameChange,
          label = { Text(stringResource(R.string.username)) },
          placeholder = { Text(stringResource(R.string.enter_username), color = stage.inkMuted) },
          leadingIcon = {
            Icon(painterResource(R.drawable.person), null, tint = stage.accent)
          },
          trailingIcon = {
            if (usernameInput.isNotBlank()) {
              IconButton(onClick = { onUsernameChange("") }) {
                Icon(painterResource(R.drawable.close), null, tint = stage.inkSecondary)
              }
            }
          },
          singleLine = true,
          shape = SonanceStageTokens.shapes.tag,
          colors = textFieldColors,
          textStyle = SonanceStageTokens.type.body,
          modifier = Modifier.fillMaxWidth(),
        )

        HorizontalDivider(color = stage.border)

        Text(
          text = stringResource(R.string.join_existing_room).uppercase(),
          style = SonanceStageTokens.type.microTag,
          fontWeight = FontWeight.Bold,
          color = stage.accent,
        )

        OutlinedTextField(
          value = roomCodeInput,
          onValueChange = onRoomCodeChange,
          label = { Text(stringResource(R.string.room_code)) },
          placeholder = { Text("ABCD1234", color = stage.inkMuted) },
          supportingText = {
            Text(
              text = "${roomCodeInput.length}/8",
              style = SonanceStageTokens.type.microTag.copy(fontFeatureSettings = "tnum"),
              color = stage.inkSecondary,
            )
          },
          leadingIcon = {
            Icon(painterResource(R.drawable.token), null, tint = stage.accent)
          },
          singleLine = true,
          shape = SonanceStageTokens.shapes.tag,
          colors = textFieldColors,
          textStyle = SonanceStageTokens.type.body,
          modifier = Modifier.fillMaxWidth(),
        )

        if (isJoiningRoom) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth(),
          ) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = stage.accent,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = waitingForApprovalText,
              style = SonanceStageTokens.type.body,
              color = stage.accent,
              fontWeight = FontWeight.Medium,
            )
          }
        }

        joinErrorMessage?.let { msg ->
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = SonanceStageTokens.shapes.tag,
            color = stage.error.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, stage.error.copy(alpha = 0.45f)),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
              modifier = Modifier.padding(12.dp),
            ) {
              Icon(
                painterResource(R.drawable.error),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = stage.error,
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = msg,
                style = SonanceStageTokens.type.body,
                color = stage.error,
                fontWeight = FontWeight.Medium,
              )
            }
          }
        }
      }
    }
  }

  item {
    Spacer(modifier = Modifier.height(20.dp))
    val hasUsername = usernameInput.trim().isNotBlank() || savedUsername.isNotBlank()
    val resolveUsername: () -> String? = {
      val finalUsername = (usernameInput.takeIf { it.isNotBlank() } ?: savedUsername).trim()
      if (finalUsername.isNotBlank()) {
        finalUsername
      } else {
        Toast.makeText(context, R.string.error_username_empty, Toast.LENGTH_SHORT).show()
        null
      }
    }

    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StageActionButton(
          label = stringResource(R.string.create_room),
          leadingIconRes = R.drawable.add,
          enabled = hasUsername,
          onClick = { resolveUsername()?.let(onCreateRoom) },
          modifier = Modifier.weight(1f),
        )

        if (roomCodeInput.length == 8) {
          StageActionButton(
            label = stringResource(R.string.join_room),
            leadingIconRes = R.drawable.login,
            enabled = hasUsername,
            tone = StageButtonTone.Secondary,
            onClick = { resolveUsername()?.let(onJoinRoom) },
            modifier = Modifier.weight(1f),
          )
        }
      }

      StageActionButton(
        label = stringResource(R.string.cancel),
        onClick = onDismiss,
        tone = StageButtonTone.Ghost,
        modifier = Modifier.fillMaxWidth(),
        fillWidth = true,
      )
    }
    Spacer(modifier = Modifier.height(16.dp))
  }
}
