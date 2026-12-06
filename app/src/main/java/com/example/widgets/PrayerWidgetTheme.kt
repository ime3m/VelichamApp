package com.example.widgets

import android.content.Context
import android.content.Intent
import androidx.glance.action.Action
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.color.ColorProvider
import androidx.glance.material3.ColorProviders
import com.example.MainActivity
import com.example.notifications.DailyReminderReceiver
import com.example.ui.theme.VelichamDarkColorScheme
import com.example.ui.theme.VelichamLightColorScheme
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldBright

object VelichamWidgetTheme {
    val colors = ColorProviders(
        light = VelichamLightColorScheme,
        dark = VelichamDarkColorScheme
    )

    val goldAccent = ColorProvider(
        day = WarmGold,
        night = WarmGoldBright
    )
}

fun launchVelichamRouteAction(context: Context, route: String): Action {
    val intent = Intent(context, MainActivity::class.java).apply {
        action = "com.example.action.WIDGET_NAVIGATE_$route"
        putExtra(DailyReminderReceiver.EXTRA_NAVIGATE_ROUTE, route)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    return actionStartActivity(intent)
}
