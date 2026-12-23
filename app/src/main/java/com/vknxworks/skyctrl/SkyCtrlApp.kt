package com.vknxworks.skyctrl

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.vknxworks.skyctrl.ui.lock.AppLock

class SkyCtrlApp : Application() {
    lateinit var container: AppContainer
        private set

    /** False for the short moment in which a provider can already be asked something and [container] isn't there yet. */
    val started: Boolean get() = ::container.isInitialized

    /** "Forgot PIN?" is finished here, before Android starts anything else of the app. */
    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(base)
        com.vknxworks.skyctrl.data.lock.LockReset.finish(this)
    }

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        com.vknxworks.skyctrl.data.lock.LockReset.tellIfFailed(this)
        // The app lock: locks after the chosen time away ("Lock again").
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                AppLock.onForeground(container.vault.enabled, container.settings.settings.value.lockTimeout.millis)
            }

            override fun onStop(owner: LifecycleOwner) {
                AppLock.onBackground(container.vault.enabled, container.settings.settings.value.lockTimeout.millis)
            }
        })
    }
}
