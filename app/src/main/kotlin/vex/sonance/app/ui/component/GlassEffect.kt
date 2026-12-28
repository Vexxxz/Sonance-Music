/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.component

import android.os.Build
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import vex.sonance.app.ui.component.backdrop.Backdrop
import vex.sonance.app.ui.component.backdrop.drawBackdrop
import vex.sonance.app.ui.component.backdrop.effects.blur
import vex.sonance.app.ui.component.backdrop.effects.colorControls
import vex.sonance.app.ui.component.backdrop.effects.lens
import vex.sonance.app.ui.component.backdrop.highlight.Highlight
import vex.sonance.app.ui.component.backdrop.shadow.Shadow

/**
 * Calibrated optical presets for [GlassEffectConfig] so users can switch cleanly between subtle
 * frost, balanced Apple-style refraction, and crisp crystal clarity without tuning raw shaders.
 */
enum class GlassPreset(
  val label: String,
  val blurRadius: Float,
  val vibrancy: Float,
  val lensHeight: Float,
  val lensAmount: Float,
  val surfaceOpacity: Float,
  val chromaticAberration: Boolean,
  val depthEffect: Boolean,
) {
  FROSTED(
    label = "Halus",
    blurRadius = 16f,
    vibrancy = 0.85f,
    lensHeight = 0.30f,
    lensAmount = 0.25f,
    surfaceOpacity = 0.55f,
    chromaticAberration = false,
    depthEffect = true,
  ),
  BALANCED(
    label = "Seimbang",
    blurRadius = 8f,
    vibrancy = 1.0f,
    lensHeight = 0.50f,
    lensAmount = 0.50f,
    surfaceOpacity = 0.40f,
    chromaticAberration = true,
    depthEffect = true,
  ),
  CRYSTAL(
    label = "Bening",
    blurRadius = 4f,
    vibrancy = 1.25f,
    lensHeight = 0.75f,
    lensAmount = 0.75f,
    surfaceOpacity = 0.22f,
    chromaticAberration = true,
    depthEffect = true,
  );

  companion object {
    fun fromValues(
      blurRadius: Float,
      vibrancy: Float,
      lensHeight: Float,
      lensAmount: Float,
      surfaceOpacity: Float,
      chromaticAberration: Boolean,
      depthEffect: Boolean,
    ): GlassPreset? = entries.firstOrNull { preset ->
      abs(preset.blurRadius - blurRadius) < 0.25f &&
        abs(preset.vibrancy - vibrancy) < 0.02f &&
        abs(preset.lensHeight - lensHeight) < 0.02f &&
        abs(preset.lensAmount - lensAmount) < 0.02f &&
        abs(preset.surfaceOpacity - surfaceOpacity) < 0.02f &&
        preset.chromaticAberration == chromaticAberration &&
        preset.depthEffect == depthEffect
    }
  }
}

/**
 * User-configurable parameters of the liquid glass effect, sourced from DataStore preferences in
 * [vex.sonance.app.MainActivity] and distributed through [LocalGlassEffectConfig].
 */
@Stable
data class GlassEffectConfig(
  val globalEnabled: Boolean = false,
  val vibrancy: Float = 1f,
  /** Blur in dp applied to glass pills. Defaults follow Kyant's Apple-matched recipe. */
  val blurRadius: Float = 8f,
  /** 0..1, mapped to 0..[LENS_MAX_DP] dp of lens refraction height. 0.5 = Apple's 24dp. */
  val lensHeight: Float = 0.5f,
  /** 0..1, mapped to 0..[LENS_MAX_DP] dp of lens refraction amount. 0.5 = Apple's 24dp. */
  val lensAmount: Float = 0.5f,
  val chromaticAberration: Boolean = true,
  val depthEffect: Boolean = true,
  /** [Color.Unspecified] means adaptive: light glass on light theme, dark on dark. */
  val surfaceTintColor: Color = Color.Unspecified,
  val surfaceOpacity: Float = 0.4f,
  val textColor: Color = Color.Unspecified,
  val playerEnabled: Boolean = true,
  val miniPlayerEnabled: Boolean = true,
  val navBarEnabled: Boolean = true,
  val cardsEnabled: Boolean = true,
  val controlsEnabled: Boolean = true,
) {
  /**
   * Whether the glass effect should be rendered for [component], taking the master switch and the
   * per-component switch into account.
   */
  fun isEnabledFor(component: GlassComponent): Boolean =
    globalEnabled &&
      when (component) {
        GlassComponent.PLAYER -> playerEnabled
        GlassComponent.MINI_PLAYER -> miniPlayerEnabled
        GlassComponent.NAV_BAR -> navBarEnabled
        GlassComponent.CARDS -> cardsEnabled
        GlassComponent.CONTROLS -> controlsEnabled
      }

  companion object {
    val Default = GlassEffectConfig()
  }
}

/** UI surfaces that can individually opt in or out of the liquid glass effect. */
enum class GlassComponent {
  PLAYER,
  MINI_PLAYER,
  NAV_BAR,
  CARDS,
  CONTROLS,
}

/**
 * Maximum lens refraction in dp when the 0..1 preference sliders are at 1. The defaults (0.5) land
 * on the 24dp height/amount used by the library author's Apple-matched LiquidBottomTabs recipe.
 */
internal const val LENS_MAX_DP = 48f

/**
 * The full screen player uses a much heavier blur than the glass pills, matching Apple Music where
 * the now playing background is a deep-blurred material while only the small controls are clear
 * liquid glass.
 */
internal const val PLAYER_BLUR_MULTIPLIER = 4f

/** Lowest resolution fraction glass surfaces are rendered at (heavy blur hides it). */
internal const val MIN_GLASS_RESOLUTION_SCALE = 0.33f

/** Blur radius (dp) at or above which the minimum resolution scale is safe to use. */
internal const val FULL_QUALITY_BLUR_DP = 8f

/**
 * Resolution fraction at which a glass surface records and processes its backdrop. Blur masks the
 * upscaling, so the more blur, the lower the resolution can go: at [FULL_QUALITY_BLUR_DP]+ dp of
 * blur the surface renders at [MIN_GLASS_RESOLUTION_SCALE]; with no blur it stays at full
 * resolution so the clear glass center remains crisp.
 */
fun glassResolutionScale(blurRadiusDp: Float): Float {
  val t = (blurRadiusDp / FULL_QUALITY_BLUR_DP).coerceIn(0f, 1f)
  return 1f - t * (1f - MIN_GLASS_RESOLUTION_SCALE)
}

/**
 * The backdrop blur pipeline requires [android.graphics.RenderEffect] on a
 * [android.graphics.RenderNode], which is available from Android 12 (API 31).
 */
fun isGlassSupported(sdkInt: Int = Build.VERSION.SDK_INT): Boolean = sdkInt >= Build.VERSION_CODES.S

/**
 * Maps the user-facing vibrancy preference (0..2, default 1) to a saturation multiplier. A value of
 * 1 matches the library's built-in vibrancy effect (saturation x1.5), 0 leaves colors untouched and
 * 2 doubles the saturation.
 */
fun glassSaturation(vibrancy: Float): Float = 1f + 0.5f * vibrancy.coerceIn(0f, 2f)

val LocalGlassEffectConfig = staticCompositionLocalOf { GlassEffectConfig() }

/** The backdrop content (app UI) that glass surfaces sample from. */
val LocalAppBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** Screen background backdrop captured from [ThematicFullPageBackground] for in-screen glass surfaces. */
val LocalScreenBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * Pre-rendered, blurred screen background texture used by scrolling cards and settings rows
 * so Skia draws glass slices via a single `drawImage` with zero offscreen `RenderTarget`s.
 */
@Immutable
class StaticGlassBackdrop(
  val image: ImageBitmap,
  val widthPx: Int,
  val heightPx: Int,
)

val LocalStaticGlassBackdrop = staticCompositionLocalOf<StaticGlassBackdrop?> { null }

fun glassResolvedSurfaceTint(config: GlassEffectConfig, isLightTheme: Boolean): Color {
  val base =
    if (config.surfaceTintColor.isSpecified) {
      config.surfaceTintColor
    } else if (isLightTheme) {
      Color(0xFFFAFAFA)
    } else {
      Color(0xFF121212)
    }
  return base.copy(alpha = config.surfaceOpacity.coerceIn(0f, 1f))
}

fun Modifier.staticBlurredGlass(
  staticBackdrop: StaticGlassBackdrop,
  tintColor: Color,
): Modifier = this then StaticBlurredGlassElement(staticBackdrop, tintColor)

private class StaticBlurredGlassElement(
  val staticBackdrop: StaticGlassBackdrop,
  val tintColor: Color,
) : ModifierNodeElement<StaticBlurredGlassNode>() {
  override fun create(): StaticBlurredGlassNode = StaticBlurredGlassNode(staticBackdrop, tintColor)

  override fun update(node: StaticBlurredGlassNode) {
    val changed = node.staticBackdrop !== staticBackdrop || node.tintColor != tintColor
    node.staticBackdrop = staticBackdrop
    node.tintColor = tintColor
    if (changed) {
      node.invalidateDraw()
    }
  }

  override fun InspectorInfo.inspectableProperties() {
    name = "staticBlurredGlass"
    properties["tintColor"] = tintColor
  }

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is StaticBlurredGlassElement) return false
    return staticBackdrop === other.staticBackdrop && tintColor == other.tintColor
  }

  override fun hashCode(): Int = 31 * System.identityHashCode(staticBackdrop) + tintColor.hashCode()
}

private class StaticBlurredGlassNode(
  var staticBackdrop: StaticGlassBackdrop,
  var tintColor: Color,
) : DrawModifierNode, GlobalPositionAwareModifierNode, Modifier.Node() {

  private var posInRoot: Offset = Offset.Unspecified

  override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
    if (coordinates.isAttached) {
      val nextPos = coordinates.positionInRoot()
      if (posInRoot != nextPos) {
        posInRoot = nextPos
        invalidateDraw()
      }
    }
  }

  override fun ContentDrawScope.draw() {
    val pos = posInRoot
    val bmp = staticBackdrop.image
    if (pos.isSpecified && bmp.width > 0 && bmp.height > 0 && staticBackdrop.widthPx > 0 && staticBackdrop.heightPx > 0) {
      val scaleX = bmp.width.toFloat() / staticBackdrop.widthPx.toFloat()
      val scaleY = bmp.height.toFloat() / staticBackdrop.heightPx.toFloat()
      val srcX = (pos.x * scaleX).roundToInt().coerceIn(0, bmp.width - 1)
      val srcY = (pos.y * scaleY).roundToInt().coerceIn(0, bmp.height - 1)
      val srcW = (size.width * scaleX).roundToInt().coerceIn(1, bmp.width - srcX)
      val srcH = (size.height * scaleY).roundToInt().coerceIn(1, bmp.height - srcY)
      val dstW = size.width.roundToInt().coerceAtLeast(1)
      val dstH = size.height.roundToInt().coerceAtLeast(1)
      drawImage(
        image = bmp,
        srcOffset = IntOffset(srcX, srcY),
        srcSize = IntSize(srcW, srcH),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(dstW, dstH),
        filterQuality = FilterQuality.Medium,
      )
    }
    if (tintColor.alpha > 0f) {
      drawRect(color = tintColor)
    }
    drawContent()
  }

  override fun onDetach() {
    posInRoot = Offset.Unspecified
  }
}

/**
 * Resolves legible foreground ink color over a liquid glass surface, honoring an explicit
 * [GlassEffectConfig.textColor] override first, and otherwise inspecting the active tint luminance
 * (when opaque enough to govern contrast) or the current theme surface luminance.
 */
@Composable
fun glassResolvedContentColor(config: GlassEffectConfig): Color {
  if (config.textColor.isSpecified) return config.textColor
  val themeIsLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
  val effectiveTint =
    if (config.surfaceTintColor.isSpecified) {
      config.surfaceTintColor
    } else if (themeIsLight) {
      Color(0xFFFAFAFA)
    } else {
      Color(0xFF121212)
    }
  val useTintContrast = config.surfaceOpacity >= 0.35f || config.surfaceTintColor.isSpecified
  val surfaceIsLight = if (useTintContrast) effectiveTint.luminance() > 0.45f else themeIsLight
  return if (surfaceIsLight) Color(0xFF111116) else Color(0xFFF6F6FA)
}

private val DefaultGlassHighlight: () -> Highlight = { Highlight.Default }
private val DefaultGlassShadow: () -> Shadow = { Shadow.Default }

@Composable
fun Modifier.liquidGlass(
  config: GlassEffectConfig,
  shape: CornerBasedShape = RoundedCornerShape(0.dp),
  applyEdgeEffects: Boolean = true,
  blurRadiusDp: Float = config.blurRadius,
  backdrop: Backdrop? = LocalAppBackdrop.current,
): Modifier {
  if (!isGlassSupported() || backdrop == null) return this
  val density = LocalDensity.current
  val clampedBlurDp = blurRadiusDp.coerceIn(0f, 100f)
  val clampedOpacity = config.surfaceOpacity.coerceIn(0f, 1f)
  val clampedLensHeight = config.lensHeight.coerceIn(0f, 1f)
  val clampedLensAmount = config.lensAmount.coerceIn(0f, 1f)
  val resolutionScale = glassResolutionScale(clampedBlurDp)
  // Pixel-sized effect parameters operate on the downscaled backdrop layer, so
  // they are pre-multiplied by the resolution scale to keep the same visual size.
  val blurPx = with(density) { clampedBlurDp.dp.toPx() } * resolutionScale
  val saturation = glassSaturation(config.vibrancy)
  val lensHeightPx = with(density) { (clampedLensHeight * LENS_MAX_DP).dp.toPx() } * resolutionScale
  val lensAmountPx = with(density) { (clampedLensAmount * LENS_MAX_DP).dp.toPx() } * resolutionScale
  // Apple's glass is a light material on light content and dark on dark; honor an
  // explicit user color, otherwise follow the theme.
  val surfaceTintColor =
    if (config.surfaceTintColor.isSpecified) {
      config.surfaceTintColor
    } else if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
      Color(0xFFFAFAFA)
    } else {
      Color(0xFF121212)
    }
  val shapeProviderBlock = remember(shape) { { shape } }
  val depthEffect = config.depthEffect
  val chromaticAberration = config.chromaticAberration
  val effectsBlock: vex.sonance.app.ui.component.backdrop.BackdropEffectScope.() -> Unit =
    remember(
      saturation,
      blurPx,
      applyEdgeEffects,
      lensHeightPx,
      lensAmountPx,
      depthEffect,
      chromaticAberration,
    ) {
      {
        if (saturation != 1f) {
          colorControls(saturation = saturation)
        }
        if (blurPx > 0f) {
          blur(blurPx)
        }
        if (
          applyEdgeEffects &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            (lensHeightPx > 0f || lensAmountPx > 0f)
        ) {
          lens(
            refractionHeight = lensHeightPx,
            refractionAmount = lensAmountPx,
            depthEffect = depthEffect,
            chromaticAberration = chromaticAberration,
          )
        }
      }
    }
  val surfaceDrawBlock: (androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit)? =
    remember(clampedOpacity, surfaceTintColor) {
      if (clampedOpacity <= 0f) {
        null
      } else {
        val tint = surfaceTintColor.copy(alpha = clampedOpacity)
        val drawBlock: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit = {
          drawRect(
            color = tint,
            size = size,
          )
        }
        drawBlock
      }
    }

  return drawBackdrop(
    backdrop = backdrop,
    shape = shapeProviderBlock,
    effects = effectsBlock,
    highlight = if (applyEdgeEffects) DefaultGlassHighlight else null,
    shadow = if (applyEdgeEffects) DefaultGlassShadow else null,
    onDrawSurface = surfaceDrawBlock,
    backdropScale = resolutionScale,
  )
}
