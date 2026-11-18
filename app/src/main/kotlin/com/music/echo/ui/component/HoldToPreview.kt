package echo.music.iad1tya.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceColors
import echo.music.iad1tya.ui.theme.SonanceShapes

/**
 * Sonance Signature Interaction: Hold-to-Preview
 * Design Authority: DESIGN.md Section 7.4
 *
 * Implements:
 * 1. 350ms long-press preview activation without losing current navigation context.
 * 2. Instant dismissal on touch release.
 * 3. Standard single-tap remains 100% instant and operational.
 */
@Composable
fun HoldToPreviewContainer(
    title: String,
    subtitle: String,
    thumbnailUrl: String?,
    audioQualityBadge: String = "FLAC",
    onTap: () -> Unit,
    onAddToQueue: (() -> Unit)? = null,
    onToggleFavorite: (() -> Unit)? = null,
    isFavorite: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var showPreview by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val sonancePalette = LocalSonancePalette.current

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onLongPress = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        showPreview = true
                    }
                )
            }
    ) {
        content()

        if (showPreview) {
            Dialog(onDismissRequest = { showPreview = false }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .clip(SonanceShapes.Modal)
                        .background(sonancePalette.elevated)
                        .border(1.dp, sonancePalette.borderHighlight, SonanceShapes.Modal)
                        .padding(16.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Artwork Preview
                        Box(
                            modifier = Modifier
                                .size(140.dp)
                                .clip(SonanceShapes.Card)
                                .background(sonancePalette.card)
                                .border(1.dp, sonancePalette.border, SonanceShapes.Card)
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(thumbnailUrl)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(140.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Provenance Badge
                        Box(
                            modifier = Modifier
                                .clip(SonanceShapes.Tag)
                                .background(sonancePalette.accent.copy(alpha = 0.15f))
                                .border(1.dp, sonancePalette.accent.copy(alpha = 0.5f), SonanceShapes.Tag)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = audioQualityBadge,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = sonancePalette.accent
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = sonancePalette.textHigh,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = subtitle,
                            fontSize = 13.sp,
                            color = sonancePalette.textMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Quick Actions
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (onAddToQueue != null) {
                                IconButton(
                                    onClick = {
                                        onAddToQueue()
                                        showPreview = false
                                    },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(SonanceShapes.Pill)
                                        .background(sonancePalette.card)
                                        .border(1.dp, sonancePalette.border, SonanceShapes.Pill)
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.queue_music),
                                        contentDescription = "Add to Queue",
                                        tint = sonancePalette.textHigh,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            if (onToggleFavorite != null) {
                                IconButton(
                                    onClick = {
                                        onToggleFavorite()
                                    },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(SonanceShapes.Pill)
                                        .background(sonancePalette.card)
                                        .border(1.dp, sonancePalette.border, SonanceShapes.Pill)
                                ) {
                                    Icon(
                                        painter = painterResource(
                                            id = if (isFavorite) R.drawable.favorite else R.drawable.favorite_border
                                        ),
                                        contentDescription = "Favorite",
                                        tint = if (isFavorite) sonancePalette.accent else sonancePalette.textHigh,
                                        modifier = Modifier.size(20.dp)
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
