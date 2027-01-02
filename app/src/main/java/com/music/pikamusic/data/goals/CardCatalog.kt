package com.music.pikamusic.data.goals

/** What moves across a card's surface. */
enum class CardMotion {
    /** The original five tiers, which paint themselves. */
    CLASSIC,
    SNOWFALL, AURORA, ORBIT, PULSE, RAIN, BUBBLES, EQUALIZER, RAYS, WAVES, TWINKLE,
}

/**
 * How one card looks. Colours are ARGB, kept free of Compose so the catalogue
 * can be unit tested.
 */
data class CardDesign(
    val title: String,
    val background: List<Long>,
    val ink: Long,
    val accent: Long,
    val motion: CardMotion,
)

/** Every card there is to earn: one per level, the last repeating past the end. */
object CardCatalog {

    private const val WHITE = 0xFFFFFFFF

    private fun dark(title: String, from: Long, to: Long, accent: Long, motion: CardMotion) =
        CardDesign(title, listOf(from, to), WHITE, accent, motion)

    private fun light(title: String, from: Long, to: Long, ink: Long, accent: Long, motion: CardMotion) =
        CardDesign(title, listOf(from, to), ink, accent, motion)

    private val classics = listOf(
        dark("DOT", 0xFF151515, 0xFF050505, 0xFFD71921, CardMotion.CLASSIC),
        dark("SIGNAL", 0xFF2A0A0C, 0xFF070203, 0xFFFF4B52, CardMotion.CLASSIC),
        CardDesign("CHROME", listOf(0xFFF4F6F8, 0xFF9AA3AD, 0xFFDDE2E7), 0xFF101215, 0xFF5C0A0F, CardMotion.CLASSIC),
        CardDesign("GOLD", listOf(0xFFFFE9A8, 0xFFC9961F, 0xFFF6D873), 0xFF231700, 0xFF3D2400, CardMotion.CLASSIC),
        dark("PRISM", 0xFF15103A, 0xFF05030F, 0xFF7DF9FF, CardMotion.CLASSIC),
    )

    private val extras = listOf(
        // Levels 6-15
        dark("FLURRY", 0xFF0E2238, 0xFF040A14, 0xFF9AD8FF, CardMotion.SNOWFALL),
        dark("POLARIS", 0xFF062A2B, 0xFF020B12, 0xFF6CFFC4, CardMotion.AURORA),
        dark("SATELLITE", 0xFF191922, 0xFF06060A, 0xFFFFB347, CardMotion.ORBIT),
        dark("SONAR", 0xFF04261C, 0xFF010A07, 0xFF4DFFA0, CardMotion.PULSE),
        dark("MONSOON", 0xFF10243D, 0xFF050B16, 0xFF6FC3FF, CardMotion.RAIN),
        dark("SODA", 0xFF3A0F3F, 0xFF12041A, 0xFFFF8AD8, CardMotion.BUBBLES),
        dark("BASSLINE", 0xFF1E0E33, 0xFF07030F, 0xFFC08CFF, CardMotion.EQUALIZER),
        dark("SUNBURST", 0xFF3D1A05, 0xFF120601, 0xFFFFC53D, CardMotion.RAYS),
        dark("TIDE", 0xFF04293A, 0xFF010B12, 0xFF3DE0FF, CardMotion.WAVES),
        dark("COMET", 0xFF0B0B26, 0xFF02020A, 0xFFB8C4FF, CardMotion.TWINKLE),
        // Levels 16-25
        light("FROST", 0xFFF2FAFF, 0xFFBFD9EC, 0xFF0B2236, 0xFF0B4F7A, CardMotion.SNOWFALL),
        dark("BOREALIS", 0xFF1A1045, 0xFF060318, 0xFFFF7AE0, CardMotion.AURORA),
        dark("ECLIPSE", 0xFF230B02, 0xFF080200, 0xFFFF7A3D, CardMotion.ORBIT),
        dark("HEARTBEAT", 0xFF33040F, 0xFF0F0104, 0xFFFF5C7A, CardMotion.PULSE),
        dark("MATRIX", 0xFF05200A, 0xFF010702, 0xFF39FF5E, CardMotion.RAIN),
        light("BUBBLEGUM", 0xFFFFE3F1, 0xFFFFB3D4, 0xFF3D0620, 0xFF8A0F4A, CardMotion.BUBBLES),
        dark("SYNTHWAVE", 0xFF2B0A3D, 0xFF0A0214, 0xFFFF4FD8, CardMotion.EQUALIZER),
        light("DAYBREAK", 0xFFFFF1D6, 0xFFFFC7A1, 0xFF3A1404, 0xFF7A2E08, CardMotion.RAYS),
        dark("ABYSS", 0xFF02142E, 0xFF00040D, 0xFF4D7CFF, CardMotion.WAVES),
        dark("STARDUST", 0xFF241A05, 0xFF090601, 0xFFFFE08A, CardMotion.TWINKLE),
        // Levels 26-35
        dark("BLIZZARD", 0xFF2A3440, 0xFF0A0E13, 0xFFE3F4FF, CardMotion.SNOWFALL),
        dark("EMERALD SKY", 0xFF07331A, 0xFF010D06, 0xFFB4FF6C, CardMotion.AURORA),
        light("PORCELAIN", 0xFFFFFFFF, 0xFFD9DCE3, 0xFF101218, 0xFF1B3FAE, CardMotion.ORBIT),
        dark("ULTRAVIOLET", 0xFF1D0050, 0xFF070018, 0xFFB26BFF, CardMotion.PULSE),
        dark("NEON RAIN", 0xFF1A0626, 0xFF06010A, 0xFF00F0FF, CardMotion.RAIN),
        light("MINT FIZZ", 0xFFE4FFF3, 0xFFA9EBD0, 0xFF052B1C, 0xFF04583A, CardMotion.BUBBLES),
        dark("OVERDRIVE", 0xFF2E0505, 0xFF0C0101, 0xFFFF6A00, CardMotion.EQUALIZER),
        dark("SUPERNOVA", 0xFF2A0730, 0xFF0A010C, 0xFFFF9CF0, CardMotion.RAYS),
        light("SEAGLASS", 0xFFE0FBFF, 0xFF9FDCE6, 0xFF04262C, 0xFF05525F, CardMotion.WAVES),
        dark("GALAXY", 0xFF12062E, 0xFF040112, 0xFF8FA8FF, CardMotion.TWINKLE),
        // Levels 36-45
        dark("YULE", 0xFF3A0710, 0xFF0F0104, 0xFF7CFFB0, CardMotion.SNOWFALL),
        dark("SOLAR WIND", 0xFF33240A, 0xFF0D0801, 0xFFFFD166, CardMotion.AURORA),
        dark("ATOM", 0xFF00262E, 0xFF00090C, 0xFF00FFD1, CardMotion.ORBIT),
        light("BLUSH", 0xFFFFF0EE, 0xFFFFC2BA, 0xFF34100A, 0xFF8C1D12, CardMotion.PULSE),
        dark("STEEL RAIN", 0xFF22262C, 0xFF08090B, 0xFFC9D4E0, CardMotion.RAIN),
        dark("CHAMPAGNE", 0xFF302714, 0xFF0C0A05, 0xFFF7E7B4, CardMotion.BUBBLES),
        light("PAPERWHITE", 0xFFFAF7EF, 0xFFE4DCC8, 0xFF16130C, 0xFF9A1118, CardMotion.EQUALIZER),
        dark("RED GIANT", 0xFF400808, 0xFF100101, 0xFFFF8A70, CardMotion.RAYS),
        dark("MIDNIGHT", 0xFF0A1030, 0xFF01030C, 0xFF9DB4FF, CardMotion.WAVES),
        dark("LEGEND", 0xFF1C1C1C, 0xFF000000, 0xFFFFD700, CardMotion.TWINKLE),
    )

    val all: List<CardDesign> = classics + extras

    fun indexOf(level: Int): Int = (level - 1).coerceIn(0, all.lastIndex)

    fun of(level: Int): CardDesign = all[indexOf(level)]
}
