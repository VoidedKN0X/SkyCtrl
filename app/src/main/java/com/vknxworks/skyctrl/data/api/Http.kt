package com.vknxworks.skyctrl.data.api

import com.vknxworks.skyctrl.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.zip.GZIPInputStream

/** Why a request failed, in a form the screens turn into words. */
enum class Failure { TIMEOUT, OFFLINE, NETWORK, BUSY, SERVER, TOO_BIG, UNEXPECTED, LOCATION_OFF_APP, LOCATION_OFF_PHONE, NO_LOCATION, PLACE_GONE }

class ApiException(val failure: Failure, val code: Int = 0) : IOException(failure.name)

/**
 * The weather services SkyCtrl talks to, all public and without an account: Open-Meteo (forecasts, the next two
 * hours, air quality and pollen, place search), MET Norway when you pick it, MeteoAlarm for official warnings in
 * Europe, and the EU's GISCO service to find which region a place is in.
 *
 * One HTTPS-only GET with the phone's own TLS (no extra library), no redirects to other hosts or schemes, answers
 * capped in size, read only.
 */
object Http {
    const val USER_AGENT = "SkyCtrl/" + BuildConfig.VERSION_NAME + " (Android weather app)"

    /** Most a JSON answer may be (a big country's MeteoAlarm feed is ~11 MB unpacked). */
    const val MAX_BYTES = 24 * 1024 * 1024

    val json = Json { ignoreUnknownKeys = true; isLenient = false }

    /** `https://host/path`. */
    fun url(host: String, pathAndQuery: String): String = "https://$host$pathAndQuery"

    /** Percent-encodes a query value. */
    fun enc(s: String): String {
        val o = StringBuilder()
        for (b in s.toByteArray(Charsets.UTF_8)) {
            val c = b.toInt() and 0xFF
            if (c in 'A'.code..'Z'.code || c in 'a'.code..'z'.code || c in '0'.code..'9'.code || c == '-'.code || c == '_'.code || c == '.'.code || c == '~'.code) {
                o.append(c.toChar())
            } else {
                o.append('%').append("%02X".format(c))
            }
        }
        return o.toString()
    }

    /** GETs JSON, refusing big or non-2xx answers. */
    suspend fun getJson(url: String): JsonElement = withContext(Dispatchers.IO) {
        val bytes = get(url)
        try {
            json.parseToJsonElement(String(bytes, Charsets.UTF_8))
        } catch (e: Exception) {
            throw ApiException(Failure.UNEXPECTED)
        }
    }

    private fun get(url: String): ByteArray {
        var target = URL(url)
        var redirects = 0
        while (true) {
            if (target.protocol != "https") throw ApiException(Failure.NETWORK)
            val c = try {
                target.openConnection() as HttpURLConnection
            } catch (e: IOException) {
                throw ApiException(Failure.NETWORK)
            }
            try {
                c.instanceFollowRedirects = false
                c.connectTimeout = 15_000
                c.readTimeout = 40_000
                c.useCaches = false
                c.setRequestProperty("User-Agent", USER_AGENT)
                c.setRequestProperty("Accept", "application/json")
                c.setRequestProperty("Accept-Encoding", "gzip")
                val status = c.responseCode
                if (status in 300..399) {
                    // At most 3 redirects, and only to https.
                    val loc = c.getHeaderField("Location") ?: throw ApiException(Failure.SERVER, status)
                    val next = URL(target, loc)
                    if (redirects++ >= 3 || next.protocol != "https") throw ApiException(Failure.SERVER, status)
                    target = next
                    continue
                }
                val len = c.contentLengthLong
                if (len > MAX_BYTES) throw ApiException(Failure.TOO_BIG)
                val raw = if (status in 200..299) c.inputStream else (c.errorStream ?: c.inputStream)
                val input = if ("gzip".equals(c.contentEncoding, ignoreCase = true)) GZIPInputStream(raw) else raw
                val out = ByteArrayOutputStream()
                input.use {
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = it.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        if (out.size() > MAX_BYTES) throw ApiException(Failure.TOO_BIG)
                    }
                }
                if (status !in 200..299) {
                    // A friendly, translated message (the service's own English "reason" isn't for people).
                    throw ApiException(if (status == 429) Failure.BUSY else Failure.SERVER, status)
                }
                return out.toByteArray()
            } catch (e: ApiException) {
                throw e
            } catch (e: SocketTimeoutException) {
                throw ApiException(Failure.TIMEOUT)
            } catch (e: UnknownHostException) {
                throw ApiException(Failure.OFFLINE)
            } catch (e: java.net.ConnectException) {
                throw ApiException(Failure.OFFLINE)
            } catch (e: IOException) {
                throw ApiException(Failure.NETWORK)
            } finally {
                c.disconnect()
            }
        }
    }
}
