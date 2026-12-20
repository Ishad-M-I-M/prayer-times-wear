package com.prayertimes.core.data.acju

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class AcjuZoneInfo(
    val id: String,
    val shortName: String,
    val districtsDescription: String,
    val centroidLat: Double,
    val centroidLng: Double,
    val keywords: List<String>
) {
    val displayLabel: String get() = "Zone $id — $districtsDescription"
}

object SriLankaZoneResolver {
    val ZONES: List<AcjuZoneInfo> = listOf(
        AcjuZoneInfo(
            id = "01",
            shortName = "Colombo",
            districtsDescription = "Colombo, Gampaha, Kalutara",
            centroidLat = 6.9271,
            centroidLng = 79.8612,
            keywords = listOf("colombo", "gampaha", "kalutara", "negombo", "dehiwala", "moratuwa", "panadura", "kotte", "kelaniya", "beruwala")
        ),
        AcjuZoneInfo(
            id = "02",
            shortName = "Jaffna",
            districtsDescription = "Jaffna, Nallur",
            centroidLat = 9.6615,
            centroidLng = 80.0255,
            keywords = listOf("jaffna", "nallur", "chavakachcheri", "point pedro")
        ),
        AcjuZoneInfo(
            id = "03",
            shortName = "Mullaitivu",
            districtsDescription = "Mullaitivu (except Nallur), Kilinochchi, Vavuniya",
            centroidLat = 9.0500,
            centroidLng = 80.5500,
            keywords = listOf("mullaitivu", "kilinochchi", "vavuniya")
        ),
        AcjuZoneInfo(
            id = "04",
            shortName = "Mannar",
            districtsDescription = "Mannar, Puttalam",
            centroidLat = 8.4362,
            centroidLng = 79.8323,
            keywords = listOf("mannar", "puttalam", "chilaw", "kalpitiya", "wennappuwa")
        ),
        AcjuZoneInfo(
            id = "05",
            shortName = "Anuradhapura",
            districtsDescription = "Anuradhapura, Polonnaruwa",
            centroidLat = 8.1500,
            centroidLng = 80.6500,
            keywords = listOf("anuradhapura", "polonnaruwa", "kekirawa", "dambulla")
        ),
        AcjuZoneInfo(
            id = "06",
            shortName = "Kurunegala",
            districtsDescription = "Kurunegala",
            centroidLat = 7.4863,
            centroidLng = 80.3647,
            keywords = listOf("kurunegala", "kuliyapitiya", "narammala")
        ),
        AcjuZoneInfo(
            id = "07",
            shortName = "Kandy",
            districtsDescription = "Kandy, Matale, Nuwara Eliya",
            centroidLat = 7.2906,
            centroidLng = 80.6337,
            keywords = listOf("kandy", "matale", "nuwara eliya", "gampola", "akure", "hatton", "nawalapitiya")
        ),
        AcjuZoneInfo(
            id = "08",
            shortName = "Batticaloa",
            districtsDescription = "Batticaloa, Ampara",
            centroidLat = 7.4800,
            centroidLng = 81.7500,
            keywords = listOf("batticaloa", "ampara", "kattankudy", "kalmunai", "sainthamaruthu", "akkaraipattu", "eravur")
        ),
        AcjuZoneInfo(
            id = "09",
            shortName = "Trincomalee",
            districtsDescription = "Trincomalee",
            centroidLat = 8.5874,
            centroidLng = 81.2152,
            keywords = listOf("trincomalee", "trinco", "kinniya", "muttur")
        ),
        AcjuZoneInfo(
            id = "10",
            shortName = "Badulla",
            districtsDescription = "Badulla, Monaragala, Padiyatalawa, Dehiaththakandiya",
            centroidLat = 6.9934,
            centroidLng = 81.0550,
            keywords = listOf("badulla", "monaragala", "padiyatalawa", "dehiaththakandiya", "dehiattakandiya", "bandarawela", "wellawaya")
        ),
        AcjuZoneInfo(
            id = "11",
            shortName = "Ratnapura",
            districtsDescription = "Ratnapura, Kegalle",
            centroidLat = 6.8500,
            centroidLng = 80.3800,
            keywords = listOf("ratnapura", "kegalle", "mawanella", "balangoda", "embilipitiya")
        ),
        AcjuZoneInfo(
            id = "12",
            shortName = "Galle",
            districtsDescription = "Galle, Matara",
            centroidLat = 6.0329,
            centroidLng = 80.2168,
            keywords = listOf("galle", "matara", "weligama", "ambalangoda", "hikkaduwa")
        ),
        AcjuZoneInfo(
            id = "13",
            shortName = "Hambantota",
            districtsDescription = "Hambantota",
            centroidLat = 6.1429,
            centroidLng = 81.1212,
            keywords = listOf("hambantota", "tangalle", "tissamaharama", "beliatta")
        )
    )

    private val byId = ZONES.associateBy { it.id }

    fun getZone(id: String): AcjuZoneInfo = byId[id.padStart(2, '0')] ?: ZONES.first()

    /** Rough bounding box covering Sri Lanka + coastal islands */
    fun isInSriLanka(lat: Double, lng: Double): Boolean {
        return lat in 5.85..9.90 && lng in 79.50..82.00
    }

    /**
     * Resolves ACJU Zone ("01".."13"). Locality/district hints take precedence for
     * ACJU's boundary exceptions (e.g., Nallur -> 02, Dehiaththakandiya/Padiyatalawa -> 10).
     */
    fun resolveZone(lat: Double, lng: Double, localityHint: String? = null): AcjuZoneInfo {
        if (!localityHint.isNullOrBlank()) {
            val lower = localityHint.lowercase()
            // Check exact boundary exceptions first
            if ("nallur" in lower) return getZone("02")
            if ("dehiaththakandiya" in lower || "dehiattakandiya" in lower || "padiyatalawa" in lower) {
                return getZone("10")
            }
            for (zone in ZONES) {
                if (zone.keywords.any { it in lower }) {
                    return zone
                }
            }
        }
        return ZONES.minByOrNull { haversineKm(lat, lng, it.centroidLat, it.centroidLng) } ?: ZONES.first()
    }

    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }
}
