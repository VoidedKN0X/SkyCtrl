package com.vknxworks.skyctrl.ui.weather

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import com.vknxworks.skyctrl.R
import com.vknxworks.skyctrl.ui.nav.HourlyRoute
import com.vknxworks.skyctrl.data.weather.Hour
import com.vknxworks.skyctrl.data.weather.UnitPrefs
import com.vknxworks.skyctrl.data.weather.Units
import com.vknxworks.skyctrl.data.weather.Zone
import com.vknxworks.skyctrl.data.weather.whole
import com.vknxworks.skyctrl.ui.components.CtrlCard
import com.vknxworks.skyctrl.ui.components.MessageView
import com.vknxworks.skyctrl.ui.components.SectionLabel
import com.vknxworks.skyctrl.ui.theme.CtrlColors
import com.vknxworks.skyctrl.ui.theme.Gutter
import com.vknxworks.skyctrl.ui.theme.PulseColors
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud

/** The chart picked last (kept while the app runs, like SkyCtrl for Linux). */
private var lastKind = ChartKind.Temp

/** Hourly: a chart for the next 48 hours (picked with the chips), then every hour in a list with its details. */
@Composable
fun HourlyScreen() {
    WeatherTab(HourlyRoute) { v ->
        val hours = v.forecast.hoursFrom(v.now).take(48)
        if (hours.isEmpty()) {
            item { MessageView(Icons.Outlined.Cloud, stringResource(R.string.no_hourly), stringResource(R.string.refresh_to_get)) }
            return@WeatherTab
        }
        item { ChartCard(hours, v.zone, v.units) }
        item { HourList(hours, v.zone, v.units, v.now, withDays = true) }
    }
}

/** The chart with its chips, for [hours] (the Hourly tab and a day's page). */
@Composable
fun ChartCard(hours: List<Hour>, zone: Zone, u: UnitPrefs) {
    val kinds = ChartKind.entries.filter { k ->
        when (k) {
            ChartKind.Uv -> hours.any { it.uv != null }
            ChartKind.Humidity -> hours.any { it.humidity != null }
            ChartKind.Pressure -> hours.any { it.pressure != null }
            ChartKind.Cloud -> hours.any { it.cloud != null }
            else -> true
        }
    }
    var kind by remember { mutableStateOf(if (lastKind in kinds) lastKind else ChartKind.Temp) }
    Column {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Gutter - 4.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            kinds.forEach { k ->
                val sel = k == kind
                Text(
                    stringResource(k.label),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (sel) PulseColors.TabInk else CtrlColors.Text,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (sel) PulseColors.TabFill else CtrlColors.Surface)
                        .clickable { kind = k; lastKind = k }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
        CtrlCard(Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 6.dp), padding = PaddingValues(top = 10.dp, bottom = 4.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState())) { Charts.Hourly(hours, zone, kind, u) }
        }
    }
}

/** Every hour in a card, with a day heading where a new day starts ([withDays]). */
@Composable
fun HourList(hours: List<Hour>, zone: Zone, u: UnitPrefs, now: Long, withDays: Boolean) {
    val context = LocalContext.current
    CtrlCard(Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 12.dp), padding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) {
        var lastDay = zone.dayStart(now)
        hours.forEach { h ->
            val d = zone.dayStart(h.time)
            if (withDays && d != lastDay) {
                lastDay = d
                SectionLabel(Fmt.dayName(context, zone, d, now), Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp))
            }
            HourRow(h, zone, u, now)
        }
    }
}

/** One hour: time, symbol, condition with rain and wind, temperature; tap for the rest. */
@Composable
fun HourRow(h: Hour, zone: Zone, u: UnitPrefs, now: Long) {
    val narrow = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.5f // "feels" then stands in the middle, so that the words have room
    var open by rememberSaveable(h.time) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { open = !open }.padding(horizontal = 8.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (h.time <= now) stringResource(R.string.now) else Units.clock(u, zone, h.time), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false,
                // A fixed column: a long "Maintenant" in large text gets smaller instead of squeezing the weather beside it.
                modifier = Modifier.width(64.dp * (1f + (androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 2f) - 1f) * 0.4f)),
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = MaterialTheme.typography.bodyLarge.fontSize * 0.5f, maxFontSize = MaterialTheme.typography.bodyLarge.fontSize, stepSize = 0.5.sp))
            WeatherIcon(h.cond, h.day, Modifier.size(28.dp))
            Column(Modifier.weight(1f)) {
                // With large text the middle column is narrow: more lines, so that nothing is cut.
                val lines = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.2f) 8 else 1
                Text(stringResource(Fmt.cond(h.cond)), style = MaterialTheme.typography.bodyMedium, maxLines = lines, overflow = TextOverflow.Ellipsis)
                val bits = mutableListOf<String>()
                h.precipProb?.let { bits += stringResource(R.string.rain_chance, Units.percent(it)) }
                if (h.precip >= 0.05) bits += Units.precip(u, h.precip)
                bits += "${Units.wind(u, h.wind)} ${h.windDir?.let { stringResource(Fmt.compass(it)) } ?: ""}".trim()
                if (narrow) h.feels?.let { bits += stringResource(R.string.feels_short, Units.temp(u, it)) }
                Text(bits.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, maxLines = lines, overflow = TextOverflow.Ellipsis)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Units.temp(u, h.temp), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End)
                if (!narrow) h.feels?.let { Text(stringResource(R.string.feels_short, Units.temp(u, it)), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted) }
            }
        }
        AnimatedVisibility(open) {
            val lines = mutableListOf<String>()
            h.gust?.let { lines += stringResource(R.string.gusts, Units.wind(u, it)) }
            h.humidity?.let { lines += stringResource(R.string.humidity_value, Units.percent(it)) }
            h.dewPoint?.let { lines += stringResource(R.string.dew_point, Units.temp(u, it)) }
            h.pressure?.let { lines += stringResource(R.string.pressure_value, Units.pressure(u, it)) }
            h.cloud?.let { lines += stringResource(R.string.clouds_value, Units.percent(it)) }
            h.visibility?.let { lines += stringResource(R.string.visibility_value, Units.distance(u, it)) }
            h.uv?.takeIf { it >= 0.5 }?.let { lines += stringResource(R.string.uv_level_line, whole(it), stringResource(Fmt.uvLevel(it))) }
            Text(lines.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
        }
    }
}
