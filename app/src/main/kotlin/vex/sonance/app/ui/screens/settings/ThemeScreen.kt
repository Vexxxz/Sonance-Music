@file:OptIn(ExperimentalMaterial3Api::class)

package vex.sonance.app.ui.screens.settings

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.R
import vex.sonance.app.constants.AppIconTypeKey
import vex.sonance.app.constants.DarkModeKey
import vex.sonance.app.constants.DynamicThemeKey
import vex.sonance.app.constants.IsMonochromeThemeKey
import vex.sonance.app.constants.PureBlackKey
import vex.sonance.app.constants.SelectedThemeColorKey
import vex.sonance.app.constants.SonanceThemeKey
import vex.sonance.app.ui.component.SonanceSectionHeader
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.theme.DefaultThemeColor
import vex.sonance.app.ui.theme.SonancePalette
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.SonanceThemeId
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.ui.theme.drawFullPageThemeArt
import vex.sonance.app.ui.theme.drawThemeArt
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.ui.theme.resolveStageCardSurface
import vex.sonance.app.ui.theme.resolveStageColors
import vex.sonance.app.ui.theme.stageCardSurface
import vex.sonance.app.utils.AppIconType
import vex.sonance.app.utils.IconUtils
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference

@Composable
fun ThemeScreen(navController: NavController, highlightKey: String? = null) {
  val colors = SonanceStageTokens.colors
  val context = LocalContext.current
  val haptics = LocalHapticFeedback.current
  val reducedMotion = rememberStageReducedMotion()

  val (_, onDarkModeChange) = rememberEnumPreference(DarkModeKey, DarkMode.ON)
  val (_, onPureBlackChange) = rememberPreference(PureBlackKey, defaultValue = false)
  val (_, onMonochromeChange) = rememberPreference(IsMonochromeThemeKey, defaultValue = false)
  val (_, onDynamicThemeChange) = rememberPreference(DynamicThemeKey, defaultValue = false)
  val (_, onSelectedThemeColorChange) =
    rememberPreference(SelectedThemeColorKey, DefaultThemeColor.toArgb())
  val (sonanceThemeStr, onSonanceThemeChange) =
    rememberPreference(SonanceThemeKey, SonanceThemeId.OBSIDIAN.name)
  val (_, onAppIconTypeChange) = rememberPreference(AppIconTypeKey, AppIconType.OBSIDIAN.name)

  val activeThemeId = remember(sonanceThemeStr) { SonanceThemeId.fromString(sonanceThemeStr) }

  var appliedBanner by remember { mutableStateOf<String?>(null) }
  LaunchedEffect(appliedBanner) {
    if (appliedBanner != null) {
      delay(1800L)
      appliedBanner = null
    }
  }

  fun applyTheme(themeId: SonanceThemeId) {
    val palette = SonancePalette.fromThemeId(themeId)
    val iconType = IconUtils.iconForTheme(themeId)
    onSonanceThemeChange(themeId.name)
    onAppIconTypeChange(iconType.name)
    onSelectedThemeColorChange(palette.accent.toArgb())
    onDarkModeChange(if (palette.isDark) DarkMode.ON else DarkMode.OFF)
    onMonochromeChange(false)
    onDynamicThemeChange(false)
    if (themeId != SonanceThemeId.OBSIDIAN) {
      onPureBlackChange(false)
    }
    IconUtils.scheduleIconSync(context, iconType)
    (context as? Activity)?.let { IconUtils.syncSplashTheme(it, iconType) }
    haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
    appliedBanner = "Tema ${themeId.displayName} aktif"
  }

  Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

    Column(modifier = Modifier.fillMaxSize()) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier =
          Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .windowInsetsPadding(
              LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal)
            )
            .padding(horizontal = 18.dp, vertical = 12.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.weight(1f),
        ) {
          StageKeyButton(
            contentDescription = stringResource(R.string.cd_back),
            onClick = { navController.navigateUp() },
            size = 42.dp,
            shape = CircleShape,
          ) {
            Icon(
              painter = painterResource(R.drawable.arrow_back),
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          }
          Column {
            Text(
              text = "PALET & IKON",
              style = SonanceStageTokens.type.microTag,
              color = colors.accent,
            )
            Text(
              text = stringResource(R.string.choose_theme_title),
              style = SonanceStageTokens.type.stageHeadline,
              color = colors.inkPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Surface(
          shape = SonanceStageTokens.shapes.tag,
          color = colors.accent.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
        ) {
          Text(
            text = activeThemeId.displayName,
            style = SonanceStageTokens.type.microTag,
            color = colors.accent,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
          )
        }
      }

      AnimatedVisibility(
        visible = appliedBanner != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
      ) {
        StageStatusStrip(
          message = appliedBanner.orEmpty(),
          isSuccess = true,
        )
      }

      LazyColumn(
        modifier =
          Modifier
            .weight(1f)
            .fillMaxWidth()
            .windowInsetsPadding(
              LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal)
            ),
        contentPadding =
          PaddingValues(
            start = SonanceStageTokens.spacing.screenHorizontal,
            top = 8.dp,
            end = SonanceStageTokens.spacing.screenHorizontal,
            bottom =
              LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding() + 96.dp,
          ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item(key = "theme_list_header") {
          SonanceSectionHeader(title = stringResource(R.string.choose_theme_title))
          Text(
            text = stringResource(R.string.choose_theme_subtitle),
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
          )
        }

        items(
          items = SonanceThemeId.entries,
          key = { it.name },
          contentType = { "theme_specimen" },
        ) { themeId ->
          val themePalette = remember(themeId) { SonancePalette.fromThemeId(themeId) }
          ThemeSpecimenCard(
            themeId = themeId,
            palette = themePalette,
            isSelected = activeThemeId == themeId,
            reducedMotion = reducedMotion,
            onSelect = { applyTheme(themeId) },
          )
        }
      }
    }
  }
}

@Composable
private fun ThemeSpecimenCard(
  themeId: SonanceThemeId,
  palette: SonancePalette,
  isSelected: Boolean,
  reducedMotion: Boolean,
  onSelect: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val iconType = remember(themeId) { IconUtils.iconForTheme(themeId) }
  val interactionSource = remember(themeId) { MutableInteractionSource() }
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isPressed by interactionSource.collectIsPressedAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue = if (isPressed) 0.975f else if (isHovered) 1.015f else 1f,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "themeModuleScale",
    )

  val shape: Shape = SonanceStageTokens.shapes.sleeve
  val specimenSpec =
    resolveStageCardSurface(
      colors = colors,
      isSelected = isSelected,
      isHovered = isHovered,
      isFocused = isFocused,
    )
  val adjustedSpecimenSpec =
    if (isSelected) {
      specimenSpec.copy(
        borderColor = palette.accent,
        borderWidth = 1.8.dp,
        borderBrush = null,
      )
    } else {
      specimenSpec
    }

  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(if (isFocused) Modifier.border(2.dp, colors.accent, shape).padding(2.dp) else Modifier)
        .stageCardSurface(adjustedSpecimenSpec, shape)
        .hoverable(interactionSource)
        .focusable(interactionSource = interactionSource)
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          role = Role.RadioButton,
          onClick = onSelect,
        )
        .semantics {
          liveRegion = LiveRegionMode.Polite
        },
  ) {
    Box(modifier = Modifier.fillMaxWidth()) {
      Canvas(modifier = Modifier.matchParentSize()) {
        drawFullPageThemeArt(
          themeId = themeId,
          strokeColor = palette.accent,
          strokeWidth = 1.25.dp,
          baseAlpha = if (isSelected) 0.16f else 0.11f,
        )
      }

      Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = themeId.displayName,
            style = SonanceStageTokens.type.sectionTitle,
            color = colors.inkPrimary,
          )
          Text(
            text = themeId.tagline,
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        if (isSelected) {
          val badgeForeground = resolveStageColors(palette).onAccent
          Surface(
            shape = SonanceStageTokens.shapes.tag,
            color = palette.accent,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = badgeForeground,
                modifier = Modifier.size(13.dp),
              )
              Text(
                text = stringResource(R.string.status_active).uppercase(),
                style = SonanceStageTokens.type.microTag,
                color = badgeForeground,
              )
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = SonanceStageTokens.shapes.control,
          color = palette.surface,
          border = BorderStroke(1.dp, palette.border),
          modifier = Modifier.width(68.dp).fillMaxHeight(),
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
            Image(
              painter = painterResource(iconType.previewRes),
              contentDescription = themeId.displayName,
              contentScale = ContentScale.Crop,
              modifier =
                Modifier
                  .size(46.dp)
                  .clip(SonanceStageTokens.shapes.control)
                  .border(1.dp, palette.borderHighlight, SonanceStageTokens.shapes.control),
            )
          }
        }

        Surface(
          shape = SonanceStageTokens.shapes.control,
          color = palette.background,
          border = BorderStroke(1.dp, palette.border),
          modifier = Modifier.weight(1f).fillMaxHeight(),
        ) {
          Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.matchParentSize()) {
              drawThemeArt(
                themeId = themeId,
                strokeColor = palette.accent.copy(alpha = if (palette.isDark) 0.38f else 0.32f),
                strokeWidth = 1.4.dp,
              )
            }

            Column(
              modifier = Modifier.padding(10.dp),
              verticalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = stringResource(R.string.theme_preview_now_playing).uppercase(),
                  style = SonanceStageTokens.type.microTag,
                  color = palette.accent,
                  maxLines = 1,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  listOf(palette.surface, palette.card, palette.secondary, palette.accent).forEach {
                    swatch ->
                    Box(
                      modifier =
                        Modifier
                          .size(10.dp)
                          .clip(CircleShape)
                          .background(swatch)
                          .border(0.5.dp, palette.borderHighlight, CircleShape)
                    )
                  }
                }
              }

              Spacer(Modifier.height(8.dp))

              Surface(
                shape = SonanceStageTokens.shapes.tag,
                color = palette.card.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, palette.border),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 7.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                      text = stringResource(R.string.theme_preview_featured_song),
                      style = SonanceStageTokens.type.caption,
                      color = palette.textHigh,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Box(
                      modifier =
                        Modifier
                          .fillMaxWidth()
                          .height(3.dp)
                          .clip(CircleShape)
                          .background(palette.border)
                    ) {
                      Box(
                        modifier =
                          Modifier
                            .fillMaxWidth(0.64f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(palette.accent)
                      )
                    }
                  }
                  val previewPlayTint = resolveStageColors(palette).onAccent
                  Box(
                    modifier =
                      Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(palette.accent),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.PlayArrow,
                      contentDescription = null,
                      tint = previewPlayTint,
                      modifier = Modifier.size(15.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
    }
  }
}
