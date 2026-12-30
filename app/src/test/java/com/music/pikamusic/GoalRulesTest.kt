package com.music.pikamusic

import com.music.pikamusic.data.goals.GoalRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalRulesTest {

    @Test
    fun `every level is harder than the one before`() {
        (1..30).map(GoalRules::target).zipWithNext { a, b ->
            assertTrue(b.minutes > a.minutes)
            assertTrue(b.songs > a.songs)
            assertTrue(b.artists >= a.artists)
        }
    }

    @Test
    fun `the first level is small and still asks for three artists`() {
        val first = GoalRules.target(1)
        assertEquals(15, first.minutes)
        assertEquals(5, first.songs)
        assertEquals(3, first.artists)
    }

    @Test
    fun `all three asks have to be met`() {
        val first = GoalRules.target(1)
        assertFalse(GoalRules.isMet(first, ms = 60 * 60_000L, songs = 50, artists = 2))
        assertTrue(GoalRules.isMet(first, ms = 15 * 60_000L, songs = 5, artists = 3))
        assertEquals(1f, GoalRules.fraction(first, 60 * 60_000L, 50, 9), 0.001f)
    }
}
