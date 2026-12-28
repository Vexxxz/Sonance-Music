package vex.sonance.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import vex.sonance.app.constants.SonanceCardStyle
import vex.sonance.app.ui.component.GlassComponent
import vex.sonance.app.ui.component.LocalAppBackdrop
import vex.sonance.app.ui.component.LocalGlassEffectConfig
import vex.sonance.app.ui.component.LocalScreenBackdrop
import vex.sonance.app.ui.component.LocalStaticGlassBackdrop
import vex.sonance.app.ui.component.glassResolvedSurfaceTint
import vex.sonance.app.ui.component.isGlassSupported
import vex.sonance.app.ui.component.liquidGlass
import vex.sonance.app.ui.component.staticBlurredGlass

/**
 * Sonance Continuum Architectural Tokens Design Authority: DESIGN.md Standards: OLED true black,
 * hairline optical borders, WCAG AA/AAA contrast.
 */
object SonanceColors {
  // Obsidian Base Palette (Volcanic Mineral & Warm Platinum)
  val ObsidianBlack = Color(0xFF09090B)
  val ObsidianSurface = Color(0xFF111115)
  val ObsidianCard = Color(0xFF18181F)
  val ObsidianElevated = Color(0xFF22222B)
  val ObsidianDock = Color(0xF0121217)
  val ObsidianBorder = Color(0xFF2B2B36)
  val ObsidianBorderHighlight = Color(0xFF3F3F4E)

  // Audio Telemetry Tokens
  val AudioGreen = Color(0xFF22C55E) // Verified Lossless (FLAC/ALAC)
  val AuraAmber = Color(0xFFD4AF37) // Warm Platinum / Filament Amber
  val BitChordPurple = Color(0xFF8B5CF6) // BitChord Audio Processing
  val Gold = Color(0xFFFFD700) // Master Acoustic Highlight
  val ElectricCyan = Color(0xFF06B6D4) // Stage / Stream Highlight
  val ErrorCrimson = Color(0xFFEF4444) // Stream Error / Offline

  // Text Contrast Tokens
  val TextHighEmphasis = Color(0xFFF4F4F6)
  val TextMediumEmphasis = Color(0xFF9E9EA8)
  val TextLowEmphasis = Color(0xFF6B6B78)
}

object SonanceShapes {
  val Pill = RoundedCornerShape(999.dp)
  val Dock = RoundedCornerShape(26.dp)
  val Modal = RoundedCornerShape(24.dp)
  val Card = RoundedCornerShape(16.dp)
  val Thumbnail = RoundedCornerShape(12.dp)
  val Tag = RoundedCornerShape(8.dp)
}

enum class SonanceThemeId(val displayName: String, val tagline: String) {
  OBSIDIAN("Obsidian Prism", "Hitam pekat AMOLED dengan kilau prisma emas"),
  MIDNIGHT_ABYSS("Oceanic Tide", "Biru samudra dalam dengan aksen biru laut"),
  COSMIC_AMETHYST("Cosmic Amethyst", "Langit malam galaksi berpadu aksen amethyst & bintang"),
  ROAST_TIMBER("Acoustic Timber", "Cokelat kayu hangat bernuansa lubang suara gitar"),
  ALPINE_GLADE("Alpine Peak", "Biru es pegunungan dengan puncak bersalju & pinus"),
  MATCHA_MIST("Matcha Mist", "Hijau matcha lembut dengan aksen sage"),
  TERRACOTTA_DAWN("Terracotta Dawn", "Krem hangat dengan sentuhan jingga terakota"),
  SAKURA_PETAL("Sakura Petal", "Pink pastel lembut bernuansa kelopak sakura");

  companion object {
    fun fromString(value: String?): SonanceThemeId =
      when (value) {
        "KYOTO_WASHI" -> ALPINE_GLADE
        "PISTACHIO_GELATO" -> MATCHA_MIST
        "VINTAGE_VINYL",
        "AURA_AMBER" -> TERRACOTTA_DAWN
        "DEEP_BORDEAUX" -> COSMIC_AMETHYST
        "NORDIC_CYPRESS",
        "NORDIC_MOSS" -> ROAST_TIMBER
        "ABYSSAL_TRENCH",
        "ABYSSAL_MARINE" -> MIDNIGHT_ABYSS
        "MONOLITH_TITANIUM",
        "BITCHORD_VELVET" -> OBSIDIAN
        else -> entries.find { it.name.equals(value, ignoreCase = true) } ?: OBSIDIAN
      }
  }
}

@Immutable
data class SonancePalette(
  val themeId: SonanceThemeId = SonanceThemeId.OBSIDIAN,
  val isDark: Boolean = true,
  val background: Color = Color(0xFF09090B),
  val surface: Color = Color(0xFF111115),
  val card: Color = Color(0xFF18181F),
  val elevated: Color = Color(0xFF22222B),
  val dock: Color = Color(0xF0121217),
  val border: Color = Color(0xFF2B2B36),
  val borderHighlight: Color = Color(0xFF3F3F4E),
  val textHigh: Color = Color(0xFFF4F4F6),
  val textMedium: Color = Color(0xFF9E9EA8),
  val textLow: Color = Color(0xFF6B6B78),
  val accent: Color = Color(0xFFD4AF37),
  val secondary: Color = Color(0xFFC5B396),
) {
  companion object {
    fun fromThemeId(themeId: SonanceThemeId): SonancePalette =
      when (themeId) {
        SonanceThemeId.OBSIDIAN ->
          SonancePalette(
            themeId = SonanceThemeId.OBSIDIAN,
            isDark = true,
            background = Color(0xFF09090B),
            surface = Color(0xFF111115),
            card = Color(0xFF18181F),
            elevated = Color(0xFF22222B),
            dock = Color(0xF0121217),
            border = Color(0xFF2B2B36),
            borderHighlight = Color(0xFF3F3F4E),
            textHigh = Color(0xFFF4F4F6),
            textMedium = Color(0xFF9E9EA8),
            textLow = Color(0xFF6B6B78),
            accent = Color(0xFFD4AF37),
            secondary = Color(0xFFC5B396),
          )
        SonanceThemeId.MIDNIGHT_ABYSS ->
          SonancePalette(
            themeId = SonanceThemeId.MIDNIGHT_ABYSS,
            isDark = true,
            background = Color(0xFF0F1A2E),
            surface = Color(0xFF15233D),
            card = Color(0xFF1B2C4D),
            elevated = Color(0xFF233860),
            dock = Color(0xF0111D33),
            border = Color(0xFF2F4673),
            borderHighlight = Color(0xFF43639E),
            textHigh = Color(0xFFF0F6FC),
            textMedium = Color(0xFFA0BFDF),
            textLow = Color(0xFF6E8EAF),
            accent = Color(0xFF38BDF8),
            secondary = Color(0xFF60A5FA),
          )
        SonanceThemeId.COSMIC_AMETHYST ->
          SonancePalette(
            themeId = SonanceThemeId.COSMIC_AMETHYST,
            isDark = true,
            background = Color(0xFF171122),
            surface = Color(0xFF1F162E),
            card = Color(0xFF281D3B),
            elevated = Color(0xFF33254B),
            dock = Color(0xF01A1326),
            border = Color(0xFF423060),
            borderHighlight = Color(0xFF5C4386),
            textHigh = Color(0xFFF6F2FC),
            textMedium = Color(0xFFCBB8E6),
            textLow = Color(0xFF937DB3),
            accent = Color(0xFFC084FC),
            secondary = Color(0xFFA988D8),
          )
        SonanceThemeId.ROAST_TIMBER ->
          SonancePalette(
            themeId = SonanceThemeId.ROAST_TIMBER,
            isDark = true,
            background = Color(0xFF231510),
            surface = Color(0xFF2E1C16),
            card = Color(0xFF3B241D),
            elevated = Color(0xFF4A2F25),
            dock = Color(0xF0261712),
            border = Color(0xFF603C30),
            borderHighlight = Color(0xFF7E5040),
            textHigh = Color(0xFFFFF7ED),
            textMedium = Color(0xFFDDBEB3),
            textLow = Color(0xFFA58074),
            accent = Color(0xFFF59E0B),
            secondary = Color(0xFFFB923C),
          )
        SonanceThemeId.ALPINE_GLADE ->
          SonancePalette(
            themeId = SonanceThemeId.ALPINE_GLADE,
            isDark = false,
            background = Color(0xFFDFECF5),
            surface = Color(0xFFD0E1ED),
            card = Color(0xFFEFF6FB),
            elevated = Color(0xFFFFFFFF),
            dock = Color(0xF0D7E5F0),
            border = Color(0xFFB5CCE0),
            borderHighlight = Color(0xFF90B5D3),
            textHigh = Color(0xFF0C2136),
            textMedium = Color(0xFF385775),
            textLow = Color(0xFF66829E),
            accent = Color(0xFF0284C7),
            secondary = Color(0xFF0369A1),
          )
        SonanceThemeId.MATCHA_MIST ->
          SonancePalette(
            themeId = SonanceThemeId.MATCHA_MIST,
            isDark = false,
            background = Color(0xFFDDE8DA),
            surface = Color(0xFFCEDEC9),
            card = Color(0xFFEEF4EC),
            elevated = Color(0xFFFFFFFF),
            dock = Color(0xF0D5E3D2),
            border = Color(0xFFB4CDB0),
            borderHighlight = Color(0xFF8FB68A),
            textHigh = Color(0xFF122817),
            textMedium = Color(0xFF3B5B41),
            textLow = Color(0xFF64856A),
            accent = Color(0xFF15803D),
            secondary = Color(0xFF166534),
          )
        SonanceThemeId.TERRACOTTA_DAWN ->
          SonancePalette(
            themeId = SonanceThemeId.TERRACOTTA_DAWN,
            isDark = false,
            background = Color(0xFFFCE6DA),
            surface = Color(0xFFF5D5C4),
            card = Color(0xFFFFF2EA),
            elevated = Color(0xFFFFFFFF),
            dock = Color(0xF0F8DED2),
            border = Color(0xFFE8BAA3),
            borderHighlight = Color(0xFFD99D80),
            textHigh = Color(0xFF36170C),
            textMedium = Color(0xFF754332),
            textLow = Color(0xFFA16D5C),
            accent = Color(0xFFC2410C),
            secondary = Color(0xFF9A3412),
          )
        SonanceThemeId.SAKURA_PETAL ->
          SonancePalette(
            themeId = SonanceThemeId.SAKURA_PETAL,
            isDark = false,
            background = Color(0xFFFCEEF2),
            surface = Color(0xFFF8DFE6),
            card = Color(0xFFFFF5F8),
            elevated = Color(0xFFFFFFFF),
            dock = Color(0xF0F7E2E8),
            border = Color(0xFFECC2CD),
            borderHighlight = Color(0xFFDE9BAE),
            textHigh = Color(0xFF331420),
            textMedium = Color(0xFF704253),
            textLow = Color(0xFF9E6B7E),
            accent = Color(0xFFE11D48),
            secondary = Color(0xFFBE123C),
          )
      }
  }
}

val LocalSonancePalette = staticCompositionLocalOf { SonancePalette() }
val LocalSonanceCardStyle = staticCompositionLocalOf { SonanceCardStyle.OUTLINED }

/**
 * Resolved surface visual spec derived from [SonanceCardStyle] so cards, rows, settings tiles,
 * and discovery surfaces share a consistent, unmistakable look across Outlined, Frosted Glass,
 * and Flat modes.
 */
enum class StageSurfaceRole {
  CONTENT_CARD,
  SETTINGS_ROW,
  CHROME,
}

@Immutable
data class StageCardSurfaceSpec(
  val containerColor: Color,
  val borderColor: Color,
  val borderWidth: Dp,
  val sheenBrush: Brush? = null,
  val borderBrush: Brush? = null,
  val useLiquidGlass: Boolean = false,
  val applyEdgeEffects: Boolean = false,
)

@Composable
fun resolveStageCardSurface(
  cardStyle: SonanceCardStyle = LocalSonanceCardStyle.current,
  role: StageSurfaceRole = StageSurfaceRole.CONTENT_CARD,
  colors: StageColors = SonanceStageTokens.colors,
  baseColor: Color = colors.sleeve,
  baseBorderColor: Color = colors.border,
  isActive: Boolean = false,
  isSelected: Boolean = false,
  isHovered: Boolean = false,
  isFocused: Boolean = false,
  enabled: Boolean = true,
  enableEdgeEffects: Boolean = (role == StageSurfaceRole.CHROME),
): StageCardSurfaceSpec {
  val highlightActive = isActive || isSelected
  val resolvedBase = if (enabled) baseColor else colors.disabledSurface
  val frostTint = Color.White
  val glassConfig = LocalGlassEffectConfig.current
  val wantsGlassConfig =
    isGlassSupported() &&
      when (role) {
        StageSurfaceRole.CONTENT_CARD -> glassConfig.isEnabledFor(GlassComponent.CARDS)
        StageSurfaceRole.SETTINGS_ROW,
        StageSurfaceRole.CHROME -> glassConfig.isEnabledFor(GlassComponent.CONTROLS)
      }
  val wantLiquidGlass =
    wantsGlassConfig &&
      (LocalStaticGlassBackdrop.current != null ||
        (LocalScreenBackdrop.current ?: LocalAppBackdrop.current) != null)
  val effectiveCardStyle =
    if (wantLiquidGlass) SonanceCardStyle.LIQUID_GLASS else SonanceCardStyle.OUTLINED

  return when (effectiveCardStyle) {
    SonanceCardStyle.OUTLINED -> {
      val bg =
        when {
          !enabled -> colors.disabledSurface
          isActive -> colors.accent.copy(alpha = 0.14f)
          isSelected -> colors.secondary.copy(alpha = 0.2f)
          isHovered -> colors.elevated
          else -> resolvedBase
        }
      val border =
        when {
          isActive -> colors.accent.copy(alpha = 0.72f)
          isSelected -> colors.secondary.copy(alpha = 0.72f)
          isFocused -> colors.accent.copy(alpha = 0.85f)
          else ->
            if (baseBorderColor == colors.border) colors.borderStrong.copy(alpha = 0.78f)
            else baseBorderColor
        }
      StageCardSurfaceSpec(
        containerColor = bg,
        borderColor = border,
        borderWidth = 1.dp,
      )
    }

    SonanceCardStyle.LIQUID_GLASS -> {
      val activeLiquidGlass = wantLiquidGlass && enabled
      val useEdgeEffects = activeLiquidGlass && enableEdgeEffects
      val fillAlpha =
        when {
          !enabled -> 0.28f
          isHovered -> if (colors.isDark) 0.56f else 0.72f
          else -> if (colors.isDark) 0.42f else 0.58f
        }
      val bg =
        when {
          isActive -> colors.accent.copy(alpha = if (colors.isDark) 0.24f else 0.18f)
          isSelected -> colors.secondary.copy(alpha = if (colors.isDark) 0.26f else 0.20f)
          activeLiquidGlass -> Color.Transparent
          else -> resolvedBase.copy(alpha = fillAlpha)
        }
      val sheen =
        if (!enabled || activeLiquidGlass) {
          null
        } else {
          Brush.linearGradient(
            colors =
              listOf(
                frostTint.copy(alpha = if (colors.isDark) 0.14f else 0.42f),
                frostTint.copy(alpha = if (colors.isDark) 0.03f else 0.10f),
                frostTint.copy(alpha = if (colors.isDark) 0.06f else 0.18f),
              )
          )
        }
      val border =
        when {
          isActive -> colors.accent.copy(alpha = 0.78f)
          isSelected -> colors.secondary.copy(alpha = 0.78f)
          isFocused -> colors.accent.copy(alpha = 0.85f)
          else -> frostTint.copy(alpha = if (colors.isDark) 0.26f else 0.65f)
        }
      val borderGradient =
        if (highlightActive || isFocused || !enabled || useEdgeEffects) {
          null
        } else {
          Brush.linearGradient(
            colors =
              listOf(
                frostTint.copy(alpha = if (colors.isDark) 0.32f else 0.78f),
                colors.borderStrong.copy(alpha = if (colors.isDark) 0.24f else 0.30f),
                frostTint.copy(alpha = if (colors.isDark) 0.14f else 0.40f),
              )
          )
        }
      StageCardSurfaceSpec(
        containerColor = bg,
        borderColor = border,
        borderWidth = if (useEdgeEffects && !highlightActive && !isFocused) 0.dp else 1.dp,
        sheenBrush = sheen,
        borderBrush = borderGradient,
        useLiquidGlass = activeLiquidGlass,
        applyEdgeEffects = useEdgeEffects,
      )
    }

    SonanceCardStyle.FLAT -> {
      val bg =
        when {
          !enabled -> Color.Transparent
          isActive -> colors.accent.copy(alpha = 0.12f)
          isSelected -> colors.secondary.copy(alpha = 0.16f)
          isHovered || isFocused -> colors.elevated.copy(alpha = 0.55f)
          else -> Color.Transparent
        }
      val border =
        when {
          isActive -> colors.accent.copy(alpha = 0.5f)
          isSelected -> colors.secondary.copy(alpha = 0.5f)
          isFocused -> colors.accent.copy(alpha = 0.7f)
          else -> Color.Transparent
        }
      StageCardSurfaceSpec(
        containerColor = bg,
        borderColor = border,
        borderWidth = if (highlightActive || isFocused) 1.dp else 0.dp,
      )
    }
  }
}

@Composable
fun Modifier.stageCardSurface(
  spec: StageCardSurfaceSpec,
  shape: Shape,
  animatedBg: Color = spec.containerColor,
  animatedBorderColor: Color = spec.borderColor,
): Modifier {
  var mod = this
  if (spec.useLiquidGlass) {
    val staticBackdrop = LocalStaticGlassBackdrop.current
    val screenBackdrop = LocalScreenBackdrop.current
    val glassConfig = LocalGlassEffectConfig.current
    if (staticBackdrop != null && (!spec.applyEdgeEffects || screenBackdrop == null)) {
      val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
      mod =
        mod
          .clip(shape)
          .staticBlurredGlass(staticBackdrop, glassResolvedSurfaceTint(glassConfig, isLight))
    } else {
      val backdrop = screenBackdrop ?: LocalAppBackdrop.current
      if (backdrop != null) {
        val glassShape = (shape as? CornerBasedShape) ?: RoundedCornerShape(14.dp)
        mod =
          mod
            .liquidGlass(
              config = glassConfig,
              shape = glassShape,
              applyEdgeEffects = spec.applyEdgeEffects,
              backdrop = backdrop,
            )
            .clip(shape)
      } else {
        mod = mod.clip(shape)
      }
    }
  } else {
    mod = mod.clip(shape)
  }
  if (animatedBg != Color.Transparent) {
    mod = mod.background(animatedBg)
  }
  if (spec.sheenBrush != null) {
    mod = mod.background(spec.sheenBrush)
  }
  if (spec.borderWidth > 0.dp) {
    mod =
      if (spec.borderBrush != null) {
        mod.border(spec.borderWidth, spec.borderBrush, shape)
      } else {
        mod.border(spec.borderWidth, animatedBorderColor, shape)
      }
  }
  return mod
}

/**
 * Convenience modifier to apply Sonance themed card styling:
 * - OUTLINED: Structured card background with clean 1dp border and inner padding.
 * - LIQUID_GLASS: Translucent glassmorphic background allowing line art to peek through with
 *   specular highlight.
 * - FLAT: Flat minimalist layout without container wrapper.
 */
fun Modifier.sonanceThemedCard(
  palette: SonancePalette,
  cardStyle: SonanceCardStyle,
  shape: Shape = SonanceShapes.Card,
  padding: Dp = 8.dp,
): Modifier =
  when (cardStyle) {
    SonanceCardStyle.OUTLINED ->
      this.clip(shape).background(palette.card).border(1.dp, palette.borderHighlight.copy(alpha = 0.72f), shape).padding(padding)
    SonanceCardStyle.LIQUID_GLASS ->
      this.clip(shape)
        .background(
          if (palette.isDark) palette.card.copy(alpha = 0.42f) else palette.card.copy(alpha = 0.58f)
        )
        .background(
          Brush.linearGradient(
            colors =
              listOf(
                Color.White.copy(alpha = if (palette.isDark) 0.14f else 0.42f),
                Color.White.copy(alpha = if (palette.isDark) 0.03f else 0.10f),
                Color.White.copy(alpha = if (palette.isDark) 0.06f else 0.18f),
              )
          )
        )
        .border(
          1.dp,
          Brush.linearGradient(
            colors =
              listOf(
                Color.White.copy(alpha = if (palette.isDark) 0.36f else 0.80f),
                palette.borderHighlight.copy(alpha = 0.28f),
              )
          ),
          shape,
        )
        .padding(padding)
    SonanceCardStyle.FLAT -> this
  }

/** Convenience modifier to apply Sonance Obsidian card surface with 1dp hairline border. */
fun Modifier.sonanceCard(
  shape: Shape = SonanceShapes.Card,
  backgroundColor: Color = SonanceColors.ObsidianCard,
  borderColor: Color = SonanceColors.ObsidianBorder,
  borderWidth: Dp = 1.dp,
): Modifier = this.clip(shape).background(backgroundColor).border(borderWidth, borderColor, shape)

/** Convenience modifier to apply Sonance elevated surface (dialogs, bottom sheets). */
fun Modifier.sonanceElevated(
  shape: Shape = SonanceShapes.Modal,
  backgroundColor: Color = SonanceColors.ObsidianElevated,
  borderColor: Color = SonanceColors.ObsidianBorder,
  borderWidth: Dp = 1.dp,
): Modifier = this.clip(shape).background(backgroundColor).border(borderWidth, borderColor, shape)
