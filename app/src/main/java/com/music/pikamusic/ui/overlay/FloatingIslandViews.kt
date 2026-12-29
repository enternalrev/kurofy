package com.music.pikamusic.ui.overlay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.music.pikamusic.data.model.Song
import com.music.pikamusic.playback.PlaybackPosition
import com.music.pikamusic.ui.components.CompactIsland
import com.music.pikamusic.ui.components.ExpandedIsland
import com.music.pikamusic.ui.components.ISLAND_COMPACT_HEIGHT
import com.music.pikamusic.ui.components.ISLAND_COMPACT_WIDTH
import com.music.pikamusic.ui.theme.NothingMono
import kotlin.math.abs

internal val ALERT_WIDTH = 248.dp

private fun Modifier.pill(corner: Dp): Modifier {
    val shape = RoundedCornerShape(corner)
    return background(Color.Black, shape)
        .border(0.5.dp, Color.White.copy(alpha = 0.10f), shape)
        .clip(shape)
}

/** Tap to open; swipe sideways to change track, down to open, up to hide. */
private fun Modifier.islandGestures(
    onTap: () -> Unit,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
): Modifier = clickable(interactionSource = null, indication = null, onClick = onTap)
    .pointerInput(Unit) {
        var total = Offset.Zero
        detectDragGestures(
            onDragStart = { total = Offset.Zero },
            onDrag = { change, amount ->
                change.consume()
                total += amount
            },
            onDragEnd = {
                val threshold = 28.dp.toPx()
                if (abs(total.x) > threshold && abs(total.x) > abs(total.y)) {
                    if (total.x < 0) onLeft() else onRight()
                } else if (total.y < -threshold) {
                    onUp()
                } else if (total.y > threshold) {
                    onDown()
                }
            },
        )
    }

/**
 * The small pill's window. The pill sits level with the camera, inside the
 * status bar where the system takes the touches, so the whole window, which
 * reaches a little below it, is what listens.
 */
@Composable
internal fun FloatingCompact(
    song: Song,
    animate: Boolean,
    top: Dp,
    onOpen: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onHide: () -> Unit,
) {
    val open by rememberUpdatedState(onOpen)
    val next by rememberUpdatedState(onNext)
    val previous by rememberUpdatedState(onPrevious)
    val hide by rememberUpdatedState(onHide)
    Box(
        Modifier
            .fillMaxSize()
            .islandGestures({ open() }, { next() }, { previous() }, { hide() }, { open() }),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            Modifier
                .padding(top = top)
                .size(ISLAND_COMPACT_WIDTH, ISLAND_COMPACT_HEIGHT)
                .pill(17.dp),
        ) {
            CompactIsland(song = song, animate = animate, modifier = Modifier.fillMaxSize())
        }
    }
}

/**
 * The open island's window, at full size from the start: only the drawing
 * grows out of the pill and back, so nothing jumps.
 */
@Composable
internal fun FloatingExpanded(
    open: Boolean,
    song: Song,
    isPlaying: Boolean,
    isLoading: Boolean,
    position: PlaybackPosition,
    durationMs: Long,
    reduceAnimation: Boolean,
    top: Dp,
    cameraRoom: Dp,
    width: Dp,
    height: Dp,
    onShown: () -> Unit,
    onClose: () -> Unit,
    onClosed: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekFraction: (Float) -> Unit,
) {
    val progress = remember { Animatable(0f) }
    val shown by rememberUpdatedState(onShown)
    val closed by rememberUpdatedState(onClosed)
    val close by rememberUpdatedState(onClose)
    val next by rememberUpdatedState(onNext)
    val previous by rememberUpdatedState(onPrevious)
    LaunchedEffect(open) {
        if (open) {
            // Drawn once as the pill before the pill's own window goes.
            withFrameNanos {}
            withFrameNanos {}
            shown()
        }
        val target = if (open) 1f else 0f
        if (reduceAnimation) {
            progress.snapTo(target)
        } else {
            progress.animateTo(
                target,
                spring(
                    dampingRatio = if (open) 0.78f else 1f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
        if (!open) closed()
    }
    val p = progress.value.coerceAtLeast(0f)
    val content = ((p - 0.4f) / 0.6f).coerceIn(0f, 1f)

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier
                .offset(y = top)
                .size(lerp(ISLAND_COMPACT_WIDTH, width, p), lerp(ISLAND_COMPACT_HEIGHT, height, p))
                .pill(lerp(17.dp, 40.dp, p.coerceAtMost(1f)))
                .islandGestures(
                    onTap = {},
                    onLeft = { next() },
                    onRight = { previous() },
                    onUp = { close() },
                    onDown = {},
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (content > 0f) {
                ExpandedIsland(
                    song = song,
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    position = position,
                    durationMs = durationMs,
                    reduceAnimation = reduceAnimation,
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onSeekFraction = onSeekFraction,
                    modifier = Modifier
                        .wrapContentSize(Alignment.TopCenter, unbounded = true)
                        .requiredSize(width, height)
                        .alpha(content)
                        .blur((14f * (1f - content)).dp, BlurredEdgeTreatment.Unbounded)
                        .padding(top = cameraRoom),
                )
            }
        }
    }
}

/** A notice: the pill widens around the camera, holds, and narrows again. */
@Composable
internal fun FloatingAlert(alert: IslandAlert, open: Boolean, top: Dp, reduceAnimation: Boolean) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(open) {
        val target = if (open) 1f else 0f
        if (reduceAnimation) {
            progress.snapTo(target)
        } else {
            progress.animateTo(
                target,
                spring(dampingRatio = if (open) 0.75f else 1f, stiffness = Spring.StiffnessMediumLow),
            )
        }
    }
    val p = progress.value.coerceAtLeast(0f)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier
                .padding(top = top)
                .width(lerp(ISLAND_COMPACT_WIDTH, ALERT_WIDTH, p))
                .height(ISLAND_COMPACT_HEIGHT)
                .pill(17.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(ISLAND_COMPACT_HEIGHT)
                    .alpha(p.coerceAtMost(1f))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Equal halves, so neither side reaches under the camera.
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Icon(alert.icon, contentDescription = null, tint = alert.color, modifier = Modifier.size(18.dp))
                    if (alert.label.isNotEmpty()) {
                        Spacer(Modifier.width(5.dp))
                        AlertText(alert.label, Color.White)
                    }
                }
                Spacer(Modifier.width(34.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    AlertText(alert.value, alert.color)
                }
            }
        }
    }
}

@Composable
private fun AlertText(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontFamily = NothingMono,
        fontSize = 11.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
