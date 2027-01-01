package com.vknxworks.skyctrl.widget

import android.app.PendingIntent
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.Typeface
import android.provider.AlarmClock
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.format.DateFormat
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.vknxworks.skyctrl.MainActivity
import com.vknxworks.skyctrl.R
import com.vknxworks.skyctrl.data.places.Place
import com.vknxworks.skyctrl.data.weather.Cond
import com.vknxworks.skyctrl.data.weather.Forecast
import com.vknxworks.skyctrl.data.weather.UnitPrefs
import com.vknxworks.skyctrl.data.weather.Units
import com.vknxworks.skyctrl.data.weather.Zone
import com.vknxworks.skyctrl.data.weather.nowSeconds
import com.vknxworks.skyctrl.ui.weather.Fmt
import com.vknxworks.skyctrl.ui.weather.Sky
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** What the widgets have to show: the same for all of them. */
class WidgetState(val place: Place?, val forecast: Forecast?, val units: UnitPrefs, val hidden: Boolean, val unreadable: Boolean)

/** What is behind a widget. [Launcher]: on the home screen, where the launcher or the wallpaper tells. */
enum class Ground { Launcher, Light, Dark }

/** Draws the widgets for one state of the weather, each with its own options. [live]: with the taps of the home screen. */
class WidgetPen(private val context: Context, private val state: WidgetState, private val live: Boolean = true) {
    private val now = nowSeconds()
    private val place = state.place
    private val fc = state.forecast
    private val units = state.units
    private val w = fc?.let { WidgetWeather.of(it, now) }
    private val zone = if (fc != null && fc.tz.isNotEmpty()) Zone.of(fc.tz, fc.utcOffset) else Zone.local()
    private val metrics = context.resources.displayMetrics
    private val symbols = HashMap<List<Any>, Bitmap>()

    /** What to say instead of the weather, when there is none to show. */
    private val instead: Int? = when {
        state.hidden -> R.string.widget_hidden
        state.unreadable -> R.string.widget_unreadable
        place == null -> R.string.widget_no_place
        w == null -> R.string.widget_no_forecast
        else -> null
    }

    /** The widget in every size the launcher shows it in; the launcher picks the one that fits. */
    fun draw(clock: Boolean, look: WidgetLook, sizes: List<SizeF>, ground: Ground = Ground.Launcher): RemoteViews =
        RemoteViews(sizes.associateWith { one(clock, look, it, ground) })

    /** The small lines a little heavier: without a card they stand on whatever the wallpaper shows. */
    private var medium = false

    private fun one(clock: Boolean, look: WidgetLook, size: SizeF, ground: Ground): RemoteViews {
        medium = !look.card
        val auto = look.text == TextColour.Auto
        val dark = when {
            look.text == TextColour.White -> false
            look.text == TextColour.Black -> true
            ground == Ground.Launcher -> lightWallpaper
            else -> ground == Ground.Light
        }
        val kind = when {
            auto && look.card -> Kind.Theme
            dark -> Kind.Dark
            else -> Kind.White
        }
        val r = RemoteViews(context.packageName, layout(clock, kind, look.shadow))
        // The launcher draws this one where it knows that the wallpaper behind it is light.
        if (auto && !look.card && ground == Ground.Launcher) r.setLightBackgroundLayoutId(layout(clock, Kind.Dark, look.shadow))
        val grounds = when {
            kind == Kind.Theme || (auto && ground == Ground.Launcher) -> listOf(false, true)
            else -> listOf(kind == Kind.Dark)
        }
        val edge = px(if (look.card) WidgetFit.CARD_EDGE else WidgetFit.EDGE)
        val top = px(if (look.card) 8f else WidgetFit.EDGE)
        r.setViewPadding(R.id.widget_box, edge, top, edge, top)
        r.show(R.id.widget_card, look.card)
        if (look.card) r.setInt(R.id.widget_card, "setImageAlpha", look.strength.coerceIn(WidgetLook.STRENGTH) * 255 / 100)
        val width = size.width - 2 * (if (look.card) WidgetFit.CARD_EDGE else WidgetFit.EDGE)
        val height = size.height - 2 * (if (look.card) 8f else WidgetFit.EDGE)
        if (clock) r.clock(look, width, height, grounds) else r.weather(look, width, height, grounds)
        return r
    }

    private enum class Kind { White, Dark, Theme }

    private fun layout(clock: Boolean, kind: Kind, shadow: Boolean): Int = when (kind) {
        Kind.White -> if (shadow) (if (clock) R.layout.widget_clock_white_shadow else R.layout.widget_weather_white_shadow) else if (clock) R.layout.widget_clock_white else R.layout.widget_weather_white
        Kind.Dark -> if (shadow) (if (clock) R.layout.widget_clock_dark_shadow else R.layout.widget_weather_dark_shadow) else if (clock) R.layout.widget_clock_dark else R.layout.widget_weather_dark
        Kind.Theme -> if (shadow) (if (clock) R.layout.widget_clock_theme_shadow else R.layout.widget_weather_theme_shadow) else if (clock) R.layout.widget_clock_theme else R.layout.widget_weather_theme
    }

    /** For launchers that don't say what is behind a widget: whether Android finds dark text readable on the wallpaper. */
    private val lightWallpaper: Boolean by lazy {
        runCatching { WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.let { it.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0 } }.getOrNull() ?: false
    }

    // ---------- Both widgets ----------

    private fun RemoteViews.show(id: Int, on: Boolean) = setViewVisibility(id, if (on) View.VISIBLE else View.GONE)

    /** A line of words: its text and size, or gone. */
    private fun RemoteViews.line(id: Int, text: CharSequence?, sp: Float) {
        show(id, text != null)
        if (text == null) return
        setTextViewText(id, text.heavier())
        setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, sp)
    }

    private fun CharSequence.heavier(): CharSequence =
        if (medium) SpannableString(this).apply { setSpan(TypefaceSpan(MEDIUM), 0, length, Spanned.SPAN_INCLUSIVE_INCLUSIVE) } else this

    private fun words(look: WidgetLook): WidgetWords? {
        if (instead != null || w == null || place == null) return null
        return WidgetWords(
            temp = Units.temp(units, w.temp),
            condition = when {
                // Always said: an old forecast must not look like a fresh one.
                w.old -> context.getString(R.string.widget_as_of, time())
                look.condition -> context.getString(Fmt.cond(w.cond))
                else -> null
            },
            place = Fmt.placeTitle(context, place).takeIf { look.place },
            range = if (look.range && w.max != null && w.min != null) "${Units.temp(units, w.max)} / ${Units.temp(units, w.min)}" else null,
        )
    }

    private fun RemoteViews.symbol(box: Int, onDark: Int, onLight: Int, cond: Cond, day: Boolean, dp: Float, look: WidgetLook, grounds: List<Boolean>) {
        show(box, true)
        for (light in grounds) {
            val id = if (light) onLight else onDark
            setImageViewBitmap(id, symbol(cond, day, dp, light, look))
            setContentDescription(id, context.getString(Fmt.cond(cond)))
        }
    }

    /** The drawn weather symbol (the same art as in the app), in its colours or in the colour of the text, with the soft shadow. */
    private fun symbol(cond: Cond, day: Boolean, dp: Float, onLight: Boolean, look: WidgetLook): Bitmap {
        val px = px(dp).coerceIn(16, 220)
        return symbols.getOrPut(listOf(cond, day, px, onLight, look.coloured, look.shadow)) {
            val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            CanvasDrawScope().draw(Density(metrics.density), LayoutDirection.Ltr, Canvas(b.asImageBitmap()), Size(px.toFloat(), px.toFloat())) {
                with(Sky) { art(cond, day, 0f, 0f, px.toFloat(), onLight) }
            }
            if (!look.coloured) oneColour(b, if (onLight) 0x16171B else 0xFFFFFF)
            if (look.shadow) shadowed(b, onLight) else b
        }
    }

    /** Every tone as one colour, the darker ones thinner, so that the sun still shows beside its cloud. */
    private fun oneColour(b: Bitmap, rgb: Int) {
        val p = IntArray(b.width * b.height)
        b.getPixels(p, 0, b.width, 0, 0, b.width, b.height)
        for (i in p.indices) {
            val c = p[i]
            val a = c ushr 24
            if (a == 0) continue
            val light = (0.3f * (c shr 16 and 255) + 0.59f * (c shr 8 and 255) + 0.11f * (c and 255)) / 255f
            p[i] = ((a * (light * 1.15f).coerceIn(0.45f, 1f)).toInt() shl 24) or rgb
        }
        b.setPixels(p, 0, b.width, 0, 0, b.width, b.height)
    }

    private fun shadowed(b: Bitmap, onLight: Boolean): Bitmap {
        val blur = Paint().apply { maskFilter = BlurMaskFilter(2.5f * metrics.density, BlurMaskFilter.Blur.NORMAL) }
        val at = IntArray(2)
        val soft = b.extractAlpha(blur, at)
        val out = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(out)
        c.drawBitmap(soft, at[0].toFloat(), at[1].toFloat(), Paint().apply { color = context.getColor(if (onLight) R.color.widget_shadow_light else R.color.widget_shadow_dark) })
        c.drawBitmap(b, 0f, 0f, null)
        soft.recycle()
        return out
    }

    // ---------- Weather and clock ----------

    private fun RemoteViews.clock(look: WidgetLook, width: Float, height: Float, grounds: List<Boolean>) {
        val m = Measured(look.weight)
        val words = words(look)
        val fit = if (words == null) WidgetFit.clockAndSentence(width, height, look.size.factor, context.getString(instead ?: R.string.widget_no_forecast), look.date, m)
        else WidgetFit.clock(width, height, look.size.factor, words, look.date, m)

        setTextViewTextSize(R.id.widget_clock, TypedValue.COMPLEX_UNIT_DIP, fit.clock)
        setCharSequence(R.id.widget_clock, "setFormat12Hour", look.weight.on(if (m.halfDay) "h:mm a" else "h:mm"))
        setCharSequence(R.id.widget_clock, "setFormat24Hour", look.weight.on("HH:mm"))
        show(R.id.widget_date, fit.date >= 0)
        if (fit.date >= 0) {
            setCharSequence(R.id.widget_date, "setFormat12Hour", m.patterns[fit.date].heavier())
            setCharSequence(R.id.widget_date, "setFormat24Hour", m.patterns[fit.date].heavier())
            setTextViewTextSize(R.id.widget_date, TypedValue.COMPLEX_UNIT_SP, fit.dateSp)
        }
        show(R.id.widget_now, words != null)
        if (words != null && w != null) {
            symbol(R.id.widget_icon, R.id.widget_icon_on_dark, R.id.widget_icon_on_light, w.cond, w.day, fit.icon, look, grounds)
            setTextViewText(R.id.widget_temp, words.temp)
            setTextViewTextSize(R.id.widget_temp, TypedValue.COMPLEX_UNIT_DIP, fit.temp)
            line(R.id.widget_cond, words.condition.takeIf { fit.condition }, fit.lineSp)
            setInt(R.id.widget_cond, "setMaxLines", 2)
            line(R.id.widget_place, words.place.takeIf { fit.place }, fit.lineSp)
            line(R.id.widget_range, words.range.takeIf { fit.range }, fit.lineSp)
        } else {
            line(R.id.widget_cond, context.getString(instead ?: R.string.widget_no_forecast), fit.lineSp)
            setInt(R.id.widget_cond, "setMaxLines", WidgetFit.maxLines(height, fit.lineSp, m))
            line(R.id.widget_place, null, 0f)
            line(R.id.widget_range, null, 0f)
        }
        if (!live) return
        setOnClickPendingIntent(R.id.widget_weather, open())
        clockApp()?.let { setOnClickPendingIntent(R.id.widget_time, it) }
    }

    private fun ClockWeight.on(format: String): CharSequence {
        if (this == ClockWeight.Normal) return SpannableString(format).small(format)
        val span = if (this == ClockWeight.Light) TypefaceSpan(LIGHT) else StyleSpan(Typeface.BOLD)
        return SpannableString(format).apply { setSpan(span, 0, format.length, Spanned.SPAN_INCLUSIVE_INCLUSIVE) }.small(format)
    }

    /** AM and PM a good deal smaller than the time. */
    private fun SpannableString.small(format: String) = apply { if (format.endsWith(" a")) setSpan(RelativeSizeSpan(HALF_DAY), format.length - 2, format.length, Spanned.SPAN_INCLUSIVE_INCLUSIVE) }

    // ---------- Weather ----------

    private fun RemoteViews.weather(look: WidgetLook, width: Float, height: Float, grounds: List<Boolean>) {
        val m = Measured(look.weight)
        val words = words(look)
        val refreshable = look.refresh && !state.hidden && place != null
        if (live) {
            setOnClickPendingIntent(R.id.widget_weather, open())
            setOnClickPendingIntent(R.id.widget_footer, refresh())
        }
        val updated = if (w == null) context.getString(R.string.widget_refresh) else context.getString(R.string.widget_as_of, time())
        setTextViewText(R.id.widget_updated, updated.heavier())
        setTextViewTextSize(R.id.widget_updated, TypedValue.COMPLEX_UNIT_SP, 12f * look.size.factor)
        // Without room for the whole line: only the sign.
        show(R.id.widget_updated, m.text(updated, m.lineDp(12f * look.size.factor)) + WidgetFit.REFRESH <= width)
        if (words == null || w == null) {
            val sp = 13f * look.size.factor
            val text = context.getString(instead ?: R.string.widget_no_forecast)
            val needs = WidgetFit.lines(text, width, m.lineDp(sp), m) * m.lineDp(sp) * 1.32f
            val footer = refreshable && height - needs >= WidgetFit.FOOTER
            for (id in intArrayOf(R.id.widget_icon, R.id.widget_temp, R.id.widget_words, R.id.widget_range, R.id.widget_hours)) show(id, false)
            line(R.id.widget_under, text, sp)
            setInt(R.id.widget_under, "setMaxLines", WidgetFit.maxLines(height - if (footer) WidgetFit.FOOTER else 0f, sp, m))
            show(R.id.widget_footer, footer)
            return
        }
        val shown = w.hours.map { Units.hour(units, zone, it.time) to Units.temp(units, it.temp) }
        val widest = if (look.hours && shown.isNotEmpty()) shown.maxBy { m.text(it.first, 12f) }.first to shown.maxBy { m.text(it.second, 13f) }.second else null
        val fit = WidgetFit.weather(width, height, look.size.factor, words, widest, refreshable, m)
        symbol(R.id.widget_icon, R.id.widget_icon_on_dark, R.id.widget_icon_on_light, w.cond, w.day, fit.icon, look, grounds)
        // The launcher keeps the views of the last drawing: what the sentence above hid comes back.
        show(R.id.widget_temp, true)
        setTextViewText(R.id.widget_temp, words.temp)
        setTextViewTextSize(R.id.widget_temp, TypedValue.COMPLEX_UNIT_DIP, fit.temp)
        val condition = words.condition.takeIf { fit.condition }
        val named = words.place.takeIf { fit.place }
        val range = words.range.takeIf { fit.range }
        show(R.id.widget_words, !fit.under)
        line(R.id.widget_cond, condition.takeIf { !fit.under }, fit.lineSp)
        line(R.id.widget_place, named.takeIf { !fit.under }, fit.lineSp)
        line(R.id.widget_range, range?.replace(" / ", "\n").takeIf { !fit.under }, fit.lineSp)
        line(R.id.widget_under, listOfNotNull(condition, named, range).joinToString("\n").takeIf { fit.under }, fit.lineSp)
        show(R.id.widget_footer, fit.refresh)
        // Already said in place of the condition.
        if (w.old && fit.condition) show(R.id.widget_updated, false)
        show(R.id.widget_hours, fit.hours > 0)
        for ((i, v) in HOURS.withIndex()) {
            val h = w.hours.getOrNull(i).takeIf { i < fit.hours }
            show(v[0], h != null)
            if (h == null) continue
            line(v[1], shown[i].first, 12f * look.size.factor)
            symbol(v[2], v[3], v[4], h.cond, h.day, WidgetFit.HOUR_ICON * look.size.factor, look, grounds)
            line(v[5], shown[i].second, fit.lineSp)
        }
    }

    // ---------- Taps ----------

    private fun open(): PendingIntent = PendingIntent.getActivity(
        context, 42_001,
        Intent(context, MainActivity::class.java)
            .setAction(MainActivity.ACTION_OPEN)
            .putExtra(MainActivity.EXTRA_TARGET, place?.let { "place/${it.id}" } ?: "")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun refresh(): PendingIntent = PendingIntent.getBroadcast(
        context, 42_002,
        Intent(context, WeatherWidget::class.java).setAction(SkyWidgets.ACTION_REFRESH),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** ClockCtrl when it's on the phone, else the phone's own clock app; null when there is none. */
    private fun clockApp(): PendingIntent? {
        val pm = context.packageManager
        val intent = pm.getLaunchIntentForPackage("com.vknxworks.clockctrl")
            ?: pm.queryIntentActivities(Intent(AlarmClock.ACTION_SHOW_ALARMS), PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
                .firstNotNullOfOrNull { pm.getLaunchIntentForPackage(it.activityInfo.packageName) }
            ?: return null
        return PendingIntent.getActivity(context, 42_003, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    /** "19:00" today, "Mon 14 Dec, 19:00" for an older forecast. */
    private fun time(): String {
        val t = fc?.fetched ?: return ""
        val z = Zone.local()
        return if (z.dayStart(t) == z.dayStart(now)) Units.clock(units, z, t) else Fmt.dateTime(units, z, t)
    }

    // ---------- Measuring ----------

    private fun px(dp: Float): Int = (dp * metrics.density).toInt()

    /** Widths as the launcher will draw them, with a little to spare for a launcher with another font. */
    private inner class Measured(private val weight: ClockWeight) : WidgetMeasure {
        private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        private val locale = Locale.getDefault()

        /** The date from long to short, in the order of the phone's language. */
        val patterns: List<String> = listOf("EEEEdMMMM", "EEEdMMM", "dMMM").map { DateFormat.getBestDateTimePattern(locale, it) }

        override fun text(s: String, size: Float, bold: Boolean): Float {
            paint.typeface = if (bold) Typeface.DEFAULT_BOLD else if (medium) Typeface.create(MEDIUM, Typeface.NORMAL) else Typeface.DEFAULT
            paint.textSize = size * 10f
            return paint.measureText(s) / 10f * SPARE
        }

        /** The phone shows 12 hours: with AM or PM behind them. */
        val halfDay = !DateFormat.is24HourFormat(context)
        private val halves = if (halfDay) java.text.DateFormatSymbols.getInstance(locale).amPmStrings.toList() else emptyList()

        override fun clock(size: Float): Float {
            paint.typeface = when (weight) {
                ClockWeight.Light -> Typeface.create(LIGHT, Typeface.NORMAL)
                ClockWeight.Normal -> Typeface.DEFAULT
                ClockWeight.Bold -> Typeface.DEFAULT_BOLD
            }
            paint.textSize = size * 10f
            val digit = (0..9).maxOf { paint.measureText(it.toString()) }
            val half = halves.maxOfOrNull { paint.measureText(" $it") } ?: 0f
            return (4 * digit + paint.measureText(":") + half * HALF_DAY) / 10f * SPARE
        }

        override fun date(pattern: Int, size: Float): Float = text(widest(locale, patterns[pattern]), size)

        override fun lineDp(sp: Float): Float = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, metrics) / metrics.density

        /** The launcher turns the date over at midnight by itself, so the widest one of the year has to fit. */
        private fun widest(locale: Locale, pattern: String): String = WIDEST.getOrPut("$locale $pattern") {
            val f = java.text.SimpleDateFormat(pattern, locale).apply { timeZone = TimeZone.getTimeZone("UTC") }
            val first = LocalDate.of(2026, 1, 1)
            (0L until 365L).map { f.format(Date(first.plusDays(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())) }.maxBy { text(it, 14f) }
        }
    }

    private companion object {
        const val LIGHT = "sans-serif-light"
        const val MEDIUM = "sans-serif-medium"
        const val SPARE = 1.04f
        const val HALF_DAY = 0.36f
        val WIDEST = java.util.concurrent.ConcurrentHashMap<String, String>()

        /** Each hour of the row: itself, the time, the symbol's box, the symbol for a dark and for a light ground, the temperature. */
        val HOURS = listOf(
            intArrayOf(R.id.widget_hour_0, R.id.widget_hour_0_time, R.id.widget_hour_0_icon, R.id.widget_hour_0_icon_on_dark, R.id.widget_hour_0_icon_on_light, R.id.widget_hour_0_temp),
            intArrayOf(R.id.widget_hour_1, R.id.widget_hour_1_time, R.id.widget_hour_1_icon, R.id.widget_hour_1_icon_on_dark, R.id.widget_hour_1_icon_on_light, R.id.widget_hour_1_temp),
            intArrayOf(R.id.widget_hour_2, R.id.widget_hour_2_time, R.id.widget_hour_2_icon, R.id.widget_hour_2_icon_on_dark, R.id.widget_hour_2_icon_on_light, R.id.widget_hour_2_temp),
            intArrayOf(R.id.widget_hour_3, R.id.widget_hour_3_time, R.id.widget_hour_3_icon, R.id.widget_hour_3_icon_on_dark, R.id.widget_hour_3_icon_on_light, R.id.widget_hour_3_temp),
            intArrayOf(R.id.widget_hour_4, R.id.widget_hour_4_time, R.id.widget_hour_4_icon, R.id.widget_hour_4_icon_on_dark, R.id.widget_hour_4_icon_on_light, R.id.widget_hour_4_temp),
        )
    }
}
