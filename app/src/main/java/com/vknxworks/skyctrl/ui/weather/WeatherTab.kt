package com.vknxworks.skyctrl.ui.weather

import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.skyctrl.R
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.vknxworks.skyctrl.background.DebugHooks
import com.vknxworks.skyctrl.container
import com.vknxworks.skyctrl.data.places.Place
import com.vknxworks.skyctrl.data.settings.AppSettings
import com.vknxworks.skyctrl.data.weather.Alert
import com.vknxworks.skyctrl.data.weather.Day
import com.vknxworks.skyctrl.data.weather.Forecast
import com.vknxworks.skyctrl.data.weather.PlaceState
import com.vknxworks.skyctrl.data.weather.UnitPrefs
import com.vknxworks.skyctrl.data.weather.Units
import com.vknxworks.skyctrl.data.weather.Zone
import com.vknxworks.skyctrl.data.weather.nowSeconds
import com.vknxworks.skyctrl.ui.components.ChoiceSheet
import com.vknxworks.skyctrl.ui.components.CtrlCard
import com.vknxworks.skyctrl.ui.components.CtrlSquareButton
import com.vknxworks.skyctrl.ui.components.CtrlWordmark
import com.vknxworks.skyctrl.ui.components.MessageView
import com.vknxworks.skyctrl.ui.components.ProfileButton
import com.vknxworks.skyctrl.ui.components.SectionLabel
import com.vknxworks.skyctrl.ui.components.bottomClearance
import com.vknxworks.skyctrl.ui.nav.LocalNavigator
import com.vknxworks.skyctrl.ui.nav.LocalTabs
import com.vknxworks.skyctrl.ui.nav.ScrollToTopOnReselect
import com.vknxworks.skyctrl.ui.nav.SearchRoute
import com.vknxworks.skyctrl.ui.theme.CtrlColors
import com.vknxworks.skyctrl.ui.theme.CtrlType
import com.vknxworks.skyctrl.ui.theme.Gutter
import kotlinx.coroutines.delay

/** What a weather tab draws from: the place on screen, its forecast and how to write values. */
class WeatherView(
    val place: Place,
    val forecast: Forecast,
    val settings: AppSettings,
    val units: UnitPrefs,
    val zone: Zone,
    val now: Long,
    /** When the sky behind the current weather moves. */
    val motion: SkyMotion = SkyMotion(),
) {
    /** Active warnings, worst first (with the made-up one of debug test runs). */
    val alerts: List<Alert> = (if (DebugHooks.fakeAlert) listOf(DebugHooks.alert()) else emptyList()) + forecast.activeAlerts(now)
}

/** The current time in seconds, moving on every minute (for "Updated 5 min ago" and "now" in lists). */
@Composable
fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(nowSeconds()) }
    // Stands still in the background and is right again at once when you're back.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = nowSeconds()
                delay(60_000)
            }
        }
    }
    return now
}

/** Refreshes the place on screen (and says so when it fails and you asked). */
fun refreshSelected(context: android.content.Context, force: Boolean) {
    val c = context.container
    val p = c.places.places.value.selectedPlace() ?: return
    c.weather.refresh(p.id, force) { ok ->
        if (!ok && force) c.weather.state(p.id).error?.let { Toast.makeText(context, Fmt.failure(it), Toast.LENGTH_LONG).show() }
    }
}

/**
 * A weather tab: the header (wordmark, refresh and profile; the place's name, tap to switch, with when it was
 * updated or why it couldn't be), then [body] for the place on screen, or what to do when there's nothing to show.
 * Tapping the tab ([tab]) while it shows goes back to the top.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WeatherTab(tab: Any, body: LazyListScope.(WeatherView) -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val settings by c.settings.settings.collectAsStateWithLifecycle()
    val places by c.places.places.collectAsStateWithLifecycle()
    val states by c.weather.states.collectAsStateWithLifecycle()
    val now = rememberNow()
    // The cards just off the screen stay built: Today's are heavy, and building one in the middle of a scroll drops frames.
    val list = rememberLazyListState(LazyLayoutCacheWindow(aheadFraction = 1f, behindFraction = 1f))
    ScrollToTopOnReselect(tab, list)
    val motion = remember(list) { SkyMotion { list.isScrollInProgress } }
    val place = places.selectedPlace()
    val state = place?.let { states[it.id] } ?: PlaceState()
    LaunchedEffect(place?.id) { place?.let { c.weather.ensureLoaded(it.id) } }
    // Showing a place that hasn't been refreshed in a while: refresh it (and every 5 minutes while it shows).
    LaunchedEffect(place?.id, settings.source) {
        while (place != null) {
            refreshSelected(context, false)
            delay(300_000)
        }
    }
    Column(Modifier.fillMaxSize()) {
        WeatherHeader(place, state, settings)
        val fc = state.forecast
        when {
            place == null -> NoPlaces()
            fc == null && state.error != null -> MessageView(
                Icons.Outlined.CloudOff, stringResource(R.string.no_forecast), stringResource(Fmt.failure(state.error)),
                actionLabel = stringResource(R.string.try_again), onAction = { refreshSelected(context, true) },
            )
            fc == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = CtrlColors.AccentText) }
            else -> {
                val view = WeatherView(place, fc, settings, Fmt.units(context, settings), c.weather.zone(place), now, motion)
                LazyColumn(
                    Modifier.fillMaxSize().pointerInput(motion) {
                        awaitPointerEventScope { while (true) { awaitPointerEvent(PointerEventPass.Initial); motion.touched() } }
                    },
                    state = list, contentPadding = PaddingValues(bottom = 8.dp),
                ) {
                    body(view)
                    item { Spacer(Modifier.bottomClearance()) }
                }
            }
        }
    }
}

@Composable
private fun NoPlaces() {
    val nav = LocalNavigator.current
    MessageView(
        Icons.Outlined.Place, stringResource(R.string.no_places_yet), stringResource(R.string.no_places_body_tabs),
        actionLabel = stringResource(R.string.add_a_place), onAction = { nav.navigate(SearchRoute) },
    )
}

@Composable
private fun WeatherHeader(place: Place?, state: PlaceState, settings: AppSettings) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val tabs = LocalTabs.current
    var picking by remember { mutableStateOf(false) }
    val u = Fmt.units(context, settings)
    Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 16.dp).heightIn(min = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CtrlWordmark("Sky", Modifier.weight(1f))
            if (place != null) {
                if (state.loading) CircularProgressIndicator(Modifier.size(20.dp), color = CtrlColors.AccentText, strokeWidth = 2.dp)
                CtrlSquareButton(Icons.Outlined.Refresh, stringResource(R.string.refresh), onClick = { refreshSelected(context, true) })
            }
            ProfileButton()
        }
        if (place != null) {
            Row(
                Modifier
                    .padding(start = Gutter - 8.dp, end = Gutter, top = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        if (c.places.places.value.places.isEmpty()) nav.navigate(SearchRoute) else picking = true
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (place.isHere) Icon(Icons.Outlined.NearMe, null, Modifier.size(20.dp), tint = CtrlColors.AccentText)
                Text(
                    Fmt.placeTitle(context, place),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
                Icon(Icons.Outlined.ExpandMore, null, Modifier.size(22.dp), tint = CtrlColors.Muted)
            }
            val fc = state.forecast
            val err = state.error
            val sub = when {
                err != null && fc != null -> stringResource(R.string.offline_line, Fmt.ago(context, u, fc.fetched, inline = true), stringResource(Fmt.failure(err)))
                err != null -> stringResource(Fmt.failure(err))
                fc != null -> stringResource(R.string.updated_line, Fmt.ago(context, u, fc.fetched, inline = true), Fmt.sourceName(fc.source))
                state.loading -> stringResource(R.string.loading_forecast)
                else -> ""
            }
            Text(
                sub,
                style = CtrlType.Data,
                color = if (err != null) CtrlColors.Error else CtrlColors.Muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = Gutter, end = Gutter, top = 2.dp, bottom = 8.dp),
            )
        }
    }
    if (picking) {
        val ps = c.places.places.value
        val manage = "__manage"
        ChoiceSheet(
            stringResource(R.string.places),
            ps.places.map { it.id to Fmt.placeTitle(context, it) } + (manage to stringResource(R.string.manage_places)),
            ps.selected,
            onDismiss = { picking = false },
        ) { id ->
            picking = false
            if (id == manage) tabs(3) else c.places.select(id)
        }
    }
}

/** A Ctrl card with a small label on top. */
@Composable
fun Section(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    CtrlCard(modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 12.dp), padding = PaddingValues(16.dp)) {
        SectionLabel(title)
        Spacer(Modifier.size(8.dp))
        content()
    }
}

/** A text link at the end of a card ("Hourly charts", "16-day forecast"). */
@Composable
fun LinkRow(text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = CtrlColors.AccentText, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(20.dp), tint = CtrlColors.AccentText)
    }
}

/** A tile of the details grid: icon and name, value, a line under it, an optional drawing next to the value. */
@Composable
fun Tile(icon: ImageVector, title: String, value: String, sub: String, modifier: Modifier, extra: (@Composable () -> Unit)? = null, below: (@Composable () -> Unit)? = null) {
    CtrlCard(modifier, padding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, null, Modifier.size(14.dp), tint = CtrlColors.Muted)
            // Long words in a narrow tile ("NIEDERSCHLAG" at large text) break at a hyphen, not anywhere.
            Text(
                title.uppercase(),
                style = CtrlType.Label.copy(hyphens = androidx.compose.ui.text.style.Hyphens.Auto, lineBreak = androidx.compose.ui.text.style.LineBreak.Paragraph),
                color = CtrlColors.Muted,
            )
        }
        Spacer(Modifier.size(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(value, style = if (extra != null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            extra?.invoke()
        }
        below?.let {
            Spacer(Modifier.size(6.dp))
            it()
        }
        if (sub.isNotEmpty()) {
            Spacer(Modifier.size(4.dp))
            Text(sub, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
        }
    }
}

/** Tiles two by two. */
@Composable
fun TileGrid(tiles: List<@Composable (Modifier) -> Unit>) {
    Column(Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { it(Modifier.weight(1f).fillMaxHeight()) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** One row of a daily list: day, symbol, rain chance, low, range bar, high. */
@Composable
fun DayRow(d: Day, allLo: Double, allHi: Double, nowTemp: Double?, v: WeatherView, onClick: () -> Unit) {
    val context = LocalContext.current
    val u = v.units
    val name = Fmt.dayName(context, v.zone, d.time, v.now)
    val cond = stringResource(Fmt.cond(d.cond))
    val desc = "$name: $cond, ${Units.temp(u, d.max)} / ${Units.temp(u, d.min)}"
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 8.dp).clearAndSetSemantics { contentDescription = desc },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // The columns grow a little with the text size (the bar keeps its room), and a value that then doesn't fit gets
        // smaller: nothing wraps ("100" over "%") or is cut ("Donner…").
        val grow = 1f + (LocalDensity.current.fontScale.coerceIn(1f, 2f) - 1f) * 0.3f
        @Composable
        fun Cell(text: String, style: androidx.compose.ui.text.TextStyle, color: androidx.compose.ui.graphics.Color, modifier: Modifier, end: Boolean = false) = Text(
            text, style = style, color = color, modifier = modifier, maxLines = 1, softWrap = false,
            textAlign = if (end) androidx.compose.ui.text.style.TextAlign.End else androidx.compose.ui.text.style.TextAlign.Start,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = style.fontSize * 0.6f, maxFontSize = style.fontSize, stepSize = 0.5.sp),
        )
        Column(Modifier.width(84.dp * grow)) {
            Cell(name, MaterialTheme.typography.bodyLarge, CtrlColors.Text, Modifier.fillMaxWidth())
            Cell(Fmt.dateShort(v.zone, d.time + 12 * 3600), MaterialTheme.typography.bodySmall, CtrlColors.Muted, Modifier.fillMaxWidth())
        }
        WeatherIcon(d.cond, true, Modifier.size(30.dp))
        Cell(d.precipProb?.takeIf { it >= 10.0 }?.let(Units::percent) ?: "", MaterialTheme.typography.bodySmall, Charts.RainText, Modifier.width(38.dp * grow), end = true)
        Cell(Units.temp(u, d.min), MaterialTheme.typography.bodyMedium, CtrlColors.Muted, Modifier.width(36.dp * grow), end = true)
        Charts.RangeBar(d.min, d.max, allLo, allHi, nowTemp, Modifier.weight(1f))
        Cell(Units.temp(u, d.max), MaterialTheme.typography.bodyMedium, CtrlColors.Text, Modifier.width(36.dp * grow))
    }
}

/** A secondary button with an icon and a label. */
@Composable
fun SecondaryButton(text: String, icon: ImageVector?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    com.vknxworks.skyctrl.ui.components.CtrlSecondaryButton(onClick, modifier) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** A row that leads somewhere, inside a card. */
@Composable
fun RowScope.Chevron() {
    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(20.dp), tint = CtrlColors.Muted)
}

/** Shown when "Current location" can't be had (used by the Places tab). */
val LocationOffIcon: ImageVector get() = Icons.Outlined.LocationOff
