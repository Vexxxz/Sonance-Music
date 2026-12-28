package vex.sonance.app.ui.screens.home

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import java.util.Calendar
import vex.sonance.app.R
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageInputField
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.ui.utils.resize

@Composable
internal fun rememberHomeReducedMotion(): Boolean = rememberStageReducedMotion()

internal fun resolveGreetingDisplayName(
  customGreetingName: String,
  accountName: String,
): String? {
  val custom = customGreetingName.trim()
  if (custom.isNotEmpty()) return custom
  val account = accountName.trim()
  return if (account.isNotEmpty() && !account.equals("Guest", ignoreCase = true)) account else null
}

internal fun buildTimeGreeting(
  displayName: String?,
  hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
): String {
  val base =
    when (hourOfDay) {
      in 5..10 -> "Selamat pagi"
      in 11..14 -> "Selamat siang"
      in 15..18 -> "Selamat sore"
      else -> "Selamat malam"
    }
  return if (displayName.isNullOrBlank()) base else "$base, $displayName"
}

@Composable
internal fun StageHomeKeycap(
  @DrawableRes iconRes: Int,
  contentDescription: String?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  size: Dp = 40.dp,
  iconSize: Dp = 18.dp,
  isPrimaryAccent: Boolean = false,
  enabled: Boolean = true,
  disabledReason: String? = null,
) {
  val colors = SonanceStageTokens.colors
  StageKeyButton(
    contentDescription = contentDescription ?: "",
    onClick = onClick,
    modifier = modifier,
    size = size,
    selected = isPrimaryAccent,
    enabled = enabled,
    disabledReason = disabledReason,
    shape = SonanceStageTokens.shapes.control,
    containerColor = if (isPrimaryAccent) colors.accent else colors.sleeve,
    contentColor = if (isPrimaryAccent) colors.onAccent else colors.inkPrimary,
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = null,
      modifier = Modifier.size(iconSize),
    )
  }
}

@Composable
internal fun HomeGreetingHeader(
  greeting: String,
  onEditGreetingName: () -> Unit,
  modifier: Modifier = Modifier,
  onShuffleSurprise: (() -> Unit)? = null,
  isRandomizing: Boolean = false,
  isChartsSelected: Boolean = false,
  onToggleCharts: (() -> Unit)? = null,
  onOpenStats: (() -> Unit)? = null,
  onOpenHistory: (() -> Unit)? = null,
  onOpenWrapped: (() -> Unit)? = null,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberHomeReducedMotion()
  val haptics = LocalHapticFeedback.current
  val greetingInteraction = remember { MutableInteractionSource() }
  val isPressed by greetingInteraction.collectIsPressedAsState()
  val isHovered by greetingInteraction.collectIsHoveredAsState()
  val isFocused by greetingInteraction.collectIsFocusedAsState()

  val pressScale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.985f
          isHovered -> 1.005f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "greetingScale",
    )

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier =
        Modifier.fillMaxWidth().padding(horizontal = SonanceStageTokens.spacing.screenHorizontal),
    ) {
      Column(
        modifier =
          Modifier.weight(1f)
            .padding(end = 8.dp)
            .graphicsLayer {
              scaleX = pressScale
              scaleY = pressScale
            }
            .clip(SonanceStageTokens.shapes.control)
            .background(if (isHovered) colors.tray.copy(alpha = 0.6f) else Color.Transparent)
            .then(
              if (isFocused) {
                Modifier.border(1.5.dp, colors.accent, SonanceStageTokens.shapes.control)
              } else {
                Modifier
              }
            )
            .hoverable(greetingInteraction)
            .focusable(interactionSource = greetingInteraction)
            .onPreviewKeyEvent { keyEvent ->
              if (
                keyEvent.type == KeyEventType.KeyUp &&
                  (keyEvent.key == Key.Enter || keyEvent.key == Key.Spacebar)
              ) {
                onEditGreetingName()
                true
              } else {
                false
              }
            }
            .clickable(
              interactionSource = greetingInteraction,
              indication = null,
              role = Role.Button,
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onEditGreetingName()
              },
            )
            .padding(vertical = 2.dp)
            .semantics {
              contentDescription = "$greeting. Ketuk untuk ubah nama sapaan."
              liveRegion = LiveRegionMode.Polite
            },
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.padding(bottom = 2.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.ic_sonance_mark),
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = stringResource(R.string.app_name),
            style =
              SonanceStageTokens.type.sectionTitle.copy(
                fontSize = 15.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                letterSpacing = (-0.15).sp,
              ),
            color = colors.accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Text(
          text = greeting,
          style = SonanceStageTokens.type.stageDisplay,
          color = colors.inkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.edit),
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(11.dp),
          )
          Text(
            text = "Ubah nama",
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
          )
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (onOpenStats != null) {
          StageHomeKeycap(
            iconRes = R.drawable.stats,
            contentDescription = stringResource(R.string.stats),
            onClick = onOpenStats,
            size = 34.dp,
            iconSize = 16.dp,
          )
        }
        if (onOpenHistory != null) {
          StageHomeKeycap(
            iconRes = R.drawable.history,
            contentDescription = stringResource(R.string.history),
            onClick = onOpenHistory,
            size = 34.dp,
            iconSize = 16.dp,
          )
        }
      }
    }

    LazyRow(
      contentPadding = PaddingValues(horizontal = SonanceStageTokens.spacing.screenHorizontal),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      if (onShuffleSurprise != null) {
        item(key = "desk_shuffle") {
          HomeDeskActionChip(
            label = if (isRandomizing) "Memilih..." else "Acak Lagu",
            iconRes = R.drawable.shuffle,
            isAccent = true,
            enabled = !isRandomizing,
            onClick = onShuffleSurprise,
          )
        }
      }
      if (onToggleCharts != null) {
        item(key = "desk_charts") {
          HomeDeskActionChip(
            label = "Tangga Lagu",
            iconRes = R.drawable.trending_up,
            isAccent = isChartsSelected,
            onClick = onToggleCharts,
          )
        }
      }
      if (onOpenWrapped != null) {
        item(key = "desk_wrapped") {
          HomeDeskActionChip(
            label = "Rewind",
            iconRes = R.drawable.sparks,
            onClick = onOpenWrapped,
          )
        }
      }
    }
  }
}

@Composable
private fun HomeDeskActionChip(
  label: String,
  @DrawableRes iconRes: Int,
  onClick: () -> Unit,
  isAccent: Boolean = false,
  enabled: Boolean = true,
) {
  val colors = SonanceStageTokens.colors
  val haptics = LocalHapticFeedback.current
  val reducedMotion = rememberHomeReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()

  val scale by
    animateFloatAsState(
      targetValue =
        when {
          !enabled -> 1f
          isPressed -> 0.93f
          isHovered -> 1.03f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.springExpressive(reducedMotion),
      label = "deskChipScale",
    )
  val cornerDp by
    animateDpAsState(
      targetValue = if (isAccent) 15.dp else 10.dp,
      animationSpec = SonanceStageTokens.motion.springExpressive(reducedMotion),
      label = "deskChipCorner",
    )
  val bg by
    animateColorAsState(
      targetValue = if (isAccent) colors.accent else if (isHovered) colors.elevated else colors.sleeve,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "deskChipBg",
    )
  val fg by
    animateColorAsState(
      targetValue = if (isAccent) colors.onAccent else colors.inkPrimary,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "deskChipFg",
    )
  val stroke by
    animateColorAsState(
      targetValue = if (isAccent) colors.accent else if (isHovered) colors.borderStrong else colors.border,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "deskChipStroke",
    )
  val chipShape = RoundedCornerShape(cornerDp)

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    modifier =
      Modifier
        .height(32.dp)
        .animateContentSize(SonanceStageTokens.motion.springSnappy(reducedMotion))
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .clip(chipShape)
        .background(bg)
        .border(1.dp, stroke, chipShape)
        .hoverable(interactionSource, enabled = enabled)
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          enabled = enabled,
          role = Role.Button,
        ) {
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onClick()
        }
        .padding(horizontal = 10.dp),
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = null,
      tint = if (isAccent) fg else colors.accent,
      modifier = Modifier.size(14.dp),
    )
    AnimatedContent(
      targetState = label,
      transitionSpec = {
        if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None
        else fadeIn(SonanceStageTokens.motion.spec(150, false)) togetherWith
          fadeOut(SonanceStageTokens.motion.spec(110, false))
      },
      label = "deskChipLabel",
    ) { targetLabel ->
      Text(
        text = targetLabel,
        style = SonanceStageTokens.type.caption,
        color = fg,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
internal fun StageHomeSectionHeader(
  title: String,
  modifier: Modifier = Modifier,
  eyebrow: String? = null,
  onClick: (() -> Unit)? = null,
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
          onClick == null -> 1f
          isPressed -> 0.985f
          isHovered -> 1.01f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "sectionHeaderScale",
    )

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier =
      modifier
        .fillMaxWidth()
        .padding(
          start = SonanceStageTokens.spacing.screenHorizontal,
          top = 18.dp,
          end = SonanceStageTokens.spacing.screenHorizontal,
        )
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(
          if (onClick != null) {
            Modifier
              .clip(SonanceStageTokens.shapes.control)
              .then(
                if (isFocused) {
                  Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.control).padding(2.dp)
                } else {
                  Modifier
                }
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
              .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onClick()
                },
              )
              .padding(vertical = 2.dp)
          } else {
            Modifier.padding(vertical = 2.dp)
          }
        ),
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
      if (!eyebrow.isNullOrBlank()) {
        Text(
          text = eyebrow.uppercase(),
          style = SonanceStageTokens.type.microTag,
          color = colors.accent,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = title,
        style = SonanceStageTokens.type.stageHeadline,
        color = colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    if (onClick != null) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Text(
          text = "Lihat",
          style = SonanceStageTokens.type.caption,
          color = colors.accent,
        )
        Icon(
          painter = painterResource(R.drawable.arrow_forward),
          contentDescription = null,
          tint = colors.accent,
          modifier = Modifier.size(13.dp),
        )
      }
    }
  }
}

@Composable
internal fun SeededHomeSectionHeader(
  title: String,
  prefixLabel: String? = null,
  seedThumbnailUrl: String? = null,
  isCircularThumbnail: Boolean = false,
  onClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberHomeReducedMotion()
  val haptics = LocalHapticFeedback.current
  val thumbShape = if (isCircularThumbnail) CircleShape else SonanceStageTokens.shapes.tag

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .padding(
          start = SonanceStageTokens.spacing.screenHorizontal,
          top = 18.dp,
          end = SonanceStageTokens.spacing.screenHorizontal,
        )
        .clip(SonanceStageTokens.shapes.control)
        .then(
          if (onClick != null) {
            Modifier.clickable(role = Role.Button) {
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onClick()
            }
          } else {
            Modifier
          }
        )
        .padding(vertical = 3.dp),
  ) {
    if (!seedThumbnailUrl.isNullOrBlank()) {
      Box(
        modifier =
          Modifier
            .size(38.dp)
            .clip(thumbShape)
            .background(colors.tray)
            .border(1.dp, colors.border, thumbShape)
      ) {
        AsyncImage(
          model =
            ImageRequest.Builder(LocalContext.current)
              .data(seedThumbnailUrl.resize(160, 160))
              .crossfade(!reducedMotion)
              .build(),
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.size(38.dp),
        )
      }
    }

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
      if (!prefixLabel.isNullOrBlank()) {
        Text(
          text = prefixLabel,
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = title,
        style = SonanceStageTokens.type.stageHeadline,
        color = colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    if (onClick != null) {
      Icon(
        painter = painterResource(R.drawable.arrow_forward),
        contentDescription = "Lihat semua",
        tint = colors.inkSecondary,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
internal fun GreetingNameDialog(
  initialName: String,
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  var textValue by remember(initialName) { mutableStateOf(initialName) }
  val focusRequester = remember { FocusRequester() }

  LaunchedEffect(Unit) {
    focusRequester.requestFocus()
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = SonanceStageTokens.shapes.stageHero,
      color = colors.elevated,
      border = BorderStroke(1.dp, colors.borderStrong),
      shadowElevation = 12.dp,
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp)
          .onPreviewKeyEvent { keyEvent ->
            if (keyEvent.type == KeyEventType.KeyUp && keyEvent.key == Key.Escape) {
              onDismiss()
              true
            } else {
              false
            }
          },
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "Nama sapaan",
            style = SonanceStageTokens.type.stageHeadline,
            color = colors.inkPrimary,
          )
          Text(
            text = "Kosongkan kalau mau pakai nama akun atau sapaan default.",
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
          )
        }

        StageInputField(
          value = textValue,
          onValueChange = { textValue = it },
          placeholder = "Tulis nama panggilan...",
          modifier = Modifier.focusRequester(focusRequester),
          keyboardOptions =
            KeyboardOptions(
              capitalization = KeyboardCapitalization.Words,
              imeAction = ImeAction.Done,
            ),
          keyboardActions = KeyboardActions(onDone = { onConfirm(textValue.trim()) }),
          trailingIcon =
            if (textValue.isNotEmpty()) {
              {
                StageKeyButton(
                  contentDescription = "Hapus nama",
                  onClick = { textValue = "" },
                  size = 32.dp,
                  shape = CircleShape,
                ) {
                  Icon(
                    painter = painterResource(R.drawable.close),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
            } else {
              null
            },
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          StageActionButton(
            label = stringResource(android.R.string.cancel),
            onClick = onDismiss,
            tone = StageButtonTone.Ghost,
            modifier = Modifier.weight(1f),
          )
          StageActionButton(
            label = stringResource(R.string.save),
            onClick = { onConfirm(textValue.trim()) },
            tone = StageButtonTone.Primary,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}
