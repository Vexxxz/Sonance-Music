package vex.sonance.app.ui.screens.search

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalIsPlayerExpanded
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.PauseSearchHistoryKey
import vex.sonance.app.constants.SearchSource
import vex.sonance.app.constants.SearchSourceKey
import vex.sonance.app.db.entities.SearchHistory
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.ui.component.GlassComponent
import vex.sonance.app.ui.component.LocalAppBackdrop
import vex.sonance.app.ui.component.LocalGlassEffectConfig
import vex.sonance.app.ui.component.LocalScreenBackdrop
import vex.sonance.app.ui.component.LocalStaticGlassBackdrop
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageUndoBar
import vex.sonance.app.ui.component.glassResolvedSurfaceTint
import vex.sonance.app.ui.component.isGlassSupported
import vex.sonance.app.ui.component.liquidGlass
import vex.sonance.app.ui.component.staticBlurredGlass
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.HomeViewModel
import vex.sonance.app.viewmodels.MoodAndGenresViewModel
import vex.sonance.innertube.models.WatchEndpoint
import vex.sonance.innertube.pages.MoodAndGenres
import vex.sonance.innertube.utils.YouTubeUrlParser

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
  navController: NavController,
  pureBlack: Boolean,
  homeViewModel: HomeViewModel = hiltViewModel(),
  moodAndGenresViewModel: MoodAndGenresViewModel = hiltViewModel(),
) {
  val colors = SonanceStageTokens.colors
  val database = LocalDatabase.current
  val coroutineScope = rememberCoroutineScope()
  val focusManager = LocalFocusManager.current
  val focusRequester = remember { FocusRequester() }
  val keyboardController = LocalSoftwareKeyboardController.current
  val isPlayerExpanded = LocalIsPlayerExpanded.current
  val playerConnection = LocalPlayerConnection.current

  val moodAndGenresList by moodAndGenresViewModel.moodAndGenres.collectAsState()
  val searchHistory by database.searchHistory().collectAsState(initial = emptyList())
  val chartsPage by homeViewModel.chartsPage.collectAsState()
  val explorePage by homeViewModel.explorePage.collectAsState()
  val spotifyShelves by homeViewModel.spotifyEditorialShelves.collectAsState()
  val isPlaying by playerConnection?.isEffectivelyPlaying?.collectAsState()
    ?: remember { mutableStateOf(false) }
  val activeSongId = playerConnection?.mediaMetadata?.collectAsState()?.value?.id

  var searchSource by rememberEnumPreference(SearchSourceKey, SearchSource.ONLINE)
  var query by
    rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
  val pauseSearchHistory by rememberPreference(PauseSearchHistoryKey, defaultValue = false)

  var searchActive by rememberSaveable { mutableStateOf(false) }
  var showSearchContent by remember { mutableStateOf(false) }
  var clearedHistorySnapshot by remember { mutableStateOf<List<SearchHistory>>(emptyList()) }
  val discoveryListState = rememberLazyListState()

  SearchNavigationEffects(
    navController = navController,
    discoveryListState = discoveryListState,
    onResetSearch = {
      query = TextFieldValue("")
      searchActive = false
      focusManager.clearFocus(force = true)
      keyboardController?.hide()
    },
    onShowContentChange = { showSearchContent = it },
    searchActive = searchActive,
  )

  val recordSearchHistory: (String) -> Unit = { term ->
    if (!pauseSearchHistory) {
      coroutineScope.launch(Dispatchers.IO) {
        database.query { insert(SearchHistory(query = term)) }
      }
    }
  }

  val speechRecognizerLauncher =
    rememberVoiceSearchLauncher(
      onRecognized = { spokenText ->
        query = TextFieldValue(spokenText)
        focusManager.clearFocus()
        navController.navigate("search/${URLEncoder.encode(spokenText, "UTF-8")}")
        recordSearchHistory(spokenText)
        searchActive = false
      }
    )

  BackHandler(enabled = searchActive) {
    searchActive = false
    query = TextFieldValue("")
    focusManager.clearFocus()
    keyboardController?.hide()
  }

  val onSearch =
    rememberSearchSubmitHandler(
      navController = navController,
      playerConnection = playerConnection,
      onDeactivate = {
        searchActive = false
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
      },
      onRecordHistory = recordSearchHistory,
    )

  val onNavigateToCategory: (String, List<String>, String) -> Unit =
    remember(moodAndGenresList) {
      { categoryTitle, keywords, fallbackQuery ->
        navController.navigate(
          resolveCategoryRoute(moodAndGenresList, categoryTitle, keywords, fallbackQuery)
        )
      }
    }

  val bottomPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()
  val canvasBg = if (pureBlack) Color.Black else colors.canvas
  val reducedMotion = rememberStageReducedMotion()

  Scaffold(
    topBar = {
      SearchTopBar(
        query = query,
        searchActive = searchActive,
        searchSource = searchSource,
        reducedMotion = reducedMotion,
        focusRequester = focusRequester,
        onQueryChange = { query = it },
        onActivateSearch = {
          if (!searchActive) {
            searchActive = true
            focusRequester.requestFocus()
          }
        },
        onDeactivateSearch = {
          searchActive = false
          query = TextFieldValue("")
          focusManager.clearFocus()
          keyboardController?.hide()
        },
        onSubmitSearch = {
          focusManager.clearFocus(force = true)
          keyboardController?.hide()
          searchActive = false
          onSearch(query.text)
        },
        onClearQuery = { query = TextFieldValue("") },
        onVoiceSearchClick = {
          runCatching { speechRecognizerLauncher.launch(buildVoiceRecognitionIntent()) }
            .onFailure { navController.navigate("recognition") }
        },
        onToggleSearchSource = {
          searchSource =
            if (searchSource == SearchSource.ONLINE) SearchSource.LOCAL else SearchSource.ONLINE
        },
      )
    },
    containerColor = canvasBg,
  ) { paddingValues ->
    Box(modifier = Modifier.fillMaxSize().padding(top = paddingValues.calculateTopPadding())) {
      ThematicFullPageBackground(modifier = Modifier.fillMaxSize())
      AnimatedContent(
        targetState = searchActive && showSearchContent,
        transitionSpec = {
          if (reducedMotion) {
            fadeIn(tween(80)) togetherWith fadeOut(tween(70))
          } else if (targetState) {
            (slideInVertically(SonanceStageTokens.motion.springSnappy(false)) { it / 18 } +
              fadeIn(tween(200))) togetherWith
              fadeOut(tween(150))
          } else {
            fadeIn(tween(200)) togetherWith
              (slideOutVertically(tween(160)) { it / 20 } + fadeOut(tween(150)))
          }
        },
        label = "searchModeContent",
      ) { isSearchMode ->
        if (isSearchMode) {
          ActiveSearchModeContent(
            searchSource = searchSource,
            query = query.text,
            navController = navController,
            pureBlack = pureBlack,
            onQueryChange = { query = it },
            onSearch = onSearch,
            onDismiss = {
              searchActive = false
              focusManager.clearFocus(force = true)
              keyboardController?.hide()
            },
          )
        } else {
          SonanceDiscoveryContent(
            searchHistory = searchHistory,
            moodAndGenresList = moodAndGenresList,
            chartsPage = chartsPage,
            explorePage = explorePage,
            spotifyShelves = spotifyShelves,
            activeSongId = activeSongId,
            isPlaying = isPlaying,
            onSearch = onSearch,
            onNavigateToCategory = onNavigateToCategory,
            onNavigateRoute = { route -> navController.navigate(route) },
            onPlaySong = { song ->
              if (song.id == activeSongId) {
                playerConnection?.togglePlayPause()
              } else {
                playerConnection?.playQueue(YouTubeQueue(WatchEndpoint(videoId = song.id), song.toMediaMetadata()))
              }
            },
            onClearSearchHistory = {
              if (searchHistory.isNotEmpty()) {
                clearedHistorySnapshot = searchHistory
                coroutineScope.launch(Dispatchers.IO) { database.query { clearSearchHistory() } }
              }
            },
            contentPadding =
              PaddingValues(
                start = SonanceStageTokens.spacing.screenHorizontal,
                end = SonanceStageTokens.spacing.screenHorizontal,
                top = 12.dp,
                bottom = bottomPadding + 16.dp,
              ),
            listState = discoveryListState,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }

      StageUndoBar(
        visible = clearedHistorySnapshot.isNotEmpty(),
        message = "${clearedHistorySnapshot.size} riwayat pencarian dihapus",
        onUndo = {
          val restore = clearedHistorySnapshot
          clearedHistorySnapshot = emptyList()
          coroutineScope.launch(Dispatchers.IO) {
            database.query {
              restore.forEach { entry -> insert(SearchHistory(query = entry.query)) }
            }
          }
        },
        onDismiss = { clearedHistorySnapshot = emptyList() },
        modifier =
          Modifier
            .align(Alignment.BottomCenter)
            .padding(start = 16.dp, end = 16.dp, bottom = bottomPadding + 14.dp),
      )
    }
  }

  SearchKeyboardLifecycleEffect(isPlayerExpanded = isPlayerExpanded)
}

@Composable
private fun SearchNavigationEffects(
  navController: NavController,
  discoveryListState: androidx.compose.foundation.lazy.LazyListState,
  searchActive: Boolean,
  onResetSearch: () -> Unit,
  onShowContentChange: (Boolean) -> Unit,
) {
  val backStackEntry by navController.currentBackStackEntryAsState()
  val resetToDiscovery =
    backStackEntry?.savedStateHandle?.getStateFlow("resetToDiscovery", false)?.collectAsState()
  val scrollToTop =
    backStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)?.collectAsState()

  LaunchedEffect(resetToDiscovery?.value, scrollToTop?.value) {
    if (resetToDiscovery?.value == true || scrollToTop?.value == true) {
      if (resetToDiscovery?.value == true) onResetSearch()
      discoveryListState.animateScrollToItem(0)
      backStackEntry?.savedStateHandle?.set("resetToDiscovery", false)
      backStackEntry?.savedStateHandle?.set("scrollToTop", false)
    }
  }

  LaunchedEffect(searchActive) {
    if (searchActive) {
      delay(60)
      onShowContentChange(true)
    } else {
      onShowContentChange(false)
    }
  }
}

@Composable
private fun rememberVoiceSearchLauncher(onRecognized: (String) -> Unit) =
  rememberLauncherForActivityResult(contract = ActivityResultContracts.StartActivityForResult()) {
    result ->
    if (result.resultCode == Activity.RESULT_OK) {
      val spokenText =
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
      if (!spokenText.isNullOrBlank()) {
        onRecognized(spokenText)
      }
    }
  }

@Composable
private fun rememberSearchSubmitHandler(
  navController: NavController,
  playerConnection: vex.sonance.app.playback.PlayerConnection?,
  onDeactivate: () -> Unit,
  onRecordHistory: (String) -> Unit,
): (String) -> Unit = remember {
  { searchQuery ->
    if (searchQuery.isNotEmpty()) {
      onDeactivate()
      when (val parsedUrl = YouTubeUrlParser.parse(searchQuery)) {
        is YouTubeUrlParser.ParsedUrl.Video ->
          playerConnection?.playQueue(YouTubeQueue(WatchEndpoint(videoId = parsedUrl.id)))
        is YouTubeUrlParser.ParsedUrl.Artist -> navController.navigate("artist/${parsedUrl.id}")
        null -> navController.navigate("search/${URLEncoder.encode(searchQuery, "UTF-8")}")
      }
      onRecordHistory(searchQuery)
    }
  }
}

@Composable
private fun SearchTopBar(
  query: TextFieldValue,
  searchActive: Boolean,
  searchSource: SearchSource,
  reducedMotion: Boolean,
  focusRequester: FocusRequester,
  onQueryChange: (TextFieldValue) -> Unit,
  onActivateSearch: () -> Unit,
  onDeactivateSearch: () -> Unit,
  onSubmitSearch: () -> Unit,
  onClearQuery: () -> Unit,
  onVoiceSearchClick: () -> Unit,
  onToggleSearchSource: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val barBorderColor by
    animateColorAsState(
      targetValue = if (searchActive) colors.accent else colors.borderStrong,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "searchBarBorderColor",
    )
  val barBorderWidth by
    animateDpAsState(
      targetValue = if (searchActive) 1.8.dp else 1.dp,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "searchBarBorderWidth",
    )

  Column(
    modifier = Modifier.fillMaxWidth().padding(top = statusBarTop + 6.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    AnimatedVisibility(
      visible = !searchActive,
      enter =
        if (reducedMotion) EnterTransition.None
        else expandVertically(SonanceStageTokens.motion.springSnappy(false)) + fadeIn(tween(180)),
      exit =
        if (reducedMotion) ExitTransition.None
        else shrinkVertically(SonanceStageTokens.motion.springSnappy(false)) + fadeOut(tween(140)),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = "Eksplorasi Musik",
          style = SonanceStageTokens.type.stageDisplay,
          color = colors.inkPrimary,
        )
        Text(
          text = "Temukan lagu, artis, tangga lagu, rilis baru, dan suasana favorit",
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
        )
      }
    }

    val glassConfig = LocalGlassEffectConfig.current
    val requestedGlass = glassConfig.isEnabledFor(GlassComponent.CONTROLS) && isGlassSupported()
    val staticBackdrop = if (requestedGlass) LocalStaticGlassBackdrop.current else null
    val screenBackdrop =
      if (requestedGlass && staticBackdrop == null) {
        LocalScreenBackdrop.current ?: LocalAppBackdrop.current
      } else {
        null
      }
    val useStaticGlass = staticBackdrop != null
    val useGlass = useStaticGlass || screenBackdrop != null
    val searchShape = (SonanceStageTokens.shapes.sleeve as? CornerBasedShape) ?: RoundedCornerShape(14.dp)
    val glassTint =
      if (useStaticGlass) {
        glassResolvedSurfaceTint(glassConfig, !colors.isDark)
      } else {
        Color.Transparent
      }

    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 4.dp)
          .height(54.dp)
          .then(
            if (staticBackdrop != null) {
              Modifier.clip(SonanceStageTokens.shapes.sleeve).staticBlurredGlass(staticBackdrop, glassTint)
            } else if (screenBackdrop != null) {
              Modifier.liquidGlass(
                config = glassConfig,
                shape = searchShape,
                applyEdgeEffects = true,
                backdrop = screenBackdrop,
              ).clip(SonanceStageTokens.shapes.sleeve)
            } else {
              Modifier.clip(SonanceStageTokens.shapes.sleeve)
            }
          )
          .then(
            if (!useGlass) Modifier.background(colors.elevated, SonanceStageTokens.shapes.sleeve)
            else Modifier
          )
          .then(
            if (!useGlass || useStaticGlass || searchActive) {
              Modifier.border(
                barBorderWidth,
                barBorderColor,
                SonanceStageTokens.shapes.sleeve,
              )
            } else {
              Modifier
            }
          )
          .clickable(onClick = onActivateSearch)
          .padding(horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      AnimatedContent(
        targetState = searchActive,
        transitionSpec = {
          if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None
          else (scaleIn(initialScale = 0.82f, animationSpec = tween(170)) + fadeIn(tween(150))) togetherWith
            (scaleOut(targetScale = 0.82f, animationSpec = tween(130)) + fadeOut(tween(120)))
        },
        label = "searchLeadingIcon",
      ) { isActive ->
        if (isActive) {
          StageKeyButton(
            contentDescription = stringResource(R.string.dismiss),
            onClick = onDeactivateSearch,
            size = 38.dp,
            shape = SonanceStageTokens.shapes.control,
          ) {
            Icon(
              painter = painterResource(R.drawable.arrow_back),
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          }
        } else {
          Box(
            modifier =
              Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(colors.accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              painter = painterResource(R.drawable.search),
              contentDescription = null,
              tint = colors.accent,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      Box(
        modifier = Modifier.weight(1f),
        contentAlignment = Alignment.CenterStart,
      ) {
        if (query.text.isEmpty()) {
          Text(
            text =
              if (searchSource == SearchSource.ONLINE)
                "Cari trek, artis, album..."
              else stringResource(R.string.search_library),
            style = SonanceStageTokens.type.body,
            color = colors.inkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        BasicTextField(
          value = query,
          onValueChange = onQueryChange,
          modifier =
            Modifier
              .fillMaxWidth()
              .focusRequester(focusRequester)
              .onFocusChanged { if (it.isFocused) onActivateSearch() }
              .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyUp && keyEvent.key == Key.Escape) {
                  onDeactivateSearch()
                  true
                } else {
                  false
                }
              },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
          textStyle = SonanceStageTokens.type.body.copy(color = colors.inkPrimary),
          cursorBrush = SolidColor(colors.accent),
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        AnimatedContent(
          targetState = query.text.isNotEmpty(),
          transitionSpec = {
            if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None
            else (scaleIn(initialScale = 0.8f, animationSpec = tween(160)) + fadeIn(tween(150))) togetherWith
              (scaleOut(targetScale = 0.8f, animationSpec = tween(130)) + fadeOut(tween(120)))
          },
          label = "searchClearOrVoice",
        ) { hasText ->
          if (hasText) {
            StageKeyButton(
              contentDescription = "Clear",
              onClick = onClearQuery,
              size = 36.dp,
              shape = SonanceStageTokens.shapes.tag,
            ) {
              Icon(
                painter = painterResource(R.drawable.close),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            }
          } else {
            StageKeyButton(
              contentDescription = "Voice Search",
              onClick = onVoiceSearchClick,
              size = 36.dp,
              shape = SonanceStageTokens.shapes.tag,
            ) {
              Icon(
                painter = painterResource(R.drawable.mic),
                contentDescription = null,
                modifier = Modifier.size(17.dp),
              )
            }
          }
        }

        Surface(
          shape = SonanceStageTokens.shapes.tag,
          color = colors.accent.copy(alpha = 0.14f),
          onClick = onToggleSearchSource,
          modifier =
            Modifier.animateContentSize(SonanceStageTokens.motion.springSnappy(reducedMotion))
              .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
          AnimatedContent(
            targetState = searchSource,
            transitionSpec = {
              if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None
              else fadeIn(tween(160)) togetherWith fadeOut(tween(120))
            },
            label = "searchSourceBadge",
          ) { source ->
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                painter =
                  painterResource(
                    when (source) {
                      SearchSource.LOCAL -> R.drawable.library_music
                      SearchSource.ONLINE -> R.drawable.globe_search
                    }
                  ),
                contentDescription = "Search Source",
                tint = colors.accent,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = if (source == SearchSource.ONLINE) "Online" else "Lokal",
                style = SonanceStageTokens.type.microTag,
                color = colors.accent,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ActiveSearchModeContent(
  searchSource: SearchSource,
  query: String,
  navController: NavController,
  pureBlack: Boolean,
  onQueryChange: (TextFieldValue) -> Unit,
  onSearch: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  when (searchSource) {
    SearchSource.LOCAL ->
      LocalSearchScreen(
        query = query,
        navController = navController,
        onDismiss = onDismiss,
        pureBlack = pureBlack,
      )
    SearchSource.ONLINE ->
      OnlineSearchScreen(
        query = query,
        onQueryChange = onQueryChange,
        navController = navController,
        onSearch = onSearch,
        onDismiss = onDismiss,
        pureBlack = pureBlack,
      )
  }
}

@Composable
private fun SearchKeyboardLifecycleEffect(isPlayerExpanded: Boolean) {
  val lifecycleOwner = LocalLifecycleOwner.current
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current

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
        else -> Unit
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

private fun buildVoiceRecognitionIntent(): Intent =
  Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    putExtra(RecognizerIntent.EXTRA_PROMPT, "Bicara untuk mencari...")
  }

private fun resolveCategoryRoute(
  moodAndGenresList: List<MoodAndGenres>?,
  categoryTitle: String,
  keywords: List<String>,
  fallbackQuery: String,
): String {
  val allCategories = moodAndGenresList?.flatMap { it.items }.orEmpty()
  val matchingItem =
    allCategories.firstOrNull { item ->
      item.title.equals(categoryTitle, ignoreCase = true) ||
        item.title.contains(categoryTitle, ignoreCase = true) ||
        categoryTitle.contains(item.title, ignoreCase = true)
    }
      ?: allCategories.firstOrNull { item ->
        keywords.any { kw -> item.title.contains(kw, ignoreCase = true) }
      }

  return if (matchingItem != null) {
    "youtube_browse/${matchingItem.endpoint.browseId}?params=${matchingItem.endpoint.params}"
  } else {
    "search/${URLEncoder.encode(fallbackQuery, "UTF-8")}"
  }
}
