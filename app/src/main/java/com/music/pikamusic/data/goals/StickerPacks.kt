package com.music.pikamusic.data.goals

enum class Sticker {
    SNOWMAN, SNOWFLAKE, PINE, MITTEN, COCOA, CANDY_CANE, BEANIE, GIFT,
}

/** One season's stickers. [id] is saved with each card, so never rename one. */
data class StickerPack(val id: String, val title: String, val stickers: List<Sticker>)

/**
 * To ship a new season: add its drawings to [Sticker] and StickerArt, add a
 * pack here and point [current] at it. Cards already earned keep their own.
 */
object StickerPacks {

    val winter = StickerPack("winter", "Winter", Sticker.entries.toList())

    private val all = listOf(winter)

    /** The pack a card earned today gets. */
    val current: StickerPack = winter

    fun byId(id: String): StickerPack = all.firstOrNull { it.id == id } ?: winter

    /** [count] different stickers, always the same ones for the same level. */
    fun pick(pack: StickerPack, level: Int, count: Int = 3): List<Sticker> {
        val size = pack.stickers.size
        val start = Math.floorMod((level - 1) * count, size)
        return List(count.coerceAtMost(size)) { pack.stickers[(start + it) % size] }
    }
}
