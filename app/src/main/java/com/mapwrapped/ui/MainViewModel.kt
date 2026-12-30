package com.mapwrapped.ui

import android.content.ContentResolver
import android.content.res.AssetManager
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mapwrapped.data.CoolPlace
import com.mapwrapped.data.CountryResolver
import com.mapwrapped.data.DemoTimelineData
import com.mapwrapped.data.GeoJsonCountryResolver
import com.mapwrapped.data.NoOpCountryResolver
import com.mapwrapped.data.ParsedTimeline
import com.mapwrapped.data.TimelineParser
import com.mapwrapped.data.WikipediaLandmarkResolver
import com.mapwrapped.data.WrappedStats
import com.mapwrapped.data.WrappedStatsCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MapWrappedUiState(
    val isLoading: Boolean = false,
    val isResolvingPlaces: Boolean = false,
    val resolveProgressText: String? = null,
    val placesSearched: Boolean = false,
    val errorMessage: String? = null,
    val timeline: ParsedTimeline? = null,
    val selectedYear: Int? = null,
    val stats: WrappedStats? = null,
    val showingStory: Boolean = false
)

class MainViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(MapWrappedUiState())
    val uiState: StateFlow<MapWrappedUiState> = _uiState.asStateFlow()

    @Volatile
    private var cachedResolver: CountryResolver? = null

    private suspend fun getCountryResolver(assets: AssetManager): CountryResolver {
        cachedResolver?.let { return it }
        return withContext(Dispatchers.IO) {
            cachedResolver?.let { return@withContext it }
            val loaded = try {
                val json = assets.open("countries.json").bufferedReader().use { it.readText() }
                GeoJsonCountryResolver.fromJson(json)
            } catch (_: Exception) {
                NoOpCountryResolver
            }
            cachedResolver = loaded
            loaded
        }
    }

    fun importTimeline(contentResolver: ContentResolver, assets: AssetManager, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, placesSearched = false) }
            try {
                val resolver = getCountryResolver(assets)
                val (parsed, defaultYear, stats) = withContext(Dispatchers.IO) {
                    val p = contentResolver.openInputStream(uri)?.buffered(64 * 1024)?.bufferedReader()?.use { reader ->
                        TimelineParser.parse(reader)
                    } ?: throw IllegalStateException("Could not open the selected file.")
                    val yr = p.availableYears.firstOrNull()
                    val s = if (p.trips.isEmpty() && p.visits.isEmpty()) null else {
                        WrappedStatsCalculator.calculate(p, yr, resolver)
                    }
                    Triple(p, yr, s)
                }

                if (stats == null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "No location history found in this JSON file."
                        )
                    }
                    return@launch
                }

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = null,
                        timeline = parsed,
                        selectedYear = defaultYear,
                        stats = stats,
                        showingStory = true
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Failed to parse Timeline JSON."
                    )
                }
            }
        }
    }

    fun loadDemo(assets: AssetManager) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, placesSearched = false) }
            val resolver = getCountryResolver(assets)
            val sample = DemoTimelineData.createSample()
            val defaultYear = sample.availableYears.firstOrNull()
            val stats = withContext(Dispatchers.Default) {
                WrappedStatsCalculator.calculate(sample, defaultYear, resolver)
            }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = null,
                    timeline = sample,
                    selectedYear = defaultYear,
                    stats = stats,
                    showingStory = true
                )
            }
        }
    }

    fun discoverCoolLandmarks(assets: AssetManager) {
        val currentStats = _uiState.value.stats ?: return
        if (_uiState.value.isResolvingPlaces) return
        val candidates = currentStats.coolPlaceCandidates
        if (candidates.isEmpty()) {
            _uiState.update { it.copy(placesSearched = true) }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isResolvingPlaces = true,
                    resolveProgressText = "Scanning 0/${candidates.size} spots..."
                )
            }
            try {
                val resolver = getCountryResolver(assets)
                val hits = linkedMapOf<String, CoolPlace>()

                for ((index, candidate) in candidates.withIndex()) {
                    _uiState.update {
                        it.copy(resolveProgressText = "Scanning ${index + 1}/${candidates.size} spots...")
                    }
                    val hit = withContext(Dispatchers.IO) {
                        WikipediaLandmarkResolver.findBestLandmark(candidate.location)
                    }
                    if (hit != null) {
                        val country = resolver.resolve(hit.location)
                        val place = CoolPlace(
                            id = hit.title,
                            title = hit.title,
                            subtitle = hit.description,
                            countryName = country?.name ?: candidate.countryName,
                            countryFlag = country?.flagEmoji ?: candidate.countryFlag,
                            location = hit.location,
                            importanceScore = hit.importanceScore,
                            isLandmark = true
                        )
                        val existing = hits[hit.title]
                        if (existing == null || place.importanceScore > existing.importanceScore) {
                            hits[hit.title] = place
                        }
                        // Live update sorted top landmarks with geographic deduplication
                        val ranked = selectDiverseTopLandmarks(hits.values.toList())
                        _uiState.update { state ->
                            val s = state.stats ?: return@update state
                            state.copy(stats = s.copy(discoveredLandmarks = ranked))
                        }
                    }
                }
            } finally {
                _uiState.update {
                    it.copy(
                        isResolvingPlaces = false,
                        resolveProgressText = null,
                        placesSearched = true
                    )
                }
            }
        }
    }

    /**
     * Picks up to 6 iconic landmarks ordered by Wikipedia article importance,
     * ensuring at most 1 landmark within 2 km and at most 2 per country for variety.
     */
    private fun selectDiverseTopLandmarks(all: List<CoolPlace>): List<CoolPlace> {
        val sorted = all.sortedByDescending { it.importanceScore }
        val picked = mutableListOf<CoolPlace>()
        val countryCounts = mutableMapOf<String, Int>()

        for (place in sorted) {
            val key = place.countryName ?: "unknown"
            if ((countryCounts[key] ?: 0) >= 2) continue
            if (picked.any { TimelineParser.haversineMeters(it.location, place.location) < 2_000.0 }) continue
            picked.add(place)
            countryCounts[key] = (countryCounts[key] ?: 0) + 1
            if (picked.size >= 6) break
        }
        return picked
    }

    fun selectYear(year: Int?, assets: AssetManager) {
        val timeline = _uiState.value.timeline ?: return
        viewModelScope.launch {
            val resolver = getCountryResolver(assets)
            val stats = withContext(Dispatchers.Default) {
                WrappedStatsCalculator.calculate(timeline, year, resolver)
            }
            _uiState.update {
                it.copy(
                    selectedYear = year,
                    stats = stats,
                    placesSearched = false
                )
            }
        }
    }

    fun openStory() {
        if (_uiState.value.stats != null) {
            _uiState.update { it.copy(showingStory = true) }
        }
    }

    fun closeStory() {
        _uiState.update { it.copy(showingStory = false) }
    }
}
