package io.github.fourteevee.muledump.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.fourteevee.muledump.data.GameData
import io.github.fourteevee.muledump.data.ItemEntry
import io.github.fourteevee.muledump.data.SlotGroup
import io.github.fourteevee.muledump.data.UtCollection

enum class OwnedFilter(val label: String) { ALL("All"), OWNED("Owned"), MISSING("Missing") }

@Composable
fun UtCollectionScreen(data: ViewData, onBack: () -> Unit) {
    val game = data.game
    var filter by rememberSaveable { mutableStateOf(OwnedFilter.ALL) }
    var group by rememberSaveable { mutableStateOf<SlotGroup?>(null) }
    var query by rememberSaveable { mutableStateOf("") }

    val all = remember(game, data.totals) { UtCollection.build(game, data.totals) }
    val pool = all.filter { group == null || it.group == group }
    val q = query.trim()
    val shown = pool.filter { e ->
        (q.isEmpty() || e.name.contains(q, ignoreCase = true)) && when (filter) {
            OwnedFilter.ALL -> true
            OwnedFilter.OWNED -> e.owned
            OwnedFilter.MISSING -> !e.owned
        }
    }
    //  section per slot type (Swords, Daggers, ...), counted over the unfiltered pool
    val sections = shown.groupBy { it.slotType }
    val poolBySlot = pool.groupBy { it.slotType }

    FoldAwareTwoPane(
        controls = { side ->
            ControlsColumn(side) {
                ViewHeader("UT collection", onBack)
                val owned = pool.count { it.owned }
                Text("$owned of ${pool.size} UT items owned", style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(
                    progress = { if (pool.isEmpty()) 0f else owned.toFloat() / pool.size },
                    modifier = Modifier.fillMaxWidth(),
                )
                SearchField(query, "Search UT items") { query = it }
                ChipGroup(wrap = side) { OwnedFilter.entries.forEach { f -> Chip(f.label, filter == f) { filter = f } } }
                ChipGroup(wrap = side) {
                    Chip("Any slot", group == null) { group = null }
                    SlotGroup.entries.forEach { g -> Chip(g.label, group == g) { group = if (group == g) null else g } }
                }
                Text(
                    "Variants that share a name (such as seasonal copies) count as one item.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    ) {
        if (shown.isEmpty()) {
            Placeholder(if (data.loaded.isEmpty()) "Load an account to track UT items" else "No matching items")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(52.dp),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                sections.forEach { (slot, entries) ->
                    item(key = "h$slot", span = { GridItemSpan(maxLineSpan) }) {
                        val inSlot = poolBySlot[slot].orEmpty()
                        Text(
                            "${GameData.SLOT_NAMES[slot] ?: "Slot $slot"} · ${inSlot.count { it.owned }}/${inSlot.size}",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                        )
                    }
                    items(entries, key = { it.name }) { e ->
                        val id = e.ownedId ?: e.ids.first()
                        ItemSlot(ItemEntry(id), count = e.ownedId?.let { data.totals[it]?.count }, dimmed = !e.owned)
                    }
                }
            }
        }
    }
}
