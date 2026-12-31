package com.mapwrapped.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TimelineParserTest {

    @Test
    fun parsesModernSemanticSegments() {
        val json = """
            {
              "semanticSegments": [
                {
                  "startTime": "2026-05-01T08:00:00.000+02:00",
                  "endTime": "2026-05-01T08:30:00.000+02:00",
                  "activity": {
                    "start": { "latLng": "45.4642°, 9.1900°" },
                    "end": { "latLng": "45.4850°, 9.2040°" },
                    "distanceMeters": 3200.0,
                    "topCandidate": { "type": "CYCLING", "probability": 0.91 }
                  }
                },
                {
                  "startTime": "2026-05-01T08:30:00.000+02:00",
                  "endTime": "2026-05-01T17:00:00.000+02:00",
                  "visit": {
                    "probability": 0.95,
                    "topCandidate": {
                      "placeId": "ChIJ-work-1",
                      "semanticType": "WORK",
                      "placeLocation": { "latLng": "45.4850°, 9.2040°" }
                    }
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = TimelineParser.parse(json)
        assertEquals(1, parsed.trips.size)
        assertEquals(1, parsed.visits.size)
        assertEquals(TransportCategory.CYCLING, parsed.trips.first().category)
        assertEquals(3.2, parsed.trips.first().distanceKm, 0.01)
        assertEquals("WORK", parsed.visits.first().semanticType)

        val stats = WrappedStatsCalculator.calculate(parsed, 2026)
        assertEquals(3.2, stats.humanPowered.bikeKm, 0.01)
        assertEquals("Cyclist", stats.persona.title)
    }

    @Test
    fun parsesLegacyTakeoutTimelineObjects() {
        val json = """
            {
              "timelineObjects": [
                {
                  "activitySegment": {
                    "startLocation": { "latitudeE7": 454642000, "longitudeE7": 91900000 },
                    "endLocation": { "latitudeE7": 419028000, "longitudeE7": 124964000 },
                    "duration": {
                      "startTimestamp": "2024-06-10T09:00:00Z",
                      "endTimestamp": "2024-06-10T10:15:00Z"
                    },
                    "distance": 478000,
                    "activityType": "FLYING"
                  }
                },
                {
                  "placeVisit": {
                    "location": {
                      "latitudeE7": 419028000,
                      "longitudeE7": 124964000,
                      "placeId": "ChIJ-rome",
                      "name": "Rome Center"
                    },
                    "duration": {
                      "startTimestamp": "2024-06-10T10:30:00Z",
                      "endTimestamp": "2024-06-12T18:00:00Z"
                    },
                    "visitConfidence": 94
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = TimelineParser.parse(json)
        assertEquals(1, parsed.trips.size)
        assertEquals(1, parsed.visits.size)
        assertEquals("Rome Center", parsed.visits.first().placeName)
        assertEquals(TransportCategory.FLYING, parsed.trips.first().category)

        val stats = WrappedStatsCalculator.calculate(parsed, 2024)
        assertNotNull(stats.longestTrip)
        assertTrue(stats.totalDistanceKm > 470.0)
        assertEquals("Frequent Flyer", stats.persona.title)
    }

    @Test
    fun parsesGeoPrefixCoordinates() {
        val point = TimelineParser.parseLatLng("geo:45.4642,9.1900")
        assertNotNull(point)
        assertEquals(45.4642, point!!.lat, 0.0001)
        assertEquals(9.1900, point.lng, 0.0001)
    }

    @Test
    fun resolvesCountriesOfflineFromBundledAsset() {
        val assetFile = File("src/main/assets/countries.json")
        assertTrue("Expected bundled countries.json asset", assetFile.exists())

        val resolver = GeoJsonCountryResolver.fromJson(assetFile.readText())
        val rome = resolver.resolve(LatLngPoint(41.9028, 12.4964))
        val tokyo = resolver.resolve(LatLngPoint(35.6762, 139.6503))
        val nyc = resolver.resolve(LatLngPoint(40.7128, -74.0060))

        assertEquals("IT", rome?.isoCode)
        assertEquals("Europe", rome?.continent)
        assertEquals("JP", tokyo?.isoCode)
        assertEquals("Asia", tokyo?.continent)
        assertEquals("US", nyc?.isoCode)
        assertEquals("North America", nyc?.continent)
    }

    @Test
    fun resolvesCitiesOfflineFromBundledAsset() {
        val assetFile = File("src/main/assets/cities.json")
        assertTrue("Expected bundled cities.json asset", assetFile.exists())

        val resolver = GeoJsonCityResolver.fromJson(assetFile.readText())
        val london = resolver.resolve(LatLngPoint(51.5074, -0.1278))
        val tokyo = resolver.resolve(LatLngPoint(35.6762, 139.6503))
        val sydney = resolver.resolve(LatLngPoint(-33.8688, 151.2093))

        assertEquals("London", london?.name)
        assertEquals("Tokyo", tokyo?.name)
        assertEquals("Sydney", sydney?.name)
    }

    @Test
    fun filtersImpossibleGpsSpikeDistances() {
        val json = """
            {
              "semanticSegments": [
                {
                  "startTime": "2015-07-16T10:00:00Z",
                  "endTime": "2015-07-16T10:06:00Z",
                  "activity": {
                    "start": { "latLng": "51.5074°, -0.1278°" },
                    "end": { "latLng": "51.5080°, -0.1280°" },
                    "distanceMeters": 5082736.0,
                    "topCandidate": { "type": "IN_VEHICLE", "probability": 0.9 }
                  }
                },
                {
                  "startTime": "2015-07-16T12:00:00Z",
                  "endTime": "2015-07-16T14:00:00Z",
                  "activity": {
                    "start": { "latLng": "51.5074°, -0.1278°" },
                    "end": { "latLng": "51.5150°, -0.1300°" },
                    "distanceMeters": 101000.0,
                    "topCandidate": { "type": "IN_PASSENGER_VEHICLE", "probability": 0.9 }
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = TimelineParser.parse(json)
        assertEquals(2, parsed.trips.size)
        // First trip falls back to tiny plausible Haversine (~0.07 km) instead of 5,082 km
        assertTrue(parsed.trips[0].distanceKm < 1.0)
        // Second trip is a valid 101 km round-trip drive at 50.5 km/h — preserved!
        assertEquals(101.0, parsed.trips[1].distanceKm, 0.01)
    }
}
