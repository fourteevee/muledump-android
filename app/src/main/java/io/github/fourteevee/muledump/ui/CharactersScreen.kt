package io.github.fourteevee.muledump.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.fourteevee.muledump.data.CharacterRow
import io.github.fourteevee.muledump.data.CharacterStats

enum class CharSort(val label: String, val order: Comparator<CharacterRow>) {
    FAME("Fame", compareByDescending { it.character.fame }),
    MAXED("Stats maxed", compareByDescending<CharacterRow> { it.maxed ?: -1 }.thenBy { it.neededTotal }),
    NEEDED("Potions needed", compareBy { it.neededTotal }),
    LEVEL("Level", compareByDescending<CharacterRow> { it.character.level }.thenByDescending { it.character.fame }),
    CLASS("Class", compareBy { it.character.classId }),
}

@Composable
fun CharactersScreen(data: ViewData, onBack: () -> Unit) {
    val game = data.game
    var sort by rememberSaveable { mutableStateOf(CharSort.FAME) }
    var account by rememberSaveable { mutableStateOf<String?>(null) }
    var unmaxedOnly by rememberSaveable { mutableStateOf(false) }

    val all = remember(data) {
        data.loaded.flatMap { a ->
            a.data!!.characters.filter { data.settings.includeSeasonal || !it.seasonal }.map { CharacterStats.row(a.title, it, game) }
        }
    }
    val shown = all
        .filter { (account == null || it.account == account) && (!unmaxedOnly || it.neededTotal > 0) }
        .sortedWith(sort.order.thenBy { it.account })

    FoldAwareTwoPane(
        controls = { side ->
            ControlsColumn(side) {
                ViewHeader("Characters", onBack)
                Text(
                    "${shown.size} characters · ${shown.count { it.maxed == 8 }} maxed 8/8 · ${"%,d".format(shown.sumOf { it.character.fame })} fame",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text("Sort by", style = MaterialTheme.typography.titleSmall)
                ChipGroup(wrap = side) { CharSort.entries.forEach { s -> Chip(s.label, sort == s) { sort = s } } }
                ChipGroup(wrap = side) {
                    Chip("Not maxed", unmaxedOnly) { unmaxedOnly = !unmaxedOnly }
                    Chip("All accounts", account == null) { account = null }
                    data.loaded.map { it.title }.distinct().forEach { t -> Chip(t, account == t) { account = if (account == t) null else t } }
                }
                PotionsNeeded(shown)
            }
        },
    ) {
        if (shown.isEmpty()) {
            Placeholder(if (data.loaded.isEmpty()) "Load an account to see characters" else "No matching characters")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(300.dp),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(shown, key = { it.account + "/" + it.character.id }) { row -> CharacterRowCard(row) }
            }
        }
    }
}

/** Potions still needed to max every shown character, per stat. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PotionsNeeded(rows: List<CharacterRow>) {
    val sums = List(8) { i -> rows.sumOf { it.needed[i] } }
    if (sums.sum() == 0) return
    Text("Potions to max these characters", style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        sums.forEachIndexed { i, n ->
            if (n > 0) Text("${CharacterStats.POTION_NAMES[i]} $n", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CharacterRowCard(row: CharacterRow) {
    val env = LocalItemEnv.current ?: return
    val c = row.character
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(env.game.className(c.classId), style = MaterialTheme.typography.titleMedium)
                        if (c.seasonal) {
                            Spacer(Modifier.width(6.dp))
                            Text("Seasonal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                    Text(
                        "${row.account} · level ${c.level} · ${"%,d".format(c.fame)} fame",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                row.maxed?.let { m ->
                    Text(
                        "$m/8",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (m == 8) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                c.equipment.forEach { ItemSlot(it, Modifier.weight(1f)) }
                repeat((5 - c.equipment.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
            }
            if (row.neededTotal > 0) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Needs", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    row.needed.forEachIndexed { i, n ->
                        if (n > 0) Text("$n ${CharacterStats.STAT_NAMES[i]}", style = MaterialTheme.typography.labelMedium)
                    }
                }
            } else if (row.maxed == 8) {
                Text("All stats maxed", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}
