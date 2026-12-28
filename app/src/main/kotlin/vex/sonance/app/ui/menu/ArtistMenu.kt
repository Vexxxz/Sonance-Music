package vex.sonance.app.ui.menu

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.ArtistSongSortType
import vex.sonance.app.db.entities.Artist
import vex.sonance.app.db.entities.SpeedDialItem
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.playback.queues.ListQueue
import vex.sonance.app.ui.component.ArtistListItem
import vex.sonance.app.ui.component.Material3MenuGroup
import vex.sonance.app.ui.component.Material3MenuItemData
import vex.sonance.app.ui.component.NewAction

/** Context menu for a local library [Artist]. */
@Composable
fun ArtistMenu(
  originalArtist: Artist,
  coroutineScope: CoroutineScope,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isGuest = LocalListenTogetherManager.current?.isGuestPlaybackRestricted == true
  val artistState = database.artist(originalArtist.id).collectAsState(initial = originalArtist)
  val artist = artistState.value ?: originalArtist
  val isPinned by database.speedDialDao.isPinned(artist.id).collectAsState(initial = false)

  ArtistListItem(
    artist = artist,
    shape = MaterialTheme.shapes.large,
    color = Color.Transparent,
    badges = {},
    trailingContent = {},
  )

  HorizontalDivider()
  Spacer(modifier = Modifier.height(12.dp))

  LazyColumn(
    contentPadding =
      PaddingValues(
        bottom = 8.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()
      )
  ) {
    item {
      val launchArtistQueue: (shuffled: Boolean) -> Unit = { shuffled ->
        coroutineScope.launch {
          val songs =
            withContext(Dispatchers.IO) {
              database
                .artistSongs(artist.id, ArtistSongSortType.CREATE_DATE, true)
                .first()
                .map { it.toMediaItem() }
                .let { if (shuffled) it.shuffled() else it }
            }
          playerConnection.playQueue(ListQueue(title = artist.artist.name, items = songs))
        }
        onDismiss()
      }

      vex.sonance.app.ui.component.NewActionGrid(
        actions =
          buildList {
            if (!isGuest && artist.songCount > 0) {
              add(
                NewAction(
                  icon = { MenuActionGridIcon(R.drawable.play) },
                  text = stringResource(R.string.play),
                  onClick = { launchArtistQueue(false) },
                )
              )
              add(
                NewAction(
                  icon = { MenuActionGridIcon(R.drawable.shuffle) },
                  text = stringResource(R.string.shuffle),
                  onClick = { launchArtistQueue(true) },
                )
              )
            }
            add(
              NewAction(
                icon = { MenuActionGridIcon(if (isPinned) R.drawable.remove else R.drawable.add) },
                text = if (isPinned) "Unpin" else "Pin",
                onClick = {
                  coroutineScope.launch(Dispatchers.IO) {
                    if (isPinned) {
                      database.speedDialDao.delete(artist.id)
                    } else {
                      database.speedDialDao.insert(
                        SpeedDialItem(
                          id = artist.id,
                          title = artist.artist.name,
                          subtitle = null,
                          thumbnailUrl = artist.artist.thumbnailUrl,
                          type = "ARTIST",
                        )
                      )
                    }
                  }
                  onDismiss()
                },
              )
            )
            if (artist.artist.isYouTubeArtist) {
              add(
                shareTextAction(
                  context = context,
                  shareText = "https://music.youtube.com/channel/${artist.id}",
                  onDismiss = onDismiss,
                )
              )
            }
          },
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp),
        columns = if (isGuest) 1 else 3,
      )
    }

    item {
      val subscribed = artist.artist.bookmarkedAt != null
      Material3MenuGroup(
        items =
          listOf(
            Material3MenuItemData(
              title = {
                Text(
                  text = stringResource(if (subscribed) R.string.subscribed else R.string.subscribe)
                )
              },
              icon = {
                Icon(
                  painter =
                    painterResource(
                      if (subscribed) R.drawable.subscribed else R.drawable.subscribe
                    ),
                  contentDescription = null,
                )
              },
              onClick = { database.transaction { update(artist.artist.toggleLike()) } },
            )
          )
      )
    }
  }
}
