package com.vknxworks.skyctrl.data.places

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A place you added from search, or "Current location" ([HERE]) while you let SkyCtrl use where you are. The JSON
 * field names are SkyCtrl for Linux's, so backups move between the two.
 */
@Serializable
data class Place(
    val id: String = "",
    val name: String = "",
    /** Province and district ("Vlaams Gewest, Oost-Vlaanderen"). */
    val region: String = "",
    /** Every administrative name above the place, to match warnings by area name. */
    val admins: List<String> = emptyList(),
    val country: String = "",
    @SerialName("country_code") val countryCode: String = "",
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    /** IANA time zone; empty for the current location (the phone's own). */
    val tz: String = "",
    val population: Long = 0,
    /** The NUTS 3 region (EU), looked up once, to match MeteoAlarm warnings. Empty: looked up, none. */
    val nuts: String? = null,
    /** Your own name for it ("Home"). */
    val nickname: String? = null,
) {
    val isHere: Boolean get() = id == HERE

    /** Your name for it, else its own; null for "Current location" without a name (the screen says so). */
    fun titleOrNull(): String? = nickname?.takeIf { it.isNotBlank() } ?: name.takeIf { !(isHere && it.isEmpty()) }

    /** "Oost-Vlaanderen, België" (null for "Current location": the screen says so). */
    fun subtitleOrNull(): String? {
        if (isHere) return null
        val parts = mutableListOf<String>()
        (admins.getOrNull(1) ?: admins.firstOrNull())?.let { if (it != name) parts += it }
        if (country.isNotEmpty()) parts += country
        return parts.joinToString(", ")
    }

    companion object {
        const val HERE = "here"
    }
}

@Serializable
data class Places(
    val places: List<Place> = emptyList(),
    /** The place the Today, Hourly and Daily tabs show. */
    val selected: String = "",
) {
    fun find(id: String): Place? = places.firstOrNull { it.id == id }

    /** The place the tabs show. */
    fun selectedPlace(): Place? = places.firstOrNull { it.id == selected } ?: places.firstOrNull()

    /** "Current location" always first; at most [MAX_PLACES]; the selection points at one of them. */
    fun normalized(): Places {
        val list = places.sortedBy { !it.isHere }.distinctBy { it.id }.take(MAX_PLACES)
        val sel = if (list.any { it.id == selected }) selected else list.firstOrNull()?.id.orEmpty()
        return Places(list, sel)
    }

    /** These places, and those of [older] that aren't among them (kept aside while they couldn't be opened). */
    fun with(older: Places): Places = copy(places = places + older.places.filter { find(it.id) == null }, selected = selected.ifEmpty { older.selected }).normalized()

    /** Every place of [older] is here (there may have been too many). */
    fun holds(older: List<Places>): Boolean = older.all { o -> o.places.all { find(it.id) != null } }

    /** Adds a place from search (or moves to it when it's already there) and shows it. */
    fun add(place: Place): Places =
        copy(places = if (places.any { it.id == place.id }) places else places + place, selected = place.id).normalized()

    fun remove(id: String): Places = copy(places = places.filter { it.id != id }).normalized()

    /** Moves a place up (-1) or down (+1); "Current location" stays first. */
    fun shift(id: String, by: Int): Places {
        val i = places.indexOfFirst { it.id == id }
        if (i < 0) return this
        val j = i + by
        if (j < 0 || j >= places.size || places[j].isHere || places[i].isHere) return this
        val l = places.toMutableList()
        l[i] = places[j]
        l[j] = places[i]
        return copy(places = l).normalized()
    }

    /** Turns the "Current location" entry on (with its last known position, if any) or off. */
    fun withHere(on: Boolean): Places {
        val has = places.any { it.isHere }
        return when {
            on && !has -> copy(places = listOf(Place(id = Place.HERE)) + places)
            !on -> copy(places = places.filter { !it.isHere })
            else -> this
        }.normalized()
    }

    /**
     * Moves "Current location" to a new fix (rounded to about 100 m: it's never kept more exactly). Null when it
     * didn't move more than a kilometre (or there's no "Current location").
     */
    fun movedHere(lat: Double, lon: Double): Places? {
        val rl = Math.round(lat * 1000.0) / 1000.0
        val ro = Math.round(lon * 1000.0) / 1000.0
        val old = find(Place.HERE) ?: return null
        val moved = distanceM(old.lat, old.lon, rl, ro) > 1000.0 || (old.lat == 0.0 && old.lon == 0.0)
        if (!moved) return null
        return copy(places = places.map {
            // Looked up again for the new spot.
            if (it.isHere) it.copy(lat = rl, lon = ro, nuts = null, countryCode = "", admins = emptyList(), name = "") else it
        })
    }

    fun withNickname(id: String, name: String?): Places =
        copy(places = places.map { if (it.id == id) it.copy(nickname = name?.takeIf { n -> n.isNotBlank() }) else it })

    companion object {
        const val MAX_PLACES = 30

        /** Great-circle distance in metres. */
        fun distanceM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6_371_000.0
            val p1 = Math.toRadians(lat1)
            val p2 = Math.toRadians(lat2)
            val dp = Math.toRadians(lat2 - lat1)
            val dl = Math.toRadians(lon2 - lon1)
            val a = sin(dp / 2.0).pow(2) + cos(p1) * cos(p2) * sin(dl / 2.0).pow(2)
            return 2.0 * r * asin(sqrt(a))
        }
    }
}
