package com.wattwise

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.wattwise.background.AlertScheduler
import com.wattwise.background.NotificationChannels
import com.wattwise.widget.WidgetScheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class WattWiseApp : Application(), Configuration.Provider {

    // Hilt's "worker factory" lets our background job receive repositories and the engine.
    @Inject lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.create(this)     // safe to call every launch: existing channels aren't changed
        AlertScheduler.schedule(this)         // make sure the periodic check is queued
        if (WidgetScheduler.hasWidgets(this)) WidgetScheduler.schedule(this)
    }
}