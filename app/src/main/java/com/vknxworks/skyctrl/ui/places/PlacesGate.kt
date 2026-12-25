package com.vknxworks.skyctrl.ui.places

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.skyctrl.R
import com.vknxworks.skyctrl.container
import com.vknxworks.skyctrl.ui.components.ConfirmDialog
import com.vknxworks.skyctrl.ui.components.CtrlSecondaryButton
import com.vknxworks.skyctrl.ui.components.LocalBottomClearance
import com.vknxworks.skyctrl.ui.components.MessageView
import com.vknxworks.skyctrl.ui.components.bottomClearance
import com.vknxworks.skyctrl.ui.settings.BackupGroup
import kotlinx.coroutines.launch

/** The tabs about your places; while those can't be opened: why, what to try, and starting empty as your own choice. */
@Composable
fun PlacesGate(content: @Composable () -> Unit) {
    val c = LocalContext.current.container
    val unreadable by c.places.unreadable.collectAsStateWithLifecycle()
    val mayStart by c.places.mayStartEmpty.collectAsStateWithLifecycle()
    if (!unreadable) {
        content()
        return
    }
    var asking by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().bottomClearance()) {
        CompositionLocalProvider(LocalBottomClearance provides 0.dp) {
            MessageView(
                Icons.Outlined.Lock, stringResource(R.string.unreadable_title), stringResource(R.string.unreadable_body),
                actionLabel = stringResource(R.string.try_again), onAction = { c.appScope.launch { c.places.retry() } },
            )
        }
        BackupGroup()
        if (mayStart) CtrlSecondaryButton(onClick = { asking = true }, modifier = Modifier.fillMaxWidth().padding(24.dp)) { Text(stringResource(R.string.unreadable_start)) }
    }
    if (asking) {
        ConfirmDialog(
            stringResource(R.string.unreadable_start_title), stringResource(R.string.unreadable_start_body), stringResource(R.string.unreadable_start),
            onDismiss = { asking = false }, onConfirm = { asking = false; c.appScope.launch { c.places.startEmpty() } },
        )
    }
}
