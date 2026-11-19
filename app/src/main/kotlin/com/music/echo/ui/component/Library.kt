package echo.music.iad1tya.ui.component

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.WatchEndpoint
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.ThumbnailCornerRadius
import echo.music.iad1tya.db.entities.Album
import echo.music.iad1tya.db.entities.Artist
import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.spotify.SpotifyMapper
import echo.music.iad1tya.spotify.models.SpotifyPlaylist
import echo.music.iad1tya.ui.menu.AlbumMenu
import echo.music.iad1tya.ui.menu.ArtistMenu
import echo.music.iad1tya.ui.menu.PlaylistMenu
import echo.music.iad1tya.ui.menu.YouTubePlaylistMenu
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.utils.libraryPlaylistRoute
import kotlinx.coroutines.CoroutineScope

@Composable
fun LibraryArtistListItem(
  navController: NavController,
  menuState: MenuState,
  coroutineScope: CoroutineScope,
  artist: Artist,
  modifier: Modifier = Modifier
) =
  ArtistListItem(
    artist = artist,
    trailingContent = {
      androidx.compose.material3.IconButton(
        onClick = {
          menuState.show {
            ArtistMenu(
              originalArtist = artist,
              coroutineScope = coroutineScope,
              onDismiss = menuState::dismiss
            )
          }
        }
      ) {
        Icon(painter = painterResource(R.drawable.more_vert), contentDescription = null)
      }
    },
    modifier = modifier.fillMaxWidth().clickable { navController.navigate("artist/${artist.id}") }
  )

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryArtistGridItem(
  navController: NavController,
  menuState: MenuState,
  coroutineScope: CoroutineScope,
  artist: Artist,
  modifier: Modifier = Modifier
) =
  ArtistGridItem(
    artist = artist,
    fillMaxWidth = true,
    modifier =
      modifier
        .fillMaxWidth()
        .combinedClickable(
          onClick = { navController.navigate("artist/${artist.id}") },
          onLongClick = {
            menuState.show {
              ArtistMenu(
                originalArtist = artist,
                coroutineScope = coroutineScope,
                onDismiss = menuState::dismiss
              )
            }
          }
        )
  )

@Composable
fun LibraryAlbumListItem(
  modifier: Modifier = Modifier,
  navController: NavController,
  menuState: MenuState,
  album: Album,
  isActive: Boolean = false,
  isPlaying: Boolean = false
) =
  AlbumListItem(
    album = album,
    isActive = isActive,
    isPlaying = isPlaying,
    trailingContent = {
      androidx.compose.material3.IconButton(
        onClick = {
          menuState.show {
            AlbumMenu(
              originalAlbum = album,
              navController = navController,
              onDismiss = menuState::dismiss
            )
          }
        }
      ) {
        Icon(painter = painterResource(R.drawable.more_vert), contentDescription = null)
      }
    },
    modifier = modifier.fillMaxWidth().clickable { navController.navigate("album/${album.id}") }
  )

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryAlbumGridItem(
  modifier: Modifier = Modifier,
  navController: NavController,
  menuState: MenuState,
  coroutineScope: CoroutineScope,
  album: Album,
  isActive: Boolean = false,
  isPlaying: Boolean = false
) =
  AlbumGridItem(
    album = album,
    isActive = isActive,
    isPlaying = isPlaying,
    coroutineScope = coroutineScope,
    fillMaxWidth = true,
    modifier =
      modifier
        .fillMaxWidth()
        .combinedClickable(
          onClick = { navController.navigate("album/${album.id}") },
          onLongClick = {
            menuState.show {
              AlbumMenu(
                originalAlbum = album,
                navController = navController,
                onDismiss = menuState::dismiss
              )
            }
          }
        )
  )

@Composable
fun LibraryPlaylistListItem(
  navController: NavController,
  menuState: MenuState,
  coroutineScope: CoroutineScope,
  playlist: Playlist,
  modifier: Modifier = Modifier
) {
  val palette = LocalSonancePalette.current
  val isOnline = playlist.playlist.browseId != null

  PlaylistListItem(
    playlist = playlist,
    badges = {
      Surface(
        shape = RoundedCornerShape(4.dp),
        color = palette.accent.copy(alpha = 0.12f),
        border = BorderStroke(0.5.dp, palette.accent.copy(alpha = 0.3f)),
        modifier = Modifier.padding(end = 6.dp)
      ) {
        Text(
          text = if (isOnline) "YT" else "LOKAL",
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold
          ),
          color = palette.accent,
          modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
        )
      }
    },
    trailingContent = {
      Box(
        modifier =
          Modifier.size(36.dp)
            .clip(CircleShape)
            .background(palette.card)
            .border(0.5.dp, palette.border, CircleShape)
            .clickable {
              menuState.show {
                if (playlist.playlist.isEditable || playlist.songCount != 0) {
                  PlaylistMenu(
                    playlist = playlist,
                    coroutineScope = coroutineScope,
                    onDismiss = menuState::dismiss
                  )
                } else {
                  playlist.playlist.browseId?.let { browseId ->
                    YouTubePlaylistMenu(
                      playlist =
                        PlaylistItem(
                          id = browseId,
                          title = playlist.playlist.name,
                          author = null,
                          songCountText = null,
                          thumbnail = playlist.thumbnails.getOrNull(0) ?: "",
                          playEndpoint =
                            WatchEndpoint(
                              playlistId = browseId,
                              params = playlist.playlist.playEndpointParams
                            ),
                          shuffleEndpoint =
                            WatchEndpoint(
                              playlistId = browseId,
                              params = playlist.playlist.shuffleEndpointParams
                            ),
                          radioEndpoint =
                            WatchEndpoint(
                              playlistId = "RDAMPL$browseId",
                              params = playlist.playlist.radioEndpointParams
                            ),
                          isEditable = false
                        ),
                      coroutineScope = coroutineScope,
                      onDismiss = menuState::dismiss
                    )
                  }
                }
              }
            },
        contentAlignment = Alignment.Center
      ) {
        Icon(
          painter = painterResource(R.drawable.more_vert),
          contentDescription = null,
          modifier = Modifier.size(18.dp),
          tint = palette.textHigh
        )
      }
    },
    modifier =
      modifier.fillMaxWidth().clickable {
        navController.navigate(
          libraryPlaylistRoute(
            localPlaylistId = playlist.id,
            browseId = playlist.playlist.browseId,
            isEditable = playlist.playlist.isEditable,
            songCount = playlist.songCount,
            remoteSongCount = playlist.playlist.remoteSongCount,
          )
        )
      }
  )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryPlaylistGridItem(
  navController: NavController,
  menuState: MenuState,
  coroutineScope: CoroutineScope,
  playlist: Playlist,
  modifier: Modifier = Modifier
) {
  val palette = LocalSonancePalette.current
  val isOnline = playlist.playlist.browseId != null

  PlaylistGridItem(
    playlist = playlist,
    badges = {
      Surface(
        shape = RoundedCornerShape(4.dp),
        color = palette.accent.copy(alpha = 0.12f),
        border = BorderStroke(0.5.dp, palette.accent.copy(alpha = 0.3f)),
        modifier = Modifier.padding(end = 4.dp)
      ) {
        Text(
          text = if (isOnline) "YT" else "LOKAL",
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold
          ),
          color = palette.accent,
          modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
        )
      }
    },
    fillMaxWidth = true,
    modifier =
      modifier
        .fillMaxWidth()
        .combinedClickable(
          onClick = {
            navController.navigate(
              libraryPlaylistRoute(
                localPlaylistId = playlist.id,
                browseId = playlist.playlist.browseId,
                isEditable = playlist.playlist.isEditable,
                songCount = playlist.songCount,
                remoteSongCount = playlist.playlist.remoteSongCount,
              )
            )
          },
          onLongClick = {
            menuState.show {
              if (playlist.playlist.isEditable || playlist.songCount != 0) {
                PlaylistMenu(
                  playlist = playlist,
                  coroutineScope = coroutineScope,
                  onDismiss = menuState::dismiss
                )
              } else {
                playlist.playlist.browseId?.let { browseId ->
                  YouTubePlaylistMenu(
                    playlist =
                      PlaylistItem(
                        id = browseId,
                        title = playlist.playlist.name,
                        author = null,
                        songCountText = null,
                        thumbnail = playlist.thumbnails.getOrNull(0) ?: "",
                        playEndpoint =
                          WatchEndpoint(
                            playlistId = browseId,
                            params = playlist.playlist.playEndpointParams
                          ),
                        shuffleEndpoint =
                          WatchEndpoint(
                            playlistId = browseId,
                            params = playlist.playlist.shuffleEndpointParams
                          ),
                        radioEndpoint =
                          WatchEndpoint(
                            playlistId = "RDAMPL$browseId",
                            params = playlist.playlist.radioEndpointParams
                          ),
                        isEditable = false
                      ),
                    coroutineScope = coroutineScope,
                    onDismiss = menuState::dismiss
                  )
                }
              }
            }
          }
        )
  )
}

sealed class UnifiedPlaylistItem {
  abstract val id: String
  abstract val name: String
  abstract val songCount: Int
  abstract val isPinned: Boolean

  data class Local(val playlist: Playlist) : UnifiedPlaylistItem() {
    override val id: String get() = playlist.id
    override val name: String get() = playlist.playlist.name
    override val songCount: Int get() = playlist.songCount
    override val isPinned: Boolean get() = playlist.playlist.isPinned
  }

  data class Spotify(val playlist: SpotifyPlaylist) : UnifiedPlaylistItem() {
    override val id: String get() = "spotify_${playlist.id}"
    override val name: String get() = playlist.name
    override val songCount: Int get() = playlist.tracks?.total ?: 0
    override val isPinned: Boolean get() = false
  }
}

@Composable
fun LibrarySpotifyPlaylistListItem(
  navController: NavController,
  playlist: SpotifyPlaylist,
  modifier: Modifier = Modifier
) {
  val palette = LocalSonancePalette.current
  val coverUrl = remember(playlist) { SpotifyMapper.getPlaylistThumbnail(playlist) }
  val songCount = playlist.tracks?.total ?: 0
  val countText = "$songCount lagu"

  ListItem(
    title = playlist.name,
    subtitle = countText,
    badges = {
      Surface(
        shape = RoundedCornerShape(4.dp),
        color = Color(0xFF1DB954).copy(alpha = 0.15f),
        border = BorderStroke(0.5.dp, Color(0xFF1DB954).copy(alpha = 0.4f)),
        modifier = Modifier.padding(end = 6.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
        ) {
          Icon(
            painter = painterResource(R.drawable.ic_spotify),
            contentDescription = null,
            tint = Color(0xFF1DB954),
            modifier = Modifier.size(10.dp).padding(end = 2.dp)
          )
          Text(
            text = "SPOTIFY",
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = FontFamily.Monospace,
              fontSize = 8.sp,
              fontWeight = FontWeight.Bold
            ),
            color = Color(0xFF1DB954)
          )
        }
      }
    },
    thumbnailContent = {
      if (coverUrl != null) {
        AsyncImage(
          model = coverUrl,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .size(54.dp)
            .clip(RoundedCornerShape(ThumbnailCornerRadius))
            .background(palette.card),
        )
      } else {
        Box(
          modifier = Modifier
            .size(54.dp)
            .clip(RoundedCornerShape(ThumbnailCornerRadius))
            .background(palette.card),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            painter = painterResource(R.drawable.ic_spotify),
            contentDescription = null,
            tint = Color(0xFF1DB954),
            modifier = Modifier.size(24.dp)
          )
        }
      }
    },
    modifier = modifier
      .fillMaxWidth()
      .clickable {
        val titleEnc = Uri.encode(playlist.name)
        val coverEnc = Uri.encode(coverUrl.orEmpty())
        navController.navigate("spotify_playlist/${playlist.id}?title=$titleEnc&cover=$coverEnc")
      }
  )
}

@Composable
fun LibrarySpotifyPlaylistGridItem(
  navController: NavController,
  playlist: SpotifyPlaylist,
  modifier: Modifier = Modifier
) {
  val palette = LocalSonancePalette.current
  val coverUrl = remember(playlist) { SpotifyMapper.getPlaylistThumbnail(playlist) }
  val songCount = playlist.tracks?.total ?: 0
  val countText = "$songCount lagu"

  GridItem(
    title = {
      Text(
        text = playlist.name,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.basicMarquee().fillMaxWidth()
      )
    },
    subtitle = {
      Text(
        text = countText,
        style = MaterialTheme.typography.bodyMedium,
        color = palette.textMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    },
    badges = {
      Surface(
        shape = RoundedCornerShape(4.dp),
        color = Color(0xFF1DB954).copy(alpha = 0.15f),
        border = BorderStroke(0.5.dp, Color(0xFF1DB954).copy(alpha = 0.4f)),
        modifier = Modifier.padding(end = 4.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
        ) {
          Icon(
            painter = painterResource(R.drawable.ic_spotify),
            contentDescription = null,
            tint = Color(0xFF1DB954),
            modifier = Modifier.size(10.dp).padding(end = 2.dp)
          )
          Text(
            text = "SPOTIFY",
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = FontFamily.Monospace,
              fontSize = 8.sp,
              fontWeight = FontWeight.Bold
            ),
            color = Color(0xFF1DB954)
          )
        }
      }
    },
    thumbnailContent = {
      if (coverUrl != null) {
        AsyncImage(
          model = coverUrl,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(ThumbnailCornerRadius))
            .background(palette.card),
        )
      } else {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(ThumbnailCornerRadius))
            .background(palette.card),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            painter = painterResource(R.drawable.ic_spotify),
            contentDescription = null,
            tint = Color(0xFF1DB954),
            modifier = Modifier.size(36.dp)
          )
        }
      }
    },
    fillMaxWidth = true,
    modifier = modifier
      .fillMaxWidth()
      .clickable {
        val titleEnc = Uri.encode(playlist.name)
        val coverEnc = Uri.encode(coverUrl.orEmpty())
        navController.navigate("spotify_playlist/${playlist.id}?title=$titleEnc&cover=$coverEnc")
      }
  )
}

