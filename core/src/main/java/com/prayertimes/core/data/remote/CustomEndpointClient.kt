package com.prayertimes.core.data.remote

import com.prayertimes.core.model.CustomEndpointConfig
import com.prayertimes.core.model.PrayerDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.LocalDate
import java.util.Locale

data class CustomEndpointTestResult(
    val success: Boolean,
    val resolvedUrl: String,
    val httpCode: Int?,
    val latencyMs: Long,
    val prayerDay: PrayerDay?,
    val rawSnippet: String,
    val errorMessage: String? = null
)

object FlexibleTimeParser {
    private val TIME_24_OR_12 = Regex("""\b(\d{1,2}):(\d{2})(?::\d{2})?\s*([AaPp][Mm])?\b""")

    /** Parses strings like "05:00", "05:00 (+0530)", "5:00 AM", "3:37 PM" into minutes (0..1439). */
    fun parseToMinutes(raw: String?): Int? {
        if (raw.isNullOrBlank()) return null
        val match = TIME_24_OR_12.find(raw.trim()) ?: return null
        var hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        val ampm = match.groupValues[3].uppercase(Locale.US)

        if (ampm == "AM") {
            if (hour == 12) hour = 0
        } else if (ampm == "PM") {
            if (hour < 12) hour += 12
        }
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }
}

object JsonPathExtractor {
    private val TOKEN_REGEX = Regex("""([^.\[\]]+)|\[(\d+)]""")

    /**
     * Lightweight JSONPath extractor supporting paths like:
     * - `$.data.timings.Fajr`
     * - `data.timings.Fajr`
     * - `$.days[0].fajr`
     */
    fun extractString(root: JsonElement, rawPath: String): String? {
        val cleaned = rawPath.trim().removePrefix("$").removePrefix(".")
        if (cleaned.isEmpty()) return null

        var current: JsonElement? = root
        for (match in TOKEN_REGEX.findAll(cleaned)) {
            if (current == null) return null
            val key = match.groupValues[1]
            val indexStr = match.groupValues[2]
            current = when {
                indexStr.isNotEmpty() -> {
                    val idx = indexStr.toIntOrNull() ?: return null
                    (current as? JsonArray)?.getOrNull(idx)
                }
                key.isNotEmpty() -> {
                    (current as? JsonObject)?.get(key)
                }
                else -> null
            }
        }
        return (current as? JsonPrimitive)?.content
    }
}

class CustomEndpointClient(
    private val httpClient: OkHttpClient = AlAdhanClient.defaultHttpClient()
) {
    fun resolveUrl(
        template: String,
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        acjuZoneId: String,
        methodId: Int
    ): String {
        return template
            .replace("{lat}", latitude.toString())
            .replace("{lng}", longitude.toString())
            .replace("{lon}", longitude.toString())
            .replace("{date}", date.toString())
            .replace("{day}", String.format(Locale.US, "%02d", date.dayOfMonth))
            .replace("{month}", String.format(Locale.US, "%02d", date.monthValue))
            .replace("{year}", date.year.toString())
            .replace("{zone}", acjuZoneId)
            .replace("{method}", methodId.toString())
    }

    internal fun parsePrayerDayFromJson(
        body: String,
        date: LocalDate,
        config: CustomEndpointConfig
    ): Result<PrayerDay> = runCatching {
        val root = json.parseToJsonElement(body)
        val fajr = FlexibleTimeParser.parseToMinutes(JsonPathExtractor.extractString(root, config.fajrPath))
            ?: error("Could not parse Fajr at '${config.fajrPath}'")
        val sunrise = FlexibleTimeParser.parseToMinutes(JsonPathExtractor.extractString(root, config.sunrisePath))
            ?: error("Could not parse Sunrise at '${config.sunrisePath}'")
        val dhuhr = FlexibleTimeParser.parseToMinutes(JsonPathExtractor.extractString(root, config.dhuhrPath))
            ?: error("Could not parse Dhuhr at '${config.dhuhrPath}'")
        val asr = FlexibleTimeParser.parseToMinutes(JsonPathExtractor.extractString(root, config.asrPath))
            ?: error("Could not parse Asr at '${config.asrPath}'")
        val maghrib = FlexibleTimeParser.parseToMinutes(JsonPathExtractor.extractString(root, config.maghribPath))
            ?: error("Could not parse Maghrib at '${config.maghribPath}'")
        val isha = FlexibleTimeParser.parseToMinutes(JsonPathExtractor.extractString(root, config.ishaPath))
            ?: error("Could not parse Isha at '${config.ishaPath}'")

        PrayerDay(
            dateIso = date.toString(),
            fajr = fajr,
            sunrise = sunrise,
            dhuhr = dhuhr,
            asr = asr,
            maghrib = maghrib,
            isha = isha,
            sourceLabel = "Custom API"
        )
    }

    suspend fun fetchDay(
        config: CustomEndpointConfig,
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        acjuZoneId: String,
        methodId: Int
    ): Result<PrayerDay> {
        val result = testEndpoint(config, date, latitude, longitude, acjuZoneId, methodId)
        return if (result.success && result.prayerDay != null) {
            Result.success(result.prayerDay)
        } else {
            Result.failure(IllegalStateException(result.errorMessage ?: "Custom endpoint request failed"))
        }
    }

    suspend fun testEndpoint(
        config: CustomEndpointConfig,
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        acjuZoneId: String,
        methodId: Int
    ): CustomEndpointTestResult = withContext(Dispatchers.IO) {
        val url = resolveUrl(config.urlTemplate, date, latitude, longitude, acjuZoneId, methodId)
        val started = System.currentTimeMillis()
        try {
            val builder = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
            if (config.headerName.isNotBlank() && config.headerValue.isNotBlank()) {
                builder.header(config.headerName.trim(), config.headerValue.trim())
            }
            httpClient.newCall(builder.build()).execute().use { resp ->
                val latency = System.currentTimeMillis() - started
                val body = resp.body?.string().orEmpty()
                val snippet = body.take(800)
                if (!resp.isSuccessful) {
                    return@withContext CustomEndpointTestResult(
                        success = false,
                        resolvedUrl = url,
                        httpCode = resp.code,
                        latencyMs = latency,
                        prayerDay = null,
                        rawSnippet = snippet,
                        errorMessage = "HTTP ${resp.code}: ${resp.message}"
                    )
                }
                val parsed = parsePrayerDayFromJson(body, date, config)
                if (parsed.isSuccess) {
                    CustomEndpointTestResult(
                        success = true,
                        resolvedUrl = url,
                        httpCode = resp.code,
                        latencyMs = latency,
                        prayerDay = parsed.getOrNull(),
                        rawSnippet = snippet
                    )
                } else {
                    CustomEndpointTestResult(
                        success = false,
                        resolvedUrl = url,
                        httpCode = resp.code,
                        latencyMs = latency,
                        prayerDay = null,
                        rawSnippet = snippet,
                        errorMessage = parsed.exceptionOrNull()?.message ?: "JSON mapping error"
                    )
                }
            }
        } catch (t: Throwable) {
            CustomEndpointTestResult(
                success = false,
                resolvedUrl = url,
                httpCode = null,
                latencyMs = System.currentTimeMillis() - started,
                prayerDay = null,
                rawSnippet = "",
                errorMessage = t.message ?: t::class.simpleName ?: "Network error"
            )
        }
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }
    }
}
