package io.github.fourteevee.muledump.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import io.github.fourteevee.muledump.data.GameData
import io.github.fourteevee.muledump.data.ItemEntry
import io.github.fourteevee.muledump.data.ItemTotal
import io.github.fourteevee.muledump.data.StSets

enum class SetFilter(val label: String) { ALL("All"), COMPLETE("Complete"), PARTIAL("In progress"), MISSING_ONE("Missing one"), NONE("None owned") }

@Composable
fun StSetsScreen(game: GameData, totals: Map<Int, ItemTotal>, onBack: () -> Unit) {
    var filter by rememberSaveable { mutableStateOf(SetFilter.ALL) }
    var legacy by rememberSaveable { mutableStateOf(false) }
    var cls by rememberSaveable { mutableStateOf<String?>(null) }

    val progress = remember(game, totals) { StSets.progress(game.stSets, totals) }
    val pool = progress.filter { legacy || !it.set.legacy }
    val classes = remember(pool) { pool.mapNotNull { it.set.cls }.distinct().sorted() }
    val shown = pool.filter { p ->
        (cls == null || p.set.cls == cls) && when (filter) {
            SetFilter.ALL -> true
            SetFilter.COMPLETE -> p.complete
            SetFilter.PARTIAL -> p.ownedCount > 0 && !p.complete
            SetFilter.MISSING_ONE -> p.ownedCount == p.set.pieces.size - 1
            SetFilter.NONE -> p.ownedCount == 0
        }
    }.sortedWith(compareByDescending<io.github.fourteevee.muledump.data.StSetProgress> { it.ownedCount.toFloat() / it.set.pieces.size }.thenBy { it.set.name })

    FoldAwareTwoPane(
        controls = { side ->
            var showClasses by rememberSaveable { mutableStateOf(false) }
            ControlsColumn(side) {
                ViewHeader("ST set collection", onBack)
                val complete = pool.count { it.complete }
                val pieces = pool.sumOf { it.ownedCount }
                val allPieces = pool.sumOf { it.set.pieces.size }
                Text(
                    "$complete of ${pool.size} sets complete · $pieces of $allPieces pieces",
                    style = MaterialTheme.typography.bodyMedium,
                )
                LinearProgressIndicator(
                    progress = { if (allPieces == 0) 0f else pieces.toFloat() / allPieces },
                    modifier = Modifier.fillMaxWidth(),
                )
                ChipGroup(wrap = side) {
                    SetFilter.entries.forEach { f -> Chip(f.label, filter == f) { filter = f } }
                    Chip("Legacy sets", legacy) { legacy = !legacy }
                }
                if (side || showClasses) {
                    Text("Class", style = MaterialTheme.typography.titleSmall)
                    ChipGroup(wrap = true) {
                        Chip("Any", cls == null) { cls = null }
                        classes.forEach { c -> Chip(c, cls == c) { cls = if (cls == c) null else c } }
                    }
                }
                if (!side) {
                    TextButton(onClick = { showClasses = !showClasses }) {
                        Text(if (showClasses) "Hide classes" else "Class: ${cls ?: "any"}")
                    }
                }
            }
        },
    ) {
        if (shown.isEmpty()) {
            Placeholder(if (totals.isEmpty()) "Load an account to track ST sets" else "No matching sets")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(280.dp),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(shown, key = { it.set.id }) { p ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(p.set.name, style = MaterialTheme.typography.titleSmall)
                                    p.set.cls?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Text(
                                    "${p.ownedCount}/${p.set.pieces.size}",
                                    fontWeight = FontWeight.Bold,
                                    color = if (p.complete) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                p.set.pieces.forEachIndexed { i, piece ->
                                    val owned = p.owned[i]
                                    Box(Modifier.weight(1f)) {
                                        ItemSlot(
                                            ItemEntry(owned ?: piece.itemId),
                                            count = owned?.let { totals[it]?.count },
                                            dimmed = owned == null,
                                        )
                                    }
                                }
                                repeat(5 - p.set.pieces.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}
