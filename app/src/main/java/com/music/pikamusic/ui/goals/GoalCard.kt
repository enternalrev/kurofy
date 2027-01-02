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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import com.music.pikamusic.data.goals.CardCatalog
import com.music.pikamusic.data.goals.CardDesign
import com.music.pikamusic.data.goals.CardMotion
import com.music.pikamusic.data.goals.GoalArtist
import com.music.pikamusic.data.goals.GoalCardData
import com.music.pikamusic.data.goals.Sticker
import com.music.pikamusic.data.goals.StickerPacks
import com.music.pikamusic.data.stats.ArtistFacts
import com.music.pikamusic.ui.theme.NothingDotDisplay
import com.music.pikamusic.ui.theme.NothingMono
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sin
import kotlinx.coroutines.launch

/** A [CardDesign] in Compose's colours. */
internal class CardLook(val design: CardDesign) {
    val title = design.title
    val background = design.background.map { Color(it) }
    val ink = Color(design.ink)
    val accent = Color(design.accent)
}

private val Rainbow = listOf(
    Color(0xFFFF3D7F), Color(0xFFFFC53D), Color(0xFF4DFFB4),
    Color(0xFF3DC8FF), Color(0xFFA25BFF), Color(0xFFFF3D7F),
)

private const val SIGNAL = 1
private const val CHROME = 2
private const val GOLD = 3
private const val PRISM = 4

private val Still: State<Float> = mutableFloatStateOf(0.35f)

/**
 * A card not yet earned, or a thumbnail: its surface, name and one sticker.
 * Only moves when [animate] is set.
 */
@Composable
internal fun CardPreview(level: Int, animate: Boolean, modifier: Modifier = Modifier) {
    val index = CardCatalog.indexOf(level)
    val look = remember(index) { CardLook(CardCatalog.all[index]) }
    val sticker = remember(level) { StickerPacks.pick(StickerPacks.current, level).first() }
    val phase = cardPhase(animate)
    Box(
        modifier
            .aspectRatio(0.66f)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(look.background)),
    ) {
        Canvas(Modifier.fillMaxSize()) { decorate(index, look, phase.value) }
        Column(
            Modifier.fillMaxSize().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Label("LV $level", look.ink)
            StickerBadge(sticker, phase, 40.dp, tilt = -8f)
            Label(look.title, look.ink)
        }
    }
}

@Composable
private fun cardPhase(animate: Boolean): State<Float> = if (animate) {
    rememberInfiniteTransition(label = "card")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "phase")
} else {
    Still
}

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
    val index = CardCatalog.indexOf(card.level)
    val tier = remember(index) { CardLook(CardCatalog.all[index]) }
    val stickers = remember(card.level, card.pack) {
        StickerPacks.pick(StickerPacks.byId(card.pack), card.level)
    }
    val shape = RoundedCornerShape(28.dp)
    val scope = rememberCoroutineScope()
    val turn = remember(card.level) { Animatable(if (reveal && animate) 1f else 0f) }
    val tiltX = remember { Animatable(0f) }
    val tiltY = remember { Animatable(0f) }
    LaunchedEffect(card.level) {
        turn.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessVeryLow))
    }
    val phase = cardPhase(animate)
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
        Canvas(Modifier.fillMaxSize()) { decorate(index, tier, phase.value) }
        // While it is still face down, only the surface shows.
        if (turn.value < 0.5f) CardFace(card, tier, holder, avatarUrl, stickers, phase)
    }
}

/** Everything painted behind the writing. */
private fun DrawScope.decorate(index: Int, tier: CardLook, phase: Float) {
    // The first five are the original tiers, each adding to the one before.
    val classic = tier.design.motion == CardMotion.CLASSIC
    val chrome = classic && (index == CHROME || index == GOLD)
    val rich = !classic || index >= GOLD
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

    if (classic && index == PRISM) {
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

    motion(tier.design.motion, tier.accent, tier.ink, phase)

    // A band of light crossing the card.
    if (!classic || index >= SIGNAL) {
        val x = -w + phase * w * 3
        val light = if (chrome) 0.55f else 0.16f
        drawRect(
            Brush.linearGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = light), Color.Transparent),
                start = Offset(x, 0f),
                end = Offset(x + w * 0.6f, h * 0.35f),
            ),
        )
    }

    // Sparks drifting upwards. Placed by index, so they never jump about.
    if (classic && index >= GOLD) {
        val count = if (index == PRISM) 34 else 20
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
    val stroke = if (rich) 5.dp.toPx() else 2.dp.toPx()
    val frame = if (rich) {
        val colors = when {
            !classic -> listOf(tier.accent, tier.ink.copy(alpha = 0.2f), tier.accent, tier.background.last(), tier.accent)
            index == PRISM -> Rainbow
            else -> listOf(Color(0xFF7A5200), Color.White, Color(0xFF7A5200), Color(0xFFFFF2C4), Color(0xFF7A5200))
        }
        val angle = phase * 6.2832f
        val reach = Offset(kotlin.math.cos(angle) * w, kotlin.math.sin(angle) * h)
        Brush.linearGradient(colors, start = center - reach, end = center + reach)
    } else {
        val pulse = if (index == SIGNAL) 0.35f + 0.4f * ((sin(phase * 6.2832f) + 1f) / 2f) else 0.3f
        Brush.linearGradient(listOf(tier.accent.copy(alpha = pulse), tier.ink.copy(alpha = 0.18f)))
    }
    drawRoundRect(frame, cornerRadius = corner, style = Stroke(stroke))
}

@Composable
private fun CardFace(
    card: GoalCardData,
    tier: CardLook,
    holder: String,
    avatarUrl: String?,
    stickers: List<Sticker>,
    phase: State<Float>,
) {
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
        // The stickers live in the card's spare room, so they never cover writing.
        StickerRow(stickers.take(1), phase, Arrangement.End, Modifier.weight(1f))
        Label("YOUR TOP 3 ARTISTS", tier.ink.copy(alpha = 0.7f))
        Spacer(Modifier.height(8.dp))
        card.artists.forEachIndexed { index, artist -> ArtistRow(index, artist, tier) }
        StickerRow(stickers.drop(1), phase, Arrangement.SpaceBetween, Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Figure("${card.minutes}", "MINUTES", tier)
            Figure("${card.songs}", "SONGS", tier)
            Figure("★".repeat(card.level.coerceAtMost(5)), "RANK", tier)
        }
    }
}

@Composable
private fun StickerRow(
    stickers: List<Sticker>,
    phase: State<Float>,
    arrangement: Arrangement.Horizontal,
    modifier: Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val size = minOf(maxHeight, 48.dp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = arrangement) {
            stickers.forEachIndexed { i, sticker ->
                StickerBadge(sticker, phase, size, tilt = if (i % 2 == 0) 10f else -12f)
            }
        }
    }
}

@Composable
private fun ArtistRow(index: Int, artist: GoalArtist, tier: CardLook) {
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
internal fun Portrait(url: String?, name: String, size: Int, tier: CardLook) {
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
private fun Figure(value: String, name: String, tier: CardLook) {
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
