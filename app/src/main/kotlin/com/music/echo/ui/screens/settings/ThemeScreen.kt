@file:OptIn(
  ExperimentalMaterial3Api::class
)

package echo.music.iad1tya.ui.screens.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.DarkModeKey
import echo.music.iad1tya.constants.DynamicThemeKey
import echo.music.iad1tya.constants.IsMonochromeThemeKey
import echo.music.iad1tya.constants.PureBlackKey
import echo.music.iad1tya.constants.SelectedThemeColorKey
import echo.music.iad1tya.constants.SonanceThemeKey
import echo.music.iad1tya.ui.component.reactiveTouchLoop
import echo.music.iad1tya.ui.theme.DefaultThemeColor
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonancePalette
import echo.music.iad1tya.ui.theme.SonanceShapes
import echo.music.iad1tya.ui.theme.SonanceThemeId
import echo.music.iad1tya.ui.theme.ThematicBackgroundWatermark
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference

@Composable
fun ThemeScreen(navController: NavController, highlightKey: String? = null) {
  val (_, onDarkModeChange) = rememberEnumPreference(DarkModeKey, DarkMode.ON)
  val (_, onPureBlackChange) = rememberPreference(PureBlackKey, defaultValue = false)
  val (_, onMonochromeChange) = rememberPreference(IsMonochromeThemeKey, defaultValue = false)
  val (_, onDynamicThemeChange) = rememberPreference(DynamicThemeKey, defaultValue = false)
  val (_, onSelectedThemeColorChange) =
    rememberPreference(SelectedThemeColorKey, DefaultThemeColor.toArgb())
  val (sonanceThemeStr, onSonanceThemeChange) =
    rememberPreference(SonanceThemeKey, SonanceThemeId.OBSIDIAN.name)

  val activeThemeId = remember(sonanceThemeStr) {
    SonanceThemeId.fromString(sonanceThemeStr)
  }
  val currentPalette = LocalSonancePalette.current

  fun selectTheme(themeId: SonanceThemeId) {
    val palette = SonancePalette.fromThemeId(themeId)
    onSonanceThemeChange(themeId.name)
    onSelectedThemeColorChange(palette.accent.toArgb())
    onDarkModeChange(if (palette.isDark) DarkMode.ON else DarkMode.OFF)
    onMonochromeChange(false)
    onDynamicThemeChange(false)
    if (themeId != SonanceThemeId.OBSIDIAN) {
      onPureBlackChange(false)
    }
  }

  Scaffold(
    containerColor = currentPalette.background,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = "Tema Tampilan",
            fontWeight = FontWeight.Bold,
            color = currentPalette.textHigh
          )
        },
        navigationIcon = {
          IconButton(onClick = { navController.navigateUp() }) {
            Icon(
              painter = painterResource(R.drawable.arrow_back),
              contentDescription = stringResource(R.string.cd_back),
              tint = currentPalette.textHigh
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = currentPalette.background,
          scrolledContainerColor = currentPalette.surface
        )
      )
    }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .background(currentPalette.background)
        .padding(innerPadding),
      contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 120.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      item {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp)
        ) {
          Text(
            text = "Pilih Tema",
            style = MaterialTheme.typography.titleMedium,
            color = currentPalette.accent,
            fontWeight = FontWeight.Bold
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "Pilih skema warna aplikasi yang kamu inginkan.",
            style = MaterialTheme.typography.bodyMedium,
            color = currentPalette.textMedium
          )
        }
      }

      items(SonanceThemeId.entries) { themeId ->
        val themePalette = remember(themeId) { SonancePalette.fromThemeId(themeId) }
        val isSelected = (activeThemeId == themeId)

        SonanceThemeCard(
          themeId = themeId,
          palette = themePalette,
          isSelected = isSelected,
          onSelect = { selectTheme(themeId) }
        )
      }
    }
  }
}

@Composable
private fun SonanceThemeCard(
  themeId: SonanceThemeId,
  palette: SonancePalette,
  isSelected: Boolean,
  onSelect: () -> Unit
) {
  val borderHighlight = if (isSelected) palette.accent else palette.border
  val borderWidth = if (isSelected) 1.5.dp else 1.dp

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .clip(SonanceShapes.Card)
      .border(borderWidth, borderHighlight, SonanceShapes.Card)
      .reactiveTouchLoop(accentColor = palette.accent)
      .clickable(onClick = onSelect),
    shape = SonanceShapes.Card,
    colors = CardDefaults.cardColors(containerColor = palette.card),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
  ) {
    Box(modifier = Modifier.fillMaxWidth()) {
      // Rich thematic line art watermark spreading gracefully across the card background
      ThematicBackgroundWatermark(
        themeId = themeId,
        strokeColor = palette.accent,
        alpha = if (palette.isDark) 0.22f else 0.16f,
        strokeWidth = 1.6.dp,
        modifier = Modifier
          .align(Alignment.CenterEnd)
          .size(width = 210.dp, height = 135.dp)
      )

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        // Header: Title, Tagline, Selection Badge
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = themeId.displayName,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = palette.textHigh
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = themeId.tagline,
              style = MaterialTheme.typography.bodySmall,
              color = palette.textMedium
            )
          }

          if (isSelected) {
            Box(
              modifier = Modifier
                .clip(SonanceShapes.Tag)
                .background(palette.accent.copy(alpha = 0.2f))
                .border(1.dp, palette.accent, SonanceShapes.Tag)
                .padding(horizontal = 10.dp, vertical = 4.dp),
              contentAlignment = Alignment.Center
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Icon(
                  imageVector = Icons.Rounded.Check,
                  contentDescription = null,
                  tint = palette.accent,
                  modifier = Modifier.size(14.dp)
                )
                Text(
                  text = "Aktif",
                  style = MaterialTheme.typography.labelSmall,
                  color = palette.accent,
                  fontWeight = FontWeight.Bold
                )
              }
            }
          }
        }

        // Swatches Strip
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          listOf(
            "Latar" to palette.background,
            "Panel" to palette.surface,
            "Kartu" to palette.card,
            "Garis" to palette.border,
            "Aksen" to palette.accent
          ).forEach { (label, color) ->
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier.weight(1f)
            ) {
              Box(
                modifier = Modifier
                  .size(34.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .background(color)
                  .border(1.dp, palette.borderHighlight, RoundedCornerShape(8.dp))
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = label,
                fontSize = 11.sp,
                color = palette.textMedium,
                maxLines = 1
              )
            }
          }
        }
      }
    }
  }
}
