package vex.sonance.app.ui.screens.search

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import vex.sonance.app.R
import vex.sonance.app.db.entities.SearchHistory
import vex.sonance.app.spotify.SpotifyCuratedPlaylist
import vex.sonance.app.spotify.SpotifyCuratedShelf
import vex.sonance.app.ui.screens.home.spotifyPlaylistRoute
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.ui.utils.resize
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.pages.ChartsPage
import vex.sonance.innertube.pages.ExplorePage
import vex.sonance.innertube.pages.MoodAndGenres

data class SonanceGenreItem(
  val title: String,
  val subtitle: String,
  val query: String,
  val keywords: List<String>,
  val instrument: AcousticInstrument,
  val palette: SonanceDiscoveryPalette,
)

internal val SONANCE_GENRES =
  listOf(
    SonanceGenreItem(
      title = "Jazz",
      subtitle = "Klasik & ritme santai",
      query = "Jazz",
      keywords = listOf("jazz"),
      instrument = AcousticInstrument.SAXOPHONE,
      palette = DiscoveryPalettes.Jazz,
    ),
    SonanceGenreItem(
      title = "Rock",
      subtitle = "Gitar distorsi & energi",
      query = "Rock",
      keywords = listOf("rock"),
      instrument = AcousticInstrument.ELECTRIC_GUITAR,
      palette = DiscoveryPalettes.Rock,
    ),
    SonanceGenreItem(
      title = "Pop",
      subtitle = "Melodi hits populer",
      query = "Pop",
      keywords = listOf("pop"),
      instrument = AcousticInstrument.VINTAGE_MIC,
      palette = DiscoveryPalettes.Pop,
    ),
    SonanceGenreItem(
      title = "Indie & Akustik",
      subtitle = "Petikan hangat & lirik intim",
      query = "Indie Akustik",
      keywords = listOf("indie", "akustik", "acoustic", "folk", "alternatif", "alternative"),
      instrument = AcousticInstrument.ACOUSTIC_GUITAR,
      palette = DiscoveryPalettes.IndieAcoustic,
    ),
    SonanceGenreItem(
      title = "Elektronik",
      subtitle = "Synth & beat modern",
      query = "Electronic Music",
      keywords = listOf("elektronik", "electronic", "dance", "edm"),
      instrument = AcousticInstrument.TURNTABLE_SYNTH,
      palette = DiscoveryPalettes.Electronic,
    ),
    SonanceGenreItem(
      title = "R&B & Soul",
      subtitle = "Vokal halus & irama groove",
      query = "R&B Soul",
      keywords = listOf("r&b", "soul"),
      instrument = AcousticInstrument.FLOWING_PIANO,
      palette = DiscoveryPalettes.RnBSoul,
    ),
  )

data class SonanceMoodItem(
  val title: String,
  val query: String,
  val keywords: List<String>,
  val instrument: AcousticInstrument,
  val palette: SonanceDiscoveryPalette,
)

internal val SONANCE_MOODS =
  listOf(
    SonanceMoodItem(
      title = "Santai",
      query = "Chill Relaxing Music",
      keywords = listOf("santai", "chill", "relax"),
      instrument = AcousticInstrument.VINYL_SPIN,
      palette = DiscoveryPalettes.Relax,
    ),
    SonanceMoodItem(
      title = "Fokus Kerja",
      query = "Focus Concentration Music",
      keywords = listOf("fokus", "focus", "belajar", "study"),
      instrument = AcousticInstrument.HARMONIC_RIPPLE,
      palette = DiscoveryPalettes.Focus,
    ),
    SonanceMoodItem(
      title = "Olahraga",
      query = "Workout Music",
      keywords = listOf("olahraga", "workout", "fitness", "latihan", "energi", "energy"),
      instrument = AcousticInstrument.RHYTHM_PULSE,
      palette = DiscoveryPalettes.Workout,
    ),
    SonanceMoodItem(
      title = "Tidur",
      query = "Sleep Deep Relax ASMR Playlist",
      keywords = listOf("tidur", "sleep"),
      instrument = AcousticInstrument.CRESCENT_LULLABY,
      palette = DiscoveryPalettes.Sleep,
    ),
    SonanceMoodItem(
      title = "Perjalanan",
      query = "Road Trip Drive Music",
      keywords = listOf("perjalanan", "commute", "drive", "travel"),
      instrument = AcousticInstrument.GLOBAL_ORBIT,
      palette = DiscoveryPalettes.ChartGlobal,
    ),
    SonanceMoodItem(
      title = "Nostalgia",
      query = "All Out 90s 2000s Hits",
      keywords = listOf("nostalgia", "2000", "90s", "klasik"),
      instrument = AcousticInstrument.FLOWING_PIANO,
      palette = DiscoveryPalettes.Jazz,
    ),
  )

internal val QUICK_SEARCH_IDEAS =
  listOf(
    "Indie Indonesia",
    "Lofi Fokus",
    "Akustik Malam",
    "Pop Hits Terkini",
    "Jazz Santai",
    "ASMR Tidur",
    "Musik Lari",
  )

private data class DiscoveryShortcut(
  val label: String,
  val iconRes: Int,
  val route: String,
)

private val DISCOVERY_SHORTCUTS =
  listOf(
    DiscoveryShortcut("Tangga Lagu", R.drawable.trending_up, "charts_screen"),
    DiscoveryShortcut("Rilis Baru", R.drawable.album, "new_release"),
    DiscoveryShortcut("Mood & Genre", R.drawable.discover_tune, "mood_and_genres"),
  )

@Composable
fun SonanceDiscoveryContent(
  searchHistory: List<SearchHistory>,
  moodAndGenresList: List<MoodAndGenres>?,
  onSearch: (String) -> Unit,
  onNavigateToCategory: (String, List<String>, String) -> Unit,
  onClearSearchHistory: () -> Unit,
  contentPadding: PaddingValues,
  modifier: Modifier = Modifier,
  listState: LazyListState = rememberLazyListState(),
  chartsPage: ChartsPage? = null,
  explorePage: ExplorePage? = null,
  spotifyShelves: List<SpotifyCuratedShelf> = emptyList(),
  activeSongId: String? = null,
  isPlaying: Boolean = false,
  onNavigateRoute: ((String) -> Unit)? = null,
  onPlaySong: ((SongItem) -> Unit)? = null,
) {
  val trendingSongs =
    remember(chartsPage) {
      chartsPage
        ?.sections
        ?.filter { it.title != "Top music videos" }
        ?.flatMap { it.items }
        ?.filterIsInstance<SongItem>()
        ?.distinctBy { it.id }
        ?.take(12)
        .orEmpty()
    }
  val topMusicVideos =
    remember(chartsPage) {
      chartsPage
        ?.sections
        ?.find { it.title == "Top music videos" }
        ?.items
        ?.filterIsInstance<SongItem>()
        ?.distinctBy { it.id }
        ?.take(10)
        .orEmpty()
    }
  val newReleases = remember(explorePage) { explorePage?.newReleaseAlbums.orEmpty() }
  val liveMoodsAndGenres =
    remember(moodAndGenresList, explorePage) {
      moodAndGenresList?.flatMap { it.items }.orEmpty().ifEmpty { explorePage?.moodAndGenres.orEmpty() }
    }
  val featuredEditorialPlaylists =
    remember(spotifyShelves) { spotifyShelves.flatMap { it.playlists }.distinctBy { it.id } }

  LazyColumn(
    modifier = modifier,
    state = listState,
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(20.dp),
  ) {
    if (onNavigateRoute != null) {
      item(key = "discovery_shortcuts_row", contentType = "shortcuts_strip") {
        DiscoveryShortcutsStrip(
          shortcuts = DISCOVERY_SHORTCUTS,
          onShortcutClick = { route -> onNavigateRoute(route) },
        )
      }
    }

    if (searchHistory.isNotEmpty()) {
      item(key = "search_history_section", contentType = "history_strip") {
        SonanceSearchHistorySection(
          searchHistory = searchHistory,
          onItemClick = onSearch,
          onClearClick = onClearSearchHistory,
        )
      }
    }

    if (trendingSongs.isNotEmpty() && onPlaySong != null) {
      item(key = "trending_tracks_grid", contentType = "trending_grid") {
        DiscoveryTrendingTracksSection(
          songs = trendingSongs,
          activeSongId = activeSongId,
          isPlaying = isPlaying,
          onSongClick = onPlaySong,
          onHeaderClick = onNavigateRoute?.let { nav -> { nav("charts_screen") } },
        )
      }
    }

    item(key = "genres_section", contentType = "genres_grid") {
      SonanceGenresSection(
        genres = SONANCE_GENRES,
        onGenreClick = { genre ->
          onNavigateToCategory(genre.title, genre.keywords, genre.query)
        },
      )
    }

    if (featuredEditorialPlaylists.isNotEmpty() && onNavigateRoute != null) {
      item(key = "editorial_playlists_row", contentType = "editorial_strip") {
        DiscoveryEditorialPlaylistsSection(
          playlists = featuredEditorialPlaylists,
          onPlaylistClick = { playlist -> onNavigateRoute(spotifyPlaylistRoute(playlist)) },
        )
      }
    }

    if (newReleases.isNotEmpty() && onNavigateRoute != null) {
      item(key = "new_releases_row", contentType = "new_releases_strip") {
        DiscoveryNewReleasesSection(
          albums = newReleases,
          onAlbumClick = { album -> onNavigateRoute("album/${album.id}") },
          onSeeAllClick = { onNavigateRoute("new_release") },
        )
      }
    }

    if (topMusicVideos.isNotEmpty() && onPlaySong != null) {
      item(key = "top_videos_row", contentType = "videos_strip") {
        DiscoveryTopVideosSection(
          videos = topMusicVideos,
          activeSongId = activeSongId,
          isPlaying = isPlaying,
          onVideoClick = onPlaySong,
          onSeeAllClick = onNavigateRoute?.let { nav -> { nav("charts_screen") } },
        )
      }
    }

    item(key = "moods_section", contentType = "moods_strip") {
      SonanceMoodsSection(
        moods = SONANCE_MOODS,
        onMoodClick = { mood ->
          onNavigateToCategory(mood.title, mood.keywords, mood.query)
        },
      )
    }

    if (liveMoodsAndGenres.isNotEmpty() && onNavigateRoute != null) {
      item(key = "live_categories_grid", contentType = "categories_grid") {
        DiscoveryLiveCategoriesSection(
          items = liveMoodsAndGenres,
          onItemClick = { item ->
            val paramsQuery = item.endpoint.params?.let { "?params=$it" }.orEmpty()
            onNavigateRoute("youtube_browse/${item.endpoint.browseId}$paramsQuery")
          },
          onSeeAllClick = { onNavigateRoute("mood_and_genres") },
        )
      }
    }
  }
}

@Composable
fun SonanceSearchHistorySection(
  searchHistory: List<SearchHistory>,
  onItemClick: (String) -> Unit,
  onClearClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "Pencarian Terkini (${searchHistory.size})",
        style = SonanceStageTokens.type.sectionTitle,
        color = colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
          Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
      )

      Surface(
        onClick = onClearClick,
        shape = SonanceStageTokens.shapes.tag,
        color = colors.sleeve,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.defaultMinSize(minHeight = 32.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
        ) {
          Text(
            text = "Bersihkan",
            style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.SemiBold),
            color = colors.accent,
            softWrap = false,
            maxLines = 1,
          )
        }
      }
    }

    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      contentPadding = PaddingValues(horizontal = 2.dp),
    ) {
      items(
        items = searchHistory.take(10),
        key = { it.query },
        contentType = { "history_chip" },
      ) { item ->
        HistoryStageChip(
          query = item.query,
          onClick = { onItemClick(item.query) },
        )
      }
    }
  }
}

@Composable
private fun HistoryStageChip(
  query: String,
  onClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val interactionSource = remember(query) { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.94f
          isHovered -> 1.03f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "historyChipScale",
    )
  val bg by
    animateColorAsState(
      targetValue = if (isHovered) colors.elevated else colors.sleeve,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "historyChipBg",
    )

  Row(
    modifier =
      Modifier
        .height(38.dp)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(
          if (isFocused) {
            Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.control).padding(2.dp)
          } else {
            Modifier
          }
        )
        .clip(SonanceStageTokens.shapes.control)
        .background(bg, SonanceStageTokens.shapes.control)
        .border(1.dp, if (isHovered) colors.borderStrong else colors.border, SonanceStageTokens.shapes.control)
        .hoverable(interactionSource = interactionSource)
        .focusable(interactionSource = interactionSource)
        .onPreviewKeyEvent { keyEvent ->
          if (
            keyEvent.type == KeyEventType.KeyUp &&
              (keyEvent.key == Key.Enter || keyEvent.key == Key.Spacebar)
          ) {
            onClick()
            true
          } else {
            false
          }
        }
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          role = Role.Button,
          onClick = onClick,
        )
        .padding(horizontal = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Icon(
      painter = painterResource(R.drawable.music_history),
      contentDescription = null,
      tint = colors.accent,
      modifier = Modifier.size(14.dp),
    )
    Text(
      text = query,
      style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.SemiBold),
      color = colors.inkPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
fun SonanceGenresSection(
  genres: List<SonanceGenreItem>,
  onGenreClick: (SonanceGenreItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(modifier = Modifier.padding(horizontal = 2.dp)) {
      Text(
        text = "Jelajahi Genre",
        style = SonanceStageTokens.type.sectionTitle,
        color = colors.inkPrimary,
      )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
      val columnCount =
        when {
          maxWidth < 330.dp -> 1
          maxWidth >= 600.dp -> 3
          else -> 2
        }

      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        genres.chunked(columnCount).forEach { rowGenres ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            rowGenres.forEachIndexed { colIndex, genre ->
              DiscoveryArtCard(
                title = genre.title,
                subtitle = genre.subtitle,
                badgeText = null,
                instrument = genre.instrument,
                cardPalette = genre.palette,
                height = 102.dp,
                shape =
                  if (colIndex % 2 == 0) SonanceStageTokens.shapes.sleeve
                  else SonanceStageTokens.shapes.sleeveMirror,
                onClick = { onGenreClick(genre) },
                modifier = Modifier.weight(1f),
              )
            }
            repeat(columnCount - rowGenres.size) {
              Spacer(modifier = Modifier.weight(1f))
            }
          }
        }
      }
    }
  }
}

@Composable
fun SonanceMoodsSection(
  moods: List<SonanceMoodItem>,
  onMoodClick: (SonanceMoodItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Column(modifier = Modifier.padding(horizontal = 2.dp)) {
      Text(
        text = "Pilihan Suasana",
        style = SonanceStageTokens.type.sectionTitle,
        color = colors.inkPrimary,
      )
    }

    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      contentPadding = PaddingValues(horizontal = 2.dp),
    ) {
      items(
        items = moods,
        key = { it.title },
        contentType = { "mood_card" },
      ) { mood ->
        DiscoveryArtCard(
          title = mood.title,
          subtitle = null,
          badgeText = null,
          instrument = mood.instrument,
          cardPalette = mood.palette,
          height = 84.dp,
          shape = SonanceStageTokens.shapes.control,
          contentPadding = 12.dp,
          titleFontSizeSp = 14,
          onClick = { onMoodClick(mood) },
          modifier = Modifier.width(142.dp),
        )
      }
    }
  }
}

@Composable
private fun DiscoveryArtCard(
  title: String,
  subtitle: String?,
  badgeText: String?,
  instrument: AcousticInstrument,
  cardPalette: SonanceDiscoveryPalette,
  height: Dp,
  shape: Shape,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  tiltDeg: Float = 0f,
  contentPadding: Dp = 14.dp,
  titleFontSizeSp: Int = 15,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val interactionSource = remember(title) { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.96f
          isHovered -> 1.02f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "discoveryCardScale",
    )
  val liftY by
    animateDpAsState(
      targetValue =
        when {
          isPressed -> 1.5.dp
          isHovered -> (-2).dp
          else -> 0.dp
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "discoveryCardLift",
    )
  val density = LocalDensity.current
  val liftPx = with(density) { liftY.toPx() }

  Box(
    modifier =
      modifier
        .height(height)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
          translationY = liftPx
          if (!reducedMotion && tiltDeg != 0f) {
            rotationZ = tiltDeg
          }
        }
        .then(
          if (isFocused) {
            Modifier.border(2.dp, colors.accent, shape).padding(2.dp)
          } else {
            Modifier
          }
        )
        .clip(shape)
        .background(
          Brush.linearGradient(colors = listOf(cardPalette.startColor, cardPalette.endColor))
        )
        .border(
          width = if (isHovered) 1.5.dp else 1.dp,
          color = cardPalette.lineTint.copy(alpha = if (isHovered) 0.56f else 0.28f),
          shape = shape,
        )
        .hoverable(interactionSource = interactionSource)
        .focusable(interactionSource = interactionSource)
        .onPreviewKeyEvent { keyEvent ->
          if (
            keyEvent.type == KeyEventType.KeyUp &&
              (keyEvent.key == Key.Enter || keyEvent.key == Key.Spacebar)
          ) {
            onClick()
            true
          } else {
            false
          }
        }
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          role = Role.Button,
          onClick = onClick,
        )
  ) {
    SonanceInstrumentVectorArt(
      instrument = instrument,
      lineTint = cardPalette.lineTint,
      modifier = Modifier.fillMaxSize(),
    )

    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors = listOf(Color.Transparent, Color(0x36000000), Color(0xC2000000))
            )
          )
    )

    Column(
      modifier = Modifier.fillMaxSize().padding(contentPadding),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      if (!badgeText.isNullOrBlank()) {
        Surface(
          shape = SonanceStageTokens.shapes.tag,
          color = cardPalette.lineTint.copy(alpha = 0.22f),
          border = BorderStroke(0.8.dp, cardPalette.lineTint.copy(alpha = 0.45f)),
        ) {
          Text(
            text = badgeText,
            style = SonanceStageTokens.type.microTag,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
          )
        }
      } else {
        Spacer(Modifier.height(1.dp))
      }

      Column {
        Text(
          text = title,
          style =
            SonanceStageTokens.type.sectionTitle.copy(
              fontWeight = FontWeight.Bold,
              fontSize = titleFontSizeSp.sp,
            ),
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = subtitle,
            style = SonanceStageTokens.type.caption,
            color = Color.White.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun DiscoveryShortcutsStrip(
  shortcuts: List<DiscoveryShortcut>,
  onShortcutClick: (String) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  LazyRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    contentPadding = PaddingValues(horizontal = 2.dp),
  ) {
    items(items = shortcuts, key = { it.route }) { shortcut ->
      Surface(
        onClick = { onShortcutClick(shortcut.route) },
        shape = SonanceStageTokens.shapes.control,
        color = colors.sleeve,
        border = BorderStroke(1.dp, colors.border),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            painter = painterResource(shortcut.iconRes),
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(15.dp),
          )
          Text(
            text = shortcut.label,
            style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.SemiBold),
            color = colors.inkPrimary,
            maxLines = 1,
            softWrap = false,
          )
        }
      }
    }
  }
}

@Composable
internal fun DiscoverySearchIdeasSection(
  ideas: List<String>,
  onIdeaClick: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      text = "Coba Cari",
      style = SonanceStageTokens.type.sectionTitle,
      color = colors.inkPrimary,
      modifier = Modifier.padding(horizontal = 2.dp),
    )
    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      contentPadding = PaddingValues(horizontal = 2.dp),
    ) {
      items(items = ideas, key = { "idea_$it" }) { idea ->
        Surface(
          onClick = { onIdeaClick(idea) },
          shape = CircleShape,
          color = colors.elevated,
          border = BorderStroke(1.dp, colors.border),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              painter = painterResource(R.drawable.search),
              contentDescription = null,
              tint = colors.inkSecondary,
              modifier = Modifier.size(13.dp),
            )
            Text(
              text = idea,
              style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.Medium),
              color = colors.inkPrimary,
              maxLines = 1,
              softWrap = false,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DiscoverySectionHeaderRow(
  title: String,
  onSeeAllClick: (() -> Unit)? = null,
) {
  val colors = SonanceStageTokens.colors
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = title,
      style = SonanceStageTokens.type.sectionTitle,
      color = colors.inkPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    if (onSeeAllClick != null) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier =
          Modifier
            .clip(SonanceStageTokens.shapes.tag)
            .clickable(role = Role.Button, onClick = onSeeAllClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
      ) {
        Text(
          text = "Semua",
          style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.SemiBold),
          color = colors.accent,
        )
        Icon(
          painter = painterResource(R.drawable.arrow_forward),
          contentDescription = null,
          tint = colors.accent,
          modifier = Modifier.size(13.dp),
        )
      }
    }
  }
}

@Composable
private fun DiscoveryTrendingTracksSection(
  songs: List<SongItem>,
  activeSongId: String?,
  isPlaying: Boolean,
  onSongClick: (SongItem) -> Unit,
  onHeaderClick: (() -> Unit)?,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val gridRows = if (songs.size <= 2) songs.size else 2

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    DiscoverySectionHeaderRow(title = "Lagi Populer", onSeeAllClick = onHeaderClick)

    LazyHorizontalGrid(
      rows = GridCells.Fixed(gridRows),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      contentPadding = PaddingValues(horizontal = 2.dp),
      modifier = Modifier.fillMaxWidth().height((56.dp * gridRows) + (8.dp * (gridRows - 1))),
    ) {
      gridItems(
        items = songs.mapIndexed { index, song -> index + 1 to song },
        key = { (_, s) -> "disc_trend_${s.id}" },
      ) { (rank, song) ->
        val isActive = song.id == activeSongId
        Surface(
          onClick = { onSongClick(song) },
          shape = SonanceStageTokens.shapes.control,
          color = if (isActive) colors.elevated else colors.sleeve,
          border = BorderStroke(1.dp, if (isActive) colors.accent else colors.border),
          modifier = Modifier.width(248.dp).height(56.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "#$rank",
              style = SonanceStageTokens.type.numericTabular,
              color = if (rank <= 3) colors.accent else colors.inkSecondary,
            )
            AsyncImage(
              model =
                ImageRequest.Builder(LocalContext.current)
                  .data(song.thumbnail.resize(160, 160))
                  .crossfade(!reducedMotion)
                  .build(),
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier =
                Modifier
                  .size(40.dp)
                  .clip(SonanceStageTokens.shapes.tag)
                  .background(colors.tray),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
              Text(
                text = song.title,
                style = SonanceStageTokens.type.labelStrong,
                color = if (isActive) colors.accent else colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = song.artists.joinToString(", ") { it.name },
                style = SonanceStageTokens.type.caption,
                color = colors.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Icon(
              painter =
                painterResource(
                  if (isActive && isPlaying) R.drawable.pause else R.drawable.play
                ),
              contentDescription = null,
              tint = if (isActive) colors.accent else colors.inkMuted,
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DiscoveryEditorialPlaylistsSection(
  playlists: List<SpotifyCuratedPlaylist>,
  onPlaylistClick: (SpotifyCuratedPlaylist) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    DiscoverySectionHeaderRow(title = "Playlist Pilihan")

    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      contentPadding = PaddingValues(horizontal = 2.dp),
    ) {
      items(items = playlists, key = { "disc_sp_${it.id}" }) { playlist ->
        Box(
          modifier =
            Modifier
              .width(138.dp)
              .aspectRatio(0.82f)
              .clip(SonanceStageTokens.shapes.sleeve)
              .background(colors.tray)
              .border(1.dp, colors.border, SonanceStageTokens.shapes.sleeve)
              .clickable(role = Role.Button) { onPlaylistClick(playlist) }
        ) {
          AsyncImage(
            model =
              ImageRequest.Builder(LocalContext.current)
                .data(playlist.coverUrl)
                .crossfade(!reducedMotion)
                .build(),
            contentDescription = playlist.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.42f to Color.Transparent,
                    0.75f to Color(0x98080A0E),
                    1.0f to Color(0xE0080A0E),
                  )
                )
          )
          Column(
            modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
          ) {
            Text(
              text = playlist.title,
              style = SonanceStageTokens.type.labelStrong.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = playlist.subtitle,
              style = SonanceStageTokens.type.caption,
              color = Color.White.copy(alpha = 0.78f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DiscoveryNewReleasesSection(
  albums: List<AlbumItem>,
  onAlbumClick: (AlbumItem) -> Unit,
  onSeeAllClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    DiscoverySectionHeaderRow(title = "Rilis Terbaru", onSeeAllClick = onSeeAllClick)

    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      contentPadding = PaddingValues(horizontal = 2.dp),
    ) {
      items(items = albums.distinctBy { it.id }.take(15), key = { "disc_rel_${it.id}" }) { album ->
        Box(
          modifier =
            Modifier
              .width(134.dp)
              .aspectRatio(1f)
              .clip(SonanceStageTokens.shapes.sleeve)
              .background(colors.tray)
              .border(1.dp, colors.border, SonanceStageTokens.shapes.sleeve)
              .clickable(role = Role.Button) { onAlbumClick(album) }
        ) {
          AsyncImage(
            model =
              ImageRequest.Builder(LocalContext.current)
                .data(album.thumbnail.resize(544, 544))
                .crossfade(!reducedMotion)
                .build(),
            contentDescription = album.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.40f to Color.Transparent,
                    0.75f to Color(0x88080A0E),
                    1.0f to Color(0xDF080A0E),
                  )
                )
          )
          Column(
            modifier = Modifier.align(Alignment.BottomStart).padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
          ) {
            Text(
              text = album.title,
              style = SonanceStageTokens.type.labelStrong.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            val artists = album.artists?.joinToString(", ") { it.name }.orEmpty()
            if (artists.isNotBlank()) {
              Text(
                text = artists,
                style = SonanceStageTokens.type.caption,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DiscoveryTopVideosSection(
  videos: List<SongItem>,
  activeSongId: String?,
  isPlaying: Boolean,
  onVideoClick: (SongItem) -> Unit,
  onSeeAllClick: (() -> Unit)?,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    DiscoverySectionHeaderRow(title = "Video Musik Populer", onSeeAllClick = onSeeAllClick)

    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      contentPadding = PaddingValues(horizontal = 2.dp),
    ) {
      items(items = videos, key = { "disc_vid_${it.id}" }) { video ->
        val isActive = video.id == activeSongId
        Column(
          modifier =
            Modifier
              .width(196.dp)
              .clip(SonanceStageTokens.shapes.sleeve)
              .background(if (isActive) colors.elevated else colors.sleeve)
              .border(
                1.dp,
                if (isActive) colors.accent else colors.border,
                SonanceStageTokens.shapes.sleeve,
              )
              .clickable(role = Role.Button) { onVideoClick(video) }
        ) {
          Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(colors.tray)
          ) {
            AsyncImage(
              model =
                ImageRequest.Builder(LocalContext.current)
                  .data(video.thumbnail.resize(640, 360))
                  .crossfade(!reducedMotion)
                  .build(),
              contentDescription = video.title,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier
                  .align(Alignment.BottomEnd)
                  .padding(6.dp)
                  .size(26.dp)
                  .clip(CircleShape)
                  .background(if (isActive) colors.accent else Color(0x96000000)),
            ) {
              Icon(
                painter =
                  painterResource(if (isActive && isPlaying) R.drawable.pause else R.drawable.play),
                contentDescription = null,
                tint = if (isActive) colors.onAccent else Color.White,
                modifier = Modifier.size(13.dp),
              )
            }
          }
          Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
          ) {
            Text(
              text = video.title,
              style = SonanceStageTokens.type.labelStrong,
              color = if (isActive) colors.accent else colors.inkPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = video.artists.joinToString(", ") { it.name },
              style = SonanceStageTokens.type.caption,
              color = colors.inkSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DiscoveryLiveCategoriesSection(
  items: List<MoodAndGenres.Item>,
  onItemClick: (MoodAndGenres.Item) -> Unit,
  onSeeAllClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val gridRows = 2
  val tileHeight = 68.dp
  val rowGap = 10.dp
  val uniqueItems =
    remember(items) {
      items.distinctBy { "${it.title}_${it.endpoint.browseId}_${it.endpoint.params}" }.take(14)
    }

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    DiscoverySectionHeaderRow(title = "Kategori & Suasana", onSeeAllClick = onSeeAllClick)

    LazyHorizontalGrid(
      rows = GridCells.Fixed(gridRows),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalArrangement = Arrangement.spacedBy(rowGap),
      contentPadding = PaddingValues(horizontal = 2.dp),
      modifier = Modifier.fillMaxWidth().height((tileHeight * gridRows) + rowGap),
    ) {
      gridItems(
        items = uniqueItems,
        key = { "disc_cat_${it.title}_${it.endpoint.params.orEmpty()}" },
      ) { item ->
        val rawTint = Color(item.stripeColor)
        val accentTint = if (rawTint.alpha > 0.05f) rawTint else colors.accent
        val cardShape = SonanceStageTokens.shapes.sleeve
        Box(
          modifier =
            Modifier
              .width(164.dp)
              .height(tileHeight)
              .clip(cardShape)
              .background(
                Brush.linearGradient(
                  colors =
                    listOf(
                      accentTint.copy(alpha = 0.24f),
                      colors.elevated,
                      colors.sleeve,
                    )
                )
              )
              .border(1.dp, colors.border.copy(alpha = 0.72f), cardShape)
              .clickable(role = Role.Button) { onItemClick(item) }
        ) {
          Box(
            modifier =
              Modifier
                .align(Alignment.TopEnd)
                .offset(x = 12.dp, y = (-12).dp)
                .size(54.dp)
                .clip(CircleShape)
                .background(accentTint.copy(alpha = 0.16f))
          )

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .width(4.dp)
                  .height(30.dp)
                  .clip(CircleShape)
                  .background(accentTint)
            )
            Text(
              text = item.title,
              style = SonanceStageTokens.type.labelStrong.copy(fontSize = 13.5.sp),
              color = colors.inkPrimary,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Icon(
              painter = painterResource(R.drawable.arrow_forward),
              contentDescription = null,
              tint = colors.inkSecondary,
              modifier = Modifier.size(14.dp),
            )
          }
        }
      }
    }
  }
}
