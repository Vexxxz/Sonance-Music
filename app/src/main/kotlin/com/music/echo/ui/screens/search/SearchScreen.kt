package echo.music.iad1tya.ui.screens.search

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavController
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.pages.MoodAndGenres
import com.music.innertube.utils.YouTubeUrlParser
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalIsPlayerExpanded
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.PauseSearchHistoryKey
import echo.music.iad1tya.constants.SearchSource
import echo.music.iad1tya.constants.SearchSourceKey
import echo.music.iad1tya.db.entities.SearchHistory
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.component.reactiveTouchLoop
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceShapes
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.viewmodels.HomeViewModel
import echo.music.iad1tya.viewmodels.MoodAndGenresViewModel
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class SonanceChartCard(
  val title: String,
  val subtitle: String,
  val query: String,
  val instrument: AcousticInstrument,
  val palette: SonanceDiscoveryPalette,
)

private val SONANCE_CHARTS = listOf(
  SonanceChartCard(
    title = "Top 50 Indonesia",
    subtitle = "Hits terpopuler di tanah air",
    query = "Top 50 Indonesia",
    instrument = AcousticInstrument.INDONESIA_CREST,
    palette = DiscoveryPalettes.ChartIndonesia,
  ),
  SonanceChartCard(
    title = "Top 50 Global",
    subtitle = "Paling banyak diputar dunia",
    query = "Top 50 Global",
    instrument = AcousticInstrument.GLOBAL_ORBIT,
    palette = DiscoveryPalettes.ChartGlobal,
  ),
)

data class SonanceGenreItem(
  val title: String,
  val subtitle: String,
  val query: String,
  val instrument: AcousticInstrument,
  val palette: SonanceDiscoveryPalette,
)

private val SONANCE_GENRES = listOf(
  SonanceGenreItem(
    title = "Jazz",
    subtitle = "Klasik & ritme santai",
    query = "Jazz",
    instrument = AcousticInstrument.SAXOPHONE,
    palette = DiscoveryPalettes.Jazz,
  ),
  SonanceGenreItem(
    title = "Rock",
    subtitle = "Gitar distorsi & energi",
    query = "Rock",
    instrument = AcousticInstrument.ELECTRIC_GUITAR,
    palette = DiscoveryPalettes.Rock,
  ),
  SonanceGenreItem(
    title = "Pop",
    subtitle = "Melodi hits populer",
    query = "Pop",
    instrument = AcousticInstrument.VINTAGE_MIC,
    palette = DiscoveryPalettes.Pop,
  ),
  SonanceGenreItem(
    title = "Indie & Akustik",
    subtitle = "Petikan hangat & lirik intim",
    query = "Indie Akustik",
    instrument = AcousticInstrument.ACOUSTIC_GUITAR,
    palette = DiscoveryPalettes.IndieAcoustic,
  ),
  SonanceGenreItem(
    title = "Elektronik",
    subtitle = "Synth & beat modern",
    query = "Electronic Music",
    instrument = AcousticInstrument.TURNTABLE_SYNTH,
    palette = DiscoveryPalettes.Electronic,
  ),
  SonanceGenreItem(
    title = "R&B & Soul",
    subtitle = "Vokal halus & irama groove",
    query = "R&B Soul",
    instrument = AcousticInstrument.FLOWING_PIANO,
    palette = DiscoveryPalettes.RnBSoul,
  ),
)

data class SonanceMoodItem(
  val title: String,
  val query: String,
  val instrument: AcousticInstrument,
  val palette: SonanceDiscoveryPalette,
)

private val SONANCE_MOODS = listOf(
  SonanceMoodItem(
    title = "Santai",
    query = "Chill Relaxing Music",
    instrument = AcousticInstrument.VINYL_SPIN,
    palette = DiscoveryPalettes.Relax,
  ),
  SonanceMoodItem(
    title = "Fokus Kerja",
    query = "Focus Concentration Music",
    instrument = AcousticInstrument.HARMONIC_RIPPLE,
    palette = DiscoveryPalettes.Focus,
  ),
  SonanceMoodItem(
    title = "Olahraga",
    query = "Workout Workout Music",
    instrument = AcousticInstrument.RHYTHM_PULSE,
    palette = DiscoveryPalettes.Workout,
  ),
  SonanceMoodItem(
    title = "Tidur",
    query = "Sleep Deep Relax Music",
    instrument = AcousticInstrument.CRESCENT_LULLABY,
    palette = DiscoveryPalettes.Sleep,
  ),
)

/**
 * Sonance Acoustic Search
 * Design Authority: DESIGN.md & Phase 4 Corrective Directive
 *
 * Implements:
 * 1. Architectural search capsule with real-time audio format telemetry.
 * 2. 100% local acoustic taxonomy and discovery vaults (zero Unsplash stock web dependencies).
 * 3. Recent acoustic query ledger with tactile re-search and dismiss.
 * 4. Transparent pass-through to online and local search modes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
  navController: NavController,
  pureBlack: Boolean,
  homeViewModel: HomeViewModel = hiltViewModel(),
  moodAndGenresViewModel: MoodAndGenresViewModel = hiltViewModel(),
) {
  val database = LocalDatabase.current
  val coroutineScope = rememberCoroutineScope()
  val focusManager = LocalFocusManager.current
  val focusRequester = remember { FocusRequester() }
  val keyboardController = LocalSoftwareKeyboardController.current
  val isPlayerExpanded = LocalIsPlayerExpanded.current
  val playerConnection = LocalPlayerConnection.current
  val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
  val palette = LocalSonancePalette.current

  val moodAndGenresList by moodAndGenresViewModel.moodAndGenres.collectAsState()
  val searchHistory by database.searchHistory().collectAsState(initial = emptyList())

  var searchSource by rememberEnumPreference(SearchSourceKey, SearchSource.ONLINE)
  var query by
    rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
  val pauseSearchHistory by rememberPreference(PauseSearchHistoryKey, defaultValue = false)

  var searchActive by rememberSaveable { mutableStateOf(false) }
  var showSearchContent by remember { mutableStateOf(false) }

  val speechRecognizerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
      if (result.resultCode == Activity.RESULT_OK) {
        val spokenText =
          result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (!spokenText.isNullOrBlank()) {
          query = TextFieldValue(spokenText)
          if (spokenText.isNotEmpty()) {
            focusManager.clearFocus()
            navController.navigate("search/${URLEncoder.encode(spokenText, "UTF-8")}")
            if (!pauseSearchHistory) {
              coroutineScope.launch(Dispatchers.IO) {
                database.query { insert(SearchHistory(query = spokenText)) }
              }
            }
          }
          searchActive = false
        }
      }
    }

  LaunchedEffect(searchActive) {
    if (searchActive) {
      delay(80)
      showSearchContent = true
    } else {
      showSearchContent = false
    }
  }

  BackHandler(enabled = searchActive) {
    searchActive = false
    query = TextFieldValue("")
    focusManager.clearFocus()
    keyboardController?.hide()
  }

  val onSearch: (String) -> Unit = remember {
    { searchQuery ->
      if (searchQuery.isNotEmpty()) {
        searchActive = false
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        when (val parsedUrl = YouTubeUrlParser.parse(searchQuery)) {
          is YouTubeUrlParser.ParsedUrl.Video -> {
            playerConnection?.playQueue(
              YouTubeQueue(
                WatchEndpoint(videoId = parsedUrl.id),
              ),
            )
          }
          is YouTubeUrlParser.ParsedUrl.Artist -> {
            navController.navigate("artist/${parsedUrl.id}")
          }
          null -> {
            navController.navigate("search/${URLEncoder.encode(searchQuery, "UTF-8")}")
          }
        }

        if (!pauseSearchHistory) {
          coroutineScope.launch(Dispatchers.IO) {
            database.query { insert(SearchHistory(query = searchQuery)) }
          }
        }
      }
    }
  }

  val onNavigateToCategory: (String, String) -> Unit = remember(moodAndGenresList) {
    { categoryTitle, fallbackQuery ->
      val matchingItem =
        moodAndGenresList
          ?.flatMap { it.items }
          ?.firstOrNull { item ->
            item.title.equals(categoryTitle, ignoreCase = true) ||
              item.title.contains(categoryTitle, ignoreCase = true) ||
              categoryTitle.contains(item.title, ignoreCase = true)
          }

      if (matchingItem != null) {
        navController.navigate(
          "youtube_browse/${matchingItem.endpoint.browseId}?params=${matchingItem.endpoint.params}"
        )
      } else {
        navController.navigate("search/${URLEncoder.encode(fallbackQuery, "UTF-8")}")
      }
    }
  }

  val bottomPadding =
    LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()

  Scaffold(
    topBar = {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.statusBars)
      ) {
        // Header
        if (!searchActive) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 6.dp)
          ) {
            Text(
              text = "Eksplorasi Musik",
              style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp
              ),
              color = palette.textHigh
            )
            Text(
              text = "Temukan lagu, artis, tangga lagu, dan suasana favoritmu",
              style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.sp
              ),
              color = palette.textMedium
            )
          }
        }

        // Sonance Architectural Search Capsule
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = 16.dp)
              .padding(top = if (searchActive) 8.dp else 4.dp, bottom = 8.dp)
              .height(54.dp)
              .clip(SonanceShapes.Pill)
              .background(palette.elevated)
              .border(
                1.dp,
                if (searchActive) palette.accent else palette.border,
                SonanceShapes.Pill
              )
              .reactiveTouchLoop(accentColor = palette.accent)
              .clickable {
                if (!searchActive) {
                  searchActive = true
                  focusRequester.requestFocus()
                }
              }
              .padding(horizontal = 14.dp),
          contentAlignment = Alignment.CenterStart,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            IconButton(
              onClick = {
                if (searchActive) {
                  searchActive = false
                  query = TextFieldValue("")
                  focusManager.clearFocus()
                  keyboardController?.hide()
                } else {
                  searchActive = true
                  focusRequester.requestFocus()
                }
              },
              modifier = Modifier.size(34.dp),
            ) {
              Icon(
                painter =
                  painterResource(
                    if (searchActive) R.drawable.arrow_back else R.drawable.search
                  ),
                contentDescription = null,
                tint = if (searchActive) palette.accent else palette.textMedium,
                modifier = Modifier.size(20.dp),
              )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Box(modifier = Modifier.weight(1f)) {
              if (query.text.isEmpty()) {
                Text(
                  text =
                    if (searchSource == SearchSource.ONLINE) "Cari trek, artis, album, atau frekuensi..."
                    else stringResource(R.string.search_library),
                  style =
                    TextStyle(
                      color = palette.textLow,
                      fontSize = 15.sp,
                    ),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              BasicTextField(
                value = query,
                onValueChange = { query = it },
                modifier =
                  Modifier.fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { if (it.isFocused) searchActive = true },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions =
                  KeyboardActions(
                    onSearch = {
                      focusManager.clearFocus(force = true)
                      keyboardController?.hide()
                      searchActive = false
                      onSearch(query.text)
                    }
                  ),
                textStyle =
                  TextStyle(
                    color = palette.textHigh,
                    fontSize = 15.sp,
                  ),
                cursorBrush = SolidColor(palette.accent),
              )
            }

            // Right-side actions: Clear / Voice / Source Toggle
            Row(verticalAlignment = Alignment.CenterVertically) {
              if (query.text.isNotEmpty()) {
                IconButton(
                  onClick = { query = TextFieldValue("") },
                  modifier = Modifier.size(32.dp),
                ) {
                  Icon(
                    painter = painterResource(R.drawable.close),
                    contentDescription = "Clear",
                    tint = palette.textMedium,
                    modifier = Modifier.size(18.dp),
                  )
                }
              } else {
                IconButton(
                  onClick = {
                    try {
                      val intent =
                        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                          putExtra(
                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                          )
                          putExtra(RecognizerIntent.EXTRA_PROMPT, "Bicara untuk mencari...")
                        }
                      speechRecognizerLauncher.launch(intent)
                    } catch (e: Exception) {
                      navController.navigate("recognition")
                    }
                  },
                  modifier = Modifier.size(32.dp),
                ) {
                  Icon(
                    painter = painterResource(R.drawable.mic),
                    contentDescription = "Voice Search",
                    tint = palette.textMedium,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }

              IconButton(
                onClick = {
                  searchSource =
                    if (searchSource == SearchSource.ONLINE) SearchSource.LOCAL
                    else SearchSource.ONLINE
                },
                modifier = Modifier.size(32.dp),
              ) {
                Icon(
                  painter =
                    painterResource(
                      when (searchSource) {
                        SearchSource.LOCAL -> R.drawable.library_music
                        SearchSource.ONLINE -> R.drawable.globe_search
                      }
                    ),
                  contentDescription = "Search Source",
                  tint = palette.accent,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }
    },
    containerColor = palette.background,
  ) { paddingValues ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .padding(top = paddingValues.calculateTopPadding())
    ) {
      if (searchActive && showSearchContent) {
        when (searchSource) {
          SearchSource.LOCAL ->
            LocalSearchScreen(
              query = query.text,
              navController = navController,
              onDismiss = {
                searchActive = false
                focusManager.clearFocus()
                keyboardController?.hide()
              },
              pureBlack = pureBlack,
            )
          SearchSource.ONLINE ->
            OnlineSearchScreen(
              query = query.text,
              onQueryChange = { query = it },
              navController = navController,
              onSearch = {
                searchActive = false
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
                onSearch(it)
              },
              onDismiss = {
                searchActive = false
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
              },
              pureBlack = pureBlack,
            )
        }
      } else if (!searchActive) {
        SonanceDiscoveryContent(
          searchHistory = searchHistory,
          moodAndGenresList = moodAndGenresList,
          onSearch = onSearch,
          onNavigateToCategory = onNavigateToCategory,
          onClearSearchHistory = {
            coroutineScope.launch(Dispatchers.IO) {
              database.query { clearSearchHistory() }
            }
          },
          contentPadding =
            PaddingValues(
              start = 16.dp,
              end = 16.dp,
              top = 8.dp,
              bottom = bottomPadding + 32.dp,
            ),
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
  }

  DisposableEffect(lifecycleOwner, isPlayerExpanded) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> {
          if (isPlayerExpanded) {
            keyboardController?.hide()
            focusManager.clearFocus()
          }
        }
        Lifecycle.Event.ON_PAUSE -> {
          focusManager.clearFocus()
          keyboardController?.hide()
        }
        else -> {}
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)

    if (isPlayerExpanded) {
      keyboardController?.hide()
      focusManager.clearFocus()
    }

    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }
}

@Composable
fun SonanceDiscoveryContent(
  searchHistory: List<SearchHistory>,
  moodAndGenresList: List<MoodAndGenres>?,
  onSearch: (String) -> Unit,
  onNavigateToCategory: (String, String) -> Unit,
  onClearSearchHistory: () -> Unit,
  contentPadding: PaddingValues,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    modifier = modifier,
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(22.dp),
  ) {
    // 1. Pencarian Terkini
    if (searchHistory.isNotEmpty()) {
      item(key = "search_history_section") {
        SonanceSearchHistorySection(
          searchHistory = searchHistory,
          onItemClick = onSearch,
          onClearClick = onClearSearchHistory,
        )
      }
    }

    // 2. Tangga Lagu Teratas (Top 50 Indonesia & Top 50 Global)
    item(key = "charts_section") {
      SonanceChartsSection(
        charts = SONANCE_CHARTS,
        onChartClick = { chart ->
          onNavigateToCategory(chart.title, chart.query)
        }
      )
    }

    // 3. Jelajahi Genre
    item(key = "genres_section") {
      SonanceGenresSection(
        genres = SONANCE_GENRES,
        onGenreClick = { genre ->
          onNavigateToCategory(genre.title, genre.query)
        }
      )
    }

    // 4. Pilihan Suasana
    item(key = "moods_section") {
      SonanceMoodsSection(
        moods = SONANCE_MOODS,
        onMoodClick = { mood ->
          onNavigateToCategory(mood.title, mood.query)
        }
      )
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
  val palette = LocalSonancePalette.current

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "Pencarian Terkini",
        style = MaterialTheme.typography.titleSmall.copy(
          fontWeight = FontWeight.Bold,
          fontSize = 14.sp,
        ),
        color = palette.textHigh,
      )

      Text(
        text = "Hapus",
        style = MaterialTheme.typography.labelSmall.copy(
          fontSize = 12.sp,
          fontWeight = FontWeight.Medium,
        ),
        color = palette.accent,
        modifier = Modifier
          .clip(SonanceShapes.Tag)
          .clickable(onClick = onClearClick)
          .padding(horizontal = 6.dp, vertical = 2.dp),
      )
    }

    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      contentPadding = PaddingValues(horizontal = 2.dp),
    ) {
      items(searchHistory.take(10)) { item ->
        Row(
          modifier = Modifier
            .height(34.dp)
            .clip(SonanceShapes.Pill)
            .background(palette.card)
            .border(1.dp, palette.border, SonanceShapes.Pill)
            .reactiveTouchLoop(accentColor = palette.accent)
            .clickable { onItemClick(item.query) }
            .padding(horizontal = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.music_history),
            contentDescription = null,
            tint = palette.textMedium,
            modifier = Modifier.size(13.dp),
          )
          Text(
            text = item.query,
            style = MaterialTheme.typography.labelMedium.copy(
              fontSize = 12.sp,
            ),
            color = palette.textHigh,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
fun SonanceChartsSection(
  charts: List<SonanceChartCard>,
  onChartClick: (SonanceChartCard) -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalSonancePalette.current

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = "Tangga Lagu Populer",
      style = MaterialTheme.typography.titleSmall.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
      ),
      color = palette.textHigh,
      modifier = Modifier.padding(horizontal = 2.dp),
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      charts.forEach { chart ->
        Box(
          modifier = Modifier
            .weight(1f)
            .height(112.dp)
            .clip(SonanceShapes.Card)
            .background(
              Brush.linearGradient(
                colors = listOf(chart.palette.startColor, chart.palette.endColor),
              )
            )
            .border(1.dp, chart.palette.lineTint.copy(alpha = 0.25f), SonanceShapes.Card)
            .reactiveTouchLoop(accentColor = chart.palette.lineTint)
            .clickable { onChartClick(chart) }
        ) {
          SonanceInstrumentVectorArt(
            instrument = chart.instrument,
            lineTint = chart.palette.lineTint,
            modifier = Modifier.fillMaxSize(),
          )

          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(
                Brush.verticalGradient(
                  colors = listOf(
                    Color.Transparent,
                    Color(0x33000000),
                    Color(0xBA000000),
                  )
                )
              )
          )

          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(12.dp),
            verticalArrangement = Arrangement.Bottom,
          ) {
            Text(
              text = chart.title,
              style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
              ),
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = chart.subtitle,
              style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 10.sp,
              ),
              color = Color.White.copy(alpha = 0.85f),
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
fun SonanceGenresSection(
  genres: List<SonanceGenreItem>,
  onGenreClick: (SonanceGenreItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalSonancePalette.current

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = "Jelajahi Genre",
      style = MaterialTheme.typography.titleSmall.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
      ),
      color = palette.textHigh,
      modifier = Modifier.padding(horizontal = 2.dp),
    )

    val pairs = genres.chunked(2)
    pairs.forEach { rowGenres ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        rowGenres.forEach { genre ->
          Box(
            modifier = Modifier
              .weight(1f)
              .height(102.dp)
              .clip(SonanceShapes.Card)
              .background(
                Brush.linearGradient(
                  colors = listOf(genre.palette.startColor, genre.palette.endColor),
                )
              )
              .border(1.dp, genre.palette.lineTint.copy(alpha = 0.22f), SonanceShapes.Card)
              .reactiveTouchLoop(accentColor = genre.palette.lineTint)
              .clickable { onGenreClick(genre) }
          ) {
            SonanceInstrumentVectorArt(
              instrument = genre.instrument,
              lineTint = genre.palette.lineTint,
              modifier = Modifier.fillMaxSize(),
            )

            Box(
              modifier = Modifier
                .fillMaxSize()
                .background(
                  Brush.verticalGradient(
                    colors = listOf(
                      Color.Transparent,
                      Color(0x33000000),
                      Color(0xB8000000),
                    )
                  )
                )
            )

            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
              verticalArrangement = Arrangement.Bottom,
            ) {
              Text(
                text = genre.title,
                style = MaterialTheme.typography.titleSmall.copy(
                  fontWeight = FontWeight.Bold,
                  fontSize = 14.sp,
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = genre.subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                  fontSize = 10.sp,
                ),
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
        if (rowGenres.size == 1) {
          Spacer(modifier = Modifier.weight(1f))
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
  val palette = LocalSonancePalette.current

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = "Pilihan Suasana",
      style = MaterialTheme.typography.titleSmall.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
      ),
      color = palette.textHigh,
      modifier = Modifier.padding(horizontal = 2.dp),
    )

    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      contentPadding = PaddingValues(horizontal = 2.dp),
    ) {
      items(moods) { mood ->
        Box(
          modifier = Modifier
            .width(134.dp)
            .height(76.dp)
            .clip(SonanceShapes.Card)
            .background(
              Brush.linearGradient(
                colors = listOf(mood.palette.startColor, mood.palette.endColor),
              )
            )
            .border(1.dp, mood.palette.lineTint.copy(alpha = 0.22f), SonanceShapes.Card)
            .reactiveTouchLoop(accentColor = mood.palette.lineTint)
            .clickable { onMoodClick(mood) }
        ) {
          SonanceInstrumentVectorArt(
            instrument = mood.instrument,
            lineTint = mood.palette.lineTint,
            modifier = Modifier.fillMaxSize(),
          )

          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(
                Brush.verticalGradient(
                  colors = listOf(
                    Color.Transparent,
                    Color(0x22000000),
                    Color(0x9E000000),
                  )
                )
              )
          )

          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(10.dp),
            contentAlignment = Alignment.BottomStart,
          ) {
            Text(
              text = mood.title,
              style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
              ),
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

