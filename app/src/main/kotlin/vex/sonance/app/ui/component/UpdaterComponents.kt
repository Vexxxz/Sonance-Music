package vex.sonance.app.ui.component

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import vex.sonance.app.ui.theme.SonanceStageTokens

@Composable
fun AnimatedActionButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  isOutlined: Boolean = false,
  enabled: Boolean = true,
  buttonHeight: androidx.compose.ui.unit.Dp = 52.dp,
) {
  val stage = SonanceStageTokens.colors
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val cornerPercent by
    animateIntAsState(
      targetValue = if (isPressed) 14 else 26,
      animationSpec = tween(durationMillis = 180),
      label = "btnMorph",
    )

  if (isOutlined) {
    androidx.compose.material3.OutlinedButton(
      onClick = onClick,
      modifier = modifier.height(buttonHeight),
      shape = RoundedCornerShape(cornerPercent),
      enabled = enabled,
      interactionSource = interactionSource,
      border = BorderStroke(1.dp, stage.borderStrong),
      colors =
        ButtonDefaults.outlinedButtonColors(
          containerColor = stage.tray,
          contentColor = stage.inkPrimary,
        ),
    ) {
      Text(text = text, fontWeight = FontWeight.SemiBold, style = SonanceStageTokens.type.sectionTitle)
    }
  } else {
    Button(
      onClick = onClick,
      modifier = modifier.height(buttonHeight),
      shape = RoundedCornerShape(cornerPercent),
      enabled = enabled,
      interactionSource = interactionSource,
      colors =
        ButtonDefaults.buttonColors(
          containerColor = stage.accent,
          contentColor = stage.onAccent,
          disabledContainerColor = stage.disabledSurface,
          disabledContentColor = stage.disabledInk,
        ),
    ) {
      Text(text = text, fontWeight = FontWeight.SemiBold, style = SonanceStageTokens.type.sectionTitle)
    }
  }
}

@Composable
fun ExpressiveIconButton(
  onClick: () -> Unit,
  painter: androidx.compose.ui.graphics.painter.Painter,
  contentDescription: String?,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  containerColor: Color = Color.Transparent,
  contentColor: Color = SonanceStageTokens.colors.inkSecondary,
) {
  val stage = SonanceStageTokens.colors
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val cornerPercent by
    animateIntAsState(
      targetValue = if (isPressed) 18 else 28,
      animationSpec = tween(durationMillis = 180),
      label = "corner",
    )

  Surface(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier.size(44.dp),
    shape = RoundedCornerShape(cornerPercent),
    color = if (containerColor == Color.Transparent) stage.tray else containerColor,
    contentColor = contentColor,
    border = BorderStroke(1.dp, stage.border),
    interactionSource = interactionSource,
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(
        painter = painter,
        contentDescription = contentDescription,
        modifier = Modifier.size(22.dp),
      )
    }
  }
}

@Composable
fun ErrorSnackbar(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
  val stage = SonanceStageTokens.colors
  SnackbarHost(hostState = hostState, modifier = modifier) { data ->
    Snackbar(
      snackbarData = data,
      containerColor = stage.elevated,
      contentColor = stage.inkPrimary,
      actionColor = stage.accent,
      actionContentColor = stage.accent,
      dismissActionContentColor = stage.inkSecondary,
    )
  }
}

private const val ConnectedCornerRadius = 4
private const val EndCornerRadius = 16

fun leadingItemShape(): RoundedCornerShape =
  RoundedCornerShape(
    topStart = EndCornerRadius.dp,
    topEnd = EndCornerRadius.dp,
    bottomStart = ConnectedCornerRadius.dp,
    bottomEnd = ConnectedCornerRadius.dp,
  )

fun middleItemShape(): RoundedCornerShape = RoundedCornerShape(ConnectedCornerRadius.dp)

fun endItemShape(): RoundedCornerShape =
  RoundedCornerShape(
    topStart = ConnectedCornerRadius.dp,
    topEnd = ConnectedCornerRadius.dp,
    bottomStart = EndCornerRadius.dp,
    bottomEnd = EndCornerRadius.dp,
  )

fun detachedItemShape(): RoundedCornerShape = RoundedCornerShape(EndCornerRadius.dp)

/**
 * Parses markdown formatted text into an [androidx.compose.ui.text.AnnotatedString] supporting
 * bold, italic, inline code, and interactive links with URL annotations.
 *
 * @return An [androidx.compose.ui.text.AnnotatedString] with formatted styles and link annotations.
 */
@Composable
fun String.parseMarkdown(): androidx.compose.ui.text.AnnotatedString {
  val cleanText =
    this.replace(Regex("^(?:[-*+•]|\\d+\\.)\\s+"), "")
      .replace(Regex("\\[\\[([^\\]]+)\\]\\(([^)]+)\\)\\](?:\\([^)]+\\))?"), "[$1]($2)")
  val builder = androidx.compose.ui.text.AnnotatedString.Builder()
  var currentIndex = 0
  val stage = SonanceStageTokens.colors
  val primaryColor = stage.accent
  val codeBgColor = stage.tray

  val pattern =
    Regex(
      "(\\*\\*(.*?)\\*\\*)|(\\*([^*]+)\\*)|(`([^`]+)`)|(\\[([^\\]]+)\\]\\(([^)]+)\\))|((?:https?://|www\\.)[\\w-]+(?:\\.[\\w-]+)+(?:[/?][\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]*)?)"
    )

  val matches = pattern.findAll(cleanText)
  for (match in matches) {
    if (match.range.first > currentIndex) {
      builder.append(cleanText.substring(currentIndex, match.range.first))
    }

    when {
      match.groups[1] != null -> { // **bold**
        builder.withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
          append(match.groups[2]!!.value)
        }
      }
      match.groups[3] != null -> { // *italic*
        builder.withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
          append(match.groups[4]!!.value)
        }
      }
      match.groups[5] != null -> { // `code`
        builder.withStyle(SpanStyle(background = codeBgColor, fontFamily = FontFamily.Monospace)) {
          append(match.groups[6]!!.value)
        }
      }
      match.groups[7] != null -> { // [link](url)
        val text = match.groups[8]!!.value
        val url = match.groups[9]!!.value
        val startIndex = builder.length
        builder.withStyle(
          SpanStyle(color = primaryColor, textDecoration = TextDecoration.Underline)
        ) {
          append(text)
        }
        builder.addStringAnnotation("URL", url, startIndex, builder.length)
      }
      match.groups[10] != null -> { // bare url
        val url = match.groups[10]!!.value
        val startIndex = builder.length
        val fullUrl = if (url.startsWith("http")) url else "https://$url"
        builder.withStyle(
          SpanStyle(color = primaryColor, textDecoration = TextDecoration.Underline)
        ) {
          append(url)
        }
        builder.addStringAnnotation("URL", fullUrl, startIndex, builder.length)
      }
    }
    currentIndex = match.range.last + 1
  }

  if (currentIndex < cleanText.length) {
    builder.append(cleanText.substring(currentIndex))
  }

  return builder.toAnnotatedString()
}

/**
 * Renders an individual changelog entry inside a styled container surface.
 *
 * @param text The changelog item text (may include markdown formatting).
 * @param shape The corner shape for this item within a group or list.
 * @param modifier The modifier to apply to this composable.
 */
@Composable
fun ChangelogItem(
  text: String,
  shape: androidx.compose.ui.graphics.Shape,
  modifier: Modifier = Modifier,
) {
  val stage = SonanceStageTokens.colors
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = shape,
    color = stage.sleeve,
    border = BorderStroke(1.dp, stage.border),
  ) {
    val context = LocalContext.current
    val annotatedText = text.parseMarkdown()

    androidx.compose.foundation.layout.Row(
      modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
      verticalAlignment = Alignment.Top,
    ) {
      Box(
        modifier =
          Modifier.padding(top = 4.dp)
            .size(width = 2.5.dp, height = 12.dp)
            .background(stage.accent, RoundedCornerShape(2.dp))
      )
      androidx.compose.foundation.layout.Spacer(modifier = Modifier.size(14.dp))
      ClickableText(
        text = annotatedText,
        onClick = { offset ->
          annotatedText.getStringAnnotations("URL", offset, offset).firstOrNull()?.let {
            ContextCompat.startActivity(
              context,
              Intent(Intent.ACTION_VIEW, Uri.parse(it.item)),
              null,
            )
          }
        },
        style =
          SonanceStageTokens.type.body.copy(color = stage.inkPrimary),
      )
    }
  }
}

/** Smooth download progress bar with a moving luminous shimmer pulse and glowing leading tip. */
@Composable
fun AnimatedDownloadProgressBar(
  progress: Float,
  accentColor: Color,
  trackColor: Color,
  modifier: Modifier = Modifier,
) {
  val isKnown = progress >= 0f
  val animatedFraction by
    animateFloatAsState(
      targetValue = if (isKnown) progress.coerceIn(0f, 1f) else 0f,
      animationSpec = tween(durationMillis = 110, easing = LinearEasing),
      label = "download_bar_fraction",
    )

  val infiniteTransition = rememberInfiniteTransition(label = "download_bar_motion")
  val shimmerPhase by
    infiniteTransition.animateFloat(
      initialValue = -0.35f,
      targetValue = 1.35f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1150, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "download_bar_shimmer",
    )

  Canvas(modifier = modifier.fillMaxWidth().height(6.dp)) {
    val w = size.width
    val h = size.height
    val corner = CornerRadius(h / 2f, h / 2f)

    drawRoundRect(
      color = trackColor,
      size = size,
      cornerRadius = corner,
    )

    if (isKnown) {
      val fillW = (w * animatedFraction).coerceIn(0f, w)
      if (fillW > 0f) {
        val barRectWidth = maxOf(fillW, h)
        clipRect(left = 0f, top = 0f, right = fillW, bottom = h) {
          drawRoundRect(
            color = accentColor,
            size = Size(barRectWidth, h),
            cornerRadius = corner,
          )
          val bandW = (fillW * 0.42f).coerceIn(28f, 110f)
          val bandCenter = fillW * shimmerPhase
          drawRoundRect(
            brush =
              Brush.horizontalGradient(
                colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.45f), Color.Transparent),
                startX = bandCenter - bandW / 2f,
                endX = bandCenter + bandW / 2f,
              ),
            size = Size(barRectWidth, h),
            cornerRadius = corner,
          )
        }
      }
    } else {
      val segW = (w * 0.34f).coerceAtLeast(36f)
      val segStart = (w + segW) * ((shimmerPhase + 0.35f) / 1.7f) - segW
      clipRect(left = 0f, top = 0f, right = w, bottom = h) {
        drawRoundRect(
          brush =
            Brush.horizontalGradient(
              colors =
                listOf(
                  accentColor.copy(alpha = 0.25f),
                  accentColor,
                  Color.White.copy(alpha = 0.75f),
                  accentColor,
                ),
              startX = segStart,
              endX = segStart + segW,
            ),
          topLeft = Offset(segStart, 0f),
          size = Size(segW, h),
          cornerRadius = corner,
        )
      }
    }
  }
}
