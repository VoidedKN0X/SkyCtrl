package com.vknxworks.skyctrl.data.api

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Small, forgiving readers for the services' JSON: anything missing or of the wrong kind is null. */
internal fun JsonElement?.obj(): JsonObject? = this as? JsonObject
internal fun JsonElement?.arr(): JsonArray? = this as? JsonArray
internal operator fun JsonElement?.get(key: String): JsonElement? = (this as? JsonObject)?.get(key)

internal fun JsonElement?.num(): Double? {
    val p = this as? JsonPrimitive ?: return null
    if (p is JsonNull || p.isString) return null
    return p.content.toDoubleOrNull()?.takeIf { it.isFinite() }
}

internal fun JsonElement?.long(): Long? = num()?.let { if (it >= Long.MIN_VALUE.toDouble() && it <= Long.MAX_VALUE.toDouble()) it.toLong() else null }

internal fun JsonElement?.str(): String? {
    val p = this as? JsonPrimitive ?: return null
    if (p is JsonNull) return null
    return p.content
}

/** Follows a path of object keys and array indexes ("properties", "timeseries", 0 …). */
internal fun JsonElement?.at(vararg path: Any): JsonElement? {
    var x: JsonElement? = this
    for (p in path) {
        x = when (p) {
            is String -> (x as? JsonObject)?.get(p)
            is Int -> (x as? JsonArray)?.getOrNull(p)
            else -> null
        }
    }
    return x
}
