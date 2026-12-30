package com.mapwrapped.data

import java.time.OffsetDateTime

data class LatLngPoint(
    val lat: Double,
    val lng: Double
) {
    fun gridKey(decimals: Int = 3): String {
        val latRounded = "%.${decimals}f".format(java.util.Locale.US, lat)
        val lngRounded = "%.${decimals}f".format(java.util.Locale.US, lng)
        return "$latRounded,$lngRounded"
    }

    fun shortLabel(): String {
        return "%.3f°, %.3f°".format(java.util.Locale.US, lat, lng)
    }
}

enum class TransportCategory(
    val displayName: String,
    val emoji: String
) {
    WALKING("Walking", "🚶"),
    RUNNING("Running", "🏃"),
    CYCLING("Cycling", "🚴"),
    DRIVING("Driving", "🚗"),
    TRANSIT("Transit", "🚆"),
    FLYING("Flying", "✈️"),
    WATER("Ferry / Boat", "⛴️"),
    OTHER("Moving", "🧭");

    companion object {
        fun fromRawType(raw: String?): TransportCategory {
            val normalized = raw?.uppercase() ?: return OTHER
            return when {
                normalized.contains("WALK") -> WALKING
                normalized.contains("RUN") -> RUNNING
                normalized.contains("CYCL") || normalized.contains("BIKE") -> CYCLING
                normalized.contains("FLY") || normalized.contains("AIR") -> FLYING
                normalized.contains("FERRY") || normalized.contains("BOAT") || normalized.contains("SAIL") -> WATER
                normalized.contains("SUBWAY") || normalized.contains("TRAIN") || normalized.contains("RAIL") ||
                    normalized.contains("BUS") || normalized.contains("TRAM") || normalized.contains("TRANSIT") -> TRANSIT
                normalized.contains("VEHICLE") || normalized.contains("DRIVE") || normalized.contains("CAR") ||
                    normalized.contains("MOTORCYCLE") || normalized.contains("TAXI") -> DRIVING
                else -> OTHER
            }
        }
    }
}

data class VisitRecord(
    val startTime: OffsetDateTime,
    val endTime: OffsetDateTime,
    val placeId: String?,
    val semanticType: String?,
    val placeName: String?,
    val location: LatLngPoint?,
    val probability: Double
) {
    val durationMinutes: Long
        get() = java.time.Duration.between(startTime, endTime).toMinutes().coerceAtLeast(0)
}

data class TripRecord(
    val startTime: OffsetDateTime,
    val endTime: OffsetDateTime,
    val category: TransportCategory,
    val rawType: String,
    val distanceMeters: Double,
    val startLocation: LatLngPoint?,
    val endLocation: LatLngPoint?
) {
    val durationMinutes: Long
        get() = java.time.Duration.between(startTime, endTime).toMinutes().coerceAtLeast(0)

    val distanceKm: Double
        get() = distanceMeters / 1000.0
}

data class ParsedTimeline(
    val visits: List<VisitRecord>,
    val trips: List<TripRecord>,
    val sourceFormat: String
) {
    val availableYears: List<Int>
        get() = (visits.map { it.startTime.year } + trips.map { it.startTime.year })
            .distinct()
            .sortedDescending()
}
