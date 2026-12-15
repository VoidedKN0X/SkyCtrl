package com.vknxworks.skyctrl.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Public
import com.vknxworks.skyctrl.container
import com.vknxworks.skyctrl.ui.weather.Fmt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.skyctrl.BuildConfig
import com.vknxworks.skyctrl.R
import com.vknxworks.skyctrl.ui.components.ConfirmDialog
import com.vknxworks.skyctrl.ui.components.Group
import com.vknxworks.skyctrl.ui.components.GroupRow
import com.vknxworks.skyctrl.ui.components.CtrlAlertDialog
import com.vknxworks.skyctrl.ui.components.CtrlButton
import com.vknxworks.skyctrl.ui.components.CtrlSquareButton
import com.vknxworks.skyctrl.ui.components.SectionLabel
import com.vknxworks.skyctrl.ui.theme.CtrlColors
import com.vknxworks.skyctrl.ui.theme.CtrlType
import com.vknxworks.skyctrl.ui.lock.AppLock
import com.vknxworks.skyctrl.ui.nav.LocalNavigator
import com.vknxworks.skyctrl.ui.nav.SettingsRoute
import com.vknxworks.skyctrl.ui.theme.Gutter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.time.LocalDate
import java.util.Date

private const val SPONSOR_URL = "https://github.com/sponsors/VoidedKN0X"
private const val REPO_URL = "https://github.com/VoidedKN0X/SkyCtrl"
private const val ISSUES_URL = "https://github.com/VoidedKN0X/SkyCtrl/issues"
private const val LICENCE_URL = "https://www.gnu.org/licenses/gpl-3.0.html"

/**
 * The You page, opened from the profile picture on every tab. SkyCtrl has no accounts, so
 * the card at the top is this phone. Then the way into Settings, and the About section every Ctrl app ends with.
 */
@Composable
fun YouScreen() {
    val context = LocalContext.current
    val nav = LocalNavigator.current
    val tabs = com.vknxworks.skyctrl.ui.nav.LocalTabs.current
    val c = context.container
    val places by c.places.places.collectAsStateWithLifecycle()
    val settings by c.settings.settings.collectAsStateWithLifecycle()
    val deviceName = remember {
        runCatching { android.provider.Settings.Global.getString(context.contentResolver, android.provider.Settings.Global.DEVICE_NAME) }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: listOf(Build.MANUFACTURER.replaceFirstChar { it.uppercase() }, Build.MODEL).distinct().joinToString(" ").trim()
    }

    fun open(url: String) {
        try {
            // Opening the browser from here doesn't count as leaving SkyCtrl for the app lock.
            AppLock.expectReturn()
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Close button and a mono PROFILE label, like every Ctrl app's profile page.
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Gutter, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CtrlSquareButton(Icons.Outlined.Close, stringResource(R.string.back), onClick = nav::back)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { SectionLabel(stringResource(R.string.label_profile)) }
            Spacer(Modifier.size(44.dp))
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 10.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(68.dp).clip(RoundedCornerShape(22.dp)).background(CtrlColors.Accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.PhoneAndroid, null, Modifier.size(30.dp), tint = CtrlColors.OnAccent)
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        deviceName.ifBlank { stringResource(R.string.you_this_phone) },
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        Fmt.plural(context, R.string.n_places_one, R.string.n_places_other, places.places.size) + " · " + Fmt.sourceName(settings.source),
                        style = CtrlType.Data,
                        color = CtrlColors.Muted,
                    )
                }
            }

            Group(stringResource(R.string.label_app)) {
                GroupRow(
                    stringResource(R.string.settings),
                    stringResource(R.string.settings_subtitle),
                    icon = Icons.Outlined.Tune,
                    showChevron = true,
                    onClick = { nav.navigate(SettingsRoute) },
                )
                GroupRow(
                    stringResource(R.string.places),
                    stringResource(R.string.places_sub),
                    icon = Icons.Outlined.Place,
                    showChevron = true,
                    onClick = { nav.back(); tabs(3) },
                )
            }

            Group(stringResource(R.string.where_weather_from), footer = stringResource(R.string.where_weather_from_footer)) {
                listOf(
                    Triple("Open-Meteo", R.string.src_open_meteo, "https://open-meteo.com/"),
                    Triple("MET Norway", R.string.src_met, "https://api.met.no/"),
                    Triple("MeteoAlarm", R.string.src_meteoalarm, "https://meteoalarm.org/"),
                    Triple("GISCO (Eurostat)", R.string.src_gisco, "https://gisco-services.ec.europa.eu/"),
                ).forEach { (name, sub, url) ->
                    GroupRow(name, stringResource(sub), icon = Icons.Outlined.Public, showChevron = true, onClick = { open(url) })
                }
            }

            Group(stringResource(R.string.group_about)) {
                GroupRow(
                    stringResource(R.string.bugs_title),
                    stringResource(R.string.bugs_subtitle),
                    icon = Icons.Outlined.BugReport,
                    showChevron = true,
                    onClick = { open(ISSUES_URL) },
                )
                GroupRow(
                    stringResource(R.string.source_title),
                    stringResource(R.string.source_subtitle),
                    icon = Icons.Outlined.Code,
                    showChevron = true,
                    onClick = { open(REPO_URL) },
                )
                GroupRow(
                    stringResource(R.string.licence_title),
                    stringResource(R.string.licence_subtitle),
                    icon = Icons.Outlined.Gavel,
                    value = "GPL-3.0",
                    onClick = { open(LICENCE_URL) },
                )
            }

            Column(
                Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CtrlButton(
                    stringResource(R.string.support_title),
                    onClick = { open(SPONSOR_URL) },
                    icon = Icons.Outlined.FavoriteBorder,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(R.string.label_footer_badges).uppercase(),
                    style = CtrlType.Label.copy(letterSpacing = 0.12.em),
                    color = CtrlColors.Muted,
                    textAlign = TextAlign.Center,
                )
                Text(
                    stringResource(R.string.about_footer, BuildConfig.VERSION_NAME),
                    style = CtrlType.Data,
                    color = CtrlColors.Muted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
