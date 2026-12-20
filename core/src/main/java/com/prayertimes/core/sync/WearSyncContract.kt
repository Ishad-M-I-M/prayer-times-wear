package com.prayertimes.core.sync

import com.prayertimes.core.model.SyncedScheduleBundle
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object WearSyncContract {
    const val CAPABILITY_PHONE = "prayer_times_phone"
    const val CAPABILITY_WEAR = "prayer_times_wear"

    /** Phone -> Watch full schedule + settings bundle */
    const val PATH_SCHEDULE_BUNDLE = "/prayer_times/schedule_bundle"
    const val KEY_BUNDLE_JSON = "bundle_json"
    const val KEY_UPDATED_AT = "updated_at"

    /** Watch -> Phone reminder toggle / request sync messages */
    const val PATH_REQUEST_SYNC = "/prayer_times/request_sync"
    const val PATH_TOGGLE_REMINDER = "/prayer_times/toggle_reminder"
    const val PATH_DISMISS_REMINDER = "/prayer_times/dismiss_reminder"

    const val WATCH_FACE_PACKAGE = "com.sa2s.prayertimes.watchface"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeBundle(bundle: SyncedScheduleBundle): String = json.encodeToString(bundle)

    fun decodeBundle(raw: String): SyncedScheduleBundle? =
        runCatching { json.decodeFromString<SyncedScheduleBundle>(raw) }.getOrNull()
}
