package com.vknxworks.skyctrl.data.crypto

import java.io.File

/**
 * What reading a sealed file gave: [bytes], or nothing because there is no file, or (then [shut]) because it can't be
 * opened. [plain]: it is not encrypted, 0.3.1 could write it like that.
 */
class Found(val bytes: ByteArray?, val shut: Boolean = false, val plain: Boolean = false)

/**
 * One small file in SkyCtrl's private storage, encrypted at rest with the app's data key ([DataKeyStore],
 * [SealedFile]): your places, the kept forecasts, the background check's notes.
 *
 * Nothing is ever written unencrypted, and a file that can't be opened is never moved or deleted by itself. Whoever
 * uses this decides whether it may be written over: a forecast can be fetched again, your places can't. Call from a
 * background thread.
 */
class SealedStore(private val file: File, private val keys: DataKeyStore) {
    private val tmp = File(file.parentFile, file.name + ".tmp")
    val exists get() = file.exists()

    /** The contents of [from]: the file itself, or one kept aside. Older data keys are tried too. */
    @Synchronized
    fun read(from: File = file): Found {
        if (!from.exists()) return Found(null)
        val bytes = runCatching { from.readBytes() }.getOrNull() ?: return Found(null, shut = true)
        if (!SealedFile.isSealed(bytes)) return Found(bytes, plain = true)
        keys.get(create = false)?.let { key -> runCatching { SealedFile.open(key, bytes) }.onSuccess { return Found(it) } }
        // Also for the file itself: a forecast saved while the key was lost made a new one, and the old may come back.
        for (key in keys.older()) runCatching { SealedFile.open(key, bytes) }.onSuccess { return Found(it) }
        return Found(null, shut = true)
    }

    /** Replaces the file in one step with [plain], sealed. False: nothing was written. */
    @Synchronized
    fun write(plain: ByteArray): Boolean = runCatching {
        file.parentFile?.mkdirs()
        val sealed = keyToSave()?.let { SealedFile.sealChecked(it, plain) } ?: return false
        SealedFile.writeAtomic(file, tmp, sealed)
        true
    }.getOrDefault(false)

    /** A lost key makes way for a new one, and is kept: otherwise nothing could be saved any more. A busy one doesn't. */
    private fun keyToSave(): ByteArray? =
        keys.get(create = true) ?: if (keys.state == DataKeyStore.State.LOST) keys.startNew() else null

    /** The files kept aside, by what their name ends in; "" (or "." and a time) are the ones earlier versions made. */
    fun asides(): Map<String, File> = file.parentFile?.listFiles().orEmpty().filter { it.name.startsWith(file.name + ASIDE) }
        .associateBy { it.name.removePrefix(file.name + ASIDE) }

    fun setAside(end: String, from: File = file): Boolean = !from.exists() || from.renameTo(File(file.path + ASIDE + end))

    @Synchronized
    fun delete() {
        file.delete()
        tmp.delete()
    }

    private companion object {
        const val ASIDE = ".unreadable"
    }
}
