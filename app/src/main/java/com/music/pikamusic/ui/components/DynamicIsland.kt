package com.music.pikamusic.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.pikamusic.R
import com.music.pikamusic.data.model.ROW_ART_PX
import com.music.pikamusic.data.model.Song
import com.music.pikamusic.data.model.artworkAt
import com.music.pikamusic.data.settings.AppSettings
import com.music.pikamusic.playback.PlaybackPosition
import com.music.pikamusic.sharedui.resources.Res
import com.music.pikamusic.sharedui.resources.ic_player_pause
import com.music.pikamusic.sharedui.resources.ic_player_play
import com.music.pikamusic.ui.haptics.Haptic
import com.music.pikamusic.ui.haptics.rememberHaptics
import com.music.pikamusic.ui.player.PlayerPlayPauseGlyph
import com.music.pikamusic.ui.player.PlayerSkipGlyph
import com.music.pikamusic.ui.player.rememberPlayerPlayPauseMotion
import com.music.pikamusic.ui.player.rememberPlayerSkipMotion
import com.music.pikamusic.ui.theme.NothingDotDisplay
import com.music.pikamusic.ui.theme.NothingMono
import com.music.pikamusic.ui.theme.NothingTokens
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.vectorResource
import kotlinx.coroutines.delay
import kotlin.math.abs

internal val ISLAND_COMPACT_WIDTH = 168.dp
private val COMPACT_HEIGHT = 36.dp
internal val ISLAND_EXPANDED_WIDTH = 360.dp
internal val ISLAND_EXPANDED_HEIGHT = 186.dp

/** How much room the floating window has to give the island. */
enum class IslandWindow { Compact, Expanded, Hidden }
private val SWIPE_DISTANCE = 48.dp

/**
 * The in-app Dynamic Island: a pill under the status bar while a song is loaded.
 * Tap to expand, tap outside or press back to shrink, swipe sideways to change
 * track, swipe up to shrink and then to hide it until the next song.
 *
 * Placed beside the page rather than inside it, so that its Liquid Glass can
 * sample the page's backdrop without sampling itself.
 *
 * With [floating] it is instead the content of its own window over other apps
 * (see `FloatingIsland`): it starts at the very top, around the camera, keeps
 * its contents clear of [topInset], and asks for window room through [onWindow].
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun DynamicIsland(
    song: Song?,
    isPlaying: Boolean,
    isLoading: Boolean,
    position: PlaybackPosition,
    durationMs: Long,
    hidden: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
    floating: Boolean = false,
    topInset: Dp = 0.dp,
    collapseSignal: Int = 0,
    onWindow: (IslandWindow) -> Unit = {},
) {
    val enabled by AppSettings.dynamicIsland.collectAsStateWithLifecycle()
    val glass by AppSettings.dynamicIslandGlass.collectAsStateWithLifecycle()
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()

    var expanded by rememberSaveable { mutableStateOf(false) }
    var dismissedId by rememberSaveable { mutableStateOf<String?>(null) }
    // Held through the exit, so the island still has something to draw as it leaves.
    val last = remember { arrayOfNulls<Song>(1) }
    if (song != null) last[0] = song

    val visible = enabled && !hidden && song != null && song.videoId != dismissedId
    val open = expanded && visible

    // A window with no activity has no back dispatcher, and asking for one crashes.
    if (!floating) BackHandler(enabled = open) { expanded = false }

    // Sent only on an actual touch outside, not for the value it starts with.
    val seenCollapse = remember { intArrayOf(collapseSignal) }
    LaunchedEffect(collapseSignal) {
        if (collapseSignal != seenCollapse[0]) {
            seenCollapse[0] = collapseSignal
            expanded = false
        }
    }

    if (floating) {
        LaunchedEffect(open, visible) {
            if (open) {
                onWindow(IslandWindow.Expanded)
            } else {
                // After the shrink has played out, or the window would cut it off.
                delay(500)
                onWindow(if (visible) IslandWindow.Compact else IslandWindow.Hidden)
            }
        }
    }

    val compactHeight = if (floating) maxOf(COMPACT_HEIGHT, topInset + 12.dp) else COMPACT_HEIGHT
    val expandedHeight = if (floating) ISLAND_EXPANDED_HEIGHT + topInset else ISLAND_EXPANDED_HEIGHT

    Box(modifier.fillMaxSize()) {
        if (open && !floating) {
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) { detectTapGestures { expanded = false } },
            )
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .then(
                    if (floating) {
                        Modifier.padding(horizontal = 4.dp)
                    } else {
                        Modifier
                            .statusBarsPadding()
                            .padding(start = 12.dp, top = 4.dp, end = 12.dp)
                    },
                ),
            enter = fadeIn() + scaleIn(initialScale = 0.2f),
            exit = fadeOut() + scaleOut(targetScale = 0.2f),
        ) {
            val current = last[0] ?: return@AnimatedVisibility
            val sizeSpec: AnimationSpec<Dp> = if (reduceAnimation) {
                snap()
            } else {
                spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
            }
            val height by animateDpAsState(if (open) expandedHeight else compactHeight, sizeSpec, label = "h")
            val width by animateDpAsState(if (open) ISLAND_EXPANDED_WIDTH else ISLAND_COMPACT_WIDTH, sizeSpec, label = "w")
            val corner by animateDpAsState(if (open) 42.dp else 18.dp, sizeSpec, label = "r")
            val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
            val useGlass = glass && LocalLiquidGlassEnabled.current && isGlassSupported()
            val surface = if (useGlass) {
                // Dark in both themes: everything drawn on the island is white.
                Modifier.liquidGlass(shape, surfaceTint = Color(0xFF121216).copy(alpha = 0.40f))
            } else {
                Modifier.background(Color.Black, shape)
            }

            val haptics = rememberHaptics()
            val next by rememberUpdatedState(onNext)
            val previous by rememberUpdatedState(onPrevious)
            val id by rememberUpdatedState(current.videoId)

            Box(
                modifier = Modifier
                    .widthIn(max = width)
                    .fillMaxWidth()
                    .height(height.coerceAtLeast(compactHeight))
                    .then(surface)
                    .border(0.5.dp, Color.White.copy(alpha = 0.12f), shape)
                    .clip(shape)
                    .pointerInput(Unit) {
                        var total = Offset.Zero
                        detectDragGestures(
                            onDragStart = { total = Offset.Zero },
                            onDrag = { change, amount ->
                                change.consume()
                                total += amount
                            },
                            onDragEnd = {
                                val threshold = SWIPE_DISTANCE.toPx()
                                if (abs(total.x) > threshold && abs(total.x) > abs(total.y)) {
                                    if (total.x < 0) next() else previous()
                                } else if (total.y < -threshold * 0.6f) {
                                    if (expanded) expanded = false else dismissedId = id
                                } else if (total.y > threshold * 0.6f) {
                                    expanded = true
                                }
                            },
                        )
                    }
                    // Always clickable, so a tap on the open island never falls
                    // through to the tap-outside catcher behind it.
                    .clickable(
                        interactionSource = null,
                        indication = null,
                        role = Role.Button,
                    ) {
                        if (!expanded) {
                            haptics.play(Haptic.Select)
                            expanded = true
                        }
                    },
                contentAlignment = Alignment.TopCenter,
            ) {
                AnimatedContent(
                    targetState = open,
                    transitionSpec = {
                        if (reduceAnimation) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            (fadeIn(tween(260, delayMillis = 60)) + scaleIn(tween(320), initialScale = 0.85f)) togetherWith
                                (fadeOut(tween(140)) + scaleOut(tween(180), targetScale = 0.85f)) using
                                SizeTransform(clip = false)
                        }
                    },
                    contentAlignment = Alignment.TopCenter,
                    label = "island",
                ) { showFull ->
                    val blur by transition.animateDp(
                        transitionSpec = { if (reduceAnimation) snap() else tween(300) },
                        label = "blur",
                    ) { if (it == EnterExitState.Visible) 0.dp else 16.dp }
                    // Blur needs Android 12; below that this is a plain fade and scale.
                    val blurred = Modifier.blur(blur, BlurredEdgeTreatment.Unbounded)
                    if (showFull) {
                        ExpandedIsland(
                            song = current,
                            isPlaying = isPlaying,
                            isLoading = isLoading,
                            position = position,
                            durationMs = durationMs,
                            reduceAnimation = reduceAnimation,
                            onPlayPause = onPlayPause,
                            onNext = onNext,
                            onPrevious = onPrevious,
                            onSeekFraction = onSeekFraction,
                            modifier = blurred
                                .fillMaxWidth()
                                .height(expandedHeight)
                                // Below the status bar, where touches arrive.
                                .padding(top = if (floating) topInset else 0.dp),
                        )
                    } else {
                        CompactIsland(
                            song = current,
                            animate = isPlaying && !reduceAnimation,
                            modifier = blurred
                                .wrapContentSize(Alignment.TopCenter, unbounded = true)
                                // Level with the camera, not with the taller pill.
                                .size(ISLAND_COMPACT_WIDTH, if (floating && topInset > 0.dp) topInset else COMPACT_HEIGHT),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactIsland(song: Song, animate: Boolean, modifier: Modifier) {
    Row(
        modifier = modifier.padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = song.artworkAt(ROW_ART_PX),
            contentDescription = song.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape),
        )
        DotEqualizer(animate)
    }
}

/** Five columns of red dots, moving only while the song does. */
@Composable
private fun DotEqualizer(animate: Boolean) {
    val phase = if (animate) {
        val transition = rememberInfiniteTransition(label = "eq")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "eqPhase",
        )
        value
    } else {
        0f
    }
    Canvas(Modifier.size(width = 28.dp, height = 18.dp)) {
        val radius = 1.6.dp.toPx()
        val columnStep = size.width / 5
        val rowStep = size.height / 4
        val offsets = floatArrayOf(0f, 0.6f, 0.3f, 0.8f, 0.1f)
        offsets.forEachIndexed { column, offset ->
            val level = abs(((phase + offset) % 1f) * 2f - 1f)
            val dots = if (animate) 1 + (level * 3f).toInt() else 1
            repeat(dots) { row ->
                drawCircle(
                    color = NothingTokens.Red,
                    radius = radius,
                    center = Offset(columnStep * (column + 0.5f), size.height - rowStep * (row + 0.5f)),
                )
            }
        }
    }
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
private fun ExpandedIsland(
    song: Song,
    isPlaying: Boolean,
    isLoading: Boolean,
    position: PlaybackPosition,
    durationMs: Long,
    reduceAnimation: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier,
) {
    val previousMotion = rememberPlayerSkipMotion(active = true, reduceMotion = reduceAnimation)
    val nextMotion = rememberPlayerSkipMotion(active = true, reduceMotion = reduceAnimation)
    val playPauseMotion = rememberPlayerPlayPauseMotion(
        isPlaying = isPlaying,
        active = !isLoading,
        reduceMotion = reduceAnimation,
    )
    val play = vectorResource(Res.drawable.ic_player_play)
    val pause = vectorResource(Res.drawable.ic_player_pause)

    Column(modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
        AnimatedContent(
            targetState = song,
            contentKey = { it.videoId },
            transitionSpec = {
                if (reduceAnimation) {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                } else {
                    fadeIn(tween(300)) togetherWith fadeOut(tween(160))
                }
            },
            label = "track",
        ) { track ->
            val blur by transition.animateDp(
                transitionSpec = { if (reduceAnimation) snap() else tween(360) },
                label = "trackBlur",
            ) { if (it == EnterExitState.Visible) 0.dp else 10.dp }
            Row(
                modifier = Modifier
                    .blur(blur, BlurredEdgeTreatment.Unbounded)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = track.artworkAt(ROW_ART_PX),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp)),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        color = Color.White,
                        fontFamily = NothingDotDisplay,
                        fontSize = 19.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artist,
                        color = Color.White.copy(alpha = 0.7f),
                        fontFamily = NothingMono,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        IslandSeekBar(position, durationMs, onSeekFraction)
        Spacer(Modifier.weight(1f))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TransportButton(Haptic.SkipPrevious, onClick = {
                previousMotion.onTap()
                onPrevious()
            }) {
                PlayerSkipGlyph(
                    motion = previousMotion,
                    contentDescription = stringResource(R.string.widget_previous),
                    tint = Color.White,
                    previous = true,
                    modifier = Modifier
                        .size(38.dp)
                        .graphicsLayer { scaleY = 0.85f },
                )
            }
            TransportButton(if (isPlaying) Haptic.Pause else Haptic.Resume, onClick = {
                playPauseMotion.onTap()
                onPlayPause()
            }) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(28.dp),
                    )
                } else {
                    PlayerPlayPauseGlyph(
                        motion = playPauseMotion,
                        play = play,
                        pause = pause,
                        playPainter = painterResource(Res.drawable.ic_player_play),
                        pausePainter = painterResource(Res.drawable.ic_player_pause),
                        contentDescription = stringResource(if (isPlaying) R.string.pause else R.string.play),
                        tint = Color.White,
                        modifier = Modifier.size(52.dp),
                    )
                }
            }
            TransportButton(Haptic.SkipNext, onClick = {
                nextMotion.onTap()
                onNext()
            }) {
                PlayerSkipGlyph(
                    motion = nextMotion,
                    contentDescription = stringResource(R.string.widget_next),
                    tint = Color.White,
                    modifier = Modifier
                        .size(38.dp)
                        .graphicsLayer { scaleY = 0.85f },
                )
            }
        }
    }
}

@Composable
private fun TransportButton(haptic: Haptic, onClick: () -> Unit, content: @Composable () -> Unit) {
    val haptics = rememberHaptics()
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button) {
                haptics.play(haptic)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** The slim bar with elapsed and remaining time. The only reader of the playhead here. */
@Composable
private fun IslandSeekBar(position: PlaybackPosition, durationMs: Long, onSeekFraction: (Float) -> Unit) {
    var dragged by remember { mutableStateOf<Float?>(null) }
    val seek by rememberUpdatedState(onSeekFraction)
    val duration = durationMs.coerceAtLeast(0L)
    val fraction = dragged
        ?: if (duration > 0) (position.positionMs.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val elapsed = (fraction * duration).toLong()
    val label = stringResource(R.string.dynamic_island_seek)
    val stroke = with(LocalDensity.current) { 6.dp.toPx() }

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(24.dp)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                setProgress { target ->
                    seek(target.coerceIn(0f, 1f))
                    true
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { seek((it.x / size.width).coerceIn(0f, 1f)) }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragged = (it.x / size.width).coerceIn(0f, 1f) },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragged = (change.position.x / size.width).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        dragged?.let(seek)
                        dragged = null
                    },
                    onDragCancel = { dragged = null },
                )
            },
    ) {
        val y = size.height / 2
        val start = stroke / 2
        val end = size.width - stroke / 2
        drawLine(Color.White.copy(alpha = 0.25f), Offset(start, y), Offset(end, y), stroke, StrokeCap.Round)
        if (fraction > 0f) {
            drawLine(Color.White, Offset(start, y), Offset(start + (end - start) * fraction, y), stroke, StrokeCap.Round)
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TimeText(formatTime(elapsed))
        TimeText("-" + formatTime(duration - elapsed))
    }
}

@Composable
private fun TimeText(text: String) {
    Text(
        text = text,
        color = Color.White.copy(alpha = 0.7f),
        fontFamily = NothingMono,
        style = MaterialTheme.typography.labelSmall,
    )
}

private fun formatTime(ms: Long): String {
    val seconds = (ms / 1000).coerceAtLeast(0L)
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}
