package com.vknxworks.skyctrl.widget

import kotlin.math.max
import kotlin.math.min

/** How wide texts are drawn, in dp. Text sizes here are in dp too; [lineDp] says how tall the phone's text size makes an sp size. */
interface WidgetMeasure {
    fun clock(size: Float): Float
    /** The widest date of the year in the date pattern number [pattern] (0 is the longest). */
    fun date(pattern: Int, size: Float): Float
    fun text(s: String, size: Float, bold: Boolean = false): Float
    fun lineDp(sp: Float): Float
}

/** The words a widget can show; null: switched off or not known. */
data class WidgetWords(val temp: String, val condition: String? = null, val place: String? = null, val range: String? = null)

/** What the clock widget shows at one size: the time and the temperature always, the rest as far as it fits whole. */
data class ClockFit(
    val clock: Float,
    val temp: Float,
    val icon: Float,
    /** The date pattern, or -1 for no date. */
    val date: Int,
    val condition: Boolean,
    val place: Boolean,
    val range: Boolean,
    /** Text sizes in sp. */
    val lineSp: Float,
    val dateSp: Float,
)

/** What the weather widget shows at one size. */
data class WeatherFit(
    val temp: Float,
    val icon: Float,
    val condition: Boolean,
    val place: Boolean,
    val range: Boolean,
    /** The words stand under the temperature, not beside it. */
    val under: Boolean,
    /** How many hours; 0 for no row. */
    val hours: Int,
    val refresh: Boolean,
    val lineSp: Float,
)

/**
 * Chooses what a widget shows by the room it has, so that nothing is cut: the less important line goes first (high and
 * low, then the place, then the condition), never the time or the temperature.
 */
object WidgetFit {
    /** Room around what is drawn, for the shadow. */
    const val EDGE = 4f
    /** Room between a card's edge and what is on it. */
    const val CARD_EDGE = 14f
    const val GAP = 12f
    const val ICON_GAP = 4f
    const val DATE_PATTERNS = 3
    const val HOUR_ICON = 26f
    const val FOOTER = 48f
    /** The refresh sign with the room around it, beside the line that says from when the forecast is. */
    const val REFRESH = 36f
    private const val LINE = 1.32f
    private const val TALL = 1.2f

    /** How many lines [s] takes in [width]; a word that doesn't fit counts as far too many. */
    fun lines(s: String, width: Float, size: Float, m: WidgetMeasure, bold: Boolean = false): Int {
        var n = 1
        var line = ""
        for (word in s.split(' ').filter { it.isNotEmpty() }) {
            if (m.text(word, size, bold) > width) return 99
            val next = if (line.isEmpty()) word else "$line $word"
            if (m.text(next, size, bold) <= width) line = next else {
                n++
                line = word
            }
        }
        return n
    }

    /** The lines that may show, best first. One that is too long by itself (a place's name) doesn't take the others with it. */
    private fun sets(w: WidgetWords): List<WidgetWords> = (7 downTo 0).map { n ->
        WidgetWords(w.temp, w.condition.takeIf { n and 4 != 0 }, w.place.takeIf { n and 2 != 0 }, w.range.takeIf { n and 1 != 0 })
    }.distinct()

    /** How far the time may shrink, against the largest that fits, to keep one line more. */
    private fun ratio(w: WidgetWords): Float = when (listOfNotNull(w.condition, w.place, w.range).size) {
        3 -> 0.8f
        2 -> 0.72f
        1 -> 0.6f
        else -> 1f
    }

    private val steps = (100 downTo 30 step 2).map { it / 100f }

    fun clock(width: Float, height: Float, factor: Float, words: WidgetWords, showDate: Boolean, m: WidgetMeasure): ClockFit {
        val fit = largest(width, height, factor, words, showDate, m)
        if (factor >= 1f) return fit
        // "Small" is also smaller than "Normal" where the width already kept that one from its full size.
        val normal = largest(width, height, 1f, words, showDate, m)
        return fit.copy(clock = min(fit.clock, normal.clock * factor), temp = min(fit.temp, normal.temp * factor), icon = min(fit.icon, normal.icon * factor))
    }

    private fun largest(width: Float, height: Float, factor: Float, words: WidgetWords, showDate: Boolean, m: WidgetMeasure): ClockFit {
        val clock = (height * 0.5f).coerceIn(30f, 72f) * factor
        val temp = (height * 0.28f).coerceIn(22f, 38f) * factor
        val lineSp = 13f * factor
        val dateSp = 14f * factor
        fun tempAt(k: Float) = temp * (0.4f + 0.6f * k)

        fun fits(k: Float, w: WidgetWords, date: Int): Boolean {
            val c = clock * k
            val t = tempAt(k)
            val icon = t * ICON
            val left = max(m.clock(c), if (date >= 0) m.date(date, m.lineDp(dateSp)) else 0f)
            val room = width - left - GAP
            if (c * TALL + (if (date >= 0) m.lineDp(dateSp) * LINE else 0f) > height) return false
            if (icon + ICON_GAP + m.text(w.temp, t) > room) return false
            val size = m.lineDp(lineSp)
            var n = 0
            if (w.condition != null) n += lines(w.condition, room, size, m).also { if (it > 2) return false }
            if (w.place != null) { if (m.text(w.place, size) > room) return false; n++ }
            if (w.range != null) { if (m.text(w.range, size) > room) return false; n++ }
            return max(icon, t * TALL) + n * size * LINE <= height
        }

        fun made(k: Float, w: WidgetWords, date: Int) =
            ClockFit(clock * k, tempAt(k), tempAt(k) * ICON, date, w.condition != null, w.place != null, w.range != null, lineSp, dateSp)

        val bareWords = WidgetWords(words.temp)
        // The largest time there is room for without any line; the shortest date with it, when there is one.
        val last = if (showDate) DATE_PATTERNS - 1 else -1
        var bare = steps.firstOrNull { fits(it, bareWords, last) }
        val without = steps.firstOrNull { fits(it, bareWords, -1) }
        // A date that would halve the time is left out.
        val dates = if (bare != null && (without == null || bare >= without * 0.55f)) (if (showDate) (0 until DATE_PATTERNS).toList() else listOf(-1)) else listOf(-1)
        if (dates == listOf(-1)) bare = without
        if (bare == null) return made(steps.last(), bareWords, -1)
        for (w in sets(words)) {
            val low = bare * ratio(w)
            val found = dates.mapNotNull { d -> steps.firstOrNull { it <= bare + 0.001f && it >= low - 0.001f && fits(it, w, d) }?.let { d to it } }
            // The longer date, unless it costs the time much of its size.
            val best = found.maxOfOrNull { it.second } ?: continue
            val (d, k) = found.first { it.second >= best * 0.9f }
            return made(k, w, d)
        }
        return made(bare, bareWords, dates.last())
    }

    /** The time beside a sentence ("Add a place in SkyCtrl"): as large as leaves the whole sentence room. */
    fun clockAndSentence(width: Float, height: Float, factor: Float, sentence: String, showDate: Boolean, m: WidgetMeasure): ClockFit {
        val clock = (height * 0.5f).coerceIn(30f, 72f) * factor
        val lineSp = 13f * factor
        val dateSp = 14f * factor
        val size = m.lineDp(lineSp)
        // With a date if there is any way, the longest one beside the largest time.
        for (dates in if (showDate) listOf(0 until DATE_PATTERNS, -1..-1) else listOf(-1..-1)) for (k in steps.filter { it >= 0.5f }) for (date in dates) {
            val left = max(m.clock(clock * k), if (date >= 0) m.date(date, m.lineDp(dateSp)) else 0f)
            if (clock * k * TALL + (if (date >= 0) m.lineDp(dateSp) * LINE else 0f) > height) continue
            if (lines(sentence, width - left - GAP, size, m) * size * LINE <= height) return ClockFit(clock * k, 0f, 0f, date, condition = true, place = false, range = false, lineSp = lineSp, dateSp = dateSp)
        }
        return ClockFit(clock * 0.5f, 0f, 0f, -1, condition = true, place = false, range = false, lineSp = lineSp, dateSp = dateSp)
    }

    /** How many lines of [lineSp] text fit in [height]. */
    fun maxLines(height: Float, lineSp: Float, m: WidgetMeasure): Int = (height / (m.lineDp(lineSp) * LINE)).toInt().coerceAtLeast(1)

    fun weather(width: Float, height: Float, factor: Float, words: WidgetWords, hour: Pair<String, String>?, showRefresh: Boolean, m: WidgetMeasure): WeatherFit {
        val temp = (height * 0.34f).coerceIn(26f, 44f) * factor
        val lineSp = 13f * factor
        val size = m.lineDp(lineSp)
        fun main(t: Float) = max(t * ICON, t * TALL)

        for (w in sets(words)) for (k in steps.filter { it >= 0.6f }) {
            val t = temp * k
            val head = t * ICON + ICON_GAP + m.text(words.temp, t)
            if (head > width || main(t) > height) continue
            val rangeWide = w.range?.let { r -> r.split(" / ").maxOf { m.text(it, size) } + GAP } ?: 0f
            val room = width - head - GAP - rangeWide
            val condition = w.condition?.let { lines(it, room, size, m) } ?: 0
            val beside = condition <= 2 && (w.place == null || m.text(w.place, size, true) <= room) &&
                max(condition + (if (w.place != null) 1 else 0), if (w.range != null) 2 else 0) * size * LINE <= height
            val mainTall = if (beside) max(main(t), max(condition + (if (w.place != null) 1 else 0), if (w.range != null) 2 else 0) * size * LINE) else main(t)
            val underLines = (w.condition?.let { lines(it, width, size, m) } ?: 0) + (if (w.place != null) 1 else 0) + (if (w.range != null) 1 else 0)
            val under = !beside && underLines in 1..4 && listOfNotNull(w.place, w.range).all { m.text(it, size) <= width } && main(t) + underLines * size * LINE <= height
            if (!beside && !under) continue
            val left = height - mainTall - if (under) underLines * size * LINE else 0f
            val hourWide = hour?.let { (time, deg) -> maxOf(m.text(time, m.lineDp(12f * factor)), m.text(deg, size), HOUR_ICON * factor) + 8f } ?: 0f
            val hourTall = m.lineDp(12f * factor) * LINE + HOUR_ICON * factor + 6f + size * LINE + 8f
            val n = if (hour != null && hourTall <= left) (width / hourWide).toInt().coerceAtMost(WidgetWeather.HOURS).let { if (it < 3) 0 else it } else 0
            val rest = left - if (n > 0) hourTall else 0f
            return WeatherFit(t, t * ICON, w.condition != null, w.place != null, w.range != null, under, n, showRefresh && rest >= max(FOOTER, m.lineDp(12f * factor) * LINE), lineSp)
        }
        val t = temp * 0.6f
        return WeatherFit(t, t * ICON, condition = false, place = false, range = false, under = false, hours = 0, refresh = false, lineSp = lineSp)
    }

    const val ICON = 1.3f
}
