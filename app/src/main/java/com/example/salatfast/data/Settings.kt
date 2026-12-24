package com.example.salatfast.data

import java.time.ZoneId

enum class CalculationMethod(val fajrAngle: Double, val ishaAngle: Double, val fixedIshaMinutes: Int = 0) {
    MWL(18.0, 17.0),
    ISNA(15.0, 15.0),
    UMM_AL_QURA(18.5, 0.0, 90),
    EGYPTIAN(19.5, 17.5),
    MOROCCAN_MINISTRY(19.0, 17.0)
}

enum class AsrMethod(val shadowFactor: Double) { SHAFI(1.0), HANAFI(2.0) }
enum class ReminderMode { SILENT, NOTIFICATION, ADHAN }

data class AppSettings(
    val latitude: Double = 51.5072,
    val longitude: Double = -0.1276,
    val timeZone: String = ZoneId.systemDefault().id,
    val method: CalculationMethod = CalculationMethod.MWL,
    val asrMethod: AsrMethod = AsrMethod.SHAFI,
    val offsets: Map<String, Int> = emptyMap(),
    val fastingToday: Boolean = false,
    val fastingDate: String? = null,
    val suhoorLeadMinutes: Int = 120,
    val prayerReminders: Map<String, ReminderMode> = emptyMap(),
    val prayerEnabled: Map<String, Boolean> = emptyMap(),
    val prayerLeads: Map<String, Int> = emptyMap(),
    val suhoorSound: Boolean = true,
    val vibration: Boolean = true
)

data class PrayerEvent(val name: String, val epochMillis: Long)
