package vex.sonance.app.ui.component

import android.content.Context
import android.content.Intent
import android.text.Layout
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.R
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.ui.screens.settings.LyricsPosition
import vex.sonance.app.utils.ComposeToImage

private val DefaultBackgroundSwatches =
  listOf(
    Color(0xFF242424),
    Color(0xFF121212),
    Color.White,
    Color.Black,
    Color(0xFFF5F5F5),
    Color(0xFFEC5464),
    Color(0xFF039BE5),
    Color(0xFF43A047),
    Color(0xFF8E24AA),
  )

private val DefaultPrimaryTextSwatches =
  listOf(
    Color.White,
    Color.Black,
    Color(0xFF1DB954),
    Color(0xFFEC5464),
    Color(0xFF039BE5),
    Color(0xFFFFB300),
  )

private val DefaultSecondaryTextSwatches =
  listOf(
    Color.White.copy(alpha = 0.7f),
    Color.Black.copy(alpha = 0.7f),
    Color(0xFF1DB954).copy(alpha = 0.7f),
    Color(0xFFEC5464).copy(alpha = 0.7f),
    Color(0xFF039BE5).copy(alpha = 0.7f),
  )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LyricsImageProgressDialog() {
  BasicAlertDialog(onDismissRequest = {}) {
    Card(
      shape = MaterialTheme.shapes.medium,
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
    ) {
      Box(modifier = Modifier.padding(32.dp)) {
        Text(
          text =
            stringResource(R.string.generating_image) + "\n" + stringResource(R.string.please_wait),
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LyricsShareOptionDialog(
  lyricsText: String,
  songTitle: String,
  artists: String,
  mediaId: String?,
  context: Context,
  onDismiss: () -> Unit,
  onShareAsImage: () -> Unit,
  onShareAsVideo: (() -> Unit)? = null,
) {
  BasicAlertDialog(onDismissRequest = onDismiss) {
    Card(
      shape = RoundedCornerShape(24.dp),
      elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
      colors =
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
      modifier = Modifier.fillMaxWidth(0.9f),
    ) {
      Column(modifier = Modifier.padding(20.dp)) {
        Text(
          text = stringResource(R.string.share_lyrics),
          fontWeight = FontWeight.Bold,
          fontSize = 20.sp,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(16.dp))

        FilledTonalButton(
          onClick = {
            val songLink = "https://music.youtube.com/watch?v=$mediaId"
            val shareIntent =
              Intent().apply {
                action = Intent.ACTION_SEND
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "\"$lyricsText\"\n\n$songTitle - $artists\n$songLink")
              }
            context.startActivity(
              Intent.createChooser(shareIntent, context.getString(R.string.share_lyrics))
            )
            onDismiss()
          },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(text = stringResource(R.string.share_as_text), fontSize = 16.sp)
        }

        Spacer(modifier = Modifier.height(8.dp))

        FilledTonalButton(onClick = onShareAsImage, modifier = Modifier.fillMaxWidth()) {
          Text(text = stringResource(R.string.share_as_image), fontSize = 16.sp)
        }

        if (onShareAsVideo != null) {
          Spacer(modifier = Modifier.height(8.dp))

          FilledTonalButton(onClick = onShareAsVideo, modifier = Modifier.fillMaxWidth()) {
            Text(text = stringResource(R.string.share_as_video), fontSize = 16.sp)
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
          horizontalArrangement = Arrangement.End,
        ) {
          TextButton(onClick = onDismiss, modifier = Modifier.padding(end = 4.dp)) {
            Text(
              text = stringResource(R.string.cancel),
              fontSize = 14.sp,
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun LyricsImageCustomizeDialog(
  lyricsText: String,
  songTitle: String,
  artists: String,
  mediaMetadata: MediaMetadata?,
  lyricsTextPosition: LyricsPosition,
  previewBackgroundColor: Color,
  previewTextColor: Color,
  previewSecondaryTextColor: Color,
  onBackgroundColorChange: (Color) -> Unit,
  onTextColorChange: (Color) -> Unit,
  onSecondaryTextColorChange: (Color) -> Unit,
  containerSize: IntSize,
  density: Density,
  scope: CoroutineScope,
  context: Context,
  onDismiss: () -> Unit,
  onProgressChange: (Boolean) -> Unit,
) {
  val coverUrl = mediaMetadata?.thumbnailUrl
  val paletteColors = rememberCoverPaletteColors(coverUrl, context)
  var previewBackgroundStyle by remember { mutableStateOf(LyricsBackgroundStyle.SOLID) }
  val lyricsTextAlign = positionToTextAlign(lyricsTextPosition)

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize().padding(WindowInsets.systemBars.asPaddingValues()).padding(16.dp),
      contentAlignment = Alignment.Center,
    ) {
      Card(
        shape = RoundedCornerShape(28.dp),
        colors =
          CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = Modifier.fillMaxWidth().heightIn(max = 650.dp),
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier =
            Modifier.fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 24.dp, vertical = 28.dp),
        ) {
          Text(
            text = stringResource(id = R.string.customize_colors),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
          )

          Spacer(modifier = Modifier.height(12.dp))

          Text(
            text = stringResource(id = R.string.player_background_style),
            style = MaterialTheme.typography.titleMedium,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(vertical = 8.dp),
          ) {
            LyricsBackgroundStyle.entries.forEach { style ->
              val label =
                when (style) {
                  LyricsBackgroundStyle.SOLID -> stringResource(R.string.player_background_solid)
                  LyricsBackgroundStyle.BLUR -> stringResource(R.string.player_background_blur)
                  LyricsBackgroundStyle.GRADIENT -> stringResource(R.string.gradient)
                }
              FilterChip(
                selected = previewBackgroundStyle == style,
                onClick = { previewBackgroundStyle = style },
                label = { Text(label) },
              )
            }
          }

          Box(
            modifier =
              Modifier.fillMaxWidth().aspectRatio(1f).padding(8.dp).clip(RoundedCornerShape(12.dp))
          ) {
            LyricsImageCard(
              lyricText = lyricsText,
              mediaMetadata = mediaMetadata ?: return@Box,
              backgroundColor = previewBackgroundColor,
              backgroundStyle = previewBackgroundStyle,
              textColor = previewTextColor,
              secondaryTextColor = previewSecondaryTextColor,
              textAlign = lyricsTextAlign,
            )
          }

          Spacer(modifier = Modifier.height(24.dp))

          LyricsColorSwatchSection(
            title = stringResource(id = R.string.background_color),
            colors = (paletteColors + DefaultBackgroundSwatches).distinct().take(12),
            selectedColor = previewBackgroundColor,
            onSelectColor = onBackgroundColorChange,
          )

          Spacer(modifier = Modifier.height(8.dp))

          LyricsColorSwatchSection(
            title = stringResource(id = R.string.text_color),
            colors = (paletteColors + DefaultPrimaryTextSwatches).distinct().take(12),
            selectedColor = previewTextColor,
            onSelectColor = onTextColorChange,
          )

          Spacer(modifier = Modifier.height(8.dp))

          LyricsColorSwatchSection(
            title = stringResource(id = R.string.secondary_text_color),
            colors =
              (paletteColors.map { it.copy(alpha = 0.7f) } + DefaultSecondaryTextSwatches)
                .distinct()
                .take(12),
            selectedColor = previewSecondaryTextColor,
            onSelectColor = onSecondaryTextColorChange,
          )

          Spacer(modifier = Modifier.height(12.dp))

          Button(
            onClick = {
              onDismiss()
              onProgressChange(true)
              scope.launch {
                try {
                  val image =
                    ComposeToImage.createLyricsImage(
                      context = context,
                      coverArtUrl = coverUrl,
                      songTitle = songTitle,
                      artistName = artists,
                      lyrics = lyricsText,
                      width = (containerSize.width * density.density).toInt(),
                      height = (containerSize.height * density.density).toInt(),
                      backgroundColor = previewBackgroundColor.toArgb(),
                      backgroundStyle = previewBackgroundStyle,
                      textColor = previewTextColor.toArgb(),
                      secondaryTextColor = previewSecondaryTextColor.toArgb(),
                      lyricsAlignment =
                        when (lyricsTextPosition) {
                          LyricsPosition.LEFT -> Layout.Alignment.ALIGN_NORMAL
                          LyricsPosition.CENTER -> Layout.Alignment.ALIGN_CENTER
                          LyricsPosition.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
                        },
                    )
                  val uri =
                    ComposeToImage.saveBitmapAsFile(
                      context,
                      image,
                      "lyrics_${System.currentTimeMillis()}",
                    )
                  val shareIntent =
                    Intent(Intent.ACTION_SEND).apply {
                      type = "image/png"
                      putExtra(Intent.EXTRA_STREAM, uri)
                      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                  context.startActivity(
                    Intent.createChooser(shareIntent, context.getString(R.string.share_lyrics))
                  )
                } catch (e: Exception) {
                  Toast.makeText(
                      context,
                      context.getString(R.string.failed_to_create_image, e.message),
                      Toast.LENGTH_SHORT,
                    )
                    .show()
                } finally {
                  onProgressChange(false)
                }
              }
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(stringResource(id = R.string.share))
          }

          Spacer(
            modifier =
              Modifier.padding(
                bottom = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()
              )
          )
        }
      }
    }
  }
}

@Composable
private fun LyricsColorSwatchSection(
  title: String,
  colors: List<Color>,
  selectedColor: Color,
  onSelectColor: (Color) -> Unit,
) {
  Text(
    text = title,
    style = MaterialTheme.typography.titleMedium,
    fontWeight = FontWeight.Bold,
    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    textAlign = TextAlign.Start,
  )
  Row(
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    modifier =
      Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 12.dp),
  ) {
    colors.forEach { color ->
      val isSelected = selectedColor == color
      Box(
        modifier =
          Modifier.size(40.dp)
            .clip(CircleShape)
            .background(color)
            .clickable { onSelectColor(color) }
            .border(
              width = if (isSelected) 3.dp else 1.dp,
              color =
                if (isSelected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
              shape = CircleShape,
            )
      )
    }
  }
}

@Composable
private fun rememberCoverPaletteColors(coverUrl: String?, context: Context): List<Color> {
  val paletteColors = remember { mutableStateListOf<Color>() }
  LaunchedEffect(coverUrl) {
    if (coverUrl == null) return@LaunchedEffect
    withContext(Dispatchers.IO) {
      try {
        val req = ImageRequest.Builder(context).data(coverUrl).allowHardware(false).build()
        val bmp = context.imageLoader.execute(req).image?.toBitmap() ?: return@withContext
        val swatches = Palette.from(bmp).generate().swatches.sortedByDescending { it.population }
        val saturatedColors =
          swatches
            .map { Color(it.rgb) }
            .filter { color ->
              val hsv = FloatArray(3)
              android.graphics.Color.colorToHSV(color.toArgb(), hsv)
              hsv[1] > 0.2f
            }
        paletteColors.clear()
        paletteColors.addAll(saturatedColors.take(5))
      } catch (_: Exception) {}
    }
  }
  return paletteColors
}
