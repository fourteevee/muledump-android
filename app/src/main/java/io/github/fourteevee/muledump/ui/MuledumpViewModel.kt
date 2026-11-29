package io.github.fourteevee.muledump.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.fourteevee.muledump.data.AccountData
import io.github.fourteevee.muledump.data.AccountStore
import io.github.fourteevee.muledump.data.CharListCache
import io.github.fourteevee.muledump.data.CharListParser
import io.github.fourteevee.muledump.data.GameData
import io.github.fourteevee.muledump.data.ItemTotal
import io.github.fourteevee.muledump.data.RealmApi
import io.github.fourteevee.muledump.data.RealmError
import io.github.fourteevee.muledump.data.SavedAccount
import io.github.fourteevee.muledump.data.Source
import io.github.fourteevee.muledump.data.Sprites
import io.github.fourteevee.muledump.data.Totals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.IOException

data class AccountUi(
    val saved: SavedAccount,
    val data: AccountData? = null,
    val updated: Long? = null,
    val loading: Boolean = false,
    val error: String? = null,
) {
    val title: String get() = saved.label.ifBlank { data?.name?.ifBlank { null } ?: saved.email }
}

data class Settings(
    val includeSeasonal: Boolean = true,
    val totalsSources: Set<Source> = Source.entries.toSet(),
)

class MuledumpViewModel(app: Application) : AndroidViewModel(app) {

    private val store = AccountStore(app)
    private val cache = CharListCache(app)
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val api by lazy { RealmApi(store.clientToken()) }
    private val requests = Semaphore(2)

    val sprites = Sprites(app.assets)

    private val _game = MutableStateFlow<GameData?>(null)
    val game: StateFlow<GameData?> = _game.asStateFlow()

    private val _accounts = MutableStateFlow<List<AccountUi>>(emptyList())
    val accounts: StateFlow<List<AccountUi>> = _accounts.asStateFlow()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    /** item totals over enabled accounts, recomputed off the main thread */
    val totals: StateFlow<Map<Int, ItemTotal>> = combine(_accounts, _settings) { accounts, settings ->
        Totals.compute(
            accounts.filter { it.saved.enabled && it.data != null }.map { it.title to it.data!! },
            settings.totalsSources,
            settings.includeSeasonal,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            _game.value = app.assets.open("data/constants.js").use { c ->
                app.assets.open("data/stsets.js").use { s -> GameData.load(c, s) }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            _accounts.value = store.load().map { saved ->
                val cached = cache.read(saved.id)
                val data = cached?.let { runCatching { CharListParser.parse(it.first) }.getOrNull() }
                AccountUi(saved, data, if (data != null) cached.second else null)
            }
        }
    }

    fun refresh(id: String) {
        val account = _accounts.value.firstOrNull { it.saved.id == id } ?: return
        if (account.loading) return
        setAccount(id) { it.copy(loading = true, error = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val result = requests.withPermit {
                runCatching {
                    val password = store.password(id) ?: throw RealmError("No saved password. Edit the account to add one.")
                    val xml = api.fetchCharList(account.saved.email, password)
                    val data = CharListParser.parse(xml)
                    cache.write(id, xml)
                    data
                }
            }
            result.fold(
                onSuccess = { data -> setAccount(id) { it.copy(data = data, updated = System.currentTimeMillis(), loading = false, error = null) } },
                onFailure = { e ->
                    val message = when (e) {
                        is RealmError -> e.message
                        is IOException -> "Couldn't reach RotMG: ${e.message ?: e.javaClass.simpleName}"
                        else -> e.message ?: e.javaClass.simpleName
                    }
                    setAccount(id) { it.copy(loading = false, error = message) }
                },
            )
        }
    }

    fun refreshAll() = _accounts.value.filter { it.saved.enabled }.forEach { refresh(it.saved.id) }

    fun saveAccount(existingId: String?, email: String, password: String?, label: String, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val id = existingId ?: store.newId()
            val previous = _accounts.value.firstOrNull { it.saved.id == id }
            val emailChanged = previous != null && previous.saved.email != email.trim()
            val saved = store.save(SavedAccount(id, email.trim(), label.trim(), enabled), password?.takeIf { it.isNotEmpty() })
            if (emailChanged) cache.delete(id)
            _accounts.update { list ->
                if (previous == null) list + AccountUi(saved)
                else list.map { if (it.saved.id == id) (if (emailChanged) AccountUi(saved) else it.copy(saved = saved)) else it }
            }
            withContext(Dispatchers.Main) {
                if (enabled && (previous == null || emailChanged || password != null)) refresh(id)
            }
        }
    }

    fun deleteAccount(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            store.delete(id)
            cache.delete(id)
            _accounts.update { list -> list.filterNot { it.saved.id == id } }
        }
    }

    fun moveAccount(id: String, delta: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            store.move(id, delta)
            _accounts.update { list ->
                val i = list.indexOfFirst { it.saved.id == id }
                val j = i + delta
                if (i < 0 || j !in list.indices) list else list.toMutableList().apply { add(j, removeAt(i)) }
            }
        }
    }

    fun updateSettings(transform: (Settings) -> Settings) {
        _settings.update(transform)
        val s = _settings.value
        prefs.edit()
            .putBoolean("includeSeasonal", s.includeSeasonal)
            .putStringSet("totalsSources", s.totalsSources.map { it.name }.toSet())
            .apply()
    }

    private fun loadSettings(): Settings {
        val sources = prefs.getStringSet("totalsSources", null)
            ?.mapNotNull { name -> Source.entries.firstOrNull { it.name == name } }?.toSet()
        return Settings(
            includeSeasonal = prefs.getBoolean("includeSeasonal", true),
            totalsSources = sources ?: Source.entries.toSet(),
        )
    }

    private fun setAccount(id: String, transform: (AccountUi) -> AccountUi) {
        _accounts.update { list -> list.map { if (it.saved.id == id) transform(it) else it } }
    }
}
