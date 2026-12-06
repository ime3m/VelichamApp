package com.example.widgets

import android.content.Context
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Triggers battery-friendly, event-driven updates across all VELICHAM home screen widgets
 * when prayer settings, location, timezone, date, or prayer transitions occur.
 */
object WidgetUpdateCoordinator {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun refreshAllWidgets(context: Context) {
        val appContext = context.applicationContext ?: context
        scope.launch {
            runCatching { SmallPrayerWidget().updateAll(appContext) }
            runCatching { MediumPrayerWidget().updateAll(appContext) }
            runCatching { LargePrayerWidget().updateAll(appContext) }
        }
    }
}
