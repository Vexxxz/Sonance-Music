package vex.sonance.app.ui.component

import android.app.Activity
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.yalantis.ucrop.UCrop
import java.io.File
import java.time.LocalDateTime
import java.util.logging.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.LocalDatabase
import vex.sonance.app.R
import vex.sonance.app.constants.DarkModeKey
import vex.sonance.app.constants.InnerTubeCookieKey
import vex.sonance.app.db.entities.PlaylistEntity
import vex.sonance.app.extensions.isSyncEnabled
import vex.sonance.app.ui.screens.settings.DarkMode
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.buildPlaylistCoverCropIntent
import vex.sonance.app.utils.createPlaylistTempCropTarget
import vex.sonance.app.utils.launchSafely
import vex.sonance.app.utils.persistPlaylistCoverImage
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference
import vex.sonance.innertube.YouTube

@Composable
fun CreatePlaylistDialog(
  onDismiss: () -> Unit,
  initialTextFieldValue: String? = null,
  allowSyncing: Boolean = true,
  isLocal: Boolean = false,
  onPlaylistCreated: ((String) -> Unit)? = null,
) {
  val database = LocalDatabase.current
  val coroutineScope = rememberCoroutineScope()
  var nameField by remember { mutableStateOf(TextFieldValue(initialTextFieldValue ?: "")) }
  var syncedPlaylist by remember { mutableStateOf(false) }
  var selectedCoverUri by remember { mutableStateOf<Uri?>(null) }
  var pendingTempCropFile by remember { mutableStateOf<File?>(null) }
  var pendingTempCropUri by remember { mutableStateOf<Uri?>(null) }

  val context = LocalContext.current
  val stage = SonanceStageTokens.colors
  val focusRequester = remember { FocusRequester() }
  val (darkMode, _) = rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
  val darkTheme = darkMode == DarkMode.ON || (darkMode == DarkMode.AUTO && isSystemInDarkTheme())
  val cropSurfaceArgb = stage.canvas.toArgb()
  val cropOnSurfaceArgb = stage.inkPrimary.toArgb()
  val editCoverTitle = stringResource(R.string.edit_playlist_cover)
  val innerTubeCookie by rememberPreference(InnerTubeCookieKey, "")
  val isSignedIn = innerTubeCookie.isNotEmpty()

  val cropLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
      if (res.resultCode == Activity.RESULT_OK) {
        val output = res.data?.let { UCrop.getOutput(it) } ?: pendingTempCropUri
        if (output != null) selectedCoverUri = output
      } else {
        pendingTempCropFile?.delete()
        pendingTempCropFile = null
        pendingTempCropUri = null
      }
    }

  val pickCoverLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      uri ?: return@rememberLauncherForActivityResult
      pendingTempCropFile?.delete()
      val (tempFile, destUri) = createPlaylistTempCropTarget(context)
      pendingTempCropFile = tempFile
      pendingTempCropUri = destUri
      cropLauncher.launch(
        buildPlaylistCoverCropIntent(
          context = context,
          sourceUri = uri,
          destUri = destUri,
          toolbarTitle = editCoverTitle,
          darkTheme = darkTheme,
          surfaceColor = cropSurfaceArgb,
          onSurfaceColor = cropOnSurfaceArgb,
        )
      )
    }

  LaunchedEffect(Unit) {
    delay(250)
    focusRequester.requestFocus()
  }

  DisposableEffect(Unit) { onDispose { pendingTempCropFile?.delete() } }

  fun submitCreate() {
    val playlistName = nameField.text.trim()
    if (playlistName.isEmpty()) return

    val coverUriSnapshot = selectedCoverUri
    onDismiss()
    coroutineScope.launch(Dispatchers.IO) {
      val persistedCoverUrl = coverUriSnapshot?.let { persistPlaylistCoverImage(context, it) }
      pendingTempCropFile?.delete()
      val browseId =
        when {
          syncedPlaylist && isSignedIn -> YouTube.createPlaylist(playlistName)
          syncedPlaylist -> {
            Logger.getLogger("CreatePlaylistDialog").warning("Not signed in")
            return@launch
          }
          else -> null
        }

      var finalThumbnailUrl = persistedCoverUrl
      if (browseId != null && coverUriSnapshot != null) {
        val bytes =
          try {
            context.contentResolver.openInputStream(coverUriSnapshot)?.use { it.readBytes() }
          } catch (_: Exception) {
            null
          }
        if (bytes != null) {
          YouTube.uploadCustomThumbnailLink(browseId, bytes).onSuccess { remoteUrl ->
            finalThumbnailUrl = remoteUrl
          }
        }
      }

      val playlistEntity =
        PlaylistEntity(
          name = playlistName,
          browseId = browseId,
          thumbnailUrl = finalThumbnailUrl,
          bookmarkedAt = LocalDateTime.now(),
          isEditable = true,
          isLocal = isLocal,
        )
      database.query { insert(playlistEntity) }
      withContext(Dispatchers.Main) { onPlaylistCreated?.invoke(playlistEntity.id) }
    }
  }

  fun toggleSync() {
    val isYtmSyncEnabled = context.isSyncEnabled()
    when {
      !isSignedIn && !syncedPlaylist ->
        Toast.makeText(
            context,
            context.getString(R.string.not_logged_in_youtube),
            Toast.LENGTH_SHORT,
          )
          .show()
      !isYtmSyncEnabled ->
        Toast.makeText(context, context.getString(R.string.sync_disabled), Toast.LENGTH_SHORT)
          .show()
      else -> syncedPlaylist = !syncedPlaylist
    }
  }

  DefaultDialog(
    onDismiss = onDismiss,
    title = {
      Text(
        text = stringResource(R.string.create_playlist),
        style = SonanceStageTokens.type.sectionTitle,
        color = stage.inkPrimary,
      )
    },
    buttons = {
      StageActionButton(
        label = stringResource(android.R.string.cancel),
        onClick = {
          pendingTempCropFile?.delete()
          onDismiss()
        },
        tone = StageButtonTone.Ghost,
      )
      StageActionButton(
        label = stringResource(android.R.string.ok),
        enabled = nameField.text.isNotBlank(),
        onClick = ::submitCreate,
      )
    },
  ) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      PlaylistCoverPickerTile(
        selectedCoverUri = selectedCoverUri,
        onPickCover = {
          pickCoverLauncher.launchSafely(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            context,
          )
        },
        onClearCover = {
          selectedCoverUri = null
          pendingTempCropFile?.delete()
          pendingTempCropFile = null
          pendingTempCropUri = null
        },
      )

      Spacer(Modifier.height(6.dp))
      Text(
        text =
          if (selectedCoverUri != null) "Ketuk foto untuk ganti sampul"
          else "Opsional · otomatis pakai 4 sampul lagu awal",
        style = SonanceStageTokens.type.microTag,
        color = stage.inkMuted,
      )

      Spacer(Modifier.height(14.dp))

      OutlinedTextField(
        value = nameField,
        onValueChange = { nameField = it },
        placeholder = {
          Text(
            text = stringResource(R.string.playlist_name),
            color = stage.inkMuted,
          )
        },
        singleLine = true,
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = stage.accent,
            unfocusedBorderColor = stage.borderStrong,
            focusedContainerColor = stage.sleeve,
            unfocusedContainerColor = stage.tray,
            focusedTextColor = stage.inkPrimary,
            unfocusedTextColor = stage.inkPrimary,
            cursorColor = stage.accent,
          ),
        textStyle = SonanceStageTokens.type.body,
        shape = SonanceStageTokens.shapes.tag,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { submitCreate() }),
        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
      )

      if (allowSyncing) {
        Spacer(Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth().clickable { toggleSync() }.padding(vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(
              text = stringResource(R.string.sync_playlist),
              style = SonanceStageTokens.type.body,
              color = stage.inkPrimary,
            )
            Text(
              text = stringResource(R.string.allows_for_sync_witch_youtube),
              style = SonanceStageTokens.type.caption,
              color = stage.inkSecondary,
            )
          }
          StageMechanicalSwitch(checked = syncedPlaylist, onCheckedChange = { toggleSync() })
        }
      }
    }
  }
}

@Composable
private fun PlaylistCoverPickerTile(
  selectedCoverUri: Uri?,
  onPickCover: () -> Unit,
  onClearCover: () -> Unit,
) {
  val stage = SonanceStageTokens.colors
  Box(modifier = Modifier.size(96.dp), contentAlignment = Alignment.Center) {
    Surface(
      shape = SonanceStageTokens.shapes.sleeve,
      color = stage.tray,
      border = BorderStroke(1.dp, stage.borderStrong),
      modifier =
        Modifier.fillMaxSize()
          .clip(SonanceStageTokens.shapes.sleeve)
          .clickable(onClick = onPickCover),
    ) {
      if (selectedCoverUri != null) {
        AsyncImage(
          model = selectedCoverUri,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Column(
          modifier = Modifier.fillMaxSize().padding(8.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Icon(
            painter = painterResource(R.drawable.insert_photo),
            contentDescription = stringResource(R.string.edit_playlist_cover),
            tint = stage.accent,
            modifier = Modifier.size(28.dp),
          )
          Spacer(Modifier.height(6.dp))
          Text(
            text = stringResource(R.string.choose_photo),
            style = SonanceStageTokens.type.microTag,
            color = stage.inkSecondary,
          )
        }
      }
    }

    if (selectedCoverUri != null) {
      Surface(
        onClick = onClearCover,
        shape = CircleShape,
        color = stage.canvas.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, stage.borderStrong),
        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(24.dp),
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
          Icon(
            painter = painterResource(R.drawable.close),
            contentDescription = "Hapus foto",
            tint = stage.inkPrimary,
            modifier = Modifier.size(14.dp),
          )
        }
      }
    }
  }
}
