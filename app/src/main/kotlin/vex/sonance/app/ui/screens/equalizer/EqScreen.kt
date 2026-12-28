package vex.sonance.app.ui.screens.equalizer

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.media.session.PlaybackState
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import timber.log.Timber
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.component.StageUndoBar
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.utils.launchSafely
import vex.sonance.dsp.core.models.SavedEQProfile

/** Quick equalizer dialog for switching saved parametric profiles or launching Equalizer Studio. */
@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun EqScreen(
  navController: NavController? = null,
  viewModel: EQViewModel = hiltViewModel(),
  playbackState: PlaybackState? = null,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val state by viewModel.state.collectAsStateWithLifecycle()
  val context = androidx.compose.ui.platform.LocalContext.current
  val playerConnection = LocalPlayerConnection.current

  var importError by remember { mutableStateOf<String?>(null) }
  var importSuccess by remember { mutableStateOf<String?>(null) }
  var pendingDeleteProfile by remember { mutableStateOf<SavedEQProfile?>(null) }

  LaunchedEffect(importSuccess) {
    if (importSuccess != null) {
      delay(2200L)
      importSuccess = null
    }
  }

  val systemEqUnavailable =
    remember(context, playerConnection) {
      val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL)
      intent.resolveActivity(context.packageManager) == null
    }

  val filePickerLauncher =
    rememberLauncherForActivityResult(contract = ActivityResultContracts.GetContent()) { uri ->
      if (uri == null) return@rememberLauncherForActivityResult
      importProfileFromUri(
        context = context,
        uri = uri,
        viewModel = viewModel,
        onSuccess = { importedName -> importSuccess = "Profil '$importedName' berhasil diimpor" },
        onError = { importError = it },
      )
    }

  val visibleCustomProfiles =
    remember(state.profiles, pendingDeleteProfile) {
      state.profiles.filter { it.isCustom && it.id != pendingDeleteProfile?.id }
    }

  Box(
    modifier = Modifier.fillMaxWidth().padding(16.dp).widthIn(max = 460.dp),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier
          .matchParentSize()
          .offset(x = 7.dp, y = 7.dp)
          .graphicsLayer {
            if (!reducedMotion) {
              rotationZ = -1.3f
            }
          }
          .clip(SonanceStageTokens.shapes.stageHero)
          .background(colors.accent.copy(alpha = 0.12f))
          .border(1.dp, colors.accent.copy(alpha = 0.28f), SonanceStageTokens.shapes.stageHero)
    )

    Surface(
      modifier = Modifier.fillMaxWidth().heightIn(max = 620.dp),
      shape = SonanceStageTokens.shapes.stageHero,
      color = colors.tray,
      border = BorderStroke(1.dp, colors.borderStrong),
      shadowElevation = 14.dp,
    ) {
      Column(
        modifier = Modifier.padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        EqDialogHeader(onImportCustomEQ = { filePickerLauncher.launchSafely("text/plain", context) })

        importError?.let { msg ->
          StageStatusStrip(
            message = msg,
            isError = true,
            actionLabel = "Tutup",
            onAction = { importError = null },
          )
        }
        state.error?.let { err ->
          StageStatusStrip(
            message = err,
            isError = true,
            actionLabel = "Tutup",
            onAction = viewModel::clearError,
          )
        }
        importSuccess?.let { msg ->
          StageStatusStrip(
            message = msg,
            isSuccess = true,
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          EqLauncherTile(
            title = "Equalizer Studio",
            subtitle = "5/10 Band & Dolby",
            iconRes = R.drawable.tune,
            shape = SonanceStageTokens.shapes.sleeve,
            isPrimary = true,
            enabled = true,
            disabledReason = null,
            onClick = { navController?.navigate("settings/equalizer") },
            modifier = Modifier.weight(1.15f).fillMaxHeight(),
          )
          EqLauncherTile(
            title = "Panel Sistem",
            subtitle = if (systemEqUnavailable) "Tidak tersedia di HP" else "Dolby Atmos / FX",
            iconRes = R.drawable.equalizer,
            shape = SonanceStageTokens.shapes.sleeveMirror,
            isPrimary = false,
            enabled = !systemEqUnavailable && playerConnection != null,
            disabledReason =
              when {
                systemEqUnavailable -> "Panel EQ sistem tidak ditemukan"
                playerConnection == null -> "Putar audio terlebih dahulu"
                else -> null
              },
            onClick = {
              launchSystemEqualizer(context, playerConnection)
            },
            modifier = Modifier.weight(1f).fillMaxHeight(),
          )
        }

        HorizontalDivider(thickness = 1.dp, color = colors.border)

        Text(
          text = "PROFIL PARAMETRIK (${visibleCustomProfiles.size + 1})",
          style = SonanceStageTokens.type.microTag,
          color = colors.accent,
        )

        LazyColumn(
          modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          item(key = "bypass") {
            EqProfileRow(
              title = "Bypass Audio Murni",
              subtitle = "Output bit-exact tanpa modifikasi frekuensi",
              bandBadge = "0 dB",
              selected = state.activeProfileId == null,
              onClick = { viewModel.selectProfile(null) },
              onDeleteClick = null,
            )
          }

          items(visibleCustomProfiles, key = { it.id }) { profile ->
            EqProfileRow(
              title = profile.name.ifBlank { profile.deviceModel },
              subtitle = "Profil kustom parametrik",
              bandBadge = "${profile.bands.size} BAND",
              selected = state.activeProfileId == profile.id,
              onClick = { viewModel.selectProfile(profile.id) },
              onDeleteClick = {
                pendingDeleteProfile = profile
              },
            )
          }
        }

        pendingDeleteProfile?.let { target ->
          StageUndoBar(
            visible = true,
            message = "Profil '${target.name.ifBlank { target.deviceModel }}' dihapus",
            undoLabel = "Urungkan",
            onUndo = { pendingDeleteProfile = null },
            onDismiss = {
              val idToRemove = target.id
              pendingDeleteProfile = null
              viewModel.deleteProfile(idToRemove)
            },
          )
        }
      }
    }
  }
}

@Composable
private fun EqDialogHeader(onImportCustomEQ: () -> Unit) {
  val colors = SonanceStageTokens.colors
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
      Text(
        text = "KONSOL AUDIO",
        style = SonanceStageTokens.type.microTag,
        color = colors.accent,
      )
      Text(
        text = "Equalizer Cepat",
        style = SonanceStageTokens.type.stageTitle,
        color = colors.inkPrimary,
      )
      Text(
        text = "Pilih profil frekuensi atau buka studio",
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
      )
    }

    StageKeyButton(
      contentDescription = "Impor profil EQ",
      onClick = onImportCustomEQ,
      size = 42.dp,
      shape = SonanceStageTokens.shapes.control,
    ) {
      Icon(
        painter = painterResource(R.drawable.add),
        contentDescription = null,
        tint = colors.accent,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

@Composable
private fun EqLauncherTile(
  title: String,
  subtitle: String,
  iconRes: Int,
  shape: Shape,
  isPrimary: Boolean,
  enabled: Boolean,
  disabledReason: String?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  StageSurfaceRow(
    onClick = onClick,
    selected = isPrimary,
    enabled = enabled,
    shape = shape,
    modifier = modifier,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Surface(
        shape = SonanceStageTokens.shapes.tag,
        color =
          if (!enabled) colors.disabledSurface
          else if (isPrimary) colors.accent
          else colors.elevated,
        modifier = Modifier.size(32.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint =
              when {
                !enabled -> colors.disabledInk
                isPrimary -> colors.onAccent
                else -> colors.accent
              },
            modifier = Modifier.size(18.dp),
          )
        }
      }
      Text(
        text = title,
        style = SonanceStageTokens.type.labelStrong,
        color = if (enabled) colors.inkPrimary else colors.disabledInk,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = if (!enabled && !disabledReason.isNullOrBlank()) disabledReason else subtitle,
        style = SonanceStageTokens.type.caption,
        color = if (isPrimary && enabled) colors.accent else colors.inkSecondary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun EqProfileRow(
  title: String,
  subtitle: String,
  bandBadge: String,
  selected: Boolean,
  onClick: () -> Unit,
  onDeleteClick: (() -> Unit)?,
) {
  val colors = SonanceStageTokens.colors
  StageSurfaceRow(
    onClick = onClick,
    selected = selected,
    shape = SonanceStageTokens.shapes.row,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(10.dp)
            .clip(SonanceStageTokens.shapes.orb)
            .background(if (selected) colors.accent else colors.borderStrong)
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = SonanceStageTokens.type.labelStrong,
          color = if (selected) colors.accent else colors.inkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Surface(
        shape = SonanceStageTokens.shapes.tag,
        color = if (selected) colors.accent.copy(alpha = 0.16f) else colors.elevated,
        border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
      ) {
        Text(
          text = bandBadge,
          style = SonanceStageTokens.type.microTag,
          color = if (selected) colors.accent else colors.inkSecondary,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
      }
      if (onDeleteClick != null) {
        StageKeyButton(
          contentDescription = "Hapus profil",
          onClick = onDeleteClick,
          size = 34.dp,
          shape = SonanceStageTokens.shapes.tag,
        ) {
          Icon(
            painter = painterResource(R.drawable.delete),
            contentDescription = null,
            tint = colors.error,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }
}

private fun importProfileFromUri(
  context: Context,
  uri: Uri,
  viewModel: EQViewModel,
  onSuccess: (String) -> Unit,
  onError: (String) -> Unit,
) {
  try {
    val contentResolver = context.contentResolver
    val fileName = resolveDisplayFileName(context, uri)
    val inputStream = contentResolver.openInputStream(uri)
    if (inputStream == null) {
      onError(context.getString(R.string.error_file_read))
      return
    }
    viewModel.importCustomProfile(
      fileName = fileName,
      inputStream = inputStream,
      onSuccess = {
        Timber.d("Custom EQ profile imported: $fileName")
        onSuccess(fileName)
      },
      onError = { error ->
        onError(context.getString(R.string.import_error_title) + ": " + error.message)
      },
    )
  } catch (e: Exception) {
    onError(context.getString(R.string.error_file_open, e.message))
  }
}

private fun resolveDisplayFileName(context: Context, uri: Uri): String {
  context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
    if (cursor.moveToFirst()) {
      val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
      if (nameIndex >= 0) {
        val name = cursor.getString(nameIndex)
        if (!name.isNullOrBlank()) return name
      }
    }
  }
  return "custom_eq.txt"
}

private fun launchSystemEqualizer(
  context: Context,
  playerConnection: PlayerConnection?,
) {
  val connection = playerConnection ?: return
  val intent =
    Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
      putExtra(AudioEffect.EXTRA_AUDIO_SESSION, connection.player.audioSessionId)
      putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
      putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
  if (intent.resolveActivity(context.packageManager) != null) {
    context.startActivity(intent)
  }
}
