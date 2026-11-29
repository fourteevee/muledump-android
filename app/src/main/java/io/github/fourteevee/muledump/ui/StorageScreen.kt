package io.github.fourteevee.muledump.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import io.github.fourteevee.muledump.data.ItemEntry
import io.github.fourteevee.muledump.data.Storage
import io.github.fourteevee.muledump.data.stackCounts

/** One titled block of stacked items. */
private data class StorageBlock(val key: String, val title: String, val stacks: List<Pair<Int, Int>>)

@Composable
fun StorageScreen(data: ViewData, onBack: () -> Unit) {
    val game = data.game
    var only by rememberSaveable { mutableStateOf<Storage?>(null) }
    var byAccount by rememberSaveable { mutableStateOf(false) }

    val storages = Storage.entries.filter { only == null || it == only }
    val blocks = remember(data, only, byAccount) {
        storages.flatMap { s ->
            if (byAccount) {
                data.loaded.mapNotNull { a ->
                    val items = s.items(a.data!!)
                    if (items.isEmpty()) null
                    else StorageBlock("${s.name}/${a.saved.id}", "${s.source.label} · ${a.title} · ${items.size}", stackCounts(items, game))
                }
            } else {
                val items = data.loaded.flatMap { s.items(it.data!!) }
                if (items.isEmpty()) emptyList()
                else listOf(StorageBlock(s.name, "${s.source.label} · ${items.size}", stackCounts(items, game)))
            }
        }
    }

    FoldAwareTwoPane(
        controls = { side ->
            ControlsColumn(side) {
                ViewHeader("Gifts & storage", onBack)
                Storage.entries.forEach { s ->
                    val n = data.loaded.sumOf { s.items(it.data!!).size }
                    Text("${s.source.label}: ${"%,d".format(n)}", style = MaterialTheme.typography.bodyMedium)
                }
                ChipGroup(wrap = side) {
                    Chip("Everything", only == null) { only = null }
                    Storage.entries.forEach { s -> Chip(s.source.label, only == s) { only = if (only == s) null else s } }
                }
                ChipGroup(wrap = side) {
                    Chip("Combined", !byAccount) { byAccount = false }
                    Chip("By account", byAccount) { byAccount = true }
                }
            }
        },
    ) {
        if (blocks.isEmpty()) {
            Placeholder(if (data.loaded.isEmpty()) "Load an account to see its storage" else "Nothing stored here")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(52.dp),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                blocks.forEach { b ->
                    item(key = "h" + b.key, span = { GridItemSpan(maxLineSpan) }) {
                        Text(b.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
                    }
                    items(b.stacks, key = { b.key + ":" + it.first }) { (id, n) -> ItemSlot(ItemEntry(id), count = n) }
                }
            }
        }
    }
}
