package com.vknxworks.skyctrl.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetFitTest {
    /** Letters a little over half as wide as tall, as in the phone's font; [grow]: the phone's text size. */
    private class Ruler(private val grow: Float = 1f) : WidgetMeasure {
        override fun clock(size: Float) = size * 2.5f
        override fun date(pattern: Int, size: Float) = listOf("Donnerstag, 24. September", "Mi., 24. Sept.", "24. Sept.")[pattern].length * size * 0.52f
        override fun text(s: String, size: Float, bold: Boolean) = s.length * size * if (bold) 0.58f else 0.52f
        override fun lineDp(sp: Float) = sp * grow
    }

    private val full = WidgetWords("12°", "Cloudy", "Ghent", "14° / 3°")
    private val german = WidgetWords("-12°", "Gefrierender Nieselregen", "Garmisch-Partenkirchen", "-10° / -18°")

    /** What is chosen really fits: across and down, and every word whole. */
    private fun check(f: ClockFit, width: Float, height: Float, w: WidgetWords, m: WidgetMeasure) {
        val left = maxOf(m.clock(f.clock), if (f.date >= 0) m.date(f.date, m.lineDp(f.dateSp)) else 0f)
        val room = width - left - WidgetFit.GAP
        val size = m.lineDp(f.lineSp)
        assertTrue("now", f.icon + WidgetFit.ICON_GAP + m.text(w.temp, f.temp) <= room + 0.01f)
        var tall = maxOf(f.icon, f.temp * 1.2f)
        if (f.condition) { val n = WidgetFit.lines(w.condition!!, room, size, m); assertTrue("condition", n <= 2); tall += n * size * 1.32f }
        if (f.place) { assertTrue("place", m.text(w.place!!, size) <= room); tall += size * 1.32f }
        if (f.range) { assertTrue("range", m.text(w.range!!, size) <= room); tall += size * 1.32f }
        assertTrue("height", tall <= height + 0.01f)
        assertTrue("left", f.clock * 1.2f + (if (f.date >= 0) m.lineDp(f.dateSp) * 1.32f else 0f) <= height + 0.01f)
    }

    @Test fun roomForEverythingShowsEverything() {
        val f = WidgetFit.clock(330f, 110f, 1f, full, true, Ruler())
        assertTrue(f.condition && f.place && f.range)
        assertEquals(0, f.date)
        assertTrue(f.clock >= 44f)
        // Less wide: a shorter date rather than a line less.
        val g = WidgetFit.clock(240f, 110f, 1f, full, true, Ruler())
        assertTrue(g.condition && g.place && g.range && g.date > 0)
    }

    @Test fun nothingIsCutAtAnySizeTextSizeOrChoice() {
        for (grow in listOf(1f, 1.3f, 2f)) for (factor in WidgetSize.entries) for (words in listOf(full, german)) for (date in listOf(true, false))
            for (width in 172..400 step 12) for (height in 42..260 step 9) {
                val m = Ruler(grow)
                val f = WidgetFit.clock(width.toFloat(), height.toFloat(), factor.factor, words, date, m)
                check(f, width.toFloat(), height.toFloat(), words, m)
                assertTrue("time", f.clock >= 7f)
                assertTrue("temperature", f.temp >= 10f)
            }
    }

    @Test fun theLessImportantLineGoesFirst() {
        for (height in 42..200 step 3) {
            val f = WidgetFit.clock(300f, height.toFloat(), 1f, full, true, Ruler())
            if (f.range) assertTrue(f.place)
            if (f.place) assertTrue(f.condition)
        }
        // A place that is far too long doesn't take the condition with it.
        val f = WidgetFit.clock(172f, 110f, 1f, german, true, Ruler())
        assertTrue(f.condition)
        assertFalse(f.place)
        // Nor the high and low, where those do have room.
        val g = WidgetFit.clock(250f, 140f, 1f, german.copy(condition = "Nebel"), true, Ruler())
        assertTrue(g.condition && g.range)
        assertFalse(g.place)
    }

    @Test fun smallIsSmallerAtEverySize() {
        for (width in 172..400 step 12) for (height in 42..260 step 9) {
            fun at(s: WidgetSize) = WidgetFit.clock(width.toFloat(), height.toFloat(), s.factor, full, true, Ruler())
            val small = at(WidgetSize.Small)
            val normal = at(WidgetSize.Normal)
            assertTrue("$width x $height", small.clock < normal.clock && small.temp < normal.temp)
        }
    }

    @Test fun whatIsSwitchedOffStaysAway() {
        val f = WidgetFit.clock(330f, 160f, 1f, WidgetWords("12°"), false, Ruler())
        assertEquals(-1, f.date)
        assertFalse(f.condition || f.place || f.range)
        val w = WidgetFit.weather(300f, 250f, 1f, WidgetWords("12°"), null, false, Ruler())
        assertFalse(w.condition || w.place || w.range || w.refresh)
        assertEquals(0, w.hours)
    }

    @Test fun aSentenceIsWholeBesideTheTime() {
        val m = Ruler()
        val s = "Deine Orte lassen sich nicht öffnen. Tippe, um SkyCtrl zu öffnen."
        val f = WidgetFit.clockAndSentence(310f, 102f, 1f, s, true, m)
        val room = 310f - maxOf(m.clock(f.clock), if (f.date >= 0) m.date(f.date, f.dateSp) else 0f) - WidgetFit.GAP
        assertTrue(WidgetFit.lines(s, room, 13f, m) <= WidgetFit.maxLines(102f, 13f, m))
    }

    @Test fun theWeatherWidgetGrowsWithItsRoom() {
        val m = Ruler()
        val hour = "23:00" to "-12°"
        val low = WidgetFit.weather(300f, 50f, 1f, full, hour, true, m)
        assertTrue(low.condition && low.place)
        assertEquals(0, low.hours)
        assertFalse(low.refresh)
        val tall = WidgetFit.weather(300f, 200f, 1f, full, hour, true, m)
        assertEquals(WidgetWeather.HOURS, tall.hours)
        assertTrue(tall.refresh && !tall.under)
        val narrow = WidgetFit.weather(102f, 180f, 1f, german, hour, true, m)
        assertTrue(narrow.condition && narrow.under)
    }

    @Test fun wordsAreCountedInWholeLines() {
        val m = Ruler()
        assertEquals(1, WidgetFit.lines("ab cd", 30f, 10f, m))
        assertEquals(2, WidgetFit.lines("ab cd", 20f, 10f, m))
        assertEquals(99, WidgetFit.lines("abcdefgh", 20f, 10f, m))
    }
}
