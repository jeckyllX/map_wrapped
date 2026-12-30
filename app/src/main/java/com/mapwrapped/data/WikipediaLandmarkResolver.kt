package com.mapwrapped.data

import com.google.gson.JsonParser
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class LandmarkHit(
    val title: String,
    val description: String,
    val importanceScore: Int,
    val location: LatLngPoint
)

/**
 * Discovers real, notable landmarks near a coordinate using Wikipedia's free
 * Geosearch API (`generator=geosearch&prop=description|info|coordinates`).
 *
 * Why Wikipedia instead of raw street reverse-geocoding?
 * - Suburbs, apartments, defibrillators, and crosswalks have no notable Wikipedia article.
 * - Iconic sights (museums, monuments, opera houses, historic plazas, beaches, parks)
 *   have rich descriptions and long articles, so article length serves as a strong,
 *   zero-API-key coolness/notability signal.
 */
object WikipediaLandmarkResolver {

    private const val USER_AGENT = "MapWrapped/1.1 (https://github.com/jeckyllX/map_wrapped)"
    private const val MIN_ARTICLE_LENGTH = 4_000
    private const val SEARCH_RADIUS_METERS = 450

    private val SKIP_DESC_KEYWORDS = listOf(
        "metro station", "railway station", "train station", "subway station",
        "bus station", "tram stop", "station in ", "airport", "aerodrome",
        "school", "university", "college", "hospital", "clinic", "cemetery",
        "municipality", "district of ", "suburb", "neighborhood", "neighbourhood",
        "commune in ", "town in ", "city in ", "village in ", "province",
        "street in ", "avenue in ", "road in ", "highway", "boulevard",
        "shopping mall", "shopping center", "residential", "apartment",
        "hotel", "hostel", "governing body", "headquarters", "ministry",
        "embassy", "consulate", "office building", "skyscraper", "company"
    )

    private val SKIP_TITLE_KEYWORDS = listOf(
        "station", "airport", "metro", "street", "avenue", "boulevard",
        "diocese", "electoral", "district"
    )

    private val cache = mutableMapOf<String, LandmarkHit?>()

    fun findBestLandmark(point: LatLngPoint): LandmarkHit? {
        val key = point.gridKey(3)
        synchronized(cache) {
            if (cache.containsKey(key)) return cache[key]
        }

        val urlStr = String.format(
            Locale.US,
            "https://en.wikipedia.org/w/api.php?action=query&format=json" +
                "&generator=geosearch&ggscoord=%.5f|%.5f&ggsradius=%d&ggslimit=6" +
                "&prop=description|info|coordinates",
            point.lat,
            point.lng,
            SEARCH_RADIUS_METERS
        )

        val best = try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }

            try {
                if (conn.responseCode !in 200..299) return null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val root = JsonParser.parseString(body).asJsonObject
                val pages = root.getAsJsonObject("query")?.getAsJsonObject("pages") ?: return null

                var winner: LandmarkHit? = null
                for ((_, value) in pages.entrySet()) {
                    val page = value.asJsonObject
                    val title = page.get("title")?.takeIf { it.isJsonPrimitive }?.asString ?: continue
                    val desc = page.get("description")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                    val length = page.get("length")?.takeIf { it.isJsonPrimitive }?.asInt ?: 0

                    if (length < MIN_ARTICLE_LENGTH) continue
                    val descLower = desc.lowercase(Locale.ROOT)
                    val titleLower = title.lowercase(Locale.ROOT)
                    if (SKIP_DESC_KEYWORDS.any { it in descLower }) continue
                    if (SKIP_TITLE_KEYWORDS.any { it in titleLower }) continue

                    val coordsArr = page.getAsJsonArray("coordinates")
                    val hitLoc = if (coordsArr != null && coordsArr.size() > 0) {
                        val cObj = coordsArr[0].asJsonObject
                        val lat = cObj.get("lat")?.asDouble
                        val lng = cObj.get("lon")?.asDouble
                        if (lat != null && lng != null) LatLngPoint(lat, lng) else point
                    } else {
                        point
                    }

                    if (winner == null || length > winner.importanceScore) {
                        winner = LandmarkHit(
                            title = title,
                            description = desc.ifBlank { "Notable landmark" },
                            importanceScore = length,
                            location = hitLoc
                        )
                    }
                }
                winner
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            null
        }

        synchronized(cache) {
            cache[key] = best
        }
        return best
    }
}
