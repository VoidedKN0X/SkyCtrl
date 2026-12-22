package com.vknxworks.skyctrl.ui.settings

import com.vknxworks.skyctrl.ui.theme.CtrlColors
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.outlined.NotificationsOff
import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Masks
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Umbrella
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material.icons.outlined.WbCloudy
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.skyctrl.R
import com.vknxworks.skyctrl.background.BackgroundCheck
import com.vknxworks.skyctrl.background.Notifier
import com.vknxworks.skyctrl.container
import com.vknxworks.skyctrl.data.lock.LockVault
import com.vknxworks.skyctrl.data.settings.AppSettings
import com.vknxworks.skyctrl.data.settings.DAILY_TIMES
import com.vknxworks.skyctrl.data.settings.INTERVALS
import com.vknxworks.skyctrl.data.settings.LockTimeout
import com.vknxworks.skyctrl.data.weather.Units
import com.vknxworks.skyctrl.ui.components.Group
import com.vknxworks.skyctrl.ui.components.GroupChoice
import com.vknxworks.skyctrl.ui.components.GroupRow
import com.vknxworks.skyctrl.ui.components.GroupSwitch
import com.vknxworks.skyctrl.ui.components.ScreenTopBar
import com.vknxworks.skyctrl.ui.lock.AppLock
import com.vknxworks.skyctrl.ui.lock.PinRequest
import com.vknxworks.skyctrl.ui.lock.findActivity
import com.vknxworks.skyctrl.ui.places.rememberLocationSwitch
import com.vknxworks.skyctrl.ui.theme.PulseAccent
import com.vknxworks.skyctrl.data.share.ShareApp
import com.vknxworks.skyctrl.data.share.WeatherShare
import com.vknxworks.skyctrl.data.share.KvaesitsoShare
import com.vknxworks.skyctrl.data.share.Launcher
import com.vknxworks.skyctrl.ui.weather.Fmt
import com.vknxworks.skyctrl.ui.weather.refreshSelected
import kotlinx.coroutines.launch

/**
 * Settings, opened from the You page (tap the profile picture): where the weather comes from, units, what's shown,
 * location, notifications and the background check, backup and restore, storage, appearance, and privacy and
 * security (the app lock). SkyCtrl follows the phone's dark theme setting, like every Ctrl app on Android.
 */
@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val c = context.container
    val settings by c.settings.settings.collectAsStateWithLifecycle()
    fun set(after: () -> Unit = {}, transform: (AppSettings) -> AppSettings) {
        c.appScope.launch {
            c.settings.update(transform)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { after() }
        }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.settings))
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(top = 4.dp, bottom = 24.dp),
        ) {
            Group(stringResource(R.string.weather_source), footer = stringResource(R.string.weather_source_footer)) {
                GroupChoice(
                    stringResource(R.string.forecast_from),
                    listOf("open-meteo" to "Open-Meteo", "met" to "MET Norway"),
                    settings.source,
                    icon = Icons.Outlined.WbCloudy,
                ) { v -> set({ refreshSelected(context, true) }) { it.copy(source = v) } }
            }

            Group(stringResource(R.string.units)) {
                GroupChoice(stringResource(R.string.temperature), Units.TEMP, settings.tempUnit, icon = Icons.Outlined.Thermostat) { v -> set { it.copy(tempUnit = v) } }
                GroupChoice(
                    stringResource(R.string.wind_speed),
                    Units.WIND.map { if (it.first == "bft") it.first to stringResource(R.string.beaufort) else it },
                    settings.windUnit,
                    icon = Icons.Outlined.Air,
                ) { v -> set { it.copy(windUnit = v) } }
                GroupChoice(stringResource(R.string.precipitation), Units.PRECIP, settings.precipUnit, icon = Icons.Outlined.Umbrella) { v -> set { it.copy(precipUnit = v) } }
                GroupChoice(stringResource(R.string.pressure), Units.PRESSURE, settings.pressureUnit, icon = Icons.Outlined.Compress) { v -> set { it.copy(pressureUnit = v) } }
                GroupChoice(stringResource(R.string.distance), Units.DISTANCE, settings.distanceUnit, icon = Icons.Outlined.Straighten) { v -> set { it.copy(distanceUnit = v) } }
                GroupChoice(
                    stringResource(R.string.time),
                    listOf("system" to stringResource(R.string.like_the_phone), "24" to stringResource(R.string.hours_24), "12" to stringResource(R.string.hours_12)),
                    settings.clock,
                    icon = Icons.Outlined.Schedule,
                ) { v -> set { it.copy(clock = v) } }
            }

            Group(stringResource(R.string.show), footer = stringResource(R.string.show_footer)) {
                GroupSwitch(stringResource(R.string.animated_backgrounds), stringResource(R.string.animated_backgrounds_sub), settings.animations, Icons.Outlined.AutoAwesome) { v -> set { it.copy(animations = v) } }
                GroupSwitch(stringResource(R.string.air_quality_and_pollen), null, settings.airQuality, Icons.Outlined.Masks) { v -> set { it.copy(airQuality = v) } }
                GroupSwitch(stringResource(R.string.weather_warnings), null, settings.alertsShown, Icons.Outlined.WarningAmber) { v -> set { it.copy(alertsShown = v) } }
            }

            val setLocation = rememberLocationSwitch()
            Group(stringResource(R.string.location), footer = stringResource(R.string.location_footer)) {
                GroupSwitch(stringResource(R.string.current_location), stringResource(R.string.current_location_sub), settings.useLocation, Icons.Outlined.NearMe) { on ->
                    if (on != settings.useLocation) setLocation(on)
                }
            }

            NotificationsGroup(settings) { after, t -> set(after, t) }

            ShareGroup(settings)

            BackupGroup()

            Group(stringResource(R.string.storage), footer = stringResource(R.string.storage_footer)) {
                GroupRow(stringResource(R.string.clear_saved_forecasts), icon = Icons.Outlined.DeleteSweep, onClick = {
                    c.weather.clearAll()
                    refreshSelected(context, true)
                    Toast.makeText(context, R.string.cleared, Toast.LENGTH_SHORT).show()
                })
            }

            Group(stringResource(R.string.pulse_appearance)) {
                GroupSwitch(stringResource(R.string.pulse_wallpaper), stringResource(R.string.pulse_wallpaper_subtitle), checked = PulseAccent.enabled, onChange = { PulseAccent.set(it) })
                GroupSwitch(
                    stringResource(R.string.island_reduce_transparency),
                    stringResource(R.string.island_reduce_transparency_subtitle),
                    checked = PulseAccent.reduceTransparency,
                    onChange = { PulseAccent.changeReduceTransparency(it) },
                )
            }

            PrivacyAndSecurityGroup(settings)
        }
    }
}

/** Notifications and the background check ("Run in the background"). */
@Composable
private fun NotificationsGroup(settings: AppSettings, set: (() -> Unit, (AppSettings) -> AppSettings) -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val places by c.places.places.collectAsStateWithLifecycle()
    val apply = { BackgroundCheck.apply(context) }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) Toast.makeText(context, R.string.notifications_off_phone, Toast.LENGTH_LONG).show()
    }
    Group(stringResource(R.string.notifications), footer = stringResource(R.string.notifications_footer)) {
        GroupSwitch(stringResource(R.string.run_in_background), stringResource(R.string.run_in_background_sub), settings.background, Icons.Outlined.Refresh) { v ->
            set(apply) { it.copy(background = v) }
            if (v && !Notifier(context).allowed()) {
                AppLock.expectReturn()
                askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (settings.background) {
            // Notifications turned off for SkyCtrl (the question was declined, or in Android's settings): say so here
            // too, not only in a toast, with a way to turn them on. Checked again whenever the screen comes back.
            var allowed by remember { mutableStateOf(Notifier(context).allowed()) }
            androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
                allowed = Notifier(context).allowed()
                onPauseOrDispose { }
            }
            if (!allowed) {
                GroupRow(
                    stringResource(R.string.notifications_off_phone),
                    icon = Icons.Outlined.NotificationsOff,
                    iconTint = CtrlColors.Error,
                    showChevron = true,
                    onClick = {
                        AppLock.expectReturn()
                        runCatching {
                            context.startActivity(
                                android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName),
                            )
                        }
                    },
                )
            }
            GroupChoice(
                stringResource(R.string.how_often),
                INTERVALS.map { m ->
                    m to if (m < 60) context.getString(R.string.every_n_minutes, m)
                    else Fmt.plural(context, R.string.every_hour, R.string.every_n_hours, m / 60)
                },
                settings.refreshMinutes,
                icon = Icons.Outlined.Timer,
            ) { v -> set(apply) { it.copy(refreshMinutes = v) } }
            if (places.places.isNotEmpty()) {
                val cur = if (places.places.any { it.id == settings.notifyPlace }) settings.notifyPlace else ""
                GroupChoice(
                    stringResource(R.string.place),
                    listOf("" to stringResource(R.string.the_first_place)) + places.places.map { it.id to Fmt.placeTitle(context, it) },
                    cur,
                    icon = Icons.Outlined.Place,
                ) { v -> set({}) { it.copy(notifyPlace = v) } }
            }
            GroupSwitch(stringResource(R.string.weather_warnings), stringResource(R.string.notify_warnings_sub), settings.notifyAlerts, Icons.Outlined.WarningAmber) { v -> set({}) { it.copy(notifyAlerts = v) } }
            if (settings.notifyAlerts) {
                GroupChoice(
                    stringResource(R.string.warnings_from),
                    listOf(2 to stringResource(R.string.yellow_up), 3 to stringResource(R.string.orange_up), 4 to stringResource(R.string.red_only)),
                    settings.notifyAlertLevel,
                    icon = Icons.Outlined.WarningAmber,
                ) { v -> set({}) { it.copy(notifyAlertLevel = v) } }
            }
            GroupSwitch(stringResource(R.string.rain_soon), stringResource(R.string.rain_soon_sub), settings.notifyRain, Icons.Outlined.Umbrella) { v -> set({}) { it.copy(notifyRain = v) } }
            GroupSwitch(stringResource(R.string.current_weather), stringResource(R.string.current_weather_sub), settings.notifyCurrent, Icons.Outlined.WbSunny) { v ->
                set({
                    apply()
                    if (v) c.appScope.launch { BackgroundCheck.run(context) }
                }) { it.copy(notifyCurrent = v) }
            }
            GroupSwitch(stringResource(R.string.morning_forecast), stringResource(R.string.morning_forecast_sub), settings.notifyDaily, Icons.Outlined.CalendarMonth) { v -> set(apply) { it.copy(notifyDaily = v) } }
            if (settings.notifyDaily) {
                GroupChoice(stringResource(R.string.at), DAILY_TIMES.map { it to it }, settings.dailyTime, icon = Icons.Outlined.Schedule) { v -> set(apply) { it.copy(dailyTime = v) } }
            }
        }
    }
}

/** "Share weather": one switch per app on the phone that takes weather in Gadgetbridge's format; all off to begin with. */
@Composable
private fun ShareGroup(settings: AppSettings) {
    val context = LocalContext.current
    val c = context.container
    var apps by remember { mutableStateOf(emptyList<ShareApp>()) }
    var launchers by remember { mutableStateOf(emptyList<Launcher>()) }
    // Looked up again when the screen comes back: one may have been installed or removed meanwhile.
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        apps = WeatherShare.apps(context)
        launchers = KvaesitsoShare.launchers(context)
        onPauseOrDispose { }
    }
    Group(stringResource(R.string.share_weather), footer = stringResource(R.string.share_weather_footer)) {
        if (apps.isEmpty() && launchers.isEmpty()) GroupRow(stringResource(R.string.share_weather_none), stringResource(R.string.share_weather_none_sub), Icons.Outlined.Watch)
        for (app in apps) {
            GroupSwitch(app.label, stringResource(R.string.share_weather_app_sub), app.pkg in settings.shareWith, Icons.Outlined.Watch) { on ->
                c.appScope.launch { c.settings.update { it.copy(shareWith = if (on) it.shareWith + app.pkg else it.shareWith - app.pkg) } }
            }
        }
        for (l in launchers) {
            GroupSwitch(l.label, stringResource(R.string.kvaesitso_sub), l.approval in settings.kvaesitso, Icons.Outlined.Home) { on ->
                // Also drops an older approval of the same package (the launcher was installed again from elsewhere).
                val rest = { s: Set<String> -> s.filterNot { it.substringBefore('/') == l.approval.substringBefore('/') }.toSet() }
                c.appScope.launch { c.settings.update { it.copy(kvaesitso = if (on) rest(it.kvaesitso) + l.approval else rest(it.kvaesitso)) } }
            }
        }
    }
}

/** Privacy and security: the shared Ctrl series app lock, then hiding SkyCtrl in screenshots and Recents. */
@Composable
private fun PrivacyAndSecurityGroup(settings: AppSettings) {
    val context = LocalContext.current
    val c = context.container
    val bioAvailable = remember { AppLock.biometricAvailable(context) }
    val lockOn = c.vault.enabled
    Group(stringResource(R.string.group_privacy), footer = if (lockOn) stringResource(R.string.privacy_footer_locked) else null) {
        GroupSwitch(
            stringResource(R.string.app_lock),
            stringResource(R.string.app_lock_subtitle),
            checked = lockOn,
            icon = Icons.Outlined.Lock,
        ) { on -> AppLock.request = if (on) PinRequest.ENABLE else PinRequest.DISABLE }
        if (lockOn) {
            GroupRow(
                stringResource(R.string.lock_change_pin),
                stringResource(R.string.lock_change_pin_subtitle, LockVault.PIN_MIN),
                icon = Icons.Outlined.Password,
                showChevron = true,
                onClick = { AppLock.request = PinRequest.CHANGE },
            )
            GroupSwitch(
                stringResource(R.string.lock_fingerprint),
                stringResource(if (bioAvailable || c.vault.biometricEnabled) R.string.lock_fingerprint_subtitle else R.string.lock_fingerprint_unavailable),
                checked = c.vault.biometricEnabled,
                icon = Icons.Outlined.Fingerprint,
            ) { on ->
                if (!on) {
                    c.vault.disableBiometric()
                } else if (bioAvailable) {
                    val activity = context.findActivity()
                    val cipher = c.vault.biometricEnrolCipher()
                    if (activity == null || cipher == null) {
                        Toast.makeText(context, context.getString(R.string.lock_fingerprint_setup_failed), Toast.LENGTH_SHORT).show()
                    } else {
                        AppLock.biometricPrompt(
                            activity,
                            context.getString(R.string.lock_fingerprint_enable_title),
                            context.getString(R.string.lock_fingerprint_enable_subtitle),
                            cipher,
                        ) { unlocked ->
                            if (!c.vault.finishBiometricEnrol(unlocked)) {
                                Toast.makeText(context, context.getString(R.string.lock_fingerprint_setup_failed), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
            GroupChoice(
                stringResource(R.string.lock_again),
                LockTimeout.entries.map { it to stringResource(it.label) },
                settings.lockTimeout,
                icon = Icons.Outlined.Timer,
            ) { t -> c.appScope.launch { c.settings.update { it.copy(lockTimeout = t) } } }
        }
        GroupSwitch(
            stringResource(R.string.hide_screenshots),
            stringResource(R.string.hide_screenshots_subtitle),
            checked = settings.hideScreenshots,
            icon = Icons.Outlined.VisibilityOff,
        ) { on -> c.appScope.launch { c.settings.update { it.copy(hideScreenshots = on) } } }
        GroupSwitch(
            stringResource(R.string.hide_recents),
            stringResource(R.string.hide_recents_subtitle),
            checked = settings.hideRecents,
            icon = Icons.Outlined.Layers,
        ) { on -> c.appScope.launch { c.settings.update { it.copy(hideRecents = on) } } }
        GroupSwitch(
            stringResource(R.string.hide_in_widgets),
            stringResource(R.string.hide_in_widgets_sub),
            checked = settings.hideInWidgets,
            icon = Icons.Outlined.Widgets,
        ) { on -> c.appScope.launch { c.settings.update { it.copy(hideInWidgets = on) } } }
    }
}
