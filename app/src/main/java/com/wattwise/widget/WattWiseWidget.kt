package com.wattwise.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.potplant.wattwise.MainActivity
import com.wattwise.domain.engine.LifespanLevel

// The two layouts. Android picks the largest one that fits the space the user gave the widget.
private val SmallSize = DpSize(110.dp, 110.dp)
private val WideSize = DpSize(250.dp, 110.dp)

class WattWiseWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(setOf(SmallSize, WideSize))

    // Called whenever the widget needs drawing: first placed, resized, or told to update.
    // The data is loaded FIRST (it's slow), then handed to the drawing code.
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = WidgetDataLoader.load(context)
        provideContent {
            GlanceTheme(colors = WattWiseGlanceColors) {
                WidgetContent(state, context)
            }
        }
    }
}

// Use semantic theme colors so each status stays legible in light and dark mode.
@Composable
private fun LifespanLevel.color(): ColorProvider = when (this) {
    LifespanLevel.HEALTHY -> GlanceTheme.colors.tertiary
    LifespanLevel.CAUTION -> GlanceTheme.colors.secondary
    LifespanLevel.CRITICAL -> GlanceTheme.colors.error
}

@Composable
private fun WidgetContent(state: WidgetState, context: Context) {
    val wide = LocalSize.current.width >= WideSize.width

    // One sentence for TalkBack, so the widget reads as a single useful thing.
    val description = when (state) {
        is WidgetState.Ready -> state.summary
        is WidgetState.NeedsReading -> "WattWise. ${state.hint}. ${state.updated}. Tap to open the app."
        WidgetState.NeedsSetup -> "WattWise. Open the app to finish setting up."
        WidgetState.Postpaid -> "WattWise. The countdown is for prepaid meters."
        WidgetState.Error -> "WattWise. Couldn't load your data. Tap to open the app."
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.surface)
            .cornerRadius(24.dp)                              // rounded on Android 12+, square on older versions
            .padding(14.dp)
            .clickable(actionStartActivity(Intent(context, MainActivity::class.java)))   // tap anywhere to open the app
            .semantics { contentDescription = description },
    ) {
        when (state) {
            is WidgetState.Ready -> if (wide) ReadyWide(state) else ReadySmall(state)
            is WidgetState.NeedsReading -> Message("Almost there", state.hint, state.updated)
            WidgetState.NeedsSetup -> Message("WattWise", "Open the app to finish setting up.", null)
            WidgetState.Postpaid -> Message("WattWise", "The countdown is for prepaid meters.", null)
            WidgetState.Error -> Message("WattWise", "Couldn't load your data. Tap to open the app.", null)
        }
    }
}

// ---------------------------------------------------------------
// Small: the number, and nothing else
// ---------------------------------------------------------------
@Composable
private fun ReadySmall(s: WidgetState.Ready) {
    Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Brand(s.level)
        Spacer(GlanceModifier.height(6.dp))
        Text(s.bigNumber, style = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Bold, color = s.level.color()))
        Text(s.caption, style = TextStyle(fontSize = 12.sp, color = GlanceTheme.colors.onSurfaceVariant))
    }
}

// ---------------------------------------------------------------
// Wide: the number, plus the details
// ---------------------------------------------------------------
@Composable
private fun ReadyWide(s: WidgetState.Ready) {
    Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Column(GlanceModifier.width(90.dp)) {
            Brand(s.level)
            Spacer(GlanceModifier.height(6.dp))
            Text(s.bigNumber, style = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Bold, color = s.level.color()))
            Text(s.caption, style = TextStyle(fontSize = 12.sp, color = GlanceTheme.colors.onSurfaceVariant))
        }
        Spacer(GlanceModifier.width(12.dp))
        Column(GlanceModifier.width(120.dp)) {
            Detail("Remaining", s.remaining)
            Spacer(GlanceModifier.height(8.dp))
            Detail("Today", s.today)
            Spacer(GlanceModifier.height(8.dp))
            Text(s.updated, style = TextStyle(fontSize = 11.sp, color = GlanceTheme.colors.onSurfaceVariant))
        }
    }
}

// A small coloured dot (the status) and the app name.
@Composable
private fun Brand(level: LifespanLevel) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(GlanceModifier.size(8.dp).background(level.color()).cornerRadius(4.dp)) {}
        Spacer(GlanceModifier.width(6.dp))
        Text("WattWise", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = GlanceTheme.colors.onSurfaceVariant))
    }
}

@Composable
private fun Detail(label: String, value: String) {
    Column {
        Text(label, style = TextStyle(fontSize = 11.sp, color = GlanceTheme.colors.onSurfaceVariant))
        Text(value, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = GlanceTheme.colors.onSurface))
    }
}

// Used for every "no number to show" state.
@Composable
private fun Message(title: String, body: String, updated: String?) {
    Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = GlanceTheme.colors.primary))
        Spacer(GlanceModifier.height(4.dp))
        Text(body, style = TextStyle(fontSize = 13.sp, color = GlanceTheme.colors.onSurface), maxLines = 3)
        if (updated != null) {
            Spacer(GlanceModifier.height(4.dp))
            Text(updated, style = TextStyle(fontSize = 11.sp, color = GlanceTheme.colors.onSurfaceVariant))
        }
    }
}