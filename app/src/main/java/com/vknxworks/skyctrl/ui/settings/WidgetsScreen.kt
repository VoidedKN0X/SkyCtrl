package com.vknxworks.skyctrl.ui.settings

import android.appwidget.AppWidgetManager
import android.content.Context
import android.text.format.DateFormat
import android.util.SizeF
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FormatColorText
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.LineWeight
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.WbCloudy
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.vknxworks.skyctrl.R
import com.vknxworks.skyctrl.container
import com.vknxworks.skyctrl.ui.components.Group
import com.vknxworks.skyctrl.ui.components.GroupChoice
import com.vknxworks.skyctrl.ui.components.GroupRow
import com.vknxworks.skyctrl.ui.components.GroupSwitch
import com.vknxworks.skyctrl.ui.components.ScreenTopBar
import com.vknxworks.skyctrl.ui.components.topDivider
import com.vknxworks.skyctrl.ui.nav.LocalNavigator
import com.vknxworks.skyctrl.ui.nav.WidgetRoute
import com.vknxworks.skyctrl.ui.theme.CtrlColors
import com.vknxworks.skyctrl.ui.theme.CtrlType
import com.vknxworks.skyctrl.ui.theme.Gutter
import com.vknxworks.skyctrl.widget.ClockWeight
import com.vknxworks.skyctrl.widget.Ground
import com.vknxworks.skyctrl.widget.SkyWidgets
import com.vknxworks.skyctrl.widget.TextColour
import com.vknxworks.skyctrl.widget.WidgetLook
import com.vknxworks.skyctrl.widget.WidgetPen
import com.vknxworks.skyctrl.widget.WidgetSize
import com.vknxworks.skyctrl.widget.WidgetState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import kotlin.math.roundToInt

/** "Weather", or "Weather and clock 2" when there are several of the same kind. */
private fun widgetName(context: Context, all: List<SkyWidgets.Placed>, w: SkyWidgets.Placed): String {
    val name = context.getString(if (w.clock) R.string.widget_clock_name else R.string.widget_weather_name)
    val same = all.filter { it.clock == w.clock }
    return if (same.size < 2) name else context.getString(R.string.widget_numbered, name, same.indexOf(w) + 1)
}

/** Settings: the widgets that are on the home screen; each opens its options. */
@Composable
internal fun WidgetsGroup() {
    val context = LocalContext.current
    val nav = LocalNavigator.current
    var all by remember { mutableStateOf(SkyWidgets.all(context)) }
    // Looked up again when the page comes back: one may have been placed or removed meanwhile.
    LifecycleResumeEffect(Unit) {
        all = SkyWidgets.all(context)
        onPauseOrDispose { }
    }
    Group(stringResource(R.string.widgets), footer = if (all.isEmpty()) null else stringResource(R.string.widgets_footer)) {
        if (all.isEmpty()) GroupRow(stringResource(R.string.widgets_none), stringResource(R.string.widgets_none_sub), Icons.Outlined.Widgets)
        for (w in all) GroupRow(widgetName(context, all, w), stringResource(R.string.widget_options_sub), Icons.Outlined.Widgets, showChevron = true, onClick = { nav.navigate(WidgetRoute(w.id)) })
    }
}

/** The options of the widget with the number [id], with what it looks like on a light and on a dark wallpaper. */
@Composable
fun WidgetOptionsScreen(id: Int, onBack: () -> Unit) {
    val context = LocalContext.current
    val c = context.container
    var all by remember { mutableStateOf(SkyWidgets.all(context)) }
    LifecycleResumeEffect(Unit) {
        all = SkyWidgets.all(context)
        onPauseOrDispose { }
    }
    val widget = all.firstOrNull { it.id == id }
    var look by remember { mutableStateOf<WidgetLook?>(null) }
    LaunchedEffect(id) { look = withContext(Dispatchers.IO) { c.looks.read(id) } }
    val now = look
    val saving = remember { Mutex() }

    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(if (widget == null) stringResource(R.string.widget_options) else widgetName(context, all, widget), onBack = onBack)
        if (widget == null) {
            Group { GroupRow(stringResource(R.string.widget_gone), stringResource(R.string.widgets_none_sub), Icons.Outlined.Widgets) }
            return@Column
        }
        if (now == null) return@Column

        /** Saves what is chosen by then, one after the other, so the last choice is the one that stays. */
        fun save() {
            c.appScope.launch {
                val saved = saving.withLock {
                    val chosen = look ?: return@launch
                    if (SkyWidgets.all(context).none { it.id == id }) return@launch
                    withContext(Dispatchers.IO) { c.looks.write(id, chosen) }
                }
                if (saved) SkyWidgets.update(context, intArrayOf(id))
                else withContext(Dispatchers.Main) { Toast.makeText(context, R.string.widget_not_saved, Toast.LENGTH_LONG).show() }
            }
        }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val size = remember(maxWidth) { previewSize(context, widget, maxWidth.value - 2 * Gutter.value - 2 * PREVIEW_EDGE) }
            // On a tall screen the previews stay in sight while the options scroll under them, smaller when they have to be:
            // more than half of the screen is the options'.
            val stays = maxHeight >= 560.dp
            // What the clock widget shows stands in its middle: without a card there is nothing to see above and under it.
            val tall = if (widget.clock && !now.card) size.height.coerceAtMost(CLOCK_TALL) else size.height
            val scale = if (stays) ((maxHeight.value * 0.4f - 4 * PREVIEW_EDGE - 30) / (2 * tall)).coerceAtMost(1f) else 1f
            Column(Modifier.fillMaxSize()) {
                if (stays) Previews(widget.clock, now, size, tall, scale)
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
                    if (!stays) Previews(widget.clock, now, size, tall, scale)
                    Options(widget.clock, now, show = { look = it }, save = ::save)
                }
            }
        }
    }
}

private const val PREVIEW_EDGE = 12f
private const val CLOCK_TALL = 160f

/** The size the widget has on the home screen, as far as it fits on the page. */
private fun previewSize(context: Context, w: SkyWidgets.Placed, room: Float): SizeF {
    val sizes = SkyWidgets.sizes(AppWidgetManager.getInstance(context), w.id, w.clock)
    // Upright: the narrowest of the sizes, which is also the tallest.
    val s = sizes.sortedWith(compareBy({ it.width }, { -it.height })).first()
    return SizeF(s.width.coerceAtMost(room).coerceAtLeast(40f), s.height.coerceIn(40f, 300f))
}

@Composable
private fun Previews(clock: Boolean, look: WidgetLook, size: SizeF, tall: Float, scale: Float) {
    val context = LocalContext.current
    // Also drawn again when the phone changes between light and dark, its language or text size, or between 12 and 24 hours.
    val configuration = LocalConfiguration.current
    var halfDay by remember { mutableStateOf(!DateFormat.is24HourFormat(context)) }
    LifecycleResumeEffect(Unit) {
        halfDay = !DateFormat.is24HourFormat(context)
        onPauseOrDispose { }
    }
    var state by remember { mutableStateOf<WidgetState?>(null) }
    LaunchedEffect(configuration, halfDay) { state = withContext(Dispatchers.Default) { SkyWidgets.state(context) } }
    Column(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 6.dp)) {
        for (light in listOf(true, false)) {
            val says = stringResource(if (light) R.string.widget_preview_light else R.string.widget_preview_dark)
            Box(
                Modifier
                    .padding(vertical = 4.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(if (light) listOf(Color(0xFFF7F3EA), Color(0xFFD5E3F1)) else listOf(Color(0xFF26324A), Color(0xFF0E1218))))
                    .clearAndSetSemantics { contentDescription = says }
                    .padding(vertical = PREVIEW_EDGE.dp),
                contentAlignment = Alignment.Center,
            ) {
                val s = state
                Box(Modifier.size((size.width * scale).dp, (tall * scale).dp), contentAlignment = Alignment.Center) {
                    if (s != null) {
                        AndroidView(
                            factory = { FrameLayout(it) },
                            modifier = Modifier.requiredSize(size.width.dp, size.height.dp).graphicsLayer(scaleX = scale, scaleY = scale),
                            update = { box ->
                                val views = WidgetPen(context, s, live = false).draw(clock, look, listOf(size), if (light) Ground.Light else Ground.Dark)
                                box.removeAllViews()
                                box.addView(views.apply(context, box), ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Options(clock: Boolean, look: WidgetLook, show: (WidgetLook) -> Unit, save: () -> Unit) {
    fun put(new: WidgetLook) {
        show(new)
        save()
    }
    Group(stringResource(R.string.pulse_appearance), footer = stringResource(R.string.widget_text_footer)) {
        GroupChoice(
            stringResource(R.string.widget_background),
            listOf(false to stringResource(R.string.widget_background_none), true to stringResource(R.string.widget_background_card)),
            look.card,
            icon = Icons.Outlined.Opacity,
        ) { put(look.copy(card = it)) }
        if (look.card) Strength(look.strength, onMove = { show(look.copy(strength = it)) }, onDone = save)
        GroupChoice(
            stringResource(R.string.widget_text_colour),
            listOf(TextColour.Auto to stringResource(R.string.widget_text_auto), TextColour.White to stringResource(R.string.widget_text_white), TextColour.Black to stringResource(R.string.widget_text_black)),
            look.text,
            icon = Icons.Outlined.FormatColorText,
        ) { put(look.copy(text = it)) }
        GroupSwitch(stringResource(R.string.widget_shadow), stringResource(R.string.widget_shadow_sub), look.shadow, Icons.Outlined.DarkMode) { put(look.copy(shadow = it)) }
        GroupChoice(
            stringResource(R.string.widget_size),
            listOf(WidgetSize.Small to stringResource(R.string.widget_size_small), WidgetSize.Normal to stringResource(R.string.widget_size_normal), WidgetSize.Large to stringResource(R.string.widget_size_large)),
            look.size,
            icon = Icons.Outlined.FormatSize,
        ) { put(look.copy(size = it)) }
        if (clock) {
            GroupChoice(
                stringResource(R.string.widget_clock_weight),
                listOf(ClockWeight.Light to stringResource(R.string.widget_weight_light), ClockWeight.Normal to stringResource(R.string.widget_weight_normal), ClockWeight.Bold to stringResource(R.string.widget_weight_bold)),
                look.weight,
                icon = Icons.Outlined.LineWeight,
            ) { put(look.copy(weight = it)) }
        }
        GroupSwitch(stringResource(R.string.widget_coloured), stringResource(R.string.widget_coloured_sub), look.coloured, Icons.Outlined.Palette) { put(look.copy(coloured = it)) }
    }
    // The lock page comes before this one, so here it is open: say what the home screen still shows.
    val lockHint = if (LocalContext.current.container.vault.enabled) stringResource(R.string.widget_lock_hint, stringResource(R.string.settings), stringResource(R.string.group_privacy), stringResource(R.string.hide_in_widgets)) else null
    Group(stringResource(R.string.widget_shows), footer = listOfNotNull(stringResource(R.string.widget_shows_footer), lockHint).joinToString("\n\n")) {
        if (clock) GroupSwitch(stringResource(R.string.widget_date), null, look.date, Icons.Outlined.CalendarMonth) { put(look.copy(date = it)) }
        GroupSwitch(stringResource(R.string.widget_condition), null, look.condition, Icons.Outlined.WbCloudy) { put(look.copy(condition = it)) }
        GroupSwitch(stringResource(R.string.place), null, look.place, Icons.Outlined.Place) { put(look.copy(place = it)) }
        GroupSwitch(stringResource(R.string.widget_range), null, look.range, Icons.Outlined.Thermostat) { put(look.copy(range = it)) }
        if (!clock) {
            GroupSwitch(stringResource(R.string.widget_hours), null, look.hours, Icons.Outlined.Schedule) { put(look.copy(hours = it)) }
            GroupSwitch(stringResource(R.string.widget_refresh_line), stringResource(R.string.widget_refresh_line_sub), look.refresh, Icons.Outlined.Refresh) { put(look.copy(refresh = it)) }
        }
    }
    if (look != WidgetLook()) Group { GroupRow(stringResource(R.string.widget_reset), icon = Icons.Outlined.Restore, onClick = { put(WidgetLook()) }) }
}

/** How solid the card is. Saved when the finger lets go. */
@Composable
private fun Strength(value: Int, onMove: (Int) -> Unit, onDone: () -> Unit) {
    val title = stringResource(R.string.widget_strength)
    Column(Modifier.fillMaxWidth().topDivider(CtrlColors.Outline).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = CtrlColors.Text, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Text(NumberFormat.getPercentInstance().format(value / 100.0), style = CtrlType.Data, color = CtrlColors.Muted)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onMove((it / 5).roundToInt() * 5) },
            onValueChangeFinished = onDone,
            valueRange = WidgetLook.STRENGTH.first.toFloat()..WidgetLook.STRENGTH.last.toFloat(),
            colors = SliderDefaults.colors(thumbColor = CtrlColors.Accent, activeTrackColor = CtrlColors.Accent, inactiveTrackColor = CtrlColors.ControlOutline),
            modifier = Modifier.height(48.dp).semantics { contentDescription = title },
        )
    }
}
