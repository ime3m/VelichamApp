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
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.ui.navigation.VelichamRoutes

class LargePrayerWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = PrayerWidgetSnapshotBuilder.loadForContext(context)
        provideContent {
            GlanceTheme(colors = VelichamWidgetTheme.colors) {
                LargeWidgetContent(context = context, snapshot = snapshot)
            }
        }
    }
}

@Composable
private fun LargeWidgetContent(
    context: Context,
    snapshot: PrayerWidgetSnapshot
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(22.dp)
            .background(GlanceTheme.colors.surface)
            .padding(14.dp)
    ) {
        // Header Banner
        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .cornerRadius(16.dp)
                .background(GlanceTheme.colors.primary)
                .clickable(launchVelichamRouteAction(context, VelichamRoutes.HOME))
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = snapshot.locationLabel,
                        style = TextStyle(
                            color = VelichamWidgetTheme.goldAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = "${snapshot.gregorianDate} · ${snapshot.hijriDate}",
                        style = TextStyle(
                            color = GlanceTheme.colors.onPrimary,
                            fontSize = 11.sp
                        ),
                        maxLines = 1
                    )
                }
                if (snapshot.isConfigured) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = snapshot.nextPrayerName,
                            style = TextStyle(
                                color = GlanceTheme.colors.onPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = "in ${snapshot.remainingCompact}",
                            style = TextStyle(
                                color = VelichamWidgetTheme.goldAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(10.dp))

        // Daily Prayer Rows
        if (!snapshot.isConfigured) {
            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
                    .clickable(launchVelichamRouteAction(context, VelichamRoutes.HOME)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Tap to select your location in VELICHAM",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        } else {
            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
            ) {
                snapshot.prayerRows.forEach { row ->
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .cornerRadius(10.dp)
                            .background(
                                if (row.isNext) {
                                    GlanceTheme.colors.primaryContainer
                                } else {
                                    GlanceTheme.colors.surface
                                }
                            )
                            .clickable(launchVelichamRouteAction(context, VelichamRoutes.HOME))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (row.isNext) "${row.prayer.displayName} · Next" else row.prayer.displayName,
                            style = TextStyle(
                                color = if (row.isNext) {
                                    GlanceTheme.colors.primary
                                } else {
                                    GlanceTheme.colors.onSurface
                                },
                                fontSize = 13.sp,
                                fontWeight = if (row.isNext) FontWeight.Bold else FontWeight.Medium
                            ),
                            modifier = GlanceModifier.defaultWeight(),
                            maxLines = 1
                        )
                        Text(
                            text = row.formattedTime,
                            style = TextStyle(
                                color = if (row.isNext) {
                                    GlanceTheme.colors.primary
                                } else {
                                    GlanceTheme.colors.onSurfaceVariant
                                },
                                fontSize = 13.sp,
                                fontWeight = if (row.isNext) FontWeight.Bold else FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        // Quick Deep-Link Shortcuts
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickWidgetShortcut(
                label = "Quran",
                context = context,
                route = VelichamRoutes.QURAN,
                modifier = GlanceModifier.defaultWeight()
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            QuickWidgetShortcut(
                label = "Qibla",
                context = context,
                route = VelichamRoutes.QIBLA,
                modifier = GlanceModifier.defaultWeight()
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            QuickWidgetShortcut(
                label = "Adhkar",
                context = context,
                route = VelichamRoutes.ADHKAR,
                modifier = GlanceModifier.defaultWeight()
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            QuickWidgetShortcut(
                label = "Tools",
                context = context,
                route = VelichamRoutes.ISLAMIC_TOOLS,
                modifier = GlanceModifier.defaultWeight()
            )
        }
    }
}

@Composable
private fun QuickWidgetShortcut(
    label: String,
    context: Context,
    route: String,
    modifier: GlanceModifier = GlanceModifier
) {
    Column(
        modifier = modifier
            .cornerRadius(12.dp)
            .background(GlanceTheme.colors.secondaryContainer)
            .clickable(launchVelichamRouteAction(context, route))
            .padding(vertical = 7.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = GlanceTheme.colors.onSecondaryContainer,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}

class LargePrayerWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LargePrayerWidget()
}
