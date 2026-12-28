package vex.sonance.app.viewmodels

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import vex.sonance.app.constants.BlockedArtistsKey
import vex.sonance.app.constants.HideExplicitKey
import vex.sonance.app.constants.HideVideoSongsKey
import vex.sonance.app.constants.HideYoutubeShortsKey
import vex.sonance.app.constants.InnerTubeCookieKey
import vex.sonance.app.constants.QuickPicks
import vex.sonance.app.constants.QuickPicksKey
import vex.sonance.app.constants.RecommendationSource
import vex.sonance.app.constants.RecommendationSourceKey
import vex.sonance.app.constants.SongSortType
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.Album
import vex.sonance.app.db.entities.LocalItem
import vex.sonance.app.db.entities.Song
import vex.sonance.app.db.entities.SpeedDialItem
import vex.sonance.app.extensions.filterVideoSongs
import vex.sonance.app.extensions.toEnum
import vex.sonance.app.models.SimilarRecommendation
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.spotify.LoadSpotifyRecommendationsUseCase
import vex.sonance.app.spotify.Spotify
import vex.sonance.app.spotify.SpotifyCuratedPlaylist
import vex.sonance.app.spotify.SpotifyEditorial
import vex.sonance.app.spotify.SpotifyLiveStore
import vex.sonance.app.spotify.SpotifyMapper
import vex.sonance.app.spotify.SpotifyPlaybackResolver
import vex.sonance.app.spotify.SpotifyPlaylistQueue
import vex.sonance.app.spotify.models.SpotifyArtist
import vex.sonance.app.spotify.models.SpotifyHomeFeedItem
import vex.sonance.app.spotify.models.SpotifyHomeFeedSection
import vex.sonance.app.spotify.models.SpotifyTrack
import vex.sonance.app.utils.SyncUtils
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.filterQuickPickSongs
import vex.sonance.app.utils.selectSpeedDialItems
import vex.sonance.app.utils.get
import vex.sonance.app.utils.reportException
import vex.sonance.app.utils.selectHeroCarouselSongs
import vex.sonance.app.utils.toCarouselSong
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.Artist
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.BrowseEndpoint
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.WatchEndpoint
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.filterExplicit
import vex.sonance.innertube.models.filterPodcasts
import vex.sonance.innertube.models.filterVideoSongs
import vex.sonance.innertube.models.filterYoutubeShorts
import vex.sonance.innertube.pages.ChartsPage
import vex.sonance.innertube.pages.ExplorePage
import vex.sonance.innertube.pages.HomePage
import vex.sonance.innertube.utils.completed

enum class HomeChartRegion(val label: String, val playlistId: String) {
  INDONESIA("Indonesia", SpotifyEditorial.TOP_50_INDONESIA_ID),
  GLOBAL("Global", SpotifyEditorial.TOP_50_GLOBAL_ID),
}

data class DailyDiscoverItem(
  val seed: Song,
  val recommendation: YTItem,
  val relatedEndpoint: BrowseEndpoint?,
)

data class CommunityPlaylistItem(val playlist: PlaylistItem, val songs: List<SongItem>)

private data class QuickPickFilterCriteria(
  val hiddenIds: Set<String>,
  val blockedArtists: Set<String>,
  val hideExplicit: Boolean,
  val hideVideoSongs: Boolean,
)

private data class CoverResolution(
  val isAvailable: Boolean,
  val liveTitle: String? = null,
  val liveCover: String? = null,
)

private const val TWO_WEEKS_MILLIS = 86_400_000L * 7 * 2
private const val NETWORK_TIMEOUT_MILLIS = 15_000L
private const val SPEED_DIAL_TARGET_SIZE = 27
private val MISSING_SPOTIFY_STATUS_CODES = setOf(400, 403, 404, 410)
private val REDUNDANT_SPOTIFY_CHART_SECTION_TITLES =
  setOf("charts", "top charts", "tangga lagu", "popular charts", "featured charts")
private val REDUNDANT_SPOTIFY_CHART_PLAYLIST_REGEX =
  Regex("""\b(?:top\s+(?:50|songs)|tangga\s+lagu)\b""", RegexOption.IGNORE_CASE)

/**
 * Coordinates Home feed discovery data across local listening history, YouTube Music, and Spotify
 * editorial recommendations.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel
@Inject
constructor(
  @ApplicationContext val context: Context,
  val database: MusicDatabase,
  val syncUtils: SyncUtils,
  val loadSpotifyRecommendationsUseCase: LoadSpotifyRecommendationsUseCase,
  private val spotifyPlaybackResolver: SpotifyPlaybackResolver,
  private val spotifyLiveStore: SpotifyLiveStore,
) : ViewModel() {
  val isRefreshing = MutableStateFlow(false)
  val isLoading = MutableStateFlow(false)
  val isRandomizing = MutableStateFlow(false)

  val selectedChartRegion = MutableStateFlow(HomeChartRegion.INDONESIA)
  val chartIndonesiaTracks = MutableStateFlow<List<SpotifyTrack>>(emptyList())
  val chartGlobalTracks = MutableStateFlow<List<SpotifyTrack>>(emptyList())
  val isLoadingCharts = MutableStateFlow(false)
  val resolvingChartTrackId = MutableStateFlow<String?>(null)

  private val quickPicksEnum =
    preferenceFlow(QuickPicksKey) { raw -> raw.toEnum(QuickPicks.QUICK_PICKS) }

  private val quickPicksSource = MutableStateFlow<List<Song>?>(null)
  val dailyDiscover = MutableStateFlow<List<DailyDiscoverItem>?>(null)
  val forgottenFavorites = MutableStateFlow<List<Song>?>(null)
  val keepListening = MutableStateFlow<List<LocalItem>?>(null)
  val similarRecommendations = MutableStateFlow<List<SimilarRecommendation>?>(null)
  val accountPlaylists = MutableStateFlow<List<PlaylistItem>?>(null)
  val chartsPage = MutableStateFlow<ChartsPage?>(null)
  val explorePage = MutableStateFlow<ExplorePage?>(null)
  val homePage = MutableStateFlow<HomePage?>(null)
  val communityPlaylists = MutableStateFlow<List<CommunityPlaylistItem>?>(null)

  private val _spotifyEditorialShelves = MutableStateFlow(SpotifyEditorial.defaultShelves)
  val spotifyEditorialShelves = _spotifyEditorialShelves.asStateFlow()
  val spotifyHomeSections = MutableStateFlow<List<SpotifyHomeFeedSection>>(emptyList())
  val spotifyRecommendedTracks = MutableStateFlow<List<SongItem>>(emptyList())
  private var editorialCoversRefreshed = false

  private val carouselAccountSongs = MutableStateFlow<List<SongItem>>(emptyList())
  private val accountPlaylistMutex = Mutex()
  private val carouselRadioSongs = MutableStateFlow<List<SongItem>>(emptyList())
  private val carouselShuffleSeed = MutableStateFlow(Random.nextInt())

  private val carouselLibrary =
    combine(database.carouselLibrarySongs(), carouselAccountSongs, carouselShuffleSeed) {
      local,
      account,
      seed ->
      local.map { it.toCarouselSong() }.shuffled(Random(seed)) to account.shuffled(Random(seed))
    }

  private val carouselFilters =
    combine(context.dataStore.data, database.hiddenFromQuickPicksSongIds()) { preferences, hidden ->
      preferences.toQuickPickFilterCriteria(hidden.toSet())
    }

  val quickPicks: StateFlow<List<Song>?> =
    combine(quickPicksSource, carouselFilters) { songs, criteria ->
        songs?.applyQuickPickFilters(criteria)
      }
      .stateIn(viewModelScope, SharingStarted.Eagerly, null)

  private val carouselRecommendations =
    combine(carouselRadioSongs, similarRecommendations, dailyDiscover, homePage) {
      radio,
      similar,
      discover,
      home ->
      (radio +
          similar.orEmpty().flatMap { it.items }.filterIsInstance<SongItem>() +
          discover.orEmpty().mapNotNull { it.recommendation as? SongItem } +
          home?.sections.orEmpty().flatMap { it.items }.filterIsInstance<SongItem>())
        .distinctBy { it.id }
    }

  val heroSongs: StateFlow<List<SongItem>> =
    combine(
        database.recentlyPlayedSongs(),
        carouselLibrary,
        carouselRecommendations,
        carouselFilters,
      ) { recent, library, recommendations, criteria ->
        selectHeroCarouselSongs(
          recentlyPlayed = recent.map { it.toCarouselSong() },
          library = library.first,
          account = library.second,
          excludedSongIds = criteria.hiddenIds,
          blockedArtists = criteria.blockedArtists,
          recommendations = recommendations,
          hideExplicit = criteria.hideExplicit,
          hideVideoSongs = criteria.hideVideoSongs,
        )
      }
      .flowOn(Dispatchers.IO)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val aiRecommendedPlaylist =
    database
      .playlistsByNameAsc()
      .map { playlists ->
        playlists.find { it.playlist.name == "From your taste by Sonance" }
          ?: playlists.find { it.playlist.name == "From your taste by Echo Music" }
      }
      .flatMapLatest { playlist ->
        if (playlist != null && playlist.songCount > 0) {
          database.playlistSongs(playlist.playlist.id).map { playlistSongs ->
            playlist to playlistSongs.map { it.song }
          }
        } else {
          flowOf(null)
        }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, null)

  val allLocalItems = MutableStateFlow<List<LocalItem>>(emptyList())
  val allYtItems = MutableStateFlow<List<YTItem>>(emptyList())

  private val speedDialFrequentSongs =
    combine(
        database.mostPlayedSongs(fromTimeStamp = 0L, limit = 15),
        carouselFilters,
      ) { songs, criteria ->
        songs.applyQuickPickFilters(criteria)
      }
      .flowOn(Dispatchers.IO)

  private val speedDialDbCandidates =
    combine(
        speedDialFrequentSongs,
        keepListening,
        quickPicks,
        forgottenFavorites,
      ) { frequent, recent, quickSongs, forgotten ->
        buildList {
          addAll(frequent.map { it.toSpeedDialSongItem() })
          recent.orEmpty().mapNotNullTo(this) { it.toSpeedDialYTItemOrNull() }
          quickSongs.orEmpty().mapTo(this) { it.toSpeedDialSongItem() }
          forgotten.orEmpty().mapTo(this) { it.toSpeedDialSongItem() }
        }
      }

  val speedDialItems: StateFlow<List<YTItem>> =
    combine(
        database.speedDialDao.getAll(),
        speedDialDbCandidates,
        chartsPage,
        explorePage,
        carouselShuffleSeed,
      ) { pinned, dbCandidates, charts, explore, seed ->
        selectSpeedDialItems(
          pinnedItems = pinned.map { it.toYTItem() },
          dbCandidates = dbCandidates,
          chartViralItems = charts?.sections.orEmpty().flatMap { it.items },
          newReleaseItems = explore?.newReleaseAlbums.orEmpty(),
          targetSize = SPEED_DIAL_TARGET_SIZE,
          shuffleSeed = seed,
        )
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val accountName = MutableStateFlow("Guest")
  val accountImageUrl = MutableStateFlow<String?>(null)

  init {
    viewModelScope.launch(Dispatchers.IO) {
      val initialCookie = preferenceFlow(InnerTubeCookieKey) { it }.first()
      if (!initialCookie.isNullOrEmpty()) {
        YouTube.cookie = initialCookie
      }
      load()
    }

    viewModelScope.launch(Dispatchers.IO) { refreshSpotifyEditorialCovers() }
    viewModelScope.launch(Dispatchers.IO) { syncUtils.tryAutoSync() }

    observeInnerTubeCookie()
    observeYoutubeShortsFilter()
  }

  /**
   * Smart Home shuffle:
   * - If DB/listening history is empty, plays a genuinely random viral/trending track across genres.
   * - If DB has history, picks a random seed from DB and plays a similar track radio immediately.
   */
  suspend fun playSmartShuffle(playerConnection: PlayerConnection?): SongItem? {
    if (playerConnection == null) return null
    isRandomizing.value = true
    try {
      return kotlinx.coroutines.withContext(Dispatchers.IO) {
        val criteria = readQuickPickFilterCriteria()
        val dbSongs =
          (quickPicks.value.orEmpty() +
              forgottenFavorites.value.orEmpty() +
              keepListening.value.orEmpty().filterIsInstance<Song>() +
              database.songs(SongSortType.CREATE_DATE, true).first().take(40))
            .distinctBy { it.id }
            .applyQuickPickFilters(criteria)

        val chosenSong: SongItem? =
          if (dbSongs.isEmpty()) {
            pickRandomViralSong(criteria)
          } else {
            pickSimilarSongForDbSeed(dbSongs.shuffled().first(), criteria)
              ?: dbSongs.shuffled().first().toSpeedDialSongItem()
          }

        if (chosenSong != null) {
          kotlinx.coroutines.withContext(Dispatchers.Main) {
            playerConnection.playQueue(YouTubeQueue.radio(chosenSong.toMediaMetadata()))
          }
        }
        chosenSong
      }
    } finally {
      isRandomizing.value = false
    }
  }

  private suspend fun pickSimilarSongForDbSeed(
    seed: Song,
    criteria: QuickPickFilterCriteria,
  ): SongItem? {
    val cachedSimilar =
      similarRecommendations.value
        .orEmpty()
        .flatMap { it.items }
        .filterIsInstance<SongItem>()
        .filter { it.id != seed.id && !SpotifyMapper.isSameCoreSongTitle(it.title, seed.song.title) }
        .filterExplicit(criteria.hideExplicit)
        .filterVideoSongs(criteria.hideVideoSongs)

    val liveRelated =
      withTimeoutOrNull(8_000L) {
          val next = YouTube.next(WatchEndpoint(videoId = seed.id)).getOrNull()
          val related = next?.relatedEndpoint?.let { YouTube.related(it).getOrNull()?.songs }
          (related.orEmpty() + next?.items.orEmpty())
            .filter {
              it.id != seed.id &&
                !SpotifyMapper.isSameCoreSongTitle(it.title, seed.song.title) &&
                it.id !in criteria.hiddenIds
            }
            .filterExplicit(criteria.hideExplicit)
            .filterVideoSongs(criteria.hideVideoSongs)
        }
        .orEmpty()

    val pool = (liveRelated + cachedSimilar).distinctBy { it.id }
    return pool.shuffled().firstOrNull()
  }

  private suspend fun pickRandomViralSong(criteria: QuickPickFilterCriteria): SongItem? {
    val chartTracks =
      (chartIndonesiaTracks.value + chartGlobalTracks.value).ifEmpty {
        loadRegionalChartsIfNeeded()
        chartIndonesiaTracks.value + chartGlobalTracks.value
      }
    val ytViralSongs =
      (chartsPage.value?.sections.orEmpty().flatMap { it.items }.filterIsInstance<SongItem>() +
          homePage.value?.sections.orEmpty().flatMap { it.items }.filterIsInstance<SongItem>() +
          carouselRadioSongs.value)
        .distinctBy { it.id }
        .filter { it.id !in criteria.hiddenIds }
        .filterExplicit(criteria.hideExplicit)
        .filterVideoSongs(criteria.hideVideoSongs)

    if (chartTracks.isNotEmpty() && (ytViralSongs.isEmpty() || Random.nextBoolean())) {
      val candidates =
        chartTracks
          .filter { !criteria.hideExplicit || !it.explicit }
          .shuffled()
          .take(5)
      for (spTrack in candidates) {
        val resolved = spotifyPlaybackResolver.resolveTrack(spTrack, criteria.hideExplicit)
        if (resolved != null && resolved.id !in criteria.hiddenIds) {
          return resolved
        }
      }
    }

    if (ytViralSongs.isNotEmpty()) {
      return ytViralSongs.shuffled().firstOrNull()
    }

    val chartsSongs =
      YouTube.getChartsPage()
        .getOrNull()
        ?.sections
        .orEmpty()
        .flatMap { it.items }
        .filterIsInstance<SongItem>()
        .filterExplicit(criteria.hideExplicit)
        .filterVideoSongs(criteria.hideVideoSongs)
    return chartsSongs.shuffled().firstOrNull()
  }

  fun selectChartRegion(region: HomeChartRegion) {
    selectedChartRegion.value = region
    val existing =
      when (region) {
        HomeChartRegion.INDONESIA -> chartIndonesiaTracks.value
        HomeChartRegion.GLOBAL -> chartGlobalTracks.value
      }
    if (existing.isEmpty()) {
      viewModelScope.launch(Dispatchers.IO) { loadRegionalCharts(forceRefresh = false) }
    }
  }

  fun playChartTrack(
    region: HomeChartRegion,
    startIndex: Int,
    playerConnection: PlayerConnection?,
    onError: () -> Unit = {},
  ) {
    val tracks =
      when (region) {
        HomeChartRegion.INDONESIA -> chartIndonesiaTracks.value
        HomeChartRegion.GLOBAL -> chartGlobalTracks.value
      }
    if (tracks.isEmpty() || playerConnection == null) return
    val safeIndex = startIndex.coerceIn(0, tracks.size - 1)
    val track = tracks[safeIndex]
    val queueTitle = "Top 50 ${region.label}"

    viewModelScope.launch {
      resolvingChartTrackId.value = track.id
      val resolved =
        kotlinx.coroutines.withContext(Dispatchers.IO) {
          spotifyPlaybackResolver.resolveTrack(track)
        }
      resolvingChartTrackId.value = null
      if (resolved != null) {
        playerConnection.playQueue(
          SpotifyPlaylistQueue(
            title = queueTitle,
            tracks = tracks,
            startIndex = safeIndex,
            resolver = spotifyPlaybackResolver,
            preloadItem = resolved.toMediaMetadata(),
          )
        )
      } else {
        onError()
      }
    }
  }

  fun shuffleChart(
    region: HomeChartRegion,
    playerConnection: PlayerConnection?,
    onError: () -> Unit = {},
  ) {
    val tracks =
      when (region) {
        HomeChartRegion.INDONESIA -> chartIndonesiaTracks.value
        HomeChartRegion.GLOBAL -> chartGlobalTracks.value
      }.shuffled()
    if (tracks.isEmpty() || playerConnection == null) return
    val first = tracks.first()
    val queueTitle = "Top 50 ${region.label}"

    viewModelScope.launch {
      resolvingChartTrackId.value = first.id
      val resolved =
        kotlinx.coroutines.withContext(Dispatchers.IO) {
          spotifyPlaybackResolver.resolveTrack(first)
        }
      resolvingChartTrackId.value = null
      if (resolved != null) {
        playerConnection.playQueue(
          SpotifyPlaylistQueue(
            title = queueTitle,
            tracks = tracks,
            startIndex = 0,
            resolver = spotifyPlaybackResolver,
            preloadItem = resolved.toMediaMetadata(),
          )
        )
      } else {
        onError()
      }
    }
  }

  private suspend fun loadRegionalChartsIfNeeded() {
    if (chartIndonesiaTracks.value.isNotEmpty() && chartGlobalTracks.value.isNotEmpty()) return
    loadRegionalCharts(forceRefresh = false)
  }

  private suspend fun loadRegionalCharts(forceRefresh: Boolean = false) {
    if (chartIndonesiaTracks.value.isEmpty()) {
      spotifyLiveStore.getTracks(SpotifyEditorial.TOP_50_INDONESIA_ID)?.takeIf { it.isNotEmpty() }?.let {
        chartIndonesiaTracks.value = it.take(50)
      }
    }
    if (chartGlobalTracks.value.isEmpty()) {
      spotifyLiveStore.getTracks(SpotifyEditorial.TOP_50_GLOBAL_ID)?.takeIf { it.isNotEmpty() }?.let {
        chartGlobalTracks.value = it.take(50)
      }
    }

    val needId = forceRefresh || chartIndonesiaTracks.value.isEmpty()
    val needGlobal = forceRefresh || chartGlobalTracks.value.isEmpty()
    if (!needId && !needGlobal) return

    isLoadingCharts.value = true
    try {
      coroutineScope {
        if (needId) {
          launch {
            fetchChartTracks(SpotifyEditorial.TOP_50_INDONESIA_ID)?.let { tracks ->
              chartIndonesiaTracks.value = tracks.take(50)
              spotifyLiveStore.putTracks(SpotifyEditorial.TOP_50_INDONESIA_ID, tracks)
            }
          }
        }
        if (needGlobal) {
          launch {
            fetchChartTracks(SpotifyEditorial.TOP_50_GLOBAL_ID)?.let { tracks ->
              chartGlobalTracks.value = tracks.take(50)
              spotifyLiveStore.putTracks(SpotifyEditorial.TOP_50_GLOBAL_ID, tracks)
            }
          }
        }
      }
    } finally {
      isLoadingCharts.value = false
    }
  }

  private suspend fun fetchChartTracks(playlistId: String): List<SpotifyTrack>? {
    val first = Spotify.playlistTracks(playlistId = playlistId, limit = 50, offset = 0)
    val ex = first.exceptionOrNull() as? Spotify.SpotifyException
    val finalResult =
      if (ex?.statusCode == 401) {
        Spotify.accessToken = null
        Spotify.playlistTracks(playlistId = playlistId, limit = 50, offset = 0)
      } else {
        first
      }
    return finalResult.getOrNull()?.items?.mapNotNull { it.track }?.takeIf { it.isNotEmpty() }
  }

  /** Toggles whether a media item is pinned in the Speed Dial grid. */
  fun togglePin(item: YTItem) {
    viewModelScope.launch(Dispatchers.IO) {
      val speedDialItem = SpeedDialItem.fromYTItem(item)
      val isPinned = database.speedDialDao.isPinned(speedDialItem.id).first()
      if (isPinned) {
        database.speedDialDao.delete(speedDialItem.id)
      } else {
        database.speedDialDao.insert(speedDialItem)
      }
    }
  }

  /** Refreshes Home recommendations, editorial shelves, and account sync state. */
  fun refresh() {
    if (isRefreshing.value) return
    carouselShuffleSeed.value = Random.nextInt()
    viewModelScope.launch(Dispatchers.IO) {
      try {
        isRefreshing.value = true
        load()
        refreshSpotifyEditorialCovers()
      } finally {
        isRefreshing.value = false
      }
    }
    viewModelScope.launch(Dispatchers.IO) { syncUtils.tryAutoSync() }
  }

  private fun observeInnerTubeCookie() {
    viewModelScope.launch(Dispatchers.IO) {
      preferenceFlow(InnerTubeCookieKey) { it }
        .collectLatest { cookie ->
          carouselAccountSongs.value = emptyList()
          accountPlaylists.value = null
          if (cookie.isNullOrEmpty()) {
            YouTube.cookie = null
            accountName.value = "Guest"
            accountImageUrl.value = null
            return@collectLatest
          }

          YouTube.cookie = cookie
          YouTube.accountInfo()
            .onSuccess { info ->
              accountName.value = info.name
              accountImageUrl.value = info.thumbnailUrl
            }
            .onFailure { reportException(it) }
          loadAccountPlaylists()
        }
    }
  }

  private fun observeYoutubeShortsFilter() {
    viewModelScope.launch(Dispatchers.IO) {
      preferenceFlow(HideYoutubeShortsKey) { it ?: false }
        .collect {
          if (YouTube.cookie != null && accountPlaylists.value != null) {
            loadAccountPlaylists()
          }
        }
    }
  }

  private suspend fun load() {
    isLoading.value = true
    val prefs = context.dataStore.data.first()
    val hideExplicit = prefs[HideExplicitKey] ?: false
    val hideVideoSongs = prefs[HideVideoSongsKey] ?: false

    launchSecondaryNetworkEnrichments(hideExplicit, hideVideoSongs)
    loadLocalDataPhase()
    isLoading.value = false
  }

  private fun launchSecondaryNetworkEnrichments(hideExplicit: Boolean, hideVideoSongs: Boolean) {
    viewModelScope.launch(Dispatchers.IO) {
      coroutineScope {
        launch { enrichQuickPicksFromYouTube() }
        launch { loadCarouselRadioSongs() }
        launch { getDailyDiscover() }
        launch { loadYouTubeHomePage(hideExplicit, hideVideoSongs) }
        launch { getCommunityPlaylists() }
        launch { loadSimilarRecommendations() }
        launch { loadSpotifyHomeFeed() }
        launch { loadSpotifyRecommendedTracks(hideExplicit, hideVideoSongs) }
        launch { loadRegionalCharts(forceRefresh = isRefreshing.value) }
        launch {
          YouTube.getChartsPage()
            .onSuccess { page ->
              val filteredSections =
                page.sections.mapNotNull { section ->
                  val isVideoSection = section.title == "Top music videos"
                  if (isVideoSection && hideVideoSongs) return@mapNotNull null
                  val items =
                    section.items
                      .distinctBy { it.id }
                      .filterExplicit(hideExplicit)
                      .let { if (isVideoSection) it else it.filterVideoSongs(hideVideoSongs) }
                  items.takeIf { it.isNotEmpty() }?.let { section.copy(items = it) }
                }
              chartsPage.value = page.copy(sections = filteredSections)
            }
            .onFailure { reportException(it) }
        }
        launch {
          YouTube.explore()
            .onSuccess { page ->
              explorePage.value =
                page.copy(newReleaseAlbums = page.newReleaseAlbums.filterExplicit(hideExplicit))
            }
            .onFailure { reportException(it) }
        }
      }
      allYtItems.value =
        (similarRecommendations.value?.flatMap { it.items }.orEmpty() +
            homePage.value?.sections.orEmpty().flatMap { it.items })
          .distinctBy { it.id }
    }
  }

  private suspend fun loadYouTubeHomePage(hideExplicit: Boolean, hideVideoSongs: Boolean) {
    val firstPage =
      withTimeoutOrNull(NETWORK_TIMEOUT_MILLIS) { YouTube.home().getOrNull() } ?: return
    val collectedSections = firstPage.sections.toMutableList()
    var nextContinuation = firstPage.continuation
    var hops = 0
    while (collectedSections.size < 10 && nextContinuation != null && hops < 2) {
      hops++
      val contPage =
        withTimeoutOrNull(NETWORK_TIMEOUT_MILLIS) {
          YouTube.home(continuation = nextContinuation).getOrNull()
        } ?: break
      collectedSections.addAll(contPage.sections)
      nextContinuation = contPage.continuation
    }

    val mergedSections =
      collectedSections
        .distinctBy { it.title }
        .filterNot { section ->
          val label = section.label.orEmpty()
          val title = section.title
          label.contains("similar", ignoreCase = true) ||
            label.contains("mirip", ignoreCase = true) ||
            title.startsWith("Similar to", ignoreCase = true) ||
            title.startsWith("Mirip dengan", ignoreCase = true)
        }
        .mapNotNull { section ->
          val filtered =
            section.items
              .distinctBy { it.id }
              .filterPodcasts()
              .filterYoutubeShorts(true)
              .filterNot { it is PlaylistItem }
              .filterExplicit(hideExplicit)
              .filterVideoSongs(hideVideoSongs)
          filtered.takeIf { it.isNotEmpty() }?.let { section.copy(items = it) }
        }
    homePage.value = firstPage.copy(sections = mergedSections, continuation = nextContinuation)
  }

  private suspend fun loadLocalDataPhase() {
    val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
    val fromTimeStamp = System.currentTimeMillis() - TWO_WEEKS_MILLIS

    getQuickPicks()

    forgottenFavorites.value =
      database.forgottenFavorites().first().filterVideoSongs(hideVideoSongs).shuffled().take(20)

    val keepListeningSongs =
      database
        .mostPlayedSongs(fromTimeStamp, limit = 15, offset = 5)
        .first()
        .filterVideoSongs(hideVideoSongs)
        .shuffled()
        .take(10)
    val keepListeningAlbums =
      database
        .mostPlayedAlbums(fromTimeStamp, limit = 8, offset = 2)
        .first()
        .filter { it.album.thumbnailUrl != null }
        .shuffled()
        .take(5)
    val keepListeningArtists =
      database
        .mostPlayedArtists(fromTimeStamp)
        .first()
        .filter { it.artist.isYouTubeArtist && it.artist.thumbnailUrl != null }
        .shuffled()
        .take(5)

    keepListening.value =
      (keepListeningSongs + keepListeningAlbums + keepListeningArtists).shuffled()

    allLocalItems.value =
      (quickPicks.value.orEmpty() +
          forgottenFavorites.value.orEmpty() +
          keepListening.value.orEmpty())
        .filter { it is Song || it is Album }
  }

  private suspend fun getDailyDiscover() {
    val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
    val likedSongs = database.likedSongsByCreateDateAsc().first()
    if (likedSongs.isEmpty()) return

    val seeds = likedSongs.shuffled().distinctBy { it.id }.take(5)
    val discovered = coroutineScope {
      seeds
        .map { seed ->
          async(Dispatchers.IO) {
            val endpoint =
              YouTube.next(WatchEndpoint(videoId = seed.id)).getOrNull()?.relatedEndpoint
                ?: return@async null
            val page = YouTube.related(endpoint).getOrNull() ?: return@async null
            val recommendation =
              page.songs
                .filterNot { (hideVideoSongs && it.isVideoSong) || it.explicit }
                .shuffled()
                .firstOrNull { it.id != seed.id } ?: return@async null
            DailyDiscoverItem(
              seed = seed,
              recommendation = recommendation,
              relatedEndpoint = endpoint,
            )
          }
        }
        .awaitAll()
        .filterNotNull()
    }

    dailyDiscover.value = discovered.distinctBy { it.recommendation.id }.shuffled()
  }

  private suspend fun getQuickPicks() {
    val criteria = readQuickPickFilterCriteria()
    when (quickPicksEnum.first()) {
      QuickPicks.QUICK_PICKS -> {
        val relatedSongs = database.quickPicks().first().applyQuickPickFilters(criteria)
        val forgotten =
          database.forgottenFavorites().first().applyQuickPickFilters(criteria).take(8)
        val combined =
          (relatedSongs + forgotten).applyQuickPickFilters(criteria).shuffled().take(20)

        quickPicksSource.value =
          combined
            .ifEmpty { relatedSongs.shuffled().take(20) }
            .ifEmpty { fallbackLatestSongs(criteria) }
      }
      QuickPicks.LAST_LISTEN -> {
        val lastSong = database.events().first().firstOrNull()?.song
        quickPicksSource.value =
          if (lastSong != null && database.hasRelatedSongs(lastSong.id)) {
            database
              .getRelatedSongs(lastSong.id)
              .first()
              .applyQuickPickFilters(criteria)
              .shuffled()
              .take(20)
          } else {
            database
              .quickPicks()
              .first()
              .applyQuickPickFilters(criteria)
              .shuffled()
              .take(20)
              .ifEmpty { fallbackLatestSongs(criteria) }
          }
      }
    }
  }

  private suspend fun fallbackLatestSongs(criteria: QuickPickFilterCriteria): List<Song> =
    database
      .songs(SongSortType.CREATE_DATE, true)
      .first()
      .applyQuickPickFilters(criteria)
      .shuffled()
      .take(20)

  private suspend fun enrichQuickPicksFromYouTube() {
    if (quickPicksEnum.first() != QuickPicks.QUICK_PICKS) return
    val criteria = readQuickPickFilterCriteria()
    val recentSong = database.events().first().firstOrNull()?.song ?: return
    val endpoint =
      YouTube.next(WatchEndpoint(videoId = recentSong.id)).getOrNull()?.relatedEndpoint ?: return
    val page = YouTube.related(endpoint).getOrNull() ?: return

    val matchedLocalSongs =
      page.songs.take(10).mapNotNull { ytSong ->
        database.song(ytSong.id).first()?.takeIf { !criteria.hideVideoSongs || !it.song.isVideo }
      }
    if (matchedLocalSongs.isEmpty()) return

    val current = quickPicksSource.value.orEmpty()
    quickPicksSource.value =
      (matchedLocalSongs + current).distinctBy { it.id }.applyQuickPickFilters(criteria).take(20)
  }

  private suspend fun getCommunityPlaylists() {
    // Keep community playlists cleared so Home remains focused on curated and personal shelves.
    communityPlaylists.value = emptyList()
  }

  private suspend fun loadSimilarRecommendations() {
    val prefs = context.dataStore.data.first()
    val hideExplicit = prefs[HideExplicitKey] ?: false
    val hideVideoSongs = prefs[HideVideoSongsKey] ?: false
    val fromTimeStamp = System.currentTimeMillis() - TWO_WEEKS_MILLIS
    val recommendationSource = prefs[RecommendationSourceKey].toEnum(RecommendationSource.YOUTUBE)

    if (recommendationSource == RecommendationSource.SPOTIFY) {
      val spotifyRecs =
        try {
          loadSpotifyRecommendationsUseCase(
            hideExplicit = hideExplicit,
            fromTimeStamp = fromTimeStamp,
          )
        } catch (_: Exception) {
          null
        }
      if (!spotifyRecs.isNullOrEmpty()) {
        similarRecommendations.value = spotifyRecs.shuffled()
        return
      }
    }

    val rawArtists =
      database
        .mostPlayedArtists(fromTimeStamp, limit = 15)
        .first()
        .filter { it.artist.isYouTubeArtist || !it.artist.thumbnailUrl.isNullOrBlank() }
    val rawSongs =
      database
        .mostPlayedSongs(fromTimeStamp, limit = 25)
        .first()
        .filter { it.song.title.isNotBlank() && !it.song.isLocal }
        .distinctBy { SpotifyMapper.coreTitleKey(it.song.title) }

    val distinctArtistNames =
      (rawArtists.map { it.artist.name.trim().lowercase() } +
          rawSongs.flatMap { it.artists.map { a -> a.name.trim().lowercase() } })
        .filter { it.isNotBlank() }
        .distinct()

    if (distinctArtistNames.isEmpty()) {
      similarRecommendations.value = emptyList()
      return
    }

    val (artistTarget, songTarget) =
      when {
        distinctArtistNames.size <= 2 ->
          minOf(rawArtists.size, 2) to if (rawArtists.isEmpty()) 1 else 1
        distinctArtistNames.size <= 5 -> minOf(rawArtists.size, 3) to 2
        else -> 3 to 3
      }

    val selectedArtists = rawArtists.shuffled().take(artistTarget)
    val selectedArtistNames = selectedArtists.map { it.artist.name.trim().lowercase() }.toSet()
    val selectedSongs = pickDiverseSongSeeds(rawSongs, selectedArtistNames, songTarget)

    val combined = coroutineScope {
      val artistsDeferred = async {
        fetchArtistRecommendations(selectedArtists)
      }
      val songsDeferred = async {
        fetchSongRecommendations(selectedSongs, hideExplicit, hideVideoSongs)
      }
      val artistList = artistsDeferred.await()
      val songList = songsDeferred.await()
      buildList {
        val maxLen = maxOf(artistList.size, songList.size)
        for (i in 0 until maxLen) {
          artistList.getOrNull(i)?.let(::add)
          songList.getOrNull(i)?.let(::add)
        }
      }
    }
    similarRecommendations.value = combined
  }

  private fun pickDiverseSongSeeds(
    songs: List<Song>,
    preferDifferentArtists: Set<String>,
    limit: Int,
  ): List<Song> {
    if (limit <= 0 || songs.isEmpty()) return emptyList()
    val chosen = mutableListOf<Song>()
    val usedArtists = mutableSetOf<String>()

    for (song in songs.shuffled()) {
      if (chosen.size >= limit) break
      val primary = song.artists.firstOrNull()?.name?.trim()?.lowercase().orEmpty()
      if (primary.isNotBlank() && primary !in preferDifferentArtists && usedArtists.add(primary)) {
        chosen.add(song)
      }
    }
    if (chosen.size < limit) {
      for (song in songs.shuffled()) {
        if (chosen.size >= limit) break
        if (chosen.none { it.id == song.id }) {
          val primary = song.artists.firstOrNull()?.name?.trim()?.lowercase().orEmpty()
          if (primary.isBlank() || usedArtists.add(primary)) {
            chosen.add(song)
          }
        }
      }
    }
    return chosen
  }

  private suspend fun fetchArtistRecommendations(
    seeds: List<vex.sonance.app.db.entities.Artist>
  ): List<SimilarRecommendation> = coroutineScope {
    seeds
      .map { artist ->
        async(Dispatchers.IO) {
          val seedName = artist.artist.name
          val ytSimilarArtists =
            YouTube.artist(artist.id)
              .getOrNull()
              ?.sections
              .orEmpty()
              .flatMap { it.items }
              .filterIsInstance<ArtistItem>()
              .filter { candidate ->
                candidate.id != artist.id &&
                  !SpotifyMapper.hasAcceptableArtistMatch(seedName, candidate.title)
              }
              .distinctBy { it.id }

          val resolvedArtists =
            if (ytSimilarArtists.size >= 3) {
              ytSimilarArtists.take(10)
            } else {
              val spotifyRelated = fetchSpotifySimilarYouTubeArtists(seedName)
              (ytSimilarArtists + spotifyRelated)
                .distinctBy { it.id }
                .take(10)
            }

          resolvedArtists
            .takeIf { it.isNotEmpty() }
            ?.let { SimilarRecommendation(title = artist, items = it) }
        }
      }
      .awaitAll()
      .filterNotNull()
  }

  private suspend fun fetchSpotifySimilarYouTubeArtists(seedArtistName: String): List<ArtistItem> {
    val spotifyArtistId =
      Spotify.search(seedArtistName, listOf("artist"))
        .getOrNull()
        ?.artists
        ?.items
        ?.firstOrNull { SpotifyMapper.hasAcceptableArtistMatch(seedArtistName, it.name) }
        ?.id ?: return emptyList()

    val related: List<SpotifyArtist> =
      Spotify.artistRelatedArtists(spotifyArtistId)
        .getOrNull()
        .orEmpty()
        .filter { !SpotifyMapper.hasAcceptableArtistMatch(seedArtistName, it.name) }
        .take(10)
    if (related.isEmpty()) return emptyList()

    return coroutineScope {
      related
        .map { rel ->
          async(Dispatchers.IO) {
            YouTube.search(rel.name, YouTube.SearchFilter.FILTER_ARTIST)
              .getOrNull()
              ?.items
              .orEmpty()
              .filterIsInstance<ArtistItem>()
              .firstOrNull { SpotifyMapper.hasAcceptableArtistMatch(rel.name, it.title) }
          }
        }
        .awaitAll()
        .filterNotNull()
    }
  }

  private suspend fun fetchSongRecommendations(
    seeds: List<Song>,
    hideExplicit: Boolean,
    hideVideoSongs: Boolean,
  ): List<SimilarRecommendation> = coroutineScope {
    seeds
      .map { song ->
        async(Dispatchers.IO) {
          val seedArtist = song.artists.firstOrNull()?.name.orEmpty()
          val next = YouTube.next(WatchEndpoint(videoId = song.id)).getOrNull()
          val relatedSongs =
            next?.relatedEndpoint?.let { YouTube.related(it).getOrNull()?.songs }.orEmpty()
          val rawTracks =
            (relatedSongs + next?.items.orEmpty())
              .distinctBy { it.id }
              .filter { candidate ->
                candidate.id != song.id &&
                  !SpotifyMapper.isSameCoreSongTitle(candidate.title, song.song.title)
              }
              .filterExplicit(hideExplicit)
              .filterVideoSongs(hideVideoSongs)
              .distinctBy { SpotifyMapper.coreTitleKey(it.title) }

          val otherArtistTracks =
            if (seedArtist.isBlank()) rawTracks
            else rawTracks.filter { candidate ->
              !SpotifyMapper.hasAcceptableArtistMatch(
                seedArtist,
                candidate.artists.joinToString(", ") { it.name },
              )
            }

          val finalTracks =
            (if (otherArtistTracks.size >= 4) otherArtistTracks else rawTracks)
              .shuffled()
              .take(12)

          finalTracks
            .takeIf { it.isNotEmpty() }
            ?.let { SimilarRecommendation(title = song, items = it) }
        }
      }
      .awaitAll()
      .filterNotNull()
  }

  private suspend fun loadAccountPlaylists() = accountPlaylistMutex.withLock {
    fetchAccountPlaylists()
  }

  private suspend fun fetchAccountPlaylists() {
    val cookie = YouTube.cookie ?: return
    val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)

    YouTube.library("FEmusic_liked_playlists")
      .completed()
      .onSuccess { page ->
        if (YouTube.cookie != cookie) return@onSuccess
        accountPlaylists.value =
          page.items
            .filterIsInstance<PlaylistItem>()
            .filterNot { it.id == "SE" }
            .filterYoutubeShorts(hideYoutubeShorts)
      }
      .onFailure { reportException(it) }

    if (YouTube.cookie != cookie) return

    val playlists = accountPlaylists.value.orEmpty()
    val fetchedSongs = fetchAccountLibraryAndPlaylistSongs(cookie, playlists, hideYoutubeShorts)

    if (YouTube.cookie == cookie) {
      addCarouselAccountSongs(cookie, fetchedSongs)
      if (carouselRadioSongs.value.isEmpty() && fetchedSongs.isNotEmpty()) {
        loadCarouselRadioSongs()
      }
    }
  }

  private suspend fun fetchAccountLibraryAndPlaylistSongs(
    cookie: String,
    playlists: List<PlaylistItem>,
    hideYoutubeShorts: Boolean,
  ): List<SongItem> = coroutineScope {
    val semaphore = Semaphore(3)
    val likedVideosDeferred = async {
      val result =
        withTimeoutOrNull(NETWORK_TIMEOUT_MILLIS) {
            YouTube.library("FEmusic_liked_videos")
              .completed()
              .getOrNull()
              ?.items
              .orEmpty()
              .filterIsInstance<SongItem>()
          }
          .orEmpty()
      addCarouselAccountSongs(cookie, result)
      result
    }

    val playlistDeferreds =
      (listOf("LM") + playlists.map { it.id })
        .distinct()
        .filterNot { it == "SE" || (hideYoutubeShorts && it.startsWith("SS")) }
        .map { playlistId ->
          async {
            semaphore.withPermit {
              var firstPageSongs = emptyList<SongItem>()
              withTimeoutOrNull(NETWORK_TIMEOUT_MILLIS) {
                val pageResult = YouTube.playlist(playlistId)
                firstPageSongs = pageResult.getOrNull()?.songs.orEmpty()
                addCarouselAccountSongs(cookie, firstPageSongs)
                val fullSongs = pageResult.completed().getOrNull()?.songs ?: firstPageSongs
                addCarouselAccountSongs(cookie, fullSongs)
                fullSongs
              } ?: firstPageSongs
            }
          }
        }

    likedVideosDeferred.await() + playlistDeferreds.awaitAll().flatten()
  }

  private fun addCarouselAccountSongs(cookie: String, songs: List<SongItem>) {
    if (YouTube.cookie == cookie && songs.isNotEmpty()) {
      carouselAccountSongs.update { current -> (current + songs).distinctBy { it.id } }
    }
  }

  private suspend fun loadCarouselRadioSongs() {
    val criteria = readQuickPickFilterCriteria()
    val seeds =
      selectHeroCarouselSongs(
        recentlyPlayed =
          database
            .recentlyPlayedSongs()
            .first()
            .filterNot { it.song.isLocal }
            .map { it.toCarouselSong() },
        library =
          database
            .carouselLibrarySongs()
            .first()
            .filterNot { it.song.isLocal }
            .map { it.toCarouselSong() },
        account = carouselAccountSongs.value,
        excludedSongIds = criteria.hiddenIds,
        blockedArtists = criteria.blockedArtists,
        recommendations = emptyList(),
        hideExplicit = criteria.hideExplicit,
        hideVideoSongs = criteria.hideVideoSongs,
        limit = 3,
      )

    carouselRadioSongs.value = coroutineScope {
      seeds
        .map { seed ->
          async {
            withTimeoutOrNull(NETWORK_TIMEOUT_MILLIS) {
                val next = YouTube.next(WatchEndpoint(videoId = seed.id)).getOrNull()
                val related = next?.relatedEndpoint?.let { YouTube.related(it).getOrNull()?.songs }
                (related.orEmpty() + next?.items.orEmpty()).filterNot { it.id == seed.id }
              }
              .orEmpty()
          }
        }
        .awaitAll()
        .flatten()
        .distinctBy { it.id }
    }
  }

  private suspend fun loadSpotifyHomeFeed() {
    val first = withTimeoutOrNull(NETWORK_TIMEOUT_MILLIS) { Spotify.home(sectionItemsLimit = 12) }
    val ex = first?.exceptionOrNull() as? Spotify.SpotifyException
    val finalResult =
      if (ex?.statusCode == 401) {
        Spotify.accessToken = null
        withTimeoutOrNull(NETWORK_TIMEOUT_MILLIS) { Spotify.home(sectionItemsLimit = 12) }
      } else {
        first
      }

    val sections =
      finalResult
        ?.getOrNull()
        ?.sections
        ?.mapNotNull { section ->
          val sectionTitle = section.title?.trim().orEmpty()
          if (
            sectionTitle.isEmpty() ||
              section.typename.contains("Audiobook", ignoreCase = true) ||
              section.typename.contains("Podcast", ignoreCase = true) ||
              sectionTitle.lowercase() in REDUNDANT_SPOTIFY_CHART_SECTION_TITLES
          ) {
            return@mapNotNull null
          }
          // Home already has a dedicated Tangga Lagu tab for Top 50 / Top Songs Indonesia & Global.
          val filteredItems =
            section.items.filterNot { item ->
              item is SpotifyHomeFeedItem.Playlist &&
                (item.id.startsWith("37i9dQZEVXb") ||
                  REDUNDANT_SPOTIFY_CHART_PLAYLIST_REGEX.containsMatchIn(item.name))
            }
          filteredItems.takeIf { it.isNotEmpty() }?.let { section.copy(items = it) }
        }
        .orEmpty()

    if (sections.isNotEmpty()) {
      spotifyHomeSections.value = sections
    }
  }

  private suspend fun loadSpotifyRecommendedTracks(hideExplicit: Boolean, hideVideoSongs: Boolean) {
    val fromTimeStamp = System.currentTimeMillis() - TWO_WEEKS_MILLIS
    val topSongs =
      database
        .mostPlayedSongs(fromTimeStamp, limit = 10)
        .first()
        .filter { it.song.title.isNotBlank() && !it.song.isLocal }
        .shuffled()
        .take(3)

    val seedTrackIds =
      topSongs.mapNotNull { song ->
        val artist = song.artists.firstOrNull()?.name
        val query = if (!artist.isNullOrBlank()) "${song.song.title} $artist" else song.song.title
        Spotify.search(query, listOf("track"), limit = 3)
          .getOrNull()
          ?.tracks
          ?.items
          ?.firstOrNull { track -> SpotifyMapper.isSameCoreSongTitle(track.name, song.song.title) }
          ?.id
      }
    if (seedTrackIds.isEmpty()) return

    val first =
      withTimeoutOrNull(NETWORK_TIMEOUT_MILLIS) {
        Spotify.recommendations(seedTrackIds = seedTrackIds.take(5), limit = 16)
      }
    val tracks = first?.getOrNull()?.tracks.orEmpty()
    if (tracks.isEmpty()) return

    val resolved =
      spotifyPlaybackResolver
        .resolveAndFilter(tracks, hideExplicit)
        .filterVideoSongs(hideVideoSongs)
        .distinctBy { it.id }
    if (resolved.isNotEmpty()) {
      spotifyRecommendedTracks.value = resolved.shuffled()
    }
  }

  fun openSpotifyHomeItem(item: SpotifyHomeFeedItem, onNavigate: (String) -> Unit) {
    when (item) {
      is SpotifyHomeFeedItem.Playlist -> {
        onNavigate(
          "spotify_playlist/${item.id}?title=${Uri.encode(item.name)}&cover=${Uri.encode(item.imageUrl.orEmpty())}"
        )
      }
      is SpotifyHomeFeedItem.Album -> {
        viewModelScope.launch(Dispatchers.IO) {
          val artistHint = item.artists.firstOrNull()?.name.orEmpty()
          val query = listOf(item.name, artistHint).filter { it.isNotBlank() }.joinToString(" ")
          val matched =
            YouTube.search(query, YouTube.SearchFilter.FILTER_ALBUM)
              .getOrNull()
              ?.items
              .orEmpty()
              .filterIsInstance<AlbumItem>()
              .firstOrNull()
          val route =
            if (matched != null) "album/${matched.browseId}"
            else "search/${Uri.encode(query)}"
          kotlinx.coroutines.withContext(Dispatchers.Main) { onNavigate(route) }
        }
      }
      is SpotifyHomeFeedItem.Artist -> {
        viewModelScope.launch(Dispatchers.IO) {
          val matched =
            YouTube.search(item.name, YouTube.SearchFilter.FILTER_ARTIST)
              .getOrNull()
              ?.items
              .orEmpty()
              .filterIsInstance<ArtistItem>()
              .firstOrNull { SpotifyMapper.hasAcceptableArtistMatch(item.name, it.title) }
          val route =
            if (matched != null) "artist/${matched.id}"
            else "search/${Uri.encode(item.name)}"
          kotlinx.coroutines.withContext(Dispatchers.Main) { onNavigate(route) }
        }
      }
    }
  }

  private suspend fun refreshSpotifyEditorialCovers() {
    if (editorialCoversRefreshed) return
    val currentShelves = _spotifyEditorialShelves.value
    val semaphore = Semaphore(4)
    val results = coroutineScope {
      currentShelves
        .flatMap { it.playlists }
        .map { playlist ->
          async { semaphore.withPermit { playlist.id to fetchSingleSpotifyCover(playlist) } }
        }
        .awaitAll()
        .toMap()
    }

    val hasAnyValid =
      results.values.any { it.isAvailable && (it.liveTitle != null || it.liveCover != null) }
    val hasAnyExplicitRemoval = results.values.any { !it.isAvailable }
    if (!hasAnyValid && !hasAnyExplicitRemoval) return

    if (hasAnyValid) editorialCoversRefreshed = true
    _spotifyEditorialShelves.value = currentShelves.mapNotNull { shelf ->
      val updatedPlaylists =
        shelf.playlists.mapNotNull { playlist ->
          val outcome = results[playlist.id] ?: return@mapNotNull playlist
          when {
            !outcome.isAvailable -> null
            // Spotify API responded for other playlists, so drop entries that failed to resolve.
            hasAnyValid && outcome.liveTitle == null && outcome.liveCover == null -> null
            else ->
              playlist.copy(
                title = outcome.liveTitle ?: playlist.title,
                coverUrl = outcome.liveCover ?: playlist.coverUrl,
              )
          }
        }
      updatedPlaylists.takeIf { it.isNotEmpty() }?.let { shelf.copy(playlists = it) }
    }
  }

  private suspend fun fetchSingleSpotifyCover(playlist: SpotifyCuratedPlaylist): CoverResolution {
    val initialResult = Spotify.playlist(playlist.id)
    val initialException = initialResult.exceptionOrNull() as? Spotify.SpotifyException
    val finalResult =
      if (initialException?.statusCode == 401) {
        Spotify.accessToken = null
        Spotify.playlist(playlist.id)
      } else {
        initialResult
      }

    val fetched = finalResult.getOrNull()
    if (fetched != null) {
      val trackCount = fetched.tracks?.total ?: 0
      if (trackCount <= 0) return CoverResolution(isAvailable = false)
      return CoverResolution(
        isAvailable = true,
        liveTitle = fetched.name.takeIf { it.isNotBlank() },
        liveCover = SpotifyMapper.getPlaylistThumbnail(fetched),
      )
    }

    val error = finalResult.exceptionOrNull() as? Spotify.SpotifyException
    val isMissing = error != null && error.statusCode in MISSING_SPOTIFY_STATUS_CODES
    return CoverResolution(isAvailable = !isMissing)
  }

  private suspend fun readQuickPickFilterCriteria(): QuickPickFilterCriteria {
    val prefs = context.dataStore.data.first()
    val hiddenIds = database.hiddenFromQuickPicksSongIds().first().toSet()
    return prefs.toQuickPickFilterCriteria(hiddenIds)
  }

  private fun Preferences.toQuickPickFilterCriteria(
    hiddenIds: Set<String>
  ): QuickPickFilterCriteria =
    QuickPickFilterCriteria(
      hiddenIds = hiddenIds,
      blockedArtists = this[BlockedArtistsKey].orEmpty(),
      hideExplicit = this[HideExplicitKey] ?: false,
      hideVideoSongs = this[HideVideoSongsKey] ?: false,
    )

  private fun List<Song>.applyQuickPickFilters(criteria: QuickPickFilterCriteria): List<Song> =
    filterQuickPickSongs(
      songs = this,
      excludedSongIds = criteria.hiddenIds,
      blockedArtists = criteria.blockedArtists,
      hideExplicit = criteria.hideExplicit,
      hideVideoSongs = criteria.hideVideoSongs,
    )

  private fun <T, R> preferenceFlow(key: Preferences.Key<T>, transform: (T?) -> R): Flow<R> =
    context.dataStore.data
      .map { prefs ->
        val raw =
          try {
            prefs[key]
          } catch (_: Exception) {
            null
          }
        transform(raw)
      }
      .distinctUntilChanged()

  private fun List<YTItem>.filterRecommendations(
    hideExplicit: Boolean,
    hideVideoSongs: Boolean,
  ): List<YTItem> = distinctBy {
    it.id
  }
    .filterExplicit(hideExplicit)
    .filterVideoSongs(hideVideoSongs)
    .shuffled()

  private fun Song.toSpeedDialSongItem(): SongItem =
    SongItem(
      id = id,
      title = title,
      artists = artists.map { Artist(name = it.name, id = it.id) },
      thumbnail = thumbnailUrl.orEmpty(),
      explicit = false,
    )

  private fun Album.toSpeedDialAlbumItem(): AlbumItem =
    AlbumItem(
      browseId = id,
      playlistId = album.playlistId.orEmpty(),
      title = title,
      artists = artists.map { Artist(name = it.name, id = it.id) },
      year = album.year,
      thumbnail = thumbnailUrl.orEmpty(),
    )

  private fun LocalItem.toSpeedDialYTItemOrNull(): YTItem? =
    when (this) {
      is Song -> toSpeedDialSongItem()
      is Album -> toSpeedDialAlbumItem()
      else -> null
    }
}
