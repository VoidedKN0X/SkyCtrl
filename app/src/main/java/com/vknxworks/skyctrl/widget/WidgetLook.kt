package com.vknxworks.skyctrl.widget

import com.vknxworks.skyctrl.data.api.get
import com.vknxworks.skyctrl.data.api.num
import com.vknxworks.skyctrl.data.api.obj
import com.vknxworks.skyctrl.data.api.str
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.io.File
import java.io.FileOutputStream

/** The colour of a widget's text. [Auto] follows what is behind it. */
enum class TextColour { Auto, White, Black }

enum class WidgetSize(val factor: Float) { Small(0.85f), Normal(1f), Large(1.2f) }

enum class ClockWeight { Light, Normal, Bold }

/** How one widget looks: its own options, kept apart from SkyCtrl's settings and from the other widgets'. */
data class WidgetLook(
    /** A card behind the widget; off: fully transparent. */
    val card: Boolean = false,
    /** How solid the card is, in percent. */
    val strength: Int = 70,
    val text: TextColour = TextColour.Auto,
    val shadow: Boolean = true,
    val size: WidgetSize = WidgetSize.Normal,
    val weight: ClockWeight = ClockWeight.Light,
    /** The weather symbols in their colours, or in the colour of the text. */
    val coloured: Boolean = true,
    val date: Boolean = true,
    val place: Boolean = true,
    val condition: Boolean = true,
    val range: Boolean = true,
    val hours: Boolean = true,
    val refresh: Boolean = true,
) {
    fun toJson(): String = buildJsonObject {
        put("format", 1)
        put("card", card)
        put("strength", strength)
        put("text", text.name)
        put("shadow", shadow)
        put("size", size.name)
        put("weight", weight.name)
        put("coloured", coloured)
        put("date", date)
        put("place", place)
        put("condition", condition)
        put("range", range)
        put("hours", hours)
        put("refresh", refresh)
    }.toString()

    companion object {
        val STRENGTH = 10..100

        /** Whatever is missing or not understood keeps its default. */
        fun fromJson(text: String): WidgetLook {
            val o = runCatching { Json.parseToJsonElement(text) }.getOrNull().obj() ?: return WidgetLook()
            val d = WidgetLook()
            return WidgetLook(
                card = o["card"].bool(d.card),
                strength = o["strength"].num()?.toInt()?.coerceIn(STRENGTH) ?: d.strength,
                text = o["text"].one(d.text),
                shadow = o["shadow"].bool(d.shadow),
                size = o["size"].one(d.size),
                weight = o["weight"].one(d.weight),
                coloured = o["coloured"].bool(d.coloured),
                date = o["date"].bool(d.date),
                place = o["place"].bool(d.place),
                condition = o["condition"].bool(d.condition),
                range = o["range"].bool(d.range),
                hours = o["hours"].bool(d.hours),
                refresh = o["refresh"].bool(d.refresh),
            )
        }

        private fun JsonElement?.bool(default: Boolean): Boolean =
            (this as? JsonPrimitive)?.takeIf { !it.isString }?.contentOrNull?.toBooleanStrictOrNull() ?: default

        private inline fun <reified T : Enum<T>> JsonElement?.one(default: T): T = str()?.let { s -> enumValues<T>().firstOrNull { it.name == s } } ?: default
    }
}

/** The widgets' options, one small file per widget number in [dir]. Nothing private is in them. */
class WidgetLooks(private val dir: File) {
    private fun file(id: Int) = File(dir, "$id.json")

    /** The options of widget [id]; the defaults when it has none yet or its file can't be read. */
    @Synchronized
    fun read(id: Int): WidgetLook = runCatching { file(id).takeIf { it.isFile && it.length() in 1..MAX_BYTES }?.readText()?.let(WidgetLook::fromJson) }.getOrNull() ?: WidgetLook()

    /** Whether it is on the disk now. The old file stays whole when this fails. */
    @Synchronized
    fun write(id: Int, look: WidgetLook): Boolean {
        val tmp = File(dir, "$id.tmp")
        return runCatching {
            dir.mkdirs()
            FileOutputStream(tmp).use {
                it.write(look.toJson().toByteArray())
                it.fd.sync()
            }
            check(tmp.renameTo(file(id)))
        }.onFailure { runCatching { tmp.delete() } }.isSuccess
    }

    /** Widgets taken off the home screen. */
    @Synchronized
    fun delete(ids: IntArray) {
        for (id in ids) runCatching { file(id).delete() }
    }

    /** After a restore the widgets come back with new numbers, which may be another one's old number. */
    @Synchronized
    fun move(old: IntArray, new: IntArray) {
        val pairs = old.zip(new.asIterable())
        val kept = pairs.map { (o, n) -> n to runCatching { file(o).takeIf { it.isFile }?.readText() }.getOrNull() }
        delete((old.toSet() - new.toSet()).toIntArray())
        for ((n, text) in kept) if (text != null) write(n, WidgetLook.fromJson(text)) else delete(intArrayOf(n))
    }

    private companion object {
        const val MAX_BYTES = 8_192L
    }
}
