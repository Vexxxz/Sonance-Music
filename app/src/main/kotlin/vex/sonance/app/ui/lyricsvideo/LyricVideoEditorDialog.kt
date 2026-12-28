package vex.sonance.app.ui.lyricsvideo

import android.graphics.Typeface
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.datastore.preferences.core.edit
import java.io.File
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import vex.sonance.app.R
import vex.sonance.app.constants.LyricVideoAspectRatioKey
import vex.sonance.app.constants.LyricVideoBackgroundStyleKey
import vex.sonance.app.constants.LyricVideoCardStyleKey
import vex.sonance.app.constants.LyricVideoExportPresetKey
import vex.sonance.app.constants.LyricVideoFontKey
import vex.sonance.app.constants.LyricVideoFontWeightKey
import vex.sonance.app.constants.LyricVideoScrubberStyleKey
import vex.sonance.app.constants.LyricVideoShowWatermarkKey
import vex.sonance.app.constants.LyricVideoTextAlignKey
import vex.sonance.app.constants.LyricVideoTextScaleKey
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.utils.dataStore
import vex.sonance.app.ui.component.LocalScreenBackdrop
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.backdrop.backdrops.rememberLayerBackdrop
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.StageSurfaceRole
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.ui.theme.resolveStageCardSurface
import vex.sonance.app.ui.theme.stageCardSurface

private enum class StudioDockTab {
  STYLE,
  FRAME,
  TEXT,
  OPTIONS,
}

private val BaseTextSwatches =
  listOf(
    0xFFFFFFFF.toInt(),
    0xFF121417.toInt(),
  )

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricVideoEditorDialog(
  payload: LyricsSharePayload,
  playerConnection: PlayerConnection?,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val colors = SonanceStageTokens.colors
  val exporter = remember(context) { LyricVideoExporter(context) }

  var startNudgeMs by remember(payload) { mutableLongStateOf(0L) }
  var endNudgeMs by remember(payload) { mutableLongStateOf(0L) }
  val clip =
    remember(payload, startNudgeMs, endNudgeMs) {
      LyricVideoClipBuilder.build(payload, startNudgeMs, endNudgeMs)
    }

  var config by remember {
    mutableStateOf(
      LyricVideoConfig(
        showTranslation = payload.hasTranslations,
        showRomanization = payload.romanizationAvailable,
      )
    )
  }

  LaunchedEffect(Unit) {
    val prefs = runCatching { context.dataStore.data.first() }.getOrNull() ?: return@LaunchedEffect
    fun <E : Enum<E>> parseEnum(raw: String?, values: Array<E>, fallback: E): E =
      values.firstOrNull { it.name == raw } ?: fallback
    config =
      config.copy(
        cardStyle = parseEnum(prefs[LyricVideoCardStyleKey], LyricVideoCardStyle.entries.toTypedArray(), config.cardStyle),
        aspectRatio = parseEnum(prefs[LyricVideoAspectRatioKey], LyricAspectRatio.entries.toTypedArray(), config.aspectRatio),
        exportPreset = parseEnum(prefs[LyricVideoExportPresetKey], LyricVideoExportPreset.entries.toTypedArray(), config.exportPreset),
        backgroundStyle = parseEnum(prefs[LyricVideoBackgroundStyleKey], LyricVideoBackgroundStyle.entries.toTypedArray(), config.backgroundStyle),
        font = parseEnum(prefs[LyricVideoFontKey], LyricVideoFont.entries.toTypedArray(), config.font),
        fontWeight = parseEnum(prefs[LyricVideoFontWeightKey], LyricVideoFontWeight.entries.toTypedArray(), config.fontWeight),
        textAlign = parseEnum(prefs[LyricVideoTextAlignKey], LyricTextAlign.entries.toTypedArray(), config.textAlign),
        textScale = parseEnum(prefs[LyricVideoTextScaleKey], LyricVideoTextScale.entries.toTypedArray(), config.textScale),
        scrubberStyle = parseEnum(prefs[LyricVideoScrubberStyleKey], LyricScrubberStyle.entries.toTypedArray(), config.scrubberStyle),
        showWatermark = prefs[LyricVideoShowWatermarkKey] ?: config.showWatermark,
      )
  }

  fun updateConfig(updated: LyricVideoConfig) {
    config = updated
    scope.launch {
      runCatching {
        context.dataStore.edit { prefs ->
          prefs[LyricVideoCardStyleKey] = updated.cardStyle.name
          prefs[LyricVideoAspectRatioKey] = updated.aspectRatio.name
          prefs[LyricVideoExportPresetKey] = updated.exportPreset.name
          prefs[LyricVideoBackgroundStyleKey] = updated.backgroundStyle.name
          prefs[LyricVideoFontKey] = updated.font.name
          prefs[LyricVideoFontWeightKey] = updated.fontWeight.name
          prefs[LyricVideoTextAlignKey] = updated.textAlign.name
          prefs[LyricVideoTextScaleKey] = updated.textScale.name
          prefs[LyricVideoScrubberStyleKey] = updated.scrubberStyle.name
          prefs[LyricVideoShowWatermarkKey] = updated.showWatermark
        }
      }
    }
  }

  var expandedTab by remember { mutableStateOf<StudioDockTab?>(StudioDockTab.STYLE) }
  var isPreviewPlaying by remember { mutableStateOf(true) }
  var previewTimeMs by remember { mutableLongStateOf(0L) }
  var showFontMenu by remember { mutableStateOf(false) }

  var assets by remember {
    mutableStateOf(
      LyricVideoRenderAssets(
        coverBitmap = null,
        blurredBgBitmap = null,
        customBgBitmap = null,
        paletteColors = emptyList(),
        typeface = Typeface.DEFAULT,
      )
    )
  }

  LaunchedEffect(clip.coverUrl, config.customBackgroundUri, config.font, config.fontWeight) {
    val resolvedTypeface = LyricVideoRenderer.resolveTypeface(context, config.font, config.fontWeight)
    if (
      assets.coverBitmap != null ||
        (clip.coverUrl.isNullOrBlank() && config.customBackgroundUri.isNullOrBlank())
    ) {
      assets = assets.copy(typeface = resolvedTypeface)
    }
    if (
      assets.coverBitmap == null ||
        (config.customBackgroundUri != null && assets.customBgBitmap == null) ||
        (config.customBackgroundUri == null && assets.customBgBitmap != null)
    ) {
      assets =
        LyricVideoRenderer.prepareAssets(
          context = context,
          coverUrl = clip.coverUrl,
          customBgUri = config.customBackgroundUri,
          font = config.font,
          fontWeight = config.fontWeight,
        )
    }
  }

  val streamFactory = remember(playerConnection) {
    playerConnection?.service?.createStreamDataSourceFactory()
  }

  var hasPreviewError by remember(clip.mediaId, clip.startMs, clip.endMs) { mutableStateOf(false) }

  val previewPlayer =
    remember(context, clip.mediaId, streamFactory) {
      val builder = ExoPlayer.Builder(context)
      if (streamFactory != null) {
        builder.setMediaSourceFactory(LyricVideoExporter.createMediaSourceFactory(streamFactory))
      }
      builder.build().apply {
        repeatMode = Player.REPEAT_MODE_ONE
        playWhenReady = true
      }
    }

  LaunchedEffect(previewPlayer, clip.mediaId, clip.startMs, clip.endMs) {
    hasPreviewError = false
    previewTimeMs = 0L
    previewPlayer.setMediaItem(LyricVideoExporter.buildAudioMediaItem(clip))
    previewPlayer.prepare()
    previewPlayer.seekTo(0L)
  }

  DisposableEffect(previewPlayer, playerConnection) {
    runCatching {
      if (playerConnection?.player?.isPlaying == true) {
        playerConnection.player.pause()
      }
    }
    val listener =
      object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
          hasPreviewError = true
        }
      }
    previewPlayer.addListener(listener)
    onDispose {
      previewPlayer.removeListener(listener)
      previewPlayer.release()
    }
  }

  LaunchedEffect(previewPlayer) { previewTimeMs = 0L }

  LaunchedEffect(isPreviewPlaying, previewPlayer, clip.durationMs, streamFactory, hasPreviewError) {
    previewPlayer.playWhenReady = isPreviewPlaying
    var lastFrameMs = 0L
    while (isActive) {
      val frameMs = withFrameMillis { it }
      if (isPreviewPlaying) {
        if (streamFactory != null && !hasPreviewError) {
          // Lock preview lyrics strictly to ExoPlayer audio position so buffering never races ahead
          if (previewPlayer.playbackState == Player.STATE_READY) {
            previewTimeMs = previewPlayer.currentPosition.coerceIn(0L, clip.durationMs)
          }
        } else {
          val delta = if (lastFrameMs == 0L) 16L else (frameMs - lastFrameMs).coerceIn(0L, 100L)
          previewTimeMs = (previewTimeMs + delta) % clip.durationMs
        }
      }
      lastFrameMs = frameMs
    }
  }

  var isExporting by remember { mutableStateOf(false) }
  var exportProgress by remember { mutableFloatStateOf(0f) }
  var cancelExportCallback by remember { mutableStateOf<(() -> Unit)?>(null) }
  var completedMp4File by remember { mutableStateOf<File?>(null) }
  var pendingSafFile by remember { mutableStateOf<File?>(null) }

  val customBgPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        config =
          config.copy(
            customBackgroundUri = uri.toString(),
            backgroundStyle = LyricVideoBackgroundStyle.BLUR,
          )
      }
    }

  val safLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")) { uri ->
      val source = pendingSafFile
      pendingSafFile = null
      if (uri != null && source != null) {
        scope.launch {
          runCatching { exporter.copyMp4ToDocumentUri(source, uri) }
            .onSuccess {
              Toast.makeText(context, R.string.lyric_video_saved_saf, Toast.LENGTH_SHORT).show()
            }
            .onFailure { err ->
              Toast.makeText(
                  context,
                  context.getString(R.string.lyric_video_export_failed, err.localizedMessage ?: ""),
                  Toast.LENGTH_SHORT,
                )
                .show()
            }
        }
      }
    }

  fun startVideoRender() {
    if (isExporting) return
    isPreviewPlaying = false
    isExporting = true
    exportProgress = 0f
    scope.launch {
      val exportAssets =
        if (assets.coverBitmap == null && !clip.coverUrl.isNullOrBlank()) {
          LyricVideoRenderer.prepareAssets(
            context = context,
            coverUrl = clip.coverUrl,
            customBgUri = config.customBackgroundUri,
            font = config.font,
            fontWeight = config.fontWeight,
          )
        } else {
          assets
        }
      val result =
        exporter.exportMp4(
          clip = clip,
          config = config,
          assets = exportAssets,
          streamDataSourceFactory = streamFactory,
          onProgress = { exportProgress = it },
          onHandleReady = { cancelExportCallback = it },
        )
      isExporting = false
      cancelExportCallback = null

      when (result) {
        is LyricVideoExportResult.Success -> completedMp4File = result.cachedFile
        is LyricVideoExportResult.Error -> {
          if (result.cause !is CancellationException) {
            Toast.makeText(
                context,
                context.getString(R.string.lyric_video_export_failed, result.message),
                Toast.LENGTH_LONG,
              )
              .show()
          }
        }
      }
    }
  }

  val editorBackdrop = rememberLayerBackdrop {
    drawRect(colors.canvas)
    drawContent()
  }

  Dialog(
    onDismissRequest = { if (!isExporting) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    CompositionLocalProvider(LocalScreenBackdrop provides editorBackdrop) {
      Surface(modifier = Modifier.fillMaxSize(), color = colors.canvas) {
        Box(modifier = Modifier.fillMaxSize()) {
          ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

          Column(
            modifier = Modifier.fillMaxSize().padding(WindowInsets.systemBars.asPaddingValues())
          ) {
            // 1. Top Studio Header
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              StageKeyButton(
                onClick = { if (!isExporting) onDismiss() },
                contentDescription = stringResource(R.string.cancel),
                size = 44.dp,
                shape = CircleShape,
              ) {
                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(20.dp))
              }

              Column(
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Text(
                  text = stringResource(R.string.lyric_video_editor),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = colors.inkPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                val secUnit = stringResource(R.string.lyric_video_sec_short)
                Text(
                  text =
                    "${formatMmSsTenth(clip.startMs)} \u00B7 ${formatSecTenth(clip.durationMs)} $secUnit",
                  fontFamily = FontFamily.Monospace,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Medium,
                  color = colors.inkSecondary,
                )
                val noticeText =
                  when {
                    clip.wasDurationCapped -> stringResource(R.string.lyric_video_capped_notice)
                    clip.wasBridged -> stringResource(R.string.lyric_video_bridged_notice)
                    !clip.isSynced -> stringResource(R.string.lyric_video_plain_notice)
                    else -> null
                  }
                if (noticeText != null) {
                  Text(
                    text = noticeText,
                    fontSize = 10.sp,
                    color = colors.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }

              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                StageKeyButton(
                  onClick = {
                    customBgPicker.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                  },
                  contentDescription = stringResource(R.string.lyric_video_pick_bg),
                  size = 44.dp,
                  selected = config.customBackgroundUri != null,
                  enabled = !isExporting,
                  shape = CircleShape,
                ) {
                  Icon(
                    Icons.Outlined.Image,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                  )
                }

                StageActionButton(
                  label = stringResource(R.string.lyric_video_create),
                  onClick = ::startVideoRender,
                  enabled = !isExporting,
                  tone = StageButtonTone.Primary,
                  shape = CircleShape,
                  minHeight = 44.dp,
                )
              }
            }

            // 2. Dominant Hero Live Preview Stage
            BoxWithConstraints(
              modifier =
                Modifier.fillMaxWidth()
                  .weight(1f)
                  .padding(horizontal = 18.dp, vertical = 6.dp),
              contentAlignment = Alignment.Center,
            ) {
              val boxRatio = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else 1f
              val sizeModifier =
                if (config.aspectRatio.ratio > boxRatio) {
                  Modifier.fillMaxWidth().aspectRatio(config.aspectRatio.ratio)
                } else {
                  Modifier.fillMaxHeight().aspectRatio(config.aspectRatio.ratio)
                }

              Box(
                modifier =
                  sizeModifier
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, colors.borderStrong, RoundedCornerShape(18.dp))
                    .clickable { isPreviewPlaying = !isPreviewPlaying },
              ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                  drawIntoCanvas { canvas ->
                    LyricVideoRenderer.drawFrame(
                      canvas = canvas.nativeCanvas,
                      width = size.width.roundToInt(),
                      height = size.height.roundToInt(),
                      relativeTimeMs = previewTimeMs,
                      config = config,
                      clip = clip,
                      assets = assets,
                    )
                  }
                }

                Box(modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)) {
                  StageKeyButton(
                    onClick = { isPreviewPlaying = !isPreviewPlaying },
                    contentDescription = if (isPreviewPlaying) "Pause" else "Play",
                    size = 44.dp,
                    shape = CircleShape,
                    containerColor = colors.dock.copy(alpha = 0.85f),
                  ) {
                    Icon(
                      imageVector = if (isPreviewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                      contentDescription = null,
                      modifier = Modifier.size(22.dp),
                    )
                  }
                }

                LinearProgressIndicator(
                  progress = {
                    (previewTimeMs.toFloat() / clip.durationMs.coerceAtLeast(1L).toFloat()).coerceIn(
                      0f,
                      1f,
                    )
                  },
                  color = colors.accent,
                  trackColor = Color.Transparent,
                  modifier = Modifier.fillMaxWidth().height(2.dp).align(Alignment.BottomCenter),
                )
              }
            }

            // 3. Single Collapsible Contextual Inspector Card (16dp surface, 1dp hairline border)
            AnimatedVisibility(
              visible = expandedTab != null,
              enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
              exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut(),
            ) {
              val activeInspectorTab = expandedTab ?: StudioDockTab.STYLE
              Column(
                modifier =
                  Modifier.fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.elevated)
                    .border(1.dp, colors.borderStrong, RoundedCornerShape(16.dp))
                    .heightIn(max = 248.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
              ) {
                AnimatedContent(
                  targetState = activeInspectorTab,
                  transitionSpec = { fadeIn() togetherWith fadeOut() },
                  label = "studioInspectorTab",
                ) { tab ->
                  when (tab) {
                    StudioDockTab.STYLE ->
                      StyleInspectorPanel(
                        config = config,
                        onConfigChange = ::updateConfig,
                      )

                    StudioDockTab.FRAME -> {
                      val naturalClip =
                        remember(payload, startNudgeMs) {
                          LyricVideoClipBuilder.build(payload, startNudgeMs, 0L)
                        }
                      val minClipDurationMs =
                        if (payload.songDurationMs in 1L..1_999L) 1_000L else 2_000L
                      val maxRemainingSongMs =
                        if (payload.songDurationMs > 0L) {
                          (payload.songDurationMs - clip.startMs).coerceAtLeast(minClipDurationMs)
                        } else {
                          naturalClip.durationMs + 30_000L
                        }
                      val maxDurationMs =
                        min(
                            LyricVideoClipBuilder.MAX_CLIP_DURATION_MS,
                            min(maxRemainingSongMs, max(naturalClip.durationMs + 20_000L, clip.durationMs)),
                          )
                          .coerceAtLeast(minClipDurationMs)
                      FrameInspectorPanel(
                        config = config,
                        clipStartMs = clip.startMs,
                        clipDurationMs = clip.durationMs,
                        minDurationMs = minClipDurationMs,
                        maxDurationMs = maxDurationMs,
                        hasStartNudge = startNudgeMs != 0L,
                        hasDurationNudge = endNudgeMs != 0L,
                        onConfigChange = ::updateConfig,
                        onNudge = { deltaMs ->
                          val nextNudge = startNudgeMs + deltaMs
                          val candidate =
                            LyricVideoClipBuilder.build(payload, nextNudge, endNudgeMs)
                          if (candidate.startMs != clip.startMs) {
                            startNudgeMs = nextNudge
                          }
                        },
                        onResetStart = { startNudgeMs = 0L },
                        onAdjustDuration = { deltaMs ->
                          val nextNudge = endNudgeMs + deltaMs
                          val candidate =
                            LyricVideoClipBuilder.build(payload, startNudgeMs, nextNudge)
                          if (candidate.endMs != clip.endMs) {
                            endNudgeMs = nextNudge
                          }
                        },
                        onSetDurationMs = { targetDurationMs ->
                          val targetNudge = targetDurationMs - naturalClip.durationMs
                          val candidate =
                            LyricVideoClipBuilder.build(payload, startNudgeMs, targetNudge)
                          endNudgeMs = candidate.durationMs - naturalClip.durationMs
                        },
                        onResetDuration = { endNudgeMs = 0L },
                      )
                    }

                    StudioDockTab.TEXT ->
                      TextInspectorPanel(
                        config = config,
                        paletteColors = assets.paletteColors,
                        showFontMenu = showFontMenu,
                        onShowFontMenu = { showFontMenu = it },
                        onConfigChange = ::updateConfig,
                      )

                    StudioDockTab.OPTIONS ->
                      OptionsInspectorPanel(
                        payload = payload,
                        config = config,
                        onPickCustomBg = {
                          customBgPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                          )
                        },
                        onConfigChange = ::updateConfig,
                      )
                  }
                }
              }
            }

            // 4. Bottom 4-Item Continuum Category Dock (Liquid Glass chrome surface)
            val dockSpec =
              resolveStageCardSurface(
                role = StageSurfaceRole.CHROME,
                baseColor = colors.dock,
                baseBorderColor = colors.borderStrong,
              )
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .padding(horizontal = 16.dp, vertical = 10.dp)
                  .stageCardSurface(dockSpec, CircleShape)
                  .padding(horizontal = 6.dp, vertical = 5.dp),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              val dockItems =
                listOf(
                  Triple(StudioDockTab.STYLE, Icons.Rounded.Palette, stringResource(R.string.lyric_video_style)),
                  Triple(StudioDockTab.FRAME, Icons.Rounded.AspectRatio, stringResource(R.string.lyric_video_tab_frame)),
                  Triple(StudioDockTab.TEXT, Icons.Rounded.TextFields, stringResource(R.string.lyric_video_tab_text)),
                  Triple(StudioDockTab.OPTIONS, Icons.Rounded.Tune, stringResource(R.string.lyric_video_tab_options)),
                )
              dockItems.forEach { (tab, icon, label) ->
                val isSelected = expandedTab == tab
                Column(
                  modifier =
                    Modifier.weight(1f)
                      .heightIn(min = 48.dp)
                      .clip(CircleShape)
                      .background(
                        if (isSelected) colors.accent.copy(alpha = 0.18f) else Color.Transparent
                      )
                      .clickable {
                        expandedTab = if (expandedTab == tab) null else tab
                      }
                      .padding(vertical = 6.dp, horizontal = 4.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.Center,
                ) {
                  Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isSelected) colors.accent else colors.inkSecondary,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = label,
                    fontSize = 11.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isSelected) colors.accent else colors.inkSecondary,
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
  }

  if (isExporting) {
    BasicAlertDialog(onDismissRequest = {}) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.elevated)
            .border(1.dp, colors.borderStrong, RoundedCornerShape(18.dp))
            .padding(22.dp)
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = stringResource(R.string.lyric_video_exporting),
            style = MaterialTheme.typography.titleMedium,
            color = colors.inkPrimary,
          )
          LinearProgressIndicator(
            progress = { exportProgress.coerceIn(0f, 1f) },
            color = colors.accent,
            modifier = Modifier.fillMaxWidth(),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "${(exportProgress * 100f).roundToInt()}%",
              fontFamily = FontFamily.Monospace,
              fontSize = 12.sp,
              color = colors.inkSecondary,
            )
            TextButton(onClick = { cancelExportCallback?.invoke() }) {
              Text(stringResource(R.string.cancel), color = colors.accent)
            }
          }
        }
      }
    }
  }

  val readyFile = completedMp4File
  if (readyFile != null) {
    BasicAlertDialog(onDismissRequest = { completedMp4File = null }) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.elevated)
            .border(1.dp, colors.borderStrong, RoundedCornerShape(18.dp))
            .padding(22.dp)
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = stringResource(R.string.lyric_video_ready),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.inkPrimary,
          )
          StageActionButton(
            label = stringResource(R.string.lyric_video_share),
            leadingIcon = Icons.Rounded.Share,
            onClick = {
              completedMp4File = null
              exporter.shareMp4File(readyFile)
            },
            tone = StageButtonTone.Primary,
            fillWidth = true,
            minHeight = 46.dp,
          )
          StageActionButton(
            label = stringResource(R.string.lyric_video_save),
            leadingIcon = Icons.Rounded.Download,
            onClick = {
              completedMp4File = null
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                scope.launch {
                  runCatching {
                      exporter.saveToGalleryMediaStore(
                        readyFile,
                        "sonance_${clip.songTitle}_${System.currentTimeMillis()}",
                      )
                    }
                    .onSuccess {
                      Toast.makeText(context, R.string.lyric_video_saved, Toast.LENGTH_SHORT).show()
                    }
                    .onFailure { err ->
                      Toast.makeText(
                          context,
                          context.getString(
                            R.string.lyric_video_export_failed,
                            err.localizedMessage ?: "",
                          ),
                          Toast.LENGTH_SHORT,
                        )
                        .show()
                    }
                }
              } else {
                pendingSafFile = readyFile
                safLauncher.launch("sonance_lyric_${System.currentTimeMillis()}.mp4")
              }
            },
            tone = StageButtonTone.Secondary,
            fillWidth = true,
            minHeight = 46.dp,
          )
          TextButton(
            onClick = { completedMp4File = null },
            modifier = Modifier.align(Alignment.End),
          ) {
            Text(stringResource(R.string.cancel), color = colors.inkSecondary)
          }
        }
      }
    }
  }
}

@Composable
private fun StyleInspectorPanel(
  config: LyricVideoConfig,
  onConfigChange: (LyricVideoConfig) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    InspectorLabel(stringResource(R.string.lyric_video_style))
    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      val styles =
        listOf(
          LyricVideoCardStyle.FOCUS to stringResource(R.string.lyric_video_style_focus),
          LyricVideoCardStyle.LYRICS to stringResource(R.string.lyric_video_style_lyrics),
          LyricVideoCardStyle.PLAYER_CARD to stringResource(R.string.lyric_video_style_player_card),
        )
      styles.forEach { (style, label) ->
        StudioChoiceChip(
          label = label,
          selected = config.cardStyle == style,
          onClick = { onConfigChange(config.copy(cardStyle = style)) },
          modifier = Modifier.weight(1f),
        )
      }
    }
    val styleHint =
      when (config.cardStyle) {
        LyricVideoCardStyle.FOCUS -> stringResource(R.string.lyric_video_style_focus_desc)
        LyricVideoCardStyle.LYRICS -> stringResource(R.string.lyric_video_style_lyrics_desc)
        LyricVideoCardStyle.PLAYER_CARD -> stringResource(R.string.lyric_video_style_card_desc)
      }
    Text(
      text = styleHint,
      fontSize = 12.sp,
      color = colors.inkSecondary,
    )
    AnimatedVisibility(visible = config.cardStyle == LyricVideoCardStyle.PLAYER_CARD) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        InspectorLabel(stringResource(R.string.lyric_video_bar_style))
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          val barOptions =
            listOf(
              LyricScrubberStyle.LINE to stringResource(R.string.lyric_video_bar_line),
              LyricScrubberStyle.WAVE to stringResource(R.string.lyric_video_bar_wave),
            )
          barOptions.forEach { (barStyle, label) ->
            StudioChoiceChip(
              label = label,
              selected = config.scrubberStyle == barStyle,
              onClick = { onConfigChange(config.copy(scrubberStyle = barStyle)) },
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun FrameInspectorPanel(
  config: LyricVideoConfig,
  clipStartMs: Long,
  clipDurationMs: Long,
  minDurationMs: Long,
  maxDurationMs: Long,
  hasStartNudge: Boolean,
  hasDurationNudge: Boolean,
  onConfigChange: (LyricVideoConfig) -> Unit,
  onNudge: (Long) -> Unit,
  onResetStart: () -> Unit,
  onAdjustDuration: (Long) -> Unit,
  onSetDurationMs: (Long) -> Unit,
  onResetDuration: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  var draggingDurationMs by remember(clipDurationMs) { mutableStateOf<Long?>(null) }
  val displayedDurationMs = draggingDurationMs ?: clipDurationMs
  val secUnit = stringResource(R.string.lyric_video_sec_short)

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    InspectorLabel(stringResource(R.string.lyric_video_ratio))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      LyricAspectRatio.entries.forEach { ratio ->
        StudioChoiceChip(
          label = ratio.label,
          selected = config.aspectRatio == ratio,
          onClick = { onConfigChange(config.copy(aspectRatio = ratio)) },
          modifier = Modifier.weight(1f),
        )
      }
    }

    InspectorLabel(stringResource(R.string.lyric_video_resolution))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      val presets =
        listOf(
          LyricVideoExportPreset.COMPACT_480P to "480p",
          LyricVideoExportPreset.BALANCED_720P to "720p",
          LyricVideoExportPreset.HD_1080P_30 to "1080p",
          LyricVideoExportPreset.ULTRA_1080P_60 to "1080p 60",
        )
      presets.forEach { (preset, label) ->
        StudioChoiceChip(
          label = label,
          selected = config.exportPreset == preset,
          onClick = { onConfigChange(config.copy(exportPreset = preset)) },
          modifier = Modifier.weight(1f),
        )
      }
    }
    val (resW, resH) = config.aspectRatio.dimensionsFor(config.exportPreset)
    val estSizeMb = estimateLyricVideoSizeMb(displayedDurationMs, config.exportPreset)
    Text(
      text =
        stringResource(
          R.string.lyric_video_size_estimate,
          resW,
          resH,
          config.exportPreset.frameRate,
          String.format(Locale.US, "%.1f", estSizeMb),
        ),
      fontFamily = FontFamily.Monospace,
      fontSize = 11.sp,
      color = colors.inkSecondary,
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          InspectorLabel(stringResource(R.string.lyric_video_start))
          Text(
            text =
              "${formatMmSsTenth(clipStartMs)} \u2192 ${formatMmSsTenth(clipStartMs + displayedDurationMs)}",
            fontFamily = FontFamily.Monospace,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.inkPrimary,
          )
        }
        if (hasStartNudge) {
          StudioChoiceChip(
            label = stringResource(R.string.lyric_video_reset),
            selected = false,
            onClick = onResetStart,
          )
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        StudioChoiceChip(
          label = stringResource(R.string.lyric_video_nudge_minus_1s),
          selected = false,
          onClick = { onNudge(-1_000L) },
          modifier = Modifier.weight(1f),
        )
        StudioChoiceChip(
          label = stringResource(R.string.lyric_video_nudge_minus_01s),
          selected = false,
          onClick = { onNudge(-100L) },
          modifier = Modifier.weight(1f),
        )
        StudioChoiceChip(
          label = stringResource(R.string.lyric_video_nudge_plus_01s),
          selected = false,
          onClick = { onNudge(100L) },
          modifier = Modifier.weight(1f),
        )
        StudioChoiceChip(
          label = stringResource(R.string.lyric_video_nudge_plus_1s),
          selected = false,
          onClick = { onNudge(1_000L) },
          modifier = Modifier.weight(1f),
        )
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          InspectorLabel(stringResource(R.string.lyric_video_music_duration))
          Text(
            text = "${formatSecTenth(displayedDurationMs)} $secUnit",
            fontFamily = FontFamily.Monospace,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.inkPrimary,
          )
        }
        if (hasDurationNudge) {
          StudioChoiceChip(
            label = stringResource(R.string.lyric_video_reset),
            selected = false,
            onClick = onResetDuration,
          )
        }
      }
      if (maxDurationMs > minDurationMs) {
        Slider(
          value = displayedDurationMs.toFloat().coerceIn(minDurationMs.toFloat(), maxDurationMs.toFloat()),
          onValueChange = { raw ->
            val snapped = ((raw / 100f).roundToLong() * 100L).coerceIn(minDurationMs, maxDurationMs)
            draggingDurationMs = snapped
          },
          onValueChangeFinished = {
            val target = draggingDurationMs
            draggingDurationMs = null
            if (target != null) {
              onSetDurationMs(target)
            }
          },
          valueRange = minDurationMs.toFloat()..maxDurationMs.toFloat(),
          modifier = Modifier.fillMaxWidth(),
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        StudioChoiceChip(
          label = stringResource(R.string.lyric_video_dur_minus_1),
          selected = false,
          onClick = { onAdjustDuration(-1_000L) },
          modifier = Modifier.weight(1f),
        )
        StudioChoiceChip(
          label = stringResource(R.string.lyric_video_dur_minus_01),
          selected = false,
          onClick = { onAdjustDuration(-100L) },
          modifier = Modifier.weight(1f),
        )
        StudioChoiceChip(
          label = stringResource(R.string.lyric_video_dur_plus_01),
          selected = false,
          onClick = { onAdjustDuration(100L) },
          modifier = Modifier.weight(1f),
        )
        StudioChoiceChip(
          label = stringResource(R.string.lyric_video_dur_plus_1),
          selected = false,
          onClick = { onAdjustDuration(1_000L) },
          modifier = Modifier.weight(1f),
        )
      }
    }

    InspectorLabel(stringResource(R.string.lyric_video_background))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      val bgOptions =
        listOf(
          LyricVideoBackgroundStyle.GLASS to stringResource(R.string.lyric_video_bg_glass),
          LyricVideoBackgroundStyle.SOLID to stringResource(R.string.player_background_solid),
          LyricVideoBackgroundStyle.BLUR to stringResource(R.string.player_background_blur),
          LyricVideoBackgroundStyle.GRADIENT to stringResource(R.string.gradient),
        )
      bgOptions.forEach { (bg, label) ->
        StudioChoiceChip(
          label = label,
          selected = config.backgroundStyle == bg,
          onClick = { onConfigChange(config.copy(backgroundStyle = bg)) },
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

private fun formatMmSsTenth(ms: Long): String {
  val clamped = ms.coerceAtLeast(0L)
  val tenthsTotal = (clamped + 50L) / 100L
  val totalSec = tenthsTotal / 10L
  val tenth = tenthsTotal % 10L
  return String.format(Locale.US, "%d:%02d.%d", totalSec / 60L, totalSec % 60L, tenth)
}

private fun formatSecTenth(ms: Long): String {
  val clamped = ms.coerceAtLeast(100L)
  val tenthsTotal = (clamped + 50L) / 100L
  return String.format(Locale.US, "%d.%d", tenthsTotal / 10L, tenthsTotal % 10L)
}

@Composable
private fun TextInspectorPanel(
  config: LyricVideoConfig,
  paletteColors: List<Int>,
  showFontMenu: Boolean,
  onShowFontMenu: (Boolean) -> Unit,
  onConfigChange: (LyricVideoConfig) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier =
            Modifier.heightIn(min = 44.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(colors.sleeve)
              .border(1.dp, colors.borderStrong, RoundedCornerShape(12.dp))
              .clickable { onShowFontMenu(true) }
              .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
          Text(
            text = config.font.label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = colors.inkPrimary,
          )
          Icon(
            Icons.Rounded.UnfoldMore,
            contentDescription = null,
            tint = colors.inkSecondary,
            modifier = Modifier.size(16.dp),
          )
        }
        DropdownMenu(expanded = showFontMenu, onDismissRequest = { onShowFontMenu(false) }) {
          LyricVideoFont.entries.forEach { font ->
            DropdownMenuItem(
              text = { Text(font.label) },
              onClick = {
                onConfigChange(config.copy(font = font))
                onShowFontMenu(false)
              },
            )
          }
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        LyricTextAlign.entries.forEach { align ->
          val icon =
            when (align) {
              LyricTextAlign.LEFT -> Icons.AutoMirrored.Rounded.FormatAlignLeft
              LyricTextAlign.CENTER -> Icons.Rounded.FormatAlignCenter
              LyricTextAlign.RIGHT -> Icons.AutoMirrored.Rounded.FormatAlignRight
            }
          val desc =
            when (align) {
              LyricTextAlign.LEFT -> stringResource(R.string.lyric_video_align_left)
              LyricTextAlign.CENTER -> stringResource(R.string.lyric_video_align_center)
              LyricTextAlign.RIGHT -> stringResource(R.string.lyric_video_align_right)
            }
          StageKeyButton(
            onClick = { onConfigChange(config.copy(textAlign = align)) },
            contentDescription = desc,
            size = 44.dp,
            selected = config.textAlign == align,
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
          }
        }
      }
    }

    InspectorLabel(stringResource(R.string.lyric_video_weight))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      val weights =
        listOf(
          LyricVideoFontWeight.REGULAR to stringResource(R.string.lyric_video_weight_regular),
          LyricVideoFontWeight.MEDIUM to stringResource(R.string.lyric_video_weight_medium),
          LyricVideoFontWeight.BOLD to stringResource(R.string.lyric_video_weight_bold),
          LyricVideoFontWeight.EXTRA_BOLD to stringResource(R.string.lyric_video_weight_extra_bold),
        )
      weights.forEach { (weight, label) ->
        StudioChoiceChip(
          label = label,
          selected = config.fontWeight == weight,
          onClick = { onConfigChange(config.copy(fontWeight = weight)) },
          modifier = Modifier.weight(1f),
        )
      }
    }

    InspectorLabel(stringResource(R.string.lyric_video_text_scale))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      val scales =
        listOf(
          LyricVideoTextScale.COMPACT to stringResource(R.string.lyric_video_size_small),
          LyricVideoTextScale.BALANCED to stringResource(R.string.lyric_video_size_medium),
          LyricVideoTextScale.LARGE to stringResource(R.string.lyric_video_size_large),
        )
      scales.forEach { (scale, label) ->
        StudioChoiceChip(
          label = label,
          selected = config.textScale == scale,
          onClick = { onConfigChange(config.copy(textScale = scale)) },
          modifier = Modifier.weight(1f),
        )
      }
    }

    InspectorLabel(stringResource(R.string.lyric_video_text_color))
    val swatches = remember(paletteColors) { (BaseTextSwatches + paletteColors).distinct() }
    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    ) {
      StudioChoiceChip(
        label = stringResource(R.string.lyric_video_auto),
        selected = config.activeTextColorOverride == null,
        onClick = { onConfigChange(config.copy(activeTextColorOverride = null)) },
      )
      swatches.forEach { argb ->
        val selected = config.activeTextColorOverride == argb
        Box(
          modifier =
            Modifier.size(44.dp)
              .clip(CircleShape)
              .clickable { onConfigChange(config.copy(activeTextColorOverride = argb)) },
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier =
              Modifier.size(32.dp)
                .clip(CircleShape)
                .background(Color(argb))
                .border(
                  width = if (selected) 2.5.dp else 1.dp,
                  color = if (selected) colors.accent else colors.borderStrong,
                  shape = CircleShape,
                )
          )
        }
      }
    }
  }
}

@Composable
private fun OptionsInspectorPanel(
  payload: LyricsSharePayload,
  config: LyricVideoConfig,
  onPickCustomBg: () -> Unit,
  onConfigChange: (LyricVideoConfig) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    if (payload.hasTranslations) {
      StudioSwitchRow(
        label = stringResource(R.string.lyric_video_translation),
        checked = config.showTranslation,
        onCheckedChange = { onConfigChange(config.copy(showTranslation = it)) },
      )
    }
    if (payload.romanizationAvailable) {
      StudioSwitchRow(
        label = stringResource(R.string.lyric_video_romanization),
        checked = config.showRomanization,
        onCheckedChange = { onConfigChange(config.copy(showRomanization = it)) },
      )
    }
    StudioSwitchRow(
      label = stringResource(R.string.lyric_video_watermark),
      checked = config.showWatermark,
      onCheckedChange = { onConfigChange(config.copy(showWatermark = it)) },
    )
    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      StageActionButton(
        label = stringResource(R.string.lyric_video_change_bg),
        onClick = onPickCustomBg,
        tone = StageButtonTone.Secondary,
        fillWidth = true,
        minHeight = 44.dp,
        modifier = Modifier.weight(1f),
      )
      if (config.customBackgroundUri != null) {
        StageActionButton(
          label = stringResource(R.string.lyric_video_reset_bg),
          onClick = { onConfigChange(config.copy(customBackgroundUri = null)) },
          tone = StageButtonTone.Ghost,
          fillWidth = true,
          minHeight = 44.dp,
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun InspectorLabel(text: String) {
  Text(
    text = text,
    fontSize = 11.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = 0.4.sp,
    color = SonanceStageTokens.colors.inkSecondary,
  )
}

@Composable
private fun StudioChoiceChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val shape = RoundedCornerShape(12.dp)
  Box(
    modifier =
      modifier
        .heightIn(min = 44.dp)
        .clip(shape)
        .background(if (selected) colors.accent else colors.sleeve)
        .border(
          width = 1.dp,
          color = if (selected) colors.accent else colors.borderStrong,
          shape = shape,
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 10.dp, vertical = 8.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      color = if (selected) colors.onAccent else colors.inkPrimary,
      fontSize = 12.sp,
      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
      textAlign = TextAlign.Center,
      maxLines = 2,
      lineHeight = 14.sp,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun StudioSwitchRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Row(
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(text = label, color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}
