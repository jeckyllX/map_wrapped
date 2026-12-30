package com.mapwrapped.data

import org.json.JSONArray
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt

data class CountryInfo(
    val isoCode: String,
    val name: String,
    val continent: String
) {
    val flagEmoji: String
        get() {
            val code = isoCode.uppercase()
            if (code.length != 2 || code.any { it !in 'A'..'Z' }) return "🌐"
            val first = Character.codePointAt(code, 0) - 0x41 + 0x1F1E6
            val second = Character.codePointAt(code, 1) - 0x41 + 0x1F1E6
            return String(Character.toChars(first)) + String(Character.toChars(second))
        }
}

interface CountryResolver {
    fun resolve(point: LatLngPoint): CountryInfo?
}

object NoOpCountryResolver : CountryResolver {
    override fun resolve(point: LatLngPoint): CountryInfo? = null
}

/**
 * Pure JVM, 100% offline point-in-polygon resolver backed by the bundled
 * Natural Earth 50m countries asset (`app/src/main/assets/countries.json`).
 *
 * Lookup order:
 * 1. Exact point-in-polygon (bbox-prefiltered, hole-aware ray casting).
 * 2. Coastal snap: if a point falls just outside a simplified shoreline (e.g.
 *    harbor/river cities like Manhattan or Montevideo), snap to the nearest
 *    country border within [COASTAL_SNAP_KM].
 *
 * Results are cached on a packed `Long` ~0.05° grid (~5 km).
 */
class GeoJsonCountryResolver private constructor(
    private val polygons: List<CountryPolygon>
) : CountryResolver {

    private val cache = ConcurrentHashMap<Long, CountryInfo>()
    private val misses = ConcurrentHashMap.newKeySet<Long>()

    override fun resolve(point: LatLngPoint): CountryInfo? {
        val key = gridCacheKey(point)
        cache[key]?.let { return it }
        if (misses.contains(key)) return null

        val lat = point.lat
        val lng = point.lng

        // Pass 1: exact containment
        for (poly in polygons) {
            if (!poly.containsBBox(lat, lng, pad = 0.0)) continue
            if (poly.contains(lat, lng)) {
                cache[key] = poly.country
                return poly.country
            }
        }

        // Pass 2: coastal snap for points just outside simplified shorelines
        var bestCountry: CountryInfo? = null
        var bestDistanceKm = COASTAL_SNAP_KM
        for (poly in polygons) {
            if (!poly.containsBBox(lat, lng, pad = COASTAL_PAD_DEG)) continue
            val d = poly.distanceToOuterKm(lat, lng)
            if (d < bestDistanceKm) {
                bestDistanceKm = d
                bestCountry = poly.country
            }
        }

        if (bestCountry != null) {
            cache[key] = bestCountry
        } else {
            misses.add(key)
        }
        return bestCountry
    }

    private fun gridCacheKey(point: LatLngPoint): Long {
        val latCell = (point.lat * 20.0).roundToInt().toLong()
        val lngCell = (point.lng * 20.0).roundToInt().toLong()
        return (latCell shl 32) or (lngCell and 0xFFFF_FFFFL)
    }

    private class CountryPolygon(
        val country: CountryInfo,
        val minLat: Double,
        val maxLat: Double,
        val minLng: Double,
        val maxLng: Double,
        val outerRing: DoubleArray, // interleaved [lng0, lat0, lng1, lat1, ...]
        val holes: List<DoubleArray>
    ) {
        fun containsBBox(lat: Double, lng: Double, pad: Double): Boolean =
            lat >= (minLat - pad) && lat <= (maxLat + pad) &&
                lng >= (minLng - pad) && lng <= (maxLng + pad)

        fun contains(lat: Double, lng: Double): Boolean {
            if (!pointInRing(lat, lng, outerRing)) return false
            for (hole in holes) {
                if (pointInRing(lat, lng, hole)) return false
            }
            return true
        }

        fun distanceToOuterKm(lat: Double, lng: Double): Double {
            val scaleX = cos(Math.toRadians(lat)) * 111.32
            val scaleY = 111.32
            val px = lng * scaleX
            val py = lat * scaleY
            val count = outerRing.size / 2
            var minD = Double.POSITIVE_INFINITY
            var j = count - 1
            for (i in 0 until count) {
                val ax = outerRing[j * 2] * scaleX
                val ay = outerRing[j * 2 + 1] * scaleY
                val bx = outerRing[i * 2] * scaleX
                val by = outerRing[i * 2 + 1] * scaleY
                val dx = bx - ax
                val dy = by - ay
                val lenSq = dx * dx + dy * dy
                val d = if (lenSq == 0.0) {
                    hypot(px - ax, py - ay)
                } else {
                    val t = (((px - ax) * dx + (py - ay) * dy) / lenSq).coerceIn(0.0, 1.0)
                    hypot(px - (ax + t * dx), py - (ay + t * dy))
                }
                if (d < minD) minD = d
                j = i
            }
            return minD
        }

        private fun pointInRing(lat: Double, lng: Double, ring: DoubleArray): Boolean {
            val count = ring.size / 2
            var inside = false
            var j = count - 1
            for (i in 0 until count) {
                val xi = ring[i * 2]
                val yi = ring[i * 2 + 1]
                val xj = ring[j * 2]
                val yj = ring[j * 2 + 1]

                val intersects = ((yi > lat) != (yj > lat)) &&
                    (lng < (xj - xi) * (lat - yi) / (yj - yi) + xi)
                if (intersects) inside = !inside
                j = i
            }
            return inside
        }
    }

    companion object {
        private const val COASTAL_SNAP_KM = 6.0
        private const val COASTAL_PAD_DEG = 0.08

        fun fromJson(jsonText: String): GeoJsonCountryResolver {
            val array = JSONArray(jsonText)
            val polygons = ArrayList<CountryPolygon>(array.length() * 2)

            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val iso = obj.optString("c")
                val name = obj.optString("n")
                val continent = obj.optString("ct").ifBlank { "Other" }
                if (iso.isBlank() || name.isBlank()) continue

                val country = CountryInfo(isoCode = iso, name = name, continent = continent)
                val type = obj.optString("t")
                val geom = obj.optJSONArray("g") ?: continue

                if (type == "P") {
                    parsePolygon(country, geom)?.let(polygons::add)
                } else if (type == "M") {
                    for (p in 0 until geom.length()) {
                        val polyRings = geom.optJSONArray(p) ?: continue
                        parsePolygon(country, polyRings)?.let(polygons::add)
                    }
                }
            }

            return GeoJsonCountryResolver(polygons)
        }

        private fun parsePolygon(country: CountryInfo, ringsArray: JSONArray): CountryPolygon? {
            if (ringsArray.length() == 0) return null
            val outerJson = ringsArray.optJSONArray(0) ?: return null
            val outer = toDoubleArray(outerJson) ?: return null

            var minLat = Double.POSITIVE_INFINITY
            var maxLat = Double.NEGATIVE_INFINITY
            var minLng = Double.POSITIVE_INFINITY
            var maxLng = Double.NEGATIVE_INFINITY
            for (k in 0 until outer.size step 2) {
                val lng = outer[k]
                val lat = outer[k + 1]
                if (lat < minLat) minLat = lat
                if (lat > maxLat) maxLat = lat
                if (lng < minLng) minLng = lng
                if (lng > maxLng) maxLng = lng
            }

            val holes = if (ringsArray.length() > 1) {
                (1 until ringsArray.length()).mapNotNull { h ->
                    ringsArray.optJSONArray(h)?.let(::toDoubleArray)
                }
            } else {
                emptyList()
            }

            return CountryPolygon(country, minLat, maxLat, minLng, maxLng, outer, holes)
        }

        private fun toDoubleArray(ring: JSONArray): DoubleArray? {
            val n = ring.length()
            if (n < 3) return null
            val result = DoubleArray(n * 2)
            for (i in 0 until n) {
                val pt = ring.optJSONArray(i) ?: return null
                result[i * 2] = pt.optDouble(0)
                result[i * 2 + 1] = pt.optDouble(1)
            }
            return result
        }
    }
}
