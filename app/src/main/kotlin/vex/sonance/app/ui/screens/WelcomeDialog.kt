package vex.sonance.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import vex.sonance.app.BuildConfig
import vex.sonance.app.R
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion

@Composable
fun WelcomeDialog(onDismissRequest: () -> Unit) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val uriHandler = LocalUriHandler.current

  Dialog(
    onDismissRequest = onDismissRequest,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier = Modifier.padding(horizontal = 20.dp).widthIn(max = 420.dp).fillMaxWidth(),
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier =
          Modifier
            .matchParentSize()
            .offset(x = 8.dp, y = 8.dp)
            .graphicsLayer {
              if (!reducedMotion) {
                rotationZ = -1.6f
              }
            }
            .clip(SonanceStageTokens.shapes.stageHero)
            .background(colors.accent.copy(alpha = 0.14f))
            .border(1.dp, colors.accent.copy(alpha = 0.32f), SonanceStageTokens.shapes.stageHero)
      )

      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = SonanceStageTokens.shapes.stageHero,
        color = colors.tray,
        border = BorderStroke(1.dp, colors.borderStrong),
        shadowElevation = 14.dp,
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(22.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(64.dp)
                  .clip(SonanceStageTokens.shapes.sleeve)
                  .border(1.5.dp, colors.accent.copy(alpha = 0.55f), SonanceStageTokens.shapes.sleeve),
              contentAlignment = Alignment.Center,
            ) {
              Image(
                painter = painterResource(R.drawable.ic_launcher_preview),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier.fillMaxSize(),
              )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = stringResource(R.string.app_name),
                style = SonanceStageTokens.type.stageDisplay,
                color = colors.inkPrimary,
              )
              Surface(
                shape = SonanceStageTokens.shapes.tag,
                color = colors.accent.copy(alpha = 0.16f),
              ) {
                Text(
                  text = "v${BuildConfig.VERSION_NAME} Stable",
                  style = SonanceStageTokens.type.numericTabular,
                  color = colors.accent,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
            }
          }

          StageSurfaceRow(
            onClick = { uriHandler.openUri("https://github.com/Vexxxz") },
            shape = SonanceStageTokens.shapes.sleeve,
          ) {
            Icon(
              painter = painterResource(R.drawable.github),
              contentDescription = "GitHub",
              modifier = Modifier.size(22.dp),
              tint = colors.inkPrimary,
            )
            Spacer(Modifier.size(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Vexxxz",
                style = SonanceStageTokens.type.labelStrong,
                color = colors.inkPrimary,
              )
              Text(
                text = "Pencipta & pengelola Sonance",
                style = SonanceStageTokens.type.caption,
                color = colors.inkSecondary,
              )
            }
            StageActionButton(
              label = "Star Repo",
              onClick = { uriHandler.openUri("https://github.com/Vexxxz/Sonance") },
              tone = StageButtonTone.Secondary,
              leadingIconRes = R.drawable.star,
              minHeight = 36.dp,
              shape = SonanceStageTokens.shapes.tag,
            )
          }

          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "DUKUNGAN",
              style = SonanceStageTokens.type.microTag,
              color = colors.inkMuted,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              WelcomeSupportCard(
                title = "Tako",
                subtitle = "Dukung kreator",
                icon = painterResource(R.drawable.ic_tako),
                accentColor = Color(0xFFFF5252),
                shape = SonanceStageTokens.shapes.sleeve,
                modifier = Modifier.weight(1.12f),
                onClick = { uriHandler.openUri("https://tako.id/Vexxx") },
              )

              WelcomeSupportCard(
                title = "Trakteer",
                subtitle = "Traktir kopi",
                icon = painterResource(R.drawable.ic_trakteer),
                accentColor = Color(0xFFE11D48),
                shape = SonanceStageTokens.shapes.sleeveMirror,
                modifier = Modifier.weight(1f),
                onClick = { uriHandler.openUri("https://trakteer.id/Vexxxx") },
              )
            }
          }

          Spacer(modifier = Modifier.height(2.dp))

          StageActionButton(
            label = "Mulai Mendengarkan",
            onClick = onDismissRequest,
            tone = StageButtonTone.Primary,
            fillWidth = true,
            minHeight = 48.dp,
            shape = SonanceStageTokens.shapes.control,
          )
        }
      }
    }
  }
}

@Composable
private fun WelcomeSupportCard(
  title: String,
  subtitle: String,
  icon: Painter,
  accentColor: Color,
  shape: Shape,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()
  val scale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.96f
          isHovered -> 1.02f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "supportScale",
    )

  Surface(
    modifier =
      modifier
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(
          if (isFocused) {
            Modifier.border(2.dp, colors.accent, shape).padding(2.dp)
          } else {
            Modifier
          }
        )
        .clip(shape)
        .hoverable(interactionSource = interactionSource)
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
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          role = Role.Button,
          onClick = onClick,
        ),
    shape = shape,
    color = colors.sleeve,
    border = BorderStroke(1.dp, if (isHovered) colors.borderStrong else colors.border),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Surface(
        modifier = Modifier.size(36.dp),
        shape = SonanceStageTokens.shapes.control,
        color = accentColor.copy(alpha = 0.14f),
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
          Icon(
            painter = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = accentColor,
          )
        }
      }

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = SonanceStageTokens.type.labelStrong,
          color = colors.inkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
