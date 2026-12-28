package vex.sonance.app.ui.component

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.LocalDatabase
import vex.sonance.app.R
import vex.sonance.app.db.entities.Playlist
import vex.sonance.app.ui.theme.SonanceStageTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalSongPickerDialog(playlist: Playlist, onDismiss: () -> Unit) {
  val stage = SonanceStageTokens.colors
  val database = LocalDatabase.current
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  val localSongs by database.localSongs().collectAsState(initial = emptyList())
  val selectedSongs = remember { mutableStateListOf<String>() }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = stage.elevated,
    contentColor = stage.inkPrimary,
    scrimColor = stage.scrim,
    shape = SonanceStageTokens.shapes.sheet,
    dragHandle = {
      Box(
        modifier =
          Modifier.padding(top = 12.dp, bottom = 8.dp)
            .size(width = 36.dp, height = 4.dp)
            .background(stage.borderStrong, CircleShape)
      )
    },
    modifier = Modifier.fillMaxHeight(0.9f),
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Add Local Songs",
          style = SonanceStageTokens.type.sectionTitle.copy(fontWeight = FontWeight.Bold),
          color = stage.inkPrimary,
        )
        StageActionButton(
          label = stringResource(android.R.string.ok),
          onClick = {
            if (selectedSongs.isNotEmpty()) {
              coroutineScope.launch(Dispatchers.IO) {
                database.addSongToPlaylist(playlist, selectedSongs.toList())
                withContext(Dispatchers.Main) {
                  Toast.makeText(context, "Added ${selectedSongs.size} songs", Toast.LENGTH_SHORT)
                    .show()
                  onDismiss()
                }
              }
            }
          },
          enabled = selectedSongs.isNotEmpty(),
        )
      }

      if (localSongs.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text(
            text = "No local songs found",
            style = SonanceStageTokens.type.body,
            color = stage.inkSecondary,
          )
        }
      } else {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
          items(localSongs, key = { it.id }) { song ->
            val isSelected = selectedSongs.contains(song.song.id)
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable {
                    if (isSelected) selectedSongs.remove(song.song.id)
                    else selectedSongs.add(song.song.id)
                  }
                  .padding(horizontal = 16.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(
                checked = isSelected,
                onCheckedChange = { checked ->
                  if (checked) selectedSongs.add(song.song.id)
                  else selectedSongs.remove(song.song.id)
                },
                colors =
                  CheckboxDefaults.colors(
                    checkedColor = stage.accent,
                    checkmarkColor = stage.onAccent,
                    uncheckedColor = stage.inkSecondary,
                  ),
              )
              Spacer(modifier = Modifier.width(14.dp))
              Column {
                Text(
                  text = song.song.title,
                  style = SonanceStageTokens.type.body,
                  color = stage.inkPrimary,
                  maxLines = 1,
                )
                Text(
                  text =
                    if (song.artists.isNotEmpty()) song.artists.joinToString { it.name }
                    else "Unknown Artist",
                  style = SonanceStageTokens.type.caption,
                  color = stage.inkSecondary,
                  maxLines = 1,
                )
              }
            }
          }
        }
      }
    }
  }
}
