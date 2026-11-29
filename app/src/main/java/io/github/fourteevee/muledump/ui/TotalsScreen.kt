package io.github.fourteevee.muledump.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.fourteevee.muledump.data.GameData
import io.github.fourteevee.muledump.data.ItemDef
import io.github.fourteevee.muledump.data.ItemEntry
import io.github.fourteevee.muledump.data.ItemTotal
import io.github.fourteevee.muledump.data.Source
import io.github.fourteevee.muledump.data.Totals

enum class ItemCategory(val label: String, val test: (ItemDef) -> Boolean) {
    ALL("All", { true }),
    WEAPONS("Weapons", { it.slotType in setOf(1, 2, 3, 8, 17, 24, 25, 28, 29, 31) }),
    ABILITIES("Abilities", { it.slotType in setOf(4, 5, 11, 12, 13, 15, 16, 18, 19, 20, 21, 22, 23, 26, 27, 30) }),
    ARMOR("Armor", { it.slotType in setOf(6, 7, 14) }),
    RINGS("Rings", { it.slotType == 9 }),
    UT("UT", { it.utst == 1 }),
    ST("ST", { it.utst == 2 }),
    CONSUMABLES("Consumables", { it.slotType == 10 || it.slotType == 0 }),
}

@Composable
fun TotalsScreen(
    game: GameData,
    totals: Map<Int, ItemTotal>,
    settings: Settings,
    onSettings: ((Settings) -> Settings) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(ItemCategory.ALL) }
    val sorted = remember(totals, game) { Totals.sorted(totals.values, game) }
    val shown = remember(sorted, query, category) {
        val q = query.trim()
        sorted.filter { t ->
            val def = game.item(t.id) ?: return@filter category == ItemCategory.ALL && q.isEmpty()
            category.test(def) && (q.isEmpty() || def.name.contains(q, ignoreCase = true))
        }
    }

    FoldAwareTwoPane(
        controls = { side ->
            var showSources by rememberSaveable { mutableStateOf(false) }
            Column(
                Modifier
                    .fillMaxWidth()
                    .then(if (side) Modifier.fillMaxSize().verticalScroll(rememberScrollState()) else Modifier)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Totals", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search items") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Clear, contentDescription = "Clear search") }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                )
                ChipGroup(wrap = side) {
                    ItemCategory.entries.forEach { c -> Chip(c.label, category == c) { category = c } }
                }
                Text(
                    "${shown.size} kinds · ${"%,d".format(shown.sumOf { it.count })} items",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (side || showSources) {
                    Text("Count items in", style = MaterialTheme.typography.titleSmall)
                    ChipGroup(wrap = true) {
                        Source.entries.forEach { source ->
                            Chip(source.label, source in settings.totalsSources) {
                                onSettings { s ->
                                    s.copy(totalsSources = if (source in s.totalsSources) s.totalsSources - source else s.totalsSources + source)
                                }
                            }
                        }
                        Chip("Seasonal characters", settings.includeSeasonal) {
                            onSettings { it.copy(includeSeasonal = !it.includeSeasonal) }
                        }
                    }
                }
                if (!side) {
                    TextButton(onClick = { showSources = !showSources }) {
                        Text(if (showSources) "Hide locations" else "Locations counted: ${settings.totalsSources.size} of ${Source.entries.size}")
                    }
                }
            }
        },
    ) {
        if (shown.isEmpty()) {
            Placeholder(if (totals.isEmpty()) "Load an account to see totals" else "No matching items")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(52.dp),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(shown, key = { it.id }) { t -> ItemSlot(ItemEntry(t.id), count = t.count) }
            }
        }
    }
}
