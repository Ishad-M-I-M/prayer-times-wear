package com.prayertimes.wear.sync

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService
import com.prayertimes.core.sync.WearSyncContract
import com.prayertimes.wear.WearApp
import com.prayertimes.wear.alarm.WatchAlarmScheduler
import com.prayertimes.wear.complications.ComplicationUpdater
import kotlinx.coroutines.launch

class WearDataSyncService : WearableListenerService() {
    override fun onDataChanged(dataEvents: DataEventBuffer) {
        val app = application as WearApp
        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED &&
                event.dataItem.uri.path == WearSyncContract.PATH_SCHEDULE_BUNDLE
            ) {
                val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                val rawJson = dataMap.getString(WearSyncContract.KEY_BUNDLE_JSON) ?: continue
                val bundle = WearSyncContract.decodeBundle(rawJson) ?: continue

                app.appScope.launch {
                    app.cacheStore.saveSyncedBundle(bundle)
                    app.settingsStore.saveSettings(bundle.settings)
                    app.settingsStore.setLastSyncEpochMs(System.currentTimeMillis())
                    WatchAlarmScheduler.rescheduleNext(this@WearDataSyncService)
                    ComplicationUpdater.requestAll(this@WearDataSyncService)
                }
            }
        }
    }
}
