package com.example.salatfast.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.defaultWeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.Text
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.updateAll
import androidx.glance.material3.GlanceTheme
import androidx.glance.appwidget.action.actionStartActivity
import com.example.salatfast.MainActivity
import com.example.salatfast.alarm.AlarmScheduler
import com.example.salatfast.data.SettingsRepository
import com.example.salatfast.prayer.OfflinePrayerCalculator
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

class SalatFastWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val settings = SettingsRepository(context).settings.first()
        val zone = runCatching { ZoneId.of(settings.timeZone) }.getOrDefault(ZoneId.systemDefault())
        val now = System.currentTimeMillis()
        val today = LocalDate.now(zone)
        val prayers = OfflinePrayerCalculator.calculate(today, settings)
        val next = prayers.firstOrNull { it.name != "Sunrise" && it.epochMillis > now }
            ?: OfflinePrayerCalculator.calculate(today.plusDays(1), settings)
                .firstOrNull { it.name == "Fajr" }
        val fajr = prayers.firstOrNull { it.name == "Fajr" }
        val maghrib = prayers.firstOrNull { it.name == "Maghrib" }
        val suhoor = fajr?.epochMillis?.minus(settings.suhoorLeadMinutes * 60_000L)
        provideContent {
            GlanceTheme {
                WidgetContent(
                    nextName = next?.name ?: "Fajr",
                    nextTime = next?.let { DateTimeFormatter.ofPattern("HH:mm").withZone(zone).format(java.time.Instant.ofEpochMilli(it.epochMillis)) } ?: "--:--",
                    nextCountdown = next?.let { remaining(it.epochMillis - now) } ?: "See tomorrow",
                    fasting = settings.fastingToday,
                    suhoorRemaining = suhoor?.takeIf { it > now }?.let { remaining(it - now) },
                    iftarTime = maghrib?.let { DateTimeFormatter.ofPattern("HH:mm").withZone(zone).format(java.time.Instant.ofEpochMilli(it.epochMillis)) } ?: "--:--"
                )
            }
        }
    }

    @Composable
    private fun WidgetContent(nextName: String, nextTime: String, nextCountdown: String, fasting: Boolean, suhoorRemaining: String?, iftarTime: String) {
        Column(
           modifier = GlanceModifier.fillMaxSize().padding(12).clickable(actionStartActivity<MainActivity>()),
)
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text("Next Salat: $nextName")
                    Text("$nextTime • $nextCountdown")
                    if (fasting) {
                        Text("Pre-Suhoor: ${suhoorRemaining ?: "passed"}")
                        Text("Iftar: $iftarTime")
                    }
                }
                Spacer(GlanceModifier.width(8))
                Text("Refresh", modifier = GlanceModifier.clickable(actionRunCallback<WidgetRefreshAction>()))
            }
        }
    }

    private fun remaining(millis: Long): String {
        val minutes = TimeUnit.MILLISECONDS.toMinutes(millis.coerceAtLeast(0))
        return "%02d:%02d".format(minutes / 60, minutes % 60)
    }
}

class SalatFastWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SalatFastWidget()
}

class WidgetRefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: androidx.glance.action.ActionParameters) {
        val settings = SettingsRepository(context).settings.first()
        AlarmScheduler(context).schedule(settings)
        SalatFastWidget().updateAll(context)
    }
}
