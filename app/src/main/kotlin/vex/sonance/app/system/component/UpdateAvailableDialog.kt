package vex.sonance.app.system.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import vex.sonance.app.BuildConfig
import vex.sonance.app.R
import vex.sonance.app.system.updater.ChangelogSection
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.utils.parseMarkdownToSections
import vex.sonance.app.ui.utils.parseSimpleMarkdown

enum class ChangelogDialogType {
  UPDATE_AVAILABLE,
  WHATS_NEW,
}

/** Modal dialog displaying release notes or an in-app update prompt with a draggable scrollbar. */
@Composable
fun SonanceChangelogDialog(
  type: ChangelogDialogType,
  version: String,
  changelog: List<ChangelogSection>,
  description: String?,
  onDismiss: () -> Unit,
  onUpdate: (() -> Unit)? = null,
) {
  val colors = SonanceStageTokens.colors
  val configuration = LocalConfiguration.current
  val scrollState = rememberScrollState()
  val coroutineScope = rememberCoroutineScope()
  var visible by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { visible = true }

  val cleanVersion =
    remember(version) {
      version.removePrefix("v").removePrefix("V").trim().ifBlank { version }
    }

  val (effectiveDescription, effectiveSections) =
    remember(changelog, description) {
      if (changelog.isNotEmpty()) {
        Pair(description?.takeIf { it.isNotBlank() }, changelog)
      } else if (!description.isNullOrBlank()) {
        parseMarkdownToSections(description)
      } else {
        Pair(null, emptyList())
      }
    }

  val totalCategories = effectiveSections.size
  val totalItems = effectiveSections.sumOf { it.items.size }
  val dialogMaxHeight = (configuration.screenHeightDp * 0.78f).dp.coerceIn(420.dp, 640.dp)

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    AnimatedVisibility(
      visible = visible,
      enter =
        fadeIn(tween(220)) +
          scaleIn(
            initialScale = 0.94f,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
          ),
    ) {
      Surface(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 20.dp)
            .widthIn(max = 440.dp)
            .heightIn(min = 360.dp, max = dialogMaxHeight),
        shape = SonanceStageTokens.shapes.sheet,
        color = colors.elevated,
        border = BorderStroke(1.dp, colors.borderStrong),
        tonalElevation = 0.dp,
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier =
                Modifier.size(44.dp)
                  .clip(SonanceStageTokens.shapes.control)
                  .background(colors.accent.copy(alpha = 0.14f))
                  .border(1.dp, colors.accent.copy(alpha = 0.35f), SonanceStageTokens.shapes.control),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                painter =
                  painterResource(
                    if (type == ChangelogDialogType.UPDATE_AVAILABLE) R.drawable.update
                    else R.drawable.new_release
                  ),
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(22.dp),
              )
            }

            Column(modifier = Modifier.weight(1f)) {
              val statusAccent =
                if (type == ChangelogDialogType.UPDATE_AVAILABLE) colors.accent
                else colors.success
              val statusLabel =
                if (type == ChangelogDialogType.UPDATE_AVAILABLE) "PEMBARUAN TERSEDIA"
                else "CATATAN RILIS"
              val headerEyebrow =
                if (totalItems > 0) "$statusLabel · $totalItems pembaruan" else statusLabel

              Text(
                text = headerEyebrow,
                style = SonanceStageTokens.type.microTag,
                color = statusAccent,
              )

              Spacer(modifier = Modifier.height(2.dp))

              Text(
                text =
                  if (type == ChangelogDialogType.UPDATE_AVAILABLE) {
                    "Sonance v$cleanVersion"
                  } else {
                    "Yang Baru di Sonance v$cleanVersion"
                  },
                style = SonanceStageTokens.type.title.copy(fontWeight = FontWeight.Bold, fontSize = 17.5.sp),
                color = colors.inkPrimary,
                maxLines = 1,
              )

              Spacer(modifier = Modifier.height(2.dp))

              val summarySuffix = if (totalCategories > 0) " · $totalCategories bagian" else ""
              Text(
                text =
                  if (type == ChangelogDialogType.UPDATE_AVAILABLE) {
                    "Terpasang: v${BuildConfig.VERSION_NAME}$summarySuffix"
                  } else {
                    "Versi aktif v${BuildConfig.VERSION_NAME}$summarySuffix"
                  },
                style = SonanceStageTokens.type.caption,
                color = colors.inkMuted,
              )
            }
          }

          HorizontalDivider(thickness = 1.dp, color = colors.border)

          Box(modifier = Modifier.weight(1f, fill = false).fillMaxWidth()) {
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .verticalScroll(scrollState)
                  .padding(end = if (scrollState.maxValue > 0) 10.dp else 0.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              if (!effectiveDescription.isNullOrBlank()) {
                Text(
                  text = parseSimpleMarkdown(effectiveDescription, colors.accent),
                  style = SonanceStageTokens.type.body.copy(fontSize = 13.sp, lineHeight = 19.sp),
                  color = colors.inkSecondary,
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                )
              }

              if (effectiveSections.isNotEmpty()) {
                effectiveSections.forEachIndexed { index, section ->
                  if (index > 0 || !effectiveDescription.isNullOrBlank()) {
                    HorizontalDivider(
                      thickness = 0.5.dp,
                      color = colors.border.copy(alpha = 0.6f),
                    )
                  }

                  Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Icon(
                        painter = painterResource(getSectionIcon(section.title)),
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp),
                      )

                      Text(
                        text = section.title.trim(),
                        style = SonanceStageTokens.type.labelStrong,
                        color = colors.inkPrimary,
                        modifier = Modifier.weight(1f),
                      )

                      Text(
                        text = "${section.items.size}",
                        style = SonanceStageTokens.type.numericTabular,
                        color = colors.inkMuted,
                      )
                    }

                    section.items.forEach { rawItem ->
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        verticalAlignment = Alignment.Top,
                      ) {
                        Box(
                          modifier =
                            Modifier.padding(top = 4.dp)
                              .size(width = 2.5.dp, height = 11.dp)
                              .background(colors.accent.copy(alpha = 0.85f))
                        )
                        Text(
                          text = parseSimpleMarkdown(rawItem.trim(), colors.accent),
                          style = SonanceStageTokens.type.body.copy(fontSize = 12.8.sp, lineHeight = 18.sp),
                          color = colors.inkSecondary,
                          modifier = Modifier.weight(1f),
                        )
                      }
                    }
                  }
                }
              } else if (effectiveDescription.isNullOrBlank()) {
                Text(
                  text = "Pembaruan ini mencakup perbaikan performa dan peningkatan stabilitas.",
                  style = SonanceStageTokens.type.body,
                  color = colors.inkSecondary,
                )
              }
            }

            if (scrollState.maxValue > 0) {
              BoxWithConstraints(
                modifier =
                  Modifier.align(Alignment.CenterEnd)
                    .width(18.dp)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp)
              ) {
                val trackHeight = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                val totalContent = (scrollState.maxValue + scrollState.viewportSize).toFloat()
                val thumbRatio =
                  if (totalContent > 0f) {
                    (scrollState.viewportSize.toFloat() / totalContent).coerceIn(0.12f, 0.85f)
                  } else 1f
                val thumbHeight = trackHeight * thumbRatio
                val maxOffset = (trackHeight - thumbHeight).coerceAtLeast(1f)
                val currentMaxScroll by rememberUpdatedState(scrollState.maxValue)
                var grabOffsetPx by remember { mutableFloatStateOf(0f) }

                val scrollRatio =
                  if (scrollState.maxValue > 0) {
                    (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f)
                  } else 0f
                val thumbOffset = scrollRatio * maxOffset

                Box(
                  modifier =
                    Modifier.fillMaxHeight()
                      .width(18.dp)
                      .pointerInput(trackHeight, thumbHeight) {
                        detectTapGestures { offset ->
                          val targetRatio =
                            ((offset.y - thumbHeight / 2f) / maxOffset).coerceIn(0f, 1f)
                          val targetScroll = (targetRatio * currentMaxScroll).roundToInt()
                          coroutineScope.launch { scrollState.animateScrollTo(targetScroll) }
                        }
                      }
                      .pointerInput(trackHeight, thumbHeight) {
                        detectVerticalDragGestures(
                          onDragStart = { offset ->
                            val ratioNow =
                              if (currentMaxScroll > 0) {
                                (scrollState.value.toFloat() / currentMaxScroll).coerceIn(0f, 1f)
                              } else 0f
                            val thumbTopNow = ratioNow * maxOffset
                            if (offset.y in (thumbTopNow - 24f)..(thumbTopNow + thumbHeight + 24f)) {
                              grabOffsetPx = offset.y - (thumbTopNow + thumbHeight / 2f)
                            } else {
                              grabOffsetPx = 0f
                              val targetRatio =
                                ((offset.y - thumbHeight / 2f) / maxOffset).coerceIn(0f, 1f)
                              val targetScroll = (targetRatio * currentMaxScroll).roundToInt()
                              coroutineScope.launch { scrollState.scrollTo(targetScroll) }
                            }
                          },
                          onDragEnd = { grabOffsetPx = 0f },
                          onDragCancel = { grabOffsetPx = 0f },
                          onVerticalDrag = { change, _ ->
                            change.consume()
                            val adjustedY = change.position.y - grabOffsetPx
                            val targetRatio =
                              ((adjustedY - thumbHeight / 2f) / maxOffset).coerceIn(0f, 1f)
                            val targetScroll = (targetRatio * currentMaxScroll).roundToInt()
                            coroutineScope.launch { scrollState.scrollTo(targetScroll) }
                          },
                        )
                      }
                ) {
                  Box(
                    modifier =
                      Modifier.align(Alignment.TopEnd)
                        .width(4.dp)
                        .fillMaxHeight()
                        .clip(SonanceStageTokens.shapes.tag)
                        .background(colors.border.copy(alpha = 0.45f))
                  ) {
                    Box(
                      modifier =
                        Modifier.fillMaxWidth()
                          .fillMaxHeight(thumbRatio)
                          .graphicsLayer { translationY = thumbOffset }
                          .clip(SonanceStageTokens.shapes.tag)
                          .background(colors.accent)
                    )
                  }
                }
              }
            }

            if (scrollState.value < scrollState.maxValue - 8) {
              Box(
                modifier =
                  Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(
                      Brush.verticalGradient(colors = listOf(Color.Transparent, colors.elevated))
                    )
              )
            }
          }

          HorizontalDivider(thickness = 1.dp, color = colors.border)

          if (type == ChangelogDialogType.UPDATE_AVAILABLE) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.End,
            ) {
              StageActionButton(
                label = "Nanti Saja",
                onClick = onDismiss,
                tone = StageButtonTone.Ghost,
              )

              Spacer(modifier = Modifier.width(8.dp))

              StageActionButton(
                label = "Unduh Pembaruan",
                onClick = {
                  onDismiss()
                  onUpdate?.invoke()
                },
                tone = StageButtonTone.Primary,
                leading = {
                  Icon(
                    painter = painterResource(R.drawable.arrow_downward),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = colors.onAccent,
                  )
                },
              )
            }
          } else {
            StageActionButton(
              label = "Mulai Dengarkan",
              onClick = onDismiss,
              modifier = Modifier.fillMaxWidth(),
              fillWidth = true,
              tone = StageButtonTone.Primary,
            )
          }
        }
      }
    }
  }
}

@Composable
fun UpdateAvailableDialog(
  version: String,
  changelog: List<ChangelogSection>,
  description: String?,
  onDismiss: () -> Unit,
  onUpdate: (() -> Unit)? = null,
) {
  SonanceChangelogDialog(
    type = ChangelogDialogType.UPDATE_AVAILABLE,
    version = version,
    changelog = changelog,
    description = description,
    onDismiss = onDismiss,
    onUpdate = onUpdate,
  )
}

@Composable
fun WhatsNewChangelogDialog(
  version: String,
  changelog: List<ChangelogSection>,
  description: String?,
  onDismiss: () -> Unit,
) {
  SonanceChangelogDialog(
    type = ChangelogDialogType.WHATS_NEW,
    version = version,
    changelog = changelog,
    description = description,
    onDismiss = onDismiss,
  )
}

private fun getSectionIcon(title: String): Int {
  val lower = title.lowercase()
  return when {
    lower.contains("equalizer") || lower.contains("eq") || lower.contains("axion") ->
      R.drawable.equalizer
    lower.contains("playlist") ||
      lower.contains("putar") ||
      lower.contains("antrean") ||
      lower.contains("queue") ||
      lower.contains("playback") -> R.drawable.queue_music
    lower.contains("cocok") ||
      lower.contains("trek") ||
      lower.contains("track") ||
      lower.contains("audio") ||
      lower.contains("filter") -> R.drawable.auto_play
    lower.contains("canvas") -> R.drawable.ic_canvas
    lower.contains("pustaka") ||
      lower.contains("library") ||
      lower.contains("cari") ||
      lower.contains("search") -> R.drawable.search
    lower.contains("notifikasi") || lower.contains("background") || lower.contains("exit") ->
      R.drawable.notification
    lower.contains("pengaturan") || lower.contains("setting") -> R.drawable.sliders
    lower.contains("sistem") ||
      lower.contains("pembaruan") ||
      lower.contains("update") ||
      lower.contains("stabilitas") -> R.drawable.settings
    lower.contains("beranda") || lower.contains("spotify") -> R.drawable.explore_outlined
    else -> R.drawable.new_release
  }
}
