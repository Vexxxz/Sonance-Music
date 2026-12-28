package vex.sonance.app.ui.buddy

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import vex.sonance.app.R
import vex.sonance.app.buddy.CatAnimationState
import vex.sonance.app.buddy.CatHouseCorner
import vex.sonance.app.buddy.CatHouseStyle
import vex.sonance.app.buddy.CatHouseTier
import vex.sonance.app.buddy.DeskBuddyUiState
import vex.sonance.app.buddy.FlameEvoStage
import vex.sonance.app.buddy.HouseHealthState
import vex.sonance.app.buddy.PixelCatRenderer
import vex.sonance.app.buddy.PixelHouseRenderer
import vex.sonance.app.buddy.PixelHouseSprites
import vex.sonance.app.buddy.PixelHouseYardRenderer
import vex.sonance.app.ui.theme.SonanceStageTokens

private val HOUSE_WIDTH_DP = 148.dp
private val HOUSE_HEIGHT_DP = 138.dp
private val SMOKE_HEADROOM_DP = 32.dp
private val CAMPFIRE_WIDTH_DP = 36.dp
private val CAMPFIRE_HEIGHT_DP = 40.dp

/**
 * Standalone pixelated Cat House ("Rumah Miau") anchored in the bottom-left or bottom-right
 * corner below About in Settings. Displays the exterior yard evolution, flame stage, restore
 * shield count, and contextual recovery banner when the house is ruined or collapsed.
 */
@Composable
fun CatHouseSettingsCard(
  reducedMotion: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  onRecoveryClick: () -> Unit = onClick,
) {
  val colors = SonanceStageTokens.colors
  val haptics = LocalHapticFeedback.current
  val uiState = LocalDeskBuddyUiState.current ?: remember { DeskBuddyUiState() }
  val buddyState = uiState.state
  val corner = buddyState.houseCorner

  val shouldAnimate =
    (uiState.isStreakLit || (uiState.houseHealth == HouseHealthState.INTACT && uiState.isPlaying)) &&
      !reducedMotion
  var pixelAnimFrame by remember { mutableIntStateOf(0) }
  val lifecycleOwner = LocalLifecycleOwner.current
  LaunchedEffect(shouldAnimate, lifecycleOwner) {
    if (shouldAnimate) {
      lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
        while (true) {
          delay(260L)
          pixelAnimFrame = (pixelAnimFrame + 1) % 8
        }
      }
    } else {
      pixelAnimFrame = 0
    }
  }

  val defaultCatName = stringResource(R.string.desk_buddy_default_cat_name)
  val catDisplayName = buddyState.resolvedCatName(defaultCatName)
  val roomTitle = stringResource(R.string.desk_buddy_room_title, catDisplayName)
  val sceneInteractionSource = remember { MutableInteractionSource() }

  Column(
    modifier = modifier.fillMaxWidth().padding(top = 4.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // 1. Top status strip
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(
        modifier = Modifier.weight(1f).padding(end = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = roomTitle,
          color = colors.inkPrimary,
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text =
            stringResource(R.string.desk_buddy_level_badge, uiState.level) +
              " · " +
              stringResource(
                if (buddyState.isVisible) {
                  R.string.cat_house_status_roaming
                } else {
                  R.string.cat_house_status_resting
                }
              ),
          style = SonanceStageTokens.type.caption,
          color = colors.inkMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        FlameHealthStatusPill(uiState = uiState)
        RestoreShieldPill(uiState = uiState)
      }
    }

    // 2. Full-width layered exterior yard + campfire + house scene
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(176.dp)
          .semantics {
            contentDescription = roomTitle
            role = Role.Button
          }
          .hoverable(sceneInteractionSource)
          .focusable(interactionSource = sceneInteractionSource)
          .clickable(
            interactionSource = sceneInteractionSource,
            indication = null,
            role = Role.Button,
            onClick = {
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onClick()
            },
          ),
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        PixelHouseYardRenderer.drawExteriorYard(
          drawScope = this,
          evoStage = uiState.flameEvoStage,
          healthState = uiState.houseHealth,
          isPlaying = uiState.isPlaying,
          corner = corner,
          animFrame = pixelAnimFrame,
        )
      }

      Row(
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
      ) {
        if (corner == CatHouseCorner.RIGHT) {
          Spacer(Modifier.weight(1f))
          PixelCampfirePit(
            tier = uiState.houseTier,
            evoStage = uiState.flameEvoStage,
            isLit = uiState.isStreakLit,
            animFrame = pixelAnimFrame,
            modifier = Modifier.padding(bottom = 2.dp),
          )
          Spacer(Modifier.width(4.dp))
          PixelatedCatHouse(
            uiState = uiState,
            interactionSource = sceneInteractionSource,
            reducedMotion = reducedMotion,
            animFrame = pixelAnimFrame,
          )
        } else {
          PixelatedCatHouse(
            uiState = uiState,
            interactionSource = sceneInteractionSource,
            reducedMotion = reducedMotion,
            animFrame = pixelAnimFrame,
          )
          Spacer(Modifier.width(4.dp))
          PixelCampfirePit(
            tier = uiState.houseTier,
            evoStage = uiState.flameEvoStage,
            isLit = uiState.isStreakLit,
            animFrame = pixelAnimFrame,
            modifier = Modifier.padding(bottom = 2.dp),
          )
          Spacer(Modifier.weight(1f))
        }
      }
    }

    // 3. Contextual recovery notice when house is non-intact
    if (uiState.houseHealth != HouseHealthState.INTACT) {
      HouseRecoveryBanner(
        uiState = uiState,
        modifier =
          Modifier.clip(SonanceStageTokens.shapes.control)
            .clickable(role = Role.Button) {
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onRecoveryClick()
            },
      )
    }
  }
}

@Composable
internal fun FlameHealthStatusPill(
  uiState: DeskBuddyUiState,
  compact: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val isIntact = uiState.houseHealth == HouseHealthState.INTACT
  val accentColor =
    when (uiState.houseHealth) {
      HouseHealthState.INTACT -> colors.inkSecondary
      HouseHealthState.RUINED -> colors.warning
      HouseHealthState.DOWNGRADED,
      HouseHealthState.COLLAPSED -> colors.error
    }
  val containerColor =
    when (uiState.houseHealth) {
      HouseHealthState.INTACT -> colors.tray.copy(alpha = 0.9f)
      HouseHealthState.RUINED -> colors.warning.copy(alpha = 0.14f)
      HouseHealthState.DOWNGRADED,
      HouseHealthState.COLLAPSED -> colors.error.copy(alpha = 0.14f)
    }
  val labelText =
    if (isIntact) {
      "${uiState.state.streakDays}d · ${stringResource(R.string.desk_buddy_evo_badge, uiState.flameEvoStage.stageIndex)}"
    } else {
      stringResource(houseHealthStringRes(uiState.houseHealth))
    }

  Surface(
    shape = if (compact) CircleShape else SonanceStageTokens.shapes.tag,
    color = containerColor,
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp),
      modifier =
        Modifier.padding(
          horizontal = if (compact) 7.dp else 8.dp,
          vertical = if (compact) 2.dp else 4.dp,
        ),
    ) {
      Canvas(
        modifier =
          Modifier.size(
            width = if (compact) 8.dp else 10.dp,
            height = if (compact) 10.dp else 12.dp,
          )
      ) {
        PixelHouseRenderer.drawPixelFlame(
          drawScope = this,
          tier = uiState.houseTier,
          isLit = uiState.isStreakLit,
          evoStage = uiState.flameEvoStage,
        )
      }
      Text(
        text = labelText,
        style =
          if (compact) SonanceStageTokens.type.microTag.copy(fontSize = 10.sp)
          else SonanceStageTokens.type.microTag,
        color = accentColor,
        maxLines = 1,
      )
    }
  }
}

@Composable
internal fun RestoreShieldPill(
  uiState: DeskBuddyUiState,
  compact: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val hasTokens = uiState.monthlyRestoreRemaining > 0
  Surface(
    shape = if (compact) CircleShape else SonanceStageTokens.shapes.tag,
    color = colors.tray.copy(alpha = 0.9f),
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp),
      modifier =
        Modifier.padding(
          horizontal = if (compact) 6.dp else 7.dp,
          vertical = if (compact) 2.dp else 4.dp,
        ),
    ) {
      Canvas(
        modifier =
          Modifier.size(
            width = if (compact) 8.dp else 10.dp,
            height = if (compact) 10.dp else 12.dp,
          )
      ) {
        PixelHouseRenderer.drawPixelShield(
          drawScope = this,
          isAvailable = hasTokens,
        )
      }
      Text(
        text =
          stringResource(
            R.string.desk_buddy_restore_pill,
            uiState.monthlyRestoreRemaining,
            uiState.monthlyRestoreMax,
          ),
        style =
          if (compact) SonanceStageTokens.type.microTag.copy(fontSize = 10.sp)
          else SonanceStageTokens.type.microTag,
        color = if (hasTokens) colors.inkSecondary else colors.inkMuted,
        maxLines = 1,
      )
    }
  }
}

@Composable
internal fun HouseRecoveryBanner(
  uiState: DeskBuddyUiState,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val accentColor =
    if (uiState.houseHealth == HouseHealthState.RUINED) colors.warning else colors.error
  val shape = SonanceStageTokens.shapes.control

  Surface(
    shape = shape,
    color = accentColor.copy(alpha = 0.12f),
    modifier =
      modifier
        .fillMaxWidth()
        .border(1.dp, accentColor.copy(alpha = 0.42f), shape),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Canvas(modifier = Modifier.size(width = 10.dp, height = 12.dp)) {
        if (uiState.canUseRestorePoint) {
          PixelHouseRenderer.drawPixelShield(drawScope = this, isAvailable = true)
        } else {
          PixelHouseRenderer.drawPixelFlame(
            drawScope = this,
            tier = uiState.houseTier,
            isLit = false,
            evoStage = uiState.flameEvoStage,
          )
        }
      }
      Text(
        text = houseHealthBannerText(uiState),
        style = SonanceStageTokens.type.caption,
        color = colors.inkPrimary,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
internal fun houseHealthBannerText(uiState: DeskBuddyUiState): String {
  val targetStyle = uiState.nextRebuildTargetStyle ?: uiState.houseStyle
  val targetStyleName = stringResource(houseStyleStringRes(targetStyle))
  return when (uiState.houseHealth) {
    HouseHealthState.INTACT -> ""
    HouseHealthState.RUINED ->
      stringResource(
        R.string.desk_buddy_renovation_banner,
        uiState.daysUntilDowngradeOrCollapse,
        uiState.renovationMinutes,
        uiState.renovationTargetMinutes,
        uiState.renovationDayCount,
      )
    HouseHealthState.DOWNGRADED ->
      stringResource(
        R.string.desk_buddy_downgrade_banner,
        uiState.daysUntilDowngradeOrCollapse,
        targetStyleName,
        uiState.rebuildStreakDays,
        uiState.rebuildTargetDays,
        uiState.rebuildMinutes,
        uiState.rebuildTargetMinutes,
      )
    HouseHealthState.COLLAPSED ->
      stringResource(
        R.string.desk_buddy_collapsed_banner,
        targetStyleName,
        uiState.rebuildStreakDays,
        uiState.rebuildTargetDays,
        uiState.rebuildMinutes,
        uiState.rebuildTargetMinutes,
      )
  }
}

@StringRes
internal fun houseHealthStringRes(health: HouseHealthState): Int =
  when (health) {
    HouseHealthState.INTACT -> R.string.desk_buddy_health_ruined
    HouseHealthState.RUINED -> R.string.desk_buddy_health_ruined
    HouseHealthState.DOWNGRADED -> R.string.desk_buddy_health_downgraded
    HouseHealthState.COLLAPSED -> R.string.desk_buddy_health_collapsed
  }

@Composable
private fun PixelCampfirePit(
  tier: CatHouseTier,
  evoStage: FlameEvoStage,
  isLit: Boolean,
  animFrame: Int,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val flameOuterColor = Color(PixelHouseSprites.flameColorsForEvo(evoStage).first)
  val glowAlpha = if (isLit) (if (animFrame % 2 == 0) 0.28f else 0.18f) else 0f

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier,
  ) {
    Box(
      contentAlignment = Alignment.BottomCenter,
      modifier = Modifier.size(width = CAMPFIRE_WIDTH_DP, height = CAMPFIRE_HEIGHT_DP),
    ) {
      if (isLit) {
        Box(
          modifier =
            Modifier.size(34.dp)
              .background(
                Brush.radialGradient(
                  colors = listOf(flameOuterColor.copy(alpha = glowAlpha), Color.Transparent),
                ),
                shape = CircleShape,
              )
        )
      }
      Canvas(modifier = Modifier.fillMaxSize()) {
        PixelHouseRenderer.drawPixelCampfire(
          drawScope = this,
          tier = tier,
          isLit = isLit,
          animFrame = animFrame,
          evoStage = evoStage,
        )
      }
    }
    Box(
      modifier =
        Modifier.width(26.dp)
          .height(3.dp)
          .clip(CircleShape)
          .background(colors.inkPrimary.copy(alpha = 0.14f))
    )
  }
}

@Composable
private fun PixelatedCatHouse(
  uiState: DeskBuddyUiState,
  interactionSource: MutableInteractionSource,
  reducedMotion: Boolean,
  animFrame: Int,
) {
  val colors = SonanceStageTokens.colors
  val buddyState = uiState.state

  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue = if (isPressed) 0.94f else if (isHovered) 1.03f else 1f,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "pixelCatHouseScale",
    )

  val isSleepingInsideHouse = !buddyState.isVisible
  val isRuined = uiState.houseHealth != HouseHealthState.INTACT
  val doorwayBg =
    if (isSleepingInsideHouse) {
      Color(0xFF443326).copy(alpha = 0.96f)
    } else {
      colors.tray.copy(alpha = 0.96f)
    }

  val totalHeightDp = HOUSE_HEIGHT_DP + SMOKE_HEADROOM_DP
  val houseHeightFraction = HOUSE_HEIGHT_DP.value / totalHeightDp.value

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier =
      Modifier.graphicsLayer {
        scaleX = scale
        scaleY = scale
      },
  ) {
    Box(
      modifier = Modifier.width(HOUSE_WIDTH_DP).height(totalHeightDp),
      contentAlignment = Alignment.BottomCenter,
    ) {
      Box(
        modifier = Modifier.width(HOUSE_WIDTH_DP).height(HOUSE_HEIGHT_DP),
        contentAlignment = Alignment.BottomCenter,
      ) {
        // Recessed warm doorway backdrop behind the transparent 10x12 doorway opening in the pixel house grid
        Box(
          modifier =
            Modifier.padding(bottom = 6.dp)
              .width(54.dp)
              .height(62.dp)
              .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
              .background(if (isFocused) colors.accent.copy(alpha = 0.25f) else doorwayBg),
          contentAlignment = Alignment.BottomCenter,
        ) {
          if (isSleepingInsideHouse) {
            Canvas(modifier = Modifier.padding(bottom = 1.dp).size(48.dp)) {
              PixelCatRenderer.drawPixelCat(
                drawScope = this,
                animation = CatAnimationState.SLEEP_CURL,
                palette = buddyState.furPalette,
                props = uiState.resolvedProps,
                facingRight = true,
                showHeartBurst = false,
                happyEyesSmile = false,
                modelStyle = buddyState.modelStyle,
              )
            }
          }
        }

        // 100% pixel-art house facade layered around the doorway opening
        Canvas(modifier = Modifier.fillMaxSize()) {
          PixelHouseRenderer.drawPixelHouse(
            drawScope = this,
            tier = uiState.houseStyle.tier,
            style = uiState.houseStyle,
            isRuined = isRuined,
            flameEvoStage = uiState.flameEvoStage,
          )
        }
      }

      if (uiState.isStreakLit) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          PixelHouseRenderer.drawChimneySmoke(
            drawScope = this,
            tier = uiState.houseStyle.tier,
            style = uiState.houseStyle,
            animFrame = animFrame,
            houseHeightFraction = houseHeightFraction,
          )
        }
      }
    }

    // Ground pixel shadow beneath the house
    Box(
      modifier =
        Modifier.width(HOUSE_WIDTH_DP - 20.dp)
          .height(4.dp)
          .clip(CircleShape)
          .background(colors.inkPrimary.copy(alpha = 0.16f))
    )
  }
}

internal fun houseTierStringRes(tier: CatHouseTier): Int =
  when (tier) {
    CatHouseTier.WOOD -> R.string.desk_buddy_house_tier_wood
    CatHouseTier.LANTERN -> R.string.desk_buddy_house_tier_lantern
    CatHouseTier.BRICK -> R.string.desk_buddy_house_tier_brick
    CatHouseTier.CRYSTAL -> R.string.desk_buddy_house_tier_crystal
    CatHouseTier.GOLD -> R.string.desk_buddy_house_tier_gold
    CatHouseTier.CELESTIAL -> R.string.desk_buddy_house_tier_celestial
  }

internal fun houseStyleStringRes(style: CatHouseStyle): Int =
  when (style) {
    CatHouseStyle.COTTAGE -> R.string.desk_buddy_house_cottage
    CatHouseStyle.TEAHOUSE -> R.string.desk_buddy_house_teahouse
    CatHouseStyle.OBSERVATORY -> R.string.desk_buddy_house_observatory
    CatHouseStyle.GARDEN_LOFT -> R.string.desk_buddy_house_garden_loft
    CatHouseStyle.CASTLE -> R.string.desk_buddy_house_castle
    CatHouseStyle.PALACE -> R.string.desk_buddy_house_palace
  }
