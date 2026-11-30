package com.wattwise.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

class WattWiseWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = WattWiseWidget()

    // The FIRST widget was just added: start refreshing, and fill it in right away.
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetScheduler.schedule(context)
        WidgetScheduler.refreshNow(context)
    }

    // The LAST widget was removed: stop doing background work nobody can see.
    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetScheduler.cancel(context)
    }
}