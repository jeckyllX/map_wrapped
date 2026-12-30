package com.mapwrapped.data

import java.util.Locale
import kotlin.math.abs

data class ModeBreakdown(
    val category: TransportCategory,
    val distanceKm: Double,
    val totalMinutes: Long,
    val sharePercent: Float
)

data class CoolPlace(
    val id: String,
    val title: String,
    val subtitle: String,
    val countryName: String?,
    val countryFlag: String?,
    val location: LatLngPoint,
    val importanceScore: Int = 0,
    val isLandmark: Boolean = false
)

data class ContinentCountries(
    val continent: String,
    val countries: List<CountryInfo>
)

data class HumanPoweredStats(
    val totalKm: Double,
    val walkingKm: Double,
    val runningKm: Double,
    val cyclingKm: Double,
    val marathonsEquivalent: Double
)

data class TravelPersona(
    val title: String,
    val emoji: String,
    val tagline: String
)

data class WrappedStats(
    val periodLabel: String,
    val totalDistanceKm: Double,
    val earthCircumferencePercent: Double,
    val totalMovingHours: Double,
    val uniquePlacesCount: Int,
    val humanPowered: HumanPoweredStats,
    val countriesByContinent: List<ContinentCountries>,
    val totalCountriesCount: Int,
    val modeBreakdowns: List<ModeBreakdown>,
    val topMode: ModeBreakdown?,
    val longestTrip: TripRecord?,
    val coolPlaceCandidates: List<CoolPlace>,
    val discoveredLandmarks: List<CoolPlace>,
    val activeDaysCount: Int,
    val longestStreakDays: Int,
    val persona: TravelPersona
) {
    val totalContinentsCount: Int
        get() = countriesByContinent.size

    fun toShareSummary(): String {
        val topModeText = topMode?.let {
            "${it.category.emoji} ${it.category.displayName} (${it.distanceKm.toInt()} km)"
        } ?: "Explorer"
        return buildString {
            appendLine("My $periodLabel Map Wrapped")
            appendLine("Distance: ${"%,.0f".format(Locale.US, totalDistanceKm)} km (${"%.1f".format(Locale.US, earthCircumferencePercent)}% around Earth)")
            appendLine("Powered by me: ${"%,.0f".format(Locale.US, humanPowered.totalKm)} km")
            appendLine("Moving: ${"%.0f".format(Locale.US, totalMovingHours)} hrs")
            if (totalCountriesCount > 0) {
                appendLine("Countries: $totalCountriesCount across $totalContinentsCount continents")
                countriesByContinent.forEach { group ->
                    val flags = group.countries.joinToString(" ") { "${it.flagEmoji} ${it.name}" }
                    appendLine("  ${group.continent}: $flags")
                }
            }
            if (discoveredLandmarks.isNotEmpty()) {
                appendLine("Cool places: ${discoveredLandmarks.take(4).joinToString(", ") { it.title }}")
            }
            appendLine("Top mode: $topModeText")
            appendLine("Longest streak: $longestStreakDays days")
            appendLine("Travel Persona: ${persona.emoji} ${persona.title}")
            appendLine()
            append("Made with Map Wrapped: https://github.com/jeckyllX/map_wrapped")
        }.trim()
    }
}

object WrappedStatsCalculator {

    private const val EARTH_CIRCUMFERENCE_KM = 40_075.0
    private const val MARATHON_KM = 42.195
    private const val HOME_EXCLUSION_KM = 15.0

    fun isHomeType(semanticType: String?): Boolean =
        semanticType?.uppercase(Locale.ROOT)?.contains("HOME") == true

    fun isWorkType(semanticType: String?): Boolean =
        semanticType?.uppercase(Locale.ROOT)?.contains("WORK") == true

    fun calculate(
        timeline: ParsedTimeline,
        year: Int?,
        countryResolver: CountryResolver = NoOpCountryResolver
    ): WrappedStats {
        val trips = if (year == null) timeline.trips else timeline.trips.filter { it.startTime.year == year }
        val visits = if (year == null) timeline.visits else timeline.visits.filter { it.startTime.year == year }

        val totalDistanceKm = trips.sumOf { it.distanceKm }
        val earthPercent = (totalDistanceKm / EARTH_CIRCUMFERENCE_KM) * 100.0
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
        val cyclingKm = modeBreakdowns.firstOrNull { it.category == TransportCategory.CYCLING }?.distanceKm ?: 0.0
        val humanTotal = walkingKm + runningKm + cyclingKm
        val humanPowered = HumanPoweredStats(
            totalKm = humanTotal,
            walkingKm = walkingKm,
            runningKm = runningKm,
            cyclingKm = cyclingKm,
            marathonsEquivalent = humanTotal / MARATHON_KM
        )

        val longestTrip = trips.maxByOrNull { it.distanceKm }

        // Resolve unique countries per continent from visits and trip endpoints (100% offline)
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

        // Detect primary HOME cluster (handles both HOME and INFERRED_HOME!)
        val homeLoc = visits
            .filter { isHomeType(it.semanticType) && it.location != null }
            .groupBy { it.location!!.gridKey(2) }
            .maxByOrNull { it.value.size }
            ?.value
            ?.firstOrNull()
            ?.location

        val placeGroups = visits.groupBy { visit ->
            visit.placeId
                ?: visit.placeName
                ?: visit.location?.gridKey(3)
                ?: "unknown-${visit.semanticType ?: "spot"}"
        }

        // Select diverse daytime sightseeing candidates across countries (skips home/work/overnights)
        val visitFrequency = visits
            .mapNotNull { it.location?.gridKey(3) }
            .groupingBy { it }
            .eachCount()

        val candidatesByCountry = visits
            .filter { v ->
                val loc = v.location ?: return@filter false
                if (isHomeType(v.semanticType) || isWorkType(v.semanticType)) return@filter false
                if (homeLoc != null && TimelineParser.haversineMeters(homeLoc, loc) / 1000.0 < HOME_EXCLUSION_KM) {
                    return@filter false
                }
                val startHour = v.startTime.hour
                val durMin = v.durationMinutes
                val freq = visitFrequency[loc.gridKey(3)] ?: 1
                startHour in 8..22 && durMin in 20L..480L && v.probability >= 0.5 && freq <= 4
            }
            .groupBy { v -> countryResolver.resolve(v.location!!)?.isoCode ?: "XX" }

        val diverseCandidates = mutableListOf<CoolPlace>()
        // Up to 3 spatially distinct (>3 km apart) sightseeing spots per country, max 24 total
        val sortedCountryEntries = candidatesByCountry.entries.sortedByDescending { it.value.size }
        for ((_, countryVisits) in sortedCountryEntries) {
            val chosen = mutableListOf<CoolPlace>()
            val ranked = countryVisits.sortedBy { abs(it.durationMinutes - 120L) }
            for (v in ranked) {
                val loc = v.location ?: continue
                if (chosen.any { TimelineParser.haversineMeters(it.location, loc) / 1000.0 < 3.0 }) {
                    continue
                }
                val country = countryResolver.resolve(loc)
                chosen.add(
                    CoolPlace(
                        id = loc.gridKey(3),
                        title = v.placeName ?: country?.name ?: loc.shortLabel(),
                        subtitle = if (country != null) "${country.flagEmoji} ${country.name}" else loc.shortLabel(),
                        countryName = country?.name,
                        countryFlag = country?.flagEmoji,
                        location = loc,
                        isLandmark = !v.placeName.isNullOrBlank()
                    )
                )
                if (chosen.size >= 3) break
            }
            diverseCandidates.addAll(chosen)
            if (diverseCandidates.size >= 24) break
        }

        // Pre-seed with any named legacy Takeout landmarks if present
        val preNamed = diverseCandidates.filter { it.isLandmark }.take(6)

        val activeDates = (trips.map { it.startTime.toLocalDate() } + visits.map { it.startTime.toLocalDate() })
            .toSortedSet()
        val longestStreak = computeLongestStreak(activeDates.toList())

        val topMode = modeBreakdowns.firstOrNull()
        val persona = resolvePersona(
            totalDistanceKm = totalDistanceKm,
            breakdowns = modeBreakdowns,
            countriesCount = resolvedCountries.size,
            continentsCount = countriesByContinent.size,
            uniquePlacesCount = placeGroups.size,
            longestStreakDays = longestStreak
        )

        return WrappedStats(
            periodLabel = year?.toString() ?: "All-Time",
            totalDistanceKm = totalDistanceKm,
            earthCircumferencePercent = earthPercent,
            totalMovingHours = totalMovingMinutes / 60.0,
            uniquePlacesCount = placeGroups.size,
            humanPowered = humanPowered,
            countriesByContinent = countriesByContinent,
            totalCountriesCount = resolvedCountries.size,
            modeBreakdowns = modeBreakdowns,
            topMode = topMode,
            longestTrip = longestTrip,
            coolPlaceCandidates = diverseCandidates,
            discoveredLandmarks = preNamed,
            activeDaysCount = activeDates.size,
            longestStreakDays = longestStreak,
            persona = persona
        )
    }

    private fun computeLongestStreak(sortedDates: List<java.time.LocalDate>): Int {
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
        uniquePlacesCount: Int,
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
                title = "Globe Trotter",
                emoji = "🌐",
                tagline = "Multiple continents, one unforgettable year. Your passport deserves a standing ovation."
            )
            flyingShare >= 40f || totalDistanceKm >= 15_000 -> TravelPersona(
                title = "Skybound Voyager",
                emoji = "✈️",
                tagline = "Boarding passes are basically your love language. You turned the sky into your highway."
            )
            countriesCount >= 5 -> TravelPersona(
                title = "Border Hopper",
                emoji = "🌍",
                tagline = "Passport stamped, bags packed. You turned the whole map into your backyard."
            )
            longestStreakDays >= 120 -> TravelPersona(
                title = "Unstoppable Nomad",
                emoji = "🔥",
                tagline = "Day after day, you kept moving. Consistency is your superpower."
            )
            waterShare >= 5f -> TravelPersona(
                title = "Sea Drift Captain",
                emoji = "⛴️",
                tagline = "Salty air, open horizons, and routes best taken over water."
            )
            runShare >= 5f -> TravelPersona(
                title = "Pace Chaser",
                emoji = "🏃",
                tagline = "You turned ordinary streets into your personal track."
            )
            cycleShare >= 20f -> TravelPersona(
                title = "Two-Wheel Nomad",
                emoji = "🚴",
                tagline = "No traffic, just wind and pedals. You made every kilometer look effortless."
            )
            transitShare >= 25f -> TravelPersona(
                title = "Line Hopper",
                emoji = "🚆",
                tagline = "Trains, trams, and metros moved your year. Headphones on, window seat claimed."
            )
            walkShare >= 25f -> TravelPersona(
                title = "Urban Wanderer",
                emoji = "👟",
                tagline = "You see the world at walking pace—catching every street, café, and corner along the way."
            )
            uniquePlacesCount >= 120 -> TravelPersona(
                title = "Map Collector",
                emoji = "🗺️",
                tagline = "New pin, new story. You rarely lingered in the same corner twice."
            )
            driveShare >= 55f -> TravelPersona(
                title = "Highway Romantic",
                emoji = "🚗",
                tagline = "Windows down, playlist up. You owned every bend of the open road."
            )
            else -> TravelPersona(
                title = "Open Road Explorer",
                emoji = "🧭",
                tagline = "Curated routes, spontaneous detours, and a solid streak of getting out there."
            )
        }
    }
}
