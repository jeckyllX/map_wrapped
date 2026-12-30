package com.mapwrapped

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mapwrapped.ui.MainViewModel
import com.mapwrapped.ui.screens.HomeImportScreen
import com.mapwrapped.ui.screens.WrappedStoryScreen
import com.mapwrapped.ui.theme.MapWrappedTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MapWrappedTheme {
                val viewModel: MainViewModel = viewModel()
                val uiState by viewModel.uiState.collectAsState()

                val filePicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        viewModel.importTimeline(contentResolver, assets, uri)
                    }
                }

                val currentStats = uiState.stats
                if (uiState.showingStory && currentStats != null) {
                    WrappedStoryScreen(
                        stats = currentStats,
                        isResolvingPlaces = uiState.isResolvingPlaces,
                        resolveProgressText = uiState.resolveProgressText,
                        placesSearched = uiState.placesSearched,
                        onRevealPlaceNames = { viewModel.discoverCoolLandmarks(assets) },
                        onClose = { viewModel.closeStory() }
                    )
                } else {
                    HomeImportScreen(
                        uiState = uiState,
                        onImportClick = {
                            filePicker.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        onDemoClick = { viewModel.loadDemo(assets) },
                        onSelectYear = { viewModel.selectYear(it, assets) },
                        onOpenStory = { viewModel.openStory() }
                    )
                }
            }
        }
    }
}
