package com.example.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.ui.navigation.VelichamRoutes

class SmallPrayerWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = PrayerWidgetSnapshotBuilder.loadForContext(context)
        provideContent {
            GlanceTheme(colors = VelichamWidgetTheme.colors) {
                SmallWidgetContent(context = context, snapshot = snapshot)
            }
        }
    }
}

@Composable
private fun SmallWidgetContent(
    context: Context,
    snapshot: PrayerWidgetSnapshot
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(20.dp)
            .background(GlanceTheme.colors.primary)
            .clickable(launchVelichamRouteAction(context, VelichamRoutes.HOME))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = if (snapshot.isNextTomorrow) "NEXT · TOMORROW" else "NEXT PRAYER",
            style = TextStyle(
                color = VelichamWidgetTheme.goldAccent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
        Spacer(modifier = GlanceModifier.height(4.dp))
        Text(
            text = snapshot.nextPrayerName,
            style = TextStyle(
                color = GlanceTheme.colors.onPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
        Text(
            text = snapshot.nextPrayerTime,
            style = TextStyle(
                color = VelichamWidgetTheme.goldAccent,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1
        )
        Spacer(modifier = GlanceModifier.height(6.dp))
        Text(
            text = if (snapshot.isConfigured) {
                "in ${snapshot.remainingCompact}"
            } else {
                "Tap to set city"
            },
            style = TextStyle(
                color = GlanceTheme.colors.onPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1
        )
    }
}

class SmallPrayerWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SmallPrayerWidget()
}
