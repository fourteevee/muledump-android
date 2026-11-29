package io.github.fourteevee.muledump.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.fourteevee.muledump.data.GameData
import io.github.fourteevee.muledump.data.ItemEntry
import io.github.fourteevee.muledump.data.ItemTotal

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItemDetail(item: ItemEntry, total: ItemTotal?, onClose: () -> Unit) {
    val env = LocalItemEnv.current ?: return
    val def = env.game.item(item.id)
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ItemSlot(item, Modifier.size(72.dp), onClick = {})
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(env.game.itemName(item.id), style = MaterialTheme.typography.titleLarge)
                val rarity = item.enchantCount.coerceAtMost(4)
                if (rarity > 0) {
                    Text(
                        ItemColors.rarityNames[rarity],
                        color = ItemColors.rarity[rarity],
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Close") }
        }

        if (def != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GameData.SLOT_NAMES[def.slotType]?.let { Chip(it) }
                def.tierLabel?.let { Chip(if (def.utst == 0) "Tier ${def.tier}" else if (def.utst == 1) "Untiered" else "Set tiered") }
                if (def.soulbound) Chip("Soulbound")
                if (def.fameBonus > 0) Chip("Fame bonus ${formatNumber(def.fameBonus)}%")
                if (def.feedPower > 0) Chip("Feed power ${def.feedPower}")
                Chip("ID ${def.id}")
            }
        }

        val slots = item.enchants
        if (slots.isNotEmpty()) {
            HorizontalDivider()
            Text("Enchantments", style = MaterialTheme.typography.titleSmall)
            slots.forEach { e ->
                val en = e?.let { env.game.enchantments[it] }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EnchantIcon(env.sprites, en, 28.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            en?.name ?: if (e == null) "Empty slot" else "Unknown enchantment $e",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (en != null) FontWeight.Medium else FontWeight.Normal,
                            color = if (en != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!en?.description.isNullOrBlank()) {
                            Text(en!!.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        HorizontalDivider()
        if (total == null || total.count == 0) {
            Text("Not owned in the counted locations", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text("Owned: ${total.count}", style = MaterialTheme.typography.titleSmall)
            total.bySource.entries.sortedBy { it.key.ordinal }.forEach { (source, n) ->
                CountRow(source.label, n)
            }
            if (total.byAccount.size > 1 || total.byAccount.isNotEmpty()) {
                Spacer(Modifier.size(4.dp))
                Text("By account", style = MaterialTheme.typography.titleSmall)
                total.byAccount.entries.sortedByDescending { it.value }.forEach { (name, n) -> CountRow(name, n) }
            }
        }
    }
}

@Composable
private fun Chip(text: String) {
    AssistChip(onClick = {}, label = { Text(text) })
}

@Composable
private fun CountRow(label: String, n: Int) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(n.toString())
    }
}

fun formatNumber(v: Double): String = if (v == Math.floor(v)) v.toLong().toString() else v.toString()
