package vex.sonance.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import vex.sonance.app.BuildConfig
import vex.sonance.app.R
import vex.sonance.app.constants.InnerTubeCookieKey
import vex.sonance.app.constants.UseLoginForBrowse
import vex.sonance.app.constants.YtmSyncKey
import vex.sonance.app.ui.component.MusicAccountCardsRow
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.HomeViewModel
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.utils.hasSupportedYouTubeAuthCookie

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingDialoge(
  onDismissRequest: () -> Unit,
  onNavigate: (String) -> Unit,
  homeViewModel: HomeViewModel,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val (innerTubeCookie, _) = rememberPreference(InnerTubeCookieKey, "")
  val isLoggedIn = remember(innerTubeCookie) { hasSupportedYouTubeAuthCookie(innerTubeCookie) }
  val (useLoginForBrowse, onUseLoginForBrowseChange) = rememberPreference(UseLoginForBrowse, true)
  val (ytmSync, onYtmSyncChange) = rememberPreference(YtmSyncKey, true)
  var statusFeedback by remember { mutableStateOf<String?>(null) }

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismissRequest,
    sheetState = sheetState,
    dragHandle = { BottomSheetDefaults.DragHandle(color = colors.borderStrong) },
    containerColor = colors.tray,
    shape = SonanceStageTokens.shapes.sheet,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(start = 18.dp, end = 18.dp, bottom = 32.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = stringResource(R.string.account).uppercase(),
          style = SonanceStageTokens.type.microTag,
          color = colors.accent,
        )
        Text(
          text = "Panel Kendali & Akun",
          style = SonanceStageTokens.type.stageHeadline,
          color = colors.inkPrimary,
        )
      }

      MusicAccountCardsRow(
        onNavigate = { route ->
          onDismissRequest()
          onNavigate(route)
        },
        homeViewModel = homeViewModel,
      )

      AnimatedVisibility(
        visible = statusFeedback != null,
        enter =
          if (reducedMotion) EnterTransition.None
          else expandVertically(SonanceStageTokens.motion.springSnappy(false)) + fadeIn(tween(180)),
        exit =
          if (reducedMotion) ExitTransition.None
          else shrinkVertically(SonanceStageTokens.motion.springSnappy(false)) + fadeOut(tween(140)),
      ) {
        statusFeedback?.let { feedback ->
          StageStatusStrip(
            message = feedback,
            isSuccess = true,
          )
        }
      }

      Text(
        text = "FITUR & INTEGRASI",
        style = SonanceStageTokens.type.microTag,
        color = colors.inkMuted,
      )

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DialogRouteTile(
          title = "Integrasi & Server Pribadi",
          subtitle = "Discord, Last.fm, Navidrome, dan Jellyfin",
          iconRes = R.drawable.account,
          onClick = {
            onDismissRequest()
            onNavigate("settings/account")
          },
        )
        DialogRouteTile(
          title = stringResource(R.string.ai_lyrics_translation),
          subtitle = stringResource(R.string.setting_desc_ai),
          badgeText = "AI",
          onClick = {
            onDismissRequest()
            onNavigate("settings/ai")
          },
        )
        DialogRouteTile(
          title = "Extensions",
          subtitle = "Kelola plugin konten pihak ketiga",
          iconRes = R.drawable.extension,
          onClick = {
            onDismissRequest()
            onNavigate("settings/extensions")
          },
        )
        DialogRouteTile(
          title = "Sonance Rewind",
          subtitle = "Kilas balik audio & statistik personalmu",
          iconRes = R.drawable.ic_sonance_wrapped,
          pillTag = "2026",
          onClick = {
            onDismissRequest()
            onNavigate("wrapped")
          },
        )
      }

      if (isLoggedIn) {
        Text(
          text = "PREFERENSI SESI",
          style = SonanceStageTokens.type.microTag,
          color = colors.inkMuted,
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          DialogToggleTile(
            title = "Gunakan Akun untuk Jelajah",
            subtitle = if (useLoginForBrowse) "Katalog mengikuti profil masuk" else "Jelajah anonim aktif",
            iconRes = R.drawable.add_circle,
            checked = useLoginForBrowse,
            onToggle = {
              val next = !useLoginForBrowse
              YouTube.useLoginForBrowse = next
              onUseLoginForBrowseChange(next)
              statusFeedback =
                if (next) "Akun dipakai untuk rekomendasi jelajah" else "Mode jelajah netral diaktifkan"
            },
          )
          DialogToggleTile(
            title = "Sinkronisasi YouTube Music",
            subtitle = if (ytmSync) "Riwayat & playlist tersinkron" else "Sinkronisasi dijeda",
            iconRes = R.drawable.cached,
            checked = ytmSync,
            onToggle = {
              val next = !ytmSync
              onYtmSyncChange(next)
              statusFeedback =
                if (next) "Sinkronisasi YouTube Music diaktifkan" else "Sinkronisasi dijeda sementara"
            },
          )
        }
      }

      Text(
        text = "APLIKASI",
        style = SonanceStageTokens.type.microTag,
        color = colors.inkMuted,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = SonanceStageTokens.shapes.sleeve,
          color = colors.sleeve,
          border = BorderStroke(1.dp, colors.border),
          onClick = {
            onDismissRequest()
            onNavigate("settings")
          },
          modifier = Modifier.weight(1.25f),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              painter = painterResource(R.drawable.settings),
              contentDescription = null,
              tint = colors.accent,
              modifier = Modifier.size(20.dp),
            )
            Column {
              Text(
                text = stringResource(R.string.settings),
                style = SonanceStageTokens.type.labelStrong,
                color = colors.inkPrimary,
              )
              Text(
                text = "Semua setelan",
                style = SonanceStageTokens.type.caption,
                color = colors.inkSecondary,
              )
            }
          }
        }

        Surface(
          shape = SonanceStageTokens.shapes.sleeveMirror,
          color = colors.elevated,
          border = BorderStroke(1.dp, colors.border),
          onClick = {
            onDismissRequest()
            onNavigate("settings/about")
          },
          modifier = Modifier.weight(1f),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                painter = painterResource(R.drawable.info),
                contentDescription = null,
                tint = colors.inkSecondary,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "Tentang",
                style = SonanceStageTokens.type.labelStrong,
                color = colors.inkPrimary,
              )
            }
            Text(
              text = "v${BuildConfig.VERSION_NAME}",
              style = SonanceStageTokens.type.numericTabular,
              color = colors.accent,
            )
          }
        }
      }

      Text(
        text = "Pemutar musik & audio lossless pribadi.",
        style = SonanceStageTokens.type.caption,
        color = colors.inkMuted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
      )
    }
  }
}

@Composable
private fun DialogRouteTile(
  title: String,
  subtitle: String,
  onClick: () -> Unit,
  iconRes: Int? = null,
  badgeText: String? = null,
  pillTag: String? = null,
) {
  val colors = SonanceStageTokens.colors
  StageSurfaceRow(onClick = onClick) {
    Box(
      modifier =
        Modifier
          .size(36.dp)
          .clip(SonanceStageTokens.shapes.control)
          .background(colors.elevated),
      contentAlignment = Alignment.Center,
    ) {
      when {
        iconRes != null ->
          Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(18.dp),
          )
        badgeText != null ->
          Text(
            text = badgeText,
            style = SonanceStageTokens.type.labelStrong.copy(fontWeight = FontWeight.Bold),
            color = colors.accent,
          )
      }
    }
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = title,
          style = SonanceStageTokens.type.labelStrong,
          color = colors.inkPrimary,
        )
        if (!pillTag.isNullOrBlank()) {
          Surface(
            color = colors.accent.copy(alpha = 0.16f),
            shape = SonanceStageTokens.shapes.tag,
          ) {
            Text(
              text = pillTag,
              style = SonanceStageTokens.type.microTag,
              color = colors.accent,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        }
      }
      Text(
        text = subtitle,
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
private fun DialogToggleTile(
  title: String,
  subtitle: String,
  iconRes: Int,
  checked: Boolean,
  onToggle: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  StageSurfaceRow(
    onClick = onToggle,
    selected = checked,
    modifier =
      Modifier.semantics {
        liveRegion = LiveRegionMode.Polite
        stateDescription = if (checked) "Aktif" else "Nonaktif"
      },
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = null,
      tint = if (checked) colors.accent else colors.inkSecondary,
      modifier = Modifier.size(20.dp),
    )
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
      )
      Text(
        text = subtitle,
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
      )
    }
    Surface(
      shape = SonanceStageTokens.shapes.tag,
      color = if (checked) colors.accent else colors.elevated,
    ) {
      Text(
        text = if (checked) "ON" else "OFF",
        style = SonanceStageTokens.type.microTag,
        color = if (checked) colors.onAccent else colors.inkMuted,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      )
    }
  }
}
