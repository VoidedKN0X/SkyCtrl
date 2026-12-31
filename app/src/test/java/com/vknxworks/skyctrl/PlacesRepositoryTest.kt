package com.vknxworks.skyctrl

import com.vknxworks.skyctrl.data.crypto.DataKeyStore
import com.vknxworks.skyctrl.data.crypto.KeyWrapper
import com.vknxworks.skyctrl.data.crypto.SealedStore
import com.vknxworks.skyctrl.data.places.Place
import com.vknxworks.skyctrl.data.places.PlacesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files

/** Your places when the phone's secure storage doesn't give the key: never replaced, never saved unencrypted. */
class PlacesRepositoryTest {
    private class Hardware : KeyWrapper {
        var made = 0
        val dead = HashSet<Int>()
        var busy = false
        override fun wrap(plain: ByteArray): ByteArray = if (busy) error("busy") else byteArrayOf((++made).toByte()) + plain
        override fun unwrap(wrapped: ByteArray): ByteArray = if (busy || wrapped[0].toInt() in dead) error("no") else wrapped.drop(1).toByteArray()
        override fun isBusy(error: Throwable) = busy
        fun allDead() { dead += 1..made }
    }

    private lateinit var dir: File
    private val hw = Hardware()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var notSaved = 0

    @Before fun setUp() { dir = Files.createTempDirectory("sky").toFile() }
    @After fun tearDown() { scope.cancel(); dir.deleteRecursively() }

    private suspend fun start() = PlacesRepository(dir, DataKeyStore(dir, hw), scope, { notSaved++ }, emptyList()).also { it.load() }
    /** Every file with what is in it. Only the .tmp of a save that is still going on may be gone before it is read (and the next one there already). */
    private fun files() = dir.listFiles()!!.filterNot { it.isDirectory }.mapNotNull { f ->
        try {
            f.name to f.readBytes().toList()
        } catch (e: IOException) {
            if (f.name.endsWith(".tmp")) null else throw e
        }
    }.toMap()
    private fun PlacesRepository.names() = places.value.places.map { it.id }
    private suspend fun until(what: () -> Boolean) = withTimeout(5_000) { while (!what()) delay(5) }
    private suspend fun add(vararg ids: String): PlacesRepository {
        val r = start()
        for (id in ids) {
            val before = files()["places.json"]
            r.update { it.add(Place(id = id, name = id)) }
            until { files()["places.json"].let { it != null && it != before } }
        }
        return r
    }

    @Test fun aBackupWaitsForThePlacesAndIsNeverMadeWithoutThem() = runBlocking {
        add("a", "b")
        // Not loaded yet: it waits for them.
        val fresh = PlacesRepository(dir, DataKeyStore(dir, hw), scope, {}, emptyList())
        assertEquals(listOf("a", "b"), fresh.known()?.places?.map { it.id })
        hw.busy = true
        val r = start()
        assertEquals(null, r.known())
        hw.busy = false
        assertTrue(r.retry())
        assertEquals(listOf("a", "b"), r.known()?.places?.map { it.id })
    }

    @Test fun aLostOrBusyKeyChangesNothing() = runBlocking {
        add("a", "b")
        val before = files()
        for (busy in listOf(true, false)) {
            hw.busy = busy
            if (!busy) hw.allDead()
            val r = start()
            assertTrue(r.unreadable.value)
            r.update { it.add(Place(id = "x")) }
            assertEquals(emptyList<String>(), r.names())
            delay(30)
            assertEquals(before, files())
        }
        hw.dead.clear()
        assertEquals(listOf("a", "b"), start().names())
    }

    @Test fun itOpensInTheSameRunOnceTheKeyAnswers() = runBlocking {
        add("a")
        hw.busy = true
        val r = start()
        hw.busy = false
        assertTrue(r.retry())
        assertEquals(listOf("a"), r.names())
    }

    @Test fun startingEmptyTwiceKeepsBothAndAllOfThemComeBack() = runBlocking {
        add("a", "b")
        hw.allDead()
        assertTrue(start().startEmpty())
        assertEquals(listOf("c"), add("c").names())
        hw.allDead()
        assertTrue(start().startEmpty())
        val r = add("b", "d")
        assertEquals(2, dir.list()!!.count { it.startsWith("places.json.unreadable-") })
        // The last place removed: what is kept aside stays.
        r.update { it.remove("b") }
        r.update { it.remove("d") }
        delay(100)
        assertEquals(2, dir.list()!!.count { it.startsWith("places.json.unreadable-") })
        assertFalse(start().unreadable.value)
        hw.dead.clear()
        val back = start()
        assertEquals(setOf("a", "b", "c"), back.names().toSet())
        assertEquals(0, dir.list()!!.count { it.startsWith("places.json.unreadable") })
        assertEquals("saved", back.names(), start().names())
    }

    @Test fun whatAnEarlierVersionMovedAsideIsSaidAndComesBack() = runBlocking {
        add("a")
        assertTrue(File(dir, "places.json").renameTo(File(dir, "places.json.unreadable")))
        hw.busy = true
        assertTrue(start().unreadable.value)
        hw.busy = false
        assertEquals(listOf("a"), start().names())
        // Also beside places added since.
        assertTrue(File(dir, "places.json").renameTo(File(dir, "places.json.unreadable.123")))
        assertFalse(File(dir, "places.json").exists())
        val r = start()
        assertEquals(listOf("a"), r.names())
        assertTrue(File(dir, "places.json").exists())
    }

    @Test fun neverSavedUnencrypted() = runBlocking {
        add("a")
        assertEquals("SKYCTRL-REST1", String(File(dir, "places.json").readBytes().copyOf(13)))
        dir.listFiles()!!.forEach { it.delete() }
        hw.busy = true
        val r = start()
        r.update { it.add(Place(id = "x", name = "x")) }
        until { notSaved == 1 }
        assertEquals(emptyMap<String, Any>(), files())
    }

    @Test fun theFirstPlaceIsSavedWithALostKeyAndNothingStored() = runBlocking {
        add("a")
        File(dir, "places.json").delete()
        hw.allDead()
        assertFalse(start().unreadable.value)
        add("b")
        assertEquals(0, notSaved)
        assertEquals(listOf("b"), start().names())
    }

    @Test fun aForecastSavedWhileTheKeyIsLostDoesNotShutOutThePlaces() = runBlocking {
        add("a")
        hw.allDead()
        assertTrue(SealedStore(File(dir, "forecast.json"), DataKeyStore(dir, hw)).write("x".toByteArray()))
        assertTrue(start().unreadable.value)
        hw.dead.clear()
        assertEquals(listOf("a"), start().names())
    }

    /** The places as 0.3.1 could write them without a key. */
    private suspend fun plain(vararg ids: String) {
        val r = add(*ids)
        val text = kotlinx.serialization.json.Json { encodeDefaults = true; explicitNulls = false }
            .encodeToString(com.vknxworks.skyctrl.data.places.Places.serializer(), r.places.value)
        File(dir, "places.json").writeText(text)
    }

    private fun sealed() = String(File(dir, "places.json").readBytes().copyOf(13)) == "SKYCTRL-REST1"

    @Test fun aReadableListIsEncryptedAsSoonAsItIsOpened() = runBlocking {
        plain("a", "b")
        assertFalse(sealed())
        assertEquals(listOf("a", "b"), start().names())
        assertTrue(sealed())
        assertEquals(listOf("a", "b"), start().names())
    }

    @Test fun aReadableListStaysAsItIsWhileTheKeyIsBusy() = runBlocking {
        plain("a")
        val before = files()
        hw.busy = true
        val r = start()
        assertEquals(listOf("a"), r.names())
        assertFalse(r.unreadable.value)
        assertEquals(before, files())
        hw.busy = false
        start()
        assertTrue(sealed())
    }

    @Test fun aReadableListIsEncryptedWithANewKeyWhenTheOldOneIsLost() = runBlocking {
        plain("a")
        hw.allDead()
        assertEquals(listOf("a"), start().names())
        assertTrue(sealed())
        assertEquals(listOf("a"), start().names())
    }

    @Test fun changesBeforeTheFirstReadingJoinTheSavedPlaces() = runBlocking {
        add("a", "b")
        // Which comes first differs, so many times, each in a folder of its own.
        repeat(400) { n ->
            val own = File(dir, "run$n").apply { mkdirs() }
            dir.listFiles()!!.filter { it.isFile }.forEach { it.copyTo(File(own, it.name)) }
            val r = PlacesRepository(own, DataKeyStore(own, hw), scope, { notSaved++ }, emptyList())
            r.update { it.add(Place(id = "c", name = "c")) }
            r.update { it.remove("c") }
            r.update { it.add(Place(id = "d", name = "d")) }
            until { "d" in r.names() }
            assertEquals(listOf("a", "b", "d"), r.names())
            until { runBlocking { PlacesRepository(own, DataKeyStore(own, hw), scope, {}, emptyList()).known() }?.places?.map { it.id } == listOf("a", "b", "d") }
        }
        assertEquals(0, notSaved)
    }

    @Test fun aChangeBeforeTheFirstReadingChangesNothingWhenThePlacesCannotBeOpened() = runBlocking {
        add("a")
        val before = files()
        hw.busy = true
        val r = PlacesRepository(dir, DataKeyStore(dir, hw), scope, { notSaved++ }, emptyList())
        r.update { it.add(Place(id = "x", name = "x")) }
        until { r.ready.value }
        delay(100)
        assertTrue(r.unreadable.value)
        assertEquals(emptyList<String>(), r.names())
        assertEquals(before, files())
    }
}
