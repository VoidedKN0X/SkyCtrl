package com.vknxworks.skyctrl.ui.weather

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Grain
import androidx.compose.material.icons.outlined.Umbrella
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Masks
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.skyctrl.R
import com.vknxworks.skyctrl.ui.nav.DailyRoute
import com.vknxworks.skyctrl.container
import com.vknxworks.skyctrl.data.weather.Units
import com.vknxworks.skyctrl.data.weather.whole
import com.vknxworks.skyctrl.ui.components.CtrlCard
import com.vknxworks.skyctrl.ui.components.MessageView
import com.vknxworks.skyctrl.ui.components.ScreenTopBar
import com.vknxworks.skyctrl.ui.components.SectionLabel
import com.vknxworks.skyctrl.ui.nav.DayRoute
import com.vknxworks.skyctrl.ui.nav.LocalNavigator
import com.vknxworks.skyctrl.ui.theme.CtrlColors
import com.vknxworks.skyctrl.ui.theme.Gutter

/** Daily: up to 16 days (about 10 with MET Norway), each with its range bar; tap a day for its page. */
@Composable
fun DailyScreen() {
    WeatherTab(DailyRoute) { v ->
        val days = v.forecast.daysFrom(v.now)
        if (days.isEmpty()) {
            item { MessageView(Icons.Outlined.CalendarMonth, stringResource(R.string.no_daily), stringResource(R.string.refresh_to_get)) }
            return@WeatherTab
        }
        val lo = days.minOf { it.min }
        val hi = days.maxOf { it.max }
        item { SectionLabel(stringResource(R.string.n_days, days.size), Modifier.padding(start = Gutter + 16.dp, top = 8.dp, bottom = 8.dp)) }
        item {
            val nav = LocalNavigator.current
            CtrlCard(Modifier.fillMaxWidth().padding(horizontal = Gutter), padding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                days.forEachIndexed { i, d -> DayRow(d, lo, hi, if (i == 0) v.forecast.current.temp else null, v) { nav.navigate(DayRoute(i)) } }
            }
        }
    }
}

/** The page of one day ([index] days from today): summary, details, its hours, sun and moon, air quality. */
@Composable
fun DayScreen(index: Int) {
    val context = LocalContext.current
    val c = context.container
    val settings by c.settings.settings.collectAsStateWithLifecycle()
    val places by c.places.places.collectAsStateWithLifecycle()
    val states by c.weather.states.collectAsStateWithLifecycle()
    val now = rememberNow()
    val place = places.selectedPlace()
    val fc = place?.let { states[it.id]?.forecast }
    val d = fc?.daysFrom(now)?.getOrNull(index)
    if (place == null || fc == null || d == null) {
        Column(Modifier.fillMaxSize()) {
            ScreenTopBar(stringResource(R.string.daily))
            MessageView(Icons.Outlined.CalendarMonth, stringResource(R.string.no_daily), stringResource(R.string.refresh_to_get))
        }
        return
    }
    val u = Fmt.units(context, settings)
    val zone = c.weather.zone(place)
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(Fmt.dayName(context, zone, d.time, now))
        LazyColumn(Modifier.fillMaxSize().navigationBarsPadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                CtrlCard(Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 8.dp), padding = PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        WeatherIcon(d.cond, true, Modifier.size(72.dp))
                        Column {
                            Text(stringResource(Fmt.cond(d.cond)), style = MaterialTheme.typography.titleLarge)
                            Text(stringResource(R.string.high_low, Units.temp(u, d.max), Units.temp(u, d.min)), style = MaterialTheme.typography.titleMedium)
                            Text(Fmt.dateShort(zone, d.time + 12 * 3600), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
                        }
                    }
                }
            }
            item {
                val tiles = mutableListOf<@Composable (Modifier) -> Unit>()
                tiles += { m -> Tile(Icons.Outlined.Umbrella, stringResource(R.string.precipitation), Units.precip(u, d.precip), d.precipHours?.takeIf { it > 0.0 }?.let { stringResource(R.string.n_h_with_rain, whole(it)) } ?: "", m) }
                d.precipProb?.let { p -> tiles += { m -> Tile(Icons.Outlined.Grain, stringResource(R.string.chance_of_rain), Units.percent(p), "", m) } }
                tiles += { m -> Tile(Icons.Outlined.Air, stringResource(R.string.wind), Units.wind(u, d.wind), windSub(d.windDir, d.gust, u), m, extra = d.windDir?.let { dir -> { Charts.WindArrow(dir, 34.dp) } }) }
                d.uv?.let { uv -> tiles += { m -> Tile(Icons.Outlined.WbSunny, stringResource(R.string.uv_index), "${whole(uv)} · ${stringResource(Fmt.uvLevel(uv))}", "", m) } }
                fc.air?.daily?.firstOrNull { it.time == d.time }?.let { a ->
                    tiles += { m -> Tile(Icons.Outlined.Masks, stringResource(R.string.air_quality), "${whole(a.value)} · ${stringResource(Fmt.eaqi(Units.eaqiLevel(a.value)))}", stringResource(R.string.eaqi_worst_of_day), m) }
                }
                TileGrid(tiles)
            }
            val hours = fc.hourly.filter { zone.dayStart(it.time) == d.time }
            if (hours.size > 1) {
                item { SectionLabel(stringResource(R.string.hour_by_hour), Modifier.padding(start = Gutter + 16.dp, top = 18.dp, bottom = 4.dp)) }
                item { ChartCard(hours, zone, u) }
                item { HourList(hours, zone, u, now, withDays = false) }
            }
            item { Section(stringResource(R.string.sun_and_moon)) { SunMoon(fc.lat, fc.lon, d.time + 12 * 3600, now, zone, u) } }
            item { Spacer(Modifier.size(8.dp)) }
        }
    }
}
