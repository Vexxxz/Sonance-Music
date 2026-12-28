/** Metrolist Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.R
import vex.sonance.app.constants.EnableLastFMScrobblingKey
import vex.sonance.app.constants.LastFMSessionKey
import vex.sonance.app.constants.LastFMUseNowPlaying
import vex.sonance.app.constants.LastFMUseSendLikes
import vex.sonance.app.constants.LastFMUsernameKey
import vex.sonance.app.constants.ScrobbleDelayPercentKey
import vex.sonance.app.constants.ScrobbleDelaySecondsKey
import vex.sonance.app.constants.ScrobbleMinSongDurationKey
import vex.sonance.app.ui.component.DefaultDialog
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.component.StageSettingsSliderRow
import vex.sonance.app.ui.component.StageSettingsToggleRow
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.lastfm.LastFM
import vex.sonance.app.utils.makeTimeString
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.utils.reportException

/** Settings screen for connecting a Last.fm account and tuning scrobble thresholds. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LastFMSettingsScreen(navController: NavController) {
  val coroutineScope = rememberCoroutineScope()

  var lastfmUsername by rememberPreference(LastFMUsernameKey, "")
  var lastfmSession by rememberPreference(LastFMSessionKey, "")
  val isLoggedIn = remember(lastfmSession) { lastfmSession.isNotEmpty() }

  var showLoginDialog by rememberSaveable { mutableStateOf(false) }
  var isLoggingIn by rememberSaveable { mutableStateOf(false) }
  var loginError by rememberSaveable { mutableStateOf<String?>(null) }

  if (showLoginDialog) {
    LastFmLoginDialog(
      isLoggingIn = isLoggingIn,
      loginError = loginError,
      onClearError = { loginError = null },
      onDismiss = {
        if (!isLoggingIn) {
          showLoginDialog = false
          loginError = null
        }
      },
      onSubmit = { usernameInput, passwordInput ->
        if (usernameInput.isBlank() || passwordInput.isBlank()) {
          loginError = "Masukkan username dan password Last.fm"
          return@LastFmLoginDialog
        }
        isLoggingIn = true
        loginError = null
        coroutineScope.launch(Dispatchers.IO) {
          val result = runCatching { LastFM.getMobileSession(usernameInput, passwordInput) }
          withContext(Dispatchers.Main) {
            isLoggingIn = false
            result
              .onSuccess { authResult ->
                authResult
                  .onSuccess { auth ->
                    lastfmUsername = auth.session.name
                    lastfmSession = auth.session.key
                    LastFM.sessionKey = auth.session.key
                    showLoginDialog = false
                  }
                  .onFailure { exception ->
                    loginError = resolveLastFmErrorMessage(exception)
                    reportException(exception)
                  }
              }
              .onFailure { exception ->
                loginError = "Terjadi kesalahan"
                reportException(exception)
              }
          }
        }
      },
    )
  }

  StageSettingsScaffold(
    kicker = stringResource(R.string.scrobbling_configuration),
    title = stringResource(R.string.lastfm_integration),
    navController = navController,
  ) {
    LastFmAccountSection(
      isLoggedIn = isLoggedIn,
      username = lastfmUsername,
      onLoginClick = { showLoginDialog = true },
      onLogoutClick = {
        lastfmSession = ""
        lastfmUsername = ""
      },
    )
    LastFmOptionsSection(isLoggedIn = isLoggedIn)
    LastFmScrobbleConfigSection()
  }
}

@Composable
private fun LastFmAccountSection(
  isLoggedIn: Boolean,
  username: String,
  onLoginClick: () -> Unit,
  onLogoutClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors

  StageSettingsGroup(title = stringResource(R.string.account)) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .clip(SonanceStageTokens.shapes.sleeve)
          .background(colors.tray)
          .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.sleeve)
          .padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(40.dp)
            .clip(SonanceStageTokens.shapes.control)
            .background(colors.sleeve)
            .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.control),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          painter = painterResource(R.drawable.ic_lastfm),
          contentDescription = null,
          tint = if (isLoggedIn) colors.accent else colors.inkSecondary,
          modifier = Modifier.size(20.dp),
        )
      }
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = if (isLoggedIn) username else stringResource(R.string.not_logged_in),
          style = SonanceStageTokens.type.title.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
          color = if (isLoggedIn) colors.inkPrimary else colors.inkSecondary,
        )
        Text(
          text =
            if (isLoggedIn) "Sesi Last.fm aktif" else "Masuk untuk mencatat riwayat putar lagu",
          style = SonanceStageTokens.type.caption,
          color = if (isLoggedIn) colors.accent else colors.inkMuted,
        )
      }
      Spacer(Modifier.width(8.dp))
      StageActionButton(
        label = stringResource(if (isLoggedIn) R.string.action_logout else R.string.action_login),
        onClick = { if (isLoggedIn) onLogoutClick() else onLoginClick() },
        tone = if (isLoggedIn) StageButtonTone.Secondary else StageButtonTone.Primary,
      )
    }
  }
}

@Composable
private fun LastFmOptionsSection(isLoggedIn: Boolean) {
  val (useNowPlaying, onUseNowPlayingChange) = rememberPreference(LastFMUseNowPlaying, false)
  val (useSendLikes, onUseSendLikes) = rememberPreference(LastFMUseSendLikes, false)
  val (lastfmScrobbling, onLastfmScrobblingChange) =
    rememberPreference(EnableLastFMScrobblingKey, false)

  StageSettingsGroup(title = stringResource(R.string.options)) {
    StageSettingsToggleRow(
      iconRes = R.drawable.queue_music,
      title = stringResource(R.string.enable_scrobbling),
      subtitle = stringResource(R.string.enable_scrobbling_desc),
      checked = lastfmScrobbling,
      onCheckedChange = onLastfmScrobblingChange,
      enabled = isLoggedIn,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.play,
      title = stringResource(R.string.lastfm_now_playing),
      subtitle = stringResource(R.string.lastfm_now_playing_desc),
      checked = useNowPlaying,
      onCheckedChange = onUseNowPlayingChange,
      enabled = isLoggedIn && lastfmScrobbling,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.thumb_up_like,
      title = stringResource(R.string.last_fm_send_likes),
      subtitle = stringResource(R.string.last_fm_send_likes_description),
      checked = useSendLikes,
      onCheckedChange = onUseSendLikes,
      enabled = isLoggedIn,
    )
  }
}

@Composable
private fun LastFmScrobbleConfigSection() {
  val (scrobbleDelayPercent, onScrobbleDelayPercentChange) =
    rememberPreference(ScrobbleDelayPercentKey, LastFM.DEFAULT_SCROBBLE_DELAY_PERCENT)
  val (minTrackDuration, onMinTrackDurationChange) =
    rememberPreference(ScrobbleMinSongDurationKey, LastFM.DEFAULT_SCROBBLE_MIN_SONG_DURATION)
  val (scrobbleDelaySeconds, onScrobbleDelaySecondsChange) =
    rememberPreference(ScrobbleDelaySecondsKey, LastFM.DEFAULT_SCROBBLE_DELAY_SECONDS)

  StageSettingsGroup(title = stringResource(R.string.scrobbling_configuration)) {
    StageSettingsSliderRow(
      title = stringResource(R.string.scrobble_min_track_duration),
      valueText = makeTimeString((minTrackDuration * 1000).toLong()),
      value = minTrackDuration.toFloat(),
      valueRange = 10f..60f,
      onValueChange = { onMinTrackDurationChange(it.roundToInt()) },
    )
    StageSettingsSliderRow(
      title = stringResource(R.string.scrobble_delay_percent),
      valueText = "${(scrobbleDelayPercent * 100).roundToInt()}%",
      value = scrobbleDelayPercent,
      valueRange = 0.3f..0.95f,
      onValueChange = onScrobbleDelayPercentChange,
    )
    StageSettingsSliderRow(
      title = stringResource(R.string.scrobble_delay_minutes),
      valueText = makeTimeString((scrobbleDelaySeconds * 1000).toLong()),
      value = scrobbleDelaySeconds.toFloat(),
      valueRange = 30f..360f,
      onValueChange = { onScrobbleDelaySecondsChange(it.roundToInt()) },
    )
  }
}

@Composable
private fun LastFmLoginDialog(
  isLoggingIn: Boolean,
  loginError: String?,
  onClearError: () -> Unit,
  onDismiss: () -> Unit,
  onSubmit: (username: String, password: String) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  var tempUsername by rememberSaveable { mutableStateOf("") }
  var tempPassword by rememberSaveable { mutableStateOf("") }

  DefaultDialog(
    onDismiss = onDismiss,
    title = {
      Text(
        text = stringResource(R.string.login),
        style = SonanceStageTokens.type.title.copy(fontSize = 18.sp),
        color = colors.inkPrimary,
      )
    },
    buttons = {
      StageActionButton(
        label = stringResource(R.string.cancel),
        onClick = onDismiss,
        enabled = !isLoggingIn,
        tone = StageButtonTone.Ghost,
      )
      StageActionButton(
        label = stringResource(R.string.login),
        onClick = { onSubmit(tempUsername, tempPassword) },
        enabled = !isLoggingIn,
        tone = StageButtonTone.Primary,
      )
    },
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      LastFmStageField(
        value = tempUsername,
        onValueChange = {
          tempUsername = it
          onClearError()
        },
        placeholder = stringResource(R.string.username),
        enabled = !isLoggingIn,
      )
      LastFmStageField(
        value = tempPassword,
        onValueChange = {
          tempPassword = it
          onClearError()
        },
        placeholder = stringResource(R.string.password),
        enabled = !isLoggingIn,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
      )
      loginError?.let { error ->
        StageStatusStrip(
          message = error,
          isError = true,
          onDismiss = onClearError,
        )
      }
      if (isLoggingIn) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = colors.accent,
          )
          Spacer(Modifier.size(8.dp))
          Text(
            text = stringResource(R.string.logging_in),
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
          )
        }
      }
    }
  }
}

@Composable
private fun LastFmStageField(
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String,
  enabled: Boolean,
  visualTransformation: VisualTransformation = VisualTransformation.None,
  keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
  val colors = SonanceStageTokens.colors
  BasicTextField(
    value = value,
    onValueChange = onValueChange,
    enabled = enabled,
    singleLine = true,
    visualTransformation = visualTransformation,
    keyboardOptions = keyboardOptions,
    textStyle = SonanceStageTokens.type.body.copy(color = colors.inkPrimary),
    cursorBrush = SolidColor(colors.accent),
    decorationBox = { innerTextField ->
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .clip(SonanceStageTokens.shapes.control)
            .background(colors.tray)
            .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.control)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
      ) {
        if (value.isEmpty()) {
          Text(
            text = placeholder,
            style = SonanceStageTokens.type.body,
            color = colors.inkMuted,
          )
        }
        innerTextField()
      }
    },
  )
}

private fun resolveLastFmErrorMessage(exception: Throwable): String {
  if (exception !is LastFM.LastFmException) {
    return "Gagal terhubung. Periksa koneksi internetmu."
  }
  return when (exception.code) {
    4 -> "Username atau password salah"
    14 -> "Token tidak sah"
    15 -> "Layanan sedang sibuk"
    else -> "Gagal masuk: ${exception.message}"
  }
}
