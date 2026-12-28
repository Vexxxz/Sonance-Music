package vex.sonance.app.ui.menu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import vex.sonance.app.R
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageFilterKeyChip
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.viewmodels.ConvertedSongLog
import vex.sonance.app.viewmodels.CsvImportState

@Composable
fun CsvColumnMappingDialog(
  isVisible: Boolean,
  csvState: CsvImportState,
  onDismiss: () -> Unit,
  onConfirm: (CsvImportState) -> Unit,
) {
  if (!isVisible) return

  val stage = SonanceStageTokens.colors
  var artistColumnIndex by remember { mutableIntStateOf(csvState.artistColumnIndex) }
  var titleColumnIndex by remember { mutableIntStateOf(csvState.titleColumnIndex) }
  var urlColumnIndex by remember { mutableIntStateOf(csvState.urlColumnIndex) }
  var hasHeader by remember { mutableStateOf(csvState.hasHeader) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier.fillMaxWidth(0.95f),
      shape = SonanceStageTokens.shapes.stageHero,
      color = stage.elevated,
      border = BorderStroke(1.dp, stage.borderStrong),
      tonalElevation = 0.dp,
    ) {
      Column(
        modifier = Modifier.padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Text(
          text = stringResource(R.string.map_csv_columns),
          style = SonanceStageTokens.type.stageHeadline,
          fontWeight = FontWeight.Bold,
          color = stage.inkPrimary,
        )

        if (csvState.previewRows.isNotEmpty()) {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = SonanceStageTokens.shapes.sleeve,
            color = stage.sleeve,
            border = BorderStroke(1.dp, stage.border),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = stringResource(R.string.preview).uppercase(),
                style = SonanceStageTokens.type.microTag,
                color = stage.inkSecondary,
              )

              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                csvState.previewRows.take(5).forEachIndexed { rowIndex, row ->
                  Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    row.forEachIndexed { colIndex, cell ->
                      val isTagged =
                        (rowIndex == 0 && hasHeader) ||
                          colIndex == artistColumnIndex ||
                          colIndex == titleColumnIndex ||
                          (colIndex == urlColumnIndex && urlColumnIndex >= 0)
                      Box(
                        modifier =
                          Modifier.width(120.dp)
                            .clip(SonanceStageTokens.shapes.tag)
                            .background(
                              when {
                                rowIndex == 0 && hasHeader -> stage.accent.copy(alpha = 0.22f)
                                colIndex == artistColumnIndex -> stage.secondary.copy(alpha = 0.2f)
                                colIndex == titleColumnIndex -> stage.tray
                                colIndex == urlColumnIndex && urlColumnIndex >= 0 ->
                                  stage.success.copy(alpha = 0.16f)
                                else -> stage.canvas
                              }
                            )
                            .border(
                              width = 1.dp,
                              color = if (isTagged) stage.borderStrong else stage.border,
                              shape = SonanceStageTokens.shapes.tag,
                            )
                            .padding(6.dp)
                      ) {
                        Text(
                          text = cell.take(18),
                          style = SonanceStageTokens.type.microTag.copy(
                            fontFamily = FontFamily.Monospace
                          ),
                          color = stage.inkPrimary,
                          maxLines = 2,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Checkbox(
            checked = hasHeader,
            onCheckedChange = { hasHeader = it },
            colors =
              CheckboxDefaults.colors(
                checkedColor = stage.accent,
                checkmarkColor = stage.onAccent,
                uncheckedColor = stage.inkSecondary,
              ),
          )
          Text(
            text = stringResource(R.string.first_row_is_header),
            style = SonanceStageTokens.type.body,
            color = stage.inkPrimary,
          )
        }

        ColumnSelector(
          label = stringResource(R.string.artist_name_column),
          selectedIndex = artistColumnIndex,
          maxColumns = csvState.previewRows.firstOrNull()?.size ?: 0,
          onSelected = { artistColumnIndex = it },
        )

        ColumnSelector(
          label = stringResource(R.string.song_title_column),
          selectedIndex = titleColumnIndex,
          maxColumns = csvState.previewRows.firstOrNull()?.size ?: 0,
          onSelected = { titleColumnIndex = it },
        )

        ColumnSelector(
          label = stringResource(R.string.youtube_url_column),
          selectedIndex = urlColumnIndex,
          maxColumns = csvState.previewRows.firstOrNull()?.size ?: 0,
          allowNone = true,
          onSelected = { urlColumnIndex = it },
        )

        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
          StageActionButton(
            label = stringResource(R.string.cancel),
            onClick = onDismiss,
            tone = StageButtonTone.Ghost,
          )
          StageActionButton(
            label = stringResource(R.string.continue_action),
            onClick = {
              onConfirm(
                CsvImportState(
                  previewRows = csvState.previewRows,
                  artistColumnIndex = artistColumnIndex,
                  titleColumnIndex = titleColumnIndex,
                  urlColumnIndex = urlColumnIndex,
                  hasHeader = hasHeader,
                )
              )
            },
          )
        }
      }
    }
  }
}

@Composable
private fun ColumnSelector(
  label: String,
  selectedIndex: Int,
  maxColumns: Int,
  allowNone: Boolean = false,
  onSelected: (Int) -> Unit,
) {
  val stage = SonanceStageTokens.colors
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = label.uppercase(),
      style = SonanceStageTokens.type.microTag,
      color = stage.inkSecondary,
    )

    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      if (allowNone) {
        StageFilterKeyChip(
          label = stringResource(R.string.none),
          selected = selectedIndex == -1,
          onClick = { onSelected(-1) },
        )
      }

      repeat(maxColumns) { index ->
        StageFilterKeyChip(
          label = stringResource(R.string.column_label, index + 1),
          selected = selectedIndex == index,
          onClick = { onSelected(index) },
        )
      }
    }
  }
}

@Composable
fun CsvImportProgressDialog(
  isVisible: Boolean,
  progress: Int,
  recentLogs: List<ConvertedSongLog>,
  onDismiss: () -> Unit,
) {
  if (!isVisible) return

  val stage = SonanceStageTokens.colors
  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        dismissOnBackPress = false,
        dismissOnClickOutside = false,
      ),
  ) {
    Surface(
      modifier = Modifier.fillMaxWidth(0.86f),
      shape = SonanceStageTokens.shapes.stageHero,
      color = stage.elevated,
      border = BorderStroke(1.dp, stage.borderStrong),
      tonalElevation = 0.dp,
    ) {
      Column(
        modifier = Modifier.padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          text = stringResource(R.string.importing_csv),
          style = SonanceStageTokens.type.stageHeadline,
          fontWeight = FontWeight.Bold,
          color = stage.inkPrimary,
        )

        LinearProgressIndicator(
          progress = { progress / 100f },
          color = stage.accent,
          trackColor = stage.borderStrong,
          modifier = Modifier.fillMaxWidth().height(8.dp).clip(SonanceStageTokens.shapes.tag),
        )

        Text(
          text = stringResource(R.string.percentage_format, progress),
          style = SonanceStageTokens.type.microTag.copy(fontFeatureSettings = "tnum"),
          color = stage.inkSecondary,
        )

        if (recentLogs.isNotEmpty()) {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = SonanceStageTokens.shapes.sleeve,
            color = stage.sleeve,
            border = BorderStroke(1.dp, stage.border),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = stringResource(R.string.recently_converted).uppercase(),
                style = SonanceStageTokens.type.microTag,
                color = stage.inkSecondary,
              )

              recentLogs.forEach { log ->
                Surface(
                  modifier = Modifier.fillMaxWidth(),
                  shape = SonanceStageTokens.shapes.tag,
                  color = stage.tray,
                  border = BorderStroke(1.dp, stage.border),
                ) {
                  Column(
                    modifier = Modifier.padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                  ) {
                    Text(
                      text = log.title,
                      style = SonanceStageTokens.type.microTag,
                      fontWeight = FontWeight.SemiBold,
                      color = stage.inkPrimary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = log.artists,
                      style = SonanceStageTokens.type.microTag,
                      color = stage.inkSecondary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
