package com.vknxworks.skyctrl.data.places

import com.vknxworks.skyctrl.data.crypto.DataKeyStore
import com.vknxworks.skyctrl.data.crypto.Found
import com.vknxworks.skyctrl.data.crypto.SealedStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Your places, in your order, with "Current location" at the top while you let SkyCtrl use where you are. Kept in
 * `places.json` in SkyCtrl's private storage, encrypted at rest (it holds where you live, most likely).
 *
 * When they can't be opened (the phone's secure storage doesn't answer, or lost the key in a system update) nothing
 * changes: [unreadable] says so, nothing can be added or saved, and it is tried again. Only [startEmpty], your own
 * choice, keeps the file aside and starts a new list; the old places join it if they ever open again.
 */
class PlacesRepository(
    dir: File,
    private val keys: DataKeyStore,
    private val scope: CoroutineScope,
    /** Told when a change couldn't be saved (it lasts until the app stops). */
    private val onNotSaved: () -> Unit = {},
    private val retries: List<Long> = listOf(300L, 1_000L, 4_000L, 15_000L, 60_000L, 300_000L),
) {
    private val store = SealedStore(File(dir, "places.json"), keys)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }
    private val lock = Mutex()

    private val _places = MutableStateFlow(Places())
    val places: StateFlow<Places> = _places.asStateFlow()

    private val _ready = MutableStateFlow(false)

    /** True once the saved places have been read, or couldn't be ([unreadable]). */
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val _unreadable = MutableStateFlow(false)

    /** There are saved places, and they can't be opened. */
    val unreadable: StateFlow<Boolean> = _unreadable.asStateFlow()

    private val _mayStartEmpty = MutableStateFlow(false)

    /** [unreadable], and not only because the phone's secure storage is busy; or it still was after "Try again". */
    val mayStartEmpty: StateFlow<Boolean> = _mayStartEmpty.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) {
            load()
            for (pause in retries) {
                if (!_unreadable.value) break
                delay(pause)
                load()
            }
        }
    }

    /**
     * Reads the file once (also from the background check, which may run before anything else), and once more at every
     * call while it can't be opened.
     */
    suspend fun load() {
        lock.withLock {
            if (_ready.value && !_unreadable.value) return
            val found = if (store.exists) store.read() else null
            val own = found?.let(::open)
            // Earlier versions moved what they couldn't open aside by themselves, and started without places.
            val waiting = !store.exists && store.asides().keys.any { !it.startsWith("-") }
            val older = store.asides().mapNotNull { (_, f) -> open(store.read(f))?.let { f to it } }
            if (store.exists && own == null || waiting && older.isEmpty()) {
                if (keys.state != DataKeyStore.State.BUSY) _mayStartEmpty.value = true
                synchronized(this) {
                    _unreadable.value = true
                    _ready.value = true
                }
                return
            }
            val all = older.fold(own ?: Places()) { now, (_, more) -> now.with(more) }
            _places.value = all.normalized()
            // 0.3.1 could write them unencrypted: encrypted as soon as there is a key. Without one it is tried at the next start.
            val saved = (older.isNotEmpty() || found?.plain == true) && save(_places.value)
            if (saved && _places.value.holds(older.map { it.second })) older.forEach { (f, _) -> f.delete() }
            _unreadable.value = false
            _mayStartEmpty.value = false
            synchronized(this) { _ready.value = true }
        }
    }

    private fun open(found: Found): Places? =
        found.bytes?.let { runCatching { json.decodeFromString(Places.serializer(), String(it, Charsets.UTF_8)) }.getOrNull() }

    private fun save(p: Places) = store.write(json.encodeToString(Places.serializer(), p).toByteArray(Charsets.UTF_8))

    /** "Try again". True when the places are there. */
    suspend fun retry(): Boolean {
        keys.reset()
        load()
        if (_unreadable.value) _mayStartEmpty.value = true
        return !_unreadable.value
    }

    /** Your choice when the places can't be opened: keeps them aside and starts a new list. False: nothing changed. */
    suspend fun startEmpty(): Boolean = withContext(Dispatchers.IO) {
        lock.withLock {
            if (!_unreadable.value) return@withLock true
            var time = System.currentTimeMillis()
            fun end() = "-$time".also { time++ }
            while (store.asides().keys.any { it.startsWith("-") && it.drop(1).toLongOrNull().let { t -> t != null && t >= time } }) time++
            if (keys.startNew() == null || store.asides().any { (e, f) -> !e.startsWith("-") && !store.setAside(end(), f) } || !store.setAside(end())) {
                return@withLock false
            }
            _places.value = Places()
            _unreadable.value = false
            _mayStartEmpty.value = false
            true
        }
    }

    /** The places once they were read, or null while they can't be opened: for a backup that would look whole without them. */
    suspend fun known(): Places? {
        _ready.first { it }
        return lock.withLock { if (_unreadable.value) null else _places.value }
    }

    fun find(id: String): Place? = _places.value.find(id)

    /** Changes asked for before the places were read, in order. */
    private val early = ArrayList<(Places) -> Places>()

    /**
     * Changes the places with [f] and saves them. Nothing changes while they can't be opened. Asked for before they were
     * read, it is done right after that: it would replace the saved places otherwise. While such changes wait, later ones
     * wait behind them.
     */
    fun update(f: (Places) -> Places): Places {
        val next = synchronized(this) {
            if (_unreadable.value) return _places.value
            if (!_ready.value || early.isNotEmpty()) {
                early += f
                if (early.size == 1) scope.launch(Dispatchers.IO) { afterLoading() }
                return _places.value
            }
            change(f)
        }
        saveSoon()
        return next
    }

    private fun change(f: (Places) -> Places): Places = f(_places.value).normalized().also { _places.value = it }

    private fun saveSoon() {
        scope.launch(Dispatchers.IO) {
            if (!lock.withLock { _unreadable.value || save(_places.value) }) onNotSaved()
        }
    }

    private suspend fun afterLoading() {
        load()
        synchronized(this) {
            val all = early.toList()
            early.clear()
            if (_unreadable.value) return
            change { all.fold(it) { now, f -> f(now) } }
        }
        saveSoon()
    }

    fun select(id: String) = update { it.copy(selected = id) }
}
