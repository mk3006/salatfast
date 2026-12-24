package com.example.salatfast.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class SnoozeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarmIntent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(AlarmReceiver.EXTRA_NAME, "Pre-Suhoor")
            putExtra(AlarmReceiver.EXTRA_MODE, "ADHAN")
            putExtra(AlarmReceiver.EXTRA_SOUND, intent.getBooleanExtra(AlarmReceiver.EXTRA_SOUND, true))
            putExtra(AlarmReceiver.EXTRA_VIBRATE, intent.getBooleanExtra(AlarmReceiver.EXTRA_VIBRATE, true))
        }
        val pending = PendingIntent.getBroadcast(
            context, "Pre-Suhoor-snoozed".hashCode(), alarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarms = context.getSystemService(AlarmManager::class.java)
        val triggerAt = System.currentTimeMillis() + 10 * 60_000L
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarms.canScheduleExactAlarms()) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        } else {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
    }
}
