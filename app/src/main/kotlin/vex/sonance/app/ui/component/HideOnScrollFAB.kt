package vex.sonance.app.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.R
import vex.sonance.app.constants.MiniPlayerHeight
import vex.sonance.app.ui.player.LocalPlayerMorphCoordinator
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.ui.utils.isScrollingUp

@Composable
fun BoxScope.HideOnScrollFAB(
  visible: Boolean = true,
  lazyListState: LazyListState,
  @DrawableRes icon: Int,
  onClick: () -> Unit,
  onRecognitionClick: (() -> Unit)? = null,
) {
  StageFloatingActuatorDeck(
    visible = visible && lazyListState.isScrollingUp(),
    icon = icon,
    onClick = onClick,
    onRecognitionClick = onRecognitionClick,
  )
}

@Composable
fun BoxScope.HideOnScrollFAB(
  visible: Boolean = true,
  lazyListState: LazyGridState,
  @DrawableRes icon: Int,
  onClick: () -> Unit,
  onRecognitionClick: (() -> Unit)? = null,
) {
  StageFloatingActuatorDeck(
    visible = visible && lazyListState.isScrollingUp(),
    icon = icon,
    onClick = onClick,
    onRecognitionClick = onRecognitionClick,
  )
}

@Composable
fun BoxScope.HideOnScrollFAB(
  visible: Boolean = true,
  scrollState: ScrollState,
  @DrawableRes icon: Int,
  onClick: () -> Unit,
  onRecognitionClick: (() -> Unit)? = null,
) {
  StageFloatingActuatorDeck(
    visible = visible && scrollState.isScrollingUp(),
    icon = icon,
    onClick = onClick,
    onRecognitionClick = onRecognitionClick,
  )
}

@Composable
private fun BoxScope.StageFloatingActuatorDeck(
  visible: Boolean,
  @DrawableRes icon: Int,
  onClick: () -> Unit,
  onRecognitionClick: (() -> Unit)?,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val morphCoordinator = LocalPlayerMorphCoordinator.current
  val expandedAccessoryOffset by
    animateDpAsState(
      targetValue =
        if (morphCoordinator?.hasExpandedDockAccessory == true) MiniPlayerHeight
        else 0.dp,
      animationSpec = SonanceStageTokens.motion.springSnappy(reducedMotion),
      label = "fabExpandedDockOffset",
    )

  AnimatedVisibility(
    visible = visible,
    enter =
      if (reducedMotion) fadeIn()
      else fadeIn() + slideInVertically { it },
    exit =
      if (reducedMotion) fadeOut()
      else fadeOut() + slideOutVertically { it },
    modifier =
      Modifier.align(Alignment.BottomEnd)
        .windowInsetsPadding(
          LocalPlayerAwareWindowInsets.current.only(
            WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
          )
        ),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.padding(end = 16.dp, bottom = 8.dp + expandedAccessoryOffset),
    ) {
      if (onRecognitionClick != null) {
        StageKeyButton(
          contentDescription = stringResource(R.string.recognize_music),
          onClick = onRecognitionClick,
          size = 44.dp,
          shape = SonanceStageTokens.shapes.control,
          containerColor = colors.elevated,
          contentColor = colors.inkPrimary,
        ) {
          Icon(
            painter = painterResource(R.drawable.mic),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
        }
      }

      StageKeyButton(
        contentDescription = stringResource(R.string.play_all),
        onClick = onClick,
        size = 56.dp,
        selected = true,
        shape = SonanceStageTokens.shapes.orb,
        containerColor = colors.accent,
        contentColor = colors.onAccent,
      ) {
        Icon(
          painter = painterResource(icon),
          contentDescription = null,
          modifier = Modifier.size(24.dp),
        )
      }
    }
  }
}
