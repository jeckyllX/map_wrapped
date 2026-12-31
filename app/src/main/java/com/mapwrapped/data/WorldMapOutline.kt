package com.mapwrapped.data

import org.json.JSONArray

/**
 * Lightweight world landmass outline loaded from the bundled `countries.json`
 * asset, subsampled for smooth 60 fps Compose Canvas and PNG rendering.
 *
 * Each entry is an interleaved `[lng0, lat0, lng1, lat1, ...]` FloatArray.
 */
data class WorldMapOutline(
    val rings: List<FloatArray>
) {
    companion object {
        val Empty = WorldMapOutline(emptyList())

        fun fromCountriesJson(jsonText: String, minVertexStep: Int = 3): WorldMapOutline {
            val array = JSONArray(jsonText)
            val rings = ArrayList<FloatArray>(array.length() * 2)

            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val type = obj.optString("t")
                val geom = obj.optJSONArray("g") ?: continue

                if (type == "P") {
                    extractOuterRing(geom, minVertexStep)?.let(rings::add)
                } else if (type == "M") {
                    for (p in 0 until geom.length()) {
                        val polyRings = geom.optJSONArray(p) ?: continue
                        extractOuterRing(polyRings, minVertexStep)?.let(rings::add)
                    }
                }
            }
            return WorldMapOutline(rings)
        }

        private fun extractOuterRing(ringsArray: JSONArray, step: Int): FloatArray? {
            if (ringsArray.length() == 0) return null
            val outer = ringsArray.optJSONArray(0) ?: return null
            val n = outer.length()
            if (n < 6) return null // Skip tiny speck islands for clean silhouette

            val sampled = ArrayList<Float>((n / step + 2) * 2)
            var idx = 0
            while (idx < n) {
                val pt = outer.optJSONArray(idx)
                if (pt != null) {
                    val lng = pt.optDouble(0).toFloat()
                    val lat = pt.optDouble(1).toFloat()
                    if (lat > -60f) { // Trim Antarctica for a cleaner travel map frame
                        sampled.add(lng)
                        sampled.add(lat)
                    }
                }
                idx += step
            }
            if (sampled.size < 6) return null
            return sampled.toFloatArray()
        }
    }
}
