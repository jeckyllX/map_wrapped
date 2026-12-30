package com.mapwrapped.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mapwrapped.data.WrappedStats
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val STORY_PAGE_COUNT = 8

@Composable
fun WrappedStoryScreen(
    stats: WrappedStats,
    isResolvingPlaces: Boolean,
    resolveProgressText: String?,
    placesSearched: Boolean,
    onRevealPlaceNames: () -> Unit,
    onClose: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { STORY_PAGE_COUNT })
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun shareSummary() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, stats.toShareSummary())
        }
        context.startActivity(Intent.createChooser(intent, "Share your Map Wrapped"))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val isActive = pagerState.currentPage == page
            when (page) {
                0 -> IntroSlide(stats)
                1 -> DistanceSlide(stats, isActive)
                2 -> CountriesSlide(stats)
                3 -> TransportModesSlide(stats, isActive)
                4 -> LongestTripSlide(stats)
                5 -> CoolPlacesSlide(stats, isResolvingPlaces, resolveProgressText, placesSearched, onRevealPlaceNames)
                6 -> PoweredByYouSlide(stats, isActive)
                else -> PersonaShareSlide(stats, onShare = ::shareSummary, onDone = onClose)
            }
        }

        // Invisible left/right tap zones for story navigation
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 80.dp, bottom = 100.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(0.32f)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (pagerState.currentPage > 0) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                        }
                    }
            )
            Spacer(modifier = Modifier.weight(0.36f))
            Box(
                modifier = Modifier
                    .weight(0.32f)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (pagerState.currentPage < STORY_PAGE_COUNT - 1) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        }
                    }
            )
        }

        // Top story progress bar & close button
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .systemBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                repeat(STORY_PAGE_COUNT) { index ->
                    val target = if (index <= pagerState.currentPage) 1f else 0f
                    val fill by animateFloatAsState(
                        targetValue = target,
                        animationSpec = tween(durationMillis = 300),
                        label = "progress_$index"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.25f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fill)
                                .background(Color.White)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MAP WRAPPED ${stats.periodLabel.uppercase()}",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp
                )
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun SlideContainer(
    colors: List<Color>,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(colors))
            .systemBarsPadding()
            .padding(horizontal = 28.dp, vertical = 72.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        content()
    }
}

@Composable
private fun IntroSlide(stats: WrappedStats) {
    SlideContainer(
        colors = listOf(Color(0xFF1DB954), Color(0xFF0A4D68), Color(0xFF09090D))
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text("🌍", fontSize = 68.sp)
            Text(
                text = "Your ${stats.periodLabel}\nMap Wrapped",
                color = Color.White,
                fontSize = 42.sp,
                lineHeight = 46.sp,
                fontWeight = FontWeight.Black
            )
            val subtitle = if (stats.totalCountriesCount > 0) {
                "${stats.totalCountriesCount} countries across ${stats.totalContinentsCount} continents, all in one story."
            } else {
                "Every kilometer you traveled, distilled into one story."
            }
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 19.sp,
                lineHeight = 26.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Tap right or swipe to explore →",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun DistanceSlide(stats: WrappedStats, isActive: Boolean) {
    val animatedDistance by animateFloatAsState(
        targetValue = if (isActive) stats.totalDistanceKm.toFloat() else 0f,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "distance_counter"
    )

    SlideContainer(
        colors = listOf(Color(0xFFFF4D8D), Color(0xFF7B2CBF), Color(0xFF120822))
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                text = "TOTAL DISTANCE",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            Text(
                text = "%,.0f km".format(Locale.US, animatedDistance),
                color = Color.White,
                fontSize = 54.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "That's ${"%.1f".format(Locale.US, stats.earthCircumferencePercent)}% of the way around Earth.",
                color = Color(0xFFFFE5F0),
                fontSize = 21.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MiniStatPill(label = "MOVING", value = "${"%.0f".format(Locale.US, stats.totalMovingHours)} hrs")
                MiniStatPill(label = "ACTIVE DAYS", value = stats.activeDaysCount.toString())
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CountriesSlide(stats: WrappedStats) {
    SlideContainer(
        colors = listOf(Color(0xFF0096C7), Color(0xFF1B4332), Color(0xFF081C15))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "COUNTRIES BY CONTINENT",
                color = Color.White.copy(alpha = 0.82f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            if (stats.totalCountriesCount > 0) {
                Text(
                    text = "${stats.totalCountriesCount} ${if (stats.totalCountriesCount == 1) "country" else "countries"} across ${stats.totalContinentsCount} ${if (stats.totalContinentsCount == 1) "continent" else "continents"}.",
                    color = Color.White,
                    fontSize = 28.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Black
                )

                stats.countriesByContinent.forEach { group ->
                    Surface(
                        color = Color.White.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = group.continent,
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = group.countries.size.toString(),
                                    color = Color(0xFF95D5B2),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                group.countries.forEach { country ->
                                    Surface(
                                        color = Color.White.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(
                                            text = "${country.flagEmoji} ${country.name}",
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "No country coordinates found for this period.",
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun TransportModesSlide(stats: WrappedStats, isActive: Boolean) {
    SlideContainer(
        colors = listOf(Color(0xFF00B4D8), Color(0xFF023E8A), Color(0xFF071124))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "HOW YOU MOVED",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            val top = stats.topMode
            if (top != null) {
                Text(
                    text = "${top.category.emoji} ${top.category.displayName} led the way.",
                    color = Color.White,
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Black
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            stats.modeBreakdowns.take(5).forEach { mode ->
                val barFraction by animateFloatAsState(
                    targetValue = if (isActive) (mode.sharePercent / 100f).coerceIn(0.04f, 1f) else 0f,
                    animationSpec = tween(750, easing = FastOutSlowInEasing),
                    label = "mode_${mode.category.name}"
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${mode.category.emoji} ${mode.category.displayName}",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "${"%.0f".format(Locale.US, mode.distanceKm)} km • ${mode.sharePercent.toInt()}%",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 14.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(barFraction)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF90E0EF))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LongestTripSlide(stats: WrappedStats) {
    val longest = stats.longestTrip
    val formatter = remember { DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH) }

    SlideContainer(
        colors = listOf(Color(0xFFFF7B00), Color(0xFF9D0208), Color(0xFF1A0507))
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                text = "LONGEST SINGLE TRIP",
                color = Color.White.copy(alpha = 0.82f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            if (longest != null) {
                Text(longest.category.emoji, fontSize = 62.sp)
                Text(
                    text = "%,.0f km".format(Locale.US, longest.distanceKm),
                    color = Color.White,
                    fontSize = 52.sp,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "${longest.category.displayName} on ${longest.startTime.format(formatter)}",
                    color = Color(0xFFFFE8D6),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
                MiniStatPill(
                    label = "DURATION",
                    value = formatDuration(longest.durationMinutes)
                )
            } else {
                Text(
                    text = "No trips recorded in this period.",
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun CoolPlacesSlide(
    stats: WrappedStats,
    isResolvingPlaces: Boolean,
    resolveProgressText: String?,
    placesSearched: Boolean,
    onRevealPlaceNames: () -> Unit
) {
    val landmarks = stats.discoveredLandmarks

    SlideContainer(
        colors = listOf(Color(0xFF3A0CA3), Color(0xFF1F1638), Color(0xFF0A0912))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "COOL PLACES",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            Text(
                text = if (landmarks.isNotEmpty()) {
                    "Iconic spots you explored."
                } else {
                    "Find the iconic landmarks you visited."
                },
                color = Color.White,
                fontSize = 27.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Black
            )

            if (stats.coolPlaceCandidates.isNotEmpty() && (!placesSearched || isResolvingPlaces)) {
                Button(
                    onClick = onRevealPlaceNames,
                    enabled = !isResolvingPlaces,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White.copy(alpha = 0.16f),
                        contentColor = Color.White
                    )
                ) {
                    if (isResolvingPlaces) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(end = 8.dp).height(16.dp).width(16.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Text(
                            resolveProgressText ?: "Scanning landmarks...",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.width(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Discover landmarks (Wikipedia)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (landmarks.isEmpty() && !isResolvingPlaces) {
                Surface(
                    color = Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (placesSearched) {
                            "No notable Wikipedia landmarks matched your daytime stops for this period."
                        } else {
                            "Tap the button above to scan ${stats.coolPlaceCandidates.size} diverse daytime stops across your countries and surface real museums, monuments, parks, and beaches—skipping suburbs and home."
                        },
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            landmarks.forEachIndexed { index, place ->
                Surface(
                    color = Color.White.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = place.countryFlag ?: "#${index + 1}",
                            fontSize = 22.sp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = place.title,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = place.subtitle,
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PoweredByYouSlide(stats: WrappedStats, isActive: Boolean) {
    val hp = stats.humanPowered
    val animatedKm by animateFloatAsState(
        targetValue = if (isActive) hp.totalKm.toFloat() else 0f,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "human_km"
    )

    SlideContainer(
        colors = listOf(Color(0xFF06D6A0), Color(0xFF0B525B), Color(0xFF081C15))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "POWERED BY YOU",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            Text(
                text = "%,.0f km".format(Locale.US, animatedKm),
                color = Color.White,
                fontSize = 52.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "Pure human power — about ${"%.1f".format(Locale.US, hp.marathonsEquivalent)} marathons.",
                color = Color(0xFFD8F3DC),
                fontSize = 19.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniStatPill(label = "🚴 CYCLING", value = "${"%,.0f".format(Locale.US, hp.cyclingKm)} km")
                MiniStatPill(label = "🚶 WALKING", value = "${"%,.0f".format(Locale.US, hp.walkingKm)} km")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (hp.runningKm > 0.5) {
                    MiniStatPill(label = "🏃 RUNNING", value = "${"%,.0f".format(Locale.US, hp.runningKm)} km")
                }
                MiniStatPill(label = "🔥 BEST STREAK", value = "${stats.longestStreakDays} days")
            }
        }
    }
}

@Composable
private fun PersonaShareSlide(
    stats: WrappedStats,
    onShare: () -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current

    SlideContainer(
        colors = listOf(Color(0xFF1DB954), Color(0xFF09090D), Color(0xFF1A0B2E))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "YOUR TRAVEL PERSONA",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            Text(text = stats.persona.emoji, fontSize = 72.sp)
            Text(
                text = stats.persona.title,
                color = Color.White,
                fontSize = 36.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center
            )
            Text(
                text = stats.persona.tagline,
                color = Color(0xFFD8D8E6),
                fontSize = 17.sp,
                lineHeight = 24.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = onShare,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(27.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFF09090D)
                )
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Share My Wrapped", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }

            Button(
                onClick = onDone,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(25.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White.copy(alpha = 0.14f),
                    contentColor = Color.White
                )
            ) {
                Text("Back to Home", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }

            Text(
                text = "github.com/jeckyllX/map_wrapped",
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 10.sp,
                modifier = Modifier
                    .clickable {
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/jeckyllX/map_wrapped")
                        )
                        context.startActivity(intent)
                    }
                    .padding(top = 2.dp)
            )
        }
    }
}

@Composable
private fun MiniStatPill(label: String, value: String) {
    Surface(
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
            Text(
                text = value,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}

private fun formatDuration(minutes: Long): String {
    val hrs = minutes / 60
    val mins = minutes % 60
    return if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
}
