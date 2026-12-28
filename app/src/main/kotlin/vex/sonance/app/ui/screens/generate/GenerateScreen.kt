@file:OptIn(ExperimentalMaterial3Api::class)

package vex.sonance.app.ui.screens.generate

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.R
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.component.StageTopHeader
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.viewmodels.GenerateUiState
import vex.sonance.app.viewmodels.GenerateViewModel

/** Hosts the on-device Local Taste Engine interface for generating personalized mixes offline. */
@Composable
fun GenerateScreen(
  navController: NavController,
  viewModel: GenerateViewModel = hiltViewModel(),
) {
  val colors = SonanceStageTokens.colors
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val stats by viewModel.statsCount.collectAsStateWithLifecycle()
  val exclusions by viewModel.exclusionCount.collectAsStateWithLifecycle()
  val database = LocalDatabase.current
  val coroutineScope = rememberCoroutineScope()
  val bottomInset =
    LocalPlayerAwareWindowInsets.current
      .only(WindowInsetsSides.Bottom)
      .asPaddingValues()
      .calculateBottomPadding()

  Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .windowInsetsPadding(
            LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal)
          )
          .verticalScroll(rememberScrollState())
          .padding(top = 12.dp, bottom = bottomInset + 28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(
        modifier = Modifier.widthIn(max = 780.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        StageTopHeader(
          kicker = "PLAYLIST LOKAL",
          title = "Local Taste Engine",
          subtitle = "100% diproses di perangkat, offline, dan tanpa butuh akun.",
          onBack = { navController.navigateUp() },
        )

        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .padding(horizontal = SonanceStageTokens.spacing.screenHorizontal),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          TasteMixHeaderCard()

          TasteEngineMetricsRow(
            profileStatus = if (stats.isNotEmpty()) "Aktif (${stats.size})" else "Membangun",
            exclusionCount = exclusions.size,
          )

          when (val state = uiState) {
            is GenerateUiState.Idle -> IdleGenerationContent(onGenerate = viewModel::generate)
            is GenerateUiState.Generating ->
              GeneratingStateCard(message = state.message, onCancel = viewModel::cancelGeneration)
            is GenerateUiState.Success ->
              SuccessStateCard(
                onOpenPlaylist = { navController.navigate("local_playlist/${state.playlistId}") },
                onGenerateAnother = viewModel::generate,
              )
            is GenerateUiState.EmptyHistory ->
              EmptyHistoryStateCard(onExplore = { navController.navigate("home") })
            is GenerateUiState.AllExcluded ->
              AllExcludedStateCard(
                onResetAndRetry = {
                  coroutineScope.launch(Dispatchers.IO) {
                    database.recommendationExclusionDao.clear()
                    viewModel.generate()
                  }
                }
              )
            is GenerateUiState.Error ->
              ErrorStateCard(message = state.message, onRetry = viewModel::generate)
          }
        }
      }
    }
  }
}

@Composable
private fun TasteMixHeaderCard() {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()

  Box(modifier = Modifier.fillMaxWidth()) {
    Box(
      modifier =
        Modifier
          .matchParentSize()
          .offset(x = 6.dp, y = 6.dp)
          .graphicsLayer {
            if (!reducedMotion) {
              rotationZ = -1.1f
            }
          }
          .clip(SonanceStageTokens.shapes.stageHero)
          .background(colors.accent.copy(alpha = 0.12f))
          .border(1.dp, colors.accent.copy(alpha = 0.28f), SonanceStageTokens.shapes.stageHero)
    )

    Surface(
      shape = SonanceStageTokens.shapes.stageHero,
      color = colors.tray,
      border = BorderStroke(1.dp, colors.borderStrong),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = "ALGORITMA MOMENTUM",
          style = SonanceStageTokens.type.microTag,
          color = colors.accent,
        )
        Text(
          text = "Smart Taste Mix",
          style = SonanceStageTokens.type.stageTitle,
          color = colors.inkPrimary,
        )
        Text(
          text =
            "Meracik playlist pribadi dari durasi dengar, rasio selesai, waktu hari, serta keterhubungan katalog lokal tanpa mengirim data ke server.",
          style = SonanceStageTokens.type.body,
          color = colors.inkSecondary,
        )
      }
    }
  }
}

@Composable
private fun TasteEngineMetricsRow(profileStatus: String, exclusionCount: Int) {
  Row(
    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    TasteMetricCard(
      label = "PROFIL JEJAK",
      value = profileStatus,
      shape = SonanceStageTokens.shapes.sleeve,
      highlighted = true,
      modifier = Modifier.weight(1.15f).fillMaxHeight(),
    )
    TasteMetricCard(
      label = "PENGECUALIAN",
      value = "$exclusionCount disembunyikan",
      shape = SonanceStageTokens.shapes.sleeveMirror,
      highlighted = false,
      modifier = Modifier.weight(1f).fillMaxHeight(),
    )
  }
}

@Composable
private fun TasteMetricCard(
  label: String,
  value: String,
  shape: Shape,
  highlighted: Boolean,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  Surface(
    shape = shape,
    color = if (highlighted) colors.sleeveAlt else colors.sleeve,
    border =
      BorderStroke(
        1.dp,
        if (highlighted) colors.accent.copy(alpha = 0.45f) else colors.border,
      ),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = label,
        style = SonanceStageTokens.type.microTag,
        color = if (highlighted) colors.accent else colors.inkSecondary,
      )
      Text(
        text = value,
        style = SonanceStageTokens.type.stageTitle,
        color = colors.inkPrimary,
      )
    }
  }
}

@Composable
private fun IdleGenerationContent(onGenerate: () -> Unit) {
  val colors = SonanceStageTokens.colors
  Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
    Surface(
      shape = SonanceStageTokens.shapes.sleeve,
      color = colors.sleeve,
      border = BorderStroke(1.dp, colors.border),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "CARA KERJA MESIN",
          style = SonanceStageTokens.type.microTag,
          color = colors.accent,
        )
        listOf(
            "Menghitung total waktu dengar, rasio penyelesaian, dan penalti lagu yang dilewati.",
            "Menyesuaikan bobot track terbaru serta ritme waktu hari secara otomatis.",
            "Memperluas benih lagu melalui graf relasi dengan deduplikasi ketat.",
          )
          .forEachIndexed { idx, bullet ->
            Row(
              verticalAlignment = Alignment.Top,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = "0${idx + 1}",
                style = SonanceStageTokens.type.numericTabular,
                color = colors.accent,
              )
              Text(
                text = bullet,
                style = SonanceStageTokens.type.caption,
                color = colors.inkSecondary,
                modifier = Modifier.weight(1f),
              )
            }
          }
      }
    }

    StageActionButton(
      label = "Racik Taste Mix Sekarang",
      onClick = onGenerate,
      tone = StageButtonTone.Primary,
      leadingIconRes = R.drawable.playlist_play,
      fillWidth = true,
      minHeight = 52.dp,
    )
  }
}

@Composable
private fun GeneratingStateCard(message: String, onCancel: () -> Unit) {
  val colors = SonanceStageTokens.colors
  GenerateStateCardContainer(padding = 26.dp) {
    CircularProgressIndicator(
      modifier = Modifier.size(44.dp),
      color = colors.accent,
      strokeWidth = 3.dp,
    )
    Spacer(modifier = Modifier.height(14.dp))
    Text(
      text = message,
      style = SonanceStageTokens.type.labelStrong,
      color = colors.inkPrimary,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(18.dp))
    StageActionButton(
      label = "Batalkan Proses",
      onClick = onCancel,
      tone = StageButtonTone.Ghost,
      minHeight = 42.dp,
    )
  }
}

@Composable
private fun SuccessStateCard(onOpenPlaylist: () -> Unit, onGenerateAnother: () -> Unit) {
  val colors = SonanceStageTokens.colors
  GenerateStateCardContainer {
    Surface(
      shape = SonanceStageTokens.shapes.orb,
      color = colors.success.copy(alpha = 0.16f),
      border = BorderStroke(1.dp, colors.success.copy(alpha = 0.5f)),
      modifier = Modifier.size(56.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          painter = painterResource(R.drawable.check),
          contentDescription = null,
          tint = colors.success,
          modifier = Modifier.size(26.dp),
        )
      }
    }
    Spacer(modifier = Modifier.height(14.dp))
    StageStatusStrip(
      message = "Taste Mix siap dan telah disimpan ke perpustakaan offline.",
      isSuccess = true,
    )
    Spacer(modifier = Modifier.height(16.dp))
    StageActionButton(
      label = "Buka Playlist",
      onClick = onOpenPlaylist,
      tone = StageButtonTone.Primary,
      fillWidth = true,
      minHeight = 48.dp,
    )
    Spacer(modifier = Modifier.height(10.dp))
    StageActionButton(
      label = "Racik Ulang Mix Baru",
      onClick = onGenerateAnother,
      tone = StageButtonTone.Secondary,
      fillWidth = true,
      minHeight = 46.dp,
    )
  }
}

@Composable
private fun EmptyHistoryStateCard(onExplore: () -> Unit) {
  val colors = SonanceStageTokens.colors
  GenerateStateCardContainer {
    Icon(
      painter = painterResource(R.drawable.music_note),
      contentDescription = null,
      modifier = Modifier.size(44.dp),
      tint = colors.accent,
    )
    Spacer(modifier = Modifier.height(12.dp))
    Text(
      text = "Riwayat Dengar Belum Cukup",
      style = SonanceStageTokens.type.stageTitle,
      color = colors.inkPrimary,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = "Putar beberapa lagu terlebih dahulu agar mesin dapat memetakan seleramu.",
      style = SonanceStageTokens.type.caption,
      color = colors.inkSecondary,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(18.dp))
    StageActionButton(
      label = "Jelajahi Musik",
      onClick = onExplore,
      tone = StageButtonTone.Primary,
      minHeight = 44.dp,
    )
  }
}

@Composable
private fun AllExcludedStateCard(onResetAndRetry: () -> Unit) {
  val colors = SonanceStageTokens.colors
  GenerateStateCardContainer {
    Icon(
      painter = painterResource(R.drawable.close),
      contentDescription = null,
      modifier = Modifier.size(44.dp),
      tint = colors.error,
    )
    Spacer(modifier = Modifier.height(12.dp))
    Text(
      text = "Semua Kandidat Dikecualikan",
      style = SonanceStageTokens.type.stageTitle,
      color = colors.inkPrimary,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = "Seluruh lagu benih saat ini masuk daftar pengecualian.",
      style = SonanceStageTokens.type.caption,
      color = colors.inkSecondary,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(18.dp))
    StageActionButton(
      label = "Reset Pengecualian & Coba Lagi",
      onClick = onResetAndRetry,
      tone = StageButtonTone.Primary,
      minHeight = 44.dp,
    )
  }
}

@Composable
private fun ErrorStateCard(message: String, onRetry: () -> Unit) {
  GenerateStateCardContainer {
    StageStatusStrip(
      message = "Gagal meracik: $message",
      isError = true,
      actionLabel = "Coba Lagi",
      onAction = onRetry,
    )
  }
}

@Composable
private fun GenerateStateCardContainer(
  padding: Dp = 22.dp,
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Surface(
    shape = SonanceStageTokens.shapes.stageHero,
    color = colors.tray,
    border = BorderStroke(1.dp, colors.borderStrong),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(padding),
      horizontalAlignment = Alignment.CenterHorizontally,
      content = content,
    )
  }
}
