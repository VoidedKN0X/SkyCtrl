package com.vknxworks.skyctrl.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.vknxworks.skyctrl.container
import com.vknxworks.skyctrl.showGuarded
import com.vknxworks.skyctrl.ui.lock.AppLock
import com.vknxworks.skyctrl.ui.settings.WidgetOptionsScreen
import com.vknxworks.skyctrl.ui.theme.pulseBackground

/**
 * The options of one widget, opened from the launcher ("reconfigure"). Android opens it; it only takes the number of a
 * widget of SkyCtrl that is there, and shows nothing while the app lock is on.
 */
class WidgetOptionsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(RESULT_CANCELED)
        if (SkyWidgets.all(this).none { it.id == id }) {
            finish()
            return
        }
        // Left without changing anything it is still a good widget: a launcher that opens this while placing one keeps it.
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        showGuarded {
            Surface(Modifier.fillMaxSize().pulseBackground(), color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) {
                Box(Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal))) {
                    WidgetOptionsScreen(id, onBack = ::finish)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AppLock.onMainScreenShown(container.vault.enabled, container.settings.settings.value.lockTimeout.millis)
    }
}
