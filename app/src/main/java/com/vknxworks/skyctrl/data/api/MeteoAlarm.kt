package com.vknxworks.skyctrl.data.api

import com.vknxworks.skyctrl.data.places.Place
import com.vknxworks.skyctrl.data.weather.Alert
import kotlinx.serialization.json.JsonElement
import java.time.Instant
import java.time.OffsetDateTime
import java.util.Locale

/**
 * Official weather warnings in Europe from MeteoAlarm (feeds.meteoalarm.org), the feed every national weather
 * service sends its warnings to (in Belgium the KMI/IRM). A warning counts for a place when the place lies in one of
 * its areas: inside its polygon, in its NUTS region, or in an area with the same name as the place's province or
 * municipality.
 */
object MeteoAlarm {
    /** MeteoAlarm members: ISO country code → feed name. */
    private val FEEDS = mapOf(
        "AT" to "austria", "BE" to "belgium", "BA" to "bosnia-herzegovina", "BG" to "bulgaria", "HR" to "croatia",
        "CY" to "cyprus", "CZ" to "czechia", "DK" to "denmark", "EE" to "estonia", "FI" to "finland", "FR" to "france",
        "DE" to "germany", "GR" to "greece", "HU" to "hungary", "IS" to "iceland", "IE" to "ireland", "IL" to "israel",
        "IT" to "italy", "LV" to "latvia", "LT" to "lithuania", "LU" to "luxembourg", "MT" to "malta", "MD" to "moldova",
        "ME" to "montenegro", "NL" to "netherlands", "MK" to "republic-of-north-macedonia", "NO" to "norway",
        "PL" to "poland", "PT" to "portugal", "RO" to "romania", "RS" to "serbia", "SK" to "slovakia", "SI" to "slovenia",
        "ES" to "spain", "SE" to "sweden", "CH" to "switzerland", "UA" to "ukraine", "GB" to "united-kingdom",
    )

    fun feedFor(countryCode: String): String? = FEEDS[countryCode.uppercase(Locale.ROOT)]

    data class Area(val desc: String, val geocodes: List<Pair<String, String>>, val polygons: List<String>)
    data class Info(
        val language: String, val areas: List<Area>, val event: String, val headline: String, val description: String,
        val instruction: String, val onset: String, val effective: String, val expires: String, val sender: String,
        val web: String, val level: Int,
    )
    data class Warning(val uuid: String, val identifier: String, val msgType: String, val infos: List<Info>)

    private class Cached(val at: Long, val warnings: List<Warning>)

    private val cache = HashMap<String, Cached>()

    private suspend fun feed(name: String, now: Long): List<Warning> {
        synchronized(cache) { cache[name]?.let { if (now - it.at < 600) return it.warnings } }
        val w = parseFeed(Http.getJson(Http.url("feeds.meteoalarm.org", "/api/v1/warnings/feeds-$name")))
        synchronized(cache) { cache[name] = Cached(now, w) }
        return w
    }

    fun parseFeed(v: JsonElement): List<Warning> = v["warnings"].arr().orEmpty().map { w ->
        val alert = w["alert"]
        Warning(
            uuid = w["uuid"].str().orEmpty(),
            identifier = alert["identifier"].str().orEmpty(),
            msgType = alert["msgType"].str().orEmpty(),
            infos = alert["info"].arr().orEmpty().map { i ->
                Info(
                    language = i["language"].str().orEmpty(),
                    areas = i["area"].arr().orEmpty().map { a ->
                        Area(
                            desc = a["areaDesc"].str().orEmpty(),
                            geocodes = a["geocode"].arr().orEmpty().map { g -> g["valueName"].str().orEmpty() to g["value"].str().orEmpty() },
                            polygons = a["polygon"].arr().orEmpty().mapNotNull { it.str() },
                        )
                    },
                    event = i["event"].str().orEmpty(),
                    headline = i["headline"].str().orEmpty(),
                    description = i["description"].str().orEmpty(),
                    instruction = i["instruction"].str().orEmpty(),
                    onset = i["onset"].str().orEmpty(),
                    effective = i["effective"].str().orEmpty(),
                    expires = i["expires"].str().orEmpty(),
                    sender = i["senderName"].str().orEmpty(),
                    web = i["web"].str().orEmpty(),
                    level = level(i["parameter"].arr().orEmpty().map { p -> p["valueName"].str().orEmpty() to p["value"].str().orEmpty() }),
                )
            },
        )
    }

    fun time(s: String): Long {
        if (s.isEmpty()) return 0
        return try {
            OffsetDateTime.parse(s).toEpochSecond()
        } catch (e: Exception) {
            try {
                Instant.parse(s).epochSecond
            } catch (e: Exception) {
                0
            }
        }
    }

    /** "3; orange; Severe" → 3. */
    fun level(params: List<Pair<String, String>>): Int =
        params.firstOrNull { it.first == "awareness_level" }?.second?.split(';')?.firstOrNull()?.trim()?.toIntOrNull() ?: 0

    fun inPolygon(lat: Double, lon: Double, poly: String): Boolean {
        val pts = poly.trim().split(Regex("\\s+")).mapNotNull { p ->
            val a = p.substringBefore(',', "")
            val b = p.substringAfter(',', "")
            val y = a.toDoubleOrNull()
            val x = b.toDoubleOrNull()
            if (y != null && x != null) y to x else null
        }
        if (pts.size < 3) return false
        var inside = false
        var j = pts.size - 1
        for (i in pts.indices) {
            val (yi, xi) = pts[i]
            val (yj, xj) = pts[j]
            if ((yi > lat) != (yj > lat) && lon < (xj - xi) * (lat - yi) / (yj - yi) + xi) inside = !inside
            j = i
        }
        return inside
    }

    private val SKIP = setOf("province", "provincie", "de", "du", "of", "la", "le", "kreis", "landkreis", "stadt", "region", "gewest", "région", "regio", "département")

    fun norm(s: String): String = s.lowercase(Locale.ROOT).map { c ->
        when (c) {
            'à', 'á', 'â', 'ä' -> 'a'
            'è', 'é', 'ê', 'ë' -> 'e'
            'ì', 'í', 'î', 'ï' -> 'i'
            'ò', 'ó', 'ô', 'ö' -> 'o'
            'ù', 'ú', 'û', 'ü' -> 'u'
            '-', '\'', '’' -> ' '
            else -> c
        }
    }.joinToString("").split(Regex("\\s+")).filter { it.isNotEmpty() && it !in SKIP }.joinToString(" ")

    fun areaMatches(a: Area, place: Place): Boolean {
        if (a.polygons.any { inPolygon(place.lat, place.lon, it) }) return true
        val nuts = place.nuts
        if (nuts != null && a.geocodes.any { (name, value) -> name.uppercase(Locale.ROOT).startsWith("NUTS") && value.length >= 3 && nuts.startsWith(value) }) return true
        // Areas without a shape or a NUTS code: by name (province, district, municipality).
        if (a.polygons.isEmpty()) {
            val d = norm(a.desc)
            if (d.isNotEmpty() && (place.admins + place.name).any { norm(it) == d }) return true
        }
        return false
    }

    /**
     * The warnings for [place] that are on now or coming, in the app's language where the service sends it (most
     * send their own languages and English). Green ("no particular awareness") ones are left out.
     */
    suspend fun alerts(place: Place, lang: String, now: Long): List<Alert> {
        val name = feedFor(place.countryCode) ?: return emptyList()
        return match(feed(name, now), place, lang, now)
    }

    fun match(warnings: List<Warning>, place: Place, lang: String, now: Long): List<Alert> {
        val out = mutableListOf<Alert>()
        for (w in warnings) {
            if (w.msgType.equals("cancel", ignoreCase = true) || w.infos.isEmpty()) continue
            if (!w.infos.any { i -> i.areas.any { areaMatches(it, place) } }) continue
            val pick = w.infos.firstOrNull { it.language.lowercase(Locale.ROOT).startsWith(lang) }
                ?: w.infos.firstOrNull { it.language.lowercase(Locale.ROOT).startsWith("en") }
                ?: w.infos[0]
            val lvl = pick.level
            val expires = time(pick.expires)
            if (lvl < 2 || (expires > 0 && expires < now)) continue
            val area = (pick.areas.firstOrNull { areaMatches(it, place) } ?: pick.areas.firstOrNull())?.desc.orEmpty()
            val onset = if (pick.onset.isEmpty()) time(pick.effective) else time(pick.onset)
            val a = Alert(
                id = w.uuid.ifEmpty { w.identifier },
                event = pick.event,
                headline = pick.headline,
                description = pick.description,
                instruction = pick.instruction,
                level = lvl.coerceAtMost(4),
                onset = onset,
                expires = expires,
                sender = pick.sender,
                web = pick.web,
                area = area,
            )
            // The same warning is often sent again as an update: keep one per event and time.
            if (out.none { it.event == a.event && it.onset == a.onset && it.expires == a.expires }) out += a
        }
        return out.sortedWith(compareByDescending<Alert> { it.level }.thenBy { it.onset })
    }
}
