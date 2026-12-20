package com.prayertimes.mobile.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.wear.remote.interactions.RemoteActivityHelper
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.prayertimes.core.data.SettingsStore
import com.prayertimes.core.domain.PrayerTimeRepository
import com.prayertimes.core.model.SyncedScheduleBundle
import com.prayertimes.core.sync.WearSyncContract
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.util.concurrent.Executors

data class WatchConnectionInfo(
    val connected: Boolean,
    val deviceName: String?,
    val nodeCount: Int
)

class PhoneWearSyncManager(
    private val context: Context,
    private val settingsStore: SettingsStore,
    private val prayerRepository: PrayerTimeRepository
) {
    private val remoteHelper = RemoteActivityHelper(context, Executors.newSingleThreadExecutor())

    suspend fun getWatchConnection(): WatchConnectionInfo = runCatching {
        val nodes = Wearable.getNodeClient(context).connectedNodes.await()
        WatchConnectionInfo(
            connected = nodes.isNotEmpty(),
            deviceName = nodes.firstOrNull()?.displayName,
            nodeCount = nodes.size
        )
    }.getOrDefault(WatchConnectionInfo(connected = false, deviceName = null, nodeCount = 0))

    suspend fun isWatchConnected(): Boolean = getWatchConnection().connected

    suspend fun pushScheduleToWatch(): Result<Int> = runCatching {
        val settings = settingsStore.getSettings()
        val zoneId = prayerRepository.resolveZoneId(settings)
        val today = LocalDate.now(zoneId)
        val days = prayerRepository.resolveUpcomingDays(today, count = 14, settings = settings)
        val nowMs = System.currentTimeMillis()
        val bundle = SyncedScheduleBundle(settings = settings, days = days, syncedAtEpochMs = nowMs)

        val request = PutDataMapRequest.create(WearSyncContract.PATH_SCHEDULE_BUNDLE).apply {
            dataMap.putString(WearSyncContract.KEY_BUNDLE_JSON, WearSyncContract.encodeBundle(bundle))
            dataMap.putLong(WearSyncContract.KEY_UPDATED_AT, nowMs)
        }.asPutDataRequest().setUrgent()

        Wearable.getDataClient(context).putDataItem(request).await()
        settingsStore.setLastSyncEpochMs(nowMs)
        days.size
    }

    suspend fun openWatchFaceInstallOnWatch(): Boolean = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val nodes = Wearable.getNodeClient(context).connectedNodes.await()
            val node = nodes.firstOrNull() ?: return@runCatching false
            val intent = Intent(Intent.ACTION_VIEW)
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .setData(Uri.parse("market://details?id=${WearSyncContract.WATCH_FACE_PACKAGE}"))
            remoteHelper.startRemoteActivity(intent, node.id).get()
            true
        }.getOrDefault(false)
    }
}
