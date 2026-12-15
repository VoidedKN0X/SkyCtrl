package com.vknxworks.skyctrl.data.api

import com.vknxworks.skyctrl.data.places.Place
import kotlinx.serialization.json.JsonElement

/**
 * Finding places by name (Open-Meteo's geocoding, from GeoNames), and which statistical region (NUTS) a place is in,
 * from the EU's GISCO service, to match MeteoAlarm warnings.
 */
object Geocode {
    /** Places called [name], in the app's language. */
    suspend fun search(name: String, lang: String): List<Place> =
        parseSearch(Http.getJson(Http.url("geocoding-api.open-meteo.com", "/v1/search?name=${Http.enc(name.trim())}&count=20&language=$lang&format=json")))

    fun parseSearch(v: JsonElement): List<Place> = v["results"].arr().orEmpty().mapNotNull { h ->
        val lat = h["latitude"].num() ?: return@mapNotNull null
        val lon = h["longitude"].num() ?: return@mapNotNull null
        val name = h["name"].str().orEmpty()
        val admins = listOf("admin1", "admin2", "admin3", "admin4").mapNotNull { h[it].str()?.takeIf { s -> s.isNotEmpty() } }
        Place(
            id = "g${h["id"].long() ?: 0}",
            name = name,
            region = admins.take(2).joinToString(", "),
            admins = admins,
            country = h["country"].str().orEmpty(),
            countryCode = h["country_code"].str().orEmpty(),
            lat = lat,
            lon = lon,
            tz = h["timezone"].str().orEmpty(),
            population = h["population"].long() ?: 0,
        )
    }

    /** The NUTS 3 region holding the point ("BE100"), or null outside the EU's regions. */
    suspend fun nuts(lat: Double, lon: Double): String? =
        parseNuts(Http.getJson(Http.url("gisco-services.ec.europa.eu", "/id/nuts?x=${OpenMeteo.coord(lon)}&y=${OpenMeteo.coord(lat)}&proj=4326&geometry=N&year=2021")))

    fun parseNuts(v: JsonElement): String? =
        v["features"].arr().orEmpty().mapNotNull { it["id"].str() }.filter { it.length >= 2 }.maxByOrNull { it.length }
}
