package io.github.fourteevee.muledump.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.fourteevee.muledump.data.ItemEntry

enum class Destination(val label: String, val icon: ImageVector) {
    ACCOUNTS("Accounts", Icons.Default.Person),
    TOTALS("Totals", Icons.AutoMirrored.Filled.List),
    VIEWS("Views", Icons.Default.Menu),
    SETTINGS("Settings", Icons.Default.Settings),
}

/** Keeps a screen without a top app bar clear of the status bar and display cutout. */
@Composable
private fun Inset(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
        content()
    }
}

/** A bottom bar on phones and the cover screen, a navigation rail when unfolded or on tablets. */
@Composable
fun MuledumpApp(vm: MuledumpViewModel) {
    val game by vm.game.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val totals by vm.totals.collectAsStateWithLifecycle()

    var destination by rememberSaveable { mutableStateOf(Destination.ACCOUNTS) }
    var openItem by remember { mutableStateOf<ItemEntry?>(null) }
    var lastItem by remember { mutableStateOf<ItemEntry?>(null) }
    //  editing: null = closed, "" = new account, otherwise the account id
    var editing by rememberSaveable { mutableStateOf<String?>(null) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val g = game
        if (g == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Surface
        }
        val env = remember(g) {
            ItemEnv(g, vm.sprites) { item ->
                openItem = item
                lastItem = item
            }
        }
        CompositionLocalProvider(LocalItemEnv provides env) {
            Box(Modifier.fillMaxSize()) {
                NavigationSuiteScaffold(
                    navigationSuiteItems = {
                        Destination.entries.forEach { d ->
                            item(
                                selected = destination == d,
                                onClick = { destination = d },
                                icon = { Icon(d.icon, contentDescription = null) },
                                label = { Text(d.label) },
                            )
                        }
                    },
                ) {
                    when (destination) {
                        Destination.ACCOUNTS -> AccountsScreen(
                            accounts = accounts,
                            settings = settings,
                            onRefresh = vm::refresh,
                            onRefreshAll = vm::refreshAll,
                            onEdit = { editing = it ?: "" },
                        )
                        Destination.TOTALS -> Inset { TotalsScreen(g, totals, settings, vm::updateSettings) }
                        Destination.VIEWS -> Inset { ViewsScreen(ViewData(g, accounts, totals, settings)) }
                        Destination.SETTINGS -> Inset { SettingsScreen(g, settings, vm::updateSettings) }
                    }
                }

                FoldAwareOverlay(visible = openItem != null, onDismiss = { openItem = null }) {
                    lastItem?.let { item -> ItemDetail(item, totals[item.id]) { openItem = null } }
                }

                val editId = editing
                FoldAwareOverlay(visible = editId != null, onDismiss = { editing = null }) {
                    if (editId != null) {
                        val account = accounts.firstOrNull { it.saved.id == editId }
                        AccountEditor(
                            account = account,
                            onSave = { email, password, label, enabled ->
                                vm.saveAccount(account?.saved?.id, email, password, label, enabled)
                                editing = null
                            },
                            onDelete = {
                                account?.let { vm.deleteAccount(it.saved.id) }
                                editing = null
                            },
                            onMove = { delta -> account?.let { vm.moveAccount(it.saved.id, delta) } },
                            onCancel = { editing = null },
                        )
                    }
                }
            }
        }
    }
}
