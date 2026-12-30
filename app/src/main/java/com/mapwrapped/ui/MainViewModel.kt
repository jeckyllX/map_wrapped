package com.mapwrapped.ui

import android.content.ContentResolver
import android.content.res.AssetManager
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mapwrapped.data.CountryResolver
import com.mapwrapped.data.DemoTimelineData
import com.mapwrapped.data.GeoJsonCountryResolver
import com.mapwrapped.data.NominatimPlaceResolver
import com.mapwrapped.data.NoOpCountryResolver
import com.mapwrapped.data.ParsedTimeline
import com.mapwrapped.data.TimelineParser
import com.mapwrapped.data.WrappedStats
import com.mapwrapped.data.WrappedStatsCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MapWrappedUiState(
    val isLoading: Boolean = false,
    val isResolvingPlaces: Boolean = false,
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
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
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
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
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

    fun resolveCoolPlaceNames() {
        val currentStats = _uiState.value.stats ?: return
        if (_uiState.value.isResolvingPlaces) return
        val unresolved = currentStats.coolPlaces.filter { !it.isResolved && it.location != null }
        if (unresolved.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isResolvingPlaces = true) }
            try {
                for (place in unresolved) {
                    val point = place.location ?: continue
                    val resolved = withContext(Dispatchers.IO) {
                        NominatimPlaceResolver.reverseGeocode(point)
                    }
                    if (resolved != null) {
                        _uiState.update { state ->
                            val s = state.stats ?: return@update state
                            val updatedPlaces = s.coolPlaces.map { p ->
                                if (p.id == place.id) {
                                    p.copy(
                                        label = resolved.title,
                                        subtitle = resolved.subtitle,
                                        isResolved = true
                                    )
                                } else {
                                    p
                                }
                            }
                            state.copy(stats = s.copy(coolPlaces = updatedPlaces))
                        }
                    }
                    // Respect OpenStreetMap Nominatim's 1 request/second usage policy
                    delay(1_100L)
                }
            } finally {
                _uiState.update { it.copy(isResolvingPlaces = false) }
            }
        }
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
                    stats = stats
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
