package com.prayertimes.wear.sync

import android.content.Context
import com.google.android.gms.wearable.Wearable
import com.prayertimes.core.model.PrayerName
import com.prayertimes.core.sync.WearSyncContract
import kotlinx.coroutines.tasks.await

object WearSyncClient {
    suspend fun requestPhoneSync(context: Context): Boolean = runCatching {
        val nodes = Wearable.getNodeClient(context).connectedNodes.await()
        if (nodes.isEmpty()) return@runCatching false
        nodes.forEach { node ->
            Wearable.getMessageClient(context)
                .sendMessage(node.id, WearSyncContract.PATH_REQUEST_SYNC, ByteArray(0))
                .await()
        }
        true
    }.getOrDefault(false)

    suspend fun notifyPhoneReminderToggled(context: Context, prayer: PrayerName, enabled: Boolean) {
        runCatching {
            val payload = "${prayer.name}:$enabled".toByteArray(Charsets.UTF_8)
            val nodes = Wearable.getNodeClient(context).connectedNodes.await()
            nodes.forEach { node ->
                Wearable.getMessageClient(context)
                    .sendMessage(node.id, WearSyncContract.PATH_TOGGLE_REMINDER, payload)
                    .await()
            }
        }
    }
}
