package com.example.salatfast.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.glance.appwidget.updateAll
import com.example.salatfast.MainActivity
import com.example.salatfast.data.SettingsRepository
import com.example.salatfast.widget.SalatFastWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val name = intent.getStringExtra(EXTRA_NAME) ?: "Salat"
                if (name == "Daily refresh") {
                    AlarmScheduler(context).schedule(SettingsRepository(context).settings.first())
                } else {
                    val launch = PendingIntent.getActivity(
                        context, 0, Intent(context, MainActivity::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    val sound = intent.getBooleanExtra(EXTRA_SOUND, false)
                    val vibrate = intent.getBooleanExtra(EXTRA_VIBRATE, true)
                    val channelId = createChannel(context, sound, vibrate)
                    val builder = NotificationCompat.Builder(context, channelId)
                        .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                        .setContentTitle(name)
                        .setContentText(if (name == "Pre-Suhoor") "Time to wake for Suhoor" else "Salat & Fast reminder")
                        .setContentIntent(launch)
                        .setAutoCancel(true)
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                    if (Build.VERSION.SDK_INT < 26) {
                        if (sound) builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
                        if (vibrate) builder.setVibrate(longArrayOf(0, 500, 300, 500))
                    }
                    if (name == "Pre-Suhoor") {
                        val snooze = PendingIntent.getBroadcast(
                            context, name.hashCode(), Intent(context, SnoozeReceiver::class.java).apply {
                                putExtra(EXTRA_SOUND, sound)
                                putExtra(EXTRA_VIBRATE, vibrate)
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        builder.addAction(android.R.drawable.ic_lock_idle_alarm, "Snooze 10 min", snooze)
                    }
                    if (intent.getStringExtra(EXTRA_MODE) == "ADHAN" && name == "Pre-Suhoor") {
                        val fullScreen = PendingIntent.getActivity(
                            context, 10, Intent(context, com.example.salatfast.ui.AlarmActivity::class.java),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        builder.setFullScreenIntent(fullScreen, true)
                    }
                    if (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        NotificationManagerCompat.from(context).notify(name.hashCode(), builder.build())
                    }
                }
                SalatFastWidget().updateAll(context)
            } finally {
                pending.finish()
            }
        }
    }

    private fun createChannel(context: Context, sound: Boolean, vibrate: Boolean): String {
        val channelId = "$CHANNEL_ID-${if (sound) "sound" else "silent"}-${if (vibrate) "vibrate" else "quiet"}"
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(channelId, "Prayer and fasting alarms", NotificationManager.IMPORTANCE_HIGH)
            if (sound) {
                channel.setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
                )
            } else {
                channel.setSound(null, null)
            }
            channel.enableVibration(vibrate)
            if (vibrate) channel.vibrationPattern = longArrayOf(0, 500, 300, 500)
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        return channelId
    }

    companion object {
        const val EXTRA_NAME = "alarm_name"
        const val EXTRA_MODE = "alarm_mode"
        const val EXTRA_SOUND = "alarm_sound"
        const val EXTRA_VIBRATE = "alarm_vibrate"
        const val CHANNEL_ID = "salat_fast_alarms"
    }
}
