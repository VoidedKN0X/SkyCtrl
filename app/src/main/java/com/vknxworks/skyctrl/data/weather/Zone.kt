package com.vknxworks.skyctrl.data.weather

import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Local time parts: year, month (1-12), day, hour, minute and weekday (1 = Monday). */
data class TimeParts(val year: Int, val month: Int, val day: Int, val hour: Int, val minute: Int, val weekday: Int)

/** A place's time zone (from the phone's tzdata). Falls back to a fixed offset when the name is unknown. */
class Zone(val id: ZoneId) {

    private fun at(t: Long) = try {
        Instant.ofEpochSecond(t).atZone(id)
    } catch (e: DateTimeException) {
        null
    } catch (e: ArithmeticException) {
        null
    }

    /** Local midnight of the day holding [t]. */
    fun dayStart(t: Long): Long {
        val d = at(t) ?: return Math.floorDiv(t, 86400L) * 86400L
        return try {
            d.toLocalDate().atStartOfDay(id).toEpochSecond()
        } catch (e: DateTimeException) {
            Math.floorDiv(t, 86400L) * 86400L
        }
    }

    fun parts(t: Long): TimeParts {
        val d = at(t) ?: return TimeParts(1970, 1, 1, 0, 0, 4)
        return TimeParts(d.year, d.monthValue, d.dayOfMonth, d.hour, d.minute, d.dayOfWeek.value)
    }

    /** The unix time of a local wall-clock time. */
    fun make(y: Int, mo: Int, d: Int, h: Int, mi: Int): Long? = try {
        LocalDateTime.of(y, mo, d, h, mi).atZone(id).toEpochSecond()
    } catch (e: DateTimeException) {
        null
    }

    /** The UTC offset at [t], in seconds. */
    fun offsetAt(t: Long): Long = at(t)?.offset?.totalSeconds?.toLong() ?: 0L

    companion object {
        fun of(name: String, fallbackOffset: Long = 0): Zone {
            if (name.isNotEmpty()) {
                try {
                    return Zone(ZoneId.of(name))
                } catch (e: DateTimeException) {
                }
            }
            if (name.isEmpty() && fallbackOffset == 0L) return local()
            return Zone(ZoneOffset.ofTotalSeconds(fallbackOffset.coerceIn(-18L * 3600, 18L * 3600).toInt()))
        }

        fun local(): Zone = Zone(ZoneId.systemDefault())
    }
}

fun nowSeconds(): Long = System.currentTimeMillis() / 1000
