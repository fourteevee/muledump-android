package io.github.fourteevee.muledump.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.fourteevee.muledump.BuildConfig
import io.github.fourteevee.muledump.data.GameData
import io.github.fourteevee.muledump.data.Source

@Composable
fun SettingsScreen(game: GameData?, settings: Settings, onSettings: ((Settings) -> Settings) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .widthIn(max = 640.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.titleLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Show seasonal characters")
                Text(
                    "Off hides seasonal characters from accounts, totals and ST sets",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(settings.includeSeasonal, onCheckedChange = { v -> onSettings { it.copy(includeSeasonal = v) } })
        }
        HorizontalDivider()
        Text("Count items in (totals and ST sets)", style = MaterialTheme.typography.titleSmall)
        ChipGroup(wrap = true) {
            Source.entries.forEach { source ->
                Chip(source.label, source in settings.totalsSources) {
                    onSettings { s -> s.copy(totalsSources = if (source in s.totalsSources) s.totalsSources - source else s.totalsSources + source) }
                }
            }
        }
        HorizontalDivider()
        Text("About", style = MaterialTheme.typography.titleSmall)
        Text("Muledump for Android ${BuildConfig.VERSION_NAME}")
        if (game != null) {
            Text(
                "${"%,d".format(game.items.size)} items · ${game.enchantments.size} enchantments · ${game.stSets.size} ST sets",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            "Account data comes from RotMG's own servers, the same requests Muledump makes. Accounts and " +
                "the last loaded data stay on this device and are excluded from Android backups.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Based on Muledump by Jakcodex and contributors (BSD-3-Clause). RotMG item data and sprites belong to DECA Games.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
