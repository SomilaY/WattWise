package com.potplant.wattwise

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.wattwise.WattWiseNavHost
import com.wattwise.background.AlertScheduler
import com.wattwise.designsystem.theme.WattWiseTheme
import com.wattwise.widget.WidgetScheduler
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_OPEN_NOTIFICATIONS = "open_notifications"
    }

    private var openNotifications by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            openNotifications = intent?.getBooleanExtra(EXTRA_OPEN_NOTIFICATIONS, false) == true
        }

        setContent {
            WattWiseTheme {
                WattWiseNavHost(
                    openNotifications = openNotifications,
                    onNotificationsOpened = { openNotifications = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_NOTIFICATIONS, false)) openNotifications = true
    }

    override fun onStart() {
        super.onStart()
        AlertScheduler.runNow(this)
    }

    // The user is leaving the app. Anything they just changed should show on the widget.
    override fun onStop() {
        super.onStop()
        if (WidgetScheduler.hasWidgets(this)) WidgetScheduler.refreshNow(this)
    }
}
