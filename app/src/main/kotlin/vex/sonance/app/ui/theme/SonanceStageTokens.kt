package vex.sonance.app.ui.theme

import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class StageColors(
  val isDark: Boolean,
  val canvas: Color,
  val tray: Color,
  val sleeve: Color,
  val sleeveAlt: Color,
  val elevated: Color,
  val dock: Color,
  val scrim: Color,
  val border: Color,
  val borderStrong: Color,
  val inkPrimary: Color,
  val inkSecondary: Color,
  val inkMuted: Color,
  val accent: Color,
  val onAccent: Color,
  val secondary: Color,
  val onSecondary: Color,
  val success: Color,
  val onSuccess: Color,
  val warning: Color,
  val error: Color,
  val onError: Color,
  val disabledSurface: Color,
  val disabledInk: Color,
)

@Immutable
data class StageRadii(
  val tag: Dp = 6.dp,
  val control: Dp = 10.dp,
  val row: Dp = 12.dp,
  val sleeveTopStart: Dp = 12.dp,
  val sleeveTopEnd: Dp = 12.dp,
  val sleeveBottomEnd: Dp = 12.dp,
  val sleeveBottomStart: Dp = 12.dp,
  val stageHero: Dp = 14.dp,
  val sheet: Dp = 20.dp,
)

@Immutable
data class StageShapes(
  val tag: CornerBasedShape,
  val control: CornerBasedShape,
  val row: CornerBasedShape,
  val sleeve: CornerBasedShape,
  val sleeveMirror: CornerBasedShape,
  val stageHero: CornerBasedShape,
  val deck: CornerBasedShape,
  val sheet: CornerBasedShape,
  val orb: CornerBasedShape = CircleShape,
)

@Immutable
data class StageSpacing(
  val xxs: Dp = 4.dp,
  val xs: Dp = 6.dp,
  val sm: Dp = 10.dp,
  val md: Dp = 14.dp,
  val lg: Dp = 18.dp,
  val xl: Dp = 22.dp,
  val screenHorizontal: Dp = 14.dp,
  val sectionGap: Dp = 12.dp,
  val bottomClearance: Dp = 104.dp,
)

@Immutable
data class StageMotion(
  val pressMs: Int = 120,
  val stateMs: Int = 170,
  val panelMs: Int = 220,
  val easing: CubicBezierEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
  val emphasizedEasing: CubicBezierEasing = CubicBezierEasing(0.20f, 0f, 0f, 1f),
) {
  fun <T> spec(durationMs: Int = stateMs, reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
    if (reducedMotion) snap() else tween(durationMillis = durationMs, easing = easing)

  fun <T> panelSpec(reducedMotion: Boolean = false): AnimationSpec<T> =
    if (reducedMotion) snap() else tween(durationMillis = panelMs, easing = easing)

  fun <T> springSnappy(reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
    if (reducedMotion) snap()
    else spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)

  fun <T> springExpressive(reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
    if (reducedMotion) snap()
    else spring(dampingRatio = 0.74f, stiffness = 420f)

  fun <T> springGentle(reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
    if (reducedMotion) snap()
    else spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessLow)

  fun dockContainerBoundsSpec(reducedMotion: Boolean = false): FiniteAnimationSpec<Rect> =
    if (reducedMotion) snap()
    else spring(dampingRatio = 0.82f, stiffness = 440f)

  fun dockSharedElementSpec(reducedMotion: Boolean = false): FiniteAnimationSpec<Rect> =
    if (reducedMotion) snap()
    else spring(dampingRatio = 0.84f, stiffness = 460f)

  fun <T> dockSatelliteDetachSpec(reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
    if (reducedMotion) snap()
    else spring(dampingRatio = 0.72f, stiffness = 520f)

  fun dockCornerMorphSpec(reducedMotion: Boolean = false): FiniteAnimationSpec<Dp> =
    if (reducedMotion) snap()
    else spring(dampingRatio = 0.85f, stiffness = 420f)

  fun dockPressFeedbackSpec(reducedMotion: Boolean = false): FiniteAnimationSpec<Float> =
    if (reducedMotion) snap()
    else spring(dampingRatio = 0.75f, stiffness = 600f)

  fun tabSlideEnter(forward: Boolean, reducedMotion: Boolean): EnterTransition {
    if (reducedMotion) return fadeIn(tween(90))
    val offsetSpec = tween<IntOffset>(300, easing = emphasizedEasing)
    val scalarSpec = tween<Float>(300, easing = emphasizedEasing)
    return slideInHorizontally(animationSpec = offsetSpec) { if (forward) it / 10 else -it / 10 } +
      scaleIn(initialScale = 0.965f, animationSpec = scalarSpec) +
      fadeIn(tween(240, easing = emphasizedEasing))
  }

  fun tabSlideExit(forward: Boolean, reducedMotion: Boolean): ExitTransition {
    if (reducedMotion) return fadeOut(tween(80))
    val offsetSpec = tween<IntOffset>(280, easing = emphasizedEasing)
    val scalarSpec = tween<Float>(280, easing = emphasizedEasing)
    return slideOutHorizontally(animationSpec = offsetSpec) { if (forward) -it / 12 else it / 12 } +
      scaleOut(targetScale = 0.975f, animationSpec = scalarSpec) +
      fadeOut(tween(200, easing = emphasizedEasing))
  }

  fun settingsPushEnter(reducedMotion: Boolean): EnterTransition {
    if (reducedMotion) return fadeIn(tween(90))
    val offsetSpec = tween<IntOffset>(320, easing = emphasizedEasing)
    return slideInHorizontally(animationSpec = offsetSpec) { it / 5 } +
      scaleIn(initialScale = 0.985f, animationSpec = tween(300, easing = emphasizedEasing)) +
      fadeIn(tween(220, easing = emphasizedEasing))
  }

  fun settingsBackdropExit(reducedMotion: Boolean): ExitTransition {
    if (reducedMotion) return fadeOut(tween(80))
    val offsetSpec = tween<IntOffset>(300, easing = emphasizedEasing)
    return slideOutHorizontally(animationSpec = offsetSpec) { -it / 10 } +
      scaleOut(targetScale = 0.97f, animationSpec = tween(300, easing = emphasizedEasing)) +
      fadeOut(tween(210, easing = emphasizedEasing))
  }

  fun settingsBackdropPopEnter(reducedMotion: Boolean): EnterTransition {
    if (reducedMotion) return fadeIn(tween(90))
    val offsetSpec = tween<IntOffset>(300, easing = emphasizedEasing)
    return slideInHorizontally(animationSpec = offsetSpec) { -it / 10 } +
      scaleIn(initialScale = 0.97f, animationSpec = tween(300, easing = emphasizedEasing)) +
      fadeIn(tween(230, easing = emphasizedEasing))
  }

  fun settingsPushPopExit(reducedMotion: Boolean): ExitTransition {
    if (reducedMotion) return fadeOut(tween(80))
    val offsetSpec = tween<IntOffset>(280, easing = emphasizedEasing)
    return slideOutHorizontally(animationSpec = offsetSpec) { it / 4 } +
      scaleOut(targetScale = 0.985f, animationSpec = tween(260, easing = emphasizedEasing)) +
      fadeOut(tween(190, easing = emphasizedEasing))
  }

  fun detailLiftEnter(reducedMotion: Boolean): EnterTransition {
    if (reducedMotion) return fadeIn(tween(90))
    val offsetSpec = tween<IntOffset>(340, easing = emphasizedEasing)
    val scalarSpec = tween<Float>(340, easing = emphasizedEasing)
    return slideInVertically(animationSpec = offsetSpec) { it / 16 } +
      scaleIn(initialScale = 0.93f, animationSpec = scalarSpec) +
      fadeIn(tween(240, easing = emphasizedEasing))
  }

  fun detailBackdropExit(reducedMotion: Boolean): ExitTransition {
    if (reducedMotion) return fadeOut(tween(80))
    val scalarSpec = tween<Float>(310, easing = emphasizedEasing)
    return scaleOut(targetScale = 0.955f, animationSpec = scalarSpec) +
      fadeOut(tween(210, easing = emphasizedEasing))
  }

  fun detailBackdropPopEnter(reducedMotion: Boolean): EnterTransition {
    if (reducedMotion) return fadeIn(tween(90))
    val scalarSpec = tween<Float>(310, easing = emphasizedEasing)
    return scaleIn(initialScale = 0.955f, animationSpec = scalarSpec) +
      fadeIn(tween(250, easing = emphasizedEasing))
  }

  fun detailLiftPopExit(reducedMotion: Boolean): ExitTransition {
    if (reducedMotion) return fadeOut(tween(80))
    val offsetSpec = tween<IntOffset>(300, easing = emphasizedEasing)
    val scalarSpec = tween<Float>(300, easing = emphasizedEasing)
    return slideOutVertically(animationSpec = offsetSpec) { it / 16 } +
      scaleOut(targetScale = 0.93f, animationSpec = scalarSpec) +
      fadeOut(tween(200, easing = emphasizedEasing))
  }

  fun modalScaleEnter(reducedMotion: Boolean): EnterTransition {
    if (reducedMotion) return fadeIn(tween(90))
    return scaleIn(initialScale = 0.90f, animationSpec = tween(280, easing = emphasizedEasing)) +
      fadeIn(tween(220, easing = emphasizedEasing))
  }

  fun modalScaleExit(reducedMotion: Boolean): ExitTransition {
    if (reducedMotion) return fadeOut(tween(80))
    return scaleOut(targetScale = 0.92f, animationSpec = tween(220, easing = emphasizedEasing)) +
      fadeOut(tween(180, easing = emphasizedEasing))
  }
}

@Immutable
data class StageTypography(
  val stageDisplay: TextStyle =
    TextStyle(
      fontFamily = OutfitFontFamily,
      fontWeight = FontWeight.Bold,
      fontSize = 20.sp,
      lineHeight = 25.sp,
      letterSpacing = (-0.3).sp,
    ),
  val stageHeadline: TextStyle =
    TextStyle(
      fontFamily = OutfitFontFamily,
      fontWeight = FontWeight.Bold,
      fontSize = 17.sp,
      lineHeight = 22.sp,
      letterSpacing = (-0.2).sp,
    ),
  val sectionTitle: TextStyle =
    TextStyle(
      fontFamily = OutfitFontFamily,
      fontWeight = FontWeight.SemiBold,
      fontSize = 14.5.sp,
      lineHeight = 19.sp,
      letterSpacing = (-0.1).sp,
    ),
  val labelStrong: TextStyle =
    TextStyle(
      fontFamily = PlusJakartaSansFontFamily,
      fontWeight = FontWeight.SemiBold,
      fontSize = 13.sp,
      lineHeight = 17.sp,
    ),
  val body: TextStyle =
    TextStyle(
      fontFamily = PlusJakartaSansFontFamily,
      fontWeight = FontWeight.Normal,
      fontSize = 13.sp,
      lineHeight = 18.sp,
    ),
  val caption: TextStyle =
    TextStyle(
      fontFamily = PlusJakartaSansFontFamily,
      fontWeight = FontWeight.Medium,
      fontSize = 11.sp,
      lineHeight = 15.sp,
    ),
  val microTag: TextStyle =
    TextStyle(
      fontFamily = PlusJakartaSansFontFamily,
      fontWeight = FontWeight.Bold,
      fontSize = 9.5.sp,
      lineHeight = 12.sp,
      letterSpacing = 0.55.sp,
    ),
  val numericTabular: TextStyle =
    TextStyle(
      fontFamily = PlusJakartaSansFontFamily,
      fontWeight = FontWeight.SemiBold,
      fontSize = 11.sp,
      lineHeight = 14.sp,
      fontFeatureSettings = "tnum",
    ),
) {
  val stageTitle: TextStyle
    get() = stageHeadline

  val title: TextStyle
    get() = sectionTitle
}

object SonanceStageTokens {
  val radii = StageRadii()
  val spacing = StageSpacing()
  val motion = StageMotion()
  val type = StageTypography()

  val shapes =
    StageShapes(
      tag = RoundedCornerShape(radii.tag),
      control = RoundedCornerShape(radii.control),
      row = RoundedCornerShape(radii.row),
      sleeve =
        RoundedCornerShape(
          topStart = radii.sleeveTopStart,
          topEnd = radii.sleeveTopEnd,
          bottomEnd = radii.sleeveBottomEnd,
          bottomStart = radii.sleeveBottomStart,
        ),
      sleeveMirror =
        RoundedCornerShape(
          topStart = radii.sleeveTopEnd,
          topEnd = radii.sleeveTopStart,
          bottomEnd = radii.sleeveBottomStart,
          bottomStart = radii.sleeveBottomEnd,
        ),
      stageHero =
        RoundedCornerShape(
          topStart = radii.stageHero,
          topEnd = 16.dp,
          bottomEnd = radii.stageHero,
          bottomStart = 18.dp,
        ),
      deck =
        RoundedCornerShape(
          topStart = 20.dp,
          topEnd = 20.dp,
          bottomEnd = 14.dp,
          bottomStart = 14.dp,
        ),
      sheet = RoundedCornerShape(topStart = radii.sheet, topEnd = radii.sheet),
      orb = CircleShape,
    )

  val colors: StageColors
    @Composable
    @ReadOnlyComposable
    get() = resolveStageColors(LocalSonancePalette.current)
}

fun resolveStageColors(palette: SonancePalette): StageColors {
  val accentOnLightOrDark = if (palette.accent.luminance() > 0.35f) Color(0xFF0E1014) else Color.White
  val secondaryOnLightOrDark =
    if (palette.secondary.luminance() > 0.45f) Color(0xFF0E1014) else Color.White
  val successColor = if (palette.isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
  val warningColor = if (palette.isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
  val errorColor = if (palette.isDark) Color(0xFFF87171) else Color(0xFFB91C1C)

  return StageColors(
    isDark = palette.isDark,
    canvas = palette.background,
    tray = palette.surface,
    sleeve = palette.card,
    sleeveAlt = palette.surface.copy(alpha = 0.92f),
    elevated = palette.elevated,
    dock = palette.dock,
    scrim = if (palette.isDark) Color.Black.copy(alpha = 0.72f) else Color(0xFF111318).copy(alpha = 0.48f),
    border = palette.border,
    borderStrong = palette.borderHighlight,
    inkPrimary = palette.textHigh,
    inkSecondary = palette.textMedium,
    inkMuted = palette.textLow,
    accent = palette.accent,
    onAccent = accentOnLightOrDark,
    secondary = palette.secondary,
    onSecondary = secondaryOnLightOrDark,
    success = successColor,
    onSuccess = if (successColor.luminance() > 0.45f) Color(0xFF08140C) else Color.White,
    warning = warningColor,
    error = errorColor,
    onError = if (errorColor.luminance() > 0.45f) Color(0xFF1A0707) else Color.White,
    disabledSurface = palette.surface.copy(alpha = 0.54f),
    disabledInk = palette.textLow.copy(alpha = 0.78f),
  )
}

@Composable
fun rememberStageReducedMotion(): Boolean {
  val context = LocalContext.current
  return remember(context) {
    runCatching {
      Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
      ) == 0f
    }.getOrDefault(false)
  }
}
