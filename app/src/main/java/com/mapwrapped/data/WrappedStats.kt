package com.mapwrapped.data

import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

data class ModeBreakdown(
    val category: TransportCategory,
    val distanceKm: Double,
    val totalMinutes: Long,
    val sharePercent: Float
)

data class TopPlace(
    val label: String,
    val subtitle: String,
    val totalHours: Double,
    val semanticType: String?
)

data class MonthDistance(
    val month: Month,
    val shortLabel: String,
    val distanceKm: Double
)

data class ContinentCountries(
    val continent: String,
    val countries: List<CountryInfo>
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
    val countriesByContinent: List<ContinentCountries>,
    val totalCountriesCount: Int,
    val modeBreakdowns: List<ModeBreakdown>,
    val topMode: ModeBreakdown?,
    val longestTrip: TripRecord?,
    val topPlaces: List<TopPlace>,
    val monthlyDistances: List<MonthDistance>,
    val busiestMonth: MonthDistance?,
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
        val busiestText = busiestMonth?.let {
            "${it.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} (${it.distanceKm.toInt()} km)"
        } ?: "N/A"
        return buildString {
            appendLine("My $periodLabel Map Wrapped")
            appendLine("Distance: ${"%,.0f".format(Locale.US, totalDistanceKm)} km (${"%.1f".format(Locale.US, earthCircumferencePercent)}% around Earth)")
            appendLine("Moving: ${"%.0f".format(Locale.US, totalMovingHours)} hrs")
            if (totalCountriesCount > 0) {
                appendLine("Countries: $totalCountriesCount across $totalContinentsCount continents")
                countriesByContinent.forEach { group ->
                    val flags = group.countries.joinToString(" ") { "${it.flagEmoji} ${it.name}" }
                    appendLine("  ${group.continent}: $flags")
                }
            }
            appendLine("Top mode: $topModeText")
            appendLine("Busiest month: $busiestText")
            appendLine("Longest streak: $longestStreakDays days")
            appendLine("Travel Persona: ${persona.emoji} ${persona.title}")
            appendLine()
            append("Made with Map Wrapped: https://github.com/jeckyllX/map_wrapped")
        }.trim()
    }
}

object WrappedStatsCalculator {

    private const val EARTH_CIRCUMFERENCE_KM = 40_075.0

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

        // Group visits into places by placeId or rounded coordinate grid
        val placeGroups = visits.groupBy { visit ->
            visit.placeId
                ?: visit.placeName
                ?: visit.location?.gridKey(3)
                ?: "unknown-${visit.semanticType ?: "spot"}"
        }

        val topPlaces = placeGroups.entries
            .map { (_, group) ->
                val sample = group.first()
                val label = when {
                    !sample.placeName.isNullOrBlank() -> sample.placeName
                    sample.semanticType.equals("HOME", ignoreCase = true) -> "Home"
                    sample.semanticType.equals("WORK", ignoreCase = true) -> "Work"
                    sample.location != null -> sample.location.shortLabel()
                    sample.placeId != null -> "Place ${sample.placeId.take(8)}"
                    else -> "Saved Spot"
                }
                val subtitle = when {
                    sample.semanticType.equals("HOME", ignoreCase = true) -> "Home base"
                    sample.semanticType.equals("WORK", ignoreCase = true) -> "Work spot"
                    sample.location != null && !sample.placeName.isNullOrBlank() -> sample.location.shortLabel()
                    else -> "Frequent stop"
                }
                TopPlace(
                    label = label,
                    subtitle = subtitle,
                    totalHours = group.sumOf { it.durationMinutes } / 60.0,
                    semanticType = sample.semanticType
                )
            }
            .sortedByDescending { it.totalHours }
            .take(5)

        val monthMap = trips.groupBy { it.startTime.month }
        val monthlyDistances = Month.entries.map { month ->
            val list = monthMap[month].orEmpty()
            MonthDistance(
                month = month,
                shortLabel = month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                distanceKm = list.sumOf { it.distanceKm }
            )
        }
        val busiestMonth = monthlyDistances.maxByOrNull { it.distanceKm }?.takeIf { it.distanceKm > 0.0 }

        val activeDates = (trips.map { it.startTime.toLocalDate() } + visits.map { it.startTime.toLocalDate() })
            .toSortedSet()
        val longestStreak = computeLongestStreak(activeDates.toList())

        val topMode = modeBreakdowns.firstOrNull()
        val persona = resolvePersona(totalDistanceKm, modeBreakdowns, resolvedCountries.size)

        return WrappedStats(
            periodLabel = year?.toString() ?: "All-Time",
            totalDistanceKm = totalDistanceKm,
            earthCircumferencePercent = earthPercent,
            totalMovingHours = totalMovingMinutes / 60.0,
            uniquePlacesCount = placeGroups.size,
            countriesByContinent = countriesByContinent,
            totalCountriesCount = resolvedCountries.size,
            modeBreakdowns = modeBreakdowns,
            topMode = topMode,
            longestTrip = longestTrip,
            topPlaces = topPlaces,
            monthlyDistances = monthlyDistances,
            busiestMonth = busiestMonth,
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
        countriesCount: Int
    ): TravelPersona {
        val flyingShare = breakdowns.firstOrNull { it.category == TransportCategory.FLYING }?.sharePercent ?: 0f
        val walkShare = breakdowns.firstOrNull { it.category == TransportCategory.WALKING }?.sharePercent ?: 0f
        val cycleShare = breakdowns.firstOrNull { it.category == TransportCategory.CYCLING }?.sharePercent ?: 0f
        val transitShare = breakdowns.firstOrNull { it.category == TransportCategory.TRANSIT }?.sharePercent ?: 0f

        return when {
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
            cycleShare >= 25f -> TravelPersona(
                title = "Two-Wheel Nomad",
                emoji = "🚴",
                tagline = "No traffic, just wind and pedals. You made every kilometer look effortless."
            )
            walkShare >= 35f -> TravelPersona(
                title = "Urban Wanderer",
                emoji = "👟",
                tagline = "You see the world at walking pace—catching every street, café, and corner along the way."
            )
            transitShare >= 30f -> TravelPersona(
                title = "Line Hopper",
                emoji = "🚆",
                tagline = "Trains, trams, and metros moved your year. Headphones on, window seat claimed."
            )
            else -> TravelPersona(
                title = "Open Road Explorer",
                emoji = "🧭",
                tagline = "Curated routes, spontaneous detours, and a solid streak of getting out there."
            )
        }
    }
}
