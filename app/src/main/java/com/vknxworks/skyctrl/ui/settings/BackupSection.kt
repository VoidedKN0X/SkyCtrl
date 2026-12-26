package com.vknxworks.skyctrl.ui.settings

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.vknxworks.skyctrl.BuildConfig
import com.vknxworks.skyctrl.R
import com.vknxworks.skyctrl.background.BackgroundCheck
import com.vknxworks.skyctrl.container
import com.vknxworks.skyctrl.data.settings.BackupFormatException
import com.vknxworks.skyctrl.data.settings.SettingsBackup
import com.vknxworks.skyctrl.data.settings.SettingsBackups
import com.vknxworks.skyctrl.ui.components.CtrlAlertDialog
import com.vknxworks.skyctrl.ui.components.Group
import com.vknxworks.skyctrl.ui.components.GroupRow
import com.vknxworks.skyctrl.ui.lock.AppLock
import com.vknxworks.skyctrl.ui.theme.CtrlColors
import com.vknxworks.skyctrl.ui.theme.PulseAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit

/**
 * Backup and restore of your places and settings as a JSON file in a place you pick, in SkyCtrl for Linux's format.
 * The file never holds the app lock's PIN or keys, or where you are; restoring one says what it replaces and asks
 * first, and privacy settings only get stricter.
 */
@Composable
fun BackupGroup() {
    val context = LocalContext.current
    val c = context.container
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<SettingsBackup?>(null) }

    fun toast(id: Int) = Toast.makeText(context, id, Toast.LENGTH_LONG).show()

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val app = context.applicationContext
        // In the app's scope, so leaving Settings right after picking the file doesn't cut the file short.
        c.appScope.launch {
            // Android may have ended SkyCtrl while the file was picked: then both are only being read now, or can't be.
            c.settings.loaded.first { it }
            val own = c.settings.settings.value.takeIf { it.own }
            val places = c.places.known()
            if (own == null || places == null) {
                withContext(Dispatchers.IO) { com.vknxworks.skyctrl.data.ChosenFile.deleteIfEmpty(app.contentResolver, uri) }
                withContext(Dispatchers.Main) { Toast.makeText(app, if (own == null) R.string.settings_unreadable else R.string.unreadable_title, Toast.LENGTH_LONG).show() }
                return@launch
            }
            val text = SettingsBackups.export(
                SettingsBackups.from(places, own, PulseAccent.enabled, PulseAccent.reduceTransparency, BuildConfig.VERSION_NAME, OffsetDateTime.now().truncatedTo(ChronoUnit.MINUTES).toString()),
            )
            val ok = runCatching {
                withContext(Dispatchers.IO) {
                    app.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) } ?: error("no stream")
                }
            }.isSuccess
            withContext(Dispatchers.Main) {
                Toast.makeText(app, if (ok) R.string.backup_saved else R.string.backup_save_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = runCatching {
                val text = withContext(Dispatchers.IO) { readSmall(context, uri) } ?: throw BackupFormatException(newer = false)
                SettingsBackups.parse(text)
            }
            result.onSuccess { pending = it }.onFailure { e ->
                toast(if (e is BackupFormatException && e.newer) R.string.backup_too_new else R.string.backup_not_valid)
            }
        }
    }

    val unreadable by c.places.unreadable.collectAsStateWithLifecycle()
    val noSettings by c.settings.safe.unreadable.collectAsStateWithLifecycle()
    Group(stringResource(R.string.backup_title), footer = stringResource(R.string.backup_footer)) {
        // Without the places or the settings it would be a backup of nothing.
        if (!unreadable && !noSettings) GroupRow(
            stringResource(R.string.backup_save),
            stringResource(R.string.backup_save_sub),
            icon = Icons.Outlined.FileDownload,
            onClick = { AppLock.expectReturn(); save.launch("skyctrl-backup-${LocalDate.now()}.json") },
        )
        GroupRow(
            stringResource(R.string.backup_restore),
            stringResource(R.string.backup_restore_sub),
            icon = Icons.Outlined.FileUpload,
            onClick = { AppLock.expectReturn(); open.launch(arrayOf("application/json", "text/*", "application/octet-stream")) },
        )
    }

    pending?.let { b ->
        val current = c.places.places.value.places.count { !it.isHere }
        CtrlAlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(stringResource(R.string.backup_restore_title), style = MaterialTheme.typography.titleLarge) },
            text = { Text(stringResource(R.string.backup_restore_body, b.created?.take(10) ?: "?", b.places.size, current), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    val app = context.applicationContext
                    // In the app's scope, so leaving Settings straight away doesn't stop the restore halfway.
                    c.appScope.launch {
                        // Asked once more; what still can't be opened is kept aside, and the backup starts the new list.
                        if (c.settings.safe.unreadable.value || !c.places.retry() && !c.places.startEmpty()) {
                            withContext(Dispatchers.Main) { Toast.makeText(app, R.string.not_saved, Toast.LENGTH_LONG).show() }
                            return@launch
                        }
                        // The settings first: when those can't be saved, the places stay as they are too.
                        if (!c.settings.update { SettingsBackups.apply(b.settings, it) }) {
                            withContext(Dispatchers.Main) { Toast.makeText(app, R.string.not_saved, Toast.LENGTH_LONG).show() }
                            return@launch
                        }
                        c.places.update { SettingsBackups.applyPlaces(it, b) }
                        withContext(Dispatchers.Main) {
                            b.settings.wallpaperColour?.let { PulseAccent.set(it) }
                            b.settings.reduceTransparency?.let { PulseAccent.changeReduceTransparency(it) }
                            BackgroundCheck.apply(app)
                            Toast.makeText(app, R.string.backup_restored, Toast.LENGTH_LONG).show()
                        }
                    }
                }) { Text(stringResource(R.string.backup_restore_confirm)) }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(stringResource(R.string.cancel), color = CtrlColors.Text) } },
        )
    }
}

private fun readSmall(context: Context, uri: Uri): String? =
    context.contentResolver.openInputStream(uri)?.use { input ->
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > SettingsBackups.MAX_BYTES) return@use null
        }
        out.toString(Charsets.UTF_8.name())
    }
