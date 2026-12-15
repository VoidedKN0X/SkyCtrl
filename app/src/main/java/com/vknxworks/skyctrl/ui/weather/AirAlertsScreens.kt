package com.vknxworks.skyctrl.ui.weather

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Masks
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.skyctrl.R
import com.vknxworks.skyctrl.background.DebugHooks
import com.vknxworks.skyctrl.container
import com.vknxworks.skyctrl.data.api.MeteoAlarm
import com.vknxworks.skyctrl.data.weather.Units
import com.vknxworks.skyctrl.data.weather.whole
import com.vknxworks.skyctrl.ui.components.CtrlCard
import com.vknxworks.skyctrl.ui.components.Group
import com.vknxworks.skyctrl.ui.components.GroupRow
import com.vknxworks.skyctrl.ui.components.MessageView
import com.vknxworks.skyctrl.ui.components.ScreenTopBar
import com.vknxworks.skyctrl.ui.lock.AppLock
import com.vknxworks.skyctrl.ui.theme.CtrlColors
import com.vknxworks.skyctrl.ui.theme.Gutter

/** Air quality and pollen for the place on screen: the indexes, each pollutant, the next days and hours, pollen. */
@Composable
fun AirScreen() {
    val context = LocalContext.current
    val c = context.container
    val settings by c.settings.settings.collectAsStateWithLifecycle()
    val places by c.places.places.collectAsStateWithLifecycle()
    val states by c.weather.states.collectAsStateWithLifecycle()
    val now = rememberNow()
    val place = places.selectedPlace()
    val air = place?.let { states[it.id]?.forecast?.air }
    val u = Fmt.units(context, settings)
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.air_quality))
        if (place == null || air == null) {
            MessageView(
                Icons.Outlined.Masks, stringResource(R.string.no_air_data),
                stringResource(if (settings.airQuality) R.string.air_refresh else R.string.air_off),
            )
            return
        }
        val zone = c.weather.zone(place)
        LazyColumn(Modifier.fillMaxSize().navigationBarsPadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
            air.euAqi?.let { v ->
                item {
                    val band = Units.eaqiLevel(v)
                    Section(stringResource(R.string.eaqi_title)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(whole(v), fontSize = 44.sp, style = MaterialTheme.typography.displaySmall)
                            Column {
                                Text(stringResource(Fmt.eaqi(band)), style = MaterialTheme.typography.titleLarge)
                                Text(stringResource(R.string.measured_for, Units.clock(u, zone, air.time)), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
                            }
                        }
                        Spacer(Modifier.size(8.dp))
                        Charts.LevelBar(v / 100.0, Charts.aqiColour(band))
                        Spacer(Modifier.size(8.dp))
                        Text(stringResource(ADVICE[band.coerceIn(0, 5)]), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
                    }
                }
            }
            air.usAqi?.let { v ->
                item {
                    val band = Units.usaqiLevel(v)
                    Section(stringResource(R.string.usaqi_title)) {
                        Text("${whole(v)} · ${stringResource(Fmt.usaqi(band))}", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.size(8.dp))
                        Charts.LevelBar(v / 300.0, Charts.aqiColour(band))
                    }
                }
            }
            item {
                Group(stringResource(R.string.pollutants), footer = stringResource(R.string.pollutants_footer)) {
                    listOf(
                        Triple("PM2.5", R.string.fine_particles, air.pm25),
                        Triple("PM10", R.string.coarse_particles, air.pm10),
                        Triple("O₃", R.string.ozone, air.o3),
                        Triple("NO₂", R.string.nitrogen_dioxide, air.no2),
                        Triple("SO₂", R.string.sulphur_dioxide, air.so2),
                        Triple("CO", R.string.carbon_monoxide, air.co),
                    ).forEach { (name, long, v) ->
                        if (v != null) GroupRow("$name · ${stringResource(long)}", value = "${whole(v)} µg/m³")
                    }
                }
            }
            if (air.pollen.isNotEmpty()) {
                item {
                    Group(stringResource(R.string.pollen), footer = stringResource(R.string.pollen_footer)) {
                        air.pollen.forEach { p ->
                            val band = Units.pollenLevel(p.kind, p.value)
                            GroupRow(
                                stringResource(Fmt.pollenName(p.kind)),
                                "${stringResource(Fmt.pollenLevel(band))} · ${stringResource(R.string.grains_m3, whole(p.value))}",
                                icon = Icons.Outlined.Spa,
                                trailing = { Charts.LevelBar(band / 4.0, Charts.aqiColour(band.coerceAtMost(4)), Modifier.width(70.dp)) },
                            )
                        }
                    }
                }
            } else {
                item { Text(stringResource(R.string.no_pollen), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, modifier = Modifier.padding(horizontal = Gutter + 16.dp, vertical = 8.dp)) }
            }
            if (air.daily.isNotEmpty()) {
                item {
                    Group(stringResource(R.string.next_days)) {
                        air.daily.forEach { (d, v) ->
                            val band = Units.eaqiLevel(v)
                            GroupRow(
                                Fmt.dayName(context, zone, d, now),
                                stringResource(Fmt.eaqi(band)),
                                trailing = {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(whole(v), style = MaterialTheme.typography.bodyMedium)
                                        Charts.LevelBar(v / 100.0, Charts.aqiColour(band), Modifier.width(90.dp))
                                    }
                                },
                            )
                        }
                    }
                }
            }
            if (air.hourly.size > 1) {
                item {
                    Section(stringResource(R.string.eaqi_hourly)) {
                        Row(Modifier.horizontalScroll(rememberScrollState())) { Charts.AqiHours(air.hourly.take(72), zone, u) }
                    }
                }
            }
        }
    }
}

private val ADVICE = listOf(R.string.air_advice_0, R.string.air_advice_1, R.string.air_advice_2, R.string.air_advice_3, R.string.air_advice_4, R.string.air_advice_5)

/** Weather warnings for the place on screen, from MeteoAlarm, each with level, area, times, description, advice. */
@Composable
fun AlertsScreen() {
    val context = LocalContext.current
    val c = context.container
    val settings by c.settings.settings.collectAsStateWithLifecycle()
    val places by c.places.places.collectAsStateWithLifecycle()
    val states by c.weather.states.collectAsStateWithLifecycle()
    val now = rememberNow()
    val place = places.selectedPlace()
    val fc = place?.let { states[it.id]?.forecast }
    val u = Fmt.units(context, settings)
    val alerts = (if (DebugHooks.fakeAlert) listOf(DebugHooks.alert()) else emptyList()) + (fc?.activeAlerts(now) ?: emptyList())
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.weather_warnings))
        LazyColumn(Modifier.fillMaxSize().navigationBarsPadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (alerts.isEmpty()) {
                item {
                    val sub = when {
                        place != null && place.countryCode.isNotEmpty() && MeteoAlarm.feedFor(place.countryCode) == null -> R.string.warnings_europe_only
                        !settings.alertsShown -> R.string.warnings_off
                        else -> R.string.no_warnings_now
                    }
                    MessageView(Icons.Outlined.WarningAmber, stringResource(R.string.no_warnings), stringResource(sub), Modifier.padding(top = 40.dp))
                }
            }
            if (fc?.alertsFailed == true) {
                item { Text(stringResource(R.string.warnings_check_failed), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, modifier = Modifier.padding(horizontal = Gutter + 16.dp, vertical = 8.dp)) }
            }
            if (place != null) items(alerts) { a ->
                val zone = c.weather.zone(place)
                val col = levelColour(a.level)
                CtrlCard(Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 12.dp), padding = PaddingValues(16.dp)) {
                    Text(
                        stringResource(Fmt.levelTitle(a.level)),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(col.copy(alpha = 0.22f)).padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(a.title, style = MaterialTheme.typography.titleMedium)
                    val muted = MaterialTheme.typography.bodySmall
                    Text(stringResource(R.string.from_to, Fmt.dateTime(u, zone, a.onset), Fmt.dateTime(u, zone, a.expires)), style = muted, color = CtrlColors.Muted)
                    if (a.area.isNotEmpty()) Text(stringResource(R.string.area, a.area), style = muted, color = CtrlColors.Muted)
                    if (a.description.isNotEmpty()) Text(a.description, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
                    if (a.instruction.isNotEmpty()) Text(stringResource(R.string.what_to_do, a.instruction), style = muted, color = CtrlColors.Muted, modifier = Modifier.padding(top = 6.dp))
                    if (a.sender.isNotEmpty()) Text(stringResource(R.string.issued_by, a.sender), style = muted, color = CtrlColors.Muted, modifier = Modifier.padding(top = 6.dp))
                    if (a.web.startsWith("https://")) {
                        LinkRow(stringResource(R.string.more_on_site)) {
                            try {
                                AppLock.expectReturn()
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(a.web)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } catch (_: ActivityNotFoundException) {
                            }
                        }
                    }
                }
            }
            item { Text(stringResource(R.string.warnings_footer), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, modifier = Modifier.padding(horizontal = Gutter + 16.dp, vertical = 16.dp)) }
        }
    }
}
