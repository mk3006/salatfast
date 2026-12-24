package com.example.salatfast.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.ZoneId

private val Context.settingsStore by preferencesDataStore(name = "salat_fast_settings")

class SettingsRepository(private val context: Context) {
    val settings: Flow<AppSettings> = context.settingsStore.data.map { p ->
        val offsets = p.asMap().mapNotNull { (key, value) ->
            val name = key.name.removePrefix("offset_")
            if (key.name.startsWith("offset_") && value is Int) name to value else null
        }.toMap()
        val reminders = p.asMap().mapNotNull { (key, value) ->
            val name = key.name.removePrefix("reminder_")
            if (key.name.startsWith("reminder_") && value is String) {
                name to (runCatching { ReminderMode.valueOf(value) }.getOrDefault(ReminderMode.SILENT))
            } else null
        }.toMap()
        val leads = p.asMap().mapNotNull { (key, value) ->
            val name = key.name.removePrefix("lead_")
            if (key.name.startsWith("lead_") && value is Int) name to value else null
        }.toMap()
        val enabled = p.asMap().mapNotNull { (key, value) ->
            val name = key.name.removePrefix("enabled_")
            if (key.name.startsWith("enabled_") && value is Boolean) name to value else null
        }.toMap()
        AppSettings(
            latitude = p[floatPreferencesKey("latitude")]?.toDouble() ?: 51.5072,
            longitude = p[floatPreferencesKey("longitude")]?.toDouble() ?: -0.1276,
            timeZone = p[stringPreferencesKey("timezone")] ?: java.time.ZoneId.systemDefault().id,
            method = enumValue(p[stringPreferencesKey("method")], CalculationMethod.MWL),
            asrMethod = enumValue(p[stringPreferencesKey("asr")], AsrMethod.SHAFI),
            offsets = offsets,
            fastingDate = p[stringPreferencesKey("fasting_date")],
            fastingToday = p[stringPreferencesKey("fasting_date")] == LocalDate.now(
                runCatching { ZoneId.of(p[stringPreferencesKey("timezone")] ?: ZoneId.systemDefault().id) }
                    .getOrDefault(ZoneId.systemDefault())
            ).toString(),
            suhoorLeadMinutes = p[intPreferencesKey("suhoor_lead")] ?: 120,
            prayerReminders = reminders,
            prayerEnabled = enabled,
            prayerLeads = leads,
            suhoorSound = p[booleanPreferencesKey("suhoor_sound")] ?: true,
            vibration = p[booleanPreferencesKey("vibration")] ?: true
        )
    }

    suspend fun update(block: suspend (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.settingsStore.edit { block(it) }
    }

    companion object {
        private inline fun <reified T : Enum<T>> enumValue(raw: String?, fallback: T): T =
            raw?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: fallback

        fun offsetKey(name: String) = intPreferencesKey("offset_$name")
        fun reminderKey(name: String) = stringPreferencesKey("reminder_$name")
        fun enabledKey(name: String) = androidx.datastore.preferences.core.booleanPreferencesKey("enabled_$name")
        fun leadKey(name: String) = intPreferencesKey("lead_$name")
    }
}
