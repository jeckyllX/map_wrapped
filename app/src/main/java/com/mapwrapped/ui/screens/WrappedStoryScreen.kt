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
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mapwrapped.data.WrappedStats
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val STORY_PAGE_COUNT = 8

// Editorial matte palette — distinct per slide, no generic neon gradients
private val InkDark = Color(0xFF121316)
private val PaperCream = Color(0xFFF4F1EA)
private val ForestDeep = Color(0xFF0E2921)
private val SlateNight = Color(0xFF111824)
private val EspressoDark = Color(0xFF1B1715)
private val RustDeep = Color(0xFF431810)
private val PineDeep = Color(0xFF142E27)
private val MintAccent = Color(0xFF34D399)
private val SandAccent = Color(0xFFE6C79C)
private val CoralAccent = Color(0xFFF28B66)

@Composable
fun WrappedStoryScreen(
    stats: WrappedStats,
    onClose: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { STORY_PAGE_COUNT })
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Slide 2 (Countries) uses a light cream paper theme, so top chrome flips to dark ink
    val isLightSlide = pagerState.currentPage == 2
    val chromeFg = if (isLightSlide) InkDark else Color.White

    fun shareSummary() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, stats.toShareSummary())
        }
        context.startActivity(Intent.createChooser(intent, "Share Map Wrapped"))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val isActive = pagerState.currentPage == page
            when (page) {
                0 -> CoverSlide(stats)
                1 -> DistanceSlide(stats, isActive)
                2 -> CountriesSlide(stats)
                3 -> CitiesSlide(stats)
                4 -> ModesSlide(stats, isActive)
                5 -> LongestLegSlide(stats)
                6 -> HumanPoweredSlide(stats, isActive)
                else -> RecapPosterSlide(stats, onShare = ::shareSummary, onDone = onClose)
            }
        }

        // Left / right tap zones for story navigation
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 84.dp, bottom = 110.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(0.30f)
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
            Spacer(modifier = Modifier.weight(0.40f))
            Box(
                modifier = Modifier
                    .weight(0.30f)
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

        // Story progress bar + header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .systemBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                repeat(STORY_PAGE_COUNT) { index ->
                    val target = if (index <= pagerState.currentPage) 1f else 0f
                    val fill by animateFloatAsState(
                        targetValue = target,
                        animationSpec = tween(durationMillis = 260),
                        label = "bar_$index"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(chromeFg.copy(alpha = 0.22f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fill)
                                .background(chromeFg)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Map Wrapped · ${stats.periodLabel}",
                    color = chromeFg.copy(alpha = 0.78f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = chromeFg
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorialSlide(
    backgroundColor: Color,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .systemBarsPadding()
            .padding(horizontal = 28.dp, vertical = 76.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        content()
    }
}

@Composable
private fun CoverSlide(stats: WrappedStats) {
    EditorialSlide(backgroundColor = InkDark) {
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Text(
                text = stats.periodLabel,
                color = PaperCream,
                fontSize = 76.sp,
                lineHeight = 76.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-3).sp
            )
            HorizontalDivider(
                modifier = Modifier.width(48.dp),
                thickness = 2.dp,
                color = MintAccent
            )
            val headline = buildList {
                if (stats.totalCountriesCount > 0) {
                    add("${stats.totalCountriesCount} ${if (stats.totalCountriesCount == 1) "country" else "countries"}")
                }
                if (stats.cities.isNotEmpty()) {
                    add("${stats.cities.size} ${if (stats.cities.size == 1) "city" else "cities"}")
                }
                add("${"%,.0f".format(Locale.US, stats.totalDistanceKm)} km")
            }.joinToString(" · ")

            Text(
                text = headline,
                color = Color(0xFFB5B9C4),
                fontSize = 18.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Normal
            )
        }
    }
}

@Composable
private fun DistanceSlide(stats: WrappedStats, isActive: Boolean) {
    val animatedDistance by animateFloatAsState(
        targetValue = if (isActive) stats.totalDistanceKm.toFloat() else 0f,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "distance"
    )

    EditorialSlide(backgroundColor = ForestDeep) {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text(
                text = "Distance",
                color = MintAccent,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "%,.0f km".format(Locale.US, animatedDistance),
                color = PaperCream,
                fontSize = 54.sp,
                lineHeight = 56.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1.5).sp
            )
            val earthLine = if (stats.earthCircumferenceRatio >= 1.0) {
                "${"%.1f".format(Locale.US, stats.earthCircumferenceRatio)}× around the Earth."
            } else {
                "${"%.0f".format(Locale.US, stats.earthCircumferenceRatio * 100)}% of the way around the Earth."
            }
            Text(
                text = earthLine,
                color = PaperCream.copy(alpha = 0.8f),
                fontSize = 20.sp,
                lineHeight = 28.sp
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(32.dp)
            ) {
                CleanMetric(
                    value = "${"%.0f".format(Locale.US, stats.totalMovingHours)} hrs",
                    label = "On the move",
                    valueColor = PaperCream,
                    labelColor = PaperCream.copy(alpha = 0.62f)
                )
                CleanMetric(
                    value = "${stats.activeDaysCount}",
                    label = "Active days",
                    valueColor = PaperCream,
                    labelColor = PaperCream.copy(alpha = 0.62f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CountriesSlide(stats: WrappedStats) {
    EditorialSlide(backgroundColor = PaperCream) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Countries",
                    color = Color(0xFF5A5D66),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (stats.totalCountriesCount > 0) {
                        "${stats.totalCountriesCount} across ${stats.totalContinentsCount} ${if (stats.totalContinentsCount == 1) "continent" else "continents"}"
                    } else {
                        "No countries recorded"
                    },
                    color = InkDark,
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.8).sp
                )
            }

            stats.countriesByContinent.forEach { group ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(color = InkDark.copy(alpha = 0.12f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = group.continent,
                            color = Color(0xFF5A5D66),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = group.countries.size.toString(),
                            color = InkDark,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        group.countries.forEach { country ->
                            Surface(
                                color = InkDark.copy(alpha = 0.06f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "${country.flagEmoji} ${country.name}",
                                    color = InkDark,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CitiesSlide(stats: WrappedStats) {
    EditorialSlide(backgroundColor = SlateNight) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Cities",
                color = SandAccent,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (stats.cities.isNotEmpty()) {
                    "${stats.cities.size} places away from home"
                } else {
                    "Mostly stayed local"
                },
                color = PaperCream,
                fontSize = 30.sp,
                lineHeight = 35.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.6).sp
            )

            Spacer(modifier = Modifier.height(6.dp))

            stats.cities.take(10).forEachIndexed { index, city ->
                if (index > 0) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = city.flagEmoji,
                            fontSize = 18.sp
                        )
                        Text(
                            text = city.name,
                            color = PaperCream,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (city.daysCount == 1) "1 day" else "${city.daysCount} days",
                        color = PaperCream.copy(alpha = 0.55f),
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ModesSlide(stats: WrappedStats, isActive: Boolean) {
    EditorialSlide(backgroundColor = EspressoDark) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = "How you got around",
                color = SandAccent,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            stats.topMode?.let { top ->
                Text(
                    text = "${top.category.displayName} made up ${top.sharePercent.toInt()}% of your distance.",
                    color = PaperCream,
                    fontSize = 28.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            stats.modeBreakdowns.take(6).forEach { mode ->
                val barFraction by animateFloatAsState(
                    targetValue = if (isActive) (mode.sharePercent / 100f).coerceIn(0.03f, 1f) else 0f,
                    animationSpec = tween(700, easing = FastOutSlowInEasing),
                    label = "mode_${mode.category.name}"
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = mode.category.displayName,
                            color = PaperCream,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "${"%,.0f".format(Locale.US, mode.distanceKm)} km",
                            color = PaperCream.copy(alpha = 0.68f),
                            fontSize = 15.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(barFraction)
                                .clip(CircleShape)
                                .background(SandAccent)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LongestLegSlide(stats: WrappedStats) {
    val longest = stats.longestTrip
    val formatter = remember { DateTimeFormatter.ofPattern("MMMM d", Locale.ENGLISH) }

    EditorialSlide(backgroundColor = RustDeep) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                text = "Longest single leg",
                color = CoralAccent,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (longest != null) {
                Text(
                    text = "%,.0f km".format(Locale.US, longest.distanceKm),
                    color = PaperCream,
                    fontSize = 54.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1.5).sp
                )
                Text(
                    text = "${longest.category.displayName} · ${longest.startTime.format(formatter)} · ${formatDuration(longest.durationMinutes)}",
                    color = PaperCream.copy(alpha = 0.78f),
                    fontSize = 18.sp,
                    lineHeight = 26.sp
                )
            } else {
                Text(
                    text = "No trips recorded.",
                    color = PaperCream,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun HumanPoweredSlide(stats: WrappedStats, isActive: Boolean) {
    val hp = stats.humanPowered
    val animatedKm by animateFloatAsState(
        targetValue = if (isActive) hp.totalKm.toFloat() else 0f,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "human_km"
    )

    EditorialSlide(backgroundColor = PineDeep) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = "On your own power",
                color = MintAccent,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "%,.0f km".format(Locale.US, animatedKm),
                color = PaperCream,
                fontSize = 54.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1.5).sp
            )
            Text(
                text = "Covered by foot and bike.",
                color = PaperCream.copy(alpha = 0.76f),
                fontSize = 19.sp
            )

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                CleanMetric(
                    value = "${"%,.0f".format(Locale.US, hp.cyclingKm)} km",
                    label = "Cycling",
                    valueColor = PaperCream,
                    labelColor = PaperCream.copy(alpha = 0.62f)
                )
                CleanMetric(
                    value = "${"%,.0f".format(Locale.US, hp.walkingKm)} km",
                    label = "Walking",
                    valueColor = PaperCream,
                    labelColor = PaperCream.copy(alpha = 0.62f)
                )
                if (hp.runningKm > 0.5) {
                    CleanMetric(
                        value = "${"%,.0f".format(Locale.US, hp.runningKm)} km",
                        label = "Running",
                        valueColor = PaperCream,
                        labelColor = PaperCream.copy(alpha = 0.62f)
                    )
                }
            }

            if (stats.longestStreakDays > 1) {
                CleanMetric(
                    value = "${stats.longestStreakDays} days",
                    label = "Longest active streak",
                    valueColor = MintAccent,
                    labelColor = PaperCream.copy(alpha = 0.62f)
                )
            }
        }
    }
}

@Composable
private fun RecapPosterSlide(
    stats: WrappedStats,
    onShare: () -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current

    EditorialSlide(backgroundColor = InkDark) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Editorial cream poster card
            Surface(
                color = PaperCream,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "MAP WRAPPED",
                            color = Color(0xFF5A5D66),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp
                        )
                        Text(
                            text = stats.periodLabel,
                            color = InkDark,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = stats.persona.title,
                        color = InkDark,
                        fontSize = 30.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.6).sp
                    )
                    Text(
                        text = stats.persona.tagline,
                        color = Color(0xFF454852),
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )

                    HorizontalDivider(color = InkDark.copy(alpha = 0.12f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        CleanMetric(
                            value = "%,.0f km".format(Locale.US, stats.totalDistanceKm),
                            label = "Distance",
                            valueColor = InkDark,
                            labelColor = Color(0xFF5A5D66)
                        )
                        CleanMetric(
                            value = "${stats.totalCountriesCount}",
                            label = "Countries",
                            valueColor = InkDark,
                            labelColor = Color(0xFF5A5D66)
                        )
                        CleanMetric(
                            value = "${"%,.0f".format(Locale.US, stats.humanPowered.totalKm)} km",
                            label = "Foot & bike",
                            valueColor = InkDark,
                            labelColor = Color(0xFF5A5D66)
                        )
                    }

                    if (stats.cities.isNotEmpty()) {
                        Text(
                            text = stats.cities.take(6).joinToString(" · ") { it.name },
                            color = Color(0xFF454852),
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = "github.com/jeckyllX/map_wrapped",
                        color = Color(0xFF7A7E8A),
                        fontSize = 10.sp,
                        modifier = Modifier.clickable {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/jeckyllX/map_wrapped"))
                            )
                        }
                    )
                }
            }

            Button(
                onClick = onShare,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PaperCream,
                    contentColor = InkDark
                )
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Share", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }

            Button(
                onClick = onDone,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White.copy(alpha = 0.10f),
                    contentColor = PaperCream
                )
            ) {
                Text("Done", fontWeight = FontWeight.Medium, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun CleanMetric(
    value: String,
    label: String,
    valueColor: Color,
    labelColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = value,
            color = valueColor,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            color = labelColor,
            fontSize = 12.sp
        )
    }
}

private fun formatDuration(minutes: Long): String {
    val hrs = minutes / 60
    val mins = minutes % 60
    return if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
}
