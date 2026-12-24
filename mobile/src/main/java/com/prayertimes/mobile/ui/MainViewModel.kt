package com.prayertimes.mobile.ui

import android.annotation.SuppressLint
import android.app.Application
import android.location.Geocoder
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.LocationServices
import com.prayertimes.core.data.acju.SriLankaZoneResolver
import com.prayertimes.core.data.remote.CustomEndpointTestResult
import com.prayertimes.core.domain.PrayerSnapshot
import com.prayertimes.core.domain.PrayerTimelineEngine
import com.prayertimes.core.model.AcjuElevationBand
import com.prayertimes.core.model.AlertRouting
import com.prayertimes.core.model.AppSettings
import com.prayertimes.core.model.AsrMadhab
import com.prayertimes.core.model.CalcMethod
import com.prayertimes.core.model.CustomEndpointConfig
import com.prayertimes.core.model.PrayerDay
import com.prayertimes.core.model.PrayerName
import com.prayertimes.core.model.PrayerReminderRule
import com.prayertimes.core.model.PrayerSourceMode
import com.prayertimes.core.model.WatchHapticPattern
import com.prayertimes.mobile.MobileApp
import com.prayertimes.mobile.alarm.PhoneAlarmScheduler
import com.prayertimes.mobile.sync.WatchConnectionInfo
import com.prayertimes.mobile.widget.PrayerTimesWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import java.util.TimeZone

data class MainUiState(
    val settings: AppSettings = AppSettings(),
    val effectiveMode: PrayerSourceMode = PrayerSourceMode.ACJU_SRI_LANKA,
    val today: PrayerDay? = null,
    val tomorrow: PrayerDay? = null,
    val snapshot: PrayerSnapshot? = null,
    val watchInfo: WatchConnectionInfo = WatchConnectionInfo(false, null, 0),
    val lastSyncEpochMs: Long = 0L,
    val isSyncing: Boolean = false,
    val isTestingEndpoint: Boolean = false,
    val customTestResult: CustomEndpointTestResult? = null,
    val statusMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as MobileApp
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var cachedToday: PrayerDay? = null
    private var cachedTomorrow: PrayerDay? = null

    init {
        viewModelScope.launch {
            app.settingsStore.settingsFlow.collect { settings ->
                _uiState.update {
                    it.copy(
                        settings = settings,
                        effectiveMode = app.prayerRepository.effectiveSourceMode(settings)
                    )
                }
                refreshSchedule(settings, allowNetwork = true)
                refreshWatchStatus()
            }
        }
        viewModelScope.launch {
            app.settingsStore.lastSyncEpochMsFlow.collect { ts ->
                _uiState.update { it.copy(lastSyncEpochMs = ts) }
            }
        }
        viewModelScope.launch {
            while (true) {
                recomputeSnapshot()
                delay(1_000L)
            }
        }
    }

    private fun refreshSchedule(settings: AppSettings, allowNetwork: Boolean) {
        viewModelScope.launch {
            val zoneId = app.prayerRepository.resolveZoneId(settings)
            val todayDate = LocalDate.now(zoneId)
            val todayOffline = app.prayerRepository.resolveDayOfflineFirst(todayDate, settings)
            val tomorrowOffline = app.prayerRepository.resolveDayOfflineFirst(todayDate.plusDays(1), settings)
            cachedToday = todayOffline
            cachedTomorrow = tomorrowOffline
            recomputeSnapshot()

            if (allowNetwork) {
                val todayNet = app.prayerRepository.resolveDay(todayDate, settings, allowNetwork = true)
                val tomorrowNet = app.prayerRepository.resolveDay(todayDate.plusDays(1), settings, allowNetwork = true)
                cachedToday = todayNet
                cachedTomorrow = tomorrowNet
                recomputeSnapshot()
                PrayerTimesWidgetProvider.updateAll(app)
            }
        }
    }

    private fun recomputeSnapshot() {
        val settings = _uiState.value.settings
        val today = cachedToday ?: return
        val tomorrow = cachedTomorrow ?: return
        val zoneId = app.prayerRepository.resolveZoneId(settings)
        val snap = PrayerTimelineEngine.computeSnapshot(
            now = Instant.now(),
            today = today,
            tomorrow = tomorrow,
            zoneId = zoneId,
            settings = settings
        )
        _uiState.update {
            it.copy(today = today, tomorrow = tomorrow, snapshot = snap)
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            app.settingsStore.updateSettings(transform)
            PhoneAlarmScheduler.rescheduleNext(app)
            PrayerTimesWidgetProvider.updateAll(app)
            app.wearSyncManager.pushScheduleToWatch()
        }
    }

    fun setPrayerOffset(prayer: PrayerName, offsetMinutes: Int) {
        updateSettings { s ->
            val current = s.reminderRules[prayer] ?: PrayerReminderRule()
            val updated = if (offsetMinutes <= 0) {
                current.copy(enabled = false, preReminderMinutes = 0)
            } else {
                current.copy(enabled = true, preReminderMinutes = offsetMinutes)
            }
            s.copy(reminderRules = s.reminderRules + (prayer to updated))
        }
    }

    fun setPrayerEnabled(prayer: PrayerName, enabled: Boolean) {
        updateSettings { s ->
            val current = s.reminderRules[prayer] ?: PrayerReminderRule()
            val offset = if (enabled && current.preReminderMinutes == 0) 15 else current.preReminderMinutes
            s.copy(reminderRules = s.reminderRules + (prayer to current.copy(enabled = enabled, preReminderMinutes = offset)))
        }
    }

    fun setPrayerAtTime(prayer: PrayerName, atTime: Boolean) {
        updateSettings { s ->
            val current = s.reminderRules[prayer] ?: PrayerReminderRule()
            s.copy(reminderRules = s.reminderRules + (prayer to current.copy(alertAtPrayerTime = atTime)))
        }
    }

    fun setSourceMode(mode: PrayerSourceMode) {
        updateSettings { it.copy(sourceMode = mode) }
    }

    fun setAcjuZone(zoneId: String) {
        val info = SriLankaZoneResolver.getZone(zoneId)
        updateSettings {
            it.copy(
                acjuZoneId = info.id,
                locationName = info.shortName,
                latitude = info.centroidLat,
                longitude = info.centroidLng,
                zoneId = "Asia/Colombo"
            )
        }
    }

    fun setMadhab(madhab: AsrMadhab) = updateSettings { it.copy(madhab = madhab) }

    fun setElevationBand(band: AcjuElevationBand) = updateSettings { it.copy(elevationBand = band) }

    fun setCalcMethod(method: CalcMethod) = updateSettings { it.copy(calcMethod = method) }

    fun setRouting(routing: AlertRouting) = updateSettings { it.copy(routing = routing) }

    fun setHaptics(pattern: WatchHapticPattern) = updateSettings { it.copy(hapticPattern = pattern) }

    fun setFridayMode(enabled: Boolean) = updateSettings { it.copy(fridayJumahMode = enabled) }

    fun setShowCountdownOnWatchFace(show: Boolean) = updateSettings { it.copy(showCountdownOnWatchFace = show) }

    fun setUse24Hour(use24h: Boolean) = updateSettings { it.copy(use24HourFormat = use24h) }

    fun testCustomEndpoint(config: CustomEndpointConfig) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingEndpoint = true, customTestResult = null) }
            val s = _uiState.value.settings
            val date = LocalDate.now(app.prayerRepository.resolveZoneId(s))
            val result = app.customEndpointClient.testEndpoint(
                config = config,
                date = date,
                latitude = s.latitude,
                longitude = s.longitude,
                acjuZoneId = s.acjuZoneId,
                methodId = s.calcMethod.alAdhanId
            )
            _uiState.update { it.copy(isTestingEndpoint = false, customTestResult = result) }
        }
    }

    fun applyCustomEndpoint(config: CustomEndpointConfig) {
        updateSettings {
            it.copy(
                sourceMode = PrayerSourceMode.CUSTOM_ENDPOINT,
                customEndpoint = config
            )
        }
        setStatus("Custom endpoint saved & synced to Watch")
    }

    fun refreshRemoteMonth() {
        viewModelScope.launch {
            val s = _uiState.value.settings
            val res = app.prayerRepository.refreshRemoteMonth(YearMonth.now(), s)
            setStatus(
                if (res.isSuccess) "Cached ${res.getOrDefault(0)} days for offline use"
                else "Refresh failed: ${res.exceptionOrNull()?.message}"
            )
            refreshSchedule(s, allowNetwork = false)
            PrayerTimesWidgetProvider.updateAll(app)
        }
    }

    @SuppressLint("MissingPermission")
    fun detectGpsLocation() {
        viewModelScope.launch {
            runCatching {
                val client = LocationServices.getFusedLocationProviderClient(app)
                val loc = client.lastLocation.await()
                    ?: error("Location unavailable — open Maps once or select a zone manually")
                val hint = withContext(Dispatchers.IO) {
                    runCatching {
                        @Suppress("DEPRECATION")
                        Geocoder(app, Locale.getDefault())
                            .getFromLocation(loc.latitude, loc.longitude, 1)
                            ?.firstOrNull()
                            ?.let { "${it.locality.orEmpty()} ${it.subAdminArea.orEmpty()} ${it.adminArea.orEmpty()}" }
                    }.getOrNull()
                }
                val tz = TimeZone.getDefault().id
                if (SriLankaZoneResolver.isInSriLanka(loc.latitude, loc.longitude)) {
                    val zone = SriLankaZoneResolver.resolveZone(loc.latitude, loc.longitude, hint)
                    updateSettings {
                        it.copy(
                            latitude = loc.latitude,
                            longitude = loc.longitude,
                            locationName = zone.shortName,
                            zoneId = "Asia/Colombo",
                            acjuZoneId = zone.id,
                            sourceMode = if (it.sourceMode == PrayerSourceMode.CUSTOM_ENDPOINT) it.sourceMode else PrayerSourceMode.AUTO
                        )
                    }
                    setStatus("Detected ${zone.shortName} → ACJU Zone ${zone.id}")
                } else {
                    val city = hint?.trim()?.split(" ")?.firstOrNull { it.isNotBlank() } ?: "Current Location"
                    updateSettings {
                        it.copy(
                            latitude = loc.latitude,
                            longitude = loc.longitude,
                            locationName = city,
                            zoneId = tz,
                            sourceMode = if (it.sourceMode == PrayerSourceMode.CUSTOM_ENDPOINT) it.sourceMode else PrayerSourceMode.AUTO
                        )
                    }
                    setStatus("Location updated to $city ($tz)")
                }
            }.onFailure { err ->
                setStatus(err.message ?: "Could not detect location")
            }
        }
    }

    fun refreshWatchStatus() {
        viewModelScope.launch {
            val info = app.wearSyncManager.getWatchConnection()
            _uiState.update { it.copy(watchInfo = info) }
        }
    }

    fun syncToWatchNow() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            val result = app.wearSyncManager.pushScheduleToWatch()
            refreshWatchStatus()
            _uiState.update {
                it.copy(
                    isSyncing = false,
                    statusMessage = if (result.isSuccess) {
                        "Synced ${result.getOrDefault(14)} days & settings to Watch"
                    } else {
                        "Sync queued (connect Wear OS watch to deliver)"
                    }
                )
            }
        }
    }

    fun openWatchFaceOnWatch() {
        viewModelScope.launch {
            val ok = app.wearSyncManager.openWatchFaceInstallOnWatch()
            setStatus(
                if (ok) "Sent watch face prompt to Watch"
                else "No connected Wear OS watch detected"
            )
        }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun setStatus(msg: String) {
        _uiState.update { it.copy(statusMessage = msg) }
    }
}
