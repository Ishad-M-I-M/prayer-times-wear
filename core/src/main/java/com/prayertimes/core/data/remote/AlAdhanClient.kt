package com.prayertimes.core.data.remote

import com.prayertimes.core.model.AsrMadhab
import com.prayertimes.core.model.CalcMethod
import com.prayertimes.core.model.PrayerDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.TimeUnit

class AlAdhanClient(
    private val httpClient: OkHttpClient = defaultHttpClient()
) {
    suspend fun fetchMonth(
        yearMonth: YearMonth,
        latitude: Double,
        longitude: Double,
        method: CalcMethod,
        madhab: AsrMadhab
    ): Result<List<PrayerDay>> = withContext(Dispatchers.IO) {
        runCatching {
            val school = if (madhab == AsrMadhab.HANAFI) 1 else 0
            val url = "https://api.aladhan.com/v1/calendar/${yearMonth.year}/${yearMonth.monthValue}" +
                "?latitude=$latitude&longitude=$longitude&method=${method.alAdhanId}&school=$school"
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()

            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("AlAdhan HTTP ${resp.code}: ${resp.message}")
                }
                val body = resp.body?.string() ?: error("Empty AlAdhan response body")
                parseCalendarResponse(body, yearMonth, method)
            }
        }
    }

    internal fun parseCalendarResponse(
        body: String,
        yearMonth: YearMonth,
        method: CalcMethod
    ): List<PrayerDay> {
        val root = json.parseToJsonElement(body).jsonObject
        val dataArray = root["data"]?.jsonArray ?: error("Missing 'data' array in AlAdhan response")
        val results = mutableListOf<PrayerDay>()

        for ((index, element) in dataArray.withIndex()) {
            val obj = element.jsonObject
            val timings = obj["timings"]?.jsonObject ?: continue
            val dayNum = obj["date"]?.jsonObject?.get("gregorian")?.jsonObject?.get("day")
                ?.jsonPrimitive?.content?.toIntOrNull() ?: (index + 1)
            val date = LocalDate.of(yearMonth.year, yearMonth.monthValue, dayNum.coerceIn(1, yearMonth.lengthOfMonth()))

            val fajr = FlexibleTimeParser.parseToMinutes(timings["Fajr"]?.jsonPrimitive?.content) ?: continue
            val sunrise = FlexibleTimeParser.parseToMinutes(timings["Sunrise"]?.jsonPrimitive?.content) ?: continue
            val dhuhr = FlexibleTimeParser.parseToMinutes(timings["Dhuhr"]?.jsonPrimitive?.content) ?: continue
            val asr = FlexibleTimeParser.parseToMinutes(timings["Asr"]?.jsonPrimitive?.content) ?: continue
            val maghrib = FlexibleTimeParser.parseToMinutes(timings["Maghrib"]?.jsonPrimitive?.content) ?: continue
            val isha = FlexibleTimeParser.parseToMinutes(timings["Isha"]?.jsonPrimitive?.content) ?: continue

            results.add(
                PrayerDay(
                    dateIso = date.toString(),
                    fajr = fajr,
                    sunrise = sunrise,
                    dhuhr = dhuhr,
                    asr = asr,
                    maghrib = maghrib,
                    isha = isha,
                    sourceLabel = "AlAdhan (${method.name})"
                )
            )
        }
        return results
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }
}
