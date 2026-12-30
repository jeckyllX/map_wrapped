package com.mapwrapped.data

import java.time.OffsetDateTime
import java.time.ZoneOffset

object DemoTimelineData {

    fun createSample(): ParsedTimeline {
        val zone = ZoneOffset.ofHours(1)
        val home = LatLngPoint(45.4642, 9.1900)
        val work = LatLngPoint(45.4850, 9.2040)
        val cafe = LatLngPoint(45.4712, 9.1815)
        val park = LatLngPoint(45.4728, 9.1770)
        val rome = LatLngPoint(41.9028, 12.4964)
        val tokyo = LatLngPoint(35.6762, 139.6503)
        val como = LatLngPoint(45.8081, 9.0852)

        val trips = listOf(
            TripRecord(OffsetDateTime.of(2026, 1, 12, 8, 15, 0, 0, zone), OffsetDateTime.of(2026, 1, 12, 8, 42, 0, 0, zone), TransportCategory.TRANSIT, "IN_SUBWAY", 5_400.0, home, work),
            TripRecord(OffsetDateTime.of(2026, 1, 13, 18, 10, 0, 0, zone), OffsetDateTime.of(2026, 1, 13, 18, 38, 0, 0, zone), TransportCategory.WALKING, "WALKING", 2_300.0, work, cafe),
            TripRecord(OffsetDateTime.of(2026, 2, 14, 9, 0, 0, 0, zone), OffsetDateTime.of(2026, 2, 14, 10, 15, 0, 0, zone), TransportCategory.DRIVING, "IN_PASSENGER_VEHICLE", 54_000.0, home, como),
            TripRecord(OffsetDateTime.of(2026, 3, 8, 7, 30, 0, 0, zone), OffsetDateTime.of(2026, 3, 8, 8, 10, 0, 0, zone), TransportCategory.CYCLING, "CYCLING", 12_500.0, home, park),
            TripRecord(OffsetDateTime.of(2026, 4, 19, 10, 0, 0, 0, zone), OffsetDateTime.of(2026, 4, 19, 13, 10, 0, 0, zone), TransportCategory.TRANSIT, "IN_TRAIN", 478_000.0, home, rome),
            TripRecord(OffsetDateTime.of(2026, 4, 21, 16, 0, 0, 0, zone), OffsetDateTime.of(2026, 4, 21, 19, 20, 0, 0, zone), TransportCategory.TRANSIT, "IN_TRAIN", 478_000.0, rome, home),
            TripRecord(OffsetDateTime.of(2026, 5, 10, 11, 20, 0, 0, zone), OffsetDateTime.of(2026, 5, 10, 12, 10, 0, 0, zone), TransportCategory.WALKING, "WALKING", 4_100.0, home, park),
            TripRecord(OffsetDateTime.of(2026, 6, 15, 14, 0, 0, 0, zone), OffsetDateTime.of(2026, 6, 15, 15, 45, 0, 0, zone), TransportCategory.DRIVING, "IN_PASSENGER_VEHICLE", 142_000.0, home, como),
            TripRecord(OffsetDateTime.of(2026, 7, 4, 9, 30, 0, 0, zone), OffsetDateTime.of(2026, 7, 4, 21, 50, 0, 0, zone), TransportCategory.FLYING, "FLYING", 9_720_000.0, home, tokyo),
            TripRecord(OffsetDateTime.of(2026, 7, 18, 10, 0, 0, 0, zone), OffsetDateTime.of(2026, 7, 18, 22, 30, 0, 0, zone), TransportCategory.FLYING, "FLYING", 9_720_000.0, tokyo, home),
            TripRecord(OffsetDateTime.of(2026, 8, 9, 8, 0, 0, 0, zone), OffsetDateTime.of(2026, 8, 9, 9, 25, 0, 0, zone), TransportCategory.CYCLING, "CYCLING", 28_400.0, home, como),
            TripRecord(OffsetDateTime.of(2026, 9, 22, 8, 15, 0, 0, zone), OffsetDateTime.of(2026, 9, 22, 8, 45, 0, 0, zone), TransportCategory.TRANSIT, "IN_SUBWAY", 5_400.0, home, work),
            TripRecord(OffsetDateTime.of(2026, 10, 5, 17, 30, 0, 0, zone), OffsetDateTime.of(2026, 10, 5, 18, 15, 0, 0, zone), TransportCategory.RUNNING, "RUNNING", 8_200.0, park, home),
            TripRecord(OffsetDateTime.of(2026, 11, 14, 10, 0, 0, 0, zone), OffsetDateTime.of(2026, 11, 14, 11, 30, 0, 0, zone), TransportCategory.DRIVING, "IN_PASSENGER_VEHICLE", 89_000.0, home, como),
            TripRecord(OffsetDateTime.of(2026, 12, 20, 15, 0, 0, 0, zone), OffsetDateTime.of(2026, 12, 20, 15, 40, 0, 0, zone), TransportCategory.WALKING, "WALKING", 3_500.0, home, cafe)
        )

        val visits = buildList {
            for (day in 10..21) {
                add(
                    VisitRecord(
                        startTime = OffsetDateTime.of(2026, 1, day, 20, 0, 0, 0, zone),
                        endTime = OffsetDateTime.of(2026, 1, day + 1, 7, 30, 0, 0, zone),
                        placeId = "demo-home",
                        semanticType = "HOME",
                        placeName = "Home",
                        location = home,
                        probability = 0.99
                    )
                )
            }
            for (day in 1..8) {
                add(
                    VisitRecord(
                        startTime = OffsetDateTime.of(2026, 3, day, 9, 0, 0, 0, zone),
                        endTime = OffsetDateTime.of(2026, 3, day, 17, 30, 0, 0, zone),
                        placeId = "demo-work",
                        semanticType = "WORK",
                        placeName = "Studio HQ",
                        location = work,
                        probability = 0.95
                    )
                )
            }
            for (i in 1..6) {
                add(
                    VisitRecord(
                        startTime = OffsetDateTime.of(2026, i, 15, 16, 0, 0, 0, zone),
                        endTime = OffsetDateTime.of(2026, i, 15, 17, 15, 0, 0, zone),
                        placeId = "demo-cafe",
                        semanticType = "SEARCHED_ADDRESS",
                        placeName = "Corner Espresso Bar",
                        location = cafe,
                        probability = 0.92
                    )
                )
            }
            add(
                VisitRecord(
                    startTime = OffsetDateTime.of(2026, 7, 5, 12, 0, 0, 0, zone),
                    endTime = OffsetDateTime.of(2026, 7, 18, 8, 0, 0, 0, zone),
                    placeId = "demo-tokyo",
                    semanticType = "UNKNOWN",
                    placeName = "Tokyo, Shibuya",
                    location = tokyo,
                    probability = 0.98
                )
            )
            add(
                VisitRecord(
                    startTime = OffsetDateTime.of(2026, 4, 19, 14, 0, 0, 0, zone),
                    endTime = OffsetDateTime.of(2026, 4, 21, 15, 0, 0, 0, zone),
                    placeId = "demo-rome",
                    semanticType = "UNKNOWN",
                    placeName = "Rome, Trastevere",
                    location = rome,
                    probability = 0.97
                )
            )
            add(
                VisitRecord(
                    startTime = OffsetDateTime.of(2026, 6, 15, 16, 0, 0, 0, zone),
                    endTime = OffsetDateTime.of(2026, 6, 15, 20, 0, 0, 0, zone),
                    placeId = "demo-como",
                    semanticType = "UNKNOWN",
                    placeName = "Lake Como",
                    location = como,
                    probability = 0.95
                )
            )
        }

        return ParsedTimeline(visits, trips, "Demo Sample")
    }
}
