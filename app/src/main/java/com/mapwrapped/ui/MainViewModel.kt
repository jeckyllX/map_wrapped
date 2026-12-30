package com.mapwrapped.ui

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mapwrapped.data.DemoTimelineData
import com.mapwrapped.data.ParsedTimeline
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
    val showingStory: Boolean = false
)

class MainViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(MapWrappedUiState())
    val uiState: StateFlow<MapWrappedUiState> = _uiState.asStateFlow()

    fun importTimeline(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val parsed = withContext(Dispatchers.IO) {
                    val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: throw IllegalStateException("Could not open the selected file.")
                    com.mapwrapped.data.TimelineParser.parse(text)
                }

                if (parsed.trips.isEmpty() && parsed.visits.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "No trips or visits found in this JSON file."
                        )
                    }
                    return@launch
                }

                val defaultYear = parsed.availableYears.firstOrNull()
                val stats = WrappedStatsCalculator.calculate(parsed, defaultYear)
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

    fun loadDemo() {
        val sample = DemoTimelineData.createSample()
        val defaultYear = sample.availableYears.firstOrNull()
        val stats = WrappedStatsCalculator.calculate(sample, defaultYear)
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

    fun selectYear(year: Int?) {
        val timeline = _uiState.value.timeline ?: return
        val stats = WrappedStatsCalculator.calculate(timeline, year)
        _uiState.update {
            it.copy(
                selectedYear = year,
                stats = stats
            )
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

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
