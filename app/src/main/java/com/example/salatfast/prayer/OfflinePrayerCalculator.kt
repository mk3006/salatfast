package com.example.salatfast.prayer

import com.example.salatfast.data.AppSettings
import com.example.salatfast.data.PrayerEvent
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.acos
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** Compact solar-position calculation; all computation is local and uses no network data. */
object OfflinePrayerCalculator {
    fun calculate(date: LocalDate, settings: AppSettings): List<PrayerEvent> {
        val zone = runCatching { ZoneId.of(settings.timeZone) }.getOrDefault(ZoneId.systemDefault())
        val jd = date.toEpochDay().toDouble() + 2440587.5
        val d = jd - 2451545.0
        val meanAnomaly = Math.toRadians((357.529 + 0.98560028 * d) % 360.0)
        val meanLongitude = Math.toRadians((280.459 + 0.98564736 * d) % 360.0)
        val l = meanLongitude + Math.toRadians(1.915) * sin(meanAnomaly) +
            Math.toRadians(0.020) * sin(2 * meanAnomaly)
        val e = Math.toRadians(23.439 - 0.00000036 * d)
        val decl = kotlin.math.asin(sin(e) * sin(l))
        val eccentricity = 0.016708634 - 0.000042037 * d / 36525.0
        val y = tan(e / 2) * tan(e / 2)
        val equationMinutes = 4 * Math.toDegrees(
            y * sin(2 * meanLongitude) - 2 * eccentricity * sin(meanAnomaly) +
                4 * eccentricity * y * sin(meanAnomaly) * cos(2 * meanLongitude) -
                0.5 * y * y * sin(4 * meanLongitude) -
                1.25 * eccentricity * eccentricity * sin(2 * meanAnomaly)
        )
        val noonOffset = zone.rules.getOffset(date.atTime(12, 0).atZone(zone).toInstant()).totalSeconds / 3600.0
        val solarNoon = normalizeHours(12.0 - equationMinutes / 60.0 - settings.longitude / 15.0 + noonOffset)
        val lat = Math.toRadians(settings.latitude)
        fun hourAngle(altitudeDegrees: Double): Double {
            val altitude = Math.toRadians(altitudeDegrees)
            val c = (sin(altitude) - sin(lat) * sin(decl)) / (cos(lat) * cos(decl))
            if (c !in -1.0..1.0) return Double.NaN
            return Math.toDegrees(acos(c)) / 15.0
        }
        fun time(hours: Double): Long {
            val normalized = normalizeHours(hours)
            val seconds = (normalized * 3600.0).toLong()
            return date.atTime(
                (seconds / 3600).toInt(),
                ((seconds % 3600) / 60).toInt(),
                (seconds % 60).toInt()
            ).atZone(zone).toInstant().toEpochMilli()
        }
        val sunriseAngle = hourAngle(-0.833)
        val usableSunriseAngle = sunriseAngle.takeIf { it.isFinite() } ?: 6.0
        fun twilightHourAngle(angle: Double): Double =
            hourAngle(-angle).takeIf { it.isFinite() } ?: usableSunriseAngle * angle / 60.0
        val asrAltitude = Math.toDegrees(atan(1.0 / (settings.asrMethod.shadowFactor + tan(kotlin.math.abs(lat - decl)))))
        val fajr = solarNoon - twilightHourAngle(settings.method.fajrAngle)
        val sunrise = solarNoon - usableSunriseAngle
        val dhuhr = solarNoon + 0.0
        val asrAngle = hourAngle(asrAltitude).takeIf { it.isFinite() } ?: 3.0
        val asr = solarNoon + asrAngle
        val maghrib = solarNoon + usableSunriseAngle
        val isha = if (settings.method.fixedIshaMinutes > 0) {
            maghrib + settings.method.fixedIshaMinutes / 60.0
        } else solarNoon + twilightHourAngle(settings.method.ishaAngle)
        val raw = listOf(
            "Fajr" to fajr, "Sunrise" to sunrise, "Dhuhr" to dhuhr,
            "Asr" to asr, "Maghrib" to maghrib, "Isha" to isha
        )
        return raw.map { (name, hours) ->
            val offset = settings.offsets[name] ?: if (name == "Dhuhr") 1 else 0
            PrayerEvent(name, time(hours) + offset * 60_000L)
        }
    }

    private fun normalizeHours(hours: Double): Double {
        var value = hours % 24.0
        if (value < 0) value += 24.0
        return value
    }
}
