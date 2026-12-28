package vex.sonance.app.ui.buddy

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import vex.sonance.app.R
import vex.sonance.app.buddy.AccessorySlot
import vex.sonance.app.buddy.CatAccessory
import vex.sonance.app.buddy.CatAnimationState
import vex.sonance.app.buddy.CatFurPalette
import vex.sonance.app.buddy.CatHouseCorner
import vex.sonance.app.buddy.CatHouseStyle
import vex.sonance.app.buddy.CatHouseTier
import vex.sonance.app.buddy.CatModelStyle
import vex.sonance.app.buddy.CatMood
import vex.sonance.app.buddy.CatSizePreset
import vex.sonance.app.buddy.DeskBuddyController
import vex.sonance.app.buddy.DeskBuddyRoamMode
import vex.sonance.app.buddy.DeskBuddyState
import vex.sonance.app.buddy.DeskBuddyUiState
import vex.sonance.app.buddy.FlameEvoStage
import vex.sonance.app.buddy.HouseHealthState
import vex.sonance.app.buddy.PixelCatRenderer
import vex.sonance.app.buddy.PixelHouseRenderer
import vex.sonance.app.buddy.PixelHouseYardRenderer
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageInputField
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion

/**
 * Compact floating customization and status popover ("Rumah Miau") anchored near the Desk Buddy
 * or centered when summoned while the cat is hidden.
 */
@Composable
fun KamarKucingPopover(
  uiState: DeskBuddyUiState,
  controller: DeskBuddyController,
  anchorOffset: IntOffset?,
  catSizePx: IntSize,
  initialTab: KamarKucingTab = KamarKucingTab.CAT,
  tabRequestVersion: Int = 0,
  onToggleParked: () -> Unit = { controller.toggleParked() },
  onDismiss: () -> Unit,
) {
  val density = LocalDensity.current
  val marginPx = with(density) { 12.dp.roundToPx() }
  val gapPx = with(density) { 8.dp.roundToPx() }

  val positionProvider =
    remember(anchorOffset, catSizePx, marginPx, gapPx) {
      object : PopupPositionProvider {
        override fun calculatePosition(
          anchorBounds: IntRect,
          windowSize: IntSize,
          layoutDirection: LayoutDirection,
          popupContentSize: IntSize,
        ): IntOffset {
          if (anchorOffset == null) {
            val centeredX = ((windowSize.width - popupContentSize.width) / 2).coerceAtLeast(marginPx)
            val centeredY = ((windowSize.height - popupContentSize.height) / 2).coerceAtLeast(marginPx)
            return IntOffset(centeredX, centeredY)
          }

          val maxX = (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx)
          val maxY = (windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(marginPx)
          val desiredX = anchorOffset.x + (catSizePx.width - popupContentSize.width) / 2
          val clampedX = desiredX.coerceIn(marginPx, maxX)

          val aboveY = anchorOffset.y - popupContentSize.height - gapPx
          val belowY = anchorOffset.y + catSizePx.height + gapPx
          val desiredY = if (aboveY >= marginPx) aboveY else belowY
          val clampedY = desiredY.coerceIn(marginPx, maxY)
          return IntOffset(clampedX, clampedY)
        }
      }
    }

  Popup(
    popupPositionProvider = positionProvider,
    onDismissRequest = onDismiss,
    properties =
      PopupProperties(
        focusable = true,
        dismissOnBackPress = true,
        dismissOnClickOutside = true,
      ),
  ) {
    KamarKucingCard(
      uiState = uiState,
      controller = controller,
      initialTab = initialTab,
      tabRequestVersion = tabRequestVersion,
      onToggleParked = onToggleParked,
      onDismiss = onDismiss,
    )
  }
}

@Composable
private fun KamarKucingCard(
  uiState: DeskBuddyUiState,
  controller: DeskBuddyController,
  initialTab: KamarKucingTab,
  tabRequestVersion: Int,
  onToggleParked: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val state = uiState.state
  val reducedMotion = rememberStageReducedMotion()
  var activeTab by remember { mutableStateOf(initialTab) }
  var activeSlot by remember { mutableStateOf(AccessorySlot.HEAD) }
  var isRenaming by remember { mutableStateOf(false) }
  var showGuideDialog by remember { mutableStateOf(false) }

  LaunchedEffect(tabRequestVersion) {
    activeTab = initialTab
    isRenaming = false
    showGuideDialog = false
  }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = colors.elevated,
    shadowElevation = 10.dp,
    modifier =
      Modifier.widthIn(min = 282.dp, max = 316.dp)
        .border(1.dp, colors.borderStrong, RoundedCornerShape(20.dp)),
  ) {
    Column(
      modifier = Modifier.verticalScroll(rememberScrollState()).padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      KamarKucingHeader(
        uiState = uiState,
        isRenaming = isRenaming,
        showGuideDialog = showGuideDialog,
        onToggleRename = {
          val next = !isRenaming
          isRenaming = next
          if (next) showGuideDialog = false
        },
        onToggleGuide = {
          val next = !showGuideDialog
          showGuideDialog = next
          if (next) isRenaming = false
        },
      )

      if (isRenaming) {
        RenameBuddySection(
          initialCatName = state.catName,
          onSave = { newCat ->
            controller.setCatName(newCat)
            isRenaming = false
          },
          onCancel = { isRenaming = false },
        )
      } else if (showGuideDialog) {
        GuideLegendSection(
          uiState = uiState,
          onClose = { showGuideDialog = false },
        )
      } else {
        // XP Progress bar & daily cooldown/cap info
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(colors.tray)
          ) {
            Box(
              modifier =
                Modifier.fillMaxWidth(uiState.xpProgress.coerceIn(0.04f, 1f))
                  .fillMaxHeight()
                  .clip(CircleShape)
                  .background(colors.accent)
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.desk_buddy_xp_progress, state.xp, uiState.currentLevelXpTarget),
              color = colors.inkMuted,
              fontSize = 9.sp,
              fontWeight = FontWeight.Medium,
            )
            Text(
              text =
                if (uiState.effectiveDailyListenXp >= uiState.dailyListenXpCap) {
                  stringResource(R.string.desk_buddy_daily_xp_cap_full)
                } else {
                  stringResource(
                    R.string.desk_buddy_daily_xp_cap,
                    uiState.effectiveDailyListenXp,
                    uiState.dailyListenXpCap,
                  )
                },
              color = colors.inkMuted,
              fontSize = 9.sp,
            )
          }
        }

        // Main 3-tab switcher (Cat setup, combinable Accessories wardrobe, and House style)
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(11.dp))
              .background(colors.tray)
              .padding(3.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          KamarKucingTab.entries.forEach { tab ->
            val selected = activeTab == tab
            Box(
              modifier =
                Modifier.weight(1f)
                  .clip(RoundedCornerShape(8.dp))
                  .background(if (selected) colors.elevated else colors.tray)
                  .clickable(role = Role.Tab) { activeTab = tab }
                  .padding(vertical = 6.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text =
                  stringResource(
                    when (tab) {
                      KamarKucingTab.CAT -> R.string.desk_buddy_tab_cat
                      KamarKucingTab.ACCESSORIES -> R.string.desk_buddy_tab_accessories
                      KamarKucingTab.HOUSE -> R.string.desk_buddy_tab_house
                    }
                  ),
                color = if (selected) colors.accent else colors.inkSecondary,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
              )
            }
          }
        }

        when (activeTab) {
          KamarKucingTab.CAT ->
            CatCustomizationTab(
              uiState = uiState,
              controller = controller,
            )
          KamarKucingTab.ACCESSORIES ->
            AccessoryWardrobeTab(
              uiState = uiState,
              activeSlot = activeSlot,
              onSelectSlot = { activeSlot = it },
              controller = controller,
            )
          KamarKucingTab.HOUSE ->
            HouseCustomizationTab(
              uiState = uiState,
              controller = controller,
              reducedMotion = reducedMotion,
            )
        }

        // Quick action toggles
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          QuickTogglePill(
            label =
              stringResource(
                if (state.isParked) R.string.desk_buddy_toggle_park else R.string.desk_buddy_toggle_walk
              ),
            iconRes = if (state.isParked) R.drawable.pause else R.drawable.play,
            highlighted = !state.isParked,
            onClick = onToggleParked,
            modifier = Modifier.weight(0.85f),
          )
          QuickTogglePill(
            label =
              stringResource(
                if (state.roamMode == DeskBuddyRoamMode.APP_WIDE) {
                  R.string.desk_buddy_mode_app_wide
                } else {
                  R.string.desk_buddy_mode_miniplayer
                }
              ),
            iconRes = R.drawable.tune,
            highlighted = state.roamMode == DeskBuddyRoamMode.APP_WIDE,
            onClick = {
              val nextMode =
                if (state.roamMode == DeskBuddyRoamMode.APP_WIDE) {
                  DeskBuddyRoamMode.PLAYER_AND_MINIPLAYER
                } else {
                  DeskBuddyRoamMode.APP_WIDE
                }
              controller.setRoamMode(nextMode)
            },
            modifier = Modifier.weight(1.0f),
          )
          QuickTogglePill(
            label =
              stringResource(
                if (state.isVisible) R.string.desk_buddy_send_home else R.string.desk_buddy_call_out
              ),
            iconRes = if (state.isVisible) R.drawable.home_outlined else R.drawable.play,
            highlighted = !state.isVisible,
            onClick = {
              controller.setVisible(!state.isVisible)
              onDismiss()
            },
            modifier = Modifier.weight(1.25f),
          )
        }
      }
    }
  }
}

@Composable
private fun GuideLegendSection(
  uiState: DeskBuddyUiState,
  onClose: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val cardShape = RoundedCornerShape(10.dp)

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        painter = painterResource(R.drawable.info),
        contentDescription = null,
        tint = colors.accent,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = stringResource(R.string.desk_buddy_guide_title),
        color = colors.inkPrimary,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
      )
    }

    GuideRuleItem(
      title = stringResource(R.string.desk_buddy_guide_house_title),
      description = stringResource(R.string.desk_buddy_guide_house_desc),
      shape = cardShape,
      iconContent = {
        Canvas(modifier = Modifier.size(20.dp)) {
          PixelHouseRenderer.drawPixelHouse(
            drawScope = this,
            tier = CatHouseTier.WOOD,
            style = CatHouseStyle.COTTAGE,
          )
        }
      },
    )

    GuideRuleItem(
      title = stringResource(R.string.desk_buddy_guide_flame_title),
      description = stringResource(R.string.desk_buddy_guide_flame_desc),
      shape = cardShape,
      iconContent = {
        Canvas(modifier = Modifier.size(width = 16.dp, height = 18.dp)) {
          PixelHouseRenderer.drawPixelFlame(
            drawScope = this,
            tier = uiState.houseTier,
            isLit = true,
            evoStage = FlameEvoStage.STAGE_4,
          )
        }
      },
    )

    GuideRuleItem(
      title = stringResource(R.string.desk_buddy_guide_decay_title),
      description = stringResource(R.string.desk_buddy_guide_decay_desc),
      shape = cardShape,
      iconContent = {
        Canvas(modifier = Modifier.size(20.dp)) {
          PixelHouseRenderer.drawPixelHouse(
            drawScope = this,
            tier = uiState.houseTier,
            style = uiState.houseStyle,
            isRuined = true,
          )
        }
      },
    )

    GuideRuleItem(
      title = stringResource(R.string.desk_buddy_guide_restore_title),
      description = stringResource(R.string.desk_buddy_guide_restore_desc),
      shape = cardShape,
      iconContent = {
        Canvas(modifier = Modifier.size(width = 16.dp, height = 18.dp)) {
          PixelHouseRenderer.drawPixelShield(
            drawScope = this,
            isAvailable = true,
          )
        }
      },
    )

    StageActionButton(
      label = stringResource(R.string.desk_buddy_guide_close),
      onClick = onClose,
      tone = StageButtonTone.Primary,
      minHeight = 34.dp,
      fillWidth = true,
    )
  }
}

@Composable
private fun GuideRuleItem(
  title: String,
  description: String,
  shape: RoundedCornerShape,
  iconContent: @Composable () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(shape)
        .background(colors.tray)
        .border(1.dp, colors.border, shape)
        .padding(horizontal = 9.dp, vertical = 7.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box(
      modifier = Modifier.size(24.dp),
      contentAlignment = Alignment.Center,
    ) {
      iconContent()
    }
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = title,
        color = colors.inkPrimary,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = description,
        color = colors.inkSecondary,
        fontSize = 9.sp,
        lineHeight = 12.sp,
      )
    }
  }
}

@Composable
private fun RenameBuddySection(
  initialCatName: String,
  onSave: (catName: String) -> Unit,
  onCancel: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  var catInput by remember(initialCatName) { mutableStateOf(initialCatName) }

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      text = stringResource(R.string.desk_buddy_rename_hint),
      color = colors.inkSecondary,
      fontSize = 10.sp,
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = stringResource(R.string.desk_buddy_rename_cat_label),
        color = colors.inkSecondary,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
      )
      StageInputField(
        value = catInput,
        onValueChange = { catInput = it.take(DeskBuddyState.MAX_BUDDY_NAME_LENGTH) },
        placeholder = stringResource(R.string.desk_buddy_default_cat_name),
        keyboardOptions =
          KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Done,
          ),
        keyboardActions = KeyboardActions(onDone = { onSave(catInput) }),
      )
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      StageActionButton(
        label = stringResource(android.R.string.cancel),
        onClick = onCancel,
        tone = StageButtonTone.Ghost,
        minHeight = 34.dp,
        modifier = Modifier.weight(1f),
      )
      StageActionButton(
        label = stringResource(R.string.save),
        onClick = { onSave(catInput) },
        tone = StageButtonTone.Primary,
        minHeight = 34.dp,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun CatCustomizationTab(
  uiState: DeskBuddyUiState,
  controller: DeskBuddyController,
) {
  val colors = SonanceStageTokens.colors
  val state = uiState.state

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    // Fur coat swatches
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(
        text = stringResource(R.string.desk_buddy_section_fur),
        color = colors.inkSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        CatFurPalette.entries.forEach { palette ->
          FurSwatchItem(
            palette = palette,
            selected = state.furPalette == palette,
            onClick = { controller.setFurPalette(palette) },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    // Model silhouette (Chibi vs Retro)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(
        text = stringResource(R.string.desk_buddy_section_model),
        color = colors.inkSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        CatModelStyle.entries.forEach { style ->
          SmallPillButton(
            label =
              stringResource(
                if (style == CatModelStyle.CHIBI) R.string.desk_buddy_model_chibi
                else R.string.desk_buddy_model_retro
              ),
            selected = state.modelStyle == style,
            onClick = { controller.setModelStyle(style) },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    // Coat size preset row
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(
        text = stringResource(R.string.desk_buddy_section_size),
        color = colors.inkSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        CatSizePreset.entries.forEach { preset ->
          SmallPillButton(
            label = stringResource(sizeStringRes(preset)),
            selected = state.sizePreset == preset,
            onClick = { controller.setSizePreset(preset) },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccessoryWardrobeTab(
  uiState: DeskBuddyUiState,
  activeSlot: AccessorySlot,
  onSelectSlot: (AccessorySlot) -> Unit,
  controller: DeskBuddyController,
) {
  val colors = SonanceStageTokens.colors
  val state = uiState.state
  val slotAccessories =
    remember(activeSlot) {
      CatAccessory.entries.filter { it != CatAccessory.NONE && it.slot == activeSlot }
    }

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = stringResource(R.string.desk_buddy_combine_hint),
        color = colors.inkSecondary,
        fontSize = 10.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      if (state.hasAnyEquipped()) {
        Text(
          text = stringResource(R.string.desk_buddy_clear_accessories),
          color = colors.accent,
          fontSize = 10.sp,
          fontWeight = FontWeight.SemiBold,
          modifier =
            Modifier.clip(RoundedCornerShape(6.dp))
              .clickable(role = Role.Button) { controller.clearAllAccessories() }
              .padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }
    }

    // Slot filter row with active indicator dot
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      AccessorySlot.entries.forEach { slot ->
        val selected = activeSlot == slot
        val hasEquippedInSlot = state.equippedForSlot(slot) != CatAccessory.NONE
        val shape = RoundedCornerShape(9.dp)
        Row(
          modifier =
            Modifier.weight(1f)
              .clip(shape)
              .background(if (selected) colors.accent.copy(alpha = 0.16f) else colors.tray)
              .border(
                width = if (selected) 1.3.dp else 1.dp,
                color = if (selected) colors.accent else colors.border,
                shape = shape,
              )
              .clickable(role = Role.Tab) { onSelectSlot(slot) }
              .padding(vertical = 5.dp, horizontal = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          if (hasEquippedInSlot) {
            Box(
              modifier =
                Modifier.size(5.dp)
                  .clip(CircleShape)
                  .background(colors.accent)
            )
            Spacer(Modifier.width(3.dp))
          }
          Text(
            text = stringResource(slotStringRes(slot)),
            color = if (selected) colors.accent else colors.inkSecondary,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      maxItemsInEachRow = 3,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      slotAccessories.forEach { accessory ->
        val isUnlocked = accessory in uiState.unlockedAccessories
        val isEquipped = state.equippedForSlot(accessory.slot) == accessory
        AccessoryChipItem(
          accessory = accessory,
          isUnlocked = isUnlocked,
          isEquipped = isEquipped,
          onClick = {
            if (isUnlocked) {
              controller.toggleAccessory(accessory)
            }
          },
          modifier = Modifier.width(86.dp),
        )
      }
    }
  }
}

@Composable
private fun HouseCustomizationTab(
  uiState: DeskBuddyUiState,
  controller: DeskBuddyController,
  reducedMotion: Boolean,
) {
  val colors = SonanceStageTokens.colors
  val state = uiState.state
  val isAuto = state.selectedHouseStyle == null
  val previewShape = RoundedCornerShape(12.dp)

  val shouldAnimatePreview =
    (uiState.isStreakLit || (uiState.houseHealth == HouseHealthState.INTACT && uiState.isPlaying)) &&
      !reducedMotion
  var previewAnimFrame by remember { mutableIntStateOf(0) }
  val lifecycleOwner = LocalLifecycleOwner.current
  LaunchedEffect(shouldAnimatePreview, lifecycleOwner) {
    if (shouldAnimatePreview) {
      lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
        while (true) {
          delay(260L)
          previewAnimFrame = (previewAnimFrame + 1) % 8
        }
      }
    } else {
      previewAnimFrame = 0
    }
  }

  Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
    // Live mini-scene preview framing exterior yard, campfire, and house
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(108.dp)
          .clip(previewShape)
          .background(colors.tray)
          .border(1.dp, colors.border, previewShape)
          .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        PixelHouseYardRenderer.drawExteriorYard(
          drawScope = this,
          evoStage = uiState.flameEvoStage,
          healthState = uiState.houseHealth,
          isPlaying = uiState.isPlaying,
          corner = state.houseCorner,
          animFrame = previewAnimFrame,
        )
      }

      Row(
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
      ) {
        if (state.houseCorner == CatHouseCorner.RIGHT) {
          Spacer(Modifier.weight(1f))
          MiniHousePreviewActors(
            uiState = uiState,
            animFrame = previewAnimFrame,
            houseFirst = false,
          )
        } else {
          MiniHousePreviewActors(
            uiState = uiState,
            animFrame = previewAnimFrame,
            houseFirst = true,
          )
          Spacer(Modifier.weight(1f))
        }
      }
    }

    // Contextual recovery banner and Restore Flame button when house is non-intact
    if (uiState.houseHealth != HouseHealthState.INTACT) {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        HouseRecoveryBanner(uiState = uiState)
        if (uiState.canUseRestorePoint) {
          StageActionButton(
            label =
              stringResource(
                R.string.desk_buddy_restore_flame_btn,
                uiState.monthlyRestoreRemaining,
                uiState.monthlyRestoreMax,
              ),
            onClick = { controller.useRestorePoint() },
            tone = StageButtonTone.Primary,
            minHeight = 34.dp,
            fillWidth = true,
          )
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = stringResource(R.string.desk_buddy_house_style_hint),
        color = colors.inkSecondary,
        fontSize = 10.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      Spacer(Modifier.width(6.dp))
      val autoShape = RoundedCornerShape(8.dp)
      Box(
        modifier =
          Modifier.clip(autoShape)
            .background(if (isAuto) colors.accent.copy(alpha = 0.16f) else colors.tray)
            .border(
              width = if (isAuto) 1.3.dp else 1.dp,
              color = if (isAuto) colors.accent else colors.border,
              shape = autoShape,
            )
            .clickable(role = Role.Button) { controller.setHouseStyle(null) }
            .padding(horizontal = 8.dp, vertical = 3.dp),
      ) {
        Text(
          text = stringResource(R.string.desk_buddy_house_auto),
          color = if (isAuto) colors.accent else colors.inkSecondary,
          fontSize = 10.sp,
          fontWeight = if (isAuto) FontWeight.Bold else FontWeight.SemiBold,
        )
      }
    }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          val row1 = CatHouseStyle.entries.take(3)
          row1.forEach { style ->
            val isUnlocked = style in uiState.unlockedHouseStyles
            val isActive = uiState.houseStyle == style
            HouseStyleChipItem(
              style = style,
              isUnlocked = isUnlocked,
              isSelected = isActive,
              onClick = {
                if (isUnlocked) {
                  controller.setHouseStyle(style)
                }
              },
              modifier = Modifier.weight(1f),
            )
          }
        }
        val row2 = CatHouseStyle.entries.drop(3)
        if (row2.isNotEmpty()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            row2.forEach { style ->
              val isUnlocked = style in uiState.unlockedHouseStyles
              val isActive = uiState.houseStyle == style
              HouseStyleChipItem(
                style = style,
                isUnlocked = isUnlocked,
                isSelected = isActive,
                onClick = {
                  if (isUnlocked) {
                    controller.setHouseStyle(style)
                  }
                },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(
        text = stringResource(R.string.desk_buddy_section_house_corner),
        color = colors.inkSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        CatHouseCorner.entries.forEach { cornerOption ->
          SmallPillButton(
            label =
              stringResource(
                if (cornerOption == CatHouseCorner.LEFT) R.string.desk_buddy_house_left
                else R.string.desk_buddy_house_right
              ),
            selected = state.houseCorner == cornerOption,
            onClick = { controller.setHouseCorner(cornerOption) },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}

@Composable
private fun HouseStyleChipItem(
  style: CatHouseStyle,
  isUnlocked: Boolean,
  isSelected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val shape = RoundedCornerShape(10.dp)
  val bgColor =
    when {
      isSelected -> colors.accent.copy(alpha = 0.16f)
      isUnlocked -> colors.tray
      else -> colors.disabledSurface
    }
  val borderColor =
    when {
      isSelected -> colors.accent
      isUnlocked -> colors.border
      else -> colors.border.copy(alpha = 0.5f)
    }
  val textColor =
    when {
      isSelected -> colors.accent
      isUnlocked -> colors.inkPrimary
      else -> colors.disabledInk
    }

  Column(
    modifier =
      modifier
        .clip(shape)
        .background(bgColor)
        .border(if (isSelected) 1.5.dp else 1.dp, borderColor, shape)
        .clickable(enabled = isUnlocked, role = Role.Button, onClick = onClick)
        .padding(horizontal = 6.dp, vertical = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Canvas(modifier = Modifier.size(30.dp)) {
      PixelHouseRenderer.drawPixelHouse(drawScope = this, tier = style.tier, style = style)
    }
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      if (!isUnlocked) {
        Icon(
          painter = painterResource(R.drawable.lock),
          contentDescription = null,
          tint = colors.disabledInk,
          modifier = Modifier.size(10.dp),
        )
      } else if (isSelected) {
        Icon(
          painter = painterResource(R.drawable.check),
          contentDescription = null,
          tint = colors.accent,
          modifier = Modifier.size(10.dp),
        )
      }
      Text(
        text = stringResource(houseStyleStringRes(style)),
        color = textColor,
        fontSize = 10.sp,
        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Text(
      text =
        if (style.unlockLevel <= 1) stringResource(R.string.desk_buddy_house_free)
        else stringResource(R.string.desk_buddy_level_badge, style.unlockLevel),
      color = if (isUnlocked) colors.inkSecondary else colors.inkMuted,
      fontSize = 9.sp,
      maxLines = 1,
    )
  }
}

@Composable
private fun MiniHousePreviewActors(
  uiState: DeskBuddyUiState,
  animFrame: Int,
  houseFirst: Boolean,
) {
  val colors = SonanceStageTokens.colors
  val buddyState = uiState.state
  val isRuined = uiState.houseHealth != HouseHealthState.INTACT
  val isSleepingInside = !buddyState.isVisible
  val doorwayBg =
    if (isSleepingInside) {
      Color(0xFF443326).copy(alpha = 0.96f)
    } else {
      colors.elevated.copy(alpha = 0.92f)
    }

  val houseWidth = 80.dp
  val houseHeight = 74.dp
  val smokeHeadroom = 18.dp
  val totalHeight = houseHeight + smokeHeadroom
  val houseHeightFraction = houseHeight.value / totalHeight.value

  val campfire: @Composable () -> Unit = {
    Canvas(modifier = Modifier.padding(bottom = 2.dp).size(width = 22.dp, height = 24.dp)) {
      PixelHouseRenderer.drawPixelCampfire(
        drawScope = this,
        tier = uiState.houseTier,
        isLit = uiState.isStreakLit,
        animFrame = animFrame,
        evoStage = uiState.flameEvoStage,
      )
    }
  }

  val house: @Composable () -> Unit = {
    Box(
      modifier = Modifier.width(houseWidth).height(totalHeight),
      contentAlignment = Alignment.BottomCenter,
    ) {
      Box(
        modifier = Modifier.width(houseWidth).height(houseHeight),
        contentAlignment = Alignment.BottomCenter,
      ) {
        Box(
          modifier =
            Modifier.padding(bottom = 3.dp)
              .width(29.dp)
              .height(33.dp)
              .clip(RoundedCornerShape(topStart = 11.dp, topEnd = 11.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
              .background(doorwayBg),
          contentAlignment = Alignment.BottomCenter,
        ) {
          if (isSleepingInside) {
            Canvas(modifier = Modifier.padding(bottom = 1.dp).size(26.dp)) {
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
  }

  Row(
    verticalAlignment = Alignment.Bottom,
    horizontalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    if (houseFirst) {
      house()
      campfire()
    } else {
      campfire()
      house()
    }
  }
}

@Composable
private fun SmallPillButton(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val pillShape = RoundedCornerShape(10.dp)
  Box(
    modifier =
      modifier
        .clip(pillShape)
        .background(if (selected) colors.accent.copy(alpha = 0.16f) else colors.tray)
        .border(
          width = if (selected) 1.5.dp else 1.dp,
          color = if (selected) colors.accent else colors.border,
          shape = pillShape,
        )
        .clickable(role = Role.Button, onClick = onClick)
        .padding(vertical = 6.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      color = if (selected) colors.accent else colors.inkSecondary,
      fontSize = 10.sp,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KamarKucingHeader(
  uiState: DeskBuddyUiState,
  isRenaming: Boolean,
  showGuideDialog: Boolean,
  onToggleRename: () -> Unit,
  onToggleGuide: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val state = uiState.state
  val catDisplayName = state.resolvedCatName(stringResource(R.string.desk_buddy_default_cat_name))
  val roomTitle = stringResource(R.string.desk_buddy_room_title, catDisplayName)

  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Box(
      modifier =
        Modifier.size(46.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(colors.tray)
          .border(1.dp, colors.border, RoundedCornerShape(12.dp)),
      contentAlignment = Alignment.Center,
    ) {
      Canvas(modifier = Modifier.size(38.dp)) {
        PixelCatRenderer.drawPixelCat(
          drawScope = this,
          animation = uiState.animation,
          palette = state.furPalette,
          props = uiState.resolvedProps,
          facingRight = true,
          showHeartBurst = false,
          happyEyesSmile =
            state.modelStyle == CatModelStyle.CHIBI &&
              (uiState.mood == CatMood.GROOVY || uiState.mood == CatMood.HAPPY),
          modelStyle = state.modelStyle,
        )
      }
    }

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier =
            Modifier.weight(1f, fill = false)
              .clip(RoundedCornerShape(6.dp))
              .clickable(role = Role.Button, onClick = onToggleRename),
        ) {
          Text(
            text = roomTitle,
            color = colors.inkPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          Box(
            modifier =
              Modifier.size(20.dp)
                .clip(CircleShape)
                .background(if (isRenaming) colors.accent.copy(alpha = 0.16f) else colors.tray),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              painter = painterResource(if (isRenaming) R.drawable.close else R.drawable.edit),
              contentDescription = stringResource(R.string.desk_buddy_rename_cd),
              tint = if (isRenaming) colors.accent else colors.inkSecondary,
              modifier = Modifier.size(11.dp),
            )
          }
        }

        Box(
          modifier =
            Modifier.size(20.dp)
              .clip(CircleShape)
              .background(if (showGuideDialog) colors.accent.copy(alpha = 0.16f) else colors.tray)
              .clickable(role = Role.Button, onClick = onToggleGuide),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            painter = painterResource(R.drawable.info),
            contentDescription = stringResource(R.string.desk_buddy_info_cd),
            tint = if (showGuideDialog) colors.accent else colors.inkSecondary,
            modifier = Modifier.size(11.dp),
          )
        }
      }
      FlowRow(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = colors.accent.copy(alpha = 0.16f),
        ) {
          Text(
            text = stringResource(R.string.desk_buddy_level_badge, uiState.level),
            color = colors.accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
          )
        }
        FlameHealthStatusPill(uiState = uiState, compact = true)
        RestoreShieldPill(uiState = uiState, compact = true)
        Text(
          text = stringResource(moodStringRes(uiState.mood)),
          color = colors.inkMuted,
          fontSize = 10.sp,
          maxLines = 1,
          modifier = Modifier.align(Alignment.CenterVertically),
        )
      }
    }
  }
}

@Composable
private fun FurSwatchItem(
  palette: CatFurPalette,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val composePalette = remember(palette) { PixelCatRenderer.composePalette(palette) }
  val shape = RoundedCornerShape(11.dp)

  Column(
    modifier =
      modifier
        .clip(shape)
        .background(if (selected) colors.accent.copy(alpha = 0.14f) else colors.tray)
        .border(
          width = if (selected) 1.5.dp else 1.dp,
          color = if (selected) colors.accent else colors.border,
          shape = shape,
        )
        .clickable(role = Role.Button, onClick = onClick)
        .padding(vertical = 6.dp, horizontal = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Row(
      modifier =
        Modifier.size(20.dp)
          .clip(CircleShape)
          .border(1.dp, composePalette.outline, CircleShape),
    ) {
      Box(
        modifier = Modifier.weight(1f).fillMaxHeight().background(composePalette.primary)
      )
      if (palette == CatFurPalette.CALICO) {
        Box(
          modifier = Modifier.weight(1f).fillMaxHeight().background(composePalette.innerEar)
        )
      }
      Box(
        modifier = Modifier.weight(1f).fillMaxHeight().background(composePalette.secondary)
      )
    }
    Text(
      text = stringResource(furStringRes(palette)),
      color = if (selected) colors.accent else colors.inkSecondary,
      fontSize = 10.sp,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun AccessoryChipItem(
  accessory: CatAccessory,
  isUnlocked: Boolean,
  isEquipped: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val shape = RoundedCornerShape(11.dp)
  val bgColor =
    when {
      isEquipped -> colors.accent.copy(alpha = 0.16f)
      isUnlocked -> colors.tray
      else -> colors.disabledSurface
    }
  val borderColor =
    when {
      isEquipped -> colors.accent
      isUnlocked -> colors.border
      else -> colors.border.copy(alpha = 0.5f)
    }
  val textColor =
    when {
      isEquipped -> colors.accent
      isUnlocked -> colors.inkPrimary
      else -> colors.disabledInk
    }

  Column(
    modifier =
      modifier
        .clip(shape)
        .background(bgColor)
        .border(if (isEquipped) 1.5.dp else 1.dp, borderColor, shape)
        .clickable(enabled = isUnlocked, role = Role.Button, onClick = onClick)
        .padding(horizontal = 6.dp, vertical = 7.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      if (!isUnlocked) {
        Icon(
          painter = painterResource(R.drawable.lock),
          contentDescription = null,
          tint = colors.disabledInk,
          modifier = Modifier.size(11.dp),
        )
      } else if (isEquipped) {
        Icon(
          painter = painterResource(R.drawable.check),
          contentDescription = null,
          tint = colors.accent,
          modifier = Modifier.size(11.dp),
        )
      }
      Text(
        text = stringResource(accessoryStringRes(accessory)),
        color = textColor,
        fontSize = 10.sp,
        fontWeight = if (isEquipped) FontWeight.Bold else FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    if (!isUnlocked) {
      val hintRes = unlockHintStringRes(accessory.unlockHintKey)
      if (hintRes != null) {
        Text(
          text = stringResource(hintRes),
          color = colors.inkMuted,
          fontSize = 9.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun QuickTogglePill(
  label: String,
  iconRes: Int,
  highlighted: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val shape = RoundedCornerShape(10.dp)
  Row(
    modifier =
      modifier
        .height(34.dp)
        .clip(shape)
        .background(if (highlighted) colors.accent.copy(alpha = 0.14f) else colors.tray)
        .border(
          width = 1.dp,
          color = if (highlighted) colors.accent.copy(alpha = 0.65f) else colors.border,
          shape = shape,
        )
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = null,
      tint = if (highlighted) colors.accent else colors.inkSecondary,
      modifier = Modifier.size(13.dp),
    )
    Spacer(Modifier.width(4.dp))
    Text(
      text = label,
      color = if (highlighted) colors.accent else colors.inkPrimary,
      fontSize = 11.sp,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@StringRes
private fun moodStringRes(mood: CatMood): Int =
  when (mood) {
    CatMood.CONTENT -> R.string.desk_buddy_mood_content
    CatMood.HAPPY -> R.string.desk_buddy_mood_happy
    CatMood.GROOVY -> R.string.desk_buddy_mood_groovy
    CatMood.COZY -> R.string.desk_buddy_mood_cozy
    CatMood.SLEEPY -> R.string.desk_buddy_mood_sleepy
  }

@StringRes
private fun furStringRes(palette: CatFurPalette): Int =
  when (palette) {
    CatFurPalette.ASH_TABBY -> R.string.desk_buddy_fur_ash_tabby
    CatFurPalette.TUXEDO -> R.string.desk_buddy_fur_tuxedo
    CatFurPalette.OREN -> R.string.desk_buddy_fur_oren
    CatFurPalette.PUTIH -> R.string.desk_buddy_fur_putih
    CatFurPalette.CALICO -> R.string.desk_buddy_fur_calico
  }

@StringRes
private fun sizeStringRes(preset: CatSizePreset): Int =
  when (preset) {
    CatSizePreset.MINI -> R.string.desk_buddy_size_mini
    CatSizePreset.COMPACT -> R.string.desk_buddy_size_compact
    CatSizePreset.NORMAL -> R.string.desk_buddy_size_normal
    CatSizePreset.LARGE -> R.string.desk_buddy_size_large
  }

@StringRes
private fun slotStringRes(slot: AccessorySlot): Int =
  when (slot) {
    AccessorySlot.HEAD -> R.string.desk_buddy_slot_head
    AccessorySlot.EYE -> R.string.desk_buddy_slot_eye
    AccessorySlot.NECK -> R.string.desk_buddy_slot_neck
    AccessorySlot.SIDE -> R.string.desk_buddy_slot_side
  }

@StringRes
internal fun accessoryStringRes(accessory: CatAccessory): Int =
  when (accessory) {
    CatAccessory.NONE -> R.string.desk_buddy_acc_none
    CatAccessory.BELL_COLLAR -> R.string.desk_buddy_acc_bell_collar
    CatAccessory.SCARF -> R.string.desk_buddy_acc_scarf
    CatAccessory.BEANIE -> R.string.desk_buddy_acc_beanie
    CatAccessory.RIBBON_CAP -> R.string.desk_buddy_acc_ribbon_cap
    CatAccessory.ROUND_SPECS -> R.string.desk_buddy_acc_round_specs
    CatAccessory.SUNGLASSES -> R.string.desk_buddy_acc_sunglasses
    CatAccessory.VINYL_TOY -> R.string.desk_buddy_acc_vinyl_toy
    CatAccessory.NIGHTCAP -> R.string.desk_buddy_acc_nightcap
    CatAccessory.BOWTIE -> R.string.desk_buddy_acc_bowtie
    CatAccessory.YARN_BALL -> R.string.desk_buddy_acc_yarn_ball
    CatAccessory.HEADPHONES -> R.string.desk_buddy_acc_headphones
    CatAccessory.HEART_CHARM -> R.string.desk_buddy_acc_heart_charm
    CatAccessory.WIZARD_HAT -> R.string.desk_buddy_acc_wizard_hat
    CatAccessory.CROWN -> R.string.desk_buddy_acc_crown
  }

@StringRes
private fun unlockHintStringRes(key: String): Int? =
  when (key) {
    "unlock_day_1" -> R.string.desk_buddy_unlock_day_1
    "unlock_listen_30m" -> R.string.desk_buddy_unlock_listen_30m
    "unlock_level_2" -> R.string.desk_buddy_unlock_level_2
    "unlock_listen_45m" -> R.string.desk_buddy_unlock_listen_45m
    "unlock_level_3" -> R.string.desk_buddy_unlock_level_3
    "unlock_streak_3" -> R.string.desk_buddy_unlock_streak_3
    "unlock_level_4" -> R.string.desk_buddy_unlock_level_4
    "unlock_likes_15" -> R.string.desk_buddy_unlock_likes_15
    "unlock_streak_5" -> R.string.desk_buddy_unlock_streak_5
    "unlock_level_5" -> R.string.desk_buddy_unlock_level_5
    "unlock_streak_7" -> R.string.desk_buddy_unlock_streak_7
    "unlock_level_7" -> R.string.desk_buddy_unlock_level_7
    "unlock_streak_14" -> R.string.desk_buddy_unlock_streak_14
    "unlock_level_9" -> R.string.desk_buddy_unlock_level_9
    else -> null
  }
