package vex.sonance.app.ui.component.shimmer

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.valentinilk.shimmer.ShimmerTheme
import com.valentinilk.shimmer.defaultShimmerTheme
import com.valentinilk.shimmer.shimmer

/** Vertical shimmer container applying the shimmer sweep modifier to placeholder children. */
@Composable
fun ShimmerHost(
  modifier: Modifier = Modifier,
  horizontalAlignment: Alignment.Horizontal = Alignment.Start,
  verticalArrangement: Arrangement.Vertical = Arrangement.Top,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(
    horizontalAlignment = horizontalAlignment,
    verticalArrangement = verticalArrangement,
    modifier = modifier.shimmer(),
    content = content,
  )
}

/** Builds a theme-aware [ShimmerTheme] tinted with Material 3 surfaceVariant. */
@Composable
fun getShimmerTheme(): ShimmerTheme {
  val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
  return defaultShimmerTheme.copy(
    animationSpec =
      infiniteRepeatable(
        animation = tween(durationMillis = 800, easing = LinearEasing, delayMillis = 250),
        repeatMode = RepeatMode.Restart,
      ),
    shaderColors =
      listOf(
        surfaceVariant.copy(alpha = 0.25f),
        surfaceVariant.copy(alpha = 0.50f),
        surfaceVariant.copy(alpha = 0.25f),
      ),
  )
}
