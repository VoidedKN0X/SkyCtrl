package com.vknxworks.skyctrl.data.places

import com.vknxworks.skyctrl.data.crypto.DataKeyStore
import com.vknxworks.skyctrl.data.crypto.SealedStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Your places, in your order, with "Current location" at the top while you let SkyCtrl use where you are. Kept in
 * `places.json` in SkyCtrl's private storage, encrypted at rest (it holds where you live, most likely).
 */
class PlacesRepository(dir: File, keys: DataKeyStore, private val scope: CoroutineScope) {
    private val store = SealedStore(File(dir, "places.json"), keys)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }
    private val lock = Mutex()

    private val _places = MutableStateFlow(Places())
    val places: StateFlow<Places> = _places.asStateFlow()

    private val _ready = MutableStateFlow(false)

    /** True once the saved places have been read. */
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) { load() }
    }

    /** Reads the file once (also from the background check, which may run before anything else). */
    suspend fun load() {
        lock.withLock {
            if (_ready.value) return
            val p = store.read()?.let { runCatching { json.decodeFromString(Places.serializer(), String(it, Charsets.UTF_8)) }.getOrNull() }
            if (p != null) _places.value = p.normalized()
            _ready.value = true
        }
    }

    fun find(id: String): Place? = _places.value.find(id)

    /** Changes the places with [f] and saves them. */
    fun update(f: (Places) -> Places): Places {
        val next = synchronized(this) {
            val n = f(_places.value).normalized()
            _places.value = n
            n
        }
        scope.launch(Dispatchers.IO) {
            lock.withLock {
                val cur = _places.value
                if (cur.places.isEmpty()) store.delete() else store.write(json.encodeToString(Places.serializer(), cur).toByteArray(Charsets.UTF_8))
            }
        }
        return next
    }

    fun select(id: String) = update { it.copy(selected = id) }
}
