package vex.sonance.app.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.db.entities.LyricsEntity
import vex.sonance.app.lyrics.LyricsUtils.parseLyrics
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.ui.component.shimmer.ShimmerHost
import vex.sonance.app.ui.component.shimmer.TextPlaceholder

@Composable
fun PlayerSyncedLyricsView(
  mediaMetadata: MediaMetadata?,
  positionProvider: () -> Long,
  modifier: Modifier = Modifier,
) {
  val playerConnection = LocalPlayerConnection.current ?: return
  val currentLyrics by playerConnection.currentLyrics.collectAsState(initial = null)
  val currentSong by playerConnection.currentSong.collectAsState(initial = null)
  val context = LocalContext.current
  val database = LocalDatabase.current
  val coroutineScope = rememberCoroutineScope()

  LaunchedEffect(mediaMetadata?.id, currentLyrics) {
    if (mediaMetadata != null && currentLyrics == null) {
      delay(500)
      coroutineScope.launch(Dispatchers.IO) {
        try {
          val existing = database.lyrics(mediaMetadata.id).firstOrNull()
          if (existing != null) return@launch
          val entryPoint =
            EntryPointAccessors.fromApplication(
              context.applicationContext,
              vex.sonance.app.di.LyricsHelperEntryPoint::class.java,
            )
          val lyricsHelper = entryPoint.lyricsHelper()
          val fetchedLyricsWithProvider = lyricsHelper.getLyrics(mediaMetadata)
          val fetchedText = fetchedLyricsWithProvider.lyrics?.trim().orEmpty()
          if (
            fetchedText.isNotBlank() &&
              fetchedText != LyricsEntity.LYRICS_NOT_FOUND
          ) {
            database.query {
              upsert(
                LyricsEntity(
                  mediaMetadata.id,
                  fetchedText,
                  fetchedLyricsWithProvider.providerName,
                )
              )
            }
          }
        } catch (e: Exception) {
          // Ignore failures
        }
      }
    }
  }

  val lines =
    remember(currentLyrics) {
      val lyricsText = currentLyrics?.lyrics?.trim()
      if (lyricsText.isNullOrEmpty()) return@remember emptyList()
      val parsed = parseLyrics(lyricsText).filter { it.text.isNotBlank() }
      if (parsed.any { it.time > 0L }) parsed else emptyList()
    }

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = vex.sonance.app.constants.PlayerHorizontalPadding),
    contentAlignment = Alignment.CenterStart,
  ) {
    if (currentLyrics == null) {
      // Loading skeleton
      ShimmerHost(modifier = Modifier.fillMaxWidth()) {
        TextPlaceholder(
          height = 20.dp,
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth(0.6f),
        )
      }
    } else if (lines.isEmpty()) {
      // No synced lyrics found - just empty state, show nothing
    } else {
      val effectivePosition = positionProvider()
      val lyricsOffset = currentSong?.song?.lyricsOffset?.toLong() ?: 0L
      val currentLineIndex =
        remember(effectivePosition, lyricsOffset, lines) {
          val index = lines.indexOfLast { it.time <= effectivePosition + lyricsOffset }
          if (index >= 0) index else 0
        }
      val currentLine = lines.getOrNull(currentLineIndex)?.text ?: ""

      AnimatedContent(
        targetState = currentLine,
        transitionSpec = {
          (fadeIn() + slideInVertically { height -> height })
            .togetherWith(fadeOut() + slideOutVertically { height -> -height })
            .using(SizeTransform(clip = false))
        },
        label = "SyncedLyrics",
      ) { lineText ->
        Text(
          text = lineText,
          color = Color.White,
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Left,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }
}
