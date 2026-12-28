package vex.sonance.app.ui.component

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import vex.sonance.app.R
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.LyricsEntity
import vex.sonance.app.lyrics.LyricsEntry
import vex.sonance.app.lyrics.LyricsTranslationHelper

@Composable
internal fun LyricsTranslationEffects(
  mediaId: String?,
  songId: String,
  showLyrics: Boolean,
  lines: List<LyricsEntry>,
  lyricsEntity: LyricsEntity?,
  translationPrefs: TranslationPrefs,
  translationStatus: LyricsTranslationHelper.TranslationStatus,
  scope: CoroutineScope,
  context: Context,
  database: MusicDatabase,
  onBannerVisibilityChange: (Boolean) -> Unit,
) {
  DisposableEffect(Unit) {
    LyricsTranslationHelper.setCompositionActive(true)
    onDispose {
      LyricsTranslationHelper.setCompositionActive(false)
      LyricsTranslationHelper.cancelTranslation()
      LyricsTranslationHelper.resetStatus()
    }
  }

  LaunchedEffect(mediaId) {
    LyricsTranslationHelper.cancelTranslation()
    LyricsTranslationHelper.resetStatus()
    onBannerVisibilityChange(false)
  }

  LaunchedEffect(translationStatus) {
    if (translationStatus is LyricsTranslationHelper.TranslationStatus.Idle) {
      onBannerVisibilityChange(false)
      return@LaunchedEffect
    }
    onBannerVisibilityChange(true)
    delay(3000)
    onBannerVisibilityChange(false)
    if (
      translationStatus is LyricsTranslationHelper.TranslationStatus.Error ||
        translationStatus is LyricsTranslationHelper.TranslationStatus.Success
    ) {
      LyricsTranslationHelper.resetStatus()
    }
  }

  LaunchedEffect(
    lines,
    lyricsEntity,
    translationPrefs.translateLanguage,
    translationPrefs.translateMode,
    translationPrefs.autoTranslate,
  ) {
    if (lines.isEmpty() || lyricsEntity == null) return@LaunchedEffect

    LyricsTranslationHelper.loadTranslationsFromDatabase(
      lyrics = lines,
      lyricsEntity = lyricsEntity,
      targetLanguage = translationPrefs.translateLanguage,
      mode = translationPrefs.translateMode,
    )

    delay(100)

    if (
      translationPrefs.autoTranslate &&
        translationPrefs.effectiveApiKey.isNotBlank() &&
        !LyricsTranslationHelper.hasTranslations(lyricsEntity) &&
        LyricsTranslationHelper.status.value !is
          LyricsTranslationHelper.TranslationStatus.Translating &&
        !LyricsTranslationHelper.hasActiveTranslations.value
    ) {
      LyricsTranslationHelper.triggerManualTranslation()
    }
  }

  LaunchedEffect(showLyrics, lines.size) {
    LyricsTranslationHelper.manualTrigger.collect {
      if (showLyrics && lines.isNotEmpty() && translationPrefs.effectiveApiKey.isNotBlank()) {
        LyricsTranslationHelper.translateLyrics(
          lyrics = lines,
          targetLanguage = translationPrefs.translateLanguage,
          apiKey = translationPrefs.openRouterApiKey,
          baseUrl = translationPrefs.openRouterBaseUrl,
          model = translationPrefs.openRouterModel,
          mode = translationPrefs.translateMode,
          scope = scope,
          context = context,
          provider = translationPrefs.aiProvider,
          deeplApiKey = translationPrefs.deeplApiKey,
          deeplFormality = translationPrefs.deeplFormality,
          useStreaming = true,
          songId = songId,
          database = database,
        )
      } else if (translationPrefs.effectiveApiKey.isBlank()) {
        Toast.makeText(
            context,
            context.getString(R.string.ai_api_key_required),
            Toast.LENGTH_SHORT,
          )
          .show()
      }
    }
  }

  LaunchedEffect(Unit) {
    LyricsTranslationHelper.clearTranslationsTrigger.collect {
      lines.forEach { it.translatedTextFlow.value = null }
    }
  }
}

@Composable
internal fun LyricsTranslationBanner(
  visible: Boolean,
  translationStatus: LyricsTranslationHelper.TranslationStatus,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = visible && translationStatus !is LyricsTranslationHelper.TranslationStatus.Idle,
    enter = fadeIn() + slideInVertically { -it },
    exit = fadeOut() + slideOutVertically { -it },
    modifier = modifier.fillMaxWidth().zIndex(1f).padding(top = 56.dp),
  ) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
      when (translationStatus) {
        is LyricsTranslationHelper.TranslationStatus.Translating -> {
          val text =
            if (translationStatus.logs.isNotEmpty()) translationStatus.logs.last()
            else stringResource(R.string.ai_translating_lyrics)
          TranslationStatusPill(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            text = text,
            leadingIcon = {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            },
          )
        }
        is LyricsTranslationHelper.TranslationStatus.Error -> {
          TranslationStatusPill(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            text = translationStatus.message,
            leadingIcon = {
              Icon(
                painter = painterResource(R.drawable.error),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(16.dp),
              )
            },
          )
        }
        is LyricsTranslationHelper.TranslationStatus.Success -> {
          TranslationStatusPill(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            text = stringResource(R.string.ai_lyrics_translated),
            leadingIcon = {
              Icon(
                painter = painterResource(R.drawable.check),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(16.dp),
              )
            },
          )
        }
        is LyricsTranslationHelper.TranslationStatus.Idle -> Unit
      }
    }
  }
}

@Composable
private fun TranslationStatusPill(
  containerColor: Color,
  contentColor: Color,
  text: String,
  leadingIcon: @Composable () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = containerColor),
    shape = RoundedCornerShape(16.dp),
    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      leadingIcon()
      Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = contentColor,
      )
    }
  }
}

@Composable
internal fun LyricsBottomActionBar(
  showAutoScrollButton: Boolean,
  isSelectionModeActive: Boolean,
  hasSelection: Boolean,
  onResumeAutoScroll: () -> Unit,
  onCancelSelection: () -> Unit,
  onShareSelected: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier.padding(bottom = 16.dp)) {
    AnimatedVisibility(
      visible = showAutoScrollButton,
      enter = slideInVertically { it } + fadeIn(),
      exit = slideOutVertically { it } + fadeOut(),
    ) {
      FilledTonalButton(onClick = onResumeAutoScroll) {
        Icon(
          painter = painterResource(id = R.drawable.sync),
          contentDescription = stringResource(R.string.auto_scroll),
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = stringResource(R.string.auto_scroll))
      }
    }

    AnimatedVisibility(
      visible = isSelectionModeActive,
      enter = slideInVertically { it } + fadeIn(),
      exit = slideOutVertically { it } + fadeOut(),
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        FilledTonalButton(onClick = onCancelSelection) {
          Icon(
            painter = painterResource(id = R.drawable.close),
            contentDescription = stringResource(R.string.cancel),
            modifier = Modifier.size(20.dp),
          )
        }
        FilledTonalButton(onClick = onShareSelected, enabled = hasSelection) {
          Icon(
            painter = painterResource(id = R.drawable.share),
            contentDescription = stringResource(R.string.share_selected),
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(text = stringResource(R.string.share))
        }
      }
    }
  }
}
