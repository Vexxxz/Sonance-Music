package vex.sonance.app.ui.buddy

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vex.sonance.app.R
import vex.sonance.app.buddy.AccessorySlot
import vex.sonance.app.buddy.CatAccessory
import vex.sonance.app.buddy.CatAnimationState
import vex.sonance.app.buddy.CatHouseStyle
import vex.sonance.app.buddy.DeskBuddyUiState
import vex.sonance.app.buddy.PixelCatRenderer
import vex.sonance.app.buddy.PixelHouseRenderer
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion

private const val MILESTONE_BANNER_DURATION_MS = 4_800L

/** Milestone event surfaced at the top of the screen when Miaw levels up or unlocks an item. */
internal data class MiawMilestoneEvent(
  val id: Long,
  val catName: String,
  val previousLevel: Int,
  val newLevel: Int,
  val unlockedHouse: CatHouseStyle?,
  val unlockedAccessory: CatAccessory?,
  val nextXpTarget: Int,
)

/**
 * Top-anchored, swipe-dismissible pixel milestone banner tailored to Miaw Room's visual language.
 * Displays either the newly unlocked pixel house or Miaw wearing any unlocked accessory.
 */
@Composable
internal fun MiawMilestoneBanner(
  event: MiawMilestoneEvent?,
  uiState: DeskBuddyUiState,
  onOpenRoom: (MiawMilestoneEvent) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val haptics = LocalHapticFeedback.current
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()

  var lastRenderedEvent by remember { mutableStateOf(event) }
  if (event != null) lastRenderedEvent = event
  val active = event ?: lastRenderedEvent

  val timerProgress = remember { Animatable(1f) }
  var dragOffsetPx by remember { mutableFloatStateOf(0f) }
  var hopPhase by remember { mutableStateOf(false) }

  LaunchedEffect(event?.id) {
    val current = event ?: return@LaunchedEffect
    dragOffsetPx = 0f
    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    timerProgress.snapTo(1f)
    launch {
      timerProgress.animateTo(
        targetValue = 0f,
        animationSpec =
          tween(durationMillis = MILESTONE_BANNER_DURATION_MS.toInt(), easing = LinearEasing),
      )
    }
    if (!reducedMotion) {
      launch {
        repeat(10) {
          hopPhase = it % 2 == 0
          delay(260L)
        }
        hopPhase = false
      }
    } else {
      hopPhase = false
    }
    delay(MILESTONE_BANNER_DURATION_MS)
    if (event.id == current.id) onDismiss()
  }

  val dismissThresholdPx = with(density) { 28.dp.toPx() }
  val animatedOffsetPx by
    animateFloatAsState(
      targetValue = dragOffsetPx,
      animationSpec = spring(dampingRatio = 0.75f, stiffness = 520f),
      label = "milestone_banner_drag_y",
    )

  AnimatedVisibility(
    visible = event != null,
    enter =
      slideInVertically(
        animationSpec =
          if (reducedMotion) tween(160)
          else spring(dampingRatio = 0.72f, stiffness = 460f),
        initialOffsetY = { -it - 40 },
      ) + fadeIn(animationSpec = tween(180)),
    exit =
      slideOutVertically(
        animationSpec = tween(200),
        targetOffsetY = { -it - 40 },
      ) + fadeOut(animationSpec = tween(160)),
    modifier =
      modifier
        .windowInsetsPadding(
          WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
        )
        .padding(horizontal = 16.dp, vertical = 10.dp),
  ) {
    val milestone = active ?: return@AnimatedVisibility
    val cardShape = RoundedCornerShape(16.dp)
    val frameShape = RoundedCornerShape(12.dp)
    val actionShape = RoundedCornerShape(10.dp)

    val kickerText =
      when {
        milestone.unlockedHouse != null ->
          stringResource(R.string.desk_buddy_milestone_kicker_house, milestone.newLevel)
        milestone.unlockedAccessory != null ->
          stringResource(R.string.desk_buddy_milestone_kicker_acc, milestone.newLevel)
        else ->
          stringResource(
            R.string.desk_buddy_milestone_kicker_level,
            milestone.previousLevel,
            milestone.newLevel,
          )
      }

    val titleText =
      when {
        milestone.unlockedHouse != null ->
          stringResource(
            R.string.desk_buddy_milestone_title_house,
            stringResource(houseStyleStringRes(milestone.unlockedHouse)),
          )
        milestone.unlockedAccessory != null ->
          stringResource(
            R.string.desk_buddy_milestone_title_acc,
            stringResource(accessoryStringRes(milestone.unlockedAccessory)),
            milestone.catName,
          )
        else ->
          stringResource(
            R.string.desk_buddy_milestone_title_level,
            milestone.catName,
            milestone.newLevel,
          )
      }

    val remainingXp = (milestone.nextXpTarget - uiState.state.xp).coerceAtLeast(1)
    val subtitleText =
      when {
        milestone.unlockedHouse != null ->
          stringResource(R.string.desk_buddy_milestone_sub_house, milestone.catName)
        milestone.unlockedAccessory != null ->
          stringResource(R.string.desk_buddy_milestone_sub_acc, milestone.catName)
        else ->
          stringResource(
            R.string.desk_buddy_milestone_sub_xp,
            remainingXp,
            milestone.newLevel + 1,
          )
      }

    val actionLabel =
      if (milestone.unlockedHouse != null || milestone.unlockedAccessory != null) {
        stringResource(R.string.desk_buddy_milestone_action_equip)
      } else {
        stringResource(R.string.desk_buddy_milestone_action_room)
      }

    Surface(
      shape = cardShape,
      color = colors.elevated,
      shadowElevation = 10.dp,
      modifier =
        Modifier.widthIn(max = 396.dp)
          .fillMaxWidth()
          .offset { IntOffset(0, animatedOffsetPx.roundToInt()) }
          .clip(cardShape)
          .border(1.dp, colors.borderStrong, cardShape)
          .pointerInput(milestone.id) {
            detectVerticalDragGestures(
              onDragEnd = {
                if (dragOffsetPx <= -dismissThresholdPx) {
                  onDismiss()
                } else {
                  dragOffsetPx = 0f
                }
              },
              onDragCancel = { dragOffsetPx = 0f },
              onVerticalDrag = { change, dragAmount ->
                change.consume()
                dragOffsetPx = (dragOffsetPx + dragAmount).coerceIn(-120f, 16f)
              },
            )
          }
          .clickable(role = Role.Button) { onOpenRoom(milestone) },
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        // Subtle 2dp countdown sweep anchored to the card edge.
        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(colors.tray)) {
          Box(
            modifier =
              Modifier.fillMaxWidth(timerProgress.value.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(colors.accent)
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(11.dp),
        ) {
          MilestonePixelPreview(
            milestone = milestone,
            uiState = uiState,
            hopPhase = hopPhase,
            frameShape = frameShape,
          )

          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = kickerText,
              color = colors.accent,
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              fontFamily = FontFamily.Monospace,
              letterSpacing = 0.4.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = titleText,
              color = colors.inkPrimary,
              fontSize = 13.5.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = subtitleText,
              color = colors.inkSecondary,
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          Box(
            modifier =
              Modifier.clip(actionShape)
                .background(colors.accent)
                .clickable(role = Role.Button) {
                  scope.launch { onOpenRoom(milestone) }
                }
                .padding(horizontal = 12.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = actionLabel,
              color = colors.onAccent,
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MilestonePixelPreview(
  milestone: MiawMilestoneEvent,
  uiState: DeskBuddyUiState,
  hopPhase: Boolean,
  frameShape: RoundedCornerShape,
) {
  val colors = SonanceStageTokens.colors
  val state = uiState.state
  val previewProps =
    remember(uiState.resolvedProps, milestone.unlockedAccessory) {
      val acc = milestone.unlockedAccessory ?: return@remember uiState.resolvedProps
      uiState.resolvedProps.copy(
        equippedHead = if (acc.slot == AccessorySlot.HEAD) acc else uiState.resolvedProps.equippedHead,
        equippedEye = if (acc.slot == AccessorySlot.EYE) acc else uiState.resolvedProps.equippedEye,
        equippedNeck = if (acc.slot == AccessorySlot.NECK) acc else uiState.resolvedProps.equippedNeck,
        equippedSide = if (acc.slot == AccessorySlot.SIDE) acc else uiState.resolvedProps.equippedSide,
      )
    }

  Box(
    modifier =
      Modifier.size(46.dp)
        .clip(frameShape)
        .background(colors.tray)
        .border(1.dp, colors.border, frameShape),
    contentAlignment = Alignment.Center,
  ) {
    if (milestone.unlockedHouse != null) {
      val unlockedHouse = milestone.unlockedHouse
      Canvas(modifier = Modifier.fillMaxSize().padding(5.dp)) {
        PixelHouseRenderer.drawPixelHouse(
          drawScope = this,
          tier = unlockedHouse.tier,
          style = unlockedHouse,
          isRuined = false,
          flameEvoStage = uiState.flameEvoStage,
        )
      }
    } else {
      val hopOffsetDp = if (hopPhase) (-3).dp else 0.dp
      Canvas(modifier = Modifier.size(36.dp).offset(y = hopOffsetDp)) {
        PixelCatRenderer.drawPixelCat(
          drawScope = this,
          animation = if (hopPhase) CatAnimationState.HAPPY_HOP else CatAnimationState.IDLE_SIT,
          palette = state.furPalette,
          props = previewProps,
          facingRight = true,
          showHeartBurst = true,
          happyEyesSmile = true,
          modelStyle = state.modelStyle,
        )
      }
    }
  }
}
