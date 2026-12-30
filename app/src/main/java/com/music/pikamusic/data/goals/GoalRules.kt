package com.music.pikamusic.data.goals

import kotlin.math.pow
import kotlin.math.roundToInt

/** What one level asks for. Every figure counts from the moment the level starts. */
data class GoalTarget(val level: Int, val minutes: Int, val songs: Int, val artists: Int)

/** How hard each level is, and which card it earns. */
object GoalRules {

    /** Three artists from the first level, so every card has a top three to show. */
    fun target(level: Int): GoalTarget {
        val n = level.coerceAtLeast(1)
        return GoalTarget(
            level = n,
            minutes = (15 * n.toDouble().pow(1.6) / 5).roundToInt() * 5,
            songs = 5 + 7 * (n - 1),
            artists = (3 + (n - 1)).coerceAtMost(20),
        )
    }

    fun isMet(target: GoalTarget, ms: Long, songs: Int, artists: Int): Boolean =
        ms >= target.minutes * 60_000L && songs >= target.songs && artists >= target.artists

    /** 0..1 over all three asks, each capped so one cannot stand in for another. */
    fun fraction(target: GoalTarget, ms: Long, songs: Int, artists: Int): Float {
        val minutes = (ms / (target.minutes * 60_000f)).coerceIn(0f, 1f)
        val played = (songs / target.songs.toFloat()).coerceIn(0f, 1f)
        val heard = (artists / target.artists.toFloat()).coerceIn(0f, 1f)
        return (minutes + played + heard) / 3f
    }
}
