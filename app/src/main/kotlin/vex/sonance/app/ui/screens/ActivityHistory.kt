/** Echo Music Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vex.sonance.app.R
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.theme.SonanceStageTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityHistoryBottomSheet(
  onDismiss: () -> Unit,
  totalPlayTimeMs: Long,
  allTimePlayTimeMs: Long,
  uniqueSongs: Int,
  uniqueArtists: Int,
  uniqueAlbums: Int,
  periodLabel: String,
) {
  val stage = SonanceStageTokens.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    dragHandle = {
      Box(
        modifier =
          Modifier.padding(top = 12.dp, bottom = 8.dp)
            .size(width = 36.dp, height = 4.dp)
            .background(stage.borderStrong, CircleShape)
      )
    },
    containerColor = stage.elevated,
    contentColor = stage.inkPrimary,
    scrimColor = stage.scrim,
    shape = SonanceStageTokens.shapes.sheet,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp)
          .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.activity_history),
            style = SonanceStageTokens.type.stageHeadline,
            fontWeight = FontWeight.Bold,
            color = stage.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = periodLabel,
            style = SonanceStageTokens.type.caption,
            color = stage.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        StageKeyButton(onClick = onDismiss) {
          Icon(
            painter = painterResource(R.drawable.close),
            contentDescription = stringResource(R.string.close),
            tint = stage.inkSecondary,
          )
        }
      }

      Spacer(modifier = Modifier.height(20.dp))

      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = SonanceStageTokens.shapes.sleeve,
        color = stage.sleeve,
        border = BorderStroke(1.dp, stage.borderStrong),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          val durationText = formatDuration(totalPlayTimeMs)
          val durationFontSize =
            when {
              durationText.length <= 7 -> 34.sp
              durationText.length == 8 -> 28.sp
              durationText.length == 9 -> 24.sp
              else -> 20.sp
            }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.total_listening_time).uppercase(),
              style = SonanceStageTokens.type.microTag,
              color = stage.accent,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = durationText,
              style =
                SonanceStageTokens.type.stageDisplay.copy(
                  fontWeight = FontWeight.Bold,
                  fontSize = durationFontSize,
                  letterSpacing = (-1).sp,
                  fontFeatureSettings = "tnum",
                ),
              color = stage.inkPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Spacer(modifier = Modifier.width(16.dp))
          Box(
            modifier =
              Modifier.size(46.dp)
                .background(stage.tray, SonanceStageTokens.shapes.tag),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              painter = painterResource(R.drawable.timer),
              contentDescription = null,
              tint = stage.accent,
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val segments =
          listOf(
            Triple(R.drawable.music_note, uniqueSongs, R.string.songs),
            Triple(R.drawable.artist, uniqueArtists, R.string.artists),
            Triple(R.drawable.album, uniqueAlbums, R.string.albums),
          )
        segments.forEachIndexed { idx, (iconRes, count, labelRes) ->
          val segShape =
            when (idx) {
              0 ->
                RoundedCornerShape(
                  topStart = 18.dp,
                  bottomStart = 18.dp,
                  topEnd = 6.dp,
                  bottomEnd = 6.dp,
                )
              segments.lastIndex ->
                RoundedCornerShape(
                  topEnd = 18.dp,
                  bottomEnd = 18.dp,
                  topStart = 6.dp,
                  bottomStart = 6.dp,
                )
              else -> RoundedCornerShape(6.dp)
            }
          Surface(
            modifier = Modifier.weight(1f).height(108.dp),
            shape = segShape,
            color = stage.tray,
            border = BorderStroke(1.dp, stage.border),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 4.dp),
              ) {
                Icon(
                  painter = painterResource(iconRes),
                  contentDescription = null,
                  tint = stage.accent,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.height(6.dp))
                val countText = count.toString()
                val countFontSize =
                  when {
                    countText.length <= 3 -> 24.sp
                    countText.length == 4 -> 20.sp
                    else -> 16.sp
                  }
                Text(
                  text = countText,
                  style =
                    SonanceStageTokens.type.stageHeadline.copy(
                      fontWeight = FontWeight.Bold,
                      fontSize = countFontSize,
                      letterSpacing = (-0.5).sp,
                      fontFeatureSettings = "tnum",
                    ),
                  color = stage.inkPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = stringResource(labelRes),
                  style = SonanceStageTokens.type.microTag,
                  color = stage.inkSecondary,
                  fontWeight = FontWeight.Medium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = SonanceStageTokens.shapes.sleeve,
        color = stage.sleeve,
        border = BorderStroke(1.dp, stage.border),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f),
          ) {
            Box(
              modifier =
                Modifier.size(40.dp).background(stage.tray, SonanceStageTokens.shapes.tag),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                painter = painterResource(R.drawable.timer),
                contentDescription = null,
                tint = stage.inkSecondary,
                modifier = Modifier.size(20.dp),
              )
            }
            Column {
              Text(
                text = stringResource(R.string.all_time).uppercase(),
                style = SonanceStageTokens.type.microTag,
                color = stage.inkSecondary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = stringResource(R.string.total_listening_time),
                style = SonanceStageTokens.type.microTag,
                color = stage.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          Spacer(modifier = Modifier.width(12.dp))
          val allTimeText = formatDuration(allTimePlayTimeMs)
          val allTimeFontSize =
            when {
              allTimeText.length <= 7 -> 20.sp
              allTimeText.length == 8 -> 18.sp
              allTimeText.length == 9 -> 16.sp
              else -> 14.sp
            }
          Text(
            text = allTimeText,
            style =
              SonanceStageTokens.type.sectionTitle.copy(
                fontWeight = FontWeight.Bold,
                fontSize = allTimeFontSize,
                letterSpacing = (-0.5).sp,
                fontFeatureSettings = "tnum",
              ),
            color = stage.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

/** Converts milliseconds to a human-readable "Xh Ym" string */
private fun formatDuration(ms: Long): String {
  if (ms <= 0L) return "0m"
  val totalMinutes = ms / 60_000
  val hours = totalMinutes / 60
  val minutes = totalMinutes % 60
  return when {
    hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
    hours > 0 -> "${hours}h"
    else -> "${minutes}m"
  }
}
