package com.prayertimes.core.data

import android.content.Context
import com.prayertimes.core.model.PrayerDay
import com.prayertimes.core.model.SyncedScheduleBundle
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate

class ScheduleCacheStore(context: Context) {
    private val cacheDir = File(context.applicationContext.filesDir, "prayer_cache").apply { mkdirs() }
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun saveDays(cacheKey: String, days: List<PrayerDay>) {
        synchronized(this) {
            val file = fileFor(cacheKey)
            val tmp = File(cacheDir, "${file.name}.tmp")
            tmp.writeText(json.encodeToString(days), Charsets.UTF_8)
            tmp.renameTo(file)
        }
    }

    fun getDay(cacheKey: String, date: LocalDate): PrayerDay? {
        val dateIso = date.toString()
        return loadDays(cacheKey).firstOrNull { it.dateIso == dateIso }
    }

    fun loadDays(cacheKey: String): List<PrayerDay> {
        val file = fileFor(cacheKey)
        if (!file.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<List<PrayerDay>>(file.readText(Charsets.UTF_8))
        }.getOrDefault(emptyList())
    }

    fun saveSyncedBundle(bundle: SyncedScheduleBundle) {
        synchronized(this) {
            val file = File(cacheDir, SYNCED_BUNDLE_FILE)
            val tmp = File(cacheDir, "$SYNCED_BUNDLE_FILE.tmp")
            tmp.writeText(json.encodeToString(bundle), Charsets.UTF_8)
            tmp.renameTo(file)
        }
    }

    fun loadSyncedBundle(): SyncedScheduleBundle? {
        val file = File(cacheDir, SYNCED_BUNDLE_FILE)
        if (!file.exists()) return null
        return runCatching {
            json.decodeFromString<SyncedScheduleBundle>(file.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    private fun fileFor(cacheKey: String): File {
        val safe = cacheKey.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(cacheDir, "$safe.json")
    }

    companion object {
        private const val SYNCED_BUNDLE_FILE = "synced_watch_bundle.json"
    }
}
