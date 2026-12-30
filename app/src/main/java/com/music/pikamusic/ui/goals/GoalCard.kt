package com.music.pikamusic.ui.goals

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.pikamusic.data.goals.GoalArtist
import com.music.pikamusic.data.goals.GoalCardData
import com.music.pikamusic.data.stats.ArtistFacts
import com.music.pikamusic.ui.theme.NothingDotDisplay
import com.music.pikamusic.ui.theme.NothingMono
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sin
import kotlinx.coroutines.launch

/** Each tier keeps the tricks of the ones under it and adds its own. */
internal enum class CardTier(
    val title: String,
    val background: List<Color>,
    val ink: Color,
    val accent: Color,
) {
    DOT("DOT", listOf(Color(0xFF151515), Color(0xFF050505)), Color.White, Color(0xFFD71921)),
    SIGNAL("SIGNAL", listOf(Color(0xFF2A0A0C), Color(0xFF070203)), Color.White, Color(0xFFFF4B52)),
    CHROME("CHROME", listOf(Color(0xFFF4F6F8), Color(0xFF9AA3AD), Color(0xFFDDE2E7)), Color(0xFF101215), Color(0xFFB3121A)),
    GOLD("GOLD", listOf(Color(0xFFFFE9A8), Color(0xFFC9961F), Color(0xFFF6D873)), Color(0xFF231700), Color(0xFF6B3F00)),
    PRISM("PRISM", listOf(Color(0xFF15103A), Color(0xFF05030F)), Color.White, Color(0xFF7DF9FF)),
    ;

    companion object {
        fun of(level: Int): CardTier = entries[(level - 1).coerceIn(0, entries.lastIndex)]
    }
}

private val Rainbow = listOf(
    Color(0xFFFF3D7F), Color(0xFFFFC53D), Color(0xFF4DFFB4),
    Color(0xFF3DC8FF), Color(0xFFA25BFF), Color(0xFFFF3D7F),
)

private val Still: State<Float> = mutableFloatStateOf(0.35f)

/**
 * The earned card. It turns in when [reveal] changes, tilts under a finger, and
 * its surface moves more the higher the level.
 */
@Composable
internal fun GoalCard(
    card: GoalCardData,
    holder: String,
    avatarUrl: String?,
    animate: Boolean,
    modifier: Modifier = Modifier,
    reveal: Boolean = false,
) {
    val tier = CardTier.of(card.level)
    val shape = RoundedCornerShape(28.dp)
    val scope = rememberCoroutineScope()
    val turn = remember(card.level) { Animatable(if (reveal && animate) 1f else 0f) }
    val tiltX = remember { Animatable(0f) }
    val tiltY = remember { Animatable(0f) }
    LaunchedEffect(card.level) {
        turn.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessVeryLow))
    }
    val phase = if (animate) {
        rememberInfiniteTransition(label = "card")
            .animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "phase")
    } else {
        Still
    }
    val moving by rememberUpdatedState(animate)

    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(0.66f)
            .graphicsLayer {
                rotationY = turn.value * 180f + tiltY.value
                rotationX = tiltX.value
                val scale = 1f - turn.value.coerceIn(0f, 1f) * 0.3f
                scaleX = scale
                scaleY = scale
                cameraDistance = 16f * density
            }
            .pointerInput(Unit) {
                fun settle() {
                    scope.launch { tiltX.animateTo(0f, spring(dampingRatio = 0.5f)) }
                    scope.launch { tiltY.animateTo(0f, spring(dampingRatio = 0.5f)) }
                }
                // Sideways and slantwise drags tilt; the page still scrolls.
                detectHorizontalDragGestures(
                    onDragEnd = { settle() },
                    onDragCancel = { settle() },
                ) { change, amount ->
                    if (!moving) return@detectHorizontalDragGestures
                    change.consume()
                    val rise = change.position.y - change.previousPosition.y
                    scope.launch {
                        tiltY.snapTo((tiltY.value + amount / 12f).coerceIn(-18f, 18f))
                        tiltX.snapTo((tiltX.value - rise / 12f).coerceIn(-14f, 14f))
                    }
                }
            }
            .clip(shape)
            .background(Brush.linearGradient(tier.background))
            .semantics {
                contentDescription = "Level ${card.level} ${tier.title} card. Top artists: " +
                    card.artists.joinToString { it.name }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) { decorate(tier, phase.value) }
        // While it is still face down, only the surface shows.
        if (turn.value < 0.5f) CardFace(card, tier, holder, avatarUrl)
    }
}

/** Everything painted behind the writing. */
private fun DrawScope.decorate(tier: CardTier, phase: Float) {
    val w = size.width
    val h = size.height
    val corner = CornerRadius(28.dp.toPx())

    // Dot matrix, on every card.
    val gap = 14.dp.toPx()
    var y = gap
    while (y < h) {
        var x = gap
        while (x < w) {
            drawCircle(tier.ink.copy(alpha = 0.07f), radius = 1.2.dp.toPx(), center = Offset(x, y))
            x += gap
        }
        y += gap
    }

    if (tier == CardTier.PRISM) {
        val shift = phase * w * 2
        drawRect(
            Brush.linearGradient(
                Rainbow.map { it.copy(alpha = 0.28f) },
                start = Offset(shift - w * 2, 0f),
                end = Offset(shift, h),
                tileMode = androidx.compose.ui.graphics.TileMode.Repeated,
            ),
        )
    }

    // A band of light crossing the card.
    if (tier >= CardTier.SIGNAL) {
        val x = -w + phase * w * 3
        val light = if (tier == CardTier.CHROME || tier == CardTier.GOLD) 0.55f else 0.16f
        drawRect(
            Brush.linearGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = light), Color.Transparent),
                start = Offset(x, 0f),
                end = Offset(x + w * 0.6f, h * 0.35f),
            ),
        )
    }

    // Sparks drifting upwards. Placed by index, so they never jump about.
    if (tier >= CardTier.GOLD) {
        val count = if (tier == CardTier.PRISM) 34 else 20
        repeat(count) { i ->
            val x = ((i * 0.6180339f) % 1f) * w
            val rise = 1f - ((i * 0.3819f + phase) % 1f)
            val twinkle = (sin((phase * 6.2832f * 2) + i) + 1f) / 2f
            drawCircle(
                Color.White.copy(alpha = 0.15f + 0.7f * twinkle),
                radius = (1f + (i % 3)).dp.toPx(),
                center = Offset(x, rise * h),
            )
        }
    }

    // The frame: a plain hairline low down, a light running round it higher up.
    val stroke = if (tier >= CardTier.GOLD) 5.dp.toPx() else 2.dp.toPx()
    val frame = if (tier >= CardTier.GOLD) {
        val colors = if (tier == CardTier.PRISM) Rainbow else listOf(
            Color(0xFF7A5200), Color.White, Color(0xFF7A5200), Color(0xFFFFF2C4), Color(0xFF7A5200),
        )
        val angle = phase * 6.2832f
        val reach = Offset(kotlin.math.cos(angle) * w, kotlin.math.sin(angle) * h)
        Brush.linearGradient(colors, start = center - reach, end = center + reach)
    } else {
        val pulse = if (tier == CardTier.SIGNAL) 0.35f + 0.4f * ((sin(phase * 6.2832f) + 1f) / 2f) else 0.3f
        Brush.linearGradient(listOf(tier.accent.copy(alpha = pulse), tier.ink.copy(alpha = 0.18f)))
    }
    drawRoundRect(frame, cornerRadius = corner, style = Stroke(stroke))
}

@Composable
private fun CardFace(card: GoalCardData, tier: CardTier, holder: String, avatarUrl: String?) {
    val date = remember(card.earnedAt) {
        SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(card.earnedAt))
    }
    Column(Modifier.fillMaxSize().padding(22.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Label("KUROFY · ${tier.title}", tier.ink)
            Label("LV ${card.level}", tier.accent)
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Portrait(avatarUrl, holder, 64, tier)
            Spacer(Modifier.width(14.dp))
            Column {
                Line(holder.ifBlank { "You" }, tier.ink, 22, NothingDotDisplay)
                Label(date, tier.ink.copy(alpha = 0.7f))
            }
        }
        Spacer(Modifier.weight(1f))
        Label("YOUR TOP 3 ARTISTS", tier.ink.copy(alpha = 0.7f))
        Spacer(Modifier.height(8.dp))
        card.artists.forEachIndexed { index, artist -> ArtistRow(index, artist, tier) }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Figure("${card.minutes}", "MINUTES", tier)
            Figure("${card.songs}", "SONGS", tier)
            Figure("★".repeat(card.level.coerceAtMost(5)), "RANK", tier)
        }
    }
}

@Composable
private fun ArtistRow(index: Int, artist: GoalArtist, tier: CardTier) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Line("${index + 1}", tier.accent, 24, NothingDotDisplay, Modifier.width(26.dp))
        Portrait(ArtistFacts.imageFor(artist.name) ?: artist.art, artist.name, 40, tier)
        Spacer(Modifier.width(10.dp))
        Line(artist.name, tier.ink, 16, FontFamily.Default, Modifier.weight(1f))
        Label("${artist.ms / 60_000} MIN", tier.ink.copy(alpha = 0.7f))
    }
}

/** A round picture, with the first letter behind it for when there is none. */
@Composable
internal fun Portrait(url: String?, name: String, size: Int, tier: CardTier) {
    Box(
        Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(tier.ink.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Line(name.trim().take(1).uppercase().ifEmpty { "♪" }, tier.ink, size / 2, NothingDotDisplay)
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun Figure(value: String, name: String, tier: CardTier) {
    Column {
        Line(value, tier.ink, 20, NothingDotDisplay)
        Label(name, tier.ink.copy(alpha = 0.7f))
    }
}

@Composable
private fun Label(text: String, color: Color) = Line(text, color, 11, NothingMono)

@Composable
private fun Line(text: String, color: Color, size: Int, family: FontFamily, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = color,
        fontSize = size.sp,
        fontFamily = family,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}
