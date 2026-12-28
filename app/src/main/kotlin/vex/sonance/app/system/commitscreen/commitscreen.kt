/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.system.commitscreen

import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import java.net.URL
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.R
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.component.StageTopHeader
import vex.sonance.app.ui.theme.SonanceStageTokens

data class CommitData(
  val sha: String,
  val message: String,
  val authorName: String,
  val authorAvatarUrl: String?,
  val authorLogin: String?,
  val date: String,
  val htmlUrl: String,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CommitScreen(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
) {
  val colors = SonanceStageTokens.colors
  val context = LocalContext.current
  var commits by remember { mutableStateOf<List<CommitData>>(emptyList()) }
  var isLoading by remember { mutableStateOf(true) }
  var hasError by remember { mutableStateOf(false) }
  val coroutineScope = rememberCoroutineScope()

  val pullToRefreshState = rememberPullToRefreshState()

  val scaleFraction = {
    if (isLoading) 1f
    else LinearOutSlowInEasing.transform(pullToRefreshState.distanceFraction).coerceIn(0f, 1f)
  }

  fun fetchCommits() {
    isLoading = true
    hasError = false
    coroutineScope.launch(Dispatchers.IO) {
      try {
        val url = URL("https://api.github.com/repos/Vexxxz/Sonance/commits?branch=main&per_page=50")
        val json = url.openStream().bufferedReader().use { it.readText() }
        val array = JSONArray(json)
        val outputFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

        val list = mutableListOf<CommitData>()
        for (i in 0 until array.length()) {
          val obj = array.getJSONObject(i)
          val sha = obj.getString("sha")
          val htmlUrl = obj.getString("html_url")

          val commitObj = obj.getJSONObject("commit")
          val fullMessage = commitObj.getString("message")

          val message = fullMessage.lines().firstOrNull { it.isNotBlank() } ?: fullMessage

          val authorObj = commitObj.getJSONObject("author")
          val authorName = authorObj.optString("name", "Unknown")
          val rawDate = authorObj.optString("date", "")
          val formattedDate =
            try {
              ZonedDateTime.parse(rawDate).format(outputFormatter)
            } catch (e: Exception) {
              rawDate
            }

          val authorLogin =
            if (!obj.isNull("author")) {
              obj.getJSONObject("author").optString("login", null)
            } else null
          val authorAvatarUrl =
            if (!obj.isNull("author")) {
              obj.getJSONObject("author").optString("avatar_url", null)
            } else null

          list.add(
            CommitData(
              sha,
              message,
              authorName,
              authorAvatarUrl,
              authorLogin,
              formattedDate,
              htmlUrl,
            )
          )
        }

        withContext(Dispatchers.Main) {
          commits = list
          isLoading = false
          hasError = false
        }
      } catch (e: Exception) {
        Log.e("CommitScreen", "Error fetching commits: ${e.message}")
        withContext(Dispatchers.Main) {
          hasError = true
          isLoading = false
        }
      }
    }
  }

  LaunchedEffect(Unit) { fetchCommits() }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(colors.canvas)
        .pullToRefresh(
          state = pullToRefreshState,
          isRefreshing = isLoading,
          onRefresh = { fetchCommits() },
        )
        .windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal)),
  ) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .verticalScroll(rememberScrollState())
          .windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top)),
    ) {
      StageTopHeader(
        kicker = "GitHub · main",
        title = stringResource(R.string.commits_title),
        onBack = { navController.navigateUp() },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
      )

      when {
        hasError && !isLoading -> {
          Box(
            modifier = Modifier.fillMaxWidth().padding(48.dp),
            contentAlignment = Alignment.Center,
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Icon(
                Icons.Default.Error,
                contentDescription = null,
                tint = colors.error,
                modifier = Modifier.size(44.dp),
              )
              Spacer(Modifier.height(12.dp))
              Text(
                text = stringResource(R.string.error_loading_commits),
                style = SonanceStageTokens.type.body,
                color = colors.error,
              )
            }
          }
        }
        commits.isNotEmpty() -> {
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            StageSettingsGroup(
              title = stringResource(R.string.commits_title),
              badge = "${commits.size}",
            ) {
              commits.forEach { commit ->
                StageSurfaceRow(
                  onClick = {
                    ContextCompat.startActivity(
                      context,
                      Intent(Intent.ACTION_VIEW, Uri.parse(commit.htmlUrl)),
                      null,
                    )
                  },
                ) {
                  Icon(
                    painter = painterResource(R.drawable.commit),
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(Modifier.width(12.dp))
                  Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(
                      text = commit.message,
                      style = SonanceStageTokens.type.labelStrong,
                      color = colors.inkPrimary,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Text(
                        text = commit.authorName,
                        style = SonanceStageTokens.type.caption,
                        color = colors.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = "·",
                        style = SonanceStageTokens.type.caption,
                        color = colors.inkMuted,
                      )
                      Text(
                        text = commit.date,
                        style = SonanceStageTokens.type.caption,
                        color = colors.inkSecondary,
                      )
                    }
                    Text(
                      text = commit.sha.take(7),
                      style = SonanceStageTokens.type.microTag.copy(fontFamily = FontFamily.Monospace),
                      color = colors.inkSecondary,
                      modifier =
                        Modifier.clip(SonanceStageTokens.shapes.tag)
                          .background(colors.tray)
                          .border(1.dp, colors.border, SonanceStageTokens.shapes.tag)
                          .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                  Spacer(Modifier.width(10.dp))
                  if (commit.authorAvatarUrl != null) {
                    AsyncImage(
                      model = commit.authorAvatarUrl,
                      contentDescription = commit.authorName,
                      modifier =
                        Modifier.size(36.dp)
                          .clip(CircleShape)
                          .border(1.dp, colors.borderStrong, CircleShape),
                    )
                  } else {
                    Box(
                      modifier =
                        Modifier.size(36.dp)
                          .clip(CircleShape)
                          .background(colors.tray)
                          .border(1.dp, colors.borderStrong, CircleShape),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text(
                        text = commit.authorName.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                        style = SonanceStageTokens.type.labelStrong,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      Spacer(
        Modifier.windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom))
      )
      Spacer(Modifier.height(24.dp))
    }

    Box(
      Modifier.align(Alignment.TopCenter).graphicsLayer {
        scaleX = scaleFraction()
        scaleY = scaleFraction()
      }
    ) {
      PullToRefreshDefaults.LoadingIndicator(state = pullToRefreshState, isRefreshing = isLoading)
    }
  }
}
