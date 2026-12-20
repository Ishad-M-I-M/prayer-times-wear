package com.prayertimes.core.data.offline

import com.prayertimes.core.model.AsrMadhab
import com.prayertimes.core.model.CalcMethod
import com.prayertimes.core.model.PrayerDay
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * Pure-Kotlin offline solar prayer-time calculator based on NOAA/Meeus
 * solar declination and equation of time formulas.
 */
object AstronomicalPrayerCalculator {

    fun calculateDay(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        zoneId: ZoneId,
        method: CalcMethod = CalcMethod.MWL,
        madhab: AsrMadhab = AsrMadhab.SHAFI
    ): PrayerDay {
        val tzOffsetHours = zoneId.rules.getOffset(date.atTime(12, 0)).totalSeconds / 3600.0
        val jd = julianDay(date.year, date.monthValue, date.dayOfMonth) - longitude / (15.0 * 24.0)

        val (declination, eqTimeMin) = sunPosition(jd)
        val solarNoonHours = 12.0 + tzOffsetHours - (longitude / 15.0) - (eqTimeMin / 60.0)

        val sunriseOffset = hourAngleHours(latitude, declination, -0.833)
        val fajrOffset = hourAngleHours(latitude, declination, -method.fajrAngle)
        val asrOffset = asrHourAngleHours(latitude, declination, madhab.shadowFactor)
        val ishaHours = if (method.ishaIntervalMinutes != null) {
            solarNoonHours + sunriseOffset + method.ishaIntervalMinutes / 60.0
        } else {
            solarNoonHours + hourAngleHours(latitude, declination, -(method.ishaAngle ?: 17.0))
        }

        val fajr = toMinutes(solarNoonHours - fajrOffset)
        val sunrise = toMinutes(solarNoonHours - sunriseOffset)
        val dhuhr = toMinutes(solarNoonHours + 1.0 / 60.0) // +1 min safety margin
        val asr = toMinutes(solarNoonHours + asrOffset)
        val maghrib = toMinutes(solarNoonHours + sunriseOffset)
        val isha = toMinutes(ishaHours)

        return PrayerDay(
            dateIso = date.toString(),
            fajr = fajr,
            sunrise = sunrise,
            dhuhr = dhuhr,
            asr = asr,
            maghrib = maghrib,
            isha = isha,
            sourceLabel = "Offline (${method.name})"
        )
    }

    private fun julianDay(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    /** Returns Pair(declinationDeg, equationOfTimeMinutes) */
    private fun sunPosition(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sinDeg(g) + 0.020 * sinDeg(2 * g))
        val e = 23.439 - 0.00000036 * d

        val raHours = fixHour(radToDeg(atan2(cosDeg(e) * sinDeg(l), cosDeg(l))) / 15.0)
        val eqTimeMinutes = (q / 15.0 - raHours) * 60.0
        val eqNorm = when {
            eqTimeMinutes > 720 -> eqTimeMinutes - 1440
            eqTimeMinutes < -720 -> eqTimeMinutes + 1440
            else -> eqTimeMinutes
        }
        val declDeg = radToDeg(asin(sinDeg(e) * sinDeg(l)))
        return declDeg to eqNorm
    }

    private fun hourAngleHours(latDeg: Double, declDeg: Double, altitudeDeg: Double): Double {
        val num = sinDeg(altitudeDeg) - sinDeg(latDeg) * sinDeg(declDeg)
        val den = cosDeg(latDeg) * cosDeg(declDeg)
        val cosH = (num / den).coerceIn(-0.9999, 0.9999)
        return radToDeg(acos(cosH)) / 15.0
    }

    private fun asrHourAngleHours(latDeg: Double, declDeg: Double, shadowFactor: Int): Double {
        val angleRad = atan(1.0 / (shadowFactor + tan(degToRad(abs(latDeg - declDeg)))))
        return hourAngleHours(latDeg, declDeg, radToDeg(angleRad))
    }

    private fun toMinutes(hours: Double): Int {
        val wrapped = ((hours % 24.0) + 24.0) % 24.0
        return (wrapped * 60.0).roundToInt().coerceIn(0, 1439)
    }

    private fun degToRad(d: Double) = d * PI / 180.0
    private fun radToDeg(r: Double) = r * 180.0 / PI
    private fun sinDeg(d: Double) = sin(degToRad(d))
    private fun cosDeg(d: Double) = cos(degToRad(d))
    private fun fixAngle(a: Double): Double = ((a % 360.0) + 360.0) % 360.0
    private fun fixHour(h: Double): Double = ((h % 24.0) + 24.0) % 24.0
}
