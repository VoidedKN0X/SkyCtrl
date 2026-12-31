package com.vknxworks.skyctrl.ui.weather

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Umbrella
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Brightness5
import androidx.compose.material.icons.outlined.Brightness4
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vknxworks.skyctrl.R
import com.vknxworks.skyctrl.ui.nav.TodayRoute
import com.vknxworks.skyctrl.data.weather.Air
import com.vknxworks.skyctrl.data.weather.Alert
import com.vknxworks.skyctrl.data.weather.Astro
import com.vknxworks.skyctrl.data.weather.Units
import com.vknxworks.skyctrl.data.weather.Zone
import com.vknxworks.skyctrl.data.weather.whole
import com.vknxworks.skyctrl.data.weather.UnitPrefs
import com.vknxworks.skyctrl.ui.nav.AirRoute
import com.vknxworks.skyctrl.ui.nav.AlertsRoute
import com.vknxworks.skyctrl.ui.nav.DayRoute
import com.vknxworks.skyctrl.ui.nav.LocalNavigator
import com.vknxworks.skyctrl.ui.nav.LocalTabs
import com.vknxworks.skyctrl.ui.theme.islandTicking
import com.vknxworks.skyctrl.ui.theme.CtrlColors
import com.vknxworks.skyctrl.ui.theme.Gutter

/**
 * Today: warnings, the current weather on its animated sky, the next two hours, the next 24 hours, the week, the
 * details (wind, humidity, UV, pressure, visibility, clouds, rain), air quality and pollen, and the sun and moon.
 */
@Composable
fun TodayScreen() {
    WeatherTab(TodayRoute) { v ->
        val alerts = v.alerts
        alerts.take(2).forEach { a -> item { AlertBanner(a, v) } }
        if (alerts.size > 2) item {
            val nav = LocalNavigator.current
            val context = LocalContext.current
            SecondaryButton(
                Fmt.plural(context, R.string.n_more_warnings_one, R.string.n_more_warnings_other, alerts.size - 2),
                Icons.Outlined.WarningAmber,
                Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 8.dp),
            ) { nav.navigate(AlertsRoute) }
        }
        item { Hero(v) }
        if (v.forecast.minutely.isNotEmpty()) item { NextTwoHours(v) }
        item { NextHours(v) }
        item { Week(v) }
        item { Details(v) }
        val air = v.forecast.air
        if (air != null && v.settings.airQuality) item { AirCard(air) }
        item { Section(stringResource(R.string.sun_and_moon)) { SunMoon(v.forecast.lat, v.forecast.lon, v.now, v.now, v.zone, v.units) } }
        item { Credits(v) }
    }
}

/** A warning's colour by level (yellow, orange, red). */
fun levelColour(level: Int): Color = when (level) {
    4 -> Color(0xFFE5484D)
    3 -> Color(0xFFF59E0B)
    else -> Color(0xFFEAB308)
}

@Composable
private fun AlertBanner(a: Alert, v: WeatherView) {
    val nav = LocalNavigator.current
    val c = levelColour(a.level)
    val when_ = if (a.onset > v.now) stringResource(R.string.from_to, Fmt.dateTime(v.units, v.zone, a.onset), Fmt.dateTime(v.units, v.zone, a.expires))
    else stringResource(R.string.until, Fmt.dateTime(v.units, v.zone, a.expires))
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = Gutter, end = Gutter, top = 8.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(c.copy(alpha = 0.18f))
            .clickable { nav.navigate(AlertsRoute) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Outlined.WarningAmber, null, Modifier.size(22.dp), tint = c)
        Column(Modifier.weight(1f)) {
            Text("${stringResource(Fmt.levelTitle(a.level))}: ${a.title}", style = MaterialTheme.typography.titleSmall)
            Text(when_, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(20.dp), tint = CtrlColors.Muted)
    }
}

/** The current weather on its sky. */
@Composable
private fun Hero(v: WeatherView) {
    val c = v.forecast.current
    val u = v.units
    val cond = stringResource(Fmt.cond(c.cond))
    val clock = rememberSkyClock(c.cond, v.settings.animations, v.motion)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = Gutter, end = Gutter, top = 10.dp)
            .clip(RoundedCornerShape(30.dp))
            .semantics(mergeDescendants = true) { contentDescription = "${Units.temp(u, c.temp)} $cond" },
    ) {
        // The sky moves many times a second: the tab bar, which blurs what is behind it, must not blur again each time.
        Canvas(Modifier.matchParentSize().islandTicking()) { with(Sky) { paintSky(c.cond, c.day, clock.seconds.toDouble(), clock.lively) } }
        Column(Modifier.fillMaxWidth().heightIn(min = 236.dp).padding(start = 22.dp, end = 18.dp, top = 18.dp, bottom = 18.dp)) {
            Row {
                Column(Modifier.weight(1f)) {
                    Text(Units.temp(u, c.temp), color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.Light, lineHeight = 66.sp)
                    Text(cond, color = Color.White, style = MaterialTheme.typography.titleLarge)
                }
                val hasSun = c.day && c.cond in listOf(com.vknxworks.skyctrl.data.weather.Cond.Clear, com.vknxworks.skyctrl.data.weather.Cond.MostlyClear, com.vknxworks.skyctrl.data.weather.Cond.PartlyCloudy, com.vknxworks.skyctrl.data.weather.Cond.Showers, com.vknxworks.skyctrl.data.weather.Cond.SnowShowers)
                Canvas(Modifier.size(104.dp).islandTicking()) {
                    val spin = if (hasSun && v.settings.animations) clock.seconds * 0.1f else 0f
                    with(Sky) { art(c.cond, c.day, 0f, 0f, size.minDimension, onLight = false, spin = spin) }
                }
            }
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.feels_like, Units.temp(u, c.feels)), color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodyMedium)
            v.forecast.today(v.now)?.let { d ->
                var s = stringResource(R.string.high_low, Units.temp(u, d.max), Units.temp(u, d.min))
                d.precipProb?.takeIf { it >= 10.0 }?.let { s += " · ${stringResource(R.string.rain)} ${Units.percent(it)}" }
                Text(s, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun NextTwoHours(v: WeatherView) {
    val mins = v.forecast.minutely.filter { it.time + 900 > v.now }.take(8)
    val total = mins.sumOf { it.precip }
    val wetNow = (mins.firstOrNull()?.precip ?: 0.0) >= 0.1
    val summary = when {
        total < 0.1 -> stringResource(R.string.no_rain_2h)
        wetNow -> mins.firstOrNull { it.precip < 0.1 }?.let { stringResource(R.string.rain_stopping, Units.clock(v.units, v.zone, it.time)) }
            ?: stringResource(R.string.rain_for_2h, Units.precip(v.units, total))
        else -> com.vknxworks.skyctrl.data.notify.NotifyLogic.rainSoon(v.forecast, v.now)?.let {
            stringResource(R.string.rain_from_about, Units.clock(v.units, v.zone, it.start), Units.precip(v.units, it.total))
        } ?: stringResource(R.string.some_rain_2h)
    }
    Section(stringResource(R.string.next_2_hours)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(if (total < 0.1) Icons.Outlined.WbSunny else Icons.Outlined.Umbrella, null, Modifier.size(22.dp), tint = CtrlColors.AccentText)
            Text(summary, style = MaterialTheme.typography.bodyMedium)
        }
        if (total >= 0.1) {
            Spacer(Modifier.size(8.dp))
            Charts.Nowcast(mins, v.zone, v.units)
        }
    }
}

@Composable
private fun NextHours(v: WeatherView) {
    val tabs = LocalTabs.current
    Section(stringResource(R.string.next_24_hours)) {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            v.forecast.hoursFrom(v.now).take(25).forEach { h ->
                // At least 54 dp, wider when large text needs it ("Maintenant" on one line, not broken in two).
                Column(Modifier.widthIn(min = 54.dp).padding(horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (h.time <= v.now) stringResource(R.string.now) else Units.hour(v.units, v.zone, h.time), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                    WeatherIcon(h.cond, h.day, Modifier.size(30.dp))
                    Text(Units.temp(v.units, h.temp), style = MaterialTheme.typography.titleSmall)
                    Text(h.precipProb?.takeIf { it >= 10.0 }?.let(Units::percent) ?: "", style = MaterialTheme.typography.bodySmall, color = Charts.RainText)
                }
            }
        }
        LinkRow(stringResource(R.string.hourly_charts)) { tabs(1) }
    }
}

@Composable
private fun Week(v: WeatherView) {
    val nav = LocalNavigator.current
    val tabs = LocalTabs.current
    val all = v.forecast.daysFrom(v.now)
    val days = all.take(7)
    if (days.isEmpty()) return
    val lo = days.minOf { it.min }
    val hi = days.maxOf { it.max }
    Section(stringResource(R.string.this_week)) {
        days.forEachIndexed { i, d -> DayRow(d, lo, hi, if (i == 0) v.forecast.current.temp else null, v) { nav.navigate(DayRoute(i)) } }
        LinkRow(stringResource(R.string.n_day_forecast, all.size)) { tabs(2) }
    }
}

@Composable
private fun Details(v: WeatherView) {
    val c = v.forecast.current
    val u = v.units
    val today = v.forecast.today(v.now)
    val windSub = windSub(c.windDir, c.gust, u)
    val tiles = mutableListOf<@Composable (Modifier) -> Unit>()
    tiles += { m -> Tile(Icons.Outlined.Air, stringResource(R.string.wind), Units.wind(u, c.wind), windSub, m, extra = c.windDir?.let { d -> { Charts.WindArrow(d, 34.dp) } }) }
    c.humidity?.let { h ->
        tiles += { m -> Tile(Icons.Outlined.WaterDrop, stringResource(R.string.humidity), Units.percent(h), c.dewPoint?.let { stringResource(R.string.dew_point, Units.temp(u, it)) } ?: "", m) }
    }
    val uvNow = c.uv ?: v.forecast.hoursFrom(v.now).firstOrNull()?.uv
    uvNow?.let { uv ->
        tiles += { m ->
            Tile(
                Icons.Outlined.WbSunny, stringResource(R.string.uv_index), "${whole(uv)} · ${stringResource(Fmt.uvLevel(uv))}",
                today?.uv?.let { stringResource(R.string.todays_highest, whole(it)) } ?: "", m,
                below = { Charts.LevelBar(uv / 11.0, Charts.uvColour(uv)) },
            )
        }
    }
    c.pressure?.let { p ->
        val later = v.forecast.hoursFrom(v.now).getOrNull(3)?.pressure
        val trend = later?.let { l -> stringResource(if (l - p > 1.0) R.string.rising else if (p - l > 1.0) R.string.falling else R.string.steady) } ?: ""
        tiles += { m -> Tile(Icons.Outlined.Compress, stringResource(R.string.pressure), Units.pressure(u, p), trend, m) }
    }
    c.visibility?.let { vis ->
        val sub = stringResource(if (vis < 1000.0) R.string.cond_fog else if (vis < 5000.0) R.string.hazy else if (vis >= 20000.0) R.string.very_clear else R.string.cond_clear)
        tiles += { m -> Tile(Icons.Outlined.Visibility, stringResource(R.string.visibility), Units.distance(u, vis), sub, m) }
    }
    c.cloud?.let { cl -> tiles += { m -> Tile(Icons.Outlined.Cloud, stringResource(R.string.cloud_cover), Units.percent(cl), "", m) } }
    today?.let { d ->
        tiles += { m -> Tile(Icons.Outlined.Umbrella, stringResource(R.string.precipitation_today), Units.precip(u, d.precip), d.precipProb?.let { stringResource(R.string.chance, Units.percent(it)) } ?: "", m) }
    }
    tiles += { m -> Tile(Icons.Outlined.Thermostat, stringResource(R.string.feels_like_title), Units.temp(u, c.feels), stringResource(R.string.actual, Units.temp(u, c.temp)), m) }
    TileGrid(tiles)
}

@Composable
fun windSub(dir: Double?, gust: Double?, u: UnitPrefs): String = when {
    dir != null && gust != null -> stringResource(R.string.from_dir_gusts, stringResource(Fmt.compass(dir)), Units.wind(u, gust))
    dir != null -> stringResource(R.string.from_dir, stringResource(Fmt.compass(dir)))
    gust != null -> stringResource(R.string.gusts, Units.wind(u, gust))
    else -> ""
}

@Composable
private fun AirCard(air: Air) {
    val context = LocalContext.current
    val nav = LocalNavigator.current
    Section(stringResource(R.string.air_quality)) {
        val eu = air.euAqi
        val us = air.usAqi
        if (eu != null) {
            val band = Units.eaqiLevel(eu)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(whole(eu), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(Fmt.eaqi(band)), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.size(8.dp))
            Charts.LevelBar(eu / 100.0, Charts.aqiColour(band))
        } else if (us != null) {
            val band = Units.usaqiLevel(us)
            Text("${whole(us)} · ${stringResource(Fmt.usaqi(band))}", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.size(8.dp))
            Charts.LevelBar(us / 300.0, Charts.aqiColour(band))
        }
        val parts = listOf("PM2.5" to air.pm25, "PM10" to air.pm10, "O₃" to air.o3, "NO₂" to air.no2).mapNotNull { (n, x) -> x?.let { "$n ${whole(it)}" } }
        if (parts.isNotEmpty()) {
            Spacer(Modifier.size(8.dp))
            Text("${parts.joinToString(" · ")} µg/m³", style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
        }
        if (air.pollen.isNotEmpty()) {
            val list = air.pollen.filter { it.value >= 1.0 }.map { p ->
                "${context.getString(Fmt.pollenName(p.kind))} ${context.getString(Fmt.pollenLevel(Units.pollenLevel(p.kind, p.value))).lowercase()}"
            }
            Spacer(Modifier.size(4.dp))
            Text(
                if (list.isEmpty()) stringResource(R.string.pollen_none) else stringResource(R.string.pollen_list, list.joinToString(", ")),
                style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted,
            )
        }
        LinkRow(stringResource(R.string.air_quality_and_pollen)) { nav.navigate(AirRoute) }
    }
}

/** Sunrise and sunset (with the sun's arc) and the moon, for the day holding [dayT]. */
@Composable
fun SunMoon(lat: Double, lon: Double, dayT: Long, now: Long, zone: Zone, u: UnitPrefs) {
    val context = LocalContext.current
    val midnight = zone.dayStart(dayT)
    when (val s = Astro.sun(midnight + 12 * 3600, lat, lon)) {
        is Astro.SunDay.RiseSet -> {
            Charts.SunArc(s.rise, s.set, now)
            Row(Modifier.fillMaxWidth()) {
                for ((icon, label, value) in listOf(
                    Triple(Icons.Outlined.Brightness5, R.string.sunrise, Units.clock(u, zone, s.rise)),
                    Triple(Icons.Outlined.Brightness4, R.string.sunset, Units.clock(u, zone, s.set)),
                )) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(icon, null, Modifier.size(14.dp), tint = CtrlColors.Muted)
                            Text(stringResource(label).uppercase(), style = com.vknxworks.skyctrl.ui.theme.CtrlType.Label, color = CtrlColors.Muted)
                        }
                        Text(value, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            Text(stringResource(R.string.daylight, Fmt.duration(context, s.set - s.rise)), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, modifier = Modifier.padding(top = 4.dp))
        }
        Astro.SunDay.AlwaysUp -> Text(stringResource(R.string.sun_doesnt_set), style = MaterialTheme.typography.bodyMedium)
        Astro.SunDay.AlwaysDown -> Text(stringResource(R.string.sun_doesnt_rise), style = MaterialTheme.typography.bodyMedium)
    }
    HorizontalDivider(Modifier.padding(vertical = 10.dp), color = CtrlColors.Divider)
    val (illum, phase) = Astro.moonPhase(if (zone.dayStart(now) == midnight) now else midnight + 21 * 3600)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Charts.Moon(phase, 44.dp)
        Column(Modifier.weight(1f)) {
            Text(stringResource(Fmt.moonPhase(Astro.phaseIndex(phase))), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.percent_lit, Units.percent(illum * 100.0)), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
            val (mr, ms) = Astro.moonTimes(midnight, lat, lon)
            // Rise and set under the phase (side by side they don't fit a phone in every language).
            Text(
                "${stringResource(R.string.moonrise, mr?.let { Units.clock(u, zone, it) } ?: "–")} · ${stringResource(R.string.moonset, ms?.let { Units.clock(u, zone, it) } ?: "–")}",
                style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted,
            )
        }
    }
}

@Composable
private fun Credits(v: WeatherView) {
    Column(Modifier.fillMaxWidth().padding(start = 36.dp, end = 36.dp, top = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val style = MaterialTheme.typography.bodySmall
        Text(stringResource(if (v.forecast.source == "met") R.string.credit_met else R.string.credit_open_meteo), style = style, color = CtrlColors.Muted, textAlign = TextAlign.Start)
        if (v.forecast.air != null) Text(stringResource(R.string.credit_air), style = style, color = CtrlColors.Muted)
        if (v.settings.alertsShown) Text(stringResource(R.string.credit_warnings), style = style, color = CtrlColors.Muted)
    }
}

