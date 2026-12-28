package vex.sonance.app.ui.theme

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Typeface
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.rememberDynamicColorScheme
import com.materialkolor.score.Score
import java.io.File
import vex.sonance.app.constants.AppFont
import vex.sonance.app.constants.CustomFontPathKey
import vex.sonance.app.constants.LiquidGlassCardsEnabledKey
import vex.sonance.app.constants.LiquidGlassGlobalEnabledKey
import vex.sonance.app.constants.SelectedFontKey
import vex.sonance.app.constants.SonanceCardStyle
import vex.sonance.app.constants.SonanceThemeKey
import vex.sonance.app.ui.component.isGlassSupported
import vex.sonance.app.utils.rememberPreference

val DefaultThemeColor = Color(0xFFED5564)

@Composable
fun SonanceTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  pureBlack: Boolean = false,
  isMonochrome: Boolean = false,
  themeColor: Color = DefaultThemeColor,
  content: @Composable () -> Unit,
) {
  val context = LocalContext.current
  val selectedFontValue by rememberPreference(SelectedFontKey, AppFont.SYSTEM.value)
  val customFontPathValue by rememberPreference(CustomFontPathKey, "")
  val sonanceThemeValue by rememberPreference(SonanceThemeKey, SonanceThemeId.OBSIDIAN.name)
  val glassGlobalEnabled by rememberPreference(LiquidGlassGlobalEnabledKey, defaultValue = false)
  val glassCardsEnabled by rememberPreference(LiquidGlassCardsEnabledKey, defaultValue = true)

  val activeSonanceThemeId =
    remember(sonanceThemeValue) { SonanceThemeId.fromString(sonanceThemeValue) }
  val sonanceThemePalette =
    remember(activeSonanceThemeId) { SonancePalette.fromThemeId(activeSonanceThemeId) }
  val activeSonanceCardStyle =
    if (isGlassSupported() && glassGlobalEnabled && glassCardsEnabled) {
      SonanceCardStyle.LIQUID_GLASS
    } else {
      SonanceCardStyle.OUTLINED
    }

  val brandFont =
    remember(selectedFontValue, customFontPathValue) {
      resolveBrandFont(selectedFontValue, customFontPathValue)
    }

  val useSystemDynamicColor =
    !isMonochrome &&
      themeColor == DefaultThemeColor &&
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

  val baseColorScheme =
    when {
      isMonochrome -> {
        val dynamicMono =
          rememberDynamicColorScheme(
            seedColor = Color(0xFF808080),
            isDark = sonanceThemePalette.isDark,
            specVersion = ColorSpec.SpecVersion.SPEC_2025,
            style = PaletteStyle.Monochrome,
          )
        remember(dynamicMono) { dynamicMono.toGrayscaleColorScheme() }
      }
      useSystemDynamicColor ->
        if (sonanceThemePalette.isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      else ->
        rememberDynamicColorScheme(
          seedColor = themeColor,
          isDark = sonanceThemePalette.isDark,
          specVersion = ColorSpec.SpecVersion.SPEC_2025,
          style = PaletteStyle.TonalSpot,
        )
    }

  val isObsidianPureBlack = pureBlack && sonanceThemePalette.themeId == SonanceThemeId.OBSIDIAN

  val colorScheme =
    remember(baseColorScheme, isObsidianPureBlack, darkTheme, isMonochrome, sonanceThemePalette) {
      val stageColors = resolveStageColors(sonanceThemePalette)
      val baseSurface = if (isObsidianPureBlack) Color.Black else sonanceThemePalette.surface
      val primaryContainerColor =
        lerp(
          baseSurface,
          sonanceThemePalette.accent,
          if (sonanceThemePalette.isDark) 0.28f else 0.18f,
        )
      val secondaryContainerColor =
        lerp(
          baseSurface,
          sonanceThemePalette.secondary,
          if (sonanceThemePalette.isDark) 0.26f else 0.18f,
        )
      baseColorScheme
        .copy(
          primary = sonanceThemePalette.accent,
          onPrimary = stageColors.onAccent,
          primaryContainer = primaryContainerColor,
          onPrimaryContainer = sonanceThemePalette.textHigh,
          secondary = sonanceThemePalette.secondary,
          onSecondary = stageColors.onSecondary,
          secondaryContainer = secondaryContainerColor,
          onSecondaryContainer = sonanceThemePalette.textHigh,
          background = if (isObsidianPureBlack) Color.Black else sonanceThemePalette.background,
          onBackground = sonanceThemePalette.textHigh,
          surface = baseSurface,
          surfaceVariant = sonanceThemePalette.card,
          surfaceTint = sonanceThemePalette.accent,
          surfaceContainerLowest =
            if (isObsidianPureBlack) Color.Black else sonanceThemePalette.background,
          surfaceContainerLow = sonanceThemePalette.surface,
          surfaceContainer = sonanceThemePalette.card,
          surfaceContainerHigh = sonanceThemePalette.elevated,
          surfaceContainerHighest = sonanceThemePalette.elevated,
          outline = sonanceThemePalette.border,
          outlineVariant = sonanceThemePalette.borderHighlight,
          onSurface = sonanceThemePalette.textHigh,
          onSurfaceVariant = sonanceThemePalette.textMedium,
          error = stageColors.error,
          onError = stageColors.onError,
        )
        .let { if (isObsidianPureBlack) it.pureBlack(true) else it }
        .let { if (isMonochrome) it.toGrayscaleColorScheme() else it }
    }

  val activeSonancePalette =
    remember(darkTheme, isObsidianPureBlack, colorScheme, sonanceThemePalette) {
      if (isObsidianPureBlack) {
        sonanceThemePalette.copy(background = Color.Black, surface = Color.Black)
      } else {
        sonanceThemePalette
      }
    }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = getTypography(brandFont),
    shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(24.dp)),
  ) {
    CompositionLocalProvider(
      LocalSonancePalette provides activeSonancePalette,
      LocalSonanceCardStyle provides activeSonanceCardStyle,
      content = content,
    )
  }
}

private fun resolveBrandFont(selectedFontValue: String, customFontPathValue: String): FontFamily =
  when (AppFont.fromValue(selectedFontValue)) {
    AppFont.SYSTEM -> FontFamily.Default
    AppFont.GOOGLE_SANS -> GoogleSansFontFamily
    AppFont.SANS_FLEX -> SansFlexFontFamily
    AppFont.OUTFIT -> OutfitFontFamily
    AppFont.PLUS_JAKARTA_SANS -> PlusJakartaSansFontFamily
    AppFont.CUSTOM -> loadCustomFontFamily(customFontPathValue)
  }

private fun loadCustomFontFamily(path: String): FontFamily =
  try {
    if (path.isNotEmpty() && File(path).exists()) {
      FontFamily(Typeface(android.graphics.Typeface.createFromFile(path)))
    } else {
      FontFamily.Default
    }
  } catch (_: Exception) {
    FontFamily.Default
  }

fun Bitmap.extractThemeColor(): Color {
  val colorsToPopulation =
    Palette.from(this).maximumColorCount(8).generate().swatches.associate {
      it.rgb to it.population
    }
  return Color(Score.score(colorsToPopulation).first())
}

fun Bitmap.extractGradientColors(): List<Color> {
  val extractedColors =
    Palette.from(this).maximumColorCount(64).generate().swatches.associate {
      it.rgb to it.population
    }

  val orderedColors =
    Score.score(extractedColors, 2, 0xff4285f4.toInt(), true).sortedByDescending {
      Color(it).luminance()
    }

  return if (orderedColors.size >= 2) listOf(Color(orderedColors[0]), Color(orderedColors[1]))
  else listOf(Color(0xFF595959), Color(0xFF0D0D0D))
}

fun ColorScheme.pureBlack(apply: Boolean) =
  if (apply) {
    copy(
      surface = Color.Black,
      background = Color.Black,
      surfaceContainerLowest = Color.Black,
      surfaceContainerLow = Color(0xFF0C0C0C),
      surfaceContainer = Color(0xFF141414),
      surfaceContainerHigh = Color(0xFF1B1B1B),
      surfaceContainerHighest = Color(0xFF222222),
    )
  } else {
    this
  }

fun ColorScheme.toGrayscaleColorScheme(): ColorScheme {
  fun Color.desaturate(): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(toArgb(), hsl)
    hsl[1] = 0f
    return Color(ColorUtils.HSLToColor(hsl)).copy(alpha = alpha)
  }

  return copy(
    primary = primary.desaturate(),
    onPrimary = onPrimary.desaturate(),
    primaryContainer = primaryContainer.desaturate(),
    onPrimaryContainer = onPrimaryContainer.desaturate(),
    inversePrimary = inversePrimary.desaturate(),
    secondary = secondary.desaturate(),
    onSecondary = onSecondary.desaturate(),
    secondaryContainer = secondaryContainer.desaturate(),
    onSecondaryContainer = onSecondaryContainer.desaturate(),
    tertiary = tertiary.desaturate(),
    onTertiary = onTertiary.desaturate(),
    tertiaryContainer = tertiaryContainer.desaturate(),
    onTertiaryContainer = onTertiaryContainer.desaturate(),
    background = background.desaturate(),
    onBackground = onBackground.desaturate(),
    surface = surface.desaturate(),
    onSurface = onSurface.desaturate(),
    surfaceVariant = surfaceVariant.desaturate(),
    onSurfaceVariant = onSurfaceVariant.desaturate(),
    surfaceTint = surfaceTint.desaturate(),
    inverseSurface = inverseSurface.desaturate(),
    inverseOnSurface = inverseOnSurface.desaturate(),
    error = error.desaturate(),
    onError = onError.desaturate(),
    errorContainer = errorContainer.desaturate(),
    onErrorContainer = onErrorContainer.desaturate(),
    outline = outline.desaturate(),
    outlineVariant = outlineVariant.desaturate(),
    scrim = scrim.desaturate(),
    surfaceBright = surfaceBright.desaturate(),
    surfaceDim = surfaceDim.desaturate(),
    surfaceContainer = surfaceContainer.desaturate(),
    surfaceContainerHigh = surfaceContainerHigh.desaturate(),
    surfaceContainerHighest = surfaceContainerHighest.desaturate(),
    surfaceContainerLow = surfaceContainerLow.desaturate(),
    surfaceContainerLowest = surfaceContainerLowest.desaturate(),
  )
}

val ColorSaver =
  object : Saver<Color, Int> {
    override fun restore(value: Int): Color = Color(value)

    override fun SaverScope.save(value: Color): Int = value.toArgb()
  }

@Composable
fun echomusicTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  pureBlack: Boolean = false,
  isMonochrome: Boolean = false,
  themeColor: Color = DefaultThemeColor,
  content: @Composable () -> Unit,
) = SonanceTheme(darkTheme, pureBlack, isMonochrome, themeColor, content)
