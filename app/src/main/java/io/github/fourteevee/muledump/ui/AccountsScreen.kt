package io.github.fourteevee.muledump.ui

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.layout.PaneAdaptedValue
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.fourteevee.muledump.data.Character
import io.github.fourteevee.muledump.data.GameData
import io.github.fourteevee.muledump.data.ItemEntry

/**
 * Accounts as a list/detail layout: one pane on phones and the cover screen, side by side when
 * unfolded, and split on either side of the hinge in book posture.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    accounts: List<AccountUi>,
    settings: Settings,
    onRefresh: (String) -> Unit,
    onRefreshAll: () -> Unit,
    onEdit: (String?) -> Unit,
) {
    val navigator = rememberListDetailPaneScaffoldNavigator<String>()
    BackHandler(navigator.canNavigateBack()) { navigator.navigateBack() }
    val selectedId = navigator.currentDestination?.content
    val twoPane = navigator.scaffoldValue[ListDetailPaneScaffoldRole.List] == PaneAdaptedValue.Expanded &&
        navigator.scaffoldValue[ListDetailPaneScaffoldRole.Detail] == PaneAdaptedValue.Expanded

    ListDetailPaneScaffold(
        directive = navigator.scaffoldDirective,
        value = navigator.scaffoldValue,
        listPane = {
            AnimatedPane {
                AccountList(
                    accounts = accounts,
                    selectedId = if (twoPane) selectedId else null,
                    onOpen = { navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, it) },
                    onRefreshAll = onRefreshAll,
                    onAdd = { onEdit(null) },
                )
            }
        },
        detailPane = {
            AnimatedPane {
                val account = accounts.firstOrNull { it.saved.id == selectedId }
                if (account == null) {
                    Placeholder(if (accounts.isEmpty()) "Add an account to get started" else "Select an account")
                } else {
                    AccountDetail(
                        account = account,
                        includeSeasonal = settings.includeSeasonal,
                        showBack = !twoPane,
                        onBack = { navigator.navigateBack() },
                        onRefresh = { onRefresh(account.saved.id) },
                        onEdit = { onEdit(account.saved.id) },
                    )
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountList(
    accounts: List<AccountUi>,
    selectedId: String?,
    onOpen: (String) -> Unit,
    onRefreshAll: () -> Unit,
    onAdd: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Accounts") },
                actions = {
                    if (accounts.isNotEmpty()) {
                        IconButton(onClick = onRefreshAll) { Icon(Icons.Default.Refresh, contentDescription = "Reload all accounts") }
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Add account") },
            )
        },
    ) { padding ->
        if (accounts.isEmpty()) {
            Box(Modifier.padding(padding).fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    "Add your RotMG accounts to see their characters, vaults and storages. Passwords are encrypted " +
                        "on this device and only sent to RotMG.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Scaffold
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 96.dp)) {
            items(accounts, key = { it.saved.id }) { account ->
                val d = account.data
                ListItem(
                    modifier = Modifier.clickable { onOpen(account.saved.id) },
                    colors = if (account.saved.id == selectedId) {
                        ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    } else ListItemDefaults.colors(),
                    leadingContent = { Icon(Icons.Default.Person, contentDescription = null) },
                    headlineContent = { Text(account.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = {
                        val line = when {
                            account.error != null -> account.error
                            d != null -> "${d.characters.size} characters · ${"%,d".format(d.fame)} fame" +
                                (account.updated?.let { " · " + relative(it) } ?: "")
                            account.loading -> "Loading…"
                            !account.saved.enabled -> "Disabled"
                            else -> "Not loaded yet"
                        }
                        Text(
                            line,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = if (account.error != null) MaterialTheme.colorScheme.error else Color.Unspecified,
                        )
                    },
                    trailingContent = {
                        when {
                            account.loading -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            account.error != null -> Icon(Icons.Default.Warning, contentDescription = "Error", tint = MaterialTheme.colorScheme.error)
                        }
                    },
                )
            }
        }
    }
}

private fun relative(time: Long): String =
    DateUtils.getRelativeTimeSpanString(time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()

@Composable
fun Placeholder(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountDetail(
    account: AccountUi,
    includeSeasonal: Boolean,
    showBack: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onEdit: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(account.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    if (showBack) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    if (account.loading) CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), strokeWidth = 2.dp)
                    else IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, contentDescription = "Reload") }
                    IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit account") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            )
        },
    ) { padding ->
        val data = account.data
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (data == null) {
                Placeholder(account.error ?: if (account.loading) "Loading…" else "Not loaded yet. Tap reload.")
                return@Box
            }
            val env = LocalItemEnv.current ?: return@Box
            val chars = data.characters.filter { includeSeasonal || !it.seasonal }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(300.dp),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                fullWidth("summary") {
                    Column {
                        account.error?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 8.dp))
                        }
                        Summary(data, chars.size, account.updated)
                    }
                }
                header("chars", "Characters (${chars.size})")
                items(chars.size, key = { "c" + chars[it].id }) { CharacterCard(chars[it], env.game) }

                chestSection("vault", "Vault (${data.vault.size} chests)", data.vault)
                chestSection("gifts", "Gift chest (${data.gifts.size})", data.gifts.chunked(8))
                chestSection("tempgifts", "Temporary gifts (${data.temporaryGifts.size})", data.temporaryGifts.chunked(8))
                chestSection("potions", "Potion storage (${data.potions.size})", data.potions.chunked(8))
                chestSection("materials", "Material storage", data.materials)

                val pets = data.characters.mapNotNull { it.pet }.distinctBy { it.name to it.type }
                if (pets.isNotEmpty()) {
                    header("pets", "Pets (${pets.size})")
                    items(pets.size, key = { "p$it" }) { i ->
                        val pet = pets[i]
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Column(Modifier.padding(10.dp)) {
                                Text(pet.name.ifBlank { "Pet" }, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    listOf("Common", "Uncommon", "Rare", "Legendary", "Divine").getOrElse(pet.rarity) { "" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.size(6.dp))
                                ItemRows(pet.items.filterNot { it.empty }.ifEmpty { listOf(ItemEntry.EMPTY) }, 8)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun LazyGridScope.fullWidth(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

private fun LazyGridScope.header(key: String, title: String) = fullWidth(key) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
}

private fun LazyGridScope.chestSection(key: String, title: String, chests: List<List<ItemEntry>>) {
    if (chests.isEmpty() || chests.all { c -> c.all { it.empty } }) return
    header(key, title)
    items(chests.size, key = { "$key$it" }) { i ->
        val chest = chests[i].let { if (it.size < 8) it + List(8 - it.size) { ItemEntry.EMPTY } else it }
        ItemRows(chest, 8)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Summary(data: io.github.fourteevee.muledump.data.AccountData, shownChars: Int, updated: Long?) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Stat("Fame", "%,d".format(data.fame))
        Stat("Total fame", "%,d".format(data.totalFame))
        Stat("Gold", "%,d".format(data.gold))
        Stat("Characters", if (shownChars != data.characters.size) "$shownChars of ${data.characters.size}" else "${data.characters.size} / ${data.maxChars}")
        Stat("Vault", "${data.vault.size} chests")
        updated?.let { Stat("Updated", relative(it)) }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

private val STAT_NAMES = listOf("HP", "MP", "ATT", "DEF", "SPD", "DEX", "VIT", "WIS")

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CharacterCard(c: Character, game: GameData) {
    val cls = game.classes[c.classId]
    val maxed = cls?.let { def -> c.stats.indices.count { it < def.maxStats.size && c.stats[it] >= def.maxStats[it] } }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(game.className(c.classId), style = MaterialTheme.typography.titleMedium)
                        if (c.seasonal) {
                            Spacer(Modifier.width(6.dp))
                            Text("Seasonal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                    Text(
                        "Level ${c.level} · ${"%,d".format(c.fame)} fame",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (maxed != null) {
                    Text(
                        "$maxed/8",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (maxed == 8) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            //  equipment, then consumable quickslots, on the first row
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                c.equipment.forEach { ItemSlot(it, Modifier.weight(1f)) }
                Spacer(Modifier.weight(1f))
                val qs = c.quickslots.take(3)
                qs.forEach { (item, n) -> ItemSlot(item, Modifier.weight(1f), count = n) }
                repeat(3 - qs.size) { Spacer(Modifier.weight(1f)) }
            }
            ItemRows(c.inventory, 8)
            if (c.backpack.isNotEmpty()) ItemRows(c.backpack, 8)

            if (cls != null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    c.stats.forEachIndexed { i, v ->
                        val isMax = i < cls.maxStats.size && v >= cls.maxStats[i]
                        Text(
                            "${STAT_NAMES.getOrElse(i) { "?" }} $v",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isMax) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
