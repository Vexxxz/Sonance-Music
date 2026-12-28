package vex.sonance.app.ui.screens.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import vex.sonance.app.R
import vex.sonance.app.spotify.SpotifyMapper
import vex.sonance.app.spotify.models.SpotifyTrack
import vex.sonance.app.ui.component.ChartRankNumber
import vex.sonance.app.ui.component.StageFilterKeyChip
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.ui.theme.resolveStageCardSurface
import vex.sonance.app.ui.theme.stageCardSurface
import vex.sonance.app.utils.makeTimeString
import vex.sonance.app.viewmodels.HomeChartRegion

@Composable
fun HomeChartsPagerPage(
  listState: LazyListState,
  topPadding: androidx.compose.ui.unit.Dp,
  bottomPadding: androidx.compose.ui.unit.Dp,
  selectedRegion: HomeChartRegion,
  tracks: List<SpotifyTrack>,
  isLoading: Boolean,
  resolvingTrackId: String?,
  currentTrackTitle: String?,
  headerContent: @Composable () -> Unit,
  onSelectRegion: (HomeChartRegion) -> Unit,
  onPlayTrack: (Int) -> Unit,
  onShuffleChart: () -> Unit,
  onOpenFullTrackSearch: (SpotifyTrack) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val haptics = LocalHapticFeedback.current
  val reducedMotion = rememberStageReducedMotion()

  LazyColumn(
    state = listState,
    contentPadding = PaddingValues(top = topPadding, bottom = bottomPadding + 16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    item(key = "charts_page_header", contentType = "home_greeting") {
      headerContent()
    }

    item(key = "charts_region_bar", contentType = "charts_region_controls") {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = SonanceStageTokens.spacing.screenHorizontal)
            .padding(top = 2.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Tangga Lagu Top 50",
              style = SonanceStageTokens.type.stageHeadline,
              color = colors.inkPrimary,
            )
            AnimatedContent(
              targetState = selectedRegion,
              transitionSpec = {
                if (reducedMotion) {
                  EnterTransition.None togetherWith ExitTransition.None
                } else {
                  val forward = targetState.ordinal > initialState.ordinal
                  (slideInHorizontally(SonanceStageTokens.motion.springSnappy(false)) {
                    if (forward) it / 4 else -it / 4
                  } + fadeIn(tween(180))) togetherWith
                    (slideOutHorizontally(tween(140)) { if (forward) -it / 4 else it / 4 } +
                      fadeOut(tween(120)))
                }
              },
              label = "chartRegionSubtitle",
            ) { region ->
              Text(
                text = "Daftar peringkat harian Spotify ${region.label}",
                style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.Normal),
                color = colors.inkSecondary,
              )
            }
          }

          if (tracks.isNotEmpty()) {
            val shuffleSpec = resolveStageCardSurface(colors = colors)
            Box(
              modifier =
                Modifier.stageCardSurface(shuffleSpec, SonanceStageTokens.shapes.control)
                  .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onShuffleChart()
                  },
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
              ) {
                Icon(
                  painter = painterResource(R.drawable.shuffle),
                  contentDescription = "Putar acak tangga lagu",
                  tint = colors.accent,
                  modifier = Modifier.size(14.dp),
                )
                Text(
                  text = "Putar Acak",
                  style = SonanceStageTokens.type.caption,
                  color = colors.inkPrimary,
                )
              }
            }
          }
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          HomeChartRegion.entries.forEach { region ->
            StageFilterKeyChip(
              label = region.label,
              selected = region == selectedRegion,
              onClick = { onSelectRegion(region) },
            )
          }
        }
      }
    }

    if (isLoading && tracks.isEmpty()) {
      item(key = "charts_loading_state", contentType = "charts_loading") {
        Box(
          modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator(
            color = colors.accent,
            strokeWidth = 2.5.dp,
            modifier = Modifier.size(30.dp),
          )
        }
      }
    } else if (tracks.isEmpty()) {
      item(key = "charts_empty_state", contentType = "charts_empty") {
        val emptySpec = resolveStageCardSurface(colors = colors)
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = SonanceStageTokens.spacing.screenHorizontal)
              .padding(vertical = 12.dp)
              .stageCardSurface(emptySpec, SonanceStageTokens.shapes.sleeve),
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = "Daftar peringkat belum termuat",
              style = SonanceStageTokens.type.labelStrong,
              color = colors.inkPrimary,
            )
            Text(
              text = "Tarik layar ke bawah buat memuat ulang Top 50 ${selectedRegion.label}.",
              style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.Normal),
              color = colors.inkSecondary,
            )
          }
        }
      }
    } else {
      itemsIndexed(
        items = tracks,
        key = { idx, track -> "chart_${selectedRegion.name}_${idx}_${track.id}" },
        contentType = { _, _ -> "chart_ranked_row" },
      ) { index, track ->
        val isResolving = resolvingTrackId == track.id
        val isActive =
          !currentTrackTitle.isNullOrBlank() &&
            SpotifyMapper.isSameCoreSongTitle(track.name, currentTrackTitle)
        val coverUrl = SpotifyMapper.getTrackThumbnail(track)
        val artistText = track.artists.joinToString(", ") { it.name }
        val durationText =
          if (track.durationMs > 0) makeTimeString(track.durationMs.toLong()) else ""

        val rowInteraction = remember { MutableInteractionSource() }
        val isRowPressed by rowInteraction.collectIsPressedAsState()
        val rowScale by
          animateFloatAsState(
            targetValue = if (isRowPressed) 0.975f else 1f,
            animationSpec = SonanceStageTokens.motion.springExpressive(reducedMotion),
            label = "chartRowScale",
          )
        val rowSpec =
          resolveStageCardSurface(
            colors = colors,
            isActive = isActive,
          )
        val rowBg by
          animateColorAsState(
            targetValue = rowSpec.containerColor,
            animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
            label = "chartRowBg",
          )
        val rowBorder by
          animateColorAsState(
            targetValue = rowSpec.borderColor,
            animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
            label = "chartRowBorder",
          )

        Box(
          modifier =
            Modifier.fillMaxWidth()
              .animateItem(
                fadeInSpec = if (reducedMotion) null else tween(220),
                placementSpec = SonanceStageTokens.motion.springSnappy(reducedMotion),
                fadeOutSpec = if (reducedMotion) null else tween(140),
              )
              .graphicsLayer {
                scaleX = rowScale
                scaleY = rowScale
              }
              .padding(horizontal = SonanceStageTokens.spacing.screenHorizontal)
              .stageCardSurface(
                spec = rowSpec,
                shape = SonanceStageTokens.shapes.row,
                animatedBg = rowBg,
                animatedBorderColor = rowBorder,
              )
              .clickable(
                interactionSource = rowInteraction,
                indication = null,
              ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onPlayTrack(index)
              },
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
          ) {
            ChartRankNumber(rank = index + 1, isHighlighted = isActive || index < 3)

            Box(
              modifier =
                Modifier.size(46.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .background(colors.tray),
              contentAlignment = Alignment.Center,
            ) {
              AsyncImage(
                model =
                  ImageRequest.Builder(LocalContext.current)
                    .data(coverUrl)
                    .crossfade(!reducedMotion)
                    .build(),
                contentDescription = track.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
              if (isResolving) {
                Box(
                  modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.52f)),
                  contentAlignment = Alignment.Center,
                ) {
                  CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }

            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = track.name,
                style = SonanceStageTokens.type.labelStrong.copy(fontWeight = FontWeight.SemiBold),
                color = if (isActive) colors.accent else colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (artistText.isNotBlank()) {
                Text(
                  text = artistText,
                  style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.Normal),
                  color = colors.inkSecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            if (durationText.isNotBlank()) {
              Text(
                text = durationText,
                style = SonanceStageTokens.type.numericTabular,
                color = colors.inkMuted,
              )
            }

            Icon(
              painter = painterResource(R.drawable.search),
              contentDescription = "Cari lagu",
              tint = colors.inkSecondary,
              modifier =
                Modifier.size(20.dp).clickable {
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onOpenFullTrackSearch(track)
                },
            )
          }
        }
      }
    }
  }
}
