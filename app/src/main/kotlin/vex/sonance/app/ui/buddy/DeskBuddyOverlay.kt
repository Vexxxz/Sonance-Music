package vex.sonance.app.ui.buddy

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.abs
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.rememberCoroutineScope
import vex.sonance.app.R
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.buddy.CatAccessory
import vex.sonance.app.buddy.CatAnimationState
import vex.sonance.app.buddy.CatHouseCorner
import vex.sonance.app.buddy.CatModelStyle
import vex.sonance.app.buddy.CatMood
import vex.sonance.app.buddy.CatSurface
import vex.sonance.app.buddy.DeskBuddyController
import vex.sonance.app.buddy.DeskBuddyState
import vex.sonance.app.buddy.DeskBuddyUiState
import vex.sonance.app.buddy.PixelCatRenderer

/** Tab destinations inside [KamarKucingPopover]. */
enum class KamarKucingTab {
  CAT,
  ACCESSORIES,
  HOUSE,
}

/** Recall trigger provided at the app root to summon Kamar Kucing from Settings or Player menus. */
val LocalOpenKamarKucing = staticCompositionLocalOf<() -> Unit> { {} }

/** Recall trigger provided at the app root to open Kamar Kucing directly on the House tab. */
val LocalOpenKamarKucingHouse = staticCompositionLocalOf<() -> Unit> { {} }

/** Live Desk Buddy snapshot provided at the app root for status previews such as Settings' Cat House. */
val LocalDeskBuddyUiState = staticCompositionLocalOf<DeskBuddyUiState?> { null }

/** Setter provided at the app root to move the Settings Cat House between left and right corners. */
val LocalSetHouseCorner = staticCompositionLocalOf<(CatHouseCorner) -> Unit> { {} }

private val BASE_CAT_SIZE_DP = 56.dp
private val EXTENDED_CAT_WIDTH_DP = 74.dp
private const val WALK_TICK_MS = 120L
private const val STROLL_STEP_PX = 4.5f
private const val DASH_STEP_PX = 7.5f
private const val HEART_BURST_DURATION_MS = 1_200L
private val FALL_GRAVITY_EASING = CubicBezierEasing(0.45f, 0.0f, 1.0f, 0.85f)

/**
 * Non-blocking overlay rendering the pixel-art Desk Buddy cat inside its compact hit box and
 * hosting the floating [KamarKucingPopover] when tapped or recalled.
 */
@Composable
fun DeskBuddyOverlay(
  controller: DeskBuddyController,
  placement: DeskBuddyPlacement,
  isHardSuppressed: Boolean,
  openKamarSignal: Int,
  miniPlayerDismissSignal: Int = 0,
  isImeVisible: Boolean = false,
  onClearHiddenRequested: () -> Unit = { controller.setVisible(true) },
  modifier: Modifier = Modifier,
  openKamarHouseSignal: Int = 0,
  openKamarAccSignal: Int = 0,
) {
  val uiState by controller.uiState.collectAsState()
  val state = uiState.state
  val density = LocalDensity.current
  val haptics = LocalHapticFeedback.current
  val reducedMotion = rememberStageReducedMotion()
  val coroutineScope = rememberCoroutineScope()

  var popoverOpen by remember { mutableStateOf(false) }
  var allowHiddenPopover by remember { mutableStateOf(false) }
  var facingRight by remember { mutableStateOf(true) }
  var isDragging by remember { mutableStateOf(false) }
  var dragPixelX by remember { mutableFloatStateOf(0f) }
  var dragPixelY by remember { mutableFloatStateOf(0f) }
  var isFalling by remember { mutableStateOf(false) }
  var isLandingBounce by remember { mutableStateOf(false) }
  val fallXAnim = remember { Animatable(0f) }
  val fallYAnim = remember { Animatable(0f) }
  val fallSquashScaleX = remember { Animatable(1f) }
  val fallSquashScaleY = remember { Animatable(1f) }
  val fallTiltDeg = remember { Animatable(0f) }
  val pickupLiftAnim = remember { Animatable(0f) }
  var dragTiltJob by remember { mutableStateOf<Job?>(null) }
  var dropLandingJob by remember { mutableStateOf<Job?>(null) }
  var motionGeneration by remember { mutableIntStateOf(0) }
  var catBoxCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
  var lastCommittedCoords by remember { mutableStateOf<Triple<CatSurface, Float, Float>?>(null) }
  var lastRenderedCatOffset by remember { mutableStateOf<IntOffset?>(null) }
  var walkFrameToggle by remember { mutableStateOf(false) }
  var grooveBounceToggle by remember { mutableStateOf(false) }
  var midWalkHopTicks by remember { mutableIntStateOf(0) }
  var parkedHopActive by remember { mutableStateOf(false) }
  var roamPoseOverride by remember { mutableStateOf<CatAnimationState?>(null) }
  var showHeartBurst by remember { mutableStateOf(false) }
  var petHopActive by remember { mutableStateOf(false) }
  var lastHandledHeartToken by rememberSaveable { mutableLongStateOf(uiState.heartBurstToken) }
  var lastConsumedSignal by remember { mutableIntStateOf(openKamarSignal) }
  var lastConsumedHouseSignal by remember { mutableIntStateOf(openKamarHouseSignal) }
  var lastConsumedAccSignal by remember { mutableIntStateOf(openKamarAccSignal) }
  var requestedTab by remember { mutableStateOf(KamarKucingTab.CAT) }
  var tabRequestVersion by remember { mutableIntStateOf(0) }
  var lastConsumedDismissSignal by remember { mutableIntStateOf(miniPlayerDismissSignal) }

  LaunchedEffect(openKamarSignal, isHardSuppressed) {
    if (openKamarSignal > lastConsumedSignal && !isHardSuppressed) {
      lastConsumedSignal = openKamarSignal
      requestedTab = KamarKucingTab.CAT
      tabRequestVersion += 1
      allowHiddenPopover = placement is DeskBuddyPlacement.Hidden
      popoverOpen = true
    }
  }

  LaunchedEffect(openKamarHouseSignal, isHardSuppressed) {
    if (openKamarHouseSignal > lastConsumedHouseSignal && !isHardSuppressed) {
      lastConsumedHouseSignal = openKamarHouseSignal
      requestedTab = KamarKucingTab.HOUSE
      tabRequestVersion += 1
      allowHiddenPopover = placement is DeskBuddyPlacement.Hidden
      popoverOpen = true
    }
  }

  LaunchedEffect(openKamarAccSignal, isHardSuppressed) {
    if (openKamarAccSignal > lastConsumedAccSignal && !isHardSuppressed) {
      lastConsumedAccSignal = openKamarAccSignal
      requestedTab = KamarKucingTab.ACCESSORIES
      tabRequestVersion += 1
      allowHiddenPopover = placement is DeskBuddyPlacement.Hidden
      popoverOpen = true
    }
  }

  LaunchedEffect(isHardSuppressed, placement, isImeVisible) {
    if (isHardSuppressed) {
      popoverOpen = false
      allowHiddenPopover = false
      return@LaunchedEffect
    }
    when (placement) {
      is DeskBuddyPlacement.RoamArea -> allowHiddenPopover = false
      DeskBuddyPlacement.Hidden -> {
        if (popoverOpen && isImeVisible) {
          allowHiddenPopover = true
        } else if (!allowHiddenPopover) {
          popoverOpen = false
        }
      }
    }
  }

  LaunchedEffect(uiState.heartBurstToken) {
    if (uiState.heartBurstToken > lastHandledHeartToken) {
      lastHandledHeartToken = uiState.heartBurstToken
      showHeartBurst = true
      petHopActive = true
      delay(260L)
      petHopActive = false
      delay((HEART_BURST_DURATION_MS - 260L).coerceAtLeast(0L))
      showHeartBurst = false
    }
  }

  val activeSurface = (placement as? DeskBuddyPlacement.RoamArea)?.surface
  val (savedNormX, savedNormY) = savedCoordsForSurface(state, activeSurface ?: CatSurface.BROWSE)

  var currentNormX by remember(activeSurface) { mutableFloatStateOf(savedNormX) }
  var currentNormY by remember(activeSurface) { mutableFloatStateOf(savedNormY) }

  LaunchedEffect(activeSurface, savedNormX, savedNormY, state.isParked, isDragging, isFalling) {
    val surface = activeSurface ?: return@LaunchedEffect
    val committed = lastCommittedCoords
    if (committed != null && committed.first == surface) {
      val caughtUp =
        abs(savedNormX - committed.second) < 0.01f &&
          abs(savedNormY - committed.third) < 0.01f
      if (!caughtUp) return@LaunchedEffect
      lastCommittedCoords = null
    }
    if (!isDragging && !isFalling && state.isParked) {
      currentNormX = savedNormX
      currentNormY = savedNormY
    }
  }

  val roamArea = placement as? DeskBuddyPlacement.RoamArea
  LaunchedEffect(roamArea == null) {
    if (roamArea == null && !isFalling) {
      isDragging = false
    }
  }

  val latestArea by rememberUpdatedState(roamArea)
  val latestNormX by rememberUpdatedState(currentNormX)
  val latestNormY by rememberUpdatedState(currentNormY)
  val latestIsParked by rememberUpdatedState(state.isParked)
  val latestPopoverOpen by rememberUpdatedState(popoverOpen)
  val latestCatBoxCoords by rememberUpdatedState(catBoxCoords)
  val latestIsFalling by rememberUpdatedState(isFalling)
  val latestSizeScale by rememberUpdatedState(state.sizePreset.scale)
  val latestReducedMotion by rememberUpdatedState(reducedMotion)

  suspend fun animateLandingBounce(
    landingY: Float,
    dropPx: Float,
    squashX: Float = 1.18f,
    squashY: Float = 0.82f,
  ) {
    isLandingBounce = true
    val pressDepthPx = minOf(8f, dropPx * 0.10f)
    val reboundHeightPx = minOf(9f, dropPx * 0.13f)
    coroutineScope {
      launch { fallTiltDeg.animateTo(0f, tween(110)) }
      launch {
        fallSquashScaleX.animateTo(squashX, tween(65))
        fallSquashScaleX.animateTo(0.96f, tween(80))
        fallSquashScaleX.animateTo(1f, spring(dampingRatio = 0.52f, stiffness = 540f))
      }
      launch {
        fallSquashScaleY.animateTo(squashY, tween(65))
        fallSquashScaleY.animateTo(1.05f, tween(80))
        fallSquashScaleY.animateTo(1f, spring(dampingRatio = 0.52f, stiffness = 540f))
      }
      fallYAnim.animateTo(landingY + pressDepthPx, tween(65))
      fallYAnim.animateTo(landingY - reboundHeightPx, tween(85))
      fallYAnim.animateTo(landingY, spring(dampingRatio = 0.52f, stiffness = 540f))
    }
  }

  LaunchedEffect(miniPlayerDismissSignal) {
    if (miniPlayerDismissSignal <= lastConsumedDismissSignal) return@LaunchedEffect
    lastConsumedDismissSignal = miniPlayerDismissSignal
    val startOffset = lastRenderedCatOffset ?: return@LaunchedEffect
    if (isHardSuppressed || popoverOpen || isDragging) return@LaunchedEffect

    dropLandingJob?.cancel()
    val dismissGen = ++motionGeneration
    isFalling = true
    isLandingBounce = false
    try {
      fallXAnim.snapTo(startOffset.x.toFloat())
      fallYAnim.snapTo(startOffset.y.toFloat())
      fallSquashScaleX.snapTo(1f)
      fallSquashScaleY.snapTo(1f)
      fallTiltDeg.snapTo(0f)

      val targetArea =
        withTimeoutOrNull(180L) {
          snapshotFlow { latestArea }
            .filterNotNull()
            .filter { area ->
              val floorY = if (area.isHorizontalRailOnly) area.minY else area.maxY
              floorY > startOffset.y + 4f
            }
            .first()
        } ?: latestArea ?: return@LaunchedEffect

      val landingX = startOffset.x.toFloat().coerceIn(targetArea.minX, targetArea.maxX)
      val landingY = if (targetArea.isHorizontalRailOnly) targetArea.minY else targetArea.maxY
      val (landedNormX, _) = pixelOffsetToNormalized(landingX, landingY, targetArea)
      val landedNormY = if (targetArea.isHorizontalRailOnly) 0.5f else 1f
      currentNormX = landedNormX
      if (!targetArea.isHorizontalRailOnly) {
        currentNormY = landedNormY
      }
      if (latestIsParked) {
        lastCommittedCoords = Triple(targetArea.surface, landedNormX, landedNormY)
        controller.parkAt(targetArea.surface, landedNormX, landedNormY)
      }

      if (reducedMotion || landingY <= startOffset.y + 2f) {
        fallXAnim.snapTo(landingX)
        fallYAnim.snapTo(landingY)
        return@LaunchedEffect
      }

      val dropPx = (landingY - startOffset.y).coerceAtLeast(8f)
      val dropDurationMs = ((dropPx / 150f) * 210f).roundToInt().coerceIn(145, 300)
      val tiltTarget = if (facingRight) 8f else -8f

      launch { fallXAnim.animateTo(landingX, tween(dropDurationMs)) }
      launch { fallTiltDeg.animateTo(tiltTarget, tween(90)) }
      launch { fallSquashScaleX.animateTo(0.92f, tween(90)) }
      launch { fallSquashScaleY.animateTo(1.08f, tween(90)) }
      fallYAnim.animateTo(
        targetValue = landingY,
        animationSpec = tween(durationMillis = dropDurationMs, easing = FALL_GRAVITY_EASING),
      )

      animateLandingBounce(landingY = landingY, dropPx = dropPx)
    } finally {
      if (motionGeneration == dismissGen) {
        isFalling = false
        isLandingBounce = false
        fallTiltDeg.snapTo(0f)
        fallSquashScaleX.snapTo(1f)
        fallSquashScaleY.snapTo(1f)
      }
    }
  }

  LaunchedEffect(
    roamArea?.surface,
    state.isParked,
    state.modelStyle,
    uiState.mood,
    popoverOpen,
    isDragging,
    isFalling,
  ) {
    val isRetro = state.modelStyle == CatModelStyle.RETRO
    if (
      roamArea == null ||
        state.isParked ||
        uiState.mood == CatMood.SLEEPY ||
        uiState.mood == CatMood.COZY ||
        (!isRetro && uiState.mood == CatMood.HAPPY) ||
        popoverOpen ||
        isDragging ||
        isFalling
    ) {
      walkFrameToggle = false
      grooveBounceToggle = false
      midWalkHopTicks = 0
      roamPoseOverride = null
      return@LaunchedEffect
    }

    // Autonomous ROG OMNI-inspired roaming loop:
    // - CHIBI keeps walking while bouncing, smiling, and hopping during music.
    // - RETRO walks cleanly without smiling or dancing hops.
    var isMovingPhase = false
    var isDashing = false
    var restTicksRemaining = if (isRetro || uiState.mood == CatMood.GROOVY) 1 else 6
    var targetNormX = currentNormX
    var targetNormY = currentNormY
    var walkTickCounter = 0
    var restTickCounter = 0
    var nextHopAtTick = Random.nextInt(12, 22)
    if (isRetro || uiState.mood == CatMood.GROOVY) {
      roamPoseOverride = CatAnimationState.WALK_1
    }

    while (isActive) {
      delay(WALK_TICK_MS)

      if (!isMovingPhase) {
        val area = latestArea ?: break
        restTickCounter += 1
        if (
          !isRetro &&
            restTickCounter % 2 == 0 &&
            (roamPoseOverride == CatAnimationState.DANCE_BOB ||
              roamPoseOverride == CatAnimationState.HAPPY_HOP ||
              uiState.mood == CatMood.GROOVY)
        ) {
          walkFrameToggle = !walkFrameToggle
          grooveBounceToggle = !grooveBounceToggle
        }
        restTicksRemaining -= 1
        if (restTicksRemaining > 0) {
          continue
        }

        val canMoveX = area.maxX > area.minX + 2f
        val canMoveY = !area.isHorizontalRailOnly && area.maxY > area.minY + 2f
        if (!canMoveX && !canMoveY) {
          roamPoseOverride =
            if (!isRetro && uiState.mood == CatMood.GROOVY) CatAnimationState.DANCE_BOB
            else CatAnimationState.IDLE_SIT
          restTicksRemaining = 18
          continue
        }

        // Pick next target waypoint: bias half the trips toward corners/edges so the cat climbs & perches.
        var pickedX = currentNormX
        var pickedY = currentNormY
        for (attempt in 0 until 4) {
          val edgeOrCorner = Random.nextFloat() < 0.45f
          val candidateX =
            if (!canMoveX) currentNormX
            else if (edgeOrCorner && Random.nextBoolean()) {
              if (Random.nextBoolean()) Random.nextFloat() * 0.14f else 0.86f + Random.nextFloat() * 0.14f
            } else {
              0.05f + Random.nextFloat() * 0.90f
            }
          val candidateY =
            if (!canMoveY) 0.5f
            else if (edgeOrCorner && Random.nextBoolean()) {
              if (Random.nextBoolean()) Random.nextFloat() * 0.16f else 0.84f + Random.nextFloat() * 0.16f
            } else {
              0.08f + Random.nextFloat() * 0.84f
            }
          pickedX = candidateX.coerceIn(0f, 1f)
          pickedY = candidateY.coerceIn(0f, 1f)
          val curPx = normalizedToPixelOffset(currentNormX, currentNormY, area)
          val dstPx = normalizedToPixelOffset(pickedX, pickedY, area)
          val spanDist =
            hypot((area.maxX - area.minX).toDouble(), (area.maxY - area.minY).toDouble())
          val minTravelPx = minOf(72.0, (spanDist * 0.4).coerceAtLeast(8.0))
          if (hypot((dstPx.x - curPx.x).toDouble(), (dstPx.y - curPx.y).toDouble()) >= minTravelPx) {
            break
          }
        }

        targetNormX = pickedX
        targetNormY = pickedY
        isDashing = !isRetro && Random.nextFloat() < 0.22f
        isMovingPhase = true
        walkTickCounter = 0
        midWalkHopTicks = 0
        nextHopAtTick = Random.nextInt(12, 22)
        roamPoseOverride = CatAnimationState.WALK_1
        continue
      }

      walkTickCounter += 1
      if (!isRetro && uiState.mood == CatMood.GROOVY) {
        if (midWalkHopTicks > 0) {
          midWalkHopTicks -= 1
          roamPoseOverride = if (midWalkHopTicks > 0) CatAnimationState.HAPPY_HOP else CatAnimationState.WALK_1
        } else if (walkTickCounter >= nextHopAtTick) {
          midWalkHopTicks = 3
          nextHopAtTick = walkTickCounter + Random.nextInt(14, 24)
          roamPoseOverride = CatAnimationState.HAPPY_HOP
        }
      }
      val stepFlipModulo = if (isDashing) 1 else 2
      if (walkTickCounter % stepFlipModulo == 0) {
        walkFrameToggle = !walkFrameToggle
        if (!isRetro && uiState.mood == CatMood.GROOVY) {
          grooveBounceToggle = !grooveBounceToggle
        }
      }

      val area = latestArea ?: break
      val curPx = normalizedToPixelOffset(currentNormX, currentNormY, area)
      val dstPx = normalizedToPixelOffset(targetNormX, targetNormY, area)
      val dx = dstPx.x - curPx.x
      val dy = if (area.isHorizontalRailOnly) 0f else dstPx.y - curPx.y
      val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
      val stepPx = if (isDashing) DASH_STEP_PX else STROLL_STEP_PX

      if (dist <= stepPx || dist < 1f) {
        currentNormX = targetNormX
        if (!area.isHorizontalRailOnly) {
          currentNormY = targetNormY
        }
        isMovingPhase = false
        walkFrameToggle = false
        midWalkHopTicks = 0
        restTickCounter = 0
        val roll = Random.nextFloat()
        if (isRetro) {
          roamPoseOverride = CatAnimationState.IDLE_SIT
          restTicksRemaining = Random.nextInt(6, 14)
        } else if (uiState.mood == CatMood.GROOVY && roll < 0.20f) {
          // Keep walking continuously right away 20% of the time with a quick bounce.
          roamPoseOverride = CatAnimationState.HAPPY_HOP
          restTicksRemaining = 2
        } else {
          roamPoseOverride =
            when {
              uiState.mood == CatMood.GROOVY -> {
                if (roll < 0.65f) CatAnimationState.DANCE_BOB else CatAnimationState.HAPPY_HOP
              }
              roll < 0.55f -> CatAnimationState.IDLE_SIT
              roll < 0.85f -> CatAnimationState.YAWN
              else -> CatAnimationState.HAPPY_HOP
            }
          restTicksRemaining =
            if (uiState.mood == CatMood.GROOVY) Random.nextInt(5, 11) else Random.nextInt(14, 28)
        }
      } else {
        val ratio = stepPx / dist
        val nextX = (curPx.x + dx * ratio).coerceIn(area.minX, area.maxX)
        val nextY =
          if (area.isHorizontalRailOnly) area.minY
          else (curPx.y + dy * ratio).coerceIn(area.minY, area.maxY)
        if (dx > 0.5f) facingRight = true else if (dx < -0.5f) facingRight = false
        val (nx, ny) = pixelOffsetToNormalized(nextX, nextY, area)
        currentNormX = nx
        if (!area.isHorizontalRailOnly) {
          currentNormY = ny
        }
      }
    }
  }

  LaunchedEffect(
    roamArea != null,
    state.isParked,
    state.modelStyle,
    uiState.mood,
    popoverOpen,
    isDragging,
    isFalling,
  ) {
    if (
      roamArea != null &&
        state.isParked &&
        state.modelStyle == CatModelStyle.CHIBI &&
        uiState.mood == CatMood.GROOVY &&
        !popoverOpen &&
        !isDragging &&
        !isFalling
    ) {
      var parkedTick = 0
      while (isActive) {
        delay(WALK_TICK_MS * 2)
        parkedTick += 1
        walkFrameToggle = !walkFrameToggle
        grooveBounceToggle = !grooveBounceToggle
        parkedHopActive = parkedTick % 7 == 0
      }
    } else {
      grooveBounceToggle = false
      parkedHopActive = false
    }
  }

  val hasSideProp = uiState.resolvedProps.hasSideProp
  val sizeScale = state.sizePreset.scale
  val catHeightDp = BASE_CAT_SIZE_DP * sizeScale
  val catWidthDp = (if (hasSideProp) EXTENDED_CAT_WIDTH_DP else BASE_CAT_SIZE_DP) * sizeScale
  val catWidthPx = with(density) { catWidthDp.roundToPx() }
  val catHeightPx = with(density) { catHeightDp.roundToPx() }
  val isChibi = state.modelStyle == CatModelStyle.CHIBI
  val isJumpingPose =
    isChibi &&
      !isDragging &&
      !popoverOpen &&
      ((uiState.mood == CatMood.GROOVY && (midWalkHopTicks > 0 || parkedHopActive || roamPoseOverride == CatAnimationState.HAPPY_HOP)) ||
        uiState.animation == CatAnimationState.HAPPY_HOP)
  val grooveHopOffsetPx =
    when {
      isFalling -> 0
      petHopActive -> with(density) { (-5.dp * sizeScale).roundToPx() }
      isJumpingPose -> with(density) { (-6.dp * sizeScale).roundToPx() }
      isChibi && uiState.mood == CatMood.GROOVY && grooveBounceToggle && !isDragging && !popoverOpen ->
        with(density) { (-3.dp * sizeScale).roundToPx() }
      else -> 0
    }
  val catContentDescription = state.resolvedCatName(stringResource(R.string.desk_buddy_default_cat_name))

  val catPixelOffset =
    when {
      isFalling -> IntOffset(fallXAnim.value.roundToInt(), fallYAnim.value.roundToInt())
      roamArea != null -> {
        val baseOffset =
          if (isDragging) {
            Offset(dragPixelX, dragPixelY)
          } else {
            normalizedToPixelOffset(currentNormX, currentNormY, roamArea)
          }
        IntOffset(baseOffset.x.roundToInt(), baseOffset.y.roundToInt())
      }
      else -> null
    }

  SideEffect {
    if (!isFalling && !isHardSuppressed) {
      lastRenderedCatOffset = catPixelOffset
    }
  }

  val handleToggleParked: () -> Unit = {
    val area = latestArea
    if (!latestIsParked && area != null) {
      controller.parkAt(area.surface, latestNormX, latestNormY)
    } else {
      controller.toggleParked()
    }
  }
  val latestToggleParked by rememberUpdatedState(handleToggleParked)

  // Outer Box intentionally carries no pointer modifiers so background taps always pass through.
  Box(modifier = modifier.fillMaxSize()) {
    if ((roamArea != null || isFalling) && catPixelOffset != null) {
      val basePose =
        when {
          isDragging -> CatAnimationState.HAPPY_HOP
          isFalling && !isLandingBounce -> CatAnimationState.HAPPY_HOP
          isFalling && isLandingBounce -> CatAnimationState.IDLE_SIT
          !isChibi && state.isParked && uiState.mood != CatMood.SLEEPY ->
            CatAnimationState.IDLE_SIT
          !isChibi && !state.isParked && uiState.mood != CatMood.SLEEPY ->
            roamPoseOverride ?: CatAnimationState.WALK_1
          isChibi && petHopActive -> CatAnimationState.HAPPY_HOP
          state.isParked && uiState.mood == CatMood.GROOVY && parkedHopActive ->
            CatAnimationState.HAPPY_HOP
          state.isParked ||
            uiState.mood == CatMood.SLEEPY ||
            uiState.mood == CatMood.COZY ||
            uiState.mood == CatMood.HAPPY ->
            uiState.animation
          else -> roamPoseOverride ?: uiState.animation
        }
      val displayedAnimation =
        when {
          isDragging || isFalling -> basePose
          basePose == CatAnimationState.WALK_1 && walkFrameToggle && !state.isParked ->
            CatAnimationState.WALK_2
          isChibi && basePose == CatAnimationState.DANCE_BOB && walkFrameToggle ->
            CatAnimationState.IDLE_SIT
          else -> basePose
        }

      val isGroovySmile =
        isChibi &&
          (showHeartBurst ||
            uiState.mood == CatMood.GROOVY ||
            uiState.mood == CatMood.HAPPY ||
            isDragging)

      val finishDragGesture: () -> Unit = finishDrag@{
        if (!isDragging) return@finishDrag
        dragTiltJob?.cancel()
        val area = latestArea
        val landingY =
          if (area != null) {
            val (nx, ny) = pixelOffsetToNormalized(dragPixelX, dragPixelY, area)
            currentNormX = nx
            currentNormY = ny
            lastCommittedCoords = Triple(area.surface, nx, ny)
            controller.parkAt(area.surface, nx, ny)
            normalizedToPixelOffset(nx, ny, area).y
          } else {
            dragPixelY
          }
        val liftAtRelease = pickupLiftAnim.value
        val releaseGen = ++motionGeneration
        isFalling = !reducedMotion
        isLandingBounce = false
        isDragging = false
        dropLandingJob?.cancel()
        if (reducedMotion) {
          coroutineScope.launch {
            pickupLiftAnim.snapTo(0f)
            fallTiltDeg.snapTo(0f)
            fallSquashScaleX.snapTo(1f)
            fallSquashScaleY.snapTo(1f)
          }
          return@finishDrag
        }
        dropLandingJob =
          coroutineScope.launch {
            try {
              val dropDistancePx = (-liftAtRelease).coerceAtLeast(14f)
              fallXAnim.snapTo(dragPixelX)
              fallYAnim.snapTo(landingY + liftAtRelease)
              pickupLiftAnim.snapTo(0f)
              fallYAnim.animateTo(
                targetValue = landingY,
                animationSpec = tween(durationMillis = 85, easing = FALL_GRAVITY_EASING),
              )
              animateLandingBounce(
                landingY = landingY,
                dropPx = dropDistancePx,
                squashX = 1.15f,
                squashY = 0.85f,
              )
            } finally {
              if (motionGeneration == releaseGen) {
                isFalling = false
                isLandingBounce = false
                fallTiltDeg.snapTo(0f)
                fallSquashScaleX.snapTo(1f)
                fallSquashScaleY.snapTo(1f)
              }
            }
          }
      }
      val latestFinishDrag by rememberUpdatedState(finishDragGesture)

      Box(
        modifier =
          Modifier.offset {
              val liftPx = if (isFalling) 0 else pickupLiftAnim.value.roundToInt()
              IntOffset(catPixelOffset.x, catPixelOffset.y + grooveHopOffsetPx + liftPx)
            }
            .onGloballyPositioned { coords -> catBoxCoords = coords }
            .size(width = catWidthDp, height = catHeightDp)
            .semantics {
              contentDescription = catContentDescription
              role = Role.Button
            }
            .pointerInput(Unit) {
              detectTapGestures(
                onTap = {
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  controller.petCat()
                },
                onDoubleTap = { latestToggleParked() },
              )
            }
            .pointerInput(Unit) {
              var grabOffsetX = 0f
              var grabOffsetY = 0f
              var lastFingerRootX = 0f
              detectDragGestures(
                onDragStart = { downLocalPos ->
                  if (latestPopoverOpen) return@detectDragGestures
                  val area = latestArea ?: return@detectDragGestures
                  val startCoords = latestCatBoxCoords ?: return@detectDragGestures
                  val startFingerRoot = startCoords.localToRoot(downLocalPos)
                  val startPos =
                    if (latestIsFalling) {
                      Offset(
                        fallXAnim.value.coerceIn(area.minX, area.maxX),
                        if (area.isHorizontalRailOnly) area.minY
                        else fallYAnim.value.coerceIn(area.minY, area.maxY),
                      )
                    } else {
                      normalizedToPixelOffset(latestNormX, latestNormY, area)
                    }
                  motionGeneration += 1
                  dropLandingJob?.cancel()
                  dragTiltJob?.cancel()
                  isFalling = false
                  isLandingBounce = false
                  isDragging = true
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  dragPixelX = startPos.x
                  dragPixelY = startPos.y
                  grabOffsetX = startPos.x - startFingerRoot.x
                  grabOffsetY = startPos.y - startFingerRoot.y
                  lastFingerRootX = startFingerRoot.x
                  val liftPx = with(density) { (6.dp * latestSizeScale).toPx() }
                  if (!latestReducedMotion) {
                    coroutineScope.launch {
                      pickupLiftAnim.animateTo(
                        -liftPx,
                        spring(dampingRatio = 0.62f, stiffness = 520f),
                      )
                    }
                    coroutineScope.launch {
                      fallSquashScaleX.animateTo(
                        1.07f,
                        spring(dampingRatio = 0.62f, stiffness = 520f),
                      )
                    }
                    coroutineScope.launch {
                      fallSquashScaleY.animateTo(
                        1.07f,
                        spring(dampingRatio = 0.62f, stiffness = 520f),
                      )
                    }
                  }
                },
                onDrag = { change, _ ->
                  if (!isDragging || latestPopoverOpen) return@detectDragGestures
                  val area = latestArea ?: return@detectDragGestures
                  val currentCoords = latestCatBoxCoords ?: return@detectDragGestures
                  change.consume()
                  val fingerRoot = currentCoords.localToRoot(change.position)
                  val deltaX = fingerRoot.x - lastFingerRootX
                  lastFingerRootX = fingerRoot.x
                  val nextX = (fingerRoot.x + grabOffsetX).coerceIn(area.minX, area.maxX)
                  val nextY =
                    if (area.isHorizontalRailOnly) {
                      area.minY
                    } else {
                      (fingerRoot.y + grabOffsetY).coerceIn(area.minY, area.maxY)
                    }
                  if (deltaX > 0.5f) facingRight = true
                  else if (deltaX < -0.5f) facingRight = false
                  dragPixelX = nextX
                  dragPixelY = nextY
                  if (!latestReducedMotion) {
                    val targetTilt = (-deltaX * 1.15f).coerceIn(-18f, 18f)
                    dragTiltJob?.cancel()
                    dragTiltJob =
                      coroutineScope.launch {
                        fallTiltDeg.animateTo(
                          targetTilt,
                          spring(dampingRatio = 0.65f, stiffness = 620f),
                        )
                        delay(55L)
                        fallTiltDeg.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 320f))
                      }
                  }
                },
                onDragEnd = { latestFinishDrag() },
                onDragCancel = { latestFinishDrag() },
              )
            }
      ) {
        Canvas(
          modifier =
            Modifier.fillMaxSize().graphicsLayer {
              if (isDragging || isFalling) {
                transformOrigin =
                  if (isDragging) TransformOrigin(0.5f, 0.18f) else TransformOrigin(0.5f, 1f)
                scaleX = fallSquashScaleX.value
                scaleY = fallSquashScaleY.value
                rotationZ = fallTiltDeg.value
              }
            }
        ) {
          PixelCatRenderer.drawPixelCat(
            drawScope = this,
            animation = displayedAnimation,
            palette = state.furPalette,
            props = uiState.resolvedProps,
            facingRight = facingRight,
            showHeartBurst = showHeartBurst,
            happyEyesSmile = isGroovySmile,
            modelStyle = state.modelStyle,
          )
        }
      }
    }

    if (popoverOpen) {
      val lockedAnchorOffset = remember { catPixelOffset }
      val lockedCatSizePx = remember { IntSize(catWidthPx, catHeightPx) }
      KamarKucingPopover(
        uiState = uiState,
        controller = controller,
        anchorOffset = lockedAnchorOffset,
        catSizePx = lockedCatSizePx,
        initialTab = requestedTab,
        tabRequestVersion = tabRequestVersion,
        onToggleParked = handleToggleParked,
        onDismiss = {
          popoverOpen = false
          allowHiddenPopover = false
        },
      )
    }
  }
}

private fun savedCoordsForSurface(
  state: DeskBuddyState,
  surface: CatSurface,
): Pair<Float, Float> =
  when (surface) {
    CatSurface.BROWSE -> state.browseX to state.browseY
    CatSurface.PLAYER -> state.playerX to state.playerY
    CatSurface.MINI_PLAYER -> state.miniPlayerX to 0.5f
  }
