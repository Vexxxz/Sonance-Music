package vex.sonance.app.ui.menu

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.db.entities.ArtistEntity
import vex.sonance.app.db.entities.SpeedDialItem
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.ui.component.Material3MenuGroup
import vex.sonance.app.ui.component.Material3MenuItemData
import vex.sonance.app.ui.component.NewAction
import vex.sonance.app.ui.component.NewActionGrid
import vex.sonance.app.ui.component.YouTubeListItem
import vex.sonance.innertube.models.ArtistItem

/** Context menu for a remote YouTube Music [ArtistItem]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeArtistMenu(
  artist: ArtistItem,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val libraryArtist by database.artist(artist.id).collectAsState(initial = null)
  val isGuest = LocalListenTogetherManager.current?.isGuestPlaybackRestricted == true
  val isPinned by database.speedDialDao.isPinned(artist.id).collectAsState(initial = false)
  val coroutineScope = rememberCoroutineScope()

  YouTubeListItem(
    item = artist,
    shape = MaterialTheme.shapes.large,
    color = Color.Transparent,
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
      NewActionGrid(
        actions =
          buildList {
            if (!isGuest) {
              artist.radioEndpoint?.let { watchEndpoint ->
                add(
                  NewAction(
                    icon = { MenuActionGridIcon(R.drawable.radio) },
                    text = stringResource(R.string.start_an_radio),
                    onClick = {
                      playerConnection.playQueue(YouTubeQueue(watchEndpoint))
                      onDismiss()
                    },
                  )
                )
              }
            }
            add(
              NewAction(
                icon = { MenuActionGridIcon(if (isPinned) R.drawable.remove else R.drawable.add) },
                text = if (isPinned) "Unpin" else "Pin",
                onClick = {
                  coroutineScope.launch(Dispatchers.IO) {
                    if (isPinned) database.speedDialDao.delete(artist.id)
                    else database.speedDialDao.insert(SpeedDialItem.fromYTItem(artist))
                  }
                  onDismiss()
                },
              )
            )
            add(
              shareTextAction(
                context = context,
                shareText = artist.shareLink,
                onDismiss = onDismiss,
              )
            )
          },
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp),
        columns = if (isGuest) 1 else 3,
      )
    }

    item {
      val subscribed = libraryArtist?.artist?.bookmarkedAt != null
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
              onClick = {
                database.query {
                  val current = libraryArtist
                  if (current != null) {
                    update(current.artist.toggleLike())
                  } else {
                    insert(
                      ArtistEntity(
                          id = artist.id,
                          name = artist.title,
                          channelId = artist.channelId,
                          thumbnailUrl = artist.thumbnail,
                        )
                        .toggleLike()
                    )
                  }
                }
              },
            )
          )
      )
    }
  }
}
