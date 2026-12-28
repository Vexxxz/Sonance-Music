/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.screens.settings

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.R
import vex.sonance.app.constants.AppFont
import vex.sonance.app.constants.CustomFontPathKey
import vex.sonance.app.constants.SelectedFontKey
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.theme.GoogleSansFontFamily
import vex.sonance.app.ui.theme.OutfitFontFamily
import vex.sonance.app.ui.theme.PlusJakartaSansFontFamily
import vex.sonance.app.ui.theme.SansFlexFontFamily
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.launchSafely
import vex.sonance.app.utils.rememberPreference

private data class FontOptionSpec(
  val font: AppFont,
  val titleRes: Int,
  val descRes: Int,
  val family: FontFamily,
)

/** Settings screen for selecting the application typography or importing a custom TTF/OTF font. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FontSelectionScreen(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  var selectedFont by rememberPreference(SelectedFontKey, defaultValue = AppFont.SYSTEM.value)
  var customFontPath by rememberPreference(CustomFontPathKey, defaultValue = "")
  var importStatus by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

  val fontPickerLauncher =
    rememberLauncherForActivityResult(contract = ActivityResultContracts.GetContent()) { uri ->
      if (uri == null) return@rememberLauncherForActivityResult
      coroutineScope.launch {
        val importedPath = importCustomFont(context, uri)
        if (importedPath != null) {
          customFontPath = importedPath
          selectedFont = AppFont.CUSTOM.value
          importStatus = context.getString(R.string.font_custom) to false
        } else {
          importStatus = context.getString(R.string.import_custom_font) to true
        }
      }
    }

  val customFontFamily = remember(customFontPath) { loadCustomFontFamily(customFontPath) }
  val activeFontFamily =
    remember(selectedFont, customFontFamily) {
      resolveFontFamily(AppFont.fromValue(selectedFont), customFontFamily)
    }

  val fontOptions =
    remember(customFontFamily) {
      listOf(
        FontOptionSpec(
          AppFont.SYSTEM,
          R.string.font_system,
          R.string.font_system_desc,
          FontFamily.Default,
        ),
        FontOptionSpec(
          AppFont.GOOGLE_SANS,
          R.string.font_google_sans,
          R.string.font_google_sans_desc,
          GoogleSansFontFamily,
        ),
        FontOptionSpec(
          AppFont.SANS_FLEX,
          R.string.font_sans_flex,
          R.string.font_sans_flex_desc,
          SansFlexFontFamily,
        ),
        FontOptionSpec(
          AppFont.OUTFIT,
          R.string.font_outfit,
          R.string.font_outfit_desc,
          OutfitFontFamily,
        ),
        FontOptionSpec(
          AppFont.PLUS_JAKARTA_SANS,
          R.string.font_plus_jakarta_sans,
          R.string.font_plus_jakarta_sans_desc,
          PlusJakartaSansFontFamily,
        ),
        FontOptionSpec(
          AppFont.CUSTOM,
          R.string.font_custom,
          R.string.font_custom_desc,
          customFontFamily,
        ),
      )
    }

  val openCustomFontPicker: () -> Unit = { fontPickerLauncher.launchSafely("*/*", context) }
  val activeOption = fontOptions.firstOrNull { it.font.value == selectedFont } ?: fontOptions.first()

  StageSettingsScaffold(
    kicker = stringResource(R.string.typography_preview),
    title = stringResource(R.string.app_font),
    navController = navController,
  ) {
    FontPreviewCard(
      fontFamily = activeFontFamily,
      activeLabel = stringResource(activeOption.titleRes),
    )

    importStatus?.let { (label, isError) ->
      StageStatusStrip(
        message = label,
        isError = isError,
        onDismiss = { importStatus = null },
      )
    }

    StageSettingsGroup(
      title = stringResource(R.string.font_selection),
      badge = stringResource(activeOption.titleRes),
    ) {
      fontOptions.forEach { option ->
        val isCustom = option.font == AppFont.CUSTOM
        FontOptionRow(
          option = option,
          isSelected = selectedFont == option.font.value,
          isCustom = isCustom,
          hasCustomFile = hasValidFontFile(customFontPath),
          onSelect = {
            if (isCustom && !hasValidFontFile(customFontPath)) {
              openCustomFontPicker()
            } else {
              selectedFont = option.font.value
            }
          },
          onImportCustom = openCustomFontPicker,
        )
      }
    }
  }
}

@Composable
private fun FontPreviewCard(fontFamily: FontFamily, activeLabel: String) {
  val colors = SonanceStageTokens.colors
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(SonanceStageTokens.shapes.sleeve)
        .background(colors.tray)
        .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.sleeve)
        .padding(18.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(R.string.typography_preview).uppercase(),
        style = SonanceStageTokens.type.microTag,
        color = colors.accent,
      )
      Text(
        text = activeLabel,
        style = SonanceStageTokens.type.microTag,
        color = colors.onAccent,
        modifier =
          Modifier.clip(SonanceStageTokens.shapes.tag)
            .background(colors.accent)
            .padding(horizontal = 8.dp, vertical = 3.dp),
      )
    }
    Box(
      modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.border),
    )
    Text(
      text = stringResource(R.string.preview_text_quote),
      fontFamily = fontFamily,
      style = SonanceStageTokens.type.stageDisplay.copy(fontSize = 21.sp, lineHeight = 27.sp),
      color = colors.inkPrimary,
    )
    Text(
      text = stringResource(R.string.font_preview_desc),
      fontFamily = fontFamily,
      style = SonanceStageTokens.type.body,
      color = colors.inkSecondary,
    )
  }
}

@Composable
private fun FontOptionRow(
  option: FontOptionSpec,
  isSelected: Boolean,
  isCustom: Boolean,
  hasCustomFile: Boolean,
  onSelect: () -> Unit,
  onImportCustom: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  StageSurfaceRow(
    onClick = onSelect,
    selected = isSelected,
  ) {
    Box(
      modifier =
        Modifier.size(20.dp)
          .clip(CircleShape)
          .border(
            width = if (isSelected) 6.dp else 1.5.dp,
            color = if (isSelected) colors.accent else colors.inkMuted,
            shape = CircleShape,
          )
    )
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = stringResource(option.titleRes),
        fontFamily = option.family,
        style = SonanceStageTokens.type.title.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
        color = colors.inkPrimary,
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text = stringResource(option.descRes),
        fontFamily = option.family,
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
      )
    }
    if (isCustom) {
      Spacer(Modifier.width(8.dp))
      StageActionButton(
        label = stringResource(R.string.import_custom_font),
        onClick = onImportCustom,
        tone = if (hasCustomFile) StageButtonTone.Secondary else StageButtonTone.Primary,
      )
    }
  }
}

private suspend fun importCustomFont(context: Context, uri: Uri): String? =
  withContext(Dispatchers.IO) {
    runCatching {
        val destFile = File(context.filesDir, "custom_font.ttf")
        context.contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(destFile).use { output -> input.copyTo(output) }
        }
        destFile.absolutePath
      }
      .onFailure { it.printStackTrace() }
      .getOrNull()
  }

private fun hasValidFontFile(path: String): Boolean = path.isNotEmpty() && File(path).exists()

private fun loadCustomFontFamily(path: String): FontFamily {
  if (!hasValidFontFile(path)) return FontFamily.Default
  return runCatching {
      FontFamily(androidx.compose.ui.text.font.Typeface(Typeface.createFromFile(path)))
    }
    .getOrDefault(FontFamily.Default)
}

private fun resolveFontFamily(font: AppFont, customFontFamily: FontFamily): FontFamily =
  when (font) {
    AppFont.SYSTEM -> FontFamily.Default
    AppFont.GOOGLE_SANS -> GoogleSansFontFamily
    AppFont.SANS_FLEX -> SansFlexFontFamily
    AppFont.OUTFIT -> OutfitFontFamily
    AppFont.PLUS_JAKARTA_SANS -> PlusJakartaSansFontFamily
    AppFont.CUSTOM -> customFontFamily
  }
