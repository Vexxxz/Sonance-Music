/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.screens.settings.cloud

import android.widget.Toast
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import vex.sonance.app.R
import vex.sonance.app.cloud.NavidromePlaylist
import vex.sonance.app.cloud.NavidromeRepository
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.theme.SonanceStageTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NavidromeLoginScreen(
  navController: NavController,
  repository: NavidromeRepository,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var isLoading by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  CloudServerLoginForm(
    navController = navController,
    topBarTitle = "Subsonic / Navidrome",
    headline = "Connect Self-Hosted Cloud",
    subtitle =
      "Stream lossless audio directly from Navidrome, Airsonic, Gonic, Ampache or any Subsonic API server.",
    urlLabel = "Server URL",
    urlPlaceholder = "https://music.example.com",
    defaultScheme = "https://",
    requirePassword = true,
    missingFieldsMessage = "Please enter server URL, username, and password.",
    connectingLabel = "Testing Connection...",
    connectLabel = "Connect & Authenticate",
    isLoading = isLoading,
    errorMessage = errorMessage,
    onClearError = { errorMessage = null },
    onValidationError = { errorMessage = it },
    onSubmit = { normalizedUrl, username, password ->
      isLoading = true
      errorMessage = null
      scope.launch {
        val result = repository.login(normalizedUrl, username, password)
        isLoading = false
        result.fold(
          onSuccess = {
            Toast.makeText(context, "Connected to Subsonic server!", Toast.LENGTH_SHORT).show()
            navController.navigate("settings/navidrome_dashboard") {
              popUpTo("settings/navidrome_login") { inclusive = true }
            }
          },
          onFailure = {
            errorMessage =
              it.localizedMessage
                ?: "Failed to connect to server. Please check your credentials and URL."
          },
        )
      }
    },
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
      modifier = Modifier.padding(vertical = 12.dp),
    ) {
      Icon(
        painter = painterResource(R.drawable.ic_subsonic),
        contentDescription = null,
        tint = Color.Unspecified,
        modifier = Modifier.size(48.dp),
      )
      Spacer(modifier = Modifier.width(16.dp))
      Icon(
        painter = painterResource(R.drawable.ic_navidrome),
        contentDescription = null,
        tint = Color.Unspecified,
        modifier = Modifier.size(48.dp),
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NavidromeDashboardScreen(
  navController: NavController,
  repository: NavidromeRepository,
) {
  val colors = SonanceStageTokens.colors
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  val serverUrl by repository.serverUrlFlow.collectAsState()
  val username by repository.usernameFlow.collectAsState()

  var isSyncing by remember { mutableStateOf(false) }
  var isTesting by remember { mutableStateOf(false) }
  var playlists by remember { mutableStateOf<List<NavidromePlaylist>>(emptyList()) }

  LaunchedEffect(Unit) {
    repository.getPlaylists().onSuccess { playlists = it }
  }

  StageSettingsScaffold(
    kicker = "Subsonic API",
    title = "Subsonic / Navidrome",
    navController = navController,
  ) {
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
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.ic_subsonic),
          contentDescription = null,
          tint = Color.Unspecified,
          modifier = Modifier.size(42.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = username ?: "Connected Account",
            style = SonanceStageTokens.type.title.copy(fontWeight = FontWeight.Bold),
            color = colors.inkPrimary,
          )
          Text(
            text = serverUrl ?: "",
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
          )
        }
        Row(
          modifier =
            Modifier.clip(SonanceStageTokens.shapes.tag)
              .background(colors.success.copy(alpha = 0.14f))
              .border(1.dp, colors.success.copy(alpha = 0.4f), SonanceStageTokens.shapes.tag)
              .padding(horizontal = 8.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.check),
            contentDescription = null,
            tint = colors.success,
            modifier = Modifier.size(12.dp),
          )
          Text(
            text = "Online",
            style = SonanceStageTokens.type.microTag,
            color = colors.success,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        StageActionButton(
          label = if (isTesting) "Pinging..." else "Test Ping",
          onClick = {
            if (isTesting) return@StageActionButton
            isTesting = true
            scope.launch {
              val result = repository.ping()
              isTesting = false
              result.fold(
                onSuccess = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() },
                onFailure = {
                  Toast.makeText(context, "Ping failed: ${it.message}", Toast.LENGTH_SHORT).show()
                },
              )
            }
          },
          enabled = !isTesting,
          modifier = Modifier.weight(1f),
          tone = StageButtonTone.Secondary,
          leading =
            if (isTesting) {
              {
                CircularProgressIndicator(
                  modifier = Modifier.size(14.dp),
                  strokeWidth = 2.dp,
                  color = colors.accent,
                )
              }
            } else null,
        )

        StageActionButton(
          label = if (isSyncing) "Syncing..." else "Sync to Library",
          onClick = {
            if (isSyncing) return@StageActionButton
            isSyncing = true
            scope.launch {
              val result = repository.syncPlaylistsAndSongs()
              isSyncing = false
              result.fold(
                onSuccess = { count ->
                  Toast.makeText(
                      context,
                      "Synced $count cloud songs to Library!",
                      Toast.LENGTH_SHORT,
                    )
                    .show()
                  repository.getPlaylists().onSuccess { playlists = it }
                },
                onFailure = {
                  Toast.makeText(context, "Sync failed: ${it.message}", Toast.LENGTH_SHORT).show()
                },
              )
            }
          },
          enabled = !isSyncing,
          modifier = Modifier.weight(1f),
          tone = StageButtonTone.Primary,
          leading =
            if (isSyncing) {
              {
                CircularProgressIndicator(
                  modifier = Modifier.size(14.dp),
                  strokeWidth = 2.dp,
                  color = colors.onAccent,
                )
              }
            } else null,
        )
      }
    }

    StageSettingsGroup(
      title = "Server Playlists",
      badge = "${playlists.size}",
    ) {
      if (playlists.isEmpty()) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(SonanceStageTokens.shapes.row)
              .background(colors.sleeve)
              .border(1.dp, colors.border, SonanceStageTokens.shapes.row)
              .padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.queue_music),
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(34.dp),
          )
          Text(
            text = "No playlists found on server",
            style = SonanceStageTokens.type.labelStrong,
            color = colors.inkPrimary,
          )
          Text(
            text = "Tap 'Sync to Library' to import all available songs",
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
          )
        }
      } else {
        playlists.forEach { pl ->
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(SonanceStageTokens.shapes.row)
                .background(colors.sleeve)
                .border(1.dp, colors.border, SonanceStageTokens.shapes.row)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val coverUrl = pl.coverArt?.let { repository.getCoverArtUrl(it) }
            if (!coverUrl.isNullOrBlank()) {
              AsyncImage(
                model = coverUrl,
                contentDescription = null,
                modifier =
                  Modifier.size(48.dp)
                    .clip(SonanceStageTokens.shapes.control)
                    .border(1.dp, colors.border, SonanceStageTokens.shapes.control),
              )
            } else {
              Box(
                modifier =
                  Modifier.size(48.dp)
                    .clip(SonanceStageTokens.shapes.control)
                    .background(colors.tray)
                    .border(1.dp, colors.border, SonanceStageTokens.shapes.control),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  painter = painterResource(R.drawable.queue_music),
                  contentDescription = null,
                  tint = colors.accent,
                )
              }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = pl.name,
                style = SonanceStageTokens.type.labelStrong,
                color = colors.inkPrimary,
              )
              Text(
                text = "${pl.songCount} tracks · Lossless Cloud",
                style = SonanceStageTokens.type.caption,
                color = colors.inkSecondary,
              )
            }
          }
        }
      }
    }

    StageActionButton(
      label = "Disconnect Server",
      onClick = {
        repository.logout()
        Toast.makeText(context, "Disconnected from Subsonic", Toast.LENGTH_SHORT).show()
        navController.navigateUp()
      },
      modifier = Modifier.fillMaxWidth(),
      fillWidth = true,
      tone = StageButtonTone.Danger,
    )
  }
}
