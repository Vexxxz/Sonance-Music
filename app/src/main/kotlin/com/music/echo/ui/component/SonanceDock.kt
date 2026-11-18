package echo.music.iad1tya.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.extensions.togglePlayPause
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.ui.screens.Screens
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceShapes
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Sonance Unified Floating Navigation Dock (SonanceDock)
 * Design Authority: DESIGN.md Section 9.1
 *
 * Combines:
 * 1. Sculpted Obsidian dock housing navigation destinations (Home, Search, Library).
 * 2. Integrated Mini Player shelf with active track telemetry, playback controls, and horizontal swipe-to-skip.
 * 3. Reactive Touch Loop feedback on all interactive touch points.
 * 4. 1dp hairline optical boundary (#222236) without heavy blur dependencies.
 */
@Composable
fun SonanceDock(
    navigationItems: List<Screens>,
    currentRoute: String?,
    onItemClick: (Screens, Boolean) -> Unit,
    onPlayerClick: () -> Unit,
    modifier: Modifier = Modifier,
    pureBlack: Boolean = true,
    onSearchLongClick: (() -> Unit)? = null
) {
    val playerConnection = LocalPlayerConnection.current
    val mediaMetadata by playerConnection?.mediaMetadata?.collectAsStateWithLifecycle()
        ?: remember { androidx.compose.runtime.mutableStateOf(null) }
    val isPlaying by playerConnection?.isPlaying?.collectAsStateWithLifecycle()
        ?: remember { androidx.compose.runtime.mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val palette = LocalSonancePalette.current

    val hasActiveTrack = mediaMetadata != null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // TIER 1: DOCKED MINI PLAYER SHELF (Visible when media is loaded)
        AnimatedVisibility(
            visible = hasActiveTrack,
            enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                    expandVertically(spring(stiffness = Spring.StiffnessMediumLow)),
            exit = fadeOut(spring(stiffness = Spring.StiffnessMediumLow)) +
                    shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow))
        ) {
            mediaMetadata?.let { meta ->
                val offsetX = remember { Animatable(0f) }
                var totalDrag by remember { mutableFloatStateOf(0f) }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                        .clip(SonanceShapes.Dock)
                        .background(palette.dock)
                        .border(1.dp, palette.border, SonanceShapes.Dock)
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragStart = { totalDrag = 0f },
                                onDragEnd = {
                                    if (totalDrag > 120f) {
                                        playerConnection?.player?.seekToPreviousMediaItem()
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    } else if (totalDrag < -120f) {
                                        playerConnection?.player?.seekToNextMediaItem()
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    scope.launch {
                                        offsetX.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium))
                                    }
                                },
                                onDragCancel = {
                                    scope.launch { offsetX.animateTo(0f) }
                                }
                            ) { change, dragAmount ->
                                change.consume()
                                totalDrag += dragAmount
                                scope.launch { offsetX.snapTo(offsetX.value + dragAmount * 0.4f) }
                            }
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onPlayerClick
                        )
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Artwork Thumbnail
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(SonanceShapes.Thumbnail)
                                .background(palette.card)
                                .border(1.dp, palette.border, SonanceShapes.Thumbnail)
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(meta.thumbnailUrl)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(42.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        // Title & Artist Column
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = meta.title,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textHigh,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.basicMarquee()
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                // Quality Pill Badge
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(palette.accent.copy(alpha = 0.15f))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = "FLAC",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.accent
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = meta.artists.joinToString { it.name },
                                    fontSize = 12.sp,
                                    color = palette.textMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Play/Pause Action with Reactive Touch Loop
                        IconButton(
                            onClick = {
                                playerConnection?.player?.togglePlayPause()
                                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .reactiveTouchLoop(accentColor = palette.accent)
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = if (isPlaying) R.drawable.pause else R.drawable.play
                                ),
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = palette.textHigh,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        // Next Track Action with Reactive Touch Loop
                        IconButton(
                            onClick = {
                                playerConnection?.player?.seekToNextMediaItem()
                                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .reactiveTouchLoop(accentColor = palette.accent)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.skip_next),
                                contentDescription = "Next Track",
                                tint = palette.textMedium,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        // TIER 2: TOP-LEVEL NAVIGATION CAPSULE
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .clip(SonanceShapes.Dock)
                .background(palette.dock)
                .border(1.dp, palette.border, SonanceShapes.Dock)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                navigationItems.forEach { screen ->
                    val isSelected = isRouteSelected(currentRoute, screen.route, navigationItems)
                    val iconRes = if (isSelected) screen.iconIdActive else screen.iconIdInactive
                    val activeColor = if (isSelected) palette.accent else palette.textLow

                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(SonanceShapes.Pill)
                            .reactiveTouchLoop(accentColor = palette.accent)
                            .clickable {
                                onItemClick(screen, isSelected)
                            }
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = iconRes),
                                contentDescription = stringResource(screen.titleId),
                                tint = activeColor,
                                modifier = Modifier.size(22.dp)
                            )
                            if (isSelected) {
                                Text(
                                    text = stringResource(screen.titleId),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textHigh
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
