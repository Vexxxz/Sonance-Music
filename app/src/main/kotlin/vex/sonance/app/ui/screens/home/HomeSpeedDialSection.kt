package vex.sonance.app.ui.screens.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.coroutines.launch
import vex.sonance.app.R
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.resolveStageCardSurface
import vex.sonance.app.ui.theme.stageCardSurface
import vex.sonance.app.ui.utils.resize
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem

/**
 * Responsive paged Speed Dial matrix: adapts columns across ultra-compact (<330dp), standard,
 * and wide (>=600dp) displays so quick-jump items stay readable and tactile at every width.
 */
@Composable
internal fun SpeedDialSection(
  items: List<YTItem>,
  isPlaying: Boolean,
  currentMediaId: String?,
  onItemClick: (YTItem) -> Unit,
  onItemLongClick: (YTItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (items.isEmpty()) return
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberHomeReducedMotion()
  val coroutineScope = rememberCoroutineScope()

  BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
    val columnsPerPage =
      when {
        maxWidth >= 600.dp -> 3
        maxWidth < 330.dp -> 1
        else -> 2
      }
    val rowsPerPage = 3
    val pageSize = columnsPerPage * rowsPerPage
    val pages = remember(items, pageSize) { items.chunked(pageSize) }
    val pagerState = rememberPagerState(pageCount = { pages.size })

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxWidth(),
        pageSpacing = 14.dp,
      ) { pageIndex ->
        val pageItems = pages[pageIndex]
        val rows = pageItems.chunked(columnsPerPage)

        Column(
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = SonanceStageTokens.spacing.screenHorizontal),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          rows.forEach { rowItems ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              rowItems.forEach { item ->
                SpeedDialTile(
                  item = item,
                  isActive = item.id == currentMediaId,
                  isPlaying = isPlaying,
                  onClick = { onItemClick(item) },
                  onLongClick = { onItemLongClick(item) },
                  modifier = Modifier.weight(1f),
                )
              }
              repeat(columnsPerPage - rowItems.size) {
                Spacer(modifier = Modifier.weight(1f))
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SpeedDialTile(
  item: YTItem,
  isActive: Boolean,
  isPlaying: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberHomeReducedMotion()
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.965f
          isHovered -> 1.015f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "speedDialScale",
    )

  val surfaceSpec =
    resolveStageCardSurface(
      colors = colors,
      isActive = isActive,
      isHovered = isHovered,
      isFocused = isFocused,
    )

  val containerColor by
    animateColorAsState(
      targetValue = surfaceSpec.containerColor,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "speedDialBg",
    )

  val borderColor by
    animateColorAsState(
      targetValue = surfaceSpec.borderColor,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "speedDialBorder",
    )

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      modifier
        .height(48.dp)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(
          if (isFocused) {
            Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.row).padding(2.dp)
          } else {
            Modifier
          }
        )
        .stageCardSurface(
          spec =
            surfaceSpec.copy(
              borderWidth =
                if (isActive && surfaceSpec.borderWidth > 0.dp) 1.5.dp
                else surfaceSpec.borderWidth
            ),
          shape = SonanceStageTokens.shapes.row,
          animatedBg = containerColor,
          animatedBorderColor = borderColor,
        )
        .hoverable(interactionSource)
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
        .combinedClickable(
          interactionSource = interactionSource,
          indication = null,
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
          },
          onLongClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onLongClick()
          },
        ),
  ) {
    if (isActive) {
      Box(modifier = Modifier.width(4.dp).fillMaxHeight().background(colors.accent))
    }

    AsyncImage(
      model =
        ImageRequest.Builder(LocalContext.current)
          .data(item.thumbnail?.resize(200, 200))
          .crossfade(!reducedMotion)
          .build(),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier
          .padding(start = 5.dp)
          .size(36.dp)
          .clip(SonanceStageTokens.shapes.control)
          .background(colors.tray),
    )

    Column(
      modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
      verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
      Text(
        text = item.title,
        style = SonanceStageTokens.type.labelStrong,
        color = if (isActive) colors.accent else colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      val subtitle =
        when (item) {
          is SongItem -> item.artists.joinToString(", ") { it.name }
          is AlbumItem -> item.artists?.joinToString(", ") { it.name }.orEmpty()
          is PlaylistItem -> item.author?.name.orEmpty()
          is ArtistItem -> "Artis"
        }
      if (subtitle.isNotBlank()) {
        Text(
          text = subtitle,
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    if (isActive) {
      Icon(
        painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
        contentDescription = null,
        tint = colors.accent,
        modifier = Modifier.padding(end = 10.dp).size(16.dp),
      )
    }
  }
}
