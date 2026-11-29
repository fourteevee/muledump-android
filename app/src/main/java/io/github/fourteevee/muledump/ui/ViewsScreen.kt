package io.github.fourteevee.muledump.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.github.fourteevee.muledump.data.CharacterStats
import io.github.fourteevee.muledump.data.GameData
import io.github.fourteevee.muledump.data.ItemTotal
import io.github.fourteevee.muledump.data.StSets
import io.github.fourteevee.muledump.data.Storage
import io.github.fourteevee.muledump.data.UtCollection

enum class SpecialView(val label: String, val description: String, val icon: ImageVector) {
    ST_SETS("ST sets", "Set collection across your accounts", Icons.Default.Star),
    UT_COLLECTION("UT collection", "Every UT weapon, ability, armor and ring, owned or missing", Icons.Default.CheckCircle),
    CHARACTERS("Characters", "All characters, stats maxed and potions still needed", Icons.Default.Face),
    STORAGE("Gifts & storage", "Gift chests, temporary gifts, potion and material storage combined", Icons.Default.Home),
}

/** The data every view works from: enabled, loaded accounts (title to data). */
data class ViewData(
    val game: GameData,
    val accounts: List<AccountUi>,
    val totals: Map<Int, ItemTotal>,
    val settings: Settings,
) {
    val loaded = accounts.filter { it.saved.enabled && it.data != null }
}

/** A hub of special views; tapping a card opens it, back returns to the hub. */
@Composable
fun ViewsScreen(data: ViewData) {
    var open by rememberSaveable { mutableStateOf<SpecialView?>(null) }
    BackHandler(enabled = open != null) { open = null }
    val back = { open = null }
    when (open) {
        null -> ViewsHub(data) { open = it }
        SpecialView.ST_SETS -> StSetsScreen(data.game, data.totals, back)
        SpecialView.UT_COLLECTION -> UtCollectionScreen(data, back)
        SpecialView.CHARACTERS -> CharactersScreen(data, back)
        SpecialView.STORAGE -> StorageScreen(data, back)
    }
}

/** A view's title with a back arrow, at the top of its controls pane. */
@Composable
fun ViewHeader(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to views") }
        Text(title, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun ViewsHub(data: ViewData, onOpen: (SpecialView) -> Unit) {
    val summaries = remember(data) { summaries(data) }
    FoldAwareTwoPane(
        controls = { side ->
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Views", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (data.loaded.isEmpty()) "Load an account to fill these in"
                    else "${data.loaded.size} account${if (data.loaded.size == 1) "" else "s"} loaded",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(300.dp),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(SpecialView.entries.toList(), key = { it.name }) { v ->
                val s = summaries[v]
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth().clickable { onOpen(v) },
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(v.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(v.label, style = MaterialTheme.typography.titleMedium)
                            Text(v.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (s != null) {
                                Text(s.first, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                                s.second?.let { p -> LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth()) }
                            }
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    }
                }
            }
        }
    }
}

/** One line (and optional progress) per view. */
private fun summaries(d: ViewData): Map<SpecialView, Pair<String, Float?>> {
    if (d.loaded.isEmpty()) return emptyMap()
    val sets = StSets.progress(d.game.stSets, d.totals).filter { !it.set.legacy }
    val ut = UtCollection.build(d.game, d.totals)
    val utOwned = ut.count { it.owned }
    val chars = d.loaded.flatMap { a ->
        a.data!!.characters.filter { d.settings.includeSeasonal || !it.seasonal }.map { CharacterStats.row(a.title, it, d.game) }
    }
    fun stored(s: Storage) = d.loaded.sumOf { s.items(it.data!!).size }
    return mapOf(
        SpecialView.ST_SETS to ("${sets.count { it.complete }} of ${sets.size} sets complete" to
            sets.sumOf { it.ownedCount }.toFloat() / sets.sumOf { it.set.pieces.size }.coerceAtLeast(1)),
        SpecialView.UT_COLLECTION to ("$utOwned of ${ut.size} UT items" to utOwned.toFloat() / ut.size.coerceAtLeast(1)),
        SpecialView.CHARACTERS to ("${chars.size} characters · ${chars.count { it.maxed == 8 }} maxed 8/8" to null),
        SpecialView.STORAGE to ("${stored(Storage.GIFTS)} gifts · ${stored(Storage.TEMP_GIFTS)} temporary · ${stored(Storage.POTIONS)} potions" to null),
    )
}
