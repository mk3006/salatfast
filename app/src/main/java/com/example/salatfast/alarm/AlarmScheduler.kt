package com.example.salatfast.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.salatfast.data.AppSettings
import com.example.salatfast.data.PrayerEvent
import com.example.salatfast.prayer.OfflinePrayerCalculator
import java.time.LocalDate
import java.time.ZoneId

class AlarmScheduler(private val context: Context) {
    private val manager = context.getSystemService(AlarmManager::class.java)

    fun schedule(settings: AppSettings, date: LocalDate = LocalDate.now(
        runCatching { ZoneId.of(settings.timeZone) }.getOrDefault(ZoneId.systemDefault())
    )) {
        listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha", "Pre-Suhoor", "Pre-Suhoor-snoozed", "Imsak / Fajr", "Iftar / Maghrib", "Daily refresh")
            .forEach(::cancelOne)
        val prayers = OfflinePrayerCalculator.calculate(date, settings)
        val now = System.currentTimeMillis()
        prayers.filter { it.name != "Sunrise" }.forEach { prayer ->
            val mode = settings.prayerReminders[prayer.name] ?: com.example.salatfast.data.ReminderMode.NOTIFICATION
            if (settings.prayerEnabled[prayer.name] != false) {
                val lead = settings.prayerLeads[prayer.name] ?: 0
                scheduleOne(
                    prayer.name, prayer.epochMillis - lead * 60_000L, mode.name, settings,
                    sound = mode == com.example.salatfast.data.ReminderMode.ADHAN,
                    vibrate = mode != com.example.salatfast.data.ReminderMode.SILENT && settings.vibration
                )
            }
        }
        if (settings.fastingToday) {
            val fajr = prayers.first { it.name == "Fajr" }
            val maghrib = prayers.first { it.name == "Maghrib" }
            scheduleOne(
                "Pre-Suhoor", fajr.epochMillis - settings.suhoorLeadMinutes * 60_000L, "ADHAN", settings,
                sound = settings.suhoorSound
            )
            scheduleOne("Imsak / Fajr", fajr.epochMillis, "NOTIFICATION", settings)
            scheduleOne("Iftar / Maghrib", maghrib.epochMillis, "NOTIFICATION", settings)
        }
        val zone = runCatching { ZoneId.of(settings.timeZone) }.getOrDefault(ZoneId.systemDefault())
        val tomorrow = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        scheduleOne("Daily refresh", maxOf(tomorrow, now + 60_000L), "REFRESH", settings)
    }

    fun scheduleTest(settings: AppSettings) = scheduleOne("Test notification", System.currentTimeMillis() + 5_000L, "ADHAN", settings)

    private fun cancelOne(name: String) {
        val intent = Intent(context, AlarmReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context, name.hashCode(), intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        manager.cancel(pending)
        pending.cancel()
    }

    private fun scheduleOne(
        name: String,
        atMillis: Long,
        mode: String,
        settings: AppSettings,
        sound: Boolean = mode == "ADHAN",
        vibrate: Boolean = settings.vibration
    ) {
        if (atMillis <= System.currentTimeMillis()) return
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(AlarmReceiver.EXTRA_NAME, name)
            putExtra(AlarmReceiver.EXTRA_MODE, mode)
            putExtra(AlarmReceiver.EXTRA_SOUND, sound)
            putExtra(AlarmReceiver.EXTRA_VIBRATE, vibrate)
        }
        val requestCode = name.hashCode()
        val pending = PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !manager.canScheduleExactAlarms()) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
        } else {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
        }
    }
}
