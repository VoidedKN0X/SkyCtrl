package com.vknxworks.skyctrl.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WidgetLooksTest {
    @get:Rule val tmp = TemporaryFolder()
    private val dir get() = File(tmp.root, "widgets")
    private val other = WidgetLook(
        card = true, strength = 35, text = TextColour.Black, shadow = false, size = WidgetSize.Large, weight = ClockWeight.Bold, coloured = false,
        date = false, place = false, condition = false, range = false, hours = false, refresh = false,
    )

    @Test fun withoutAFileItIsTransparentAndShowsEverything() {
        val d = WidgetLooks(dir).read(7)
        assertEquals(WidgetLook(), d)
        assertFalse(d.card)
        assertEquals(TextColour.Auto, d.text)
    }

    @Test fun everyOptionIsKept() {
        assertTrue(WidgetLooks(dir).write(7, other))
        assertEquals(other, WidgetLooks(dir).read(7))
        assertEquals(WidgetLook(), WidgetLooks(dir).read(8))
        assertEquals(listOf("7.json"), dir.list()!!.toList())
    }

    @Test fun aFileThatCantBeReadGivesTheDefaults() {
        dir.mkdirs()
        for (bad in listOf("", "{", "[]", "null", "\u0000\u0001", "{\"card\":\"yes\",\"strength\":\"x\",\"text\":3,\"size\":\"Huge\",\"date\":null}", "x".repeat(20_000))) {
            File(dir, "7.json").writeText(bad)
            assertEquals(bad.take(20), WidgetLook(), WidgetLooks(dir).read(7))
        }
        File(dir, "7.json").writeText("{\"card\":true,\"strength\":900,\"later\":1}")
        assertEquals(WidgetLook(card = true, strength = 100), WidgetLooks(dir).read(7))
    }

    @Test fun aWidgetTakenAwayTakesItsFileAlong() {
        val l = WidgetLooks(dir)
        l.write(7, other)
        l.write(8, other)
        l.delete(intArrayOf(7, 9))
        assertEquals(listOf("8.json"), dir.list()!!.toList())
    }

    @Test fun newNumbersAfterARestoreEvenWhenTheyOverlap() {
        val l = WidgetLooks(dir)
        val a = WidgetLook(strength = 11)
        val b = WidgetLook(strength = 22)
        l.write(1, a)
        l.write(2, b)
        l.move(intArrayOf(1, 2, 3), intArrayOf(2, 5, 1))
        assertEquals(a, l.read(2))
        assertEquals(b, l.read(5))
        assertEquals(WidgetLook(), l.read(1))
        assertEquals(setOf("2.json", "5.json"), dir.list()!!.toSet())
    }

    @Test fun aFailedSaveIsSaidAndLeavesTheOldOptions() {
        val file = tmp.newFile("notafolder")
        assertFalse(WidgetLooks(file).write(7, other))
        assertEquals(WidgetLook(), WidgetLooks(file).read(7))
    }
}
