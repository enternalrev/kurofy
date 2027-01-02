package com.music.pikamusic.ui.goals

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.pikamusic.data.goals.CardCatalog
import com.music.pikamusic.data.goals.GoalCardData
import com.music.pikamusic.data.goals.GoalRules
import com.music.pikamusic.data.goals.GoalState
import com.music.pikamusic.data.goals.GoalTracker
import com.music.pikamusic.data.settings.AppSettings

private val Accent = Color(0xFFD71921)

@Composable
private fun ink(): Color = MaterialTheme.colorScheme.onSurface

/** The Goals page: the level in progress, then every card earned so far. */
@Composable
fun GoalsScreen(holder: String, avatarUrl: String?, contentPadding: PaddingValues) {
    val state by GoalTracker.state.collectAsStateWithLifecycle()
    val reduce by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    var preview by remember { mutableStateOf<Int?>(null) }
    preview?.let { level ->
        Dialog(onDismissRequest = { preview = null }) {
            CardPreview(
                level = level,
                animate = !reduce,
                modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Close") { preview = null },
            )
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "goal") { Mission(state, reduce, Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) }
        if (state.cards.isEmpty()) {
            item(key = "empty") {
                Text(
                    "Finish level 1 to earn your first card.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp),
                )
            }
        }
        // Only the newest card moves: a page of them all animating is a slow page.
        items(state.cards, key = { it.level }) { card ->
            GoalCard(
                card = card,
                holder = holder,
                avatarUrl = avatarUrl,
                animate = !reduce && card.level == state.cards.first().level,
                modifier = Modifier.widthIn(max = 360.dp).padding(horizontal = 24.dp, vertical = 12.dp),
            )
        }
        item(key = "collection-title") {
            Text(
                "Collection · ${state.cards.size.coerceAtMost(CardCatalog.all.size)}/${CardCatalog.all.size}",
                style = MaterialTheme.typography.titleMedium,
                color = ink(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
        // Three to a row, inside the one list so that only what is on screen is drawn.
        items(CardCatalog.all.indices.chunked(3), key = { "row-${it.first()}" }) { row ->
            Row(
                Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { index ->
                    val level = index + 1
                    val earned = level < state.level
                    CardPreview(
                        level = level,
                        animate = false,
                        modifier = Modifier
                            .weight(1f)
                            .alpha(if (earned) 1f else 0.5f)
                            .clickable(role = Role.Button, onClickLabel = "Preview card") { preview = level }
                            .semantics {
                                contentDescription = "Level $level ${CardCatalog.all[index].title} card, " +
                                    if (earned) "earned" else "locked"
                            },
                    )
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Mission(state: GoalState, reduce: Boolean, modifier: Modifier = Modifier) {
    val target = state.target
    val minutes = (state.ms / 60_000L).toInt()
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(20.dp),
    ) {
        Text("Level ${target.level}", style = MaterialTheme.typography.headlineMedium, color = ink())
        Text(
            "Next card: ${CardCatalog.of(target.level).title}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        Ask("Listen", minutes, target.minutes, "min", reduce)
        Ask("Play", state.songs, target.songs, "songs", reduce)
        Ask("Hear", state.heard.size, target.artists, "artists", reduce)
    }
}

@Composable
private fun Ask(verb: String, done: Int, goal: Int, unit: String, reduce: Boolean) {
    Column(Modifier.padding(vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("$verb $goal $unit", style = MaterialTheme.typography.bodyMedium, color = ink())
            Text("${done.coerceAtMost(goal)}/$goal", style = MaterialTheme.typography.labelMedium, color = ink())
        }
        Spacer(Modifier.height(6.dp))
        Bar(done / goal.toFloat(), reduce)
    }
}

@Composable
private fun Bar(fraction: Float, reduce: Boolean) {
    val shown by animateFloatAsState(
        fraction.coerceIn(0f, 1f),
        if (reduce) snap() else tween(700),
        label = "bar",
    )
    Box(
        Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
    ) {
        Box(Modifier.fillMaxWidth(shown).fillMaxHeight().background(Accent))
    }
}

/** The way in from the Library: the level and how far along it is. */
@Composable
fun GoalBanner(onClick: () -> Unit) {
    val state by GoalTracker.state.collectAsStateWithLifecycle()
    val reduce by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val target = state.target
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.Button, onClickLabel = "Open goals", onClick = onClick)
            .padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Goals · Level ${target.level}", style = MaterialTheme.typography.titleMedium, color = ink())
            Text("${state.cards.size} cards", style = MaterialTheme.typography.labelMedium, color = ink())
        }
        Spacer(Modifier.height(10.dp))
        Bar(GoalRules.fraction(target, state.ms, state.songs, state.heard.size), reduce)
    }
}

/** A card just earned, shown once over whatever is on screen. */
@Composable
fun GoalReveal(card: GoalCardData, holder: String, avatarUrl: String?, onOpenGoals: () -> Unit) {
    val reduce by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    Dialog(
        onDismissRequest = GoalTracker::markSeen,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.82f))) {
            Column(
                Modifier
                    .align(Alignment.Center)
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "Level ${card.level} complete",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                )
                Spacer(Modifier.height(16.dp))
                GoalCard(
                    card = card,
                    holder = holder,
                    avatarUrl = avatarUrl,
                    animate = !reduce,
                    reveal = true,
                    modifier = Modifier.widthIn(max = 320.dp),
                )
                Spacer(Modifier.height(16.dp))
                Row {
                    TextButton(onClick = GoalTracker::markSeen) { Text("Close", color = Color.White) }
                    TextButton(
                        onClick = {
                            GoalTracker.markSeen()
                            onOpenGoals()
                        },
                    ) { Text("Next goal", color = Color.White) }
                }
            }
        }
    }
}
