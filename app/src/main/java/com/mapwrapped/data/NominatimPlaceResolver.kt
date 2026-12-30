package com.mapwrapped.data

import com.google.gson.JsonParser
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class ResolvedPlaceName(
    val title: String,
    val subtitle: String
)

/**
 * Opt-in reverse geocoder using OpenStreetMap Nominatim.
 *
 * Only invoked when the user explicitly taps "Reveal place names" on the
 * Cool Places slide, strictly querying a small number of unique coordinates
 * with a compliant User-Agent and 1 req/s rate limit.
 */
object NominatimPlaceResolver {

    private const val USER_AGENT = "MapWrapped/1.0 (https://github.com/jeckyllX/map_wrapped)"
    private val cache = mutableMapOf<String, ResolvedPlaceName>()

    fun reverseGeocode(point: LatLngPoint): ResolvedPlaceName? {
        val key = point.gridKey(2)
        synchronized(cache) {
            cache[key]?.let { return it }
        }

        val urlStr = String.format(
            Locale.US,
            "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.5f&lon=%.5f&zoom=14&addressdetails=1",
            point.lat,
            point.lng
        )

        return try {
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
                val address = root.getAsJsonObject("address")

                val place = address?.let {
                    it.str("city")
                        ?: it.str("town")
                        ?: it.str("village")
                        ?: it.str("municipality")
                        ?: it.str("suburb")
                        ?: it.str("county")
                } ?: root.str("name")

                val country = address?.str("country")
                val state = address?.str("state")
                val title = place ?: country ?: return null
                val subtitle = listOfNotNull(
                    state?.takeIf { it != title },
                    country?.takeIf { it != title }
                ).joinToString(", ").ifBlank { "Discovered destination" }

                val resolved = ResolvedPlaceName(title = title, subtitle = subtitle)
                synchronized(cache) {
                    cache[key] = resolved
                }
                resolved
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun com.google.gson.JsonObject.str(key: String): String? {
        val el = get(key) ?: return null
        if (!el.isJsonPrimitive) return null
        return el.asString.takeIf { it.isNotBlank() }
    }
}
