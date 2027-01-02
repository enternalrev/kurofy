package com.music.pikamusic.ui.goals

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.music.pikamusic.data.goals.CardMotion
import kotlin.math.cos
import kotlin.math.sin

private const val TAU = 6.2831855f

/** A fixed pseudo-random 0..1 for item [i], so nothing jumps between frames. */
private fun spread(i: Int, salt: Float = 0.6180339f): Float = (i * salt + 0.1f) % 1f

/**
 * The moving layer of a card. [phase] runs 0..1 and wraps, so everything here
 * moves a whole number of cycles in that time. Alphas stay low: names and
 * figures are written on top.
 */
internal fun DrawScope.motion(kind: CardMotion, accent: Color, ink: Color, phase: Float) {
    val w = size.width
    val h = size.height
    val d = density
    when (kind) {
        CardMotion.CLASSIC -> Unit

        CardMotion.SNOWFALL -> repeat(42) { i ->
            val fall = (spread(i, 0.3819f) + phase) % 1f
            val sway = sin(phase * TAU + i) * 8f * d
            drawCircle(
                ink.copy(alpha = 0.18f + (i % 3) * 0.1f),
                radius = (1.2f + i % 4) * d,
                center = Offset(spread(i) * w + sway, fall * h),
            )
        }

        CardMotion.AURORA -> repeat(3) { band ->
            val path = Path()
            val base = h * (0.18f + band * 0.16f)
            path.moveTo(0f, base)
            for (step in 0..24) {
                val t = step / 24f
                path.lineTo(t * w, base + sin(t * TAU + phase * TAU + band * 2f) * h * 0.06f)
            }
            drawPath(
                path,
                (if (band == 1) ink else accent).copy(alpha = 0.14f),
                style = Stroke(h * 0.09f, cap = StrokeCap.Round),
            )
        }

        CardMotion.ORBIT -> {
            val middle = Offset(w * 0.5f, h * 0.45f)
            repeat(4) { ring ->
                val r = w * (0.2f + ring * 0.13f)
                drawCircle(ink.copy(alpha = 0.1f), r, middle, style = Stroke(d))
                val angle = phase * TAU * (if (ring % 2 == 0) 1 else -1) + ring * 1.7f
                drawCircle(
                    accent.copy(alpha = 0.6f),
                    radius = (3f + ring) * d,
                    center = middle + Offset(cos(angle) * r, sin(angle) * r),
                )
            }
        }

        CardMotion.PULSE -> repeat(4) { i ->
            val grow = (phase + i / 4f) % 1f
            drawCircle(
                accent.copy(alpha = (1f - grow) * 0.4f),
                radius = grow * h * 0.75f,
                center = Offset(w * 0.5f, h * 0.45f),
                style = Stroke((2f + (1f - grow) * 4f) * d),
            )
        }

        CardMotion.RAIN -> repeat(36) { i ->
            val fall = (spread(i, 0.3819f) + phase * (2 + i % 2)) % 1f
            val x = spread(i) * w
            val y = fall * h * 1.2f - h * 0.1f
            drawLine(
                accent.copy(alpha = 0.12f + (i % 3) * 0.08f),
                Offset(x, y),
                Offset(x - 3f * d, y + (12f + i % 5 * 5f) * d),
                strokeWidth = 1.5f * d,
                cap = StrokeCap.Round,
            )
        }

        CardMotion.BUBBLES -> repeat(22) { i ->
            val rise = 1f - (spread(i, 0.3819f) + phase) % 1f
            val x = spread(i) * w + sin(phase * TAU + i) * 6f * d
            drawCircle(
                accent.copy(alpha = 0.3f),
                radius = (3f + i % 6 * 2f) * d,
                center = Offset(x, rise * h * 1.2f - h * 0.1f),
                style = Stroke(1.5f * d),
            )
        }

        CardMotion.EQUALIZER -> {
            val bars = 18
            val slot = w / bars
            repeat(bars) { i ->
                val level = (sin(phase * TAU * (1 + i % 3) + i * 0.9f) + 1f) / 2f
                val tall = h * (0.05f + level * 0.22f)
                drawRoundRect(
                    accent.copy(alpha = 0.24f),
                    topLeft = Offset(i * slot + slot * 0.2f, h - tall),
                    size = Size(slot * 0.6f, tall),
                    cornerRadius = CornerRadius(3f * d),
                )
            }
        }

        CardMotion.RAYS -> {
            val middle = Offset(w * 0.5f, h * 0.18f)
            val far = h * 1.2f
            // Turns by exactly one ray spacing per loop, so the wrap is unseen.
            repeat(12) { i ->
                val angle = (i + phase) * TAU / 12f
                val path = Path().apply {
                    moveTo(middle.x, middle.y)
                    lineTo(middle.x + cos(angle) * far, middle.y + sin(angle) * far)
                    lineTo(middle.x + cos(angle + 0.18f) * far, middle.y + sin(angle + 0.18f) * far)
                    close()
                }
                drawPath(path, accent.copy(alpha = 0.09f))
            }
        }

        CardMotion.WAVES -> repeat(4) { layer ->
            val path = Path()
            val base = h * (0.68f + layer * 0.08f)
            path.moveTo(0f, h)
            for (step in 0..32) {
                val t = step / 32f
                val turn = phase * TAU * (if (layer % 2 == 0) 1 else -1)
                path.lineTo(t * w, base + sin(t * TAU * 1.5f + turn + layer) * h * 0.025f)
            }
            path.lineTo(w, h)
            path.close()
            drawPath(path, accent.copy(alpha = 0.09f))
        }

        CardMotion.TWINKLE -> {
            repeat(40) { i ->
                val glow = (sin(phase * TAU * (1 + i % 3) + i) + 1f) / 2f
                drawCircle(
                    ink.copy(alpha = 0.1f + glow * 0.5f),
                    radius = (0.8f + i % 3) * d,
                    center = Offset(spread(i) * w, spread(i, 0.7548f) * h),
                )
            }
            // A shooting star, once a loop.
            val head = Offset(w * (1.4f - phase * 2f), h * (-0.1f + phase * 0.8f))
            drawLine(
                Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.8f), Color.Transparent),
                    start = head,
                    end = head + Offset(w * 0.25f, -h * 0.1f),
                ),
                head,
                head + Offset(w * 0.25f, -h * 0.1f),
                strokeWidth = 3f * d,
                cap = StrokeCap.Round,
            )
        }
    }
}
