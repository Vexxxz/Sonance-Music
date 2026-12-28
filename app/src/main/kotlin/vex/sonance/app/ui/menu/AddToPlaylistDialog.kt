package vex.sonance.app.ui.menu

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import coil3.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.LocalDatabase
import vex.sonance.app.R
import vex.sonance.app.constants.AddToPlaylistSortDescendingKey
import vex.sonance.app.constants.AddToPlaylistSortTypeKey
import vex.sonance.app.constants.ListThumbnailSize
import vex.sonance.app.constants.PlaylistSortType
import vex.sonance.app.constants.ThumbnailCornerRadius
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.Playlist
import vex.sonance.app.db.entities.PlaylistEntity
import vex.sonance.app.spotify.SpotifyMapper
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.component.CreatePlaylistDialog
import vex.sonance.app.ui.component.DefaultDialog
import vex.sonance.app.ui.component.ListDialog
import vex.sonance.app.ui.component.ListItem
import vex.sonance.app.ui.component.PlaylistListItem
import vex.sonance.app.ui.component.SortHeader
import vex.sonance.app.ui.component.UnifiedPlaylistItem
import vex.sonance.app.utils.listItemShape
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.PlaylistsViewModel
import vex.sonance.innertube.YouTube

private val SpotifyGreen = Color(0xFF1DB954)

/**
 * Dialog for picking a local or Spotify playlist to add one or more tracks to, with search,
 * sorting, playlist creation, and duplicate-handling prompts.
 */
@Composable
fun AddToPlaylistDialog(
  isVisible: Boolean,
  allowSyncing: Boolean = true,
  initialTextFieldValue: String? = null,
  songIdsHint: List<String> = emptyList(),
  onGetSong: suspend (Playlist) -> List<String>,
  onDismiss: () -> Unit,
  viewModel: PlaylistsViewModel = hiltViewModel(),
) {
  val database = LocalDatabase.current
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val (sortType, onSortTypeChange) =
    rememberEnumPreference(AddToPlaylistSortTypeKey, PlaylistSortType.NAME)
  val (sortDescending, onSortDescendingChange) =
    rememberPreference(AddToPlaylistSortDescendingKey, false)
  val playlists by viewModel.allPlaylists.collectAsState()
  val spotifyPlaylists by viewModel.spotifyPlaylists.collectAsState()
  val isSpotifyAuthenticated by viewModel.isSpotifyAuthenticated.collectAsState()
  var showCreatePlaylistDialog by rememberSaveable { mutableStateOf(false) }

  var showDuplicateDialog by remember { mutableStateOf(false) }
  var selectedPlaylist by remember { mutableStateOf<Playlist?>(null) }
  var songIds by remember { mutableStateOf<List<String>?>(null) }
  var duplicates by remember { mutableStateOf(emptyList<String>()) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var localDuplicateCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
  var spotifyDuplicateCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
  val candidateSongIds = remember(songIdsHint, songIds) { songIdsHint.ifEmpty { songIds.orEmpty() } }

  LaunchedEffect(isVisible, candidateSongIds, playlists, spotifyPlaylists, isSpotifyAuthenticated) {
    if (!isVisible || candidateSongIds.isEmpty()) {
      localDuplicateCounts = emptyMap()
      spotifyDuplicateCounts = emptyMap()
    } else {
      localDuplicateCounts =
        viewModel.findLocalDuplicateCounts(playlists.map { it.id }, candidateSongIds)
      spotifyDuplicateCounts =
        if (isSpotifyAuthenticated) {
          viewModel.findSpotifyDuplicateCounts(
            playlistIds = spotifyPlaylists.map { it.id },
            songIds = candidateSongIds,
            includeLiked = true,
          )
        } else {
          emptyMap()
        }
    }
  }

  val filteredPlaylists =
    remember(playlists, spotifyPlaylists, isSpotifyAuthenticated, searchQuery) {
      val localItems = playlists.map { UnifiedPlaylistItem.Local(it) }
      val spotifyItems =
        if (isSpotifyAuthenticated) {
          listOf(UnifiedPlaylistItem.SpotifyLiked) +
            spotifyPlaylists.map { UnifiedPlaylistItem.Spotify(it) }
        } else {
          emptyList()
        }
      val all: List<UnifiedPlaylistItem> = localItems + spotifyItems
      if (searchQuery.isBlank()) all
      else all.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }

  if (isVisible) {
    val totalItemsCount = 1 + filteredPlaylists.size
    ListDialog(onDismiss = onDismiss) {
      item {
        ListItem(
          title = stringResource(R.string.create_playlist),
          thumbnailContent = {
            Image(
              painter = painterResource(R.drawable.add),
              contentDescription = null,
              colorFilter = ColorFilter.tint(SonanceStageTokens.colors.inkPrimary),
              modifier = Modifier.size(ListThumbnailSize),
            )
          },
          shape = listItemShape(index = 0, count = totalItemsCount),
          modifier = Modifier.clickable { showCreatePlaylistDialog = true },
        )
      }

      if (playlists.isNotEmpty() || spotifyPlaylists.isNotEmpty()) {
        item {
          PlaylistSearchField(
            searchQuery = searchQuery,
            onSearchQueryChange = { searchQuery = it },
          )
        }
      }

      if (playlists.isNotEmpty()) {
        item {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp),
          ) {
            SortHeader(
              sortType = sortType,
              sortDescending = sortDescending,
              onSortTypeChange = onSortTypeChange,
              onSortDescendingChange = onSortDescendingChange,
              sortTypeText = { type ->
                when (type) {
                  PlaylistSortType.CREATE_DATE -> R.string.sort_by_create_date
                  PlaylistSortType.NAME -> R.string.sort_by_name
                  PlaylistSortType.SONG_COUNT -> R.string.sort_by_song_count
                  PlaylistSortType.LAST_UPDATED -> R.string.sort_by_last_updated
                }
              },
            )
          }
        }
      }

      if (filteredPlaylists.isEmpty() && searchQuery.isNotEmpty()) {
        item {
          Text(
            text = stringResource(R.string.no_results_found),
            style = SonanceStageTokens.type.body,
            color = SonanceStageTokens.colors.inkSecondary,
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            textAlign = TextAlign.Center,
          )
        }
      }

      itemsIndexed(filteredPlaylists) { index, item ->
        val shape = listItemShape(index = index + 1, count = totalItemsCount)
        val stage = SonanceStageTokens.colors
        val targetCount = candidateSongIds.size
        when (item) {
          is UnifiedPlaylistItem.Local -> {
            val playlist = item.playlist
            val matchCount = localDuplicateCounts[playlist.id] ?: 0
            PlaylistListItem(
              playlist = playlist,
              shape = shape,
              border = if (matchCount > 0) BorderStroke(1.dp, stage.accent.copy(alpha = 0.38f)) else null,
              trailingContent = {
                if (matchCount > 0) {
                  AlreadyInPlaylistBadge(matchCount = matchCount, totalCount = targetCount)
                }
              },
              modifier =
                Modifier.clickable {
                  selectedPlaylist = playlist
                  coroutineScope.launch {
                    val ids = songIds ?: withContext(Dispatchers.IO) { onGetSong(playlist) }
                    songIds = ids
                    val dupes =
                      withContext(Dispatchers.IO) { database.playlistDuplicates(playlist.id, ids) }
                    duplicates = dupes
                    if (dupes.isNotEmpty()) {
                      showDuplicateDialog = true
                    } else {
                      onDismiss()
                      withContext(Dispatchers.IO) {
                        database.addSongToPlaylist(playlist, ids)
                        playlist.playlist.browseId?.let { plist ->
                          ids.forEach { YouTube.addToPlaylist(plist, it) }
                        }
                      }
                      Toast.makeText(
                          context,
                          context.getString(R.string.added_to_playlist, playlist.playlist.name),
                          Toast.LENGTH_SHORT,
                        )
                        .show()
                    }
                  }
                },
            )
          }
          is UnifiedPlaylistItem.Spotify -> {
            val spotifyPlaylist = item.playlist
            val coverUrl =
              remember(spotifyPlaylist) { SpotifyMapper.getPlaylistThumbnail(spotifyPlaylist) }
            val songCount = spotifyPlaylist.tracks?.total?.takeIf { it > 0 }
            val matchCount = spotifyDuplicateCounts[spotifyPlaylist.id] ?: 0
            ListItem(
              title = spotifyPlaylist.name,
              subtitle = if (songCount != null) "$songCount lagu" else "Playlist Spotify",
              badges = { SpotifyBadge() },
              border = if (matchCount > 0) BorderStroke(1.dp, stage.accent.copy(alpha = 0.38f)) else null,
              trailingContent = {
                if (matchCount > 0) {
                  AlreadyInPlaylistBadge(matchCount = matchCount, totalCount = targetCount)
                }
              },
              thumbnailContent = {
                if (coverUrl != null) {
                  AsyncImage(
                    model = coverUrl,
                    contentDescription = null,
                    modifier =
                      Modifier.size(ListThumbnailSize)
                        .clip(RoundedCornerShape(ThumbnailCornerRadius)),
                  )
                } else {
                  Image(
                    painter = painterResource(R.drawable.ic_spotify),
                    contentDescription = null,
                    modifier =
                      Modifier.size(ListThumbnailSize)
                        .clip(RoundedCornerShape(ThumbnailCornerRadius)),
                  )
                }
              },
              shape = shape,
              modifier =
                Modifier.clickable {
                  onDismiss()
                  addSongsToSpotifyTarget(
                    coroutineScope = coroutineScope,
                    context = context,
                    database = database,
                    viewModel = viewModel,
                    targetId = spotifyPlaylist.id,
                    displayTargetName = spotifyPlaylist.name,
                    cachedSongIds = songIds,
                    onCacheSongIds = { songIds = it },
                    onGetSong = onGetSong,
                  )
                },
            )
          }
          is UnifiedPlaylistItem.SpotifyLiked -> {
            val matchCount = spotifyDuplicateCounts["SPOTIFY_LIKED_SONGS"] ?: 0
            ListItem(
              title = item.name,
              subtitle = "Lagu Favorit Spotify",
              badges = { SpotifyBadge() },
              border = if (matchCount > 0) BorderStroke(1.dp, stage.accent.copy(alpha = 0.38f)) else null,
              trailingContent = {
                if (matchCount > 0) {
                  AlreadyInPlaylistBadge(matchCount = matchCount, totalCount = targetCount)
                }
              },
              thumbnailContent = {
                Surface(
                  shape = RoundedCornerShape(ThumbnailCornerRadius),
                  color = SpotifyGreen.copy(alpha = 0.2f),
                  modifier = Modifier.size(ListThumbnailSize),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      painter = painterResource(R.drawable.favorite),
                      contentDescription = null,
                      tint = SpotifyGreen,
                      modifier = Modifier.size(24.dp),
                    )
                  }
                }
              },
              shape = shape,
              modifier =
                Modifier.clickable {
                  onDismiss()
                  addSongsToSpotifyTarget(
                    coroutineScope = coroutineScope,
                    context = context,
                    database = database,
                    viewModel = viewModel,
                    targetId = "SPOTIFY_LIKED_SONGS",
                    displayTargetName = "Lagu yang Disukai",
                    cachedSongIds = songIds,
                    onCacheSongIds = { songIds = it },
                    onGetSong = onGetSong,
                  )
                },
            )
          }
        }
      }
    }
  }

  if (showCreatePlaylistDialog) {
    CreatePlaylistDialog(
      onDismiss = { showCreatePlaylistDialog = false },
      initialTextFieldValue = initialTextFieldValue,
      allowSyncing = allowSyncing,
    )
  }

  if (showDuplicateDialog) {
    DuplicateTracksDialog(
      duplicates = duplicates,
      selectedPlaylist = selectedPlaylist,
      songIds = songIds,
      database = database,
      context = context,
      coroutineScope = coroutineScope,
      onCloseDuplicateDialog = { showDuplicateDialog = false },
      onDismissParent = onDismiss,
    )
  }
}

@Composable
private fun PlaylistSearchField(
  searchQuery: String,
  onSearchQueryChange: (String) -> Unit,
) {
  val stage = SonanceStageTokens.colors
  OutlinedTextField(
    value = searchQuery,
    onValueChange = onSearchQueryChange,
    placeholder = {
      Text(
        text = stringResource(R.string.search),
        style = SonanceStageTokens.type.body,
        color = stage.inkMuted,
      )
    },
    leadingIcon = {
      Icon(
        painter = painterResource(R.drawable.search),
        contentDescription = null,
        tint = stage.accent,
      )
    },
    trailingIcon = {
      if (searchQuery.isNotEmpty()) {
        IconButton(onClick = { onSearchQueryChange("") }) {
          Icon(
            painter = painterResource(R.drawable.close),
            contentDescription = null,
            tint = stage.inkSecondary,
          )
        }
      }
    },
    singleLine = true,
    shape = SonanceStageTokens.shapes.tag,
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
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
  )
}

@Composable
internal fun AlreadyInPlaylistBadge(
  matchCount: Int,
  totalCount: Int,
  modifier: Modifier = Modifier,
) {
  val stage = SonanceStageTokens.colors
  val label = if (totalCount <= 1 || matchCount >= totalCount) "Sudah ada" else "$matchCount ada"
  Surface(
    color = stage.accent.copy(alpha = 0.14f),
    shape = RoundedCornerShape(50),
    border = BorderStroke(1.dp, stage.accent.copy(alpha = 0.38f)),
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
      Icon(
        painter = painterResource(R.drawable.check),
        contentDescription = null,
        tint = stage.accent,
        modifier = Modifier.size(12.dp),
      )
      Text(
        text = label,
        style = SonanceStageTokens.type.caption,
        color = stage.accent,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun SpotifyBadge() {
  Surface(
    shape = RoundedCornerShape(4.dp),
    color = SpotifyGreen.copy(alpha = 0.15f),
    border = BorderStroke(0.5.dp, SpotifyGreen.copy(alpha = 0.4f)),
    modifier = Modifier.padding(end = 6.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
    ) {
      Icon(
        painter = painterResource(R.drawable.ic_spotify),
        contentDescription = null,
        tint = SpotifyGreen,
        modifier = Modifier.size(10.dp).padding(end = 2.dp),
      )
      Text(
        text = "SPOTIFY",
        style =
          MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
          ),
        color = SpotifyGreen,
      )
    }
  }
}

private fun addSongsToSpotifyTarget(
  coroutineScope: CoroutineScope,
  context: Context,
  database: MusicDatabase,
  viewModel: PlaylistsViewModel,
  targetId: String,
  displayTargetName: String,
  cachedSongIds: List<String>?,
  onCacheSongIds: (List<String>) -> Unit,
  onGetSong: suspend (Playlist) -> List<String>,
) {
  coroutineScope.launch {
    val dummy =
      Playlist(
        playlist = PlaylistEntity(id = "", name = ""),
        songCount = 0,
        songThumbnails = emptyList(),
      )
    val ids = cachedSongIds ?: withContext(Dispatchers.IO) { onGetSong(dummy) }
    onCacheSongIds(ids)
    val songs =
      withContext(Dispatchers.IO) {
        database.getSongsByIds(ids).ifEmpty { ids.mapNotNull { database.getSongById(it) } }
      }
    if (songs.isEmpty()) {
      Toast.makeText(context, "Tidak ada lagu yang dipilih", Toast.LENGTH_SHORT).show()
      return@launch
    }
    var successCount = 0
    for (song in songs) {
      val artist = song.artists.joinToString(", ") { it.name }.ifEmpty { null }
      if (viewModel.addSongToSpotify(targetId, song.song.title, artist).isSuccess) {
        successCount++
      }
    }
    val message =
      if (successCount > 0) context.getString(R.string.added_to_playlist, displayTargetName)
      else "Gagal menambahkan lagu ke Spotify"
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
  }
}

@Composable
private fun DuplicateTracksDialog(
  duplicates: List<String>,
  selectedPlaylist: Playlist?,
  songIds: List<String>?,
  database: MusicDatabase,
  context: Context,
  coroutineScope: CoroutineScope,
  onCloseDuplicateDialog: () -> Unit,
  onDismissParent: () -> Unit,
) {
  DefaultDialog(
    title = { Text(stringResource(R.string.duplicates)) },
    buttons = {
      TextButton(
        onClick = {
          onCloseDuplicateDialog()
          onDismissParent()
          val targetPlaylist = selectedPlaylist ?: return@TextButton
          val toRemoveSongIds = duplicates.toSet()
          coroutineScope.launch(Dispatchers.IO) {
            val maps =
              database.playlistSongMaps(targetPlaylist.id, 0).filter {
                it.songId in toRemoveSongIds
              }
            database.transaction {
              maps.forEach { map ->
                move(map.playlistId, map.position, Int.MAX_VALUE)
                delete(map.copy(position = Int.MAX_VALUE))
              }
            }
            targetPlaylist.playlist.browseId?.let { browseId ->
              maps.forEach { map ->
                map.setVideoId?.let { setVideoId ->
                  YouTube.removeFromPlaylist(browseId, map.songId, setVideoId)
                }
              }
            }
            withContext(Dispatchers.Main) {
              Toast.makeText(
                  context,
                  context.getString(
                    R.string.removed_song_from_playlist,
                    targetPlaylist.playlist.name,
                  ),
                  Toast.LENGTH_SHORT,
                )
                .show()
            }
          }
        }
      ) {
        Text(
          text = stringResource(R.string.remove_from_playlist),
          color = SonanceStageTokens.colors.error,
        )
      }

      TextButton(
        onClick = {
          onCloseDuplicateDialog()
          onDismissParent()
          val targetPlaylist = selectedPlaylist ?: return@TextButton
          val nonDuplicates = songIds.orEmpty().filter { it !in duplicates }
          coroutineScope.launch(Dispatchers.IO) {
            if (nonDuplicates.isNotEmpty()) {
              database.transaction { addSongToPlaylist(targetPlaylist, nonDuplicates) }
              targetPlaylist.playlist.browseId?.let { plist ->
                nonDuplicates.forEach { YouTube.addToPlaylist(plist, it) }
              }
            }
            withContext(Dispatchers.Main) {
              Toast.makeText(
                  context,
                  context.getString(R.string.added_to_playlist, targetPlaylist.playlist.name),
                  Toast.LENGTH_SHORT,
                )
                .show()
            }
          }
        }
      ) {
        Text(stringResource(R.string.skip_duplicates))
      }

      TextButton(
        onClick = {
          onCloseDuplicateDialog()
          onDismissParent()
          val targetPlaylist = selectedPlaylist ?: return@TextButton
          val allIds = songIds.orEmpty()
          coroutineScope.launch(Dispatchers.IO) {
            database.transaction { addSongToPlaylist(targetPlaylist, allIds) }
            targetPlaylist.playlist.browseId?.let { plist ->
              allIds.forEach { YouTube.addToPlaylist(plist, it) }
            }
            withContext(Dispatchers.Main) {
              Toast.makeText(
                  context,
                  context.getString(R.string.added_to_playlist, targetPlaylist.playlist.name),
                  Toast.LENGTH_SHORT,
                )
                .show()
            }
          }
        }
      ) {
        Text(stringResource(R.string.add_anyway))
      }

      TextButton(onClick = onCloseDuplicateDialog) {
        Text(stringResource(android.R.string.cancel))
      }
    },
    onDismiss = onCloseDuplicateDialog,
  ) {
    Text(
      text =
        if (duplicates.size == 1) stringResource(R.string.duplicates_description_single)
        else stringResource(R.string.duplicates_description_multiple, duplicates.size),
      textAlign = TextAlign.Start,
      modifier = Modifier.align(Alignment.Start),
    )
  }
}
