package com.vknxworks.skyctrl.ui.places

import com.vknxworks.skyctrl.ui.nav.rememberEditorPage
import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.skyctrl.R
import com.vknxworks.skyctrl.container
import com.vknxworks.skyctrl.data.api.ApiException
import com.vknxworks.skyctrl.data.api.Failure
import com.vknxworks.skyctrl.data.api.Geocode
import com.vknxworks.skyctrl.data.places.Place
import com.vknxworks.skyctrl.data.weather.PlaceState
import com.vknxworks.skyctrl.data.weather.Units
import com.vknxworks.skyctrl.data.weather.WeatherRepository
import com.vknxworks.skyctrl.data.weather.nowSeconds
import com.vknxworks.skyctrl.ui.components.ConfirmDialog
import com.vknxworks.skyctrl.ui.components.CtrlAlertDialog
import com.vknxworks.skyctrl.ui.components.CtrlBottomSheet
import com.vknxworks.skyctrl.ui.components.CtrlCard
import com.vknxworks.skyctrl.ui.components.CtrlSquareButton
import com.vknxworks.skyctrl.ui.components.CtrlTextField
import com.vknxworks.skyctrl.ui.components.Group
import com.vknxworks.skyctrl.ui.components.GroupRow
import com.vknxworks.skyctrl.ui.components.GroupSwitch
import com.vknxworks.skyctrl.ui.components.MessageView
import com.vknxworks.skyctrl.ui.components.TabTitle
import com.vknxworks.skyctrl.ui.components.bottomClearance
import com.vknxworks.skyctrl.ui.nav.LocalNavigator
import com.vknxworks.skyctrl.ui.nav.LocalTabs
import com.vknxworks.skyctrl.ui.nav.PlacesRoute
import com.vknxworks.skyctrl.ui.nav.ScrollToTopOnReselect
import com.vknxworks.skyctrl.ui.nav.SearchRoute
import com.vknxworks.skyctrl.ui.theme.CtrlColors
import com.vknxworks.skyctrl.ui.theme.Gutter
import com.vknxworks.skyctrl.ui.weather.Fmt
import com.vknxworks.skyctrl.ui.weather.SecondaryButton
import com.vknxworks.skyctrl.ui.weather.WeatherIcon
import com.vknxworks.skyctrl.ui.weather.rememberNow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Turning "Current location" on: first SkyCtrl's own question (what it does with your location), then Android's
 * permission prompt for the approximate location. Off: the place goes. Returns the switch's handler.
 */
@Composable
fun rememberLocationSwitch(): (Boolean) -> Unit {
    val context = LocalContext.current
    val c = context.container
    var asking by remember { mutableStateOf(false) }
    fun turnOn() {
        c.appScope.launch {
            if (!c.settings.update { it.copy(useLocation = true) }) return@launch notSaved(context)
            c.places.update { it.withHere(true).copy(selected = Place.HERE) }
            c.weather.refresh(Place.HERE, true) { ok ->
                if (!ok) c.weather.state(Place.HERE).error?.let { Toast.makeText(context, Fmt.failure(it), Toast.LENGTH_LONG).show() }
            }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) turnOn() else Toast.makeText(context, R.string.err_location_off_app, Toast.LENGTH_LONG).show()
    }
    if (asking) {
        CtrlAlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.use_location_title), style = MaterialTheme.typography.titleLarge) },
            text = { Text(stringResource(R.string.use_location_body), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    asking = false
                    if (c.locator.allowed()) turnOn() else {
                        com.vknxworks.skyctrl.ui.lock.AppLock.expectReturn()
                        permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                }) { Text(stringResource(R.string.allow)) }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.not_now), color = CtrlColors.Text) } },
        )
    }
    return { on ->
        if (on) {
            asking = true
        } else {
            c.appScope.launch {
                if (!c.settings.update { it.copy(useLocation = false) }) return@launch notSaved(context)
                c.places.update { it.withHere(false) }
                c.weather.forget(Place.HERE)
            }
        }
    }
}

/** Places: "Current location" (only when you allow it), then your places in your order, each with its weather now. */
@Composable
fun PlacesScreen() {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val settings by c.settings.settings.collectAsStateWithLifecycle()
    val places by c.places.places.collectAsStateWithLifecycle()
    val states by c.weather.states.collectAsStateWithLifecycle()
    val setLocation = rememberLocationSwitch()
    val list = rememberLazyListState()
    ScrollToTopOnReselect(PlacesRoute, list)
    var menu by remember { mutableStateOf<Place?>(null) }
    // In memory only, and still there after a page opened from outside lay on top.
    val page = rememberEditorPage()
    var renaming by remember(page) { page.keep("renaming") { mutableStateOf<Place?>(null) } }
    val newName = remember(page) { page.keep("name") { mutableStateOf("") } }
    var removing by remember { mutableStateOf<Place?>(null) }
    // Every place's weather now, refreshed when it's old (when you look at the list).
    LaunchedEffect(places.places.map { it.id }) {
        places.places.forEach { c.weather.ensureLoaded(it.id); c.weather.refresh(it.id, false) }
    }
    Column(Modifier.fillMaxSize()) {
        TabTitle(stringResource(R.string.places), Modifier.statusBarsPadding()) {
            CtrlSquareButton(Icons.Outlined.Add, stringResource(R.string.add_a_place), onClick = { nav.navigate(SearchRoute) })
        }
        LazyColumn(Modifier.fillMaxSize(), state = list) {
            item {
                Group(footer = stringResource(R.string.location_footer_places)) {
                    GroupSwitch(stringResource(R.string.current_location), stringResource(R.string.current_location_sub), settings.useLocation, Icons.Outlined.NearMe) { on ->
                        if (on != settings.useLocation) setLocation(on)
                    }
                }
            }
            if (places.places.isEmpty()) {
                item {
                    MessageView(
                        Icons.Outlined.Place, stringResource(R.string.no_places_yet), stringResource(R.string.no_places_body),
                        Modifier.padding(top = 12.dp), actionLabel = stringResource(R.string.add_a_place), onAction = { nav.navigate(SearchRoute) },
                    )
                }
            } else {
                itemsIndexed(places.places, key = { _, p -> p.id }) { _, p ->
                    PlaceCard(p, states[p.id] ?: PlaceState(), p.id == places.selected, onMenu = { menu = p })
                }
                item {
                    SecondaryButton(stringResource(R.string.add_a_place), Icons.Outlined.Add, Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 12.dp)) { nav.navigate(SearchRoute) }
                }
            }
            item { Spacer(Modifier.bottomClearance()) }
        }
    }
    menu?.let { p ->
        val list = places.places
        val i = list.indexOfFirst { it.id == p.id }
        CtrlBottomSheet(onDismissRequest = { menu = null }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(Fmt.placeTitle(context, p), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
                Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
                    if (!p.isHere) {
                        GroupRow(stringResource(R.string.rename), icon = Icons.Outlined.Edit, onClick = { menu = null; newName.value = p.nickname.orEmpty(); renaming = p })
                        if (i > 0 && list.getOrNull(i - 1)?.isHere != true) GroupRow(stringResource(R.string.move_up), icon = Icons.Outlined.ArrowUpward, onClick = { menu = null; c.places.update { it.shift(p.id, -1) } })
                        if (i + 1 < list.size) GroupRow(stringResource(R.string.move_down), icon = Icons.Outlined.ArrowDownward, onClick = { menu = null; c.places.update { it.shift(p.id, 1) } })
                    }
                    if (settings.notifyPlace != p.id) {
                        GroupRow(stringResource(R.string.use_for_notifications), icon = Icons.Outlined.Notifications, onClick = {
                            menu = null
                            c.appScope.launch { c.settings.update { it.copy(notifyPlace = p.id) } }
                        })
                    }
                    if (p.isHere) {
                        GroupRow(stringResource(R.string.turn_off_current_location), icon = Icons.Outlined.LocationOff, iconTint = CtrlColors.Error, titleColor = CtrlColors.Error, onClick = { menu = null; setLocation(false) })
                    } else {
                        GroupRow(stringResource(R.string.remove), icon = Icons.Outlined.Delete, iconTint = CtrlColors.Error, titleColor = CtrlColors.Error, onClick = { menu = null; removing = p })
                    }
                }
            }
        }
    }
    removing?.let { p ->
        ConfirmDialog(
            title = stringResource(R.string.remove_place, Fmt.placeTitle(context, p)),
            body = stringResource(R.string.remove_place_body),
            confirm = stringResource(R.string.remove),
            onDismiss = { removing = null },
            onConfirm = {
                removing = null
                c.places.update { it.remove(p.id) }
                c.weather.forget(p.id)
            },
        )
    }
    renaming?.let { p -> RenameDialog(p, newName, onDismiss = { renaming = null }) { name -> renaming = null; c.places.update { it.withNickname(p.id, name.trim().take(60)) } } }
}

@Composable
private fun PlaceCard(place: Place, st: PlaceState, selected: Boolean, onMenu: () -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val tabs = LocalTabs.current
    val settings by c.settings.settings.collectAsStateWithLifecycle()
    val u = Fmt.units(context, settings)
    val now = rememberNow()
    val fc = st.forecast
    val sub = when {
        fc != null -> buildString {
            append(context.getString(Fmt.cond(fc.current.cond)))
            fc.today(now)?.let { append(" · ${Units.temp(u, it.max)} / ${Units.temp(u, it.min)}") }
            if (fc.activeAlerts(now).isNotEmpty()) append(" · ⚠")
        }
        st.error != null -> context.getString(Fmt.failure(st.error))
        else -> Fmt.placeSubtitle(context, place)
    }
    CtrlCard(
        Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 8.dp).then(if (selected) Modifier else Modifier),
        padding = PaddingValues(0.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).clip(androidx.compose.foundation.shape.RoundedCornerShape(22.dp)).clickable {
                    c.places.select(place.id)
                    tabs(0)
                }.padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (fc != null) WeatherIcon(fc.current.cond, fc.current.day, Modifier.size(40.dp))
                else Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Place, null, Modifier.size(24.dp), tint = CtrlColors.Muted) }
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (place.isHere) Icon(Icons.Outlined.NearMe, null, Modifier.size(16.dp), tint = CtrlColors.AccentText)
                        Text(
                            Fmt.placeTitle(context, place), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = if (selected) CtrlColors.AccentText else CtrlColors.Text,
                        )
                    }
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!place.isHere && place.nickname != null) Text(place.name, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (fc != null) Text(Units.temp(u, fc.current.temp), style = MaterialTheme.typography.headlineSmall)
            }
            IconButton(onClick = onMenu) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more), tint = CtrlColors.Muted) }
        }
    }
}

@Composable
private fun RenameDialog(place: Place, name: androidx.compose.runtime.MutableState<String>, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by name
    CtrlAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.rename_body, place.name), style = MaterialTheme.typography.bodyMedium)
                CtrlTextField(
                    value = text,
                    onValueChange = { text = it.take(60) },
                    singleLine = true,
                    placeholder = { Text(place.name) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = CtrlColors.Text) } },
    )
}

/** Search for a place by name and add it. */
@Composable
fun SearchScreen() {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val tabs = LocalTabs.current
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Place>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var searching by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val hint = stringResource(R.string.search_hint)
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    // Searches a moment after you stop typing.
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.codePointCount(0, q.length) < 2) {
            results = emptyList()
            status = null
            searching = false
            return@LaunchedEffect
        }
        delay(400)
        searching = true
        try {
            val list = Geocode.search(q, WeatherRepository.language())
            results = list
            status = if (list.isEmpty()) context.getString(R.string.no_places_found) else null
        } catch (e: ApiException) {
            results = emptyList()
            status = context.getString(Fmt.failure(e.failure))
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            results = emptyList()
            status = context.getString(Fmt.failure(Failure.NETWORK))
        } finally {
            searching = false
        }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Gutter, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            CtrlSquareButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), onClick = nav::back)
            Spacer(Modifier.size(12.dp))
            CtrlTextField(
                value = query,
                onValueChange = { query = it.take(100) },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.city_town_village)) },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = { if (searching) CircularProgressIndicator(Modifier.size(18.dp), color = CtrlColors.AccentText, strokeWidth = 2.dp) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Search),
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
        }
        LazyColumn(Modifier.fillMaxSize().navigationBarsPadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Text(
                    status ?: if (results.isEmpty()) hint else "",
                    style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted,
                    modifier = Modifier.padding(horizontal = Gutter + 16.dp, vertical = 8.dp),
                )
            }
            if (results.isNotEmpty()) {
                item {
                    Group {
                        results.forEach { p ->
                            GroupRow(p.name, Fmt.placeSubtitle(context, p), icon = Icons.Outlined.Place, showChevron = true, onClick = {
                                c.places.update { it.add(p) }
                                Toast.makeText(context, context.getString(R.string.added_place, p.name), Toast.LENGTH_SHORT).show()
                                nav.back()
                                tabs(0)
                            })
                        }
                    }
                }
            }
        }
    }
}

private suspend fun notSaved(context: android.content.Context) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
    Toast.makeText(context, R.string.not_saved, Toast.LENGTH_LONG).show()
}
