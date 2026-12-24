package com.example.salatfast.ui

import android.app.Application
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.glance.appwidget.updateAll
import com.example.salatfast.alarm.AlarmScheduler
import com.example.salatfast.data.AppSettings
import com.example.salatfast.data.AsrMethod
import com.example.salatfast.data.CalculationMethod
import com.example.salatfast.data.ReminderMode
import com.example.salatfast.data.SettingsRepository
import com.example.salatfast.prayer.OfflinePrayerCalculator
import com.example.salatfast.widget.SalatFastWidget
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

data class ScreenState(
    val settings: AppSettings = AppSettings(),
    val prayers: List<com.example.salatfast.data.PrayerEvent> = emptyList(),
    val nowMillis: Long = System.currentTimeMillis(),
    val fastLog: Map<String, String> = emptyMap()
)

class SalatViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SettingsRepository(application)
    private val app = application
    val state = combine(repository.settings, kotlinx.coroutines.flow.flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(30_000)
        }
    }, app.getSharedPreferences("fast_log", 0).let { prefs ->
        kotlinx.coroutines.flow.flow {
            while (true) {
                emit(prefs.all.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap())
                delay(1_000)
            }
        }
    }) { settings, now, log ->
        val date = LocalDate.now(runCatching { ZoneId.of(settings.timeZone) }.getOrDefault(ZoneId.systemDefault()))
        val currentSettings = settings.copy(fastingToday = settings.fastingDate == date.toString())
        ScreenState(currentSettings, OfflinePrayerCalculator.calculate(date, currentSettings), now, log)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScreenState())

    init {
        viewModelScope.launch {
            repository.settings.collect { settings ->
                AlarmScheduler(app).schedule(settings)
                SalatFastWidget().updateAll(app)
            }
        }
    }

    fun setFasting(enabled: Boolean) = change {
        val key = stringPreferencesKey("fasting_date")
        if (enabled) {
            val zone = runCatching { ZoneId.of(state.value.settings.timeZone) }.getOrDefault(ZoneId.systemDefault())
            it[key] = LocalDate.now(zone).toString()
        } else {
            it.remove(key)
        }
    }
    fun setMethod(method: CalculationMethod) = change { it[stringPreferencesKey("method")] = method.name }
    fun setAsr(method: AsrMethod) = change { it[stringPreferencesKey("asr")] = method.name }
    fun setPrayerEnabled(name: String, enabled: Boolean) = change { it[SettingsRepository.enabledKey(name)] = enabled }
    fun setLocation(lat: Double, lon: Double, timezone: String) = change {
        it[floatPreferencesKey("latitude")] = lat.toFloat()
        it[floatPreferencesKey("longitude")] = lon.toFloat()
        it[stringPreferencesKey("timezone")] = timezone
    }
    fun setOffset(name: String, minutes: Int) = change { it[SettingsRepository.offsetKey(name)] = minutes }
    fun setReminder(name: String, mode: ReminderMode) = change { it[SettingsRepository.reminderKey(name)] = mode.name }
    fun setLead(name: String, minutes: Int) = change { it[SettingsRepository.leadKey(name)] = minutes }
    fun setSuhoorLead(minutes: Int) = change { it[intPreferencesKey("suhoor_lead")] = minutes }
    fun setAlarmOptions(sound: Boolean, vibration: Boolean) = change {
        it[booleanPreferencesKey("suhoor_sound")] = sound
        it[booleanPreferencesKey("vibration")] = vibration
    }

    fun recordFast(date: String, status: String) {
        app.getSharedPreferences("fast_log", 0).edit().putString(date, status).apply()
    }

    fun testAlarm() {
        viewModelScope.launch { AlarmScheduler(app).scheduleTest(state.value.settings) }
    }

    private fun change(block: suspend (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        viewModelScope.launch { repository.update(block) }
    }
}
