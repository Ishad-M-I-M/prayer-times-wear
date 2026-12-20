package com.prayertimes.core.domain

import com.prayertimes.core.data.ScheduleCacheStore
import com.prayertimes.core.data.acju.AcjuDatasetRepository
import com.prayertimes.core.data.acju.SriLankaZoneResolver
import com.prayertimes.core.data.offline.AstronomicalPrayerCalculator
import com.prayertimes.core.data.remote.AlAdhanClient
import com.prayertimes.core.data.remote.CustomEndpointClient
import com.prayertimes.core.model.AppSettings
import com.prayertimes.core.model.PrayerDay
import com.prayertimes.core.model.PrayerSourceMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

class PrayerTimeRepository(
    private val acjuRepository: AcjuDatasetRepository,
    private val cacheStore: ScheduleCacheStore,
    private val alAdhanClient: AlAdhanClient = AlAdhanClient(),
    private val customEndpointClient: CustomEndpointClient = CustomEndpointClient()
) {
    fun resolveZoneId(settings: AppSettings): ZoneId {
        return runCatching { ZoneId.of(settings.zoneId) }.getOrElse { ZoneId.systemDefault() }
    }

    fun effectiveSourceMode(settings: AppSettings): PrayerSourceMode {
        return when (settings.sourceMode) {
            PrayerSourceMode.AUTO -> {
                if (SriLankaZoneResolver.isInSriLanka(settings.latitude, settings.longitude)) {
                    PrayerSourceMode.ACJU_SRI_LANKA
                } else {
                    PrayerSourceMode.ALADHAN_API
                }
            }
            else -> settings.sourceMode
        }
    }

    /** Fast local/cached resolution safe for watch faces, alarms, and instant UI rendering. */
    fun resolveDayOfflineFirst(date: LocalDate, settings: AppSettings): PrayerDay {
        val zoneId = resolveZoneId(settings)
        val effective = effectiveSourceMode(settings)

        // Watch-synced bundle wins for remote custom/AlAdhan days when available
        if (effective == PrayerSourceMode.ALADHAN_API || effective == PrayerSourceMode.CUSTOM_ENDPOINT) {
            val cached = cacheStore.getDay(remoteCacheKey(effective, YearMonth.from(date), settings), date)
                ?: cacheStore.loadSyncedBundle()?.days?.firstOrNull { it.dateIso == date.toString() }
            if (cached != null) return cached
        }

        return when (effective) {
            PrayerSourceMode.ACJU_SRI_LANKA -> acjuRepository.getPrayerDay(
                zoneId = settings.acjuZoneId,
                date = date,
                madhab = settings.madhab,
                elevationBand = settings.elevationBand
            )
            PrayerSourceMode.OFFLINE_CALC,
            PrayerSourceMode.ALADHAN_API,
            PrayerSourceMode.CUSTOM_ENDPOINT,
            PrayerSourceMode.AUTO -> AstronomicalPrayerCalculator.calculateDay(
                date = date,
                latitude = settings.latitude,
                longitude = settings.longitude,
                zoneId = zoneId,
                method = settings.calcMethod,
                madhab = settings.madhab
            )
        }
    }

    suspend fun resolveDay(date: LocalDate, settings: AppSettings, allowNetwork: Boolean = true): PrayerDay {
        val effective = effectiveSourceMode(settings)
        if (!allowNetwork || effective == PrayerSourceMode.ACJU_SRI_LANKA || effective == PrayerSourceMode.OFFLINE_CALC) {
            return resolveDayOfflineFirst(date, settings)
        }

        val ym = YearMonth.from(date)
        val key = remoteCacheKey(effective, ym, settings)
        cacheStore.getDay(key, date)?.let { return it }

        if (effective == PrayerSourceMode.ALADHAN_API) {
            val fetched = alAdhanClient.fetchMonth(
                yearMonth = ym,
                latitude = settings.latitude,
                longitude = settings.longitude,
                method = settings.calcMethod,
                madhab = settings.madhab
            ).getOrNull()
            if (!fetched.isNullOrEmpty()) {
                cacheStore.saveDays(key, fetched)
                fetched.firstOrNull { it.dateIso == date.toString() }?.let { return it }
            }
        } else if (effective == PrayerSourceMode.CUSTOM_ENDPOINT) {
            val day = customEndpointClient.fetchDay(
                config = settings.customEndpoint,
                date = date,
                latitude = settings.latitude,
                longitude = settings.longitude,
                acjuZoneId = settings.acjuZoneId,
                methodId = settings.calcMethod.alAdhanId
            ).getOrNull()
            if (day != null) {
                val existing = cacheStore.loadDays(key).filterNot { it.dateIso == day.dateIso }
                cacheStore.saveDays(key, existing + day)
                return day
            }
        }

        return resolveDayOfflineFirst(date, settings)
    }

    fun resolveUpcomingDays(startDate: LocalDate, count: Int, settings: AppSettings): List<PrayerDay> {
        return (0 until count).map { offset ->
            resolveDayOfflineFirst(startDate.plusDays(offset.toLong()), settings)
        }
    }

    suspend fun refreshRemoteMonth(yearMonth: YearMonth, settings: AppSettings): Result<Int> {
        val effective = effectiveSourceMode(settings)
        if (effective != PrayerSourceMode.ALADHAN_API) {
            return Result.success(0)
        }
        val key = remoteCacheKey(effective, yearMonth, settings)
        return alAdhanClient.fetchMonth(
            yearMonth = yearMonth,
            latitude = settings.latitude,
            longitude = settings.longitude,
            method = settings.calcMethod,
            madhab = settings.madhab
        ).map { days ->
            cacheStore.saveDays(key, days)
            days.size
        }
    }

    private fun remoteCacheKey(mode: PrayerSourceMode, ym: YearMonth, settings: AppSettings): String {
        val lat = String.format(Locale.US, "%.2f", settings.latitude)
        val lng = String.format(Locale.US, "%.2f", settings.longitude)
        return when (mode) {
            PrayerSourceMode.ALADHAN_API -> "aladhan_${ym}_${lat}_${lng}_${settings.calcMethod.name}_${settings.madhab.name}"
            PrayerSourceMode.CUSTOM_ENDPOINT -> "custom_${ym}_${settings.customEndpoint.urlTemplate.hashCode()}"
            else -> "local_${ym}"
        }
    }
}
