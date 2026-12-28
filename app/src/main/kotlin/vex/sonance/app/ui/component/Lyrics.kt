package vex.sonance.app.ui.component

import android.annotation.SuppressLint
import android.app.Activity
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.abs
import kotlin.math.max
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.LyricsAnimationStyle
import vex.sonance.app.db.entities.LyricsEntity.Companion.LYRICS_NOT_FOUND
import vex.sonance.app.lyrics.LyricsEntry
import vex.sonance.app.lyrics.LyricsTranslationHelper
import vex.sonance.app.lyrics.LyricsUtils.findCurrentLineIndex
import vex.sonance.app.lyrics.LyricsUtils.parseLyrics
import vex.sonance.app.ui.component.shimmer.ShimmerHost
import vex.sonance.app.ui.component.shimmer.TextPlaceholder
import vex.sonance.app.ui.lyricsvideo.LyricVideoEditorDialog
import vex.sonance.app.ui.lyricsvideo.LyricsSharePayload
import vex.sonance.app.ui.screens.settings.LyricsPosition
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.utils.fadingEdge

/**
 * Displays synchronized or static lyrics for the active track, with romanization, AI translation
 * banners, multi-style word-level animations, and lyric-card sharing.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@SuppressLint("UnusedBoxWithConstraintsScope", "StringFormatInvalid")
@Composable
fun Lyrics(
  sliderPositionProvider: () -> Long? = { null },
  modifier: Modifier = Modifier,
  showLyrics: Boolean,
  compact: Boolean = false,
  livePositionProvider: (() -> Long)? = null,
) {
  val playerConnection = LocalPlayerConnection.current ?: return
  val currentSliderPositionProvider by rememberUpdatedState(sliderPositionProvider)
  val currentLivePositionProvider by rememberUpdatedState(livePositionProvider)
  val database = LocalDatabase.current
  val density = LocalDensity.current
  val context = LocalContext.current
  val windowInfo = LocalWindowInfo.current
  val isGuest = LocalListenTogetherManager.current?.isGuestPlaybackRestricted == true
  val scope = rememberCoroutineScope()

  val prefs = rememberLyricsDisplayPrefs()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val lyricsEntity by playerConnection.currentLyrics.collectAsState(initial = null)
  val currentSong by playerConnection.currentSong.collectAsState(initial = null)
  val lyrics = remember(lyricsEntity) { lyricsEntity?.lyrics?.trim() }

  val currentSongRomanize = currentSong?.song?.romanizeLyrics ?: true
  val parsedLines = remember(lyrics) { lyrics?.let(::parseLyrics).orEmpty() }
  val isSynced = remember(parsedLines) { parsedLines.any { it.time > 0L } }
  val lines =
    remember(lyrics, parsedLines, scope, currentSongRomanize, prefs.romanization) {
      buildRomanizedLyricsEntries(
        lyrics = lyrics,
        parsedLines = parsedLines,
        scope = scope,
        songRomanizeEnabled = currentSongRomanize,
        prefs = prefs.romanization,
      )
    }

  val translationStatus by LyricsTranslationHelper.status.collectAsState()
  val hasActiveTranslations by LyricsTranslationHelper.hasActiveTranslations.collectAsState()
  var showTranslationBanner by remember { mutableStateOf(false) }

  LyricsTranslationEffects(
    mediaId = mediaMetadata?.id,
    songId = currentSong?.id ?: "",
    showLyrics = showLyrics,
    lines = lines,
    lyricsEntity = lyricsEntity,
    translationPrefs = prefs.translation,
    translationStatus = translationStatus,
    scope = scope,
    context = context,
    database = database,
    onBannerVisibilityChange = { showTranslationBanner = it },
  )

  val stageColors = SonanceStageTokens.colors
  val expressiveAccent = if (stageColors.isDark) Color.White else stageColors.accent
  val textColor = if (stageColors.isDark) Color.White else stageColors.inkPrimary

  var currentLineIndex by remember { mutableIntStateOf(-1) }
  var currentPlaybackPosition by remember { mutableLongStateOf(0L) }
  var deferredCurrentLineIndex by rememberSaveable { mutableIntStateOf(0) }
  var previousLineIndex by rememberSaveable { mutableIntStateOf(0) }
  var lastPreviewTime by rememberSaveable { mutableLongStateOf(0L) }
  var isSeeking by remember { mutableStateOf(false) }
  var initialScrollDone by rememberSaveable { mutableStateOf(false) }
  var shouldScrollToFirstLine by rememberSaveable { mutableStateOf(true) }
  var isAppMinimized by rememberSaveable { mutableStateOf(false) }

  var showProgressDialog by remember { mutableStateOf(false) }
  var showShareDialog by remember { mutableStateOf(false) }
  var shareDialogData by remember { mutableStateOf<Triple<String, String, String>?>(null) }
  var shareVideoPayload by remember { mutableStateOf<LyricsSharePayload?>(null) }
  var showColorPickerDialog by remember { mutableStateOf(false) }
  var showVideoEditorDialog by remember { mutableStateOf(false) }
  var previewBackgroundColor by remember { mutableStateOf(Color(0xFF242424)) }
  var previewTextColor by remember { mutableStateOf(Color.White) }
  var previewSecondaryTextColor by remember { mutableStateOf(Color.White.copy(alpha = 0.7f)) }

  var isSelectionModeActive by rememberSaveable { mutableStateOf(false) }
  val selectedIndices = remember { mutableStateListOf<Int>() }
  var showMaxSelectionToast by remember { mutableStateOf(false) }
  val maxSelectionLimit = 20

  val isLyricsProviderShown =
    !compact &&
      lyricsEntity?.provider != null &&
      lyricsEntity?.provider != "Unknown" &&
      !isSelectionModeActive

  val lazyListState = rememberLazyListState()
  var isAutoScrollEnabled by rememberSaveable { mutableStateOf(true) }
  var lastManualScrollTime by remember { mutableLongStateOf(0L) }

  LaunchedEffect(
    isAutoScrollEnabled,
    isSynced,
    isSelectionModeActive,
    showLyrics,
    lazyListState.isScrollInProgress,
    lastManualScrollTime,
  ) {
    if (
      !isAutoScrollEnabled &&
        isSynced &&
        !isSelectionModeActive &&
        showLyrics &&
        !lazyListState.isScrollInProgress
    ) {
      delay(4000)
      lastPreviewTime = 0L
      isAutoScrollEnabled = true
    }
  }

  BackHandler(enabled = isSelectionModeActive) {
    isSelectionModeActive = false
    selectedIndices.clear()
  }

  LaunchedEffect(showMaxSelectionToast) {
    if (showMaxSelectionToast) {
      Toast.makeText(
          context,
          context.getString(R.string.max_selection_limit, maxSelectionLimit),
          Toast.LENGTH_SHORT,
        )
        .show()
      showMaxSelectionToast = false
    }
  }

  DisposableEffect(showLyrics) {
    val activity = context as? Activity
    if (showLyrics) {
      activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_STOP -> {
          if (lazyListState.layoutInfo.visibleItemsInfo.any { it.index == currentLineIndex }) {
            initialScrollDone = false
          }
          isAppMinimized = true
        }
        Lifecycle.Event.ON_START -> isAppMinimized = false
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(mediaMetadata?.id, lines) {
    isSelectionModeActive = false
    selectedIndices.clear()
    isAutoScrollEnabled = true
    initialScrollDone = false
    shouldScrollToFirstLine = true
    previousLineIndex = -1
  }

  LaunchedEffect(lyrics, isSynced, isPlaying, isAppMinimized) {
    if (!isSynced) {
      currentLineIndex = -1
      return@LaunchedEffect
    }
    fun syncCurrentLine(sliderPos: Long? = currentSliderPositionProvider(), livePos: Long? = currentLivePositionProvider?.invoke()) {
      isSeeking = sliderPos != null
      val position = sliderPos ?: livePos ?: playerConnection.player.currentPosition
      currentPlaybackPosition = position
      val lyricsOffset = currentSong?.song?.lyricsOffset ?: 0
      currentLineIndex = findCurrentLineIndex(lines, position + lyricsOffset)
    }

    syncCurrentLine()
    if (isAppMinimized) return@LaunchedEffect

    if (isPlaying) {
      while (isActive) {
        withFrameMillis {}
        syncCurrentLine()
      }
    } else {
      snapshotFlow {
        currentSliderPositionProvider() to currentLivePositionProvider?.invoke()
      }.collect { (sliderPos, livePos) ->
        syncCurrentLine(sliderPos = sliderPos, livePos = livePos)
      }
    }
  }

  LaunchedEffect(isSeeking, lastPreviewTime) {
    if (isSeeking) {
      lastPreviewTime = 0L
    } else if (lastPreviewTime != 0L) {
      delay(LyricsPreviewTime)
      lastPreviewTime = 0L
    }
  }

  LaunchedEffect(currentLineIndex, lastPreviewTime, initialScrollDone, isAutoScrollEnabled) {
    if (!isSynced) return@LaunchedEffect
    if (isAutoScrollEnabled) {
      if ((currentLineIndex == 0 && shouldScrollToFirstLine) || !initialScrollDone) {
        shouldScrollToFirstLine = false
        lazyListState.smoothScrollLyricsTo(
          targetIndex = max(0, currentLineIndex),
          compact = compact,
          isLyricsProviderShown = isLyricsProviderShown,
        )
        if (!isAppMinimized) initialScrollDone = true
      } else if (currentLineIndex != -1) {
        deferredCurrentLineIndex = currentLineIndex
        if (isSeeking) {
          lazyListState.smoothScrollLyricsTo(
            targetIndex = max(0, currentLineIndex),
            compact = compact,
            isLyricsProviderShown = isLyricsProviderShown,
          )
        } else if (
          (lastPreviewTime == 0L || currentLineIndex != previousLineIndex) &&
            prefs.autoScroll &&
            currentLineIndex != previousLineIndex
        ) {
          lazyListState.smoothScrollLyricsTo(
            targetIndex = currentLineIndex,
            compact = compact,
            isLyricsProviderShown = isLyricsProviderShown,
          )
        }
      }
    }
    if (currentLineIndex > 0) shouldScrollToFirstLine = true
    previousLineIndex = currentLineIndex
  }

  val nestedScrollConnection =
    rememberLyricsNestedScrollConnection(
      isSelectionModeActive = { isSelectionModeActive },
      onUserScrollStarted = {
        isAutoScrollEnabled = false
        lastManualScrollTime = System.currentTimeMillis()
      },
      onPreviewInteraction = { lastPreviewTime = System.currentTimeMillis() },
    )

  fun handleLineClick(index: Int, item: LyricsEntry) {
    val isSelected = selectedIndices.contains(index)
    if (isSelectionModeActive) {
      if (isSelected) {
        selectedIndices.remove(index)
        if (selectedIndices.isEmpty()) isSelectionModeActive = false
      } else if (selectedIndices.size < maxSelectionLimit) {
        selectedIndices.add(index)
      } else {
        showMaxSelectionToast = true
      }
    } else if (isSynced && prefs.clickToSeek && !isGuest) {
      val lyricsOffset = currentSong?.song?.lyricsOffset ?: 0
      playerConnection.seekTo((item.time - lyricsOffset).coerceAtLeast(0))
      scope.launch { lazyListState.jumpAndCenterLyricsLine(index) }
      lastPreviewTime = 0L
    }
  }

  fun handleLineLongClick(index: Int) {
    val isSelected = selectedIndices.contains(index)
    when {
      !isSelectionModeActive -> {
        isSelectionModeActive = true
        selectedIndices.add(index)
      }
      !isSelected && selectedIndices.size < maxSelectionLimit -> selectedIndices.add(index)
      !isSelected -> showMaxSelectionToast = true
    }
  }

  BoxWithConstraints(
    contentAlignment = Alignment.TopCenter,
    modifier = modifier.fillMaxSize().padding(bottom = 12.dp),
  ) {
    LyricsTranslationBanner(
      visible = !compact && showTranslationBanner,
      translationStatus = translationStatus,
    )

    if (lyrics == LYRICS_NOT_FOUND && !compact) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
          text = stringResource(R.string.lyrics_not_found),
          fontSize = 20.sp,
          color = MaterialTheme.colorScheme.secondary,
          textAlign = TextAlign.Center,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.alpha(0.5f),
        )
      }
    } else if (!compact || isSynced) {
      LazyColumn(
        state = lazyListState,
        userScrollEnabled = !compact,
        contentPadding =
          if (compact) {
            PaddingValues(bottom = maxHeight)
          } else {
            WindowInsets.systemBars
              .only(WindowInsetsSides.Top)
              .add(WindowInsets(top = maxHeight / 3, bottom = maxHeight / 2))
              .asPaddingValues()
          },
        modifier =
          Modifier.then(
              if (compact) Modifier.fadingEdge(bottom = 64.dp)
              else Modifier.fadingEdge(vertical = 64.dp)
            )
            .nestedScroll(nestedScrollConnection),
      ) {
        val displayedCurrentLineIndex =
          when {
            !isAutoScrollEnabled -> currentLineIndex
            isSeeking || isSelectionModeActive -> deferredCurrentLineIndex
            else -> currentLineIndex
          }

        if (isLyricsProviderShown) {
          item {
            Text(
              text = "Lyrics from ${lyricsEntity?.provider}",
              fontSize = 12.sp,
              color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
              fontWeight = FontWeight.Medium,
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
        }

        if (lyrics == null) {
          item { LyricsShimmerPlaceholder(prefs.textPosition) }
        } else {
          val lyricsOffset = currentSong?.song?.lyricsOffset?.toLong() ?: 0L
          val effectivePlaybackPosition = currentPlaybackPosition + lyricsOffset
          val showRomanized = currentSongRomanize && prefs.romanization.anyEnabled

          itemsIndexed(items = lines, key = { index, item -> "$index-${item.time}" }) { index, item
            ->
            val isSelected = selectedIndices.contains(index)
            val isCurrent = isLyricsLineActive(index, item, lines, displayedCurrentLineIndex)
            val distance = abs(index - displayedCurrentLineIndex)

            val nextEntryTime = remember(lines, index) { resolveNextLineTimeMs(lines, index) }

            when {
              prefs.animationStyle == LyricsAnimationStyle.echomusic_1 && isSynced -> {
                SonanceLyricsLine(
                  entry = item,
                  nextEntryTime = nextEntryTime,
                  effectivePlaybackPosition = effectivePlaybackPosition,
                  isSynced = isSynced,
                  isActive = isCurrent,
                  isPlaying = isPlaying,
                  distanceFromCurrent = distance,
                  lyricsTextPosition = prefs.textPosition,
                  textColor = textColor,
                  showRomanized = showRomanized,
                  textSize = prefs.textSize,
                  lineSpacing = prefs.lineSpacing,
                  showTranslated = hasActiveTranslations,
                  isAutoScrollActive = isAutoScrollEnabled,
                  isSelectionModeActive = isSelectionModeActive,
                  isSelected = isSelected,
                  expressiveAccent = expressiveAccent,
                  onClick = { handleLineClick(index, item) },
                  onLongClick = { handleLineLongClick(index) },
                )
              }
              prefs.animationStyle == LyricsAnimationStyle.METRO_LYRICS -> {
                MetroLyricsLine(
                  entry = item,
                  nextEntryTime = nextEntryTime,
                  effectivePlaybackPosition = effectivePlaybackPosition,
                  lyricsOffset = lyricsOffset,
                  isSynced = isSynced,
                  isActive = isCurrent,
                  distanceFromCurrent = distance,
                  lyricsTextPosition = prefs.textPosition,
                  textColor = textColor,
                  showRomanized = showRomanized,
                  showTranslated = hasActiveTranslations,
                  isAutoScrollActive = isAutoScrollEnabled,
                  isSelectionModeActive = isSelectionModeActive,
                  isSelected = isSelected,
                  expressiveAccent = expressiveAccent,
                  lyricsTextSize = prefs.textSize,
                  lyricsLineSpacing = prefs.lineSpacing,
                  onClick = { handleLineClick(index, item) },
                  onLongClick = { handleLineLongClick(index) },
                )
              }
              else -> {
                StandardLyricsLineItem(
                  index = index,
                  item = item,
                  lines = lines,
                  displayedCurrentLineIndex = displayedCurrentLineIndex,
                  currentLineIndex = currentLineIndex,
                  effectivePlaybackPosition = effectivePlaybackPosition,
                  currentPlaybackPosition = currentPlaybackPosition,
                  isSynced = isSynced,
                  isAutoScrollEnabled = isAutoScrollEnabled,
                  isPlaying = isPlaying,
                  isSelectionModeActive = isSelectionModeActive,
                  isSelected = isSelected,
                  isPrevSelected = selectedIndices.contains(index - 1),
                  isNextSelected = selectedIndices.contains(index + 1),
                  hasActiveTranslations = hasActiveTranslations,
                  prefs = prefs,
                  expressiveAccent = expressiveAccent,
                  onClick = { handleLineClick(index, item) },
                  onLongClick = { handleLineLongClick(index) },
                )
              }
            }
          }
        }
      }
    }

    LyricsBottomActionBar(
      showAutoScrollButton = !isAutoScrollEnabled && isSynced && !isSelectionModeActive,
      isSelectionModeActive = isSelectionModeActive,
      hasSelection = selectedIndices.isNotEmpty(),
      onResumeAutoScroll = {
        scope.launch {
          lazyListState.smoothScrollLyricsTo(
            targetIndex = currentLineIndex,
            compact = compact,
            isLyricsProviderShown = isLyricsProviderShown,
          )
        }
        isAutoScrollEnabled = true
      },
      onCancelSelection = {
        isSelectionModeActive = false
        selectedIndices.clear()
      },
      onShareSelected = {
        if (selectedIndices.isEmpty()) return@LyricsBottomActionBar
        val sortedIndices = selectedIndices.sorted().distinct()
        val selectedLyricsText =
          sortedIndices.mapNotNull { lines.getOrNull(it)?.text }.joinToString("\n")
        if (selectedLyricsText.isNotBlank()) {
          val resolvedTitle = mediaMetadata?.title ?: ""
          val resolvedArtists = mediaMetadata?.artists?.joinToString { it.name } ?: ""
          shareDialogData = Triple(selectedLyricsText, resolvedTitle, resolvedArtists)
          val songDurationMs =
            mediaMetadata?.duration?.takeIf { it > 0 }?.let { it * 1000L }
              ?: runCatching { playerConnection.player.duration.coerceAtLeast(0L) }.getOrDefault(0L)
          val resolvedMediaId = mediaMetadata?.id
          shareVideoPayload =
            if (!resolvedMediaId.isNullOrBlank()) {
              LyricsSharePayload(
                mediaId = resolvedMediaId,
                songTitle = resolvedTitle,
                artistName = resolvedArtists,
                coverUrl = mediaMetadata?.thumbnailUrl,
                allLines = lines.toList(),
                selectedIndices = sortedIndices,
                isSynced = isSynced,
                lyricsOffsetMs = currentSong?.song?.lyricsOffset?.toLong() ?: 0L,
                anchorPlaybackPositionMs = currentPlaybackPosition.coerceAtLeast(0L),
                songDurationMs = songDurationMs,
                hasTranslations = hasActiveTranslations,
                romanizationAvailable = currentSongRomanize && prefs.romanization.anyEnabled,
              )
            } else {
              null
            }
          showShareDialog = true
        }
        isSelectionModeActive = false
        selectedIndices.clear()
      },
      modifier = Modifier.align(Alignment.BottomCenter),
    )

    if (showProgressDialog) {
      LyricsImageProgressDialog()
    }

    if (showShareDialog && shareDialogData != null) {
      val (lyricsText, songTitle, artists) = shareDialogData!!
      LyricsShareOptionDialog(
        lyricsText = lyricsText,
        songTitle = songTitle,
        artists = artists,
        mediaId = mediaMetadata?.id,
        context = context,
        onDismiss = { showShareDialog = false },
        onShareAsImage = {
          shareDialogData = Triple(lyricsText, songTitle, artists)
          showColorPickerDialog = true
          showShareDialog = false
        },
        onShareAsVideo =
          if (shareVideoPayload != null) {
            {
              showVideoEditorDialog = true
              showShareDialog = false
            }
          } else {
            null
          },
      )
    }

    if (showColorPickerDialog && shareDialogData != null) {
      val (lyricsText, songTitle, artists) = shareDialogData!!
      LyricsImageCustomizeDialog(
        lyricsText = lyricsText,
        songTitle = songTitle,
        artists = artists,
        mediaMetadata = mediaMetadata,
        lyricsTextPosition = prefs.textPosition,
        previewBackgroundColor = previewBackgroundColor,
        previewTextColor = previewTextColor,
        previewSecondaryTextColor = previewSecondaryTextColor,
        onBackgroundColorChange = { previewBackgroundColor = it },
        onTextColorChange = { previewTextColor = it },
        onSecondaryTextColorChange = { previewSecondaryTextColor = it },
        containerSize = windowInfo.containerSize,
        density = density,
        scope = scope,
        context = context,
        onDismiss = { showColorPickerDialog = false },
        onProgressChange = { showProgressDialog = it },
      )
    }

    if (showVideoEditorDialog && shareVideoPayload != null) {
      LyricVideoEditorDialog(
        payload = shareVideoPayload!!,
        playerConnection = playerConnection,
        onDismiss = { showVideoEditorDialog = false },
      )
    }
  }
}

@Composable
private fun LyricsShimmerPlaceholder(textPosition: LyricsPosition) {
  val alignment =
    when (textPosition) {
      LyricsPosition.LEFT -> Alignment.CenterStart
      LyricsPosition.CENTER -> Alignment.Center
      LyricsPosition.RIGHT -> Alignment.CenterEnd
    }
  ShimmerHost {
    repeat(10) {
      Box(
        contentAlignment = alignment,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
      ) {
        TextPlaceholder()
      }
    }
  }
}

val LyricsPreviewTime = 2.seconds
