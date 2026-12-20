package com.prayertimes.core.model

import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

@Serializable
enum class PrayerName(val displayName: String, val shortName: String, val isFard: Boolean) {
    FAJR("Fajr", "FAJ", true),
    SUNRISE("Sunrise", "SUN", false),
    DHUHR("Dhuhr", "DHU", true),
    ASR("Asr", "ASR", true),
    MAGHRIB("Maghrib", "MAG", true),
    ISHA("Isha", "ISH", true);

    fun labelForDate(date: LocalDate, fridayJumahMode: Boolean): String {
        return if (this == DHUHR && fridayJumahMode && date.dayOfWeek == java.time.DayOfWeek.FRIDAY) {
            "Jumu'ah"
        } else {
            displayName
        }
    }
}

@Serializable
data class PrayerDay(
    /** ISO-8601 date string, e.g. "2026-12-20" */
    val dateIso: String,
    /** Minutes since midnight in local zone (0..1439) */
    val fajr: Int,
    val sunrise: Int,
    val dhuhr: Int,
    val asr: Int,
    val maghrib: Int,
    val isha: Int,
    val sourceLabel: String = "ACJU"
) {
    fun localDate(): LocalDate = LocalDate.parse(dateIso)

    fun minutesFor(prayer: PrayerName): Int = when (prayer) {
        PrayerName.FAJR -> fajr
        PrayerName.SUNRISE -> sunrise
        PrayerName.DHUHR -> dhuhr
        PrayerName.ASR -> asr
        PrayerName.MAGHRIB -> maghrib
        PrayerName.ISHA -> isha
    }

    fun instantFor(prayer: PrayerName, zoneId: ZoneId): Instant {
        val date = localDate()
        val mins = minutesFor(prayer)
        return ZonedDateTime.of(
            date.year,
            date.monthValue,
            date.dayOfMonth,
            (mins / 60).coerceIn(0, 23),
            (mins % 60).coerceIn(0, 59),
            0,
            0,
            zoneId
        ).toInstant()
    }

    fun shifted(
        fajrShift: Int = 0,
        sunriseShift: Int = 0,
        dhuhrShift: Int = 0,
        asrShift: Int = 0,
        maghribShift: Int = 0,
        ishaShift: Int = 0
    ): PrayerDay = copy(
        fajr = (fajr + fajrShift).coerceIn(0, 1439),
        sunrise = (sunrise + sunriseShift).coerceIn(0, 1439),
        dhuhr = (dhuhr + dhuhrShift).coerceIn(0, 1439),
        asr = (asr + asrShift).coerceIn(0, 1439),
        maghrib = (maghrib + maghribShift).coerceIn(0, 1439),
        isha = (isha + ishaShift).coerceIn(0, 1439)
    )
}

@Serializable
data class PrayerReminderRule(
    val enabled: Boolean = true,
    /** Minutes before prayer time to start the watch-face countdown & alert (0 = disabled) */
    val preReminderMinutes: Int = 15,
    val alertAtPrayerTime: Boolean = true
)

@Serializable
enum class PrayerSourceMode(val displayName: String) {
    AUTO("Auto (ACJU in SL, AlAdhan global)"),
    ACJU_SRI_LANKA("Sri Lanka (ACJU)"),
    ALADHAN_API("Global (AlAdhan API)"),
    CUSTOM_ENDPOINT("Custom REST Endpoint"),
    OFFLINE_CALC("Offline Astronomical")
}

@Serializable
enum class AsrMadhab(val displayName: String, val shadowFactor: Int) {
    SHAFI("Shafi'i / Standard", 1),
    HANAFI("Hanafi", 2)
}

@Serializable
enum class AcjuElevationBand(
    val displayName: String,
    val fajrSunriseShift: Int,
    val maghribIshaShift: Int
) {
    GROUND("Ground (0–140 ft · 0m)", 0, 0),
    MID_RISE("Mid-Rise (140–350 ft · -2m / +2m)", -2, 2),
    HIGH_RISE("High-Rise (350–600 ft · -3m / +3m)", -3, 3)
}

@Serializable
enum class AlertRouting(val displayName: String, val description: String) {
    WATCH_FIRST("Watch First", "Alerts on watch and suppresses duplicate phone ring when watch is connected."),
    WATCH_ONLY("Watch Only", "Alerts strictly on your Wear OS watch."),
    BOTH("Both", "Alerts on both phone and watch simultaneously."),
    PHONE_ONLY("Phone Only", "Alerts on phone only; watch stays silent.")
}

@Serializable
enum class WatchHapticPattern(val displayName: String) {
    GENTLE("Gentle Tap"),
    DOUBLE_TAP("Double Pulse"),
    STRONG("Strong Alert")
}

@Serializable
enum class CalcMethod(
    val displayName: String,
    val alAdhanId: Int,
    val fajrAngle: Double,
    val ishaAngle: Double?,
    val ishaIntervalMinutes: Int? = null
) {
    MWL("Muslim World League", 3, 18.0, 17.0),
    ISNA("ISNA (North America)", 2, 15.0, 15.0),
    UMM_AL_QURA("Umm Al-Qura (Makkah)", 4, 18.5, null, 90),
    KARACHI("Univ. of Karachi", 1, 18.0, 18.0),
    EGYPT("Egyptian General Authority", 5, 19.5, 17.5),
    SINGAPORE("Singapore / SE Asia", 11, 20.0, 18.0)
}

@Serializable
data class CustomEndpointConfig(
    val urlTemplate: String = "https://api.aladhan.com/v1/timings/{date}?latitude={lat}&longitude={lng}&method=3",
    val headerName: String = "",
    val headerValue: String = "",
    val fajrPath: String = "$.data.timings.Fajr",
    val sunrisePath: String = "$.data.timings.Sunrise",
    val dhuhrPath: String = "$.data.timings.Dhuhr",
    val asrPath: String = "$.data.timings.Asr",
    val maghribPath: String = "$.data.timings.Maghrib",
    val ishaPath: String = "$.data.timings.Isha"
)

@Serializable
data class AppSettings(
    val sourceMode: PrayerSourceMode = PrayerSourceMode.ACJU_SRI_LANKA,
    val latitude: Double = 6.9271,
    val longitude: Double = 79.8612,
    val locationName: String = "Colombo",
    val zoneId: String = "Asia/Colombo",
    val acjuZoneId: String = "01",
    val madhab: AsrMadhab = AsrMadhab.SHAFI,
    val elevationBand: AcjuElevationBand = AcjuElevationBand.GROUND,
    val calcMethod: CalcMethod = CalcMethod.MWL,
    val customEndpoint: CustomEndpointConfig = CustomEndpointConfig(),
    val use24HourFormat: Boolean = false,
    val routing: AlertRouting = AlertRouting.WATCH_FIRST,
    val hapticPattern: WatchHapticPattern = WatchHapticPattern.DOUBLE_TAP,
    val fridayJumahMode: Boolean = true,
    val fridayJumahPreReminderMinutes: Int = 30,
    val showCountdownOnWatchFace: Boolean = true,
    val reminderRules: Map<PrayerName, PrayerReminderRule> = defaultReminderRules(),
    val updatedAtEpochMs: Long = 0L
) {
    fun effectiveRule(prayer: PrayerName, date: LocalDate): PrayerReminderRule {
        val base = reminderRules[prayer] ?: PrayerReminderRule(enabled = false, preReminderMinutes = 0, alertAtPrayerTime = false)
        if (prayer == PrayerName.DHUHR && fridayJumahMode && date.dayOfWeek == java.time.DayOfWeek.FRIDAY && base.enabled) {
            return base.copy(preReminderMinutes = maxOf(base.preReminderMinutes, fridayJumahPreReminderMinutes))
        }
        return base
    }

    companion object {
        fun defaultReminderRules(): Map<PrayerName, PrayerReminderRule> = mapOf(
            PrayerName.FAJR to PrayerReminderRule(enabled = true, preReminderMinutes = 15, alertAtPrayerTime = true),
            PrayerName.SUNRISE to PrayerReminderRule(enabled = false, preReminderMinutes = 0, alertAtPrayerTime = false),
            PrayerName.DHUHR to PrayerReminderRule(enabled = true, preReminderMinutes = 15, alertAtPrayerTime = true),
            PrayerName.ASR to PrayerReminderRule(enabled = true, preReminderMinutes = 15, alertAtPrayerTime = true),
            PrayerName.MAGHRIB to PrayerReminderRule(enabled = true, preReminderMinutes = 10, alertAtPrayerTime = true),
            PrayerName.ISHA to PrayerReminderRule(enabled = true, preReminderMinutes = 15, alertAtPrayerTime = true)
        )
    }
}

@Serializable
data class SyncedScheduleBundle(
    val settings: AppSettings,
    val days: List<PrayerDay>,
    val syncedAtEpochMs: Long
)

object TimeFormatUtils {
    fun formatMinutes(totalMinutes: Int, use24h: Boolean): String {
        val wrapped = ((totalMinutes % 1440) + 1440) % 1440
        val h24 = wrapped / 60
        val m = wrapped % 60
        return if (use24h) {
            String.format(Locale.US, "%02d:%02d", h24, m)
        } else {
            val ampm = if (h24 >= 12) "PM" else "AM"
            val h12 = when {
                h24 == 0 -> 12
                h24 > 12 -> h24 - 12
                else -> h24
            }
            String.format(Locale.US, "%d:%02d %s", h12, m, ampm)
        }
    }

    fun formatDuration(duration: Duration, showSecondsWhenUnderHour: Boolean = false): String {
        val totalSeconds = duration.seconds.coerceAtLeast(0)
        if (totalSeconds == 0L) return "Now"
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            showSecondsWhenUnderHour -> String.format(Locale.US, "%dm %02ds", minutes, seconds)
            minutes > 0 -> "${minutes}m"
            else -> "${seconds}s"
        }
    }
}
