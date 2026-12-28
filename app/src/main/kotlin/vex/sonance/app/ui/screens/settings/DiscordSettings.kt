/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package vex.sonance.app.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.DiscordActivityButton1CustomUrlKey
import vex.sonance.app.constants.DiscordActivityButton1EnabledKey
import vex.sonance.app.constants.DiscordActivityButton1LabelKey
import vex.sonance.app.constants.DiscordActivityButton1UrlSourceKey
import vex.sonance.app.constants.DiscordActivityButton2CustomUrlKey
import vex.sonance.app.constants.DiscordActivityButton2EnabledKey
import vex.sonance.app.constants.DiscordActivityButton2LabelKey
import vex.sonance.app.constants.DiscordActivityButton2UrlSourceKey
import vex.sonance.app.constants.DiscordActivityTypeKey
import vex.sonance.app.constants.DiscordAvatarUrlKey
import vex.sonance.app.constants.DiscordLargeImageCustomUrlKey
import vex.sonance.app.constants.DiscordLargeImageTypeKey
import vex.sonance.app.constants.DiscordNameKey
import vex.sonance.app.constants.DiscordShowWhenPausedKey
import vex.sonance.app.constants.DiscordSmallImageCustomUrlKey
import vex.sonance.app.constants.DiscordSmallImageTypeKey
import vex.sonance.app.constants.DiscordTokenExpiresAtKey
import vex.sonance.app.constants.DiscordTokenKey
import vex.sonance.app.constants.DiscordUsernameKey
import vex.sonance.app.constants.EnableDiscordRPCKey
import vex.sonance.app.db.entities.Song
import vex.sonance.app.discord.DiscordOAuthRepository
import vex.sonance.app.ui.component.DefaultDialog
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageSettingsChoiceDialog
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsNavRow
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.component.StageSettingsToggleRow
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.component.TextFieldDialog
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.DiscordRPC
import vex.sonance.app.utils.makeTimeString
import vex.sonance.app.utils.rememberPreference

private enum class DiscordAuthorizationUiMode {
  Idle,
  Waiting,
  Success,
  Failure,
}

private sealed interface DiscordDialogState {
  data class Choice(
    val title: String,
    val current: String,
    val options: List<String>,
    val labelFor: (String) -> String,
    val onSelect: (String) -> Unit,
  ) : DiscordDialogState

  data class UrlEdit(
    val title: String,
    val currentValue: String,
    val onSave: (String) -> Unit,
  ) : DiscordDialogState

  data object ManualToken : DiscordDialogState

  data object LogoutConfirm : DiscordDialogState
}

private val DISCORD_IMAGE_OPTIONS = listOf("thumbnail", "artist", "appicon", "custom")
private val DISCORD_SMALL_IMAGE_OPTIONS =
  listOf("thumbnail", "artist", "appicon", "custom", "dontshow")
private val DISCORD_ACTIVITY_TYPE_OPTIONS =
  listOf("PLAYING", "STREAMING", "LISTENING", "WATCHING", "COMPETING")

/**
 * Settings screen for Discord account authorization, Rich Presence customization, and live preview.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscordSettings(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val playerConnection = LocalPlayerConnection.current
  val song = playerConnection?.currentSong?.collectAsStateWithLifecycle(initialValue = null)?.value

  var discordToken by rememberPreference(DiscordTokenKey, "")
  var discordUsername by rememberPreference(DiscordUsernameKey, "")
  var discordName by rememberPreference(DiscordNameKey, "")
  var discordAvatarUrl by rememberPreference(DiscordAvatarUrlKey, "")
  var discordTokenExpiresAt by rememberPreference(DiscordTokenExpiresAtKey, 0L)

  var authorizedToken by rememberSaveable { mutableStateOf("") }
  var authorizedUsername by rememberSaveable { mutableStateOf("") }
  var authorizedName by rememberSaveable { mutableStateOf("") }
  var authorizedAvatarUrl by rememberSaveable { mutableStateOf("") }

  var dialogState by remember { mutableStateOf<DiscordDialogState?>(null) }
  var authorizationUiModeName by rememberSaveable {
    mutableStateOf(DiscordAuthorizationUiMode.Idle.name)
  }
  var authorizationMessage by rememberSaveable { mutableStateOf<String?>(null) }
  var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

  val authorizationUiMode =
    remember(authorizationUiModeName) {
      DiscordAuthorizationUiMode.valueOf(authorizationUiModeName)
    }

  LaunchedEffect(discordTokenExpiresAt) {
    currentTimeMillis = System.currentTimeMillis()
    if (discordTokenExpiresAt > currentTimeMillis) {
      delay((discordTokenExpiresAt - currentTimeMillis).coerceAtLeast(1_000L))
      currentTimeMillis = System.currentTimeMillis()
    }
  }

  LaunchedEffect(discordToken) {
    if (discordToken.isBlank()) {
      authorizedToken = ""
      authorizedUsername = ""
      authorizedName = ""
      authorizedAvatarUrl = ""
      return@LaunchedEffect
    }
    if (discordToken == authorizedToken) authorizedToken = ""
    runCatching { DiscordOAuthRepository.fetchAccount(discordToken) }
      .onSuccess { account ->
        discordUsername = account.username
        discordName = account.displayName
        discordAvatarUrl = account.avatarUrl.orEmpty()
      }
      .onFailure { Timber.tag("DiscordSettings").w(it, "Discord account lookup failed") }
  }

  val (discordRPC, onDiscordRPCChange) = rememberPreference(EnableDiscordRPCKey, true)
  LaunchedEffect(discordToken, discordRPC) {
    if (!discordRPC || discordToken.isBlank()) DiscordPresenceManager.stop()
  }

  val activeToken = authorizedToken.ifBlank { discordToken }
  val activeUsername = authorizedUsername.ifBlank { discordUsername }
  val activeName = authorizedName.ifBlank { discordName }
  val activeAvatarUrl = authorizedAvatarUrl.ifBlank { discordAvatarUrl }
  val isLoggedIn = remember(activeToken) { activeToken.isNotBlank() }
  val isAccessTokenExpired =
    remember(isLoggedIn, discordTokenExpiresAt, currentTimeMillis) {
      isLoggedIn && discordTokenExpiresAt > 0L && currentTimeMillis >= discordTokenExpiresAt
    }
  val accountDisplayName =
    remember(isLoggedIn, activeName, activeUsername, context) {
      when {
        activeName.isNotBlank() -> activeName
        activeUsername.isNotBlank() -> activeUsername
        isLoggedIn -> context.getString(R.string.account)
        else -> context.getString(R.string.not_logged_in)
      }
    }

  val launchAuthorization = {
    authorizationMessage = null
    authorizationUiModeName = DiscordAuthorizationUiMode.Waiting.name
  }

  LaunchedEffect(authorizationUiMode) {
    val isTerminal =
      authorizationUiMode == DiscordAuthorizationUiMode.Success ||
        authorizationUiMode == DiscordAuthorizationUiMode.Failure
    if (!isTerminal) return@LaunchedEffect
    delay(2_600)
    if (authorizationUiModeName == authorizationUiMode.name) {
      authorizationUiModeName = DiscordAuthorizationUiMode.Idle.name
      authorizationMessage = null
    }
  }

  BackHandler(enabled = authorizationUiMode == DiscordAuthorizationUiMode.Waiting) {
    authorizationUiModeName = DiscordAuthorizationUiMode.Idle.name
    authorizationMessage = null
  }

  val (largeImageType, onLargeImageTypeChange) =
    rememberPreference(DiscordLargeImageTypeKey, "thumbnail")
  val (largeImageCustomUrl, onLargeImageCustomUrlChange) =
    rememberPreference(DiscordLargeImageCustomUrlKey, "")
  val (smallImageType, onSmallImageTypeChange) =
    rememberPreference(DiscordSmallImageTypeKey, "artist")
  val (smallImageCustomUrl, onSmallImageCustomUrlChange) =
    rememberPreference(DiscordSmallImageCustomUrlKey, "")
  var isRefreshing by remember { mutableStateOf(false) }
  var refreshNote by remember { mutableStateOf<String?>(null) }

  val (button1Label) = rememberPreference(DiscordActivityButton1LabelKey, "Listen on YouTube Music")
  val (button1Enabled) = rememberPreference(DiscordActivityButton1EnabledKey, true)
  val (button2Label, onButton2LabelChange) =
    rememberPreference(DiscordActivityButton2LabelKey, "Go to Sonance")
  val (button2Enabled) = rememberPreference(DiscordActivityButton2EnabledKey, true)
  val (button1UrlSource) = rememberPreference(DiscordActivityButton1UrlSourceKey, "songurl")
  val (button1CustomUrl) = rememberPreference(DiscordActivityButton1CustomUrlKey, "")
  val (button2UrlSource) = rememberPreference(DiscordActivityButton2UrlSourceKey, "custom")
  val (button2CustomUrl, onButton2CustomUrlChange) =
    rememberPreference(DiscordActivityButton2CustomUrlKey, DiscordRPC.SONANCE_WEB_URL)
  val (activityType, onActivityTypeChange) = rememberPreference(DiscordActivityTypeKey, "LISTENING")
  var showWhenPaused by rememberPreference(DiscordShowWhenPausedKey, true)

  LaunchedEffect(button2Label, button2CustomUrl) {
    if (button2Label == "Go to Echo Music") onButton2LabelChange("Go to Sonance")
    if (shouldMigrateButton2Url(button2CustomUrl)) {
      onButton2CustomUrlChange(DiscordRPC.SONANCE_WEB_URL)
    }
  }

  val activityTypeLabels = DISCORD_ACTIVITY_TYPE_OPTIONS.associateWith {
    discordActivityTypeLabel(it)
  }
  val imageTypeLabels = DISCORD_SMALL_IMAGE_OPTIONS.associateWith { discordImageTypeLabel(it) }

  val applyExtractedToken: (String) -> Unit = { token ->
    authorizedToken = token
    discordToken = token
    discordTokenExpiresAt = 0L
    authorizationMessage = context.getString(R.string.discord_authorization_success)
    authorizationUiModeName = DiscordAuthorizationUiMode.Success.name
    if (discordRPC && playerConnection != null) {
      coroutineScope.launch {
        DiscordPresenceManager.updatePresence(
          context = context,
          token = token,
          song = song,
          positionMs = playerConnection.player.currentPosition,
          isPaused = !playerConnection.player.isPlaying,
        )
      }
    }
  }

  DiscordSettingsDialogs(
    state = dialogState,
    onDismiss = { dialogState = null },
    onConfirmLogout = {
      coroutineScope.launch { DiscordOAuthRepository.clearSession(context) }
      authorizedToken = ""
      authorizedUsername = ""
      authorizedName = ""
      authorizedAvatarUrl = ""
      discordToken = ""
      DiscordPresenceManager.stop()
      authorizationUiModeName = DiscordAuthorizationUiMode.Idle.name
      authorizationMessage = null
      dialogState = null
    },
    onManualTokenSubmitted = { raw ->
      dialogState = null
      raw.trim().takeIf { it.length >= 24 }?.let(applyExtractedToken)
    },
  )

  if (authorizationUiMode == DiscordAuthorizationUiMode.Waiting) {
    Dialog(
      onDismissRequest = {
        authorizationUiModeName = DiscordAuthorizationUiMode.Idle.name
        authorizationMessage = null
      },
      properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
      Surface(modifier = Modifier.fillMaxSize()) {
        DiscordTokenWebView(
          onDismiss = {
            authorizationUiModeName = DiscordAuthorizationUiMode.Idle.name
            authorizationMessage = null
          },
          onTokenExtracted = applyExtractedToken,
        )
      }
    }
  }

  StageSettingsScaffold(
    kicker = stringResource(R.string.discord_connection_settings),
    title = stringResource(R.string.discord_integration),
    navController = navController,
    actions = {
      DiscordTopBarOverflowMenu(
        onManualTokenClick = { dialogState = DiscordDialogState.ManualToken },
        onExperimentalClick = { navController.navigate("settings/discord/experimental") },
      )
    },
  ) {
    DiscordConnectionNoticeCard()

    DiscordAccountCard(
      accountDisplayName = accountDisplayName,
      activeUsername = activeUsername,
      activeAvatarUrl = activeAvatarUrl,
      isLoggedIn = isLoggedIn,
      isAccessTokenExpired = isAccessTokenExpired,
      authorizationUiMode = authorizationUiMode,
      authorizationMessage = authorizationMessage,
      discordRPC = discordRPC,
      isRefreshing = isRefreshing,
      refreshNote = refreshNote,
      canRefresh = discordRPC && isLoggedIn && !isRefreshing && playerConnection != null,
      onAuthButtonClick = {
        if (isLoggedIn) dialogState = DiscordDialogState.LogoutConfirm else launchAuthorization()
      },
      onReauthorizeClick = launchAuthorization,
      onToggleRpc = { checked ->
        onDiscordRPCChange(checked)
        if (checked && !isLoggedIn) launchAuthorization()
      },
      onRefreshPresence = {
        val conn = playerConnection ?: return@DiscordAccountCard
        if (isRefreshing) return@DiscordAccountCard
        coroutineScope.launch {
          isRefreshing = true
          val ok =
            DiscordPresenceManager.updatePresence(
              context = context,
              token = activeToken,
              song = song,
              positionMs = conn.player.currentPosition,
              isPaused = !conn.player.isPlaying,
            )
          isRefreshing = false
          refreshNote = formatPresenceRefreshNote(context, ok)
        }
      },
    )

    DiscordActivityContentSection(
      showWhenPaused = showWhenPaused,
      onShowWhenPausedChange = { showWhenPaused = it },
      activityTypeValue = activityTypeLabels[activityType] ?: activityType,
      onPickActivityType = {
        dialogState =
          DiscordDialogState.Choice(
            title = context.getString(R.string.discord_activity_type),
            current = activityType,
            options = DISCORD_ACTIVITY_TYPE_OPTIONS,
            labelFor = { activityTypeLabels[it] ?: it },
            onSelect = onActivityTypeChange,
          )
      },
    )

    DiscordImageOptionsSection(
      largeImageType = largeImageType,
      largeImageCustomUrl = largeImageCustomUrl,
      smallImageType = smallImageType,
      smallImageCustomUrl = smallImageCustomUrl,
      imageTypeLabels = imageTypeLabels,
      onPickLargeImage = {
        dialogState =
          DiscordDialogState.Choice(
            title = context.getString(R.string.large_image),
            current = largeImageType,
            options = DISCORD_IMAGE_OPTIONS,
            labelFor = { imageTypeLabels[it] ?: it },
            onSelect = onLargeImageTypeChange,
          )
      },
      onEditLargeImageUrl = {
        dialogState =
          DiscordDialogState.UrlEdit(
            title = context.getString(R.string.large_image_custom_url),
            currentValue = largeImageCustomUrl,
            onSave = onLargeImageCustomUrlChange,
          )
      },
      onPickSmallImage = {
        dialogState =
          DiscordDialogState.Choice(
            title = context.getString(R.string.small_image),
            current = smallImageType,
            options = DISCORD_SMALL_IMAGE_OPTIONS,
            labelFor = { imageTypeLabels[it] ?: it },
            onSelect = onSmallImageTypeChange,
          )
      },
      onEditSmallImageUrl = {
        dialogState =
          DiscordDialogState.UrlEdit(
            title = context.getString(R.string.small_image_custom_url),
            currentValue = smallImageCustomUrl,
            onSave = onSmallImageCustomUrlChange,
          )
      },
      onOpenButtons = { navController.navigate("settings/discord/experimental") },
    )

    StageSettingsGroup(title = stringResource(R.string.preview)) {
      RichPresence(
        song = song,
        currentPlaybackTimeMillis = playerConnection?.player?.currentPosition ?: 0L,
        activityType = activityType,
        largeImageType = largeImageType,
        largeImageCustomUrl = largeImageCustomUrl,
        smallImageType = smallImageType,
        smallImageCustomUrl = smallImageCustomUrl,
        button1Label = button1Label,
        button1Enabled = button1Enabled,
        button1UrlSource = button1UrlSource,
        button1CustomUrl = button1CustomUrl,
        button2Label = button2Label,
        button2Enabled = button2Enabled,
        button2UrlSource = button2UrlSource,
        button2CustomUrl = button2CustomUrl,
        isPlaying = playerConnection?.isPlaying?.value ?: false,
      )
    }
  }
}

@Composable
private fun DiscordTopBarOverflowMenu(
  onManualTokenClick: () -> Unit,
  onExperimentalClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  var expanded by remember { mutableStateOf(false) }

  Box {
    StageKeyButton(
      onClick = { expanded = true },
      size = 38.dp,
    ) {
      Icon(
        painter = painterResource(R.drawable.more_vert),
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
    }
    DropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
      containerColor = colors.elevated,
    ) {
      DropdownMenuItem(
        text = { Text("Input Token Manual", style = SonanceStageTokens.type.body) },
        onClick = {
          expanded = false
          onManualTokenClick()
        },
        colors =
          MenuDefaults.itemColors(
            textColor = colors.inkPrimary,
            leadingIconColor = colors.accent,
          ),
        leadingIcon = {
          Icon(
            painterResource(R.drawable.token),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
        },
      )
      DropdownMenuItem(
        text = { Text(stringResource(R.string.experiment_settings), style = SonanceStageTokens.type.body) },
        onClick = {
          expanded = false
          onExperimentalClick()
        },
        colors =
          MenuDefaults.itemColors(
            textColor = colors.inkPrimary,
            leadingIconColor = colors.accent,
          ),
        leadingIcon = {
          Icon(
            painterResource(R.drawable.bug_report),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
        },
      )
    }
  }
}

@Composable
private fun DiscordConnectionNoticeCard() {
  val colors = SonanceStageTokens.colors
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(SonanceStageTokens.shapes.sleeve)
        .background(colors.warning.copy(alpha = if (colors.isDark) 0.10f else 0.09f))
        .border(
          1.dp,
          colors.warning.copy(alpha = if (colors.isDark) 0.35f else 0.42f),
          SonanceStageTokens.shapes.sleeve,
        )
        .padding(14.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.Top,
  ) {
    Icon(
      painter = painterResource(R.drawable.warning),
      contentDescription = null,
      tint = colors.warning,
      modifier = Modifier.padding(top = 2.dp).size(18.dp),
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = stringResource(R.string.discord_connection_notice_title),
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
      )
      Text(
        text = stringResource(R.string.discord_connection_notice_body),
        style = SonanceStageTokens.type.caption.copy(lineHeight = 18.sp),
        color = colors.inkSecondary,
      )
    }
  }
}

@Composable
private fun DiscordAccountCard(
  accountDisplayName: String,
  activeUsername: String,
  activeAvatarUrl: String,
  isLoggedIn: Boolean,
  isAccessTokenExpired: Boolean,
  authorizationUiMode: DiscordAuthorizationUiMode,
  authorizationMessage: String?,
  discordRPC: Boolean,
  isRefreshing: Boolean,
  refreshNote: String?,
  canRefresh: Boolean,
  onAuthButtonClick: () -> Unit,
  onReauthorizeClick: () -> Unit,
  onToggleRpc: (Boolean) -> Unit,
  onRefreshPresence: () -> Unit,
) {
  val colors = SonanceStageTokens.colors

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .clip(SonanceStageTokens.shapes.sleeve)
          .background(colors.tray)
          .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.sleeve)
          .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Box(
          modifier =
            Modifier.size(56.dp)
              .clip(CircleShape)
              .background(colors.sleeve)
              .border(1.5.dp, colors.accent.copy(alpha = 0.55f), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            painter = painterResource(R.drawable.discord),
            contentDescription = null,
            modifier = Modifier.size(28.dp),
            tint = colors.accent,
          )
          activeAvatarUrl
            .takeIf { it.isNotBlank() }
            ?.let { url ->
              AsyncImage(
                model = url,
                contentDescription = accountDisplayName,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
              )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = accountDisplayName,
            style = SonanceStageTokens.type.title.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp),
            color = colors.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text =
              when {
                activeUsername.isNotBlank() -> "@$activeUsername"
                isLoggedIn -> stringResource(R.string.discord_account_ready)
                else -> stringResource(R.string.discord_login_description)
              },
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
        StageActionButton(
          label =
            stringResource(
              if (isLoggedIn) R.string.action_logout else R.string.discord_open_authorization
            ),
          onClick = onAuthButtonClick,
          enabled = authorizationUiMode != DiscordAuthorizationUiMode.Waiting,
          tone = if (isLoggedIn) StageButtonTone.Secondary else StageButtonTone.Primary,
        )
      }

      AnimatedVisibility(visible = authorizationUiMode != DiscordAuthorizationUiMode.Idle) {
        StageStatusStrip(
          message =
            when (authorizationUiMode) {
              DiscordAuthorizationUiMode.Waiting ->
                stringResource(R.string.discord_waiting_for_authorization)
              DiscordAuthorizationUiMode.Success ->
                authorizationMessage ?: stringResource(R.string.discord_authorization_success)
              DiscordAuthorizationUiMode.Failure ->
                authorizationMessage ?: stringResource(R.string.discord_authorization_failed)
              DiscordAuthorizationUiMode.Idle -> ""
            },
          isError = authorizationUiMode == DiscordAuthorizationUiMode.Failure,
        )
      }

      AnimatedVisibility(
        visible = isAccessTokenExpired && authorizationUiMode == DiscordAuthorizationUiMode.Idle
      ) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(SonanceStageTokens.shapes.control)
              .background(colors.error.copy(alpha = 0.10f))
              .border(1.dp, colors.error.copy(alpha = 0.45f), SonanceStageTokens.shapes.control)
              .padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = stringResource(R.string.discord_reauthorize_required_title),
            style = SonanceStageTokens.type.caption,
            color = colors.error,
            modifier = Modifier.weight(1f),
          )
          StageActionButton(
            label = stringResource(R.string.discord_reauthorize_action),
            onClick = onReauthorizeClick,
            tone = StageButtonTone.Danger,
          )
        }
      }
    }

    StageSettingsToggleRow(
      iconRes = R.drawable.discord,
      title = "Discord Rich Presence",
      subtitle = "Tampilkan aktivitas lagu di profil Discord",
      checked = discordRPC,
      onCheckedChange = onToggleRpc,
    )

    StageSurfaceRow(
      onClick = onRefreshPresence,
      enabled = canRefresh,
    ) {
      Icon(
        painter = painterResource(R.drawable.update),
        contentDescription = null,
        tint = if (canRefresh) colors.accent else colors.disabledInk,
        modifier = Modifier.size(20.dp),
      )
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = stringResource(R.string.refresh),
          style = SonanceStageTokens.type.labelStrong,
          color = if (canRefresh) colors.inkPrimary else colors.disabledInk,
        )
        Text(
          text = refreshNote ?: stringResource(R.string.description_refresh),
          style = SonanceStageTokens.type.caption,
          color = if (canRefresh) colors.inkSecondary else colors.disabledInk,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(Modifier.width(8.dp))
      if (isRefreshing) {
        CircularProgressIndicator(
          modifier = Modifier.size(18.dp),
          strokeWidth = 2.dp,
          color = colors.accent,
        )
      } else {
        StageActionButton(
          label = stringResource(R.string.refresh),
          onClick = onRefreshPresence,
          enabled = canRefresh,
          tone = StageButtonTone.Secondary,
        )
      }
    }
  }
}

@Composable
private fun DiscordActivityContentSection(
  showWhenPaused: Boolean,
  onShowWhenPausedChange: (Boolean) -> Unit,
  activityTypeValue: String,
  onPickActivityType: () -> Unit,
) {
  StageSettingsGroup(title = stringResource(R.string.discord_activity_content)) {
    StageSettingsToggleRow(
      iconRes = R.drawable.pause,
      title = stringResource(R.string.discord_show_when_paused),
      subtitle = stringResource(R.string.discord_show_when_paused_desc),
      checked = showWhenPaused,
      onCheckedChange = onShowWhenPausedChange,
    )
    StageSettingsNavRow(
      iconRes = R.drawable.discord,
      title = stringResource(R.string.discord_activity_type),
      valueBadge = activityTypeValue,
      onClick = onPickActivityType,
    )
  }
}

@Composable
private fun DiscordImageOptionsSection(
  largeImageType: String,
  largeImageCustomUrl: String,
  smallImageType: String,
  smallImageCustomUrl: String,
  imageTypeLabels: Map<String, String>,
  onPickLargeImage: () -> Unit,
  onEditLargeImageUrl: () -> Unit,
  onPickSmallImage: () -> Unit,
  onEditSmallImageUrl: () -> Unit,
  onOpenButtons: () -> Unit,
) {
  StageSettingsGroup(title = stringResource(R.string.discord_image_options)) {
    StageSettingsNavRow(
      iconRes = R.drawable.image,
      title = stringResource(R.string.large_image),
      valueBadge = imageTypeLabels[largeImageType] ?: largeImageType,
      onClick = onPickLargeImage,
    )
    if (largeImageType == "custom") {
      StageSettingsNavRow(
        iconRes = R.drawable.link,
        title = stringResource(R.string.large_image_custom_url),
        subtitle = largeImageCustomUrl.ifBlank { "Belum diisi" },
        onClick = onEditLargeImageUrl,
      )
    }
    StageSettingsNavRow(
      iconRes = R.drawable.image,
      title = stringResource(R.string.small_image),
      valueBadge = imageTypeLabels[smallImageType] ?: smallImageType,
      onClick = onPickSmallImage,
    )
    if (smallImageType == "custom") {
      StageSettingsNavRow(
        iconRes = R.drawable.link,
        title = stringResource(R.string.small_image_custom_url),
        subtitle = smallImageCustomUrl.ifBlank { stringResource(R.string.status_empty_value) },
        onClick = onEditSmallImageUrl,
      )
    }
    StageSettingsNavRow(
      iconRes = R.drawable.bug_report,
      title = stringResource(R.string.discord_activity_buttons),
      subtitle = stringResource(R.string.discord_activity_buttons_desc),
      onClick = onOpenButtons,
    )
  }
}

@Composable
private fun DiscordSettingsDialogs(
  state: DiscordDialogState?,
  onDismiss: () -> Unit,
  onConfirmLogout: () -> Unit,
  onManualTokenSubmitted: (String) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  when (state) {
    is DiscordDialogState.Choice ->
      StageSettingsChoiceDialog(
        title = state.title,
        values = state.options,
        current = state.current,
        valueText = { state.labelFor(it) },
        onSelect = { selection ->
          state.onSelect(selection)
          onDismiss()
        },
        onDismiss = onDismiss,
      )
    is DiscordDialogState.UrlEdit ->
      TextFieldDialog(
        title = { Text(state.title) },
        icon = { Icon(painterResource(R.drawable.link), null) },
        initialTextFieldValue = TextFieldValue(state.currentValue),
        isInputValid = { true },
        onDone = { value ->
          state.onSave(value.trim())
          onDismiss()
        },
        onDismiss = onDismiss,
      )
    DiscordDialogState.LogoutConfirm ->
      DefaultDialog(
        onDismiss = onDismiss,
        title = {
          Text(
            text = stringResource(R.string.logout_confirm_title),
            style = SonanceStageTokens.type.title.copy(fontSize = 18.sp),
            color = colors.inkPrimary,
          )
        },
        buttons = {
          StageActionButton(
            label = stringResource(R.string.logout_confirm_no),
            onClick = onDismiss,
            tone = StageButtonTone.Ghost,
          )
          StageActionButton(
            label = stringResource(R.string.logout_confirm_yes),
            onClick = onConfirmLogout,
            tone = StageButtonTone.Danger,
          )
        },
      ) {
        Text(
          text = stringResource(R.string.logout_confirm_message),
          style = SonanceStageTokens.type.body,
          color = colors.inkSecondary,
        )
      }
    DiscordDialogState.ManualToken ->
      TextFieldDialog(
        initialTextFieldValue = TextFieldValue(""),
        title = { Text(stringResource(R.string.discord_token_title)) },
        placeholder = { Text(stringResource(R.string.discord_token_paste_hint)) },
        onDone = onManualTokenSubmitted,
        onDismiss = onDismiss,
        singleLine = true,
        isInputValid = { it.trim().length >= 24 },
      )
    null -> Unit
  }
}

@Composable
private fun discordActivityTypeLabel(value: String): String =
  when (value) {
    "PLAYING" -> stringResource(R.string.discord_activity_type_playing_label)
    "STREAMING" -> stringResource(R.string.discord_activity_type_streaming_label)
    "LISTENING" -> stringResource(R.string.discord_activity_type_listening_label)
    "WATCHING" -> stringResource(R.string.discord_activity_type_watching_label)
    "COMPETING" -> "Competing"
    else -> value
  }

@Composable
private fun discordImageTypeLabel(value: String): String =
  when (value.lowercase()) {
    "thumbnail" -> "Sampul Album"
    "artist" -> "Foto Artis"
    "appicon" -> "Ikon Aplikasi"
    "custom" -> "Kustom"
    "dontshow" -> "Jangan Tampilkan"
    else -> value
  }

/** Live card preview mimicking how the active track appears on a Discord profile. */
@Composable
fun RichPresence(
  song: Song?,
  currentPlaybackTimeMillis: Long = 0L,
  activityType: String = "LISTENING",
  largeImageType: String = "thumbnail",
  largeImageCustomUrl: String = "",
  smallImageType: String = "artist",
  smallImageCustomUrl: String = "",
  button1Label: String = "Listen on YouTube Music",
  button1Enabled: Boolean = true,
  button1UrlSource: String = "songurl",
  button1CustomUrl: String = "",
  button2Label: String = "Go to Sonance",
  button2Enabled: Boolean = true,
  button2UrlSource: String = "custom",
  button2CustomUrl: String = DiscordRPC.SONANCE_WEB_URL,
  isPlaying: Boolean = false,
) {
  val colors = SonanceStageTokens.colors
  val context = LocalContext.current
  val artistFallback = stringResource(R.string.artist_name)
  val titleFallback = stringResource(R.string.song_title)

  val previewDetails = song?.song?.title?.ifBlank { titleFallback } ?: titleFallback
  val previewState =
    song?.artists?.joinToString { it.name }?.ifBlank { artistFallback } ?: artistFallback
  val previewAlbum =
    (song?.song?.albumName ?: song?.album?.title)
      ?.takeIf { it.isNotBlank() }
      ?.takeUnless { it == previewDetails || it == previewState }

  val button1Url = resolveDiscordButtonUrl(button1UrlSource, song, button1CustomUrl)
  val button2Url = resolveDiscordButtonUrl(button2UrlSource, song, button2CustomUrl)

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(SonanceStageTokens.shapes.sleeve)
        .background(colors.tray)
        .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.sleeve)
        .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    RichPresenceHeader(activityType = activityType, appName = "Sonance")

    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      RichPresenceArtwork(
        song = song,
        largeImageType = largeImageType,
        largeImageCustomUrl = largeImageCustomUrl,
        smallImageType = smallImageType,
        smallImageCustomUrl = smallImageCustomUrl,
      )

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = previewDetails,
          color = colors.inkPrimary,
          style = SonanceStageTokens.type.labelStrong.copy(fontSize = 15.sp),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = previewState,
          color = colors.inkSecondary,
          style = SonanceStageTokens.type.caption,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        previewAlbum?.let {
          Text(
            text = it,
            color = colors.inkMuted,
            style = SonanceStageTokens.type.microTag,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (song != null) {
          SongProgressBar(
            currentTimeMillis = currentPlaybackTimeMillis,
            durationMillis = song.song.duration * 1000L,
            isPlaying = isPlaying,
          )
        }
      }
    }

    RichPresenceActionButton(
      enabled = button1Enabled,
      label = button1Label,
      url = button1Url,
      onOpenUrl = { url -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) },
    )
    RichPresenceActionButton(
      enabled = button2Enabled,
      label = button2Label,
      url = button2Url,
      onOpenUrl = { url -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) },
    )
  }
}

@Composable
private fun RichPresenceHeader(activityType: String, appName: String) {
  val colors = SonanceStageTokens.colors
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(
      text = discordActivityTypeLabel(activityType),
      style = SonanceStageTokens.type.microTag,
      color = colors.accent,
      fontWeight = FontWeight.Bold,
    )
    Text(
      text = appName,
      style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.SemiBold),
      color = colors.inkPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun RichPresenceArtwork(
  song: Song?,
  largeImageType: String,
  largeImageCustomUrl: String,
  smallImageType: String,
  smallImageCustomUrl: String,
) {
  val colors = SonanceStageTokens.colors
  val songThumb = song?.song?.thumbnailUrl
  val artistThumb = song?.artists?.firstOrNull()?.thumbnailUrl

  val largeImageModel: Any? =
    when (largeImageType.lowercase()) {
      "thumbnail" -> songThumb
      "artist" -> artistThumb
      "appicon" -> R.drawable.ic_launcher_preview
      "custom" -> largeImageCustomUrl.ifBlank { songThumb }
      else -> songThumb
    }
  val smallImageModel: Any? =
    when (smallImageType.lowercase()) {
      "thumbnail" -> songThumb
      "artist" -> artistThumb
      "appicon" -> R.drawable.ic_launcher_preview
      "custom" -> smallImageCustomUrl.takeIf { it.isNotBlank() } ?: songThumb
      "dontshow",
      "none" -> null
      else -> artistThumb
    }

  Box(Modifier.size(84.dp)) {
    AsyncImage(
      model = largeImageModel,
      contentDescription = null,
      modifier =
        Modifier.size(76.dp)
          .clip(SonanceStageTokens.shapes.control)
          .background(colors.sleeve)
          .border(1.dp, colors.border, SonanceStageTokens.shapes.control),
    )
    smallImageModel?.let { model ->
      AsyncImage(
        model = model,
        contentDescription = null,
        modifier =
          Modifier.size(28.dp)
            .align(Alignment.BottomEnd)
            .clip(CircleShape)
            .border(2.dp, colors.tray, CircleShape),
      )
    }
  }
}

@Composable
private fun RichPresenceActionButton(
  enabled: Boolean,
  label: String,
  url: String?,
  onOpenUrl: (String) -> Unit,
) {
  if (!enabled || label.isBlank()) return
  StageActionButton(
    label = label,
    onClick = { url?.let(onOpenUrl) },
    enabled = !url.isNullOrBlank(),
    modifier = Modifier.fillMaxWidth(),
    fillWidth = true,
    tone = StageButtonTone.Secondary,
  )
}

/** Animated playback progress bar used inside the Discord Rich Presence preview card. */
@Composable
fun SongProgressBar(
  currentTimeMillis: Long,
  durationMillis: Long,
  isPlaying: Boolean = false,
) {
  val colors = SonanceStageTokens.colors
  var displayedTime by remember(currentTimeMillis, isPlaying) { mutableStateOf(currentTimeMillis) }

  LaunchedEffect(isPlaying, currentTimeMillis) {
    if (!isPlaying) return@LaunchedEffect
    while (isActive) {
      delay(500)
      displayedTime += 500
      if (displayedTime >= durationMillis) {
        displayedTime = durationMillis
        break
      }
    }
  }

  val progress = if (durationMillis > 0) displayedTime.toFloat() / durationMillis else 0f

  Column(modifier = Modifier.fillMaxWidth()) {
    Spacer(Modifier.height(6.dp))
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(4.dp)
          .clip(CircleShape)
          .background(colors.border)
    ) {
      Box(
        modifier =
          Modifier.fillMaxHeight()
            .fillMaxWidth(progress.coerceIn(0f, 1f))
            .clip(CircleShape)
            .background(colors.accent)
      )
    }
    Spacer(Modifier.height(4.dp))
    Row(modifier = Modifier.fillMaxWidth()) {
      Text(
        text = makeTimeString(displayedTime),
        modifier = Modifier.weight(1f),
        textAlign = TextAlign.Start,
        style = SonanceStageTokens.type.microTag,
        color = colors.inkMuted,
      )
      Text(
        text = makeTimeString(durationMillis),
        modifier = Modifier.weight(1f),
        textAlign = TextAlign.End,
        style = SonanceStageTokens.type.microTag,
        color = colors.inkMuted,
      )
    }
  }
}

private fun resolveDiscordButtonUrl(source: String, song: Song?, customUrl: String): String? =
  when (source.lowercase()) {
    "songurl" -> song?.song?.id?.let { "https://music.youtube.com/watch?v=$it" }
    "artisturl" -> song?.artists?.firstOrNull()?.id?.let { "https://music.youtube.com/channel/$it" }
    "albumurl" -> song?.album?.playlistId?.let { "https://music.youtube.com/playlist?list=$it" }
    "custom" -> customUrl.takeIf { it.isNotBlank() }
    else -> null
  }

private fun shouldMigrateButton2Url(url: String): Boolean =
  url.isBlank() ||
    url.equals("https://github.com/Vexxxz/Sonance", ignoreCase = true) ||
    url.contains("EchoMusicApp", ignoreCase = true) ||
    url.contains("echomusic.fun", ignoreCase = true)

private fun formatPresenceRefreshNote(context: android.content.Context, success: Boolean): String {
  if (success) return context.getString(R.string.discord_refresh_success)
  val reason = DiscordPresenceManager.lastErrorMessage
  val prefix = context.getString(R.string.discord_refresh_failed)
  return if (reason.isNullOrBlank()) prefix else "$prefix: $reason"
}
