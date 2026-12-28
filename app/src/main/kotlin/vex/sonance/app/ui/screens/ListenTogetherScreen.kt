package vex.sonance.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.R
import vex.sonance.app.constants.AppBarHeight
import vex.sonance.app.constants.ListenTogetherInTopBarKey
import vex.sonance.app.constants.ListenTogetherUsernameKey
import vex.sonance.app.listentogether.ConnectionState
import vex.sonance.app.listentogether.JoinRequestPayload
import vex.sonance.app.listentogether.ListenTogetherEvent
import vex.sonance.app.listentogether.ListenTogetherManager
import vex.sonance.app.listentogether.SuggestionReceivedPayload
import vex.sonance.app.listentogether.UserInfo
import vex.sonance.app.ui.component.DefaultDialog
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageInputField
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageSegmentedTabs
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.component.StageTopHeader
import vex.sonance.app.ui.component.StageUndoBar
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.utils.rememberPreference

private sealed interface PendingDestructiveRoomAction {
  data object LeaveRoom : PendingDestructiveRoomAction
  data class KickUser(val userId: String, val username: String, val permanent: Boolean) :
    PendingDestructiveRoomAction
  data class RejectJoin(val userId: String, val username: String) : PendingDestructiveRoomAction
  data class RejectSuggestion(val suggestionId: String, val title: String) :
    PendingDestructiveRoomAction
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ListenTogetherScreen(navController: NavController, showTopBar: Boolean = false) {
  val colors = SonanceStageTokens.colors
  val context = LocalContext.current
  val listenTogetherManager = LocalListenTogetherManager.current
  val windowInsets = LocalPlayerAwareWindowInsets.current

  if (listenTogetherManager == null) {
    NotConfiguredContent(onBack = navController::navigateUp)
    return
  }

  val connectionState by listenTogetherManager.connectionState.collectAsState()
  val roomState by listenTogetherManager.roomState.collectAsState()
  val userId by listenTogetherManager.userId.collectAsState()
  val rttMs by listenTogetherManager.rtt.collectAsState()
  val pendingJoinRequests by listenTogetherManager.pendingJoinRequests.collectAsState()
  val pendingSuggestions by listenTogetherManager.pendingSuggestions.collectAsState()

  val (listenTogetherInTopBar) = rememberPreference(ListenTogetherInTopBarKey, defaultValue = true)
  val shouldShowTopBar = showTopBar || listenTogetherInTopBar

  var savedUsername by rememberPreference(ListenTogetherUsernameKey, "")
  var roomCodeInput by rememberSaveable { mutableStateOf("") }
  var usernameInput by rememberSaveable { mutableStateOf(savedUsername) }

  var isCreatingRoom by rememberSaveable { mutableStateOf(false) }
  var isJoiningRoom by rememberSaveable { mutableStateOf(false) }
  var joinErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }
  var statusFeedback by remember { mutableStateOf<String?>(null) }

  var selectedUserForMenu by rememberSaveable { mutableStateOf<String?>(null) }
  var selectedUsername by rememberSaveable { mutableStateOf<String?>(null) }
  var pendingDestructive by remember { mutableStateOf<PendingDestructiveRoomAction?>(null) }

  val waitingForApprovalText = stringResource(R.string.waiting_for_approval)
  val invalidRoomCodeText = stringResource(R.string.invalid_room_code)
  val joinRequestDeniedText = stringResource(R.string.join_request_denied)

  LaunchedEffect(savedUsername) {
    if (usernameInput.isBlank() && savedUsername.isNotBlank()) {
      usernameInput = savedUsername
    }
  }

  LaunchedEffect(listenTogetherManager) {
    if (
      connectionState == ConnectionState.DISCONNECTED || connectionState == ConnectionState.ERROR
    ) {
      listenTogetherManager.connect()
    }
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
          statusFeedback = "Berhasil bergabung ke room"
        }
        is ListenTogetherEvent.RoomCreated -> {
          isCreatingRoom = false
          copyToClipboard(context, "ListenTogetherRoom", event.roomCode)
          statusFeedback = "Room ${event.roomCode} dibuat & kode disalin"
        }
        else -> Unit
      }
    }
  }

  val isInRoom = listenTogetherManager.isInRoom
  val isHost = roomState?.hostId == userId

  if (selectedUserForMenu != null && selectedUsername != null) {
    val targetUserId = selectedUserForMenu!!
    val targetUsername = selectedUsername!!
    UserActionDialog(
      username = targetUsername,
      onKick = {
        pendingDestructive =
          PendingDestructiveRoomAction.KickUser(
            userId = targetUserId,
            username = targetUsername,
            permanent = false,
          )
        selectedUserForMenu = null
        selectedUsername = null
      },
      onPermanentKick = {
        pendingDestructive =
          PendingDestructiveRoomAction.KickUser(
            userId = targetUserId,
            username = targetUsername,
            permanent = true,
          )
        selectedUserForMenu = null
        selectedUsername = null
      },
      onTransferOwnership = {
        listenTogetherManager.transferHost(targetUserId)
        statusFeedback = "Hak host dipindahkan ke $targetUsername"
        selectedUserForMenu = null
        selectedUsername = null
      },
      onDismiss = {
        selectedUserForMenu = null
        selectedUsername = null
      },
    )
  }

  val lazyListState = rememberLazyListState()
  val coroutineScope = rememberCoroutineScope()
  val bringIntoViewRequester = remember { BringIntoViewRequester() }

  val backStackEntry by navController.currentBackStackEntryAsState()
  val scrollToTop =
    backStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)?.collectAsState()
  LaunchedEffect(scrollToTop?.value) {
    if (scrollToTop?.value == true) {
      lazyListState.animateScrollToItem(0)
      backStackEntry?.savedStateHandle?.set("scrollToTop", false)
    }
  }

  val visibleUsers =
    remember(roomState, pendingDestructive) {
      val kickedId = (pendingDestructive as? PendingDestructiveRoomAction.KickUser)?.userId
      roomState?.users.orEmpty().filter { it.isConnected && it.userId != kickedId }
    }
  val visibleJoinRequests =
    remember(pendingJoinRequests, pendingDestructive) {
      val rejectedId = (pendingDestructive as? PendingDestructiveRoomAction.RejectJoin)?.userId
      pendingJoinRequests.filter { it.userId != rejectedId }
    }
  val visibleSuggestions =
    remember(pendingSuggestions, pendingDestructive) {
      val rejectedId =
        (pendingDestructive as? PendingDestructiveRoomAction.RejectSuggestion)?.suggestionId
      pendingSuggestions.filter { it.suggestionId != rejectedId }
    }

  val undoMessage =
    when (val action = pendingDestructive) {
      is PendingDestructiveRoomAction.LeaveRoom -> "Meninggalkan room sekarang..."
      is PendingDestructiveRoomAction.KickUser ->
        if (action.permanent) "Memblokir ${action.username} dari room..."
        else "Mengeluarkan ${action.username} dari room..."
      is PendingDestructiveRoomAction.RejectJoin -> "Menolak permintaan ${action.username}..."
      is PendingDestructiveRoomAction.RejectSuggestion -> "Menolak usulan ${action.title}..."
      null -> ""
    }

  fun commitDestructive(action: PendingDestructiveRoomAction?) {
    when (action) {
      is PendingDestructiveRoomAction.LeaveRoom -> listenTogetherManager.leaveRoom()
      is PendingDestructiveRoomAction.KickUser -> {
        if (action.permanent) {
          listenTogetherManager.blockUser(action.username)
          listenTogetherManager.kickUser(
            action.userId,
            context.getString(R.string.user_blocked_by_host),
          )
        } else {
          listenTogetherManager.kickUser(action.userId, "Removed by host")
        }
      }
      is PendingDestructiveRoomAction.RejectJoin ->
        listenTogetherManager.rejectJoin(action.userId, "Rejected by host")
      is PendingDestructiveRoomAction.RejectSuggestion ->
        listenTogetherManager.rejectSuggestion(action.suggestionId, "Rejected by host")
      null -> Unit
    }
  }

  val topPad =
    WindowInsets.systemBars.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
  val bottomPad = windowInsets.asPaddingValues().calculateBottomPadding()

  Box(modifier = Modifier.fillMaxSize().background(colors.canvas).imePadding()) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

    LazyColumn(
      state = lazyListState,
      modifier = Modifier.fillMaxSize(),
      contentPadding =
        PaddingValues(
          start = SonanceStageTokens.spacing.screenHorizontal,
          end = SonanceStageTokens.spacing.screenHorizontal,
          top = topPad + 10.dp,
          bottom = bottomPad + AppBarHeight + 88.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item(key = "stage_header", contentType = "header") {
        StageTopHeader(
          kicker = "DENGAR BERSAMA",
          title = stringResource(R.string.listen_together),
          subtitle = "Dengar musik bareng teman secara sinkron",
          onBack = if (shouldShowTopBar) ({ navController.navigateUp() }) else null,
          modifier = Modifier.padding(horizontal = 0.dp),
          actions = {
            ConnectionSignalPill(
              connectionState = connectionState,
              rttMs = rttMs,
              onConnect = listenTogetherManager::connect,
              onDisconnect = listenTogetherManager::disconnect,
            )
          },
        )
      }

      if (statusFeedback != null) {
        item(key = "status_strip") {
          StageStatusStrip(
            message = statusFeedback!!,
            isSuccess = true,
            actionLabel = "Tutup",
            onAction = { statusFeedback = null },
          )
        }
      }

      if (connectionState == ConnectionState.CONNECTED && !isInRoom) {
        item(key = "bg_note") {
          StageStatusStrip(
            message = stringResource(R.string.listen_together_background_disconnect_note),
          )
        }
      }

      if (isInRoom) {
        roomState?.let { room ->
          val hideRoomDuringLeave = pendingDestructive is PendingDestructiveRoomAction.LeaveRoom
          if (!hideRoomDuringLeave) {
            item(key = "room_status_stage", contentType = "room_status") {
              RoomStatusStageCard(
                roomCode = room.roomCode,
                isHost = isHost,
                allowParticipantControl = room.allowParticipantControl,
                connectedCount = visibleUsers.size,
                onCopyLink = {
                  val inviteLink = "https://metroserverx.meowery.eu/listen?code=${room.roomCode}"
                  copyToClipboard(context, "Listen Together Link", inviteLink)
                  statusFeedback = "Tautan undangan disalin"
                },
                onCopyCode = {
                  copyToClipboard(context, "Room Code", room.roomCode)
                  statusFeedback = "Kode room ${room.roomCode} disalin"
                },
                onOpenChat = { navController.navigate("listen_together/chat") },
              )
            }

            item(key = "connected_users", contentType = "user_strip") {
              ConnectedUsersSection(
                users = visibleUsers,
                isHost = isHost,
                currentUserId = userId.orEmpty(),
                onUserClick = { clickedUserId, username ->
                  if (isHost && clickedUserId != userId.orEmpty()) {
                    selectedUserForMenu = clickedUserId
                    selectedUsername = username
                  }
                },
              )
            }

            if (isHost && visibleJoinRequests.isNotEmpty()) {
              item(key = "join_requests", contentType = "approval_list") {
                PendingJoinRequestsSection(
                  requests = visibleJoinRequests,
                  onApprove = { reqId ->
                    listenTogetherManager.approveJoin(reqId)
                    statusFeedback = "Permintaan gabung disetujui"
                  },
                  onReject = { reqId ->
                    val name =
                      visibleJoinRequests.firstOrNull { it.userId == reqId }?.username ?: "Pengguna"
                    pendingDestructive = PendingDestructiveRoomAction.RejectJoin(reqId, name)
                  },
                )
              }
            }

            if (isHost && visibleSuggestions.isNotEmpty()) {
              item(key = "track_suggestions", contentType = "suggestion_list") {
                PendingSuggestionsSection(
                  suggestions = visibleSuggestions,
                  onApprove = { sugId ->
                    listenTogetherManager.approveSuggestion(sugId)
                    statusFeedback = "Lagu usulan ditambahkan"
                  },
                  onReject = { sugId ->
                    val title =
                      visibleSuggestions.firstOrNull { it.suggestionId == sugId }?.trackInfo?.title
                        ?: "Lagu"
                    pendingDestructive =
                      PendingDestructiveRoomAction.RejectSuggestion(sugId, title)
                  },
                )
              }
            }

            if (isHost) {
              item(key = "host_control") {
                ParticipantControlCard(
                  allowParticipantControl = room.allowParticipantControl,
                  onAllowParticipantControlChange = { next ->
                    listenTogetherManager.updateRoomSettings(next)
                    statusFeedback =
                      if (next) "Peserta kini dapat mengontrol pemutaran"
                      else "Kontrol pemutaran dikunci ke host"
                  },
                )
              }
            }

            item(key = "leave_room") {
              StageActionButton(
                label = stringResource(R.string.leave_room),
                onClick = { pendingDestructive = PendingDestructiveRoomAction.LeaveRoom },
                tone = StageButtonTone.Danger,
                leadingIconRes = R.drawable.logout,
                fillWidth = true,
                minHeight = 48.dp,
              )
            }
          }
        }
      } else {
        item(key = "join_create_stage", contentType = "join_create") {
          JoinCreateRoomSection(
            usernameInput = usernameInput,
            onUsernameChange = {
              usernameInput = it
              joinErrorMessage = null
            },
            roomCodeInput = roomCodeInput,
            onRoomCodeChange = {
              roomCodeInput = it
              joinErrorMessage = null
            },
            savedUsername = savedUsername,
            isJoiningRoom = isJoiningRoom,
            isCreatingRoom = isCreatingRoom,
            joinErrorMessage = joinErrorMessage,
            waitingForApprovalText = waitingForApprovalText,
            bringIntoViewRequester = bringIntoViewRequester,
            onCreateRoom = {
              val finalUsername = (usernameInput.takeIf { it.isNotBlank() } ?: savedUsername).trim()
              if (finalUsername.isBlank()) {
                joinErrorMessage = context.getString(R.string.error_username_empty)
                return@JoinCreateRoomSection
              }
              savedUsername = finalUsername
              isCreatingRoom = true
              isJoiningRoom = false
              joinErrorMessage = null
              statusFeedback = context.getString(R.string.creating_room)
              listenTogetherManager.connect()
              listenTogetherManager.createRoom(finalUsername)
              coroutineScope.launch {
                delay(600)
                if (isCreatingRoom) {
                  listenTogetherManager.connect()
                  listenTogetherManager.createRoom(finalUsername)
                }
              }
            },
            onJoinRoom = {
              val finalUsername = (usernameInput.takeIf { it.isNotBlank() } ?: savedUsername).trim()
              val finalRoomCode = roomCodeInput.trim()
              if (finalUsername.isBlank()) {
                joinErrorMessage = context.getString(R.string.error_username_empty)
                return@JoinCreateRoomSection
              }
              if (finalRoomCode.length != 8) {
                joinErrorMessage = invalidRoomCodeText
                return@JoinCreateRoomSection
              }
              savedUsername = finalUsername
              isJoiningRoom = true
              isCreatingRoom = false
              joinErrorMessage = null
              statusFeedback = context.getString(R.string.joining_room, finalRoomCode)
              listenTogetherManager.connect()
              listenTogetherManager.joinRoom(finalRoomCode, finalUsername)
              coroutineScope.launch {
                delay(600)
                if (isJoiningRoom) {
                  listenTogetherManager.connect()
                  listenTogetherManager.joinRoom(finalRoomCode, finalUsername)
                }
              }
            },
            onFieldFocused = { coroutineScope.launch { bringIntoViewRequester.bringIntoView() } },
          )
        }

        item(key = "how_it_works", contentType = "guide") { HowItWorksCard() }
      }

      item(key = "settings_link") {
        SettingsLinkCard(
          onClick = { navController.navigate("settings/integrations/listen_together") }
        )
      }
    }

    StageUndoBar(
      visible = pendingDestructive != null,
      message = undoMessage,
      durationMs = 4500L,
      onUndo = {
        pendingDestructive = null
        statusFeedback = "Aksi dibatalkan"
      },
      onDismiss = {
        val toCommit = pendingDestructive
        pendingDestructive = null
        commitDestructive(toCommit)
      },
      modifier =
        Modifier
          .align(Alignment.BottomCenter)
          .padding(horizontal = 16.dp, vertical = bottomPad + 16.dp)
          .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Bottom)),
    )
  }
}

@Composable
private fun ConnectionSignalPill(
  connectionState: ConnectionState,
  rttMs: Long,
  onConnect: () -> Unit,
  onDisconnect: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val isConnected = connectionState == ConnectionState.CONNECTED
  val isConnecting =
    connectionState == ConnectionState.CONNECTING || connectionState == ConnectionState.RECONNECTING
  val pillTint =
    when {
      isConnected -> colors.success
      isConnecting -> colors.warning
      else -> colors.error
    }
  val label =
    when {
      isConnected -> if (rttMs > 0L) "LIVE ${rttMs}ms" else "LIVE"
      isConnecting -> "SYNC..."
      else -> "SAMBUNGKAN"
    }

  Surface(
    shape = SonanceStageTokens.shapes.tag,
    color = pillTint.copy(alpha = 0.14f),
    border = BorderStroke(1.dp, pillTint.copy(alpha = 0.45f)),
    onClick = {
      if (isConnected) onDisconnect() else if (!isConnecting) onConnect()
    },
    modifier =
      Modifier.semantics {
        liveRegion = LiveRegionMode.Polite
      },
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        painter =
          painterResource(
            when {
              isConnected -> R.drawable.group
              isConnecting -> R.drawable.sync
              else -> R.drawable.close
            }
          ),
        contentDescription = null,
        tint = pillTint,
        modifier = Modifier.size(13.dp),
      )
      Text(
        text = label,
        style = SonanceStageTokens.type.microTag,
        color = pillTint,
      )
    }
  }
}

@Composable
private fun RoomStatusStageCard(
  roomCode: String,
  isHost: Boolean,
  allowParticipantControl: Boolean,
  connectedCount: Int,
  onCopyLink: () -> Unit,
  onCopyCode: () -> Unit,
  onOpenChat: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()

  Box(modifier = Modifier.fillMaxWidth()) {
    Box(
      modifier =
        Modifier
          .matchParentSize()
          .offset(x = 5.dp, y = 5.dp)
          .graphicsLayer {
            if (!reducedMotion) {
              rotationZ = -1.2f
            }
          }
          .clip(SonanceStageTokens.shapes.stageHero)
          .background(colors.accent.copy(alpha = 0.14f))
    )

    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = SonanceStageTokens.shapes.stageHero,
      color = colors.sleeve,
      border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.48f)),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.room_code).uppercase(),
            style = SonanceStageTokens.type.microTag,
            color = colors.accent,
          )
          Surface(
            shape = SonanceStageTokens.shapes.tag,
            color = colors.elevated,
          ) {
            Text(
              text = "$connectedCount AKTIF",
              style = SonanceStageTokens.type.microTag,
              color = colors.inkPrimary,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }

        Text(
          text = roomCode,
          style = SonanceStageTokens.type.stageDisplay.copy(letterSpacing = 5.sp),
          color = colors.inkPrimary,
          textAlign = TextAlign.Center,
          modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )

        Text(
          text =
            when {
              isHost -> stringResource(R.string.listen_together_you_are_host)
              allowParticipantControl ->
                stringResource(R.string.listen_together_participant_control_enabled)
              else -> stringResource(R.string.listen_together_you_are_guest)
            },
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
          textAlign = TextAlign.Center,
        )

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
          val compact = maxWidth < 340.dp
          if (compact) {
            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              if (isHost) {
                StageActionButton(
                  label = stringResource(R.string.copy_link),
                  onClick = onCopyLink,
                  tone = StageButtonTone.Secondary,
                  leadingIconRes = R.drawable.link,
                  fillWidth = true,
                )
                StageActionButton(
                  label = stringResource(R.string.copy_code),
                  onClick = onCopyCode,
                  tone = StageButtonTone.Secondary,
                  leadingIconRes = R.drawable.content_copy,
                  fillWidth = true,
                )
              }
              StageActionButton(
                label = stringResource(R.string.comments),
                onClick = onOpenChat,
                tone = StageButtonTone.Primary,
                leadingIconRes = R.drawable.chat_msg,
                fillWidth = true,
              )
            }
          } else {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              if (isHost) {
                StageActionButton(
                  label = stringResource(R.string.copy_link),
                  onClick = onCopyLink,
                  tone = StageButtonTone.Secondary,
                  leadingIconRes = R.drawable.link,
                  fillWidth = true,
                  modifier = Modifier.weight(1f),
                )
                StageActionButton(
                  label = stringResource(R.string.copy_code),
                  onClick = onCopyCode,
                  tone = StageButtonTone.Secondary,
                  leadingIconRes = R.drawable.content_copy,
                  fillWidth = true,
                  modifier = Modifier.weight(1f),
                )
              }
              StageActionButton(
                label = stringResource(R.string.comments),
                onClick = onOpenChat,
                tone = StageButtonTone.Primary,
                leadingIconRes = R.drawable.chat_msg,
                fillWidth = true,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ConnectedUsersSection(
  users: List<UserInfo>,
  isHost: Boolean,
  currentUserId: String,
  onUserClick: (String, String) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = SonanceStageTokens.shapes.sleeve,
    color = colors.sleeve,
    border = BorderStroke(1.dp, colors.border),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${stringResource(R.string.connected_users)} (${users.size})",
          style = SonanceStageTokens.type.sectionTitle,
          color = colors.inkPrimary,
          modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (isHost && users.size > 1) {
          Text(
            text = "Ketuk peserta untuk kelola",
            style = SonanceStageTokens.type.caption,
            color = colors.inkMuted,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        users.forEach { user ->
          UserAvatar(
            user = user,
            isCurrentUser = user.userId == currentUserId,
            isClickable = isHost && user.userId != currentUserId,
            onClick = { onUserClick(user.userId, user.username) },
          )
        }
      }
    }
  }
}

@Composable
private fun UserAvatar(
  user: UserInfo,
  isCurrentUser: Boolean,
  isClickable: Boolean,
  onClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val interactionSource = remember(user.userId) { MutableInteractionSource() }
  val isFocused by interactionSource.collectIsFocusedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier =
      Modifier
        .width(74.dp)
        .then(
          if (isFocused) {
            Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.control).padding(2.dp)
          } else {
            Modifier
          }
        )
        .clip(SonanceStageTokens.shapes.control)
        .hoverable(interactionSource = interactionSource, enabled = isClickable)
        .focusable(interactionSource = interactionSource, enabled = isClickable)
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          enabled = isClickable,
          role = Role.Button,
          onClick = onClick,
        )
        .padding(4.dp),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Surface(
        modifier = Modifier.size(52.dp),
        shape = CircleShape,
        color =
          when {
            user.isHost -> colors.accent
            isCurrentUser -> colors.elevated
            else -> colors.tray
          },
        border =
          BorderStroke(
            width = if (isHovered) 1.6.dp else 1.dp,
            color = if (user.isHost) colors.accent else colors.borderStrong,
          ),
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
          Text(
            text = user.username.take(1).uppercase(),
            style = SonanceStageTokens.type.stageHeadline,
            color = if (user.isHost) colors.onAccent else colors.inkPrimary,
          )
        }
      }

      if (user.isHost || isCurrentUser) {
        Surface(
          modifier = Modifier.align(Alignment.BottomEnd).offset(x = 3.dp, y = 3.dp).size(20.dp),
          shape = CircleShape,
          color = if (user.isHost) colors.inkPrimary else colors.secondary,
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
              painter = painterResource(if (user.isHost) R.drawable.crown else R.drawable.person),
              contentDescription = null,
              tint = colors.canvas,
              modifier = Modifier.size(11.dp),
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    Text(
      text = user.username,
      style =
        SonanceStageTokens.type.caption.copy(
          fontWeight = if (isCurrentUser) FontWeight.Bold else FontWeight.Medium,
        ),
      color = colors.inkPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
    )

    if (user.isHost) {
      Text(
        text = stringResource(R.string.host_label),
        style = SonanceStageTokens.type.microTag,
        color = colors.accent,
      )
    } else if (isCurrentUser) {
      Text(
        text = stringResource(R.string.you_label),
        style = SonanceStageTokens.type.microTag,
        color = colors.inkMuted,
      )
    }
  }
}

@Composable
private fun PendingJoinRequestsSection(
  requests: List<JoinRequestPayload>,
  onApprove: (String) -> Unit,
  onReject: (String) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = SonanceStageTokens.shapes.sleeveMirror,
    color = colors.sleeve,
    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "${stringResource(R.string.pending_requests)} (${requests.size})",
        style = SonanceStageTokens.type.sectionTitle,
        color = colors.inkPrimary,
      )

      requests.forEach { request ->
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        ) {
          Surface(
            modifier = Modifier.size(40.dp),
            shape = CircleShape,
            color = colors.elevated,
            border = BorderStroke(1.dp, colors.border),
          ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
              Text(
                text = request.username.take(1).uppercase(),
                style = SonanceStageTokens.type.labelStrong,
                color = colors.inkPrimary,
              )
            }
          }
          Spacer(Modifier.width(12.dp))
          Text(
            text = request.username,
            style = SonanceStageTokens.type.labelStrong,
            color = colors.inkPrimary,
            modifier = Modifier.weight(1f),
          )
          ApprovalActionButtons(
            onApprove = { onApprove(request.userId) },
            onReject = { onReject(request.userId) },
          )
        }
      }
    }
  }
}

@Composable
private fun PendingSuggestionsSection(
  suggestions: List<SuggestionReceivedPayload>,
  onApprove: (String) -> Unit,
  onReject: (String) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = SonanceStageTokens.shapes.sleeve,
    color = colors.sleeve,
    border = BorderStroke(1.dp, colors.border),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "${stringResource(R.string.pending_suggestions)} (${suggestions.size})",
        style = SonanceStageTokens.type.sectionTitle,
        color = colors.inkPrimary,
      )

      suggestions.forEach { suggestion ->
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.queue_music),
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(22.dp),
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = suggestion.trackInfo.title,
              style = SonanceStageTokens.type.labelStrong,
              color = colors.inkPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = suggestion.fromUsername,
              style = SonanceStageTokens.type.caption,
              color = colors.inkSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          ApprovalActionButtons(
            onApprove = { onApprove(suggestion.suggestionId) },
            onReject = { onReject(suggestion.suggestionId) },
          )
        }
      }
    }
  }
}

@Composable
private fun ApprovalActionButtons(onApprove: () -> Unit, onReject: () -> Unit) {
  val colors = SonanceStageTokens.colors
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    StageKeyButton(
      contentDescription = stringResource(R.string.approve),
      onClick = onApprove,
      size = 38.dp,
      shape = SonanceStageTokens.shapes.tag,
      containerColor = colors.success.copy(alpha = 0.16f),
      contentColor = colors.success,
    ) {
      Icon(
        painter = painterResource(R.drawable.check),
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
    }
    StageKeyButton(
      contentDescription = stringResource(R.string.reject),
      onClick = onReject,
      size = 38.dp,
      shape = SonanceStageTokens.shapes.tag,
      containerColor = colors.error.copy(alpha = 0.14f),
      contentColor = colors.error,
    ) {
      Icon(
        painter = painterResource(R.drawable.close),
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun JoinCreateRoomSection(
  usernameInput: String,
  onUsernameChange: (String) -> Unit,
  roomCodeInput: String,
  onRoomCodeChange: (String) -> Unit,
  savedUsername: String,
  isJoiningRoom: Boolean,
  isCreatingRoom: Boolean,
  joinErrorMessage: String?,
  waitingForApprovalText: String,
  bringIntoViewRequester: BringIntoViewRequester,
  onCreateRoom: () -> Unit,
  onJoinRoom: () -> Unit,
  onFieldFocused: () -> Unit = {},
) {
  val colors = SonanceStageTokens.colors
  var selectedTab by rememberSaveable { mutableStateOf(0) }
  val createLabel = stringResource(R.string.create_room)
  val joinLabel = stringResource(R.string.join_room)

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = SonanceStageTokens.shapes.stageHero,
    color = colors.sleeve,
    border = BorderStroke(1.dp, colors.borderStrong),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      StageSegmentedTabs(
        items = listOf(0, 1),
        selectedItem = selectedTab,
        onSelect = { selectedTab = it },
        labelProvider = { if (it == 0) createLabel else joinLabel },
        modifier = Modifier.fillMaxWidth(),
      )

      StageInputField(
        value = usernameInput,
        onValueChange = onUsernameChange,
        placeholder = stringResource(R.string.enter_username),
        leadingIcon = {
          Icon(
            painter = painterResource(R.drawable.person),
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(18.dp),
          )
        },
        keyboardOptions = KeyboardOptions(imeAction = if (selectedTab == 0) ImeAction.Done else ImeAction.Next),
        keyboardActions =
          KeyboardActions(
            onDone = { if (selectedTab == 0) onCreateRoom() }
          ),
        modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) onFieldFocused() },
      )

      AnimatedVisibility(
        visible = selectedTab == 1,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
      ) {
        StageInputField(
          value = roomCodeInput,
          onValueChange = { if (it.length <= 8) onRoomCodeChange(it.uppercase()) },
          placeholder = stringResource(R.string.enter_room_code),
          helperText = "8 karakter kode room (${roomCodeInput.length}/8)",
          leadingIcon = {
            Icon(
              painter = painterResource(R.drawable.group),
              contentDescription = null,
              tint = colors.accent,
              modifier = Modifier.size(18.dp),
            )
          },
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
          keyboardActions = KeyboardActions(onGo = { onJoinRoom() }),
          modifier =
            Modifier
              .fillMaxWidth()
              .bringIntoViewRequester(bringIntoViewRequester)
              .onFocusChanged { if (it.isFocused) onFieldFocused() },
        )
      }

      if (isJoiningRoom) {
        StageStatusStrip(message = waitingForApprovalText)
      }

      if (!joinErrorMessage.isNullOrBlank()) {
        StageStatusStrip(message = joinErrorMessage, isError = true)
      }

      val hasUsername = usernameInput.trim().isNotBlank() || savedUsername.isNotBlank()
      val hasRoomCode = roomCodeInput.trim().length == 8
      val isBusy = isCreatingRoom || isJoiningRoom

      if (selectedTab == 0) {
        val reason =
          when {
            isBusy -> "Sedang membuat room..."
            !hasUsername -> "Isi nama pengguna terlebih dahulu"
            else -> null
          }
        StageActionButton(
          label = createLabel,
          onClick = onCreateRoom,
          tone = StageButtonTone.Primary,
          leadingIconRes = R.drawable.add,
          enabled = hasUsername && !isBusy,
          disabledReason = reason,
          isLoading = isCreatingRoom,
          fillWidth = true,
          minHeight = 48.dp,
        )
      } else {
        val reason =
          when {
            isBusy -> "Menunggu persetujuan host..."
            !hasUsername -> "Isi nama pengguna terlebih dahulu"
            !hasRoomCode -> "Masukkan 8 karakter kode room"
            else -> null
          }
        StageActionButton(
          label = joinLabel,
          onClick = onJoinRoom,
          tone = StageButtonTone.Primary,
          leadingIconRes = R.drawable.login,
          enabled = hasUsername && hasRoomCode && !isBusy,
          disabledReason = reason,
          isLoading = isJoiningRoom,
          fillWidth = true,
          minHeight = 48.dp,
        )
      }
    }
  }
}

@Composable
private fun ParticipantControlCard(
  allowParticipantControl: Boolean,
  onAllowParticipantControlChange: (Boolean) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  StageSurfaceRow(
    onClick = { onAllowParticipantControlChange(!allowParticipantControl) },
    selected = allowParticipantControl,
    modifier =
      Modifier.semantics {
        stateDescription =
          if (allowParticipantControl) "Kontrol peserta aktif" else "Hanya host"
      },
  ) {
    Icon(
      painter = painterResource(R.drawable.music_note),
      contentDescription = null,
      tint = if (allowParticipantControl) colors.accent else colors.inkSecondary,
      modifier = Modifier.size(20.dp),
    )
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = stringResource(R.string.listen_together_allow_participant_control),
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
      )
      Text(
        text = stringResource(R.string.listen_together_allow_participant_control_desc),
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
      )
    }
    Surface(
      shape = SonanceStageTokens.shapes.tag,
      color = if (allowParticipantControl) colors.accent else colors.elevated,
    ) {
      Text(
        text = if (allowParticipantControl) "ON" else "OFF",
        style = SonanceStageTokens.type.microTag,
        color = if (allowParticipantControl) colors.onAccent else colors.inkMuted,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      )
    }
  }
}

@Composable
private fun SettingsLinkCard(onClick: () -> Unit) {
  val colors = SonanceStageTokens.colors
  StageSurfaceRow(onClick = onClick) {
    Icon(
      painter = painterResource(R.drawable.settings),
      contentDescription = null,
      tint = colors.accent,
      modifier = Modifier.size(20.dp),
    )
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = stringResource(R.string.settings),
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
      )
      Text(
        text = stringResource(R.string.listen_together_settings_desc),
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
      )
    }
    Icon(
      painter = painterResource(R.drawable.arrow_forward),
      contentDescription = null,
      tint = colors.inkMuted,
      modifier = Modifier.size(16.dp),
    )
  }
}

@Composable
private fun HowItWorksCard() {
  val colors = SonanceStageTokens.colors
  val steps =
    listOf(
      "01" to ("Buat Room" to "Mulai sesi audio lalu bagikan 8 digit kode room ke temanmu."),
      "02" to ("Gabung Sesi" to "Masukkan kode room teman dan tunggu persetujuan host."),
      "03" to ("Putar Serentak" to "Musik tersinkron otomatis, lengkap dengan obrolan & usulan lagu."),
    )
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = SonanceStageTokens.shapes.sleeveMirror,
    color = colors.sleeve,
    border = BorderStroke(1.dp, colors.border),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = "PANDUAN SESI",
        style = SonanceStageTokens.type.microTag,
        color = colors.accent,
      )
      steps.forEach { (num, copy) ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Surface(
            shape = SonanceStageTokens.shapes.tag,
            color = colors.accent.copy(alpha = 0.14f),
          ) {
            Text(
              text = num,
              style = SonanceStageTokens.type.numericTabular,
              color = colors.accent,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = copy.first,
              style = SonanceStageTokens.type.labelStrong,
              color = colors.inkPrimary,
            )
            Text(
              text = copy.second,
              style = SonanceStageTokens.type.caption,
              color = colors.inkSecondary,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun NotConfiguredContent(onBack: () -> Unit) {
  val colors = SonanceStageTokens.colors
  Box(
    modifier = Modifier.fillMaxSize().background(colors.canvas),
    contentAlignment = Alignment.Center,
  ) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.padding(24.dp),
    ) {
      Icon(
        painter = painterResource(R.drawable.group),
        contentDescription = null,
        tint = colors.accent,
        modifier = Modifier.size(54.dp),
      )
      Text(
        text = stringResource(R.string.listen_together),
        style = SonanceStageTokens.type.stageHeadline,
        color = colors.inkPrimary,
      )
      Text(
        text = stringResource(R.string.listen_together_not_configured),
        style = SonanceStageTokens.type.body,
        textAlign = TextAlign.Center,
        color = colors.inkSecondary,
      )
      StageActionButton(
        label = "Kembali",
        onClick = onBack,
        tone = StageButtonTone.Secondary,
      )
    }
  }
}

@Composable
private fun UserActionDialog(
  username: String,
  onKick: () -> Unit,
  onPermanentKick: () -> Unit,
  onTransferOwnership: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  DefaultDialog(
    onDismiss = onDismiss,
    icon = {
      Icon(
        painter = painterResource(R.drawable.group),
        contentDescription = null,
        tint = colors.accent,
        modifier = Modifier.size(26.dp),
      )
    },
    title = {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = stringResource(R.string.manage_user),
          style = SonanceStageTokens.type.stageHeadline,
          color = colors.inkPrimary,
        )
        Text(
          text = username,
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
        )
      }
    },
    buttons = {
      StageActionButton(
        label = stringResource(android.R.string.cancel),
        onClick = onDismiss,
        tone = StageButtonTone.Ghost,
        minHeight = 38.dp,
      )
    },
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      StageSurfaceRow(onClick = onKick) {
        Icon(
          painter = painterResource(R.drawable.close),
          contentDescription = null,
          tint = colors.error,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.kick_user),
            style = SonanceStageTokens.type.labelStrong,
            color = colors.error,
          )
          Text(
            text = stringResource(R.string.kick_user_desc),
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
          )
        }
      }
      StageSurfaceRow(onClick = onPermanentKick) {
        Icon(
          painter = painterResource(R.drawable.close),
          contentDescription = null,
          tint = colors.error,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.permanently_kick_user),
            style = SonanceStageTokens.type.labelStrong,
            color = colors.inkPrimary,
          )
          Text(
            text = stringResource(R.string.permanently_kick_user_desc),
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
          )
        }
      }
      StageSurfaceRow(onClick = onTransferOwnership) {
        Icon(
          painter = painterResource(R.drawable.crown),
          contentDescription = null,
          tint = colors.accent,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.transfer_ownership),
            style = SonanceStageTokens.type.labelStrong,
            color = colors.inkPrimary,
          )
          Text(
            text = stringResource(R.string.transfer_ownership_desc),
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
          )
        }
      }
    }
  }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
  clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}
