package com.mapwrapped.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object TimelineParser {

    fun parse(jsonText: String): ParsedTimeline {
        val trimmed = jsonText.trim()
        if (trimmed.isEmpty()) {
            return ParsedTimeline(emptyList(), emptyList(), "Empty")
        }

        return if (trimmed.startsWith("[")) {
            val array = JSONArray(trimmed)
            parseSemanticSegments(array, "On-device Array")
        } else {
            val root = JSONObject(trimmed)
            when {
                root.has("semanticSegments") -> {
                    parseSemanticSegments(
                        root.getJSONArray("semanticSegments"),
                        "Timeline.json (semanticSegments)"
                    )
                }
                root.has("timelineObjects") -> {
                    parseLegacyTakeout(root.getJSONArray("timelineObjects"))
                }
                else -> {
                    throw IllegalArgumentException(
                        "Unrecognized JSON format. Expected Google Maps Timeline.json (semanticSegments) or legacy Takeout JSON (timelineObjects)."
                    )
                }
            }
        }
    }

    private fun parseSemanticSegments(segments: JSONArray, formatLabel: String): ParsedTimeline {
        val visits = mutableListOf<VisitRecord>()
        val trips = mutableListOf<TripRecord>()

        for (i in 0 until segments.length()) {
            val segment = segments.optJSONObject(i) ?: continue
            val start = parseTimestamp(segment.optString("startTime")) ?: continue
            val end = parseTimestamp(segment.optString("endTime")) ?: start

            val visitObj = segment.optJSONObject("visit")
            if (visitObj != null) {
                val candidate = visitObj.optJSONObject("topCandidate")
                val placeId = candidate?.optString("placeId")?.takeIf { it.isNotBlank() }
                val semanticType = candidate?.optString("semanticType")?.takeIf { it.isNotBlank() }
                val locationStr = candidate?.optJSONObject("placeLocation")?.optString("latLng")
                    ?: candidate?.optString("placeLocation")
                val location = parseLatLng(locationStr)
                val probability = visitObj.optDouble("probability", 1.0).takeIf { !it.isNaN() } ?: 1.0

                visits.add(
                    VisitRecord(
                        startTime = start,
                        endTime = end,
                        placeId = placeId,
                        semanticType = semanticType,
                        placeName = null,
                        location = location,
                        probability = probability
                    )
                )
            }

            val activityObj = segment.optJSONObject("activity")
            if (activityObj != null) {
                val candidate = activityObj.optJSONObject("topCandidate")
                val rawType = candidate?.optString("type")?.takeIf { it.isNotBlank() } ?: "UNKNOWN"
                val startLoc = parseLatLng(
                    activityObj.optJSONObject("start")?.optString("latLng")
                        ?: activityObj.optString("start")
                )
                val endLoc = parseLatLng(
                    activityObj.optJSONObject("end")?.optString("latLng")
                        ?: activityObj.optString("end")
                )
                val parsedDistance = activityObj.optDouble("distanceMeters", Double.NaN)
                val distanceMeters = when {
                    !parsedDistance.isNaN() && parsedDistance >= 0.0 -> parsedDistance
                    startLoc != null && endLoc != null -> haversineMeters(startLoc, endLoc)
                    else -> 0.0
                }

                trips.add(
                    TripRecord(
                        startTime = start,
                        endTime = end,
                        category = TransportCategory.fromRawType(rawType),
                        rawType = rawType,
                        distanceMeters = distanceMeters,
                        startLocation = startLoc,
                        endLocation = endLoc
                    )
                )
            }
        }

        return ParsedTimeline(visits, trips, formatLabel)
    }

    private fun parseLegacyTakeout(objects: JSONArray): ParsedTimeline {
        val visits = mutableListOf<VisitRecord>()
        val trips = mutableListOf<TripRecord>()

        for (i in 0 until objects.length()) {
            val obj = objects.optJSONObject(i) ?: continue

            val placeVisit = obj.optJSONObject("placeVisit")
            if (placeVisit != null) {
                val duration = placeVisit.optJSONObject("duration")
                val start = parseLegacyDurationTimestamp(duration, "startTimestamp", "startTimestampMs") ?: continue
                val end = parseLegacyDurationTimestamp(duration, "endTimestamp", "endTimestampMs") ?: start
                val locationObj = placeVisit.optJSONObject("location")
                val latE7 = locationObj?.optLong("latitudeE7", Long.MIN_VALUE) ?: Long.MIN_VALUE
                val lngE7 = locationObj?.optLong("longitudeE7", Long.MIN_VALUE) ?: Long.MIN_VALUE
                val location = if (latE7 != Long.MIN_VALUE && lngE7 != Long.MIN_VALUE) {
                    LatLngPoint(latE7 / 1e7, lngE7 / 1e7)
                } else {
                    null
                }
                val placeId = locationObj?.optString("placeId")?.takeIf { it.isNotBlank() }
                val placeName = locationObj?.optString("name")?.takeIf { it.isNotBlank() }
                    ?: locationObj?.optString("address")?.takeIf { it.isNotBlank() }
                val semanticType = locationObj?.optString("semanticType")?.takeIf { it.isNotBlank() }

                visits.add(
                    VisitRecord(
                        startTime = start,
                        endTime = end,
                        placeId = placeId,
                        semanticType = semanticType,
                        placeName = placeName,
                        location = location,
                        probability = placeVisit.optDouble("visitConfidence", 100.0) / 100.0
                    )
                )
            }

            val activitySeg = obj.optJSONObject("activitySegment")
            if (activitySeg != null) {
                val duration = activitySeg.optJSONObject("duration")
                val start = parseLegacyDurationTimestamp(duration, "startTimestamp", "startTimestampMs") ?: continue
                val end = parseLegacyDurationTimestamp(duration, "endTimestamp", "endTimestampMs") ?: start
                val rawType = activitySeg.optString("activityType").takeIf { it.isNotBlank() } ?: "UNKNOWN"

                val startObj = activitySeg.optJSONObject("startLocation")
                val endObj = activitySeg.optJSONObject("endLocation")
                val startLoc = parseLegacyPoint(startObj)
                val endLoc = parseLegacyPoint(endObj)
                val distance = activitySeg.optDouble("distance", Double.NaN)
                val distanceMeters = when {
                    !distance.isNaN() && distance >= 0.0 -> distance
                    startLoc != null && endLoc != null -> haversineMeters(startLoc, endLoc)
                    else -> 0.0
                }

                trips.add(
                    TripRecord(
                        startTime = start,
                        endTime = end,
                        category = TransportCategory.fromRawType(rawType),
                        rawType = rawType,
                        distanceMeters = distanceMeters,
                        startLocation = startLoc,
                        endLocation = endLoc
                    )
                )
            }
        }

        return ParsedTimeline(visits, trips, "Takeout (timelineObjects)")
    }

    private fun parseLegacyPoint(obj: JSONObject?): LatLngPoint? {
        if (obj == null) return null
        val latE7 = obj.optLong("latitudeE7", Long.MIN_VALUE)
        val lngE7 = obj.optLong("longitudeE7", Long.MIN_VALUE)
        if (latE7 == Long.MIN_VALUE || lngE7 == Long.MIN_VALUE) return null
        return LatLngPoint(latE7 / 1e7, lngE7 / 1e7)
    }

    private fun parseLegacyDurationTimestamp(
        duration: JSONObject?,
        isoKey: String,
        msKey: String
    ): OffsetDateTime? {
        if (duration == null) return null
        val iso = duration.optString(isoKey)
        if (iso.isNotBlank()) {
            parseTimestamp(iso)?.let { return it }
        }
        val msStr = duration.optString(msKey)
        val ms = msStr.toLongOrNull() ?: return null
        return Instant.ofEpochMilli(ms).atOffset(ZoneOffset.UTC)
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
