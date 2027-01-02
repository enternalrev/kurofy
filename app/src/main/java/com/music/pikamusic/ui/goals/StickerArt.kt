package com.music.pikamusic.ui.goals

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import com.music.pikamusic.data.goals.Sticker
import kotlin.math.sin

private val Rim = Color(0xFFFFFFFF)
private val Paper = Color(0xFFE8F4FF)
private val Navy = Color(0xFF17324D)
private val Red = Color(0xFFD71921)
private val Green = Color(0xFF1E8A52)
private val Sky = Color(0xFF3FA7E0)
private val Orange = Color(0xFFFF8A1F)
private val Brown = Color(0xFF7A4A2B)
private val Gold = Color(0xFFFFC53D)

/** A round die-cut sticker that rocks gently as [phase] runs from 0 to 1. */
@Composable
internal fun StickerBadge(
    sticker: Sticker,
    phase: State<Float>,
    size: Dp,
    tilt: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.size(size)) {
        val wobble = sin(phase.value * 6.2832f) * 5f
        rotate(tilt + wobble) {
            drawCircle(Color.Black.copy(alpha = 0.22f), this.size.minDimension * 0.49f, center + Offset(0f, this.size.minDimension * 0.03f))
            drawCircle(Rim, this.size.minDimension * 0.49f)
            drawCircle(Paper, this.size.minDimension * 0.43f)
            draw(sticker)
        }
    }
}

/** Every drawing is laid out on a 100 x 100 square. */
private fun DrawScope.draw(sticker: Sticker) {
    val u = size.minDimension / 100f
    fun at(x: Float, y: Float) = Offset(x * u, y * u)
    fun dot(color: Color, x: Float, y: Float, r: Float) = drawCircle(color, r * u, at(x, y))
    fun line(color: Color, x1: Float, y1: Float, x2: Float, y2: Float, width: Float) =
        drawLine(color, at(x1, y1), at(x2, y2), width * u, StrokeCap.Round)
    fun box(color: Color, x: Float, y: Float, w: Float, h: Float, r: Float = 0f) =
        drawRoundRect(color, at(x, y), Size(w * u, h * u), CornerRadius(r * u))
    fun shape(color: Color, vararg points: Pair<Float, Float>) {
        val path = Path()
        points.forEachIndexed { i, (x, y) ->
            if (i == 0) path.moveTo(x * u, y * u) else path.lineTo(x * u, y * u)
        }
        path.close()
        drawPath(path, color)
    }

    when (sticker) {
        Sticker.SNOWMAN -> {
            dot(Navy, 50f, 66f, 22f)
            dot(Rim, 50f, 66f, 19f)
            dot(Navy, 50f, 38f, 16f)
            dot(Rim, 50f, 38f, 13f)
            box(Navy, 39f, 14f, 22f, 14f, 2f)
            box(Navy, 33f, 26f, 34f, 4f, 2f)
            dot(Navy, 45f, 36f, 2.2f)
            dot(Navy, 55f, 36f, 2.2f)
            shape(Orange, 50f to 39f, 64f to 43f, 50f to 45f)
            box(Red, 36f, 49f, 28f, 7f, 3f)
            dot(Navy, 50f, 64f, 2.5f)
            dot(Navy, 50f, 74f, 2.5f)
        }
        Sticker.SNOWFLAKE -> repeat(6) { i ->
            rotate(i * 60f) {
                line(Sky, 50f, 50f, 50f, 20f, 5f)
                line(Sky, 50f, 31f, 42f, 23f, 4f)
                line(Sky, 50f, 31f, 58f, 23f, 4f)
            }
        }
        Sticker.PINE -> {
            box(Brown, 45f, 70f, 10f, 14f, 2f)
            shape(Green, 50f to 34f, 78f to 74f, 22f to 74f)
            shape(Green, 50f to 24f, 72f to 56f, 28f to 56f)
            shape(Green, 50f to 16f, 66f to 40f, 34f to 40f)
            dot(Gold, 50f, 17f, 5f)
            dot(Red, 43f, 48f, 3.5f)
            dot(Gold, 59f, 60f, 3.5f)
            dot(Red, 36f, 68f, 3.5f)
        }
        Sticker.MITTEN -> {
            box(Red, 34f, 22f, 32f, 48f, 16f)
            rotate(35f, at(30f, 52f)) { box(Red, 22f, 40f, 15f, 28f, 8f) }
            box(Navy, 32f, 66f, 36f, 14f, 4f)
            line(Rim, 50f, 35f, 50f, 53f, 3f)
            line(Rim, 42f, 40f, 58f, 49f, 3f)
            line(Rim, 58f, 40f, 42f, 49f, 3f)
        }
        Sticker.COCOA -> {
            drawCircle(Red, 12f * u, at(68f, 60f), style = Stroke(6f * u))
            box(Red, 28f, 45f, 40f, 34f, 8f)
            box(Brown, 31f, 45f, 34f, 6f, 3f)
            box(Rim, 39f, 40f, 11f, 10f, 3f)
            box(Rim, 51f, 43f, 9f, 8f, 3f)
            line(Navy, 40f, 32f, 44f, 22f, 3.5f)
            line(Navy, 54f, 34f, 58f, 22f, 3.5f)
        }
        Sticker.CANDY_CANE -> rotate(20f) {
            line(Red, 58f, 80f, 58f, 38f, 11f)
            drawArc(Red, 180f, 180f, false, at(32f, 25f), Size(26f * u, 26f * u), style = Stroke(11f * u, cap = StrokeCap.Round))
            for (y in listOf(46f, 60f, 74f)) line(Rim, 54f, y + 3f, 62f, y - 3f, 4f)
            line(Rim, 38f, 27f, 44f, 31f, 4f)
        }
        Sticker.BEANIE -> {
            drawArc(Sky, 180f, 180f, true, at(24f, 30f), Size(52f * u, 66f * u))
            box(Navy, 20f, 60f, 60f, 16f, 6f)
            for (x in listOf(32f, 44f, 56f, 68f)) line(Rim, x, 64f, x, 72f, 3f)
            dot(Navy, 50f, 26f, 10f)
            dot(Rim, 50f, 26f, 7f)
        }
        Sticker.GIFT -> {
            box(Green, 26f, 47f, 48f, 35f, 3f)
            box(Green, 22f, 37f, 56f, 13f, 3f)
            box(Gold, 45f, 37f, 10f, 45f)
            drawCircle(Gold, 8f * u, at(41f, 29f), style = Stroke(5f * u))
            drawCircle(Gold, 8f * u, at(59f, 29f), style = Stroke(5f * u))
        }
    }
}
