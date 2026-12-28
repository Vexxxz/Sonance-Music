package vex.sonance.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CoroutineScope
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.SonanceWrappedBannerDismissedKey
import vex.sonance.app.ui.screens.OptionStats
import vex.sonance.app.constants.StatPeriod
import vex.sonance.app.db.entities.Album
import vex.sonance.app.db.entities.Artist
import vex.sonance.app.db.entities.Song
import vex.sonance.app.db.entities.SongWithStats
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.playback.queues.ListQueue
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.ui.component.ChoiceChipsRow
import vex.sonance.app.ui.component.HideOnScrollFAB
import vex.sonance.app.ui.component.LocalAlbumsGrid
import vex.sonance.app.ui.component.LocalArtistsGrid
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.LocalSongsGrid
import vex.sonance.app.ui.component.MenuState
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageTopHeader
import vex.sonance.app.ui.menu.AlbumMenu
import vex.sonance.app.ui.menu.ArtistMenu
import vex.sonance.app.ui.menu.SongMenu
import vex.sonance.app.ui.screens.wrapped.WrappedBannerCard
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.utils.joinByBullet
import vex.sonance.app.utils.makeTimeString
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.StatsViewModel
import vex.sonance.innertube.models.WatchEndpoint

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun StatsScreen(
  navController: NavController,
  viewModel: StatsViewModel = hiltViewModel(),
) {
  val colors = SonanceStageTokens.colors
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val context = LocalContext.current
  val (isWrappedDismissed, onDismissWrapped) =
    rememberPreference(SonanceWrappedBannerDismissedKey, defaultValue = false)

  val indexChips by viewModel.indexChips.collectAsState()
  val mostPlayedSongs by viewModel.mostPlayedSongs.collectAsState()
  val mostPlayedSongsStats by viewModel.mostPlayedSongsStats.collectAsState()
  val mostPlayedArtists by viewModel.mostPlayedArtists.collectAsState()
  val mostPlayedAlbums by viewModel.mostPlayedAlbums.collectAsState()
  val firstEvent by viewModel.firstEvent.collectAsState()
  val selectedOption by viewModel.selectedOption.collectAsState()

  val totalPlayTime by viewModel.totalPlayTime.collectAsState()
  val allTimePlayTime by viewModel.allTimePlayTime.collectAsState()
  val uniqueSongsCount by viewModel.uniqueSongsCount.collectAsState()
  val uniqueArtistsCount by viewModel.uniqueArtistsCount.collectAsState()
  val uniqueAlbumsCount by viewModel.uniqueAlbumsCount.collectAsState()

  var showHistorySheet by remember { mutableStateOf(false) }
  val coroutineScope = rememberCoroutineScope()
  val lazyListState = rememberLazyListState()

  val currentDate = remember { LocalDateTime.now() }
  val firstEventTimestamp = firstEvent?.event?.timestamp

  val weeklyDates =
    remember(currentDate, firstEventTimestamp) {
      buildWeeklyDateLabels(currentDate, firstEventTimestamp)
    }
  val monthlyDates =
    remember(currentDate, firstEventTimestamp) {
      buildMonthlyDateLabels(currentDate, firstEventTimestamp)
    }
  val yearlyDates =
    remember(currentDate, firstEventTimestamp) {
      buildYearlyDateLabels(currentDate, firstEventTimestamp)
    }

  val topPad =
    WindowInsets.systemBars.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
  val bottomPad =
    LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()

  Scaffold(
    containerColor = colors.canvas,
    topBar = {
      StageTopHeader(
        kicker = "STATISTIK",
        title = stringResource(R.string.stats),
        onBack = { navController.navigateUp() },
        actions = {
          StageKeyButton(
            contentDescription = "Sonance Rewind",
            onClick = { navController.navigate("wrapped") },
            size = 40.dp,
            shape = CircleShape,
            containerColor = colors.accent.copy(alpha = 0.14f),
            contentColor = colors.accent,
          ) {
            Icon(
              painter = painterResource(R.drawable.star),
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          }
          StageKeyButton(
            contentDescription = "Ringkasan Aktivitas",
            onClick = { showHistorySheet = true },
            size = 40.dp,
            shape = CircleShape,
          ) {
            Icon(
              painter = painterResource(R.drawable.history),
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          }
        },
        modifier = Modifier.padding(top = topPad + 8.dp, bottom = 4.dp),
      )
    },
  ) { paddingValues ->
    Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
      ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

      LazyColumn(
        state = lazyListState,
        contentPadding =
          PaddingValues(
            top = 8.dp,
            bottom = bottomPad + 96.dp,
          ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        item(key = "telemetry_stage", contentType = "telemetry_summary") {
          StatsTelemetryStageCard(
            totalPlayTimeMs = totalPlayTime,
            uniqueSongs = uniqueSongsCount,
            uniqueArtists = uniqueArtistsCount,
            onOpenActivitySheet = { showHistorySheet = true },
          )
        }

        item(key = "choice_chips", contentType = "period_chips") {
          val periodChips =
            when (selectedOption) {
              OptionStats.WEEKS -> weeklyDates
              OptionStats.MONTHS -> monthlyDates
              OptionStats.YEARS -> yearlyDates
              OptionStats.CONTINUOUS -> continuousPeriodChips()
            }

          ChoiceChipsRow(
            chips = periodChips,
            options =
              listOf(
                OptionStats.CONTINUOUS to stringResource(id = R.string.continuous),
                OptionStats.WEEKS to stringResource(R.string.weeks),
                OptionStats.MONTHS to stringResource(R.string.months),
                OptionStats.YEARS to stringResource(R.string.years),
              ),
            selectedOption = selectedOption,
            onSelectionChange = { option ->
              viewModel.selectedOption.value = option
              viewModel.indexChips.value = 0
            },
            currentValue = indexChips,
            onValueUpdate = { viewModel.indexChips.value = it },
          )
        }

        if (!isWrappedDismissed) {
          item(key = "sonance_wrapped_banner", contentType = "wrapped_banner") {
            WrappedBannerCard(
              onClick = { navController.navigate("wrapped") },
              onDismiss = { onDismissWrapped(true) },
              modifier = Modifier.padding(horizontal = 18.dp),
            )
          }
        }

        item(key = "mostPlayedSongs", contentType = "most_played_songs") {
          MostPlayedSongsRowSection(
            songsStats = mostPlayedSongsStats,
            songs = mostPlayedSongs,
            mediaMetadata = mediaMetadata,
            isPlaying = isPlaying,
            playerConnection = playerConnection,
            menuState = menuState,
            haptic = haptic,
            navController = navController,
            modifier = Modifier.animateItem(),
          )
        }

        item(key = "mostPlayedArtists", contentType = "most_played_artists") {
          MostPlayedArtistsRowSection(
            artists = mostPlayedArtists,
            coroutineScope = coroutineScope,
            menuState = menuState,
            haptic = haptic,
            navController = navController,
            modifier = Modifier.animateItem(),
          )
        }

        item(key = "mostPlayedAlbums", contentType = "most_played_albums") {
          MostPlayedAlbumsRowSection(
            albums = mostPlayedAlbums,
            mediaMetadata = mediaMetadata,
            isPlaying = isPlaying,
            menuState = menuState,
            haptic = haptic,
            navController = navController,
            modifier = Modifier.animateItem(),
          )
        }
      }

      if (mostPlayedSongs.isNotEmpty()) {
        HideOnScrollFAB(
          visible = true,
          lazyListState = lazyListState,
          icon = R.drawable.shuffle,
          onClick = {
            playerConnection.playQueue(
              ListQueue(
                title = context.getString(R.string.most_played_songs),
                items = mostPlayedSongs.map { it.toMediaMetadata().toMediaItem() }.shuffled(),
              )
            )
          },
        )
      }

      if (showHistorySheet) {
        val currentPeriodLabel =
          resolvePeriodLabel(
            selectedOption = selectedOption,
            indexChips = indexChips,
            weeklyDates = weeklyDates,
            monthlyDates = monthlyDates,
            yearlyDates = yearlyDates,
          )

        ActivityHistoryBottomSheet(
          onDismiss = { showHistorySheet = false },
          totalPlayTimeMs = totalPlayTime,
          allTimePlayTimeMs = allTimePlayTime,
          uniqueSongs = uniqueSongsCount,
          uniqueArtists = uniqueArtistsCount,
          uniqueAlbums = uniqueAlbumsCount,
          periodLabel = currentPeriodLabel,
        )
      }
    }
  }
}

@Composable
private fun StatsTelemetryStageCard(
  totalPlayTimeMs: Long,
  uniqueSongs: Int,
  uniqueArtists: Int,
  onOpenActivitySheet: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Surface(
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(horizontal = SonanceStageTokens.spacing.screenHorizontal)
        .semantics { liveRegion = LiveRegionMode.Polite },
    shape = SonanceStageTokens.shapes.stageHero,
    color = colors.sleeve,
    border = BorderStroke(1.dp, colors.borderStrong),
    onClick = onOpenActivitySheet,
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
      val compact = maxWidth < 340.dp
      if (compact) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "TOTAL DURASI PERIODE INI",
            style = SonanceStageTokens.type.microTag,
            color = colors.accent,
          )
          Text(
            text = makeTimeString(totalPlayTimeMs),
            style = SonanceStageTokens.type.stageDisplay,
            color = colors.inkPrimary,
          )
          Text(
            text = "$uniqueSongs lagu unik • $uniqueArtists artis",
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
          )
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1.3f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
              text = "TOTAL DURASI PERIODE INI",
              style = SonanceStageTokens.type.microTag,
              color = colors.accent,
            )
            Text(
              text = makeTimeString(totalPlayTimeMs),
              style = SonanceStageTokens.type.stageDisplay,
              color = colors.inkPrimary,
            )
          }
          Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(horizontalAlignment = Alignment.End) {
              Text(
                text = "$uniqueSongs trek",
                style = SonanceStageTokens.type.labelStrong,
                color = colors.inkPrimary,
              )
              Text(
                text = "$uniqueArtists artis",
                style = SonanceStageTokens.type.caption,
                color = colors.inkSecondary,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun continuousPeriodChips(): List<Pair<Int, String>> =
  listOf(
    StatPeriod.WEEK_1.ordinal to pluralStringResource(R.plurals.n_week, 1, 1),
    StatPeriod.MONTH_1.ordinal to pluralStringResource(R.plurals.n_month, 1, 1),
    StatPeriod.MONTH_3.ordinal to pluralStringResource(R.plurals.n_month, 3, 3),
    StatPeriod.MONTH_6.ordinal to pluralStringResource(R.plurals.n_month, 6, 6),
    StatPeriod.YEAR_1.ordinal to pluralStringResource(R.plurals.n_year, 1, 1),
    StatPeriod.ALL.ordinal to stringResource(R.string.filter_all),
  )

@Composable
private fun resolvePeriodLabel(
  selectedOption: OptionStats,
  indexChips: Int,
  weeklyDates: List<Pair<Int, String>>,
  monthlyDates: List<Pair<Int, String>>,
  yearlyDates: List<Pair<Int, String>>,
): String =
  when (selectedOption) {
    OptionStats.WEEKS -> weeklyDates.getOrNull(indexChips)?.second.orEmpty()
    OptionStats.MONTHS -> monthlyDates.getOrNull(indexChips)?.second.orEmpty()
    OptionStats.YEARS -> yearlyDates.getOrNull(indexChips)?.second.orEmpty()
    OptionStats.CONTINUOUS ->
      when (indexChips) {
        StatPeriod.WEEK_1.ordinal -> pluralStringResource(R.plurals.n_week, 1, 1)
        StatPeriod.MONTH_1.ordinal -> pluralStringResource(R.plurals.n_month, 1, 1)
        StatPeriod.MONTH_3.ordinal -> pluralStringResource(R.plurals.n_month, 3, 3)
        StatPeriod.MONTH_6.ordinal -> pluralStringResource(R.plurals.n_month, 6, 6)
        StatPeriod.YEAR_1.ordinal -> pluralStringResource(R.plurals.n_year, 1, 1)
        StatPeriod.ALL.ordinal -> stringResource(R.string.filter_all)
        else -> ""
      }
  }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MostPlayedSongsRowSection(
  songsStats: List<SongWithStats>,
  songs: List<Song>,
  mediaMetadata: MediaMetadata?,
  isPlaying: Boolean,
  playerConnection: PlayerConnection,
  menuState: MenuState,
  haptic: HapticFeedback,
  navController: NavController,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      text = "${songsStats.size} ${stringResource(id = R.string.songs)}",
      style = SonanceStageTokens.type.sectionTitle,
      color = colors.inkPrimary,
      modifier = Modifier.padding(horizontal = SonanceStageTokens.spacing.screenHorizontal),
    )

    LazyRow(
      contentPadding = PaddingValues(horizontal = SonanceStageTokens.spacing.screenHorizontal),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      itemsIndexed(
        items = songsStats,
        key = { index, song -> "stat_song_${index}_${song.id}" },
        contentType = { _, _ -> "stat_song" },
      ) { index, song ->
        val playCount = song.songCountListened ?: 0
        val matchedSong = songs.find { it.id == song.id } ?: songs.getOrNull(index)

        LocalSongsGrid(
          title = "${index + 1}. ${song.title}",
          subtitle =
            joinByBullet(
              pluralStringResource(R.plurals.n_time, playCount, playCount),
              makeTimeString(song.timeListened),
            ),
          thumbnailUrl = song.thumbnailUrl,
          isActive = song.id == mediaMetadata?.id,
          isPlaying = isPlaying,
          forceCrop = true,
          modifier =
            Modifier
              .fillMaxWidth()
              .combinedClickable(
                onClick = {
                  if (song.id == mediaMetadata?.id) {
                    playerConnection.togglePlayPause()
                  } else {
                    playerConnection.playQueue(
                      YouTubeQueue(
                        endpoint = WatchEndpoint(song.id),
                        preloadItem = matchedSong?.toMediaMetadata(),
                      )
                    )
                  }
                },
                onLongClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  matchedSong?.let { originalSong ->
                    menuState.show {
                      SongMenu(
                        originalSong = originalSong,
                        navController = navController,
                        onDismiss = menuState::dismiss,
                      )
                    }
                  }
                },
              )
              .animateItem(),
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MostPlayedArtistsRowSection(
  artists: List<Artist>,
  coroutineScope: CoroutineScope,
  menuState: MenuState,
  haptic: HapticFeedback,
  navController: NavController,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      text = "${artists.size} ${stringResource(id = R.string.artists)}",
      style = SonanceStageTokens.type.sectionTitle,
      color = colors.inkPrimary,
      modifier = Modifier.padding(horizontal = SonanceStageTokens.spacing.screenHorizontal),
    )

    LazyRow(
      contentPadding = PaddingValues(horizontal = SonanceStageTokens.spacing.screenHorizontal),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      itemsIndexed(
        items = artists,
        key = { index, artist -> "stat_artist_${index}_${artist.id}" },
        contentType = { _, _ -> "stat_artist" },
      ) { index, artist ->
        LocalArtistsGrid(
          title = "${index + 1}. ${artist.artist.name}",
          subtitle =
            joinByBullet(
              pluralStringResource(R.plurals.n_time, artist.songCount, artist.songCount),
              makeTimeString(artist.timeListened?.toLong()),
            ),
          thumbnailUrl = artist.artist.thumbnailUrl,
          forceCrop = true,
          modifier =
            Modifier
              .combinedClickable(
                onClick = { navController.navigate("artist/${artist.id}") },
                onLongClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  menuState.show {
                    ArtistMenu(
                      originalArtist = artist,
                      coroutineScope = coroutineScope,
                      onDismiss = menuState::dismiss,
                    )
                  }
                },
              )
              .animateItem(),
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MostPlayedAlbumsRowSection(
  albums: List<Album>,
  mediaMetadata: MediaMetadata?,
  isPlaying: Boolean,
  menuState: MenuState,
  haptic: HapticFeedback,
  navController: NavController,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      text = "${albums.size} ${stringResource(id = R.string.albums)}",
      style = SonanceStageTokens.type.sectionTitle,
      color = colors.inkPrimary,
      modifier = Modifier.padding(horizontal = SonanceStageTokens.spacing.screenHorizontal),
    )

    if (albums.isEmpty()) return

    LazyRow(
      contentPadding = PaddingValues(horizontal = SonanceStageTokens.spacing.screenHorizontal),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      itemsIndexed(
        items = albums,
        key = { index, album -> "stat_album_${index}_${album.id}" },
        contentType = { _, _ -> "stat_album" },
      ) { index, album ->
        val playCount = album.songCountListened ?: 0
        LocalAlbumsGrid(
          title = "${index + 1}. ${album.album.title}",
          subtitle =
            joinByBullet(
              pluralStringResource(R.plurals.n_time, playCount, playCount),
              makeTimeString(album.timeListened),
            ),
          thumbnailUrl = album.album.thumbnailUrl,
          isActive = album.id == mediaMetadata?.album?.id,
          isPlaying = isPlaying,
          forceCrop = true,
          modifier =
            Modifier
              .fillMaxWidth()
              .combinedClickable(
                onClick = { navController.navigate("album/${album.id}") },
                onLongClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  menuState.show {
                    AlbumMenu(
                      originalAlbum = album,
                      navController = navController,
                      onDismiss = menuState::dismiss,
                    )
                  }
                },
              )
              .animateItem(),
        )
      }
    }
  }
}

private fun buildWeeklyDateLabels(
  currentDate: LocalDateTime,
  firstEventTimestamp: LocalDateTime?,
): List<Pair<Int, String>> {
  val firstTimestamp = firstEventTimestamp ?: return emptyList()
  val minDate = firstTimestamp.minusWeeks(1)
  val formatter = DateTimeFormatter.ofPattern("dd MMM")

  return generateSequence(currentDate) { it.minusWeeks(1) }
    .takeWhile { it.isAfter(minDate) }
    .mapIndexed { index, date ->
      val endDate = date.plusWeeks(1).minusDays(1).coerceAtMost(currentDate)
      val startFormatted = formatter.format(date)
      val endFormatted = formatter.format(endDate)
      val label =
        when {
          date.year != currentDate.year ->
            "$startFormatted, ${date.year} - $endFormatted, ${endDate.year}"
          date.month != endDate.month -> "$startFormatted - $endFormatted"
          else -> "${date.dayOfMonth} - $endFormatted"
        }
      index to label
    }
    .toList()
}

private fun buildMonthlyDateLabels(
  currentDate: LocalDateTime,
  firstEventTimestamp: LocalDateTime?,
): List<Pair<Int, String>> {
  val firstTimestamp = firstEventTimestamp ?: return emptyList()
  val minDate = firstTimestamp.withDayOfMonth(1)
  val formatter = DateTimeFormatter.ofPattern("MMM")

  return generateSequence(currentDate.plusMonths(1).withDayOfMonth(1).minusDays(1)) {
      it.minusMonths(1)
    }
    .takeWhile { it.isAfter(minDate) }
    .mapIndexed { index, date ->
      val monthLabel = formatter.format(date)
      val label = if (date.year != currentDate.year) "$monthLabel ${date.year}" else monthLabel
      index to label
    }
    .toList()
}

private fun buildYearlyDateLabels(
  currentDate: LocalDateTime,
  firstEventTimestamp: LocalDateTime?,
): List<Pair<Int, String>> {
  val firstTimestamp = firstEventTimestamp ?: return emptyList()
  return generateSequence(currentDate.plusYears(1).withDayOfYear(1).minusDays(1)) {
      it.minusYears(1)
    }
    .takeWhile { it.isAfter(firstTimestamp) }
    .mapIndexed { index, date -> index to "${date.year}" }
    .toList()
}
