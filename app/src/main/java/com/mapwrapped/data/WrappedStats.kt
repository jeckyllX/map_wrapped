package com.mapwrapped.data

import java.time.LocalDate
import java.util.Locale

data class ModeBreakdown(
    val category: TransportCategory,
    val distanceKm: Double,
    val totalMinutes: Long,
    val sharePercent: Float
)

data class VisitedCity(
    val name: String,
    val countryIso: String,
    val flagEmoji: String,
    val population: Int
)

data class FlightRoute(
    val start: LatLngPoint,
    val end: LatLngPoint,
    val distanceKm: Double,
    val startCity: String?,
    val endCity: String?
)

data class ContinentCountries(
    val continent: String,
    val countries: List<CountryInfo>
)

data class HumanPoweredStats(
    val totalKm: Double,
    val bikeKm: Double,
    val footKm: Double,
    val bikeSharePercent: Float,
    val footSharePercent: Float,
    val walkingKm: Double,
    val runningKm: Double
)

data class TravelPersona(
    val title: String,
    val tagline: String
)

data class WrappedStats(
    val periodLabel: String,
    val totalDistanceKm: Double,
    val earthCircumferenceRatio: Double,
    val totalMovingHours: Double,
    val humanPowered: HumanPoweredStats,
    val countriesByContinent: List<ContinentCountries>,
    val totalCountriesCount: Int,
    val cities: List<VisitedCity>,
    val flightRoutes: List<FlightRoute>,
    val totalFlightKm: Double,
    val modeBreakdowns: List<ModeBreakdown>,
    val topMode: ModeBreakdown?,
    val longestTrip: TripRecord?,
    val activeDaysCount: Int,
    val longestStreakDays: Int,
    val persona: TravelPersona
) {
    val totalContinentsCount: Int
        get() = countriesByContinent.size

    fun toShareSummary(): String {
        val topModeText = topMode?.let {
            "${it.category.displayName} (${"%,.0f".format(Locale.US, it.distanceKm)} km)"
        } ?: "Moving"
        return buildString {
            appendLine("$periodLabel Map Wrapped")
            appendLine("${"%,.0f".format(Locale.US, totalDistanceKm)} km (${"%.1f".format(Locale.US, earthCircumferenceRatio)}x around Earth)")
            appendLine("Human power: ${"%,.0f".format(Locale.US, humanPowered.totalKm)} km (${humanPowered.bikeSharePercent.toInt()}% bike / ${humanPowered.footSharePercent.toInt()}% foot)")
            if (totalCountriesCount > 0) {
                appendLine("$totalCountriesCount countries across $totalContinentsCount continents")
            }
            if (cities.isNotEmpty()) {
                appendLine("Cities: ${cities.take(8).joinToString(", ") { it.name }}")
            }
            appendLine("Top mode: $topModeText")
            appendLine("Profile: ${persona.title}")
            appendLine()
            append("github.com/jeckyllX/map_wrapped")
        }.trim()
    }
}

object WrappedStatsCalculator {

    private const val EARTH_CIRCUMFERENCE_KM = 40_075.0
    private const val HOME_EXCLUSION_KM = 20.0

    fun isHomeType(semanticType: String?): Boolean =
        semanticType?.uppercase(Locale.ROOT)?.contains("HOME") == true

    fun isWorkType(semanticType: String?): Boolean =
        semanticType?.uppercase(Locale.ROOT)?.contains("WORK") == true

    fun calculate(
        timeline: ParsedTimeline,
        year: Int?,
        countryResolver: CountryResolver = NoOpCountryResolver,
        cityResolver: CityResolver = NoOpCityResolver
    ): WrappedStats {
        val trips = if (year == null) timeline.trips else timeline.trips.filter { it.startTime.year == year }
        val visits = if (year == null) timeline.visits else timeline.visits.filter { it.startTime.year == year }

        val totalDistanceKm = trips.sumOf { it.distanceKm }
        val earthRatio = totalDistanceKm / EARTH_CIRCUMFERENCE_KM
        val totalMovingMinutes = trips.sumOf { it.durationMinutes }

        val modeGroups = trips.groupBy { it.category }
        val modeBreakdowns = modeGroups.map { (category, list) ->
            val dist = list.sumOf { it.distanceKm }
            val mins = list.sumOf { it.durationMinutes }
            val share = if (totalDistanceKm > 0.0) {
                (dist / totalDistanceKm * 100.0).toFloat()
            } else {
                if (trips.isNotEmpty()) (list.size.toFloat() / trips.size * 100f) else 0f
            }
            ModeBreakdown(
                category = category,
                distanceKm = dist,
                totalMinutes = mins,
                sharePercent = share
            )
        }.sortedByDescending { it.distanceKm }

        val walkingKm = modeBreakdowns.firstOrNull { it.category == TransportCategory.WALKING }?.distanceKm ?: 0.0
        val runningKm = modeBreakdowns.firstOrNull { it.category == TransportCategory.RUNNING }?.distanceKm ?: 0.0
        val bikeKm = modeBreakdowns.firstOrNull { it.category == TransportCategory.CYCLING }?.distanceKm ?: 0.0
        val footKm = walkingKm + runningKm
        val humanTotal = bikeKm + footKm
        val bikeShare = if (humanTotal > 0.0) (bikeKm / humanTotal * 100.0).toFloat() else 0f
        val footShare = if (humanTotal > 0.0) (footKm / humanTotal * 100.0).toFloat() else 0f

        val humanPowered = HumanPoweredStats(
            totalKm = humanTotal,
            bikeKm = bikeKm,
            footKm = footKm,
            bikeSharePercent = bikeShare,
            footSharePercent = footShare,
            walkingKm = walkingKm,
            runningKm = runningKm
        )

        val longestTrip = trips.maxByOrNull { it.distanceKm }

        // Flight routes sorted chronologically for the animated airplane map
        val flightTrips = trips
            .filter { it.category == TransportCategory.FLYING && it.startLocation != null && it.endLocation != null }
            .sortedBy { it.startTime }

        val flightRoutes = flightTrips.map { trip ->
            val s = trip.startLocation!!
            val e = trip.endLocation!!
            FlightRoute(
                start = s,
                end = e,
                distanceKm = trip.distanceKm,
                startCity = cityResolver.resolve(s)?.name,
                endCity = cityResolver.resolve(e)?.name
            )
        }
        val totalFlightKm = flightTrips.sumOf { it.distanceKm }

        // Resolve countries per continent offline
        val resolvedCountries = LinkedHashMap<String, CountryInfo>()
        for (visit in visits) {
            visit.location?.let { point ->
                countryResolver.resolve(point)?.let { info ->
                    resolvedCountries.putIfAbsent(info.isoCode, info)
                }
            }
        }
        for (trip in trips) {
            trip.startLocation?.let { point ->
                countryResolver.resolve(point)?.let { info ->
                    resolvedCountries.putIfAbsent(info.isoCode, info)
                }
            }
            trip.endLocation?.let { point ->
                countryResolver.resolve(point)?.let { info ->
                    resolvedCountries.putIfAbsent(info.isoCode, info)
                }
            }
        }

        val countriesByContinent = resolvedCountries.values
            .groupBy { it.continent }
            .entries
            .map { (continent, list) ->
                ContinentCountries(
                    continent = continent,
                    countries = list.sortedBy { it.name }
                )
            }
            .sortedByDescending { it.countries.size }

        // Detect primary HOME cluster (handles HOME & INFERRED_HOME)
        val homeLoc = visits
            .filter { isHomeType(it.semanticType) && it.location != null }
            .groupBy { it.location!!.gridKey(2) }
            .maxByOrNull { it.value.size }
            ?.value
            ?.firstOrNull()
            ?.location
        val homeCity = homeLoc?.let { cityResolver.resolve(it) }

        // Resolve real cities explored away from home (no day counts)
        val cityMeta = LinkedHashMap<String, CityInfo>()
        for (visit in visits) {
            val loc = visit.location ?: continue
            if (isHomeType(visit.semanticType) || isWorkType(visit.semanticType)) continue
            if (homeLoc != null && TimelineParser.haversineMeters(homeLoc, loc) / 1000.0 < HOME_EXCLUSION_KM) {
                continue
            }
            val city = cityResolver.resolve(loc) ?: continue
            if (homeCity != null && city.name == homeCity.name && city.countryIso == homeCity.countryIso) {
                continue
            }
            val key = "${city.name}|${city.countryIso}"
            cityMeta.putIfAbsent(key, city)
        }

        val visitedCities = cityMeta.values
            .map { info ->
                VisitedCity(
                    name = info.name,
                    countryIso = info.countryIso,
                    flagEmoji = info.flagEmoji,
                    population = info.population
                )
            }
            .sortedByDescending { it.population }

        val activeDates = (trips.map { it.startTime.toLocalDate() } + visits.map { it.startTime.toLocalDate() })
            .toSortedSet()
        val longestStreak = computeLongestStreak(activeDates.toList())

        val topMode = modeBreakdowns.firstOrNull()
        val persona = resolvePersona(
            totalDistanceKm = totalDistanceKm,
            breakdowns = modeBreakdowns,
            countriesCount = resolvedCountries.size,
            continentsCount = countriesByContinent.size,
            citiesCount = visitedCities.size,
            longestStreakDays = longestStreak
        )

        return WrappedStats(
            periodLabel = year?.toString() ?: "All-Time",
            totalDistanceKm = totalDistanceKm,
            earthCircumferenceRatio = earthRatio,
            totalMovingHours = totalMovingMinutes / 60.0,
            humanPowered = humanPowered,
            countriesByContinent = countriesByContinent,
            totalCountriesCount = resolvedCountries.size,
            cities = visitedCities,
            flightRoutes = flightRoutes,
            totalFlightKm = totalFlightKm,
            modeBreakdowns = modeBreakdowns,
            topMode = topMode,
            longestTrip = longestTrip,
            activeDaysCount = activeDates.size,
            longestStreakDays = longestStreak,
            persona = persona
        )
    }

    private fun computeLongestStreak(sortedDates: List<LocalDate>): Int {
        if (sortedDates.isEmpty()) return 0
        var best = 1
        var current = 1
        for (i in 1 until sortedDates.size) {
            if (sortedDates[i] == sortedDates[i - 1].plusDays(1)) {
                current++
                if (current > best) best = current
            } else {
                current = 1
            }
        }
        return best
    }

    private fun resolvePersona(
        totalDistanceKm: Double,
        breakdowns: List<ModeBreakdown>,
        countriesCount: Int,
        continentsCount: Int,
        citiesCount: Int,
        longestStreakDays: Int
    ): TravelPersona {
        fun shareOf(category: TransportCategory): Float =
            breakdowns.firstOrNull { it.category == category }?.sharePercent ?: 0f

        val flyingShare = shareOf(TransportCategory.FLYING)
        val walkShare = shareOf(TransportCategory.WALKING)
        val runShare = shareOf(TransportCategory.RUNNING)
        val cycleShare = shareOf(TransportCategory.CYCLING)
        val transitShare = shareOf(TransportCategory.TRANSIT)
        val driveShare = shareOf(TransportCategory.DRIVING)
        val waterShare = shareOf(TransportCategory.WATER)

        return when {
            continentsCount >= 3 && countriesCount >= 8 -> TravelPersona(
                title = "World Traveler",
                tagline = "$continentsCount continents and $countriesCount countries in one year."
            )
            flyingShare >= 40f || totalDistanceKm >= 15_000 -> TravelPersona(
                title = "Frequent Flyer",
                tagline = "Most of your kilometers happened in the air."
            )
            countriesCount >= 5 -> TravelPersona(
                title = "Country Hopper",
                tagline = "$countriesCount different countries in a single year."
            )
            longestStreakDays >= 120 -> TravelPersona(
                title = "Always on the Move",
                tagline = "$longestStreakDays days in a row out and about."
            )
            waterShare >= 5f -> TravelPersona(
                title = "Sea Traveler",
                tagline = "A good share of your routes happened on the water."
            )
            runShare >= 5f -> TravelPersona(
                title = "Runner",
                tagline = "Steady pace, city streets, kilometers logged on foot."
            )
            cycleShare >= 20f -> TravelPersona(
                title = "Cyclist",
                tagline = "Skipping traffic on a bike all year."
            )
            transitShare >= 25f -> TravelPersona(
                title = "Rail & Metro",
                tagline = "Trains, trams, and subways carried your year."
            )
            walkShare >= 25f -> TravelPersona(
                title = "Walker",
                tagline = "Seeing places at walking speed."
            )
            citiesCount >= 12 -> TravelPersona(
                title = "City Hopper",
                tagline = "$citiesCount different cities away from home."
            )
            driveShare >= 55f -> TravelPersona(
                title = "Road Tripper",
                tagline = "Long stretches of highway and open roads."
            )
            else -> TravelPersona(
                title = "Local Explorer",
                tagline = "Familiar routes, home turf, and a few good detours."
            )
        }
    }
}
