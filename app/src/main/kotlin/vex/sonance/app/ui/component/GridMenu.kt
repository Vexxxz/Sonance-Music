package vex.sonance.app.ui.component

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.offline.Download
import vex.sonance.app.R
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.makeTimeString

val GridMenuItemHeight = 104.dp

@Composable
fun GridMenu(
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = PaddingValues(0.dp),
  content: LazyGridScope.() -> Unit,
) {
  LazyVerticalGrid(
    columns = GridCells.Adaptive(minSize = 112.dp),
    modifier = modifier,
    contentPadding = contentPadding,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    content = content,
  )
}

fun LazyGridScope.GridMenuItem(
  modifier: Modifier = Modifier,
  @DrawableRes icon: Int,
  tint: @Composable () -> Color = { SonanceStageTokens.colors.accent },
  @StringRes title: Int,
  enabled: Boolean = true,
  onClick: () -> Unit,
) =
  GridMenuItem(
    modifier = modifier,
    icon = { Icon(painter = painterResource(icon), tint = tint(), contentDescription = null) },
    title = title,
    enabled = enabled,
    onClick = onClick,
  )

fun LazyGridScope.GridMenuItem(
  modifier: Modifier = Modifier,
  icon: @Composable BoxScope.() -> Unit,
  @StringRes title: Int,
  enabled: Boolean = true,
  onClick: () -> Unit,
) {
  item {
    val colors = SonanceStageTokens.colors
    Column(
      modifier =
        modifier
          .clip(SonanceStageTokens.shapes.control)
          .background(if (enabled) colors.sleeve else colors.disabledSurface)
          .border(1.dp, colors.border, SonanceStageTokens.shapes.control)
          .height(GridMenuItemHeight)
          .clickable(enabled = enabled, onClick = onClick)
          .alpha(if (enabled) 1f else 0.55f)
          .padding(10.dp),
      verticalArrangement = Arrangement.Center,
    ) {
      Box(
        modifier = Modifier.fillMaxWidth().weight(1f),
        contentAlignment = Alignment.Center,
      ) {
        CompositionLocalProvider(LocalContentColor provides colors.accent) {
          icon()
        }
      }
      Text(
        text = stringResource(title),
        style = SonanceStageTokens.type.caption,
        color = colors.inkPrimary,
        textAlign = TextAlign.Center,
        maxLines = 2,
        modifier =
          Modifier.fillMaxWidth()
            .height(
              with(LocalDensity.current) {
                SonanceStageTokens.type.caption.lineHeight.toDp() * 2
              }
            ),
      )
    }
  }
}

fun LazyGridScope.DownloadGridMenu(
  @Download.State state: Int?,
  onRemoveDownload: () -> Unit,
  onDownload: () -> Unit,
) {
  when (state) {
    Download.STATE_COMPLETED -> {
      GridMenuItem(
        icon = R.drawable.offline,
        title = R.string.remove_download,
        onClick = onRemoveDownload,
      )
    }
    Download.STATE_QUEUED,
    Download.STATE_DOWNLOADING -> {
      GridMenuItem(
        icon = {
          CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            strokeWidth = 2.dp,
            color = SonanceStageTokens.colors.accent,
          )
        },
        title = R.string.downloading,
        onClick = onRemoveDownload,
      )
    }
    else -> {
      GridMenuItem(
        icon = R.drawable.download,
        title = R.string.action_download,
        onClick = onDownload,
      )
    }
  }
}

fun LazyGridScope.SleepTimerGridMenu(
  modifier: Modifier = Modifier,
  sleepTimerTimeLeft: Long,
  enabled: Boolean = true,
  onClick: () -> Unit,
) {
  item {
    val colors = SonanceStageTokens.colors
    Column(
      modifier =
        modifier
          .clip(SonanceStageTokens.shapes.control)
          .background(colors.sleeve)
          .border(1.dp, if (enabled) colors.accent else colors.border, SonanceStageTokens.shapes.control)
          .height(GridMenuItemHeight)
          .clickable(onClick = onClick)
          .padding(10.dp)
    ) {
      Box(
        modifier = Modifier.fillMaxWidth().weight(1f),
        contentAlignment = Alignment.Center,
        content = {
          Icon(
            painterResource(R.drawable.bedtime),
            contentDescription = null,
            tint = if (enabled) colors.accent else colors.inkMuted,
          )
        },
      )
      Text(
        text =
          if (enabled) makeTimeString(sleepTimerTimeLeft)
          else stringResource(id = R.string.sleep_timer),
        style = SonanceStageTokens.type.caption,
        color = colors.inkPrimary,
        textAlign = TextAlign.Center,
        maxLines = 2,
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}
