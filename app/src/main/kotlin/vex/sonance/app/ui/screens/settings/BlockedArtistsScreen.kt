package vex.sonance.app.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import vex.sonance.app.R
import vex.sonance.app.constants.BlockedArtistsKey
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsNavRow
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.component.StageUndoBar
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.rememberPreference

/** Displays artists hidden by the user and allows unblocking individual entries. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlockedArtistsScreen(navController: NavController) {
  val context = LocalContext.current
  val blockedArtists by rememberPreference(BlockedArtistsKey, emptySet())
  val coroutineScope = rememberCoroutineScope()
  val artistEntries = blockedArtists.toList()
  var lastRemovedEntry by remember { mutableStateOf<String?>(null) }

  StageSettingsScaffold(
    kicker = "FILTER KATALOG",
    title = stringResource(R.string.blocked_artists),
    subtitle = "Artis yang disembunyikan dari rekomendasi dan radio.",
    navController = navController,
    footerContent = {
      lastRemovedEntry?.let { removed ->
        val (_, removedName) = parseBlockedArtistEntry(removed, stringResource(R.string.unnamed_artist))
        StageUndoBar(
          visible = true,
          message = "Blokir '$removedName' dibuka",
          undoLabel = "Urungkan",
          onUndo = {
            coroutineScope.launch {
              context.dataStore.edit { prefs ->
                prefs[BlockedArtistsKey] = (prefs[BlockedArtistsKey] ?: emptySet()) + removed
              }
            }
            lastRemovedEntry = null
          },
          onDismiss = { lastRemovedEntry = null },
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
      }
    },
  ) {
    if (artistEntries.isEmpty()) {
      EmptyBlockedArtistsCard()
    } else {
      BlockedArtistsListCard(
        entries = artistEntries,
        onUnblock = { entry ->
          lastRemovedEntry = entry
          coroutineScope.launch {
            context.dataStore.edit { prefs ->
              prefs[BlockedArtistsKey] = (prefs[BlockedArtistsKey] ?: emptySet()) - entry
            }
          }
        },
      )
    }
  }
}

@Composable
private fun EmptyBlockedArtistsCard() {
  val colors = SonanceStageTokens.colors
  Surface(
    shape = SonanceStageTokens.shapes.sleeve,
    color = colors.sleeve,
    border = BorderStroke(1.dp, colors.border),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = stringResource(R.string.no_blocked_artists),
        style = SonanceStageTokens.type.stageTitle,
        color = colors.inkPrimary,
      )
      Text(
        text = stringResource(R.string.no_blocked_artists_desc),
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
      )
    }
  }
}

@Composable
private fun BlockedArtistsListCard(
  entries: List<String>,
  onUnblock: (String) -> Unit,
) {
  val unnamedArtist = stringResource(R.string.unnamed_artist)
  StageSettingsGroup(
    title = "DAFTAR TERBLOKIR",
    badge = "${entries.size} ARTIS",
  ) {
    entries.forEachIndexed { index, entry ->
      val (id, name) = parseBlockedArtistEntry(entry, unnamedArtist)
      StageSettingsNavRow(
        iconRes = R.drawable.person,
        title = name,
        subtitle = "ID: $id",
        valueBadge = stringResource(R.string.unblock).uppercase(),
        shape =
          if (index % 2 == 0) SonanceStageTokens.shapes.sleeve
          else SonanceStageTokens.shapes.sleeveMirror,
        onClick = { onUnblock(entry) },
      )
    }
  }
}

private fun parseBlockedArtistEntry(entry: String, fallbackName: String): Pair<String, String> {
  val id = entry.substringBefore("||")
  val name = if (entry.contains("||")) entry.substringAfter("||") else fallbackName
  return id to name
}
