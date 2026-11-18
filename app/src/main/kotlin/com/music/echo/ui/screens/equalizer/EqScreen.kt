package echo.music.iad1tya.ui.screens.equalizer

import android.annotation.SuppressLint
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.media.session.PlaybackState
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import echo.music.dsp.core.models.SavedEQProfile
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.theme.SonanceColors
import echo.music.iad1tya.utils.launchSafely
import timber.log.Timber

@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun EqScreen(
  navController: NavController? = null,
  viewModel: EQViewModel = hiltViewModel(),
  playbackState: PlaybackState? = null
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val playerConnection = LocalPlayerConnection.current

  var showError by remember { mutableStateOf<String?>(null) }

  val activityResultLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}

  val filePickerLauncher =
    rememberLauncherForActivityResult(contract = ActivityResultContracts.GetContent()) { uri ->
      if (uri != null) {
        try {
          val contentResolver = context.contentResolver
          var fileName = "custom_eq.txt"
          contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
              val displayNameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
              if (displayNameIndex >= 0) {
                val name = cursor.getString(displayNameIndex)
                if (!name.isNullOrBlank()) {
                  fileName = name
                }
              }
            }
          }

          val inputStream = contentResolver.openInputStream(uri)
          if (inputStream != null) {
            viewModel.importCustomProfile(
              fileName = fileName,
              inputStream = inputStream,
              onSuccess = { Timber.d("Custom EQ profile imported: $fileName") },
              onError = { error ->
                showError = context.getString(R.string.import_error_title) + ": " + error.message
              }
            )
          } else {
            showError = context.getString(R.string.error_file_read)
          }
        } catch (e: Exception) {
          showError = context.getString(R.string.error_file_open, e.message)
        }
      }
    }

  EqScreenContent(
    profiles = state.profiles,
    activeProfileId = state.activeProfileId,
    onProfileSelected = { viewModel.selectProfile(it) },
    onImportCustomEQ = { filePickerLauncher.launchSafely("text/plain", context) },
    onOpenSystemEqualizer = {
      playerConnection?.let { connection ->
        val intent =
          Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
            putExtra(AudioEffect.EXTRA_AUDIO_SESSION, connection.player.audioSessionId)
            putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
            putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
          }
        if (intent.resolveActivity(context.packageManager) != null) {
          activityResultLauncher.launch(intent)
        }
      }
    },
    onNavigateToAxion = { navController?.navigate("settings/equalizer") },
    onDeleteProfile = { viewModel.deleteProfile(it) }
  )

  if (showError != null) {
    AlertDialog(
      onDismissRequest = { showError = null },
      title = { Text(stringResource(R.string.import_error_title)) },
      text = { Text(showError ?: "") },
      confirmButton = {
        TextButton(onClick = { showError = null }) { Text(stringResource(android.R.string.ok)) }
      }
    )
  }

  if (state.error != null) {
    AlertDialog(
      onDismissRequest = { viewModel.clearError() },
      title = { Text(stringResource(R.string.error_title)) },
      text = { Text(stringResource(R.string.error_eq_apply_failed, state.error ?: "")) },
      confirmButton = {
        TextButton(onClick = { viewModel.clearError() }) {
          Text(stringResource(android.R.string.ok))
        }
      }
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EqScreenContent(
  profiles: List<SavedEQProfile>,
  activeProfileId: String?,
  onProfileSelected: (String?) -> Unit,
  onImportCustomEQ: () -> Unit,
  onOpenSystemEqualizer: () -> Unit,
  onNavigateToAxion: () -> Unit,
  onDeleteProfile: (String) -> Unit
) {
  Surface(
    modifier = Modifier.fillMaxWidth().heightIn(max = 620.dp).padding(16.dp),
    shape = RoundedCornerShape(24.dp),
    color = Color(0xFF0C0C14),
    border = BorderStroke(1.dp, Color(0xFF222236))
  ) {
    Column(modifier = Modifier.padding(18.dp)) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column {
          Text(
            text = "Equalizer Audio",
            style = MaterialTheme.typography.titleLarge.copy(
              fontWeight = FontWeight.Bold,
              fontSize = 18.sp
            ),
            color = Color(0xFFF1F5F9)
          )
          Text(
            text = "Pilih profil audio atau buka konsol studio",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
            color = Color(0xFF8E8E9F)
          )
        }

        IconButton(onClick = onImportCustomEQ) {
          Icon(
            painter = painterResource(R.drawable.add),
            contentDescription = "Impor",
            tint = Color(0xFF94A3B8)
          )
        }
      }

      Spacer(Modifier.height(14.dp))

      // Dual Launcher Tiles: Equalizer Studio & Dolby Atmos Sistem
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        // Tile 1: Equalizer Studio
        Surface(
          modifier = Modifier
            .weight(1f)
            .clickable(onClick = onNavigateToAxion),
          shape = RoundedCornerShape(14.dp),
          color = Color(0xFF141420),
          border = BorderStroke(1.dp, Color(0xFF252538))
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            Box(
              modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SonanceColors.AudioGreen.copy(alpha = 0.15f)),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                painter = painterResource(R.drawable.tune),
                contentDescription = null,
                tint = SonanceColors.AudioGreen,
                modifier = Modifier.size(18.dp)
              )
            }
            Spacer(Modifier.height(8.dp))
            Text(
              text = "Equalizer Studio",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = Color(0xFFF1F5F9)
            )
            Text(
              text = "5/10 Band & Dolby",
              style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
              color = SonanceColors.AudioGreen
            )
          }
        }

        // Tile 2: Dolby Atmos / Sistem
        Surface(
          modifier = Modifier
            .weight(1f)
            .clickable(onClick = onOpenSystemEqualizer),
          shape = RoundedCornerShape(14.dp),
          color = Color(0xFF141420),
          border = BorderStroke(1.dp, Color(0xFF252538))
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            Box(
              modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SonanceColors.ElectricCyan.copy(alpha = 0.15f)),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                painter = painterResource(R.drawable.equalizer),
                contentDescription = null,
                tint = SonanceColors.ElectricCyan,
                modifier = Modifier.size(18.dp)
              )
            }
            Spacer(Modifier.height(8.dp))
            Text(
              text = "Dolby Atmos HP",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = Color(0xFFF1F5F9)
            )
            Text(
              text = "Panel Audio Sistem",
              style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
              color = SonanceColors.ElectricCyan
            )
          }
        }
      }

      Spacer(Modifier.height(14.dp))
      HorizontalDivider(thickness = 0.5.dp, color = Color(0xFF1E1E2C))
      Spacer(Modifier.height(10.dp))

      // Profile List
      val customProfiles = profiles.filter { it.isCustom }

      LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        // No Equalization item
        item {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (activeProfileId == null) Color(0xFF1A261E) else Color(0xFF12121A),
            border = BorderStroke(1.dp, if (activeProfileId == null) SonanceColors.AudioGreen else Color(0xFF20202E)),
            modifier = Modifier.fillMaxWidth().clickable { onProfileSelected(null) }
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Box(
                modifier = Modifier
                  .size(10.dp)
                  .clip(CircleShape)
                  .background(if (activeProfileId == null) SonanceColors.AudioGreen else Color(0xFF404054))
              )
              Spacer(Modifier.width(12.dp))
              Column {
                Text(
                  text = "Bypass Audio Murni (Nonaktif)",
                  style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (activeProfileId == null) FontWeight.Bold else FontWeight.Medium
                  ),
                  color = if (activeProfileId == null) SonanceColors.AudioGreen else Color(0xFFF1F5F9)
                )
                Text(
                  text = "Output bit-exact tanpa modifikasi frekuensi",
                  style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                  color = Color(0xFF8E8E9F)
                )
              }
            }
          }
        }

        // Custom profiles
        items(customProfiles) { profile ->
          val isSelected = activeProfileId == profile.id
          var showDeleteDialog by remember { mutableStateOf(false) }

          Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isSelected) Color(0xFF1A261E) else Color(0xFF12121A),
            border = BorderStroke(1.dp, if (isSelected) SonanceColors.AudioGreen else Color(0xFF20202E)),
            modifier = Modifier.fillMaxWidth().clickable { onProfileSelected(profile.id) }
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Box(
                modifier = Modifier
                  .size(10.dp)
                  .clip(CircleShape)
                  .background(if (isSelected) SonanceColors.AudioGreen else Color(0xFF404054))
              )
              Spacer(Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = profile.name.ifBlank { profile.deviceModel },
                  style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                  ),
                  color = if (isSelected) SonanceColors.AudioGreen else Color(0xFFF1F5F9)
                )
                Text(
                  text = "${profile.bands.size} band parametrik",
                  style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                  color = Color(0xFF8E8E9F)
                )
              }

              IconButton(onClick = { showDeleteDialog = true }, modifier = Modifier.size(32.dp)) {
                Icon(
                  painter = painterResource(R.drawable.delete),
                  contentDescription = "Hapus",
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(18.dp)
                )
              }
            }
          }

          if (showDeleteDialog) {
            AlertDialog(
              onDismissRequest = { showDeleteDialog = false },
              title = { Text("Hapus Profil") },
              text = { Text("Apakah Anda yakin ingin menghapus profil '${profile.name}'?") },
              confirmButton = {
                TextButton(
                  onClick = {
                    onDeleteProfile(profile.id)
                    showDeleteDialog = false
                  }
                ) {
                  Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
              },
              dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                  Text("Batal")
                }
              }
            )
          }
        }
      }
    }
  }
}
