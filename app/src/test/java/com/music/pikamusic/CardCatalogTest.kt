package com.music.pikamusic

import com.music.pikamusic.data.goals.CardCatalog
import com.music.pikamusic.data.goals.Sticker
import com.music.pikamusic.data.goals.StickerPacks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class CardCatalogTest {

    @Test
    fun thereAreFortyNewCardsWithTheirOwnNames() {
        assertEquals(45, CardCatalog.all.size)
        assertEquals(45, CardCatalog.all.map { it.title }.toSet().size)
    }

    @Test
    fun levelsPastTheEndKeepTheLastCard() {
        assertEquals("DOT", CardCatalog.of(1).title)
        assertEquals("PRISM", CardCatalog.of(5).title)
        assertEquals("FLURRY", CardCatalog.of(6).title)
        assertEquals("LEGEND", CardCatalog.of(45).title)
        assertEquals("LEGEND", CardCatalog.of(900).title)
    }

    @Test
    fun writingIsReadableOnEveryCard() {
        CardCatalog.all.forEach { design ->
            design.background.forEach { stop ->
                assertTrue(design.title, contrast(design.ink, stop) >= 4.5)
            }
            assertTrue("${design.title} accent", contrast(design.accent, design.background.first()) >= 3.0)
        }
    }

    @Test
    fun eachCardGetsThreeDifferentStickersFromItsPack() {
        for (level in 1..45) {
            val picked = StickerPacks.pick(StickerPacks.winter, level)
            assertEquals(3, picked.toSet().size)
        }
        val used = (1..45).flatMap { StickerPacks.pick(StickerPacks.winter, it) }.toSet()
        assertEquals(Sticker.entries.toSet(), used)
    }

    @Test
    fun anUnknownPackFallsBackToWinter() {
        assertEquals(StickerPacks.winter, StickerPacks.byId("not-a-season"))
    }

    private fun luminance(argb: Long): Double {
        fun channel(shift: Int): Double {
            val c = ((argb shr shift) and 0xFF) / 255.0
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    private fun contrast(a: Long, b: Long): Double {
        val (high, low) = listOf(luminance(a), luminance(b)).sortedDescending()
        return (high + 0.05) / (low + 0.05)
    }
}
