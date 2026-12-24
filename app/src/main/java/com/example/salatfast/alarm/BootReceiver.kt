package com.example.salatfast.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.updateAll
import com.example.salatfast.data.SettingsRepository
import com.example.salatfast.widget.SalatFastWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AlarmScheduler(context).schedule(SettingsRepository(context).settings.first())
                SalatFastWidget().updateAll(context)
            } finally {
                pending.finish()
            }
        }
    }
}
