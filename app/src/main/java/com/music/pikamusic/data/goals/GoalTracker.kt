package com.music.pikamusic.data.goals

import android.content.Context
import android.content.SharedPreferences
import com.music.pikamusic.data.stats.ArtistFacts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** An artist's share of one level. */
@Serializable
data class GoalArtist(val name: String, val art: String? = null, val ms: Long = 0L)

/** A card that has been earned: a fixed picture of the level it was earned for. */
@Serializable
data class GoalCardData(
    val level: Int,
    val earnedAt: Long,
    val minutes: Int,
    val songs: Int,
    val artists: List<GoalArtist>,
    /** The sticker pack of the season it was earned in. */
    val pack: String = "winter",
)

@Serializable
data class GoalState(
    val level: Int = 1,
    val ms: Long = 0L,
    val songs: Int = 0,
    val heard: Map<String, GoalArtist> = emptyMap(),
    val cards: List<GoalCardData> = emptyList(),
    /** The level of a card earned and not yet shown to the listener. */
    val unseen: Int? = null,
) {
    val target: GoalTarget get() = GoalRules.target(level)
}

/**
 * Listening goals. Fed by the same samples as Replay, kept on this device only.
 */
object GoalTracker {

    private const val PREFS = "listening_goals"
    private const val KEY = "state"

    private val json = Json { ignoreUnknownKeys = true }
    private var prefs: SharedPreferences? = null

    private val _state = MutableStateFlow(GoalState())
    val state: StateFlow<GoalState> = _state.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        val store = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = store
        _state.value = store.getString(KEY, null)
            ?.let { runCatching { json.decodeFromString(GoalState.serializer(), it) }.getOrNull() }
            ?: GoalState()
    }

    /** [artist] is the lead artist, already separated from any features. */
    @Synchronized
    fun record(artist: String?, art: String?, playedMs: Long, countsAsPlay: Boolean) {
        if (prefs == null) return
        val before = _state.value
        val heard = if (artist == null) {
            before.heard
        } else {
            val key = artist.lowercase()
            val entry = before.heard[key] ?: GoalArtist(artist, art)
            before.heard + (key to entry.copy(ms = entry.ms + playedMs))
        }
        var next = before.copy(
            ms = before.ms + playedMs,
            songs = before.songs + if (countsAsPlay) 1 else 0,
            heard = heard,
        )
        if (GoalRules.isMet(next.target, next.ms, next.songs, next.heard.size)) next = complete(next)
        save(next)
    }

    @Synchronized
    fun markSeen() {
        if (_state.value.unseen != null) save(_state.value.copy(unseen = null))
    }

    private fun complete(state: GoalState): GoalState {
        val top = state.heard.values.sortedByDescending { it.ms }.take(3)
            // The artist's own photo where it is known, the song's cover until then.
            .map { it.copy(art = ArtistFacts.imageFor(it.name) ?: it.art) }
        val card = GoalCardData(
            level = state.level,
            earnedAt = System.currentTimeMillis(),
            minutes = (state.ms / 60_000L).toInt(),
            songs = state.songs,
            artists = top,
            pack = StickerPacks.current.id,
        )
        return GoalState(
            level = state.level + 1,
            cards = (listOf(card) + state.cards).take(60),
            unseen = state.level,
        )
    }

    private fun save(state: GoalState) {
        _state.value = state
        prefs?.edit()?.putString(KEY, json.encodeToString(GoalState.serializer(), state))?.apply()
    }
}
