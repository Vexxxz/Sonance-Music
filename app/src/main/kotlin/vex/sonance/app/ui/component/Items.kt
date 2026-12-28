package vex.sonance.app.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.offline.Download.STATE_COMPLETED
import androidx.media3.exoplayer.offline.Download.STATE_DOWNLOADING
import androidx.media3.exoplayer.offline.Download.STATE_QUEUED
import vex.sonance.app.R
import vex.sonance.app.constants.GridItemSize
import vex.sonance.app.constants.GridItemsSizeKey
import vex.sonance.app.constants.GridThumbnailHeight
import vex.sonance.app.constants.ListItemHeight
import vex.sonance.app.constants.ListThumbnailSize
import vex.sonance.app.constants.SmallGridThumbnailHeight
import vex.sonance.app.constants.SonanceCardStyle
import vex.sonance.app.ui.theme.LocalSonanceCardStyle
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.ui.theme.resolveStageCardSurface
import vex.sonance.app.ui.theme.stageCardSurface
import vex.sonance.app.utils.rememberEnumPreference

const val ActiveBoxAlpha = 0.6f

@Composable
fun currentGridThumbnailHeight(): Dp {
  val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)
  return if (gridItemSize == GridItemSize.BIG) GridThumbnailHeight else SmallGridThumbnailHeight
}

@Composable
inline fun ListItem(
  modifier: Modifier = Modifier,
  title: String,
  noinline subtitle: (@Composable RowScope.() -> Unit)? = null,
  thumbnailContent: @Composable () -> Unit,
  trailingContent: @Composable RowScope.() -> Unit = {},
  isSelected: Boolean? = false,
  isActive: Boolean = false,
  isAvailable: Boolean = true,
  shape: Shape = RectangleShape,
  drawHighlight: Boolean = true,
  horizontalPadding: Dp = 16.dp,
  color: Color = Color.Unspecified,
  verticalPadding: Dp = 3.dp,
  border: BorderStroke? = null,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val resolvedShape = if (shape == RectangleShape) SonanceStageTokens.shapes.row else shape
  val surfaceSpec =
    resolveStageCardSurface(
      colors = colors,
      baseColor = if (color != Color.Unspecified) color else colors.sleeve,
      isActive = isActive,
      isSelected = isSelected == true && drawHighlight,
    )
  val bgColor by
    animateColorAsState(
      targetValue = surfaceSpec.containerColor,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageListItemBg",
    )
  val effectiveSpec =
    if (border != null && !isActive && !(isSelected == true && drawHighlight)) {
      surfaceSpec.copy(borderWidth = border.width, borderBrush = border.brush)
    } else {
      surfaceSpec
    }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier
        .padding(vertical = verticalPadding, horizontal = horizontalPadding)
        .stageCardSurface(
          spec = effectiveSpec,
          shape = resolvedShape,
          animatedBg = bgColor,
        )
        .then(modifier)
        .height(ListItemHeight),
  ) {
    if (isActive) {
      Box(
        modifier =
          Modifier
            .height(ListItemHeight)
            .width(3.5.dp)
            .background(colors.accent)
      )
    }
    Box(
      modifier = Modifier.padding(start = 12.dp, top = 6.dp, end = 8.dp, bottom = 6.dp),
      contentAlignment = Alignment.Center,
    ) {
      thumbnailContent()
      if (!isAvailable) {
        Box(
          modifier =
            Modifier
              .size(ListThumbnailSize)
              .align(Alignment.Center)
              .clip(SonanceStageTokens.shapes.tag)
              .background(colors.scrim),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            painter = painterResource(R.drawable.offline),
            contentDescription = null,
            tint = colors.inkPrimary,
            modifier = Modifier.size(ListThumbnailSize / 2),
          )
        }
      }
    }
    Column(
      modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = title,
        style =
          SonanceStageTokens.type.labelStrong.copy(
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold
          ),
        color = if (isActive) colors.accent else colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (subtitle != null) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          subtitle()
        }
      }
    }
    trailingContent()
  }
}

@Composable
fun ListItem(
  modifier: Modifier = Modifier,
  title: String,
  subtitle: AnnotatedString?,
  badges: @Composable RowScope.() -> Unit = {},
  thumbnailContent: @Composable () -> Unit,
  trailingContent: @Composable RowScope.() -> Unit = {},
  isSelected: Boolean? = false,
  isActive: Boolean = false,
  shape: Shape = RectangleShape,
  drawHighlight: Boolean = true,
  horizontalPadding: Dp = 16.dp,
  color: Color = Color.Unspecified,
  verticalPadding: Dp = 3.dp,
) {
  val colors = SonanceStageTokens.colors
  ListItem(
    title = title,
    subtitle = {
      badges()
      if (subtitle != null) {
        Text(
          text = subtitle,
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    },
    thumbnailContent = thumbnailContent,
    trailingContent = trailingContent,
    modifier = modifier,
    isSelected = isSelected,
    isActive = isActive,
    shape = shape,
    drawHighlight = drawHighlight,
    horizontalPadding = horizontalPadding,
    color = color,
    verticalPadding = verticalPadding,
  )
}

@Composable
fun ListItem(
  modifier: Modifier = Modifier,
  title: String,
  subtitle: String?,
  badges: @Composable RowScope.() -> Unit = {},
  thumbnailContent: @Composable () -> Unit,
  trailingContent: @Composable RowScope.() -> Unit = {},
  isSelected: Boolean? = false,
  isActive: Boolean = false,
  shape: Shape = RectangleShape,
  drawHighlight: Boolean = true,
  horizontalPadding: Dp = 16.dp,
  color: Color = Color.Unspecified,
  verticalPadding: Dp = 3.dp,
  border: BorderStroke? = null,
) {
  val colors = SonanceStageTokens.colors
  ListItem(
    title = title,
    subtitle = {
      badges()
      if (!subtitle.isNullOrEmpty()) {
        Text(
          text = subtitle,
          color = colors.inkSecondary,
          style = SonanceStageTokens.type.caption,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    },
    thumbnailContent = thumbnailContent,
    trailingContent = trailingContent,
    modifier = modifier,
    isSelected = isSelected,
    isActive = isActive,
    shape = shape,
    drawHighlight = drawHighlight,
    horizontalPadding = horizontalPadding,
    color = color,
    verticalPadding = verticalPadding,
    border = border,
  )
}

@Composable
fun GridItem(
  modifier: Modifier = Modifier,
  title: @Composable () -> Unit,
  subtitle: @Composable () -> Unit,
  badges: @Composable RowScope.() -> Unit = {},
  thumbnailContent: @Composable BoxWithConstraintsScope.() -> Unit,
  thumbnailRatio: Float = 1f,
  fillMaxWidth: Boolean = false,
  forceCrop: Boolean = false,
) {
  val colors = SonanceStageTokens.colors
  val cardStyle = LocalSonanceCardStyle.current
  val gridHeight = currentGridThumbnailHeight()

  if (cardStyle == SonanceCardStyle.FLAT) {
    Column(
      modifier =
        if (fillMaxWidth) modifier.padding(10.dp).fillMaxWidth()
        else modifier.padding(10.dp).width(gridHeight * thumbnailRatio)
    ) {
      BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier =
          (if (fillMaxWidth) Modifier.fillMaxWidth() else Modifier.height(gridHeight))
            .aspectRatio(thumbnailRatio)
            .clip(SonanceStageTokens.shapes.control),
      ) {
        thumbnailContent()
      }
      Spacer(modifier = Modifier.height(8.dp))
      title()
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        badges()
        subtitle()
      }
    }
    return
  }

  val surfaceSpec = resolveStageCardSurface(cardStyle = cardStyle, colors = colors)

  Column(
    modifier =
      Modifier
        .padding(horizontal = 3.dp, vertical = 4.dp)
        .then(
          if (fillMaxWidth) Modifier.fillMaxWidth()
          else Modifier.width(gridHeight * thumbnailRatio + 18.dp)
        )
        .stageCardSurface(surfaceSpec, SonanceStageTokens.shapes.sleeve)
        .then(modifier)
        .padding(9.dp)
  ) {
    BoxWithConstraints(
      contentAlignment = Alignment.Center,
      modifier =
        (if (fillMaxWidth) Modifier.fillMaxWidth() else Modifier.height(gridHeight))
          .aspectRatio(thumbnailRatio)
          .clip(SonanceStageTokens.shapes.control),
    ) {
      thumbnailContent()
    }
    Spacer(modifier = Modifier.height(8.dp))
    title()
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      badges()
      subtitle()
    }
  }
}

@Composable
fun GridItem(
  modifier: Modifier = Modifier,
  title: String,
  subtitle: String,
  badges: @Composable RowScope.() -> Unit = {},
  thumbnailContent: @Composable BoxWithConstraintsScope.() -> Unit,
  thumbnailRatio: Float = 1f,
  fillMaxWidth: Boolean = false,
  forceCrop: Boolean = false,
) {
  val colors = SonanceStageTokens.colors
  GridItem(
    modifier = modifier,
    title = {
      Text(
        text = title,
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Start,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    subtitle = {
      if (subtitle.isNotEmpty()) {
        Text(
          text = subtitle,
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    },
    badges = badges,
    thumbnailContent = thumbnailContent,
    thumbnailRatio = thumbnailRatio,
    fillMaxWidth = fillMaxWidth,
    forceCrop = forceCrop,
  )
}

@Composable
fun ChartRankNumber(
  rank: Int,
  isHighlighted: Boolean = false,
) {
  val colors = SonanceStageTokens.colors
  val podium = isHighlighted || rank <= 3
  Box(
    modifier =
      Modifier
        .width(30.dp)
        .clip(SonanceStageTokens.shapes.tag)
        .background(if (podium) colors.accent.copy(alpha = 0.14f) else Color.Transparent)
        .then(
          if (podium) Modifier.border(1.dp, colors.accent.copy(alpha = 0.4f), SonanceStageTokens.shapes.tag)
          else Modifier
        )
        .padding(vertical = 4.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = "$rank",
      style = SonanceStageTokens.type.numericTabular,
      color = if (podium) colors.accent else colors.inkSecondary,
      textAlign = TextAlign.Center,
      maxLines = 1,
    )
  }
}

data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

object Icon {
  @Composable
  fun Favorite() {
    Icon(
      painter = painterResource(R.drawable.favorite),
      contentDescription = null,
      tint = SonanceStageTokens.colors.error,
      modifier = Modifier.size(16.dp).padding(end = 2.dp),
    )
  }

  @Composable
  fun Library() {
    Icon(
      painter = painterResource(R.drawable.library_add_check),
      contentDescription = null,
      tint = SonanceStageTokens.colors.accent,
      modifier = Modifier.size(16.dp).padding(end = 2.dp),
    )
  }

  @Composable
  fun Download(state: Int?) {
    when (state) {
      STATE_COMPLETED ->
        Icon(
          painter = painterResource(R.drawable.offline),
          contentDescription = null,
          tint = SonanceStageTokens.colors.success,
          modifier = Modifier.size(16.dp).padding(end = 2.dp),
        )
      STATE_QUEUED,
      STATE_DOWNLOADING ->
        CircularProgressIndicator(
          strokeWidth = 2.dp,
          color = SonanceStageTokens.colors.accent,
          modifier = Modifier.size(15.dp).padding(end = 2.dp),
        )
      else -> Unit
    }
  }

  @Composable
  fun Explicit(tint: Color = LocalContentColor.current) {
    val resolvedTint =
      if (tint == Color.Unspecified) SonanceStageTokens.colors.inkSecondary else tint
    Icon(
      painter = painterResource(R.drawable.explicit),
      contentDescription = null,
      tint = resolvedTint,
      modifier = Modifier.size(16.dp).padding(end = 2.dp),
    )
  }
}
