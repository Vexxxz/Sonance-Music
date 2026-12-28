/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.screens.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import vex.sonance.app.R
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.theme.SonanceStageTokens

private const val UPTIME_REFRESH_INTERVAL_MS = 60_000L

/** Represents an external service endpoint and its latest reachability probe result. */
data class ServiceStatus(
  val name: String,
  val url: () -> String,
  val displayUrl: () -> String = url,
  var status: Status = Status.CHECKING,
  var latencyMs: Long? = null,
  val offlineMessage: () -> String? = { null },
  val fallbackUrls: () -> List<String> = { emptyList() },
) {
  enum class Status {
    ONLINE,
    OFFLINE,
    CHECKING,
  }
}

/** Live connectivity and latency monitor for music, canvas, lyrics, and auxiliary APIs. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UptimeScreen(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
  @Suppress("UNUSED_PARAMETER") highlightKey: String? = null,
) {
  val client = remember { OkHttpClient() }
  val musicServices = remember { mutableStateListOf(*defaultMusicServices().toTypedArray()) }
  val canvasServices = remember { mutableStateListOf(*defaultCanvasServices().toTypedArray()) }
  val lyricsServices = remember { mutableStateListOf(*defaultLyricsServices().toTypedArray()) }
  val otherServices = remember { mutableStateListOf(*defaultOtherServices().toTypedArray()) }

  LaunchedEffect(Unit) {
    val allGroups = listOf(musicServices, canvasServices, lyricsServices, otherServices)
    while (isActive) {
      allGroups.forEach { group ->
        group.forEachIndexed { index, service ->
          group[index] = service.copy(status = ServiceStatus.Status.CHECKING, latencyMs = null)
          val latency = probeServiceEndpoint(client, service)
          group[index] =
            service.copy(
              status =
                if (latency != null) ServiceStatus.Status.ONLINE else ServiceStatus.Status.OFFLINE,
              latencyMs = latency,
            )
        }
      }
      delay(UPTIME_REFRESH_INTERVAL_MS)
    }
  }

  val allServices = musicServices + canvasServices + lyricsServices + otherServices
  val onlineCount = allServices.count { it.status == ServiceStatus.Status.ONLINE }

  StageSettingsScaffold(
    kicker = "$onlineCount/${allServices.size} ${stringResource(R.string.status_online)}",
    title = stringResource(R.string.service_uptime),
    navController = navController,
  ) {
    ServiceGroup(stringResource(R.string.music_providers), musicServices)
    ServiceGroup(stringResource(R.string.canvas_providers), canvasServices)
    ServiceGroup(stringResource(R.string.lyrics_providers), lyricsServices)
    ServiceGroup(stringResource(R.string.other_services), otherServices)
  }
}

@Composable
private fun ServiceGroup(title: String, services: List<ServiceStatus>) {
  val online = services.count { it.status == ServiceStatus.Status.ONLINE }
  StageSettingsGroup(title = title, badge = "$online/${services.size}") {
    services.forEach { service -> ServiceStatusRow(service) }
  }
}

/** Displays a single service name, URL, live status badge, and optional offline note. */
@Composable
fun ServiceStatusRow(service: ServiceStatus) {
  val colors = SonanceStageTokens.colors
  val statusColor =
    when (service.status) {
      ServiceStatus.Status.ONLINE -> colors.success
      ServiceStatus.Status.OFFLINE -> colors.error
      ServiceStatus.Status.CHECKING -> colors.accent
    }
  val statusText =
    when (service.status) {
      ServiceStatus.Status.ONLINE ->
        buildString {
          append(stringResource(R.string.status_online))
          service.latencyMs?.let { append(" · ${it}ms") }
        }
      ServiceStatus.Status.OFFLINE -> stringResource(R.string.status_offline)
      ServiceStatus.Status.CHECKING -> stringResource(R.string.status_checking)
    }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(SonanceStageTokens.shapes.row)
        .background(colors.sleeve)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.row)
        .padding(horizontal = 14.dp, vertical = 12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = service.name,
          style = SonanceStageTokens.type.labelStrong,
          color = colors.inkPrimary,
        )
        Text(
          text = service.displayUrl(),
          style = SonanceStageTokens.type.microTag,
          color = colors.inkMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(Modifier.width(12.dp))
      StatusIndicatorBadge(
        status = service.status,
        statusColor = statusColor,
        statusText = statusText,
      )
    }
    if (service.status == ServiceStatus.Status.OFFLINE) {
      service.offlineMessage()?.let { message ->
        Text(
          text = message,
          style = SonanceStageTokens.type.caption,
          color = statusColor,
          modifier = Modifier.padding(top = 6.dp),
        )
      }
    }
  }
}

@Composable
private fun StatusIndicatorBadge(
  status: ServiceStatus.Status,
  statusColor: Color,
  statusText: String,
) {
  val colors = SonanceStageTokens.colors
  Row(
    modifier =
      Modifier.clip(SonanceStageTokens.shapes.tag)
        .background(statusColor.copy(alpha = 0.12f))
        .border(1.dp, statusColor.copy(alpha = 0.35f), SonanceStageTokens.shapes.tag)
        .padding(horizontal = 9.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    AnimatedContent(
      targetState = status,
      transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(250)) },
      label = "statusIcon",
    ) { currentStatus ->
      if (currentStatus == ServiceStatus.Status.CHECKING) {
        CircularProgressIndicator(
          modifier = Modifier.size(14.dp),
          color = statusColor,
          strokeWidth = 2.dp,
        )
      } else {
        val iconRes =
          if (currentStatus == ServiceStatus.Status.ONLINE) R.drawable.check else R.drawable.error
        Icon(
          painter = painterResource(iconRes),
          contentDescription = null,
          tint = statusColor,
          modifier = Modifier.size(14.dp),
        )
      }
    }
    Text(
      text = statusText,
      style = SonanceStageTokens.type.numericTabular.copy(fontWeight = FontWeight.SemiBold),
      color = statusColor,
    )
  }
}

private suspend fun probeServiceEndpoint(client: OkHttpClient, service: ServiceStatus): Long? =
  withContext(Dispatchers.IO) {
    val candidates = listOf(service.url()) + service.fallbackUrls()
    for (candidate in candidates) {
      val latency = runCatching {
          val startedAt = System.currentTimeMillis()
          val request = Request.Builder().url(candidate).head().build()
          client.newCall(request).execute().use { response ->
            val reachable = response.isSuccessful || response.isRedirect || response.code in 200..405
            if (reachable) System.currentTimeMillis() - startedAt else null
          }
        }
        .getOrNull()
      if (latency != null) return@withContext latency
    }
    null
  }

private fun defaultMusicServices(): List<ServiceStatus> =
  listOf(ServiceStatus("YouTube Music", { "https://music.youtube.com" }))

private fun defaultCanvasServices(): List<ServiceStatus> =
  listOf(ServiceStatus("Tidal Canvas", { "https://api.tidal.com/v1/" }))

private fun defaultLyricsServices(): List<ServiceStatus> =
  listOf(
    ServiceStatus("LRCLib", { "https://lrclib.net" }),
    ServiceStatus("BetterLyrics", { "https://lyrics-api.boidu.dev" }),
    ServiceStatus("Unison", { "https://unison.boidu.dev" }),
    ServiceStatus("Paxsenix", { "https://lyrics.paxsenix.org" }),
    ServiceStatus("KuGou", { "https://lyrics.kugou.com" }),
    ServiceStatus(
      "YouLyPlus",
      { "https://lyricsplus.prjktla.my.id" },
      fallbackUrls = {
        listOf(
          "https://lyricsplus.atomix.one",
          "https://lyricsplus.binimum.org",
          "https://lyricsplus.prjktla.workers.dev",
          "https://lyricsplus-seven.vercel.app",
        )
      },
    ),
    ServiceStatus("SimpMusic", { "https://api-lyrics.simpmusic.org" }),
  )

private fun defaultOtherServices(): List<ServiceStatus> =
  listOf(
    ServiceStatus("Apple Music API", { "https://amp-api.music.apple.com" }),
    ServiceStatus("Sonance Find (Shazam)", { "https://amp.shazam.com" }),
  )
