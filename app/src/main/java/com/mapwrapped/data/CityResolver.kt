package com.mapwrapped.data

import org.json.JSONArray
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.roundToInt

data class CityInfo(
    val name: String,
    val countryIso: String,
    val lat: Double,
    val lng: Double,
    val population: Int,
    val scaleRank: Int
) {
    val flagEmoji: String
        get() {
            val code = countryIso.uppercase()
            if (code.length != 2 || code.any { it !in 'A'..'Z' }) return ""
            val first = Character.codePointAt(code, 0) - 0x41 + 0x1F1E6
            val second = Character.codePointAt(code, 1) - 0x41 + 0x1F1E6
            return String(Character.toChars(first)) + String(Character.toChars(second))
        }
}

interface CityResolver {
    fun resolve(point: LatLngPoint): CityInfo?
}

object NoOpCityResolver : CityResolver {
    override fun resolve(point: LatLngPoint): CityInfo? = null
}

/**
 * 100% offline city resolver backed by Natural Earth 10m Populated Places
 * (`app/src/main/assets/cities.json`, ~7,300 cities).
 *
 * Uses a 1° spatial grid index and weights nearby candidates by population,
 * scale rank, and distance (within 35 km) so outer metro suburbs cleanly
 * resolve to the main recognizable city.
 */
class GeoJsonCityResolver private constructor(
    private val grid: Map<Long, List<CityInfo>>
) : CityResolver {

    private val cache = ConcurrentHashMap<Long, CityInfo>()
    private val misses = ConcurrentHashMap.newKeySet<Long>()

    override fun resolve(point: LatLngPoint): CityInfo? {
        val cacheKey = packCell((point.lat * 20.0).roundToInt(), (point.lng * 20.0).roundToInt())
        cache[cacheKey]?.let { return it }
        if (misses.contains(cacheKey)) return null

        val baseLat = floor(point.lat).toInt()
        val baseLng = floor(point.lng).toInt()

        var best: CityInfo? = null
        var bestScore = Double.NEGATIVE_INFINITY

        for (dLat in -1..1) {
            for (dLng in -1..1) {
                val bucket = grid[packCell(baseLat + dLat, baseLng + dLng)] ?: continue
                for (city in bucket) {
                    val distKm = TimelineParser.haversineMeters(
                        point,
                        LatLngPoint(city.lat, city.lng)
                    ) / 1000.0
                    if (distKm > MAX_MATCH_KM) continue

                    val popBonus = log10(max(city.population, 1_000).toDouble()) * 8.0
                    val score = popBonus - distKm * 1.15 - city.scaleRank * 1.5
                    if (score > bestScore) {
                        bestScore = score
                        best = city
                    }
                }
            }
        }

        if (best != null) {
            cache[cacheKey] = best
        } else {
            misses.add(cacheKey)
        }
        return best
    }

    companion object {
        private const val MAX_MATCH_KM = 35.0

        private fun packCell(lat: Int, lng: Int): Long =
            (lat.toLong() shl 32) or (lng.toLong() and 0xFFFF_FFFFL)

        fun fromJson(jsonText: String): GeoJsonCityResolver {
            val array = JSONArray(jsonText)
            val buckets = HashMap<Long, MutableList<CityInfo>>(2048)

            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val name = obj.optString("n")
                if (name.isBlank()) continue
                val city = CityInfo(
                    name = name,
                    countryIso = obj.optString("c"),
                    lat = obj.optDouble("la"),
                    lng = obj.optDouble("ln"),
                    population = obj.optInt("p", 0),
                    scaleRank = obj.optInt("r", 10)
                )
                val key = packCell(floor(city.lat).toInt(), floor(city.lng).toInt())
                buckets.getOrPut(key) { ArrayList(4) }.add(city)
            }

            return GeoJsonCityResolver(buckets)
        }
    }
}
