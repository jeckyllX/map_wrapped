package com.mapwrapped.ui

import android.content.ContentResolver
import android.content.res.AssetManager
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mapwrapped.data.CityResolver
import com.mapwrapped.data.CountryResolver
import com.mapwrapped.data.DemoTimelineData
import com.mapwrapped.data.GeoJsonCityResolver
import com.mapwrapped.data.GeoJsonCountryResolver
import com.mapwrapped.data.NoOpCityResolver
import com.mapwrapped.data.NoOpCountryResolver
import com.mapwrapped.data.ParsedTimeline
import com.mapwrapped.data.TimelineParser
import com.mapwrapped.data.WorldMapOutline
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
    val errorMessage: String? = null,
    val timeline: ParsedTimeline? = null,
    val selectedYear: Int? = null,
    val stats: WrappedStats? = null,
    val worldMap: WorldMapOutline = WorldMapOutline.Empty,
    val showingStory: Boolean = false
)

class MainViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(MapWrappedUiState())
    val uiState: StateFlow<MapWrappedUiState> = _uiState.asStateFlow()

    @Volatile
    private var cachedCountryResolver: CountryResolver? = null

    @Volatile
    private var cachedCityResolver: CityResolver? = null

    @Volatile
    private var cachedWorldMap: WorldMapOutline? = null

    private suspend fun getGeoData(assets: AssetManager): Triple<CountryResolver, CityResolver, WorldMapOutline> {
        val c1 = cachedCountryResolver
        val c2 = cachedCityResolver
        val m = cachedWorldMap
        if (c1 != null && c2 != null && m != null) return Triple(c1, c2, m)

        return withContext(Dispatchers.IO) {
            val countriesJson by lazy {
                try {
                    assets.open("countries.json").bufferedReader().use { it.readText() }
                } catch (_: Exception) {
                    ""
                }
            }

            val countryRes = cachedCountryResolver ?: try {
                if (countriesJson.isNotEmpty()) GeoJsonCountryResolver.fromJson(countriesJson) else NoOpCountryResolver
            } catch (_: Exception) {
                NoOpCountryResolver
            }.also { cachedCountryResolver = it }

            val worldMap = cachedWorldMap ?: try {
                if (countriesJson.isNotEmpty()) WorldMapOutline.fromCountriesJson(countriesJson) else WorldMapOutline.Empty
            } catch (_: Exception) {
                WorldMapOutline.Empty
            }.also { cachedWorldMap = it }

            val cityRes = cachedCityResolver ?: try {
                val json = assets.open("cities.json").bufferedReader().use { it.readText() }
                GeoJsonCityResolver.fromJson(json)
            } catch (_: Exception) {
                NoOpCityResolver
            }.also { cachedCityResolver = it }

            Triple(countryRes, cityRes, worldMap)
        }
    }

    fun importTimeline(contentResolver: ContentResolver, assets: AssetManager, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val (countryRes, cityRes, worldMap) = getGeoData(assets)
                val (parsed, defaultYear, stats) = withContext(Dispatchers.IO) {
                    val p = contentResolver.openInputStream(uri)?.buffered(64 * 1024)?.bufferedReader()?.use { reader ->
                        TimelineParser.parse(reader)
                    } ?: throw IllegalStateException("Could not open the selected file.")
                    val yr = p.availableYears.firstOrNull()
                    val s = if (p.trips.isEmpty() && p.visits.isEmpty()) null else {
                        WrappedStatsCalculator.calculate(p, yr, countryRes, cityRes)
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
                        worldMap = worldMap,
                        showingStory = true
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Failed to read Timeline file."
                    )
                }
            }
        }
    }

    fun loadDemo(assets: AssetManager) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val (countryRes, cityRes, worldMap) = getGeoData(assets)
            val sample = DemoTimelineData.createSample()
            val defaultYear = sample.availableYears.firstOrNull()
            val stats = withContext(Dispatchers.Default) {
                WrappedStatsCalculator.calculate(sample, defaultYear, countryRes, cityRes)
            }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = null,
                    timeline = sample,
                    selectedYear = defaultYear,
                    stats = stats,
                    worldMap = worldMap,
                    showingStory = true
                )
            }
        }
    }

    fun selectYear(year: Int?, assets: AssetManager) {
        val timeline = _uiState.value.timeline ?: return
        viewModelScope.launch {
            val (countryRes, cityRes, worldMap) = getGeoData(assets)
            val stats = withContext(Dispatchers.Default) {
                WrappedStatsCalculator.calculate(timeline, year, countryRes, cityRes)
            }
            _uiState.update {
                it.copy(
                    selectedYear = year,
                    stats = stats,
                    worldMap = worldMap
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
