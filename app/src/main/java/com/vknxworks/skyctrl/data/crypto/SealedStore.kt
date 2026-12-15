package com.vknxworks.skyctrl.data.crypto

import java.io.File

/**
 * One small file in SkyCtrl's private storage, encrypted at rest with the app's data key ([DataKeyStore],
 * [SealedFile]): your places, the kept forecasts, the background check's notes.
 *
 * A sealed file that can't be opened (the key in the phone's secure storage is gone, or the file is damaged) is
 * never overwritten: it is moved aside as `<name>.unreadable` and a new one starts. Call from a background thread.
 */
class SealedStore(private val file: File, private val keys: DataKeyStore) {
    private val tmp = File(file.parentFile, file.name + ".tmp")

    /** The file's contents, or null when there is none (or it couldn't be opened: then it was moved aside). */
    @Synchronized
    fun read(): ByteArray? {
        if (!file.exists()) return null
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
        if (!SealedFile.isSealed(bytes)) return bytes
        val key = keys.get(create = false)
        val plain = key?.let { runCatching { SealedFile.open(it, bytes) }.getOrNull() }
        if (plain == null) {
            runCatching {
                var aside = File(file.parentFile, file.name + ".unreadable")
                if (aside.exists()) aside = File(file.parentFile, file.name + ".unreadable." + System.currentTimeMillis())
                file.renameTo(aside)
            }
            return null
        }
        return plain
    }

    /** Replaces the file in one step with [plain], sealed. */
    @Synchronized
    fun write(plain: ByteArray): Boolean = runCatching {
        file.parentFile?.mkdirs()
        val sealed = keys.get(create = true)?.let { SealedFile.sealChecked(it, plain) }
        SealedFile.writeAtomic(file, tmp, sealed ?: plain)
        true
    }.getOrDefault(false)

    @Synchronized
    fun delete() {
        file.delete()
        tmp.delete()
        file.parentFile?.listFiles()?.filter { it.name.startsWith(file.name + ".unreadable") }?.forEach { it.delete() }
    }
}
