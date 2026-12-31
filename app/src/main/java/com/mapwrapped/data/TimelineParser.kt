package com.mapwrapped.data

import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.Reader
import java.io.StringReader
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Streaming Google Maps Timeline parser backed by Gson's [JsonReader].
 *
 * Designed for very large on-device exports (75 MB+) with a tiny constant memory
 * footprint—never buffers the entire JSON string or DOM in heap memory.
 * Skips bulky unused fields like `rawSignals`, `timelinePath`, and `userLocationProfile`.
 */
object TimelineParser {

    fun parse(jsonText: String): ParsedTimeline = parse(StringReader(jsonText))

    fun parse(reader: Reader): ParsedTimeline {
        JsonReader(reader).use { jr ->
            val token = jr.peek()
            return when (token) {
                JsonToken.BEGIN_ARRAY -> parseSemanticSegments(jr, "On-device Array")
                JsonToken.BEGIN_OBJECT -> parseRootObject(jr)
                JsonToken.END_DOCUMENT -> ParsedTimeline(emptyList(), emptyList(), "Empty")
                else -> throw IllegalArgumentException(
                    "Unrecognized JSON format. Expected Google Maps Timeline.json or Takeout JSON."
                )
            }
        }
    }

    private fun parseRootObject(jr: JsonReader): ParsedTimeline {
        var result: ParsedTimeline? = null
        jr.beginObject()
        while (jr.hasNext()) {
            when (jr.nextName()) {
                "semanticSegments" -> {
                    result = parseSemanticSegments(jr, "Timeline.json (semanticSegments)")
                }
                "timelineObjects" -> {
                    result = parseLegacyTakeout(jr)
                }
                else -> jr.skipValue() // Skip rawSignals, userLocationProfile, etc.
            }
        }
        jr.endObject()
        return result ?: throw IllegalArgumentException(
            "Unrecognized JSON format. Expected semanticSegments or timelineObjects."
        )
    }

    private fun parseSemanticSegments(jr: JsonReader, formatLabel: String): ParsedTimeline {
        val visits = mutableListOf<VisitRecord>()
        val trips = mutableListOf<TripRecord>()

        jr.beginArray()
        while (jr.hasNext()) {
            if (jr.peek() != JsonToken.BEGIN_OBJECT) {
                jr.skipValue()
                continue
            }
            parseSemanticSegment(jr, visits, trips)
        }
        jr.endArray()
        return ParsedTimeline(visits, trips, formatLabel)
    }

    private fun parseSemanticSegment(
        jr: JsonReader,
        visits: MutableList<VisitRecord>,
        trips: MutableList<TripRecord>
    ) {
        var startStr: String? = null
        var endStr: String? = null
        var pendingVisit: PendingVisit? = null
        var pendingActivity: PendingActivity? = null

        jr.beginObject()
        while (jr.hasNext()) {
            when (jr.nextName()) {
                "startTime" -> startStr = nextStringOrNull(jr)
                "endTime" -> endStr = nextStringOrNull(jr)
                "visit" -> pendingVisit = readVisitObject(jr)
                "activity" -> pendingActivity = readActivityObject(jr)
                else -> jr.skipValue() // Skip timelinePath, timelineMemory, etc.
            }
        }
        jr.endObject()

        val start = parseTimestamp(startStr) ?: return
        val end = parseTimestamp(endStr) ?: start

        pendingVisit?.let { v ->
            visits.add(
                VisitRecord(
                    startTime = start,
                    endTime = end,
                    placeId = v.placeId,
                    semanticType = v.semanticType,
                    placeName = null,
                    location = v.location,
                    probability = v.probability
                )
            )
        }

        pendingActivity?.let { a ->
            val category = TransportCategory.fromRawType(a.rawType)
            val distanceMeters = sanitizeDistanceMeters(
                rawMeters = a.distanceMeters,
                start = start,
                end = end,
                category = category,
                startLoc = a.startLoc,
                endLoc = a.endLoc
            )
            trips.add(
                TripRecord(
                    startTime = start,
                    endTime = end,
                    category = category,
                    rawType = a.rawType,
                    distanceMeters = distanceMeters,
                    startLocation = a.startLoc,
                    endLocation = a.endLoc
                )
            )
        }
    }

    private class PendingVisit(
        val placeId: String?,
        val semanticType: String?,
        val location: LatLngPoint?,
        val probability: Double
    )

    private class PendingActivity(
        val rawType: String,
        val distanceMeters: Double?,
        val startLoc: LatLngPoint?,
        val endLoc: LatLngPoint?
    )

    private fun readVisitObject(jr: JsonReader): PendingVisit? {
        if (jr.peek() != JsonToken.BEGIN_OBJECT) {
            jr.skipValue()
            return null
        }
        var probability = 1.0
        var placeId: String? = null
        var semanticType: String? = null
        var location: LatLngPoint? = null

        jr.beginObject()
        while (jr.hasNext()) {
            when (jr.nextName()) {
                "probability" -> probability = nextDoubleOrDefault(jr, 1.0)
                "topCandidate" -> {
                    if (jr.peek() == JsonToken.BEGIN_OBJECT) {
                        jr.beginObject()
                        while (jr.hasNext()) {
                            when (jr.nextName()) {
                                "placeId" -> placeId = nextStringOrNull(jr)?.takeIf { it.isNotBlank() }
                                "semanticType" -> semanticType = nextStringOrNull(jr)?.takeIf { it.isNotBlank() }
                                "placeLocation" -> location = readLatLngObjectOrString(jr)
                                else -> jr.skipValue()
                            }
                        }
                        jr.endObject()
                    } else {
                        jr.skipValue()
                    }
                }
                else -> jr.skipValue()
            }
        }
        jr.endObject()
        return PendingVisit(placeId, semanticType, location, probability)
    }

    private fun readActivityObject(jr: JsonReader): PendingActivity? {
        if (jr.peek() != JsonToken.BEGIN_OBJECT) {
            jr.skipValue()
            return null
        }
        var rawType = "UNKNOWN"
        var distanceMeters: Double? = null
        var startLoc: LatLngPoint? = null
        var endLoc: LatLngPoint? = null

        jr.beginObject()
        while (jr.hasNext()) {
            when (jr.nextName()) {
                "distanceMeters" -> distanceMeters = nextDoubleOrNull(jr)
                "start" -> startLoc = readLatLngObjectOrString(jr)
                "end" -> endLoc = readLatLngObjectOrString(jr)
                "topCandidate" -> {
                    if (jr.peek() == JsonToken.BEGIN_OBJECT) {
                        jr.beginObject()
                        while (jr.hasNext()) {
                            when (jr.nextName()) {
                                "type" -> rawType = nextStringOrNull(jr)?.takeIf { it.isNotBlank() } ?: "UNKNOWN"
                                else -> jr.skipValue()
                            }
                        }
                        jr.endObject()
                    } else {
                        jr.skipValue()
                    }
                }
                else -> jr.skipValue()
            }
        }
        jr.endObject()
        return PendingActivity(rawType, distanceMeters, startLoc, endLoc)
    }

    private fun readLatLngObjectOrString(jr: JsonReader): LatLngPoint? {
        return when (jr.peek()) {
            JsonToken.STRING -> parseLatLng(jr.nextString())
            JsonToken.BEGIN_OBJECT -> {
                var latLngStr: String? = null
                jr.beginObject()
                while (jr.hasNext()) {
                    when (jr.nextName()) {
                        "latLng" -> latLngStr = nextStringOrNull(jr)
                        else -> jr.skipValue()
                    }
                }
                jr.endObject()
                parseLatLng(latLngStr)
            }
            else -> {
                jr.skipValue()
                null
            }
        }
    }

    private fun parseLegacyTakeout(jr: JsonReader): ParsedTimeline {
        val visits = mutableListOf<VisitRecord>()
        val trips = mutableListOf<TripRecord>()

        jr.beginArray()
        while (jr.hasNext()) {
            if (jr.peek() != JsonToken.BEGIN_OBJECT) {
                jr.skipValue()
                continue
            }
            jr.beginObject()
            while (jr.hasNext()) {
                when (jr.nextName()) {
                    "placeVisit" -> readLegacyPlaceVisit(jr)?.let(visits::add)
                    "activitySegment" -> readLegacyActivitySegment(jr)?.let(trips::add)
                    else -> jr.skipValue()
                }
            }
            jr.endObject()
        }
        jr.endArray()
        return ParsedTimeline(visits, trips, "Takeout (timelineObjects)")
    }

    private fun readLegacyPlaceVisit(jr: JsonReader): VisitRecord? {
        if (jr.peek() != JsonToken.BEGIN_OBJECT) {
            jr.skipValue()
            return null
        }
        var start: OffsetDateTime? = null
        var end: OffsetDateTime? = null
        var placeId: String? = null
        var placeName: String? = null
        var address: String? = null
        var semanticType: String? = null
        var location: LatLngPoint? = null
        var confidence = 100.0

        jr.beginObject()
        while (jr.hasNext()) {
            when (jr.nextName()) {
                "visitConfidence" -> confidence = nextDoubleOrDefault(jr, 100.0)
                "duration" -> {
                    val pair = readLegacyDuration(jr)
                    start = pair.first
                    end = pair.second
                }
                "location" -> {
                    if (jr.peek() == JsonToken.BEGIN_OBJECT) {
                        var latE7: Long? = null
                        var lngE7: Long? = null
                        jr.beginObject()
                        while (jr.hasNext()) {
                            when (jr.nextName()) {
                                "latitudeE7" -> latE7 = nextLongOrNull(jr)
                                "longitudeE7" -> lngE7 = nextLongOrNull(jr)
                                "placeId" -> placeId = nextStringOrNull(jr)?.takeIf { it.isNotBlank() }
                                "name" -> placeName = nextStringOrNull(jr)?.takeIf { it.isNotBlank() }
                                "address" -> address = nextStringOrNull(jr)?.takeIf { it.isNotBlank() }
                                "semanticType" -> semanticType = nextStringOrNull(jr)?.takeIf { it.isNotBlank() }
                                else -> jr.skipValue()
                            }
                        }
                        jr.endObject()
                        if (latE7 != null && lngE7 != null) {
                            location = LatLngPoint(latE7 / 1e7, lngE7 / 1e7)
                        }
                    } else {
                        jr.skipValue()
                    }
                }
                else -> jr.skipValue()
            }
        }
        jr.endObject()

        val validStart = start ?: return null
        return VisitRecord(
            startTime = validStart,
            endTime = end ?: validStart,
            placeId = placeId,
            semanticType = semanticType,
            placeName = placeName ?: address,
            location = location,
            probability = confidence / 100.0
        )
    }

    private fun readLegacyActivitySegment(jr: JsonReader): TripRecord? {
        if (jr.peek() != JsonToken.BEGIN_OBJECT) {
            jr.skipValue()
            return null
        }
        var start: OffsetDateTime? = null
        var end: OffsetDateTime? = null
        var rawType = "UNKNOWN"
        var distance: Double? = null
        var startLoc: LatLngPoint? = null
        var endLoc: LatLngPoint? = null

        jr.beginObject()
        while (jr.hasNext()) {
            when (jr.nextName()) {
                "activityType" -> rawType = nextStringOrNull(jr)?.takeIf { it.isNotBlank() } ?: "UNKNOWN"
                "distance" -> distance = nextDoubleOrNull(jr)
                "startLocation" -> startLoc = readLegacyPoint(jr)
                "endLocation" -> endLoc = readLegacyPoint(jr)
                "duration" -> {
                    val pair = readLegacyDuration(jr)
                    start = pair.first
                    end = pair.second
                }
                else -> jr.skipValue()
            }
        }
        jr.endObject()

        val validStart = start ?: return null
        val validEnd = end ?: validStart
        val category = TransportCategory.fromRawType(rawType)
        val distanceMeters = sanitizeDistanceMeters(
            rawMeters = distance,
            start = validStart,
            end = validEnd,
            category = category,
            startLoc = startLoc,
            endLoc = endLoc
        )
        return TripRecord(
            startTime = validStart,
            endTime = validEnd,
            category = category,
            rawType = rawType,
            distanceMeters = distanceMeters,
            startLocation = startLoc,
            endLocation = endLoc
        )
    }

    private fun readLegacyPoint(jr: JsonReader): LatLngPoint? {
        if (jr.peek() != JsonToken.BEGIN_OBJECT) {
            jr.skipValue()
            return null
        }
        var latE7: Long? = null
        var lngE7: Long? = null
        jr.beginObject()
        while (jr.hasNext()) {
            when (jr.nextName()) {
                "latitudeE7" -> latE7 = nextLongOrNull(jr)
                "longitudeE7" -> lngE7 = nextLongOrNull(jr)
                else -> jr.skipValue()
            }
        }
        jr.endObject()
        return if (latE7 != null && lngE7 != null) LatLngPoint(latE7 / 1e7, lngE7 / 1e7) else null
    }

    private fun readLegacyDuration(jr: JsonReader): Pair<OffsetDateTime?, OffsetDateTime?> {
        if (jr.peek() != JsonToken.BEGIN_OBJECT) {
            jr.skipValue()
            return null to null
        }
        var startIso: String? = null
        var endIso: String? = null
        var startMs: Long? = null
        var endMs: Long? = null
        jr.beginObject()
        while (jr.hasNext()) {
            when (jr.nextName()) {
                "startTimestamp" -> startIso = nextStringOrNull(jr)
                "endTimestamp" -> endIso = nextStringOrNull(jr)
                "startTimestampMs" -> startMs = nextStringOrNull(jr)?.toLongOrNull()
                "endTimestampMs" -> endMs = nextStringOrNull(jr)?.toLongOrNull()
                else -> jr.skipValue()
            }
        }
        jr.endObject()
        val s = parseTimestamp(startIso) ?: startMs?.let { Instant.ofEpochMilli(it).atOffset(ZoneOffset.UTC) }
        val e = parseTimestamp(endIso) ?: endMs?.let { Instant.ofEpochMilli(it).atOffset(ZoneOffset.UTC) }
        return s to e
    }

    private fun nextStringOrNull(jr: JsonReader): String? {
        return when (jr.peek()) {
            JsonToken.STRING -> jr.nextString()
            JsonToken.NUMBER -> jr.nextString()
            else -> {
                jr.skipValue()
                null
            }
        }
    }

    private fun nextDoubleOrNull(jr: JsonReader): Double? {
        return when (jr.peek()) {
            JsonToken.NUMBER -> jr.nextDouble()
            JsonToken.STRING -> jr.nextString().toDoubleOrNull()
            else -> {
                jr.skipValue()
                null
            }
        }
    }

    private fun nextDoubleOrDefault(jr: JsonReader, default: Double): Double =
        nextDoubleOrNull(jr)?.takeIf { !it.isNaN() } ?: default

    private fun nextLongOrNull(jr: JsonReader): Long? {
        return when (jr.peek()) {
            JsonToken.NUMBER -> jr.nextLong()
            JsonToken.STRING -> jr.nextString().toLongOrNull()
            else -> {
                jr.skipValue()
                null
            }
        }
    }

    internal fun parseTimestamp(raw: String?): OffsetDateTime? {
        if (raw.isNullOrBlank()) return null
        return try {
            OffsetDateTime.parse(raw)
        } catch (_: Exception) {
            try {
                Instant.parse(raw).atOffset(ZoneOffset.UTC)
            } catch (_: Exception) {
                null
            }
        }
    }

    internal fun parseLatLng(raw: String?): LatLngPoint? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw
            .removePrefix("geo:")
            .replace("°", "")
            .trim()
        val parts = cleaned.split(",")
        if (parts.size != 2) return null
        val lat = parts[0].trim().toDoubleOrNull() ?: return null
        val lng = parts[1].trim().toDoubleOrNull() ?: return null
        return LatLngPoint(lat, lng)
    }

    private const val MAX_SINGLE_TRIP_METERS = 20_000_000.0

    /**
     * Sanitizes corrupted Google Timeline distance entries (e.g. old GPS/null-island
     * jumps reporting 5,000+ km for a 6-minute drive). Falls back to start->end
     * Haversine distance when plausible, otherwise 0.0.
     */
    internal fun sanitizeDistanceMeters(
        rawMeters: Double?,
        start: OffsetDateTime,
        end: OffsetDateTime,
        category: TransportCategory,
        startLoc: LatLngPoint?,
        endLoc: LatLngPoint?
    ): Double {
        val haversine = if (startLoc != null && endLoc != null) haversineMeters(startLoc, endLoc) else null
        val candidate = when {
            rawMeters != null && rawMeters >= 0.0 -> rawMeters
            haversine != null -> haversine
            else -> 0.0
        }

        val durHours = (java.time.Duration.between(start, end).seconds / 3600.0).coerceAtLeast(0.001)
        val maxSpeedKmh = maxReasonableSpeedKmh(category)

        fun isPlausible(meters: Double): Boolean {
            if (meters > MAX_SINGLE_TRIP_METERS) return false
            val speedKmh = (meters / 1000.0) / durHours
            return speedKmh <= maxSpeedKmh
        }

        return when {
            isPlausible(candidate) -> candidate
            haversine != null && isPlausible(haversine) -> haversine
            else -> 0.0
        }
    }

    private fun maxReasonableSpeedKmh(category: TransportCategory): Double = when (category) {
        TransportCategory.WALKING -> 20.0
        TransportCategory.RUNNING -> 35.0
        TransportCategory.CYCLING -> 70.0
        TransportCategory.WATER -> 120.0
        TransportCategory.DRIVING -> 220.0
        TransportCategory.TRANSIT -> 380.0
        TransportCategory.FLYING -> 1_150.0
        TransportCategory.OTHER -> 250.0
    }

    internal fun haversineMeters(a: LatLngPoint, b: LatLngPoint): Double {
        val earthRadius = 6_371_000.0
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val lat1 = Math.toRadians(a.lat)
        val lat2 = Math.toRadians(b.lat)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1) * cos(lat2) * sin(dLng / 2) * sin(dLng / 2)
        return 2 * earthRadius * atan2(sqrt(h), sqrt(1 - h))
    }
}
