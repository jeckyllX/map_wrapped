package com.mapwrapped.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mapwrapped.data.FlightRoute
import com.mapwrapped.data.WorldMapOutline
import com.mapwrapped.data.WrappedStats
import com.mapwrapped.ui.SlideImageExporter
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val STORY_PAGE_COUNT = 8

private val InkDark = Color(0xFF121316)
private val PaperCream = Color(0xFFF4F1EA)
private val ForestDeep = Color(0xFF0E2921)
private val OceanNight = Color(0xFF0A1624)
private val SlateNight = Color(0xFF111824)
private val EspressoDark = Color(0xFF1B1715)
private val PineDeep = Color(0xFF142E27)
private val MintAccent = Color(0xFF34D399)
private val SkyAccent = Color(0xFF60A5FA)
private val SandAccent = Color(0xFFE6C79C)
private val CoralAccent = Color(0xFFF28B66)

@Composable
fun WrappedStoryScreen(
    stats: WrappedStats,
    worldMap: WorldMapOutline,
    onClose: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { STORY_PAGE_COUNT })
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val isLightSlide = pagerState.currentPage == 3
    val chromeFg = if (isLightSlide) InkDark else Color.White

    fun shareCurrentSlideImage() {
        SlideImageExporter.shareSlideImage(context, stats, worldMap, pagerState.currentPage)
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
                2 -> FlightMapSlide(stats, worldMap)
                3 -> CountriesSlide(stats)
                4 -> CitiesSlide(stats)
                5 -> ModesSlide(stats, isActive)
                6 -> HumanPowerSlide(stats, isActive)
                else -> RecapPosterSlide(stats, onShare = ::shareCurrentSlideImage, onDone = onClose)
            }
        }

        // Left / right tap zones
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 84.dp, bottom = 110.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(0.28f)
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
            Spacer(modifier = Modifier.weight(0.44f))
            Box(
                modifier = Modifier
                    .weight(0.28f)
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

        // Top progress bar + header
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
                    text = stats.periodLabel,
                    color = chromeFg.copy(alpha = 0.72f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = ::shareCurrentSlideImage) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = "Share slide image",
                            tint = chromeFg
                        )
                    }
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
}

@Composable
private fun CoverSlide(stats: WrappedStats) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(InkDark)
    ) {
        // Subtle architectural contour rings filling the frame
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.82f, size.height * 0.24f)
            for (r in 1..6) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.045f),
                    radius = r * size.width * 0.22f,
                    center = center,
                    style = Stroke(width = 2f)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 28.dp, vertical = 84.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Text(
                    text = "Map Wrapped",
                    color = MintAccent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp
                )
                Text(
                    text = stats.periodLabel,
                    color = PaperCream,
                    fontSize = 96.sp,
                    lineHeight = 92.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-4).sp
                )
                Text(
                    text = stats.persona.title,
                    color = PaperCream.copy(alpha = 0.82f),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    CleanMetric(
                        value = "%,.0f".format(Locale.US, stats.totalDistanceKm),
                        label = "km",
                        valueColor = PaperCream,
                        labelColor = Color(0xFF9EA6B8)
                    )
                    CleanMetric(
                        value = "${stats.totalCountriesCount}",
                        label = "countries",
                        valueColor = PaperCream,
                        labelColor = Color(0xFF9EA6B8)
                    )
                    CleanMetric(
                        value = "${stats.cities.size}",
                        label = "cities",
                        valueColor = PaperCream,
                        labelColor = Color(0xFF9EA6B8)
                    )
                }
            }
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ForestDeep)
    ) {
        // Orbit ring graphic proportional to Earth circumference ratio
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.42f)
            val baseR = size.width * 0.42f
            drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = baseR,
                center = center,
                style = Stroke(width = 3f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.04f),
                radius = baseR * 1.28f,
                center = center,
                style = Stroke(width = 2f)
            )
            val sweep = (stats.earthCircumferenceRatio.coerceIn(0.05, 1.0) * 360.0).toFloat()
            drawArc(
                color = MintAccent.copy(alpha = 0.25f),
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(center.x - baseR, center.y - baseR),
                size = androidx.compose.ui.geometry.Size(baseR * 2, baseR * 2),
                style = Stroke(width = 10f, cap = StrokeCap.Round)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 28.dp, vertical = 84.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Distance",
                    color = MintAccent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "%,.0f km".format(Locale.US, animatedDistance),
                    color = PaperCream,
                    fontSize = 60.sp,
                    lineHeight = 62.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-2).sp
                )
                val earthLine = if (stats.earthCircumferenceRatio >= 1.0) {
                    "${"%.1f".format(Locale.US, stats.earthCircumferenceRatio)}× around the Earth"
                } else {
                    "${"%.0f".format(Locale.US, stats.earthCircumferenceRatio * 100)}% around the Earth"
                }
                Text(
                    text = earthLine,
                    color = PaperCream.copy(alpha = 0.8f),
                    fontSize = 21.sp
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    CleanMetric(
                        value = "${"%.0f".format(Locale.US, stats.totalMovingHours)} hrs",
                        label = "Traveling",
                        valueColor = PaperCream,
                        labelColor = PaperCream.copy(alpha = 0.6f)
                    )
                    CleanMetric(
                        value = "${stats.activeDaysCount}",
                        label = "Days out",
                        valueColor = PaperCream,
                        labelColor = PaperCream.copy(alpha = 0.6f)
                    )
                    CleanMetric(
                        value = "${stats.longestStreakDays} d",
                        label = "Best streak",
                        valueColor = PaperCream,
                        labelColor = PaperCream.copy(alpha = 0.6f)
                    )
                }
            }
        }
    }
}

@Composable
private fun FlightMapSlide(
    stats: WrappedStats,
    worldMap: WorldMapOutline
) {
    val routes = stats.flightRoutes
    val infinite = rememberInfiniteTransition(label = "flight_anim")
    val durationMs = (max(routes.size, 1) * 1800).coerceIn(3600, 18000)
    val cycleProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "plane_progress"
    )

    val activeIdx = if (routes.isNotEmpty()) {
        min((cycleProgress * routes.size).toInt(), routes.lastIndex)
    } else {
        0
    }
    val activeRoute = routes.getOrNull(activeIdx)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OceanNight)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(top = 80.dp, bottom = 52.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Routes",
                    color = SkyAccent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (routes.isNotEmpty()) {
                        "%,.0f km in the air".format(Locale.US, stats.totalFlightKm)
                    } else {
                        "No flights recorded"
                    },
                    color = PaperCream,
                    fontSize = 34.sp,
                    lineHeight = 38.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.8).sp
                )
            }

            // Full-bleed animated world map canvas with curved flight arcs + moving airplane
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                ) {
                    drawWorldOutline(worldMap, Color(0xFF1F3652))

                    if (routes.isNotEmpty()) {
                        val total = routes.size.toFloat()
                        val scaled = cycleProgress * total
                        val current = min(scaled.toInt(), routes.lastIndex)
                        val legT = (scaled - current).coerceIn(0f, 1f)

                        routes.forEachIndexed { idx, route ->
                            val start = projectPoint(route.start.lat, route.start.lng, size.width, size.height)
                            val end = projectPoint(route.end.lat, route.end.lng, size.width, size.height)
                            val ctrl = arcControlPoint(start, end)

                            when {
                                idx < current -> {
                                    // Completed trail
                                    drawQuadraticArc(start, ctrl, end, SkyAccent.copy(alpha = 0.65f), 3.5f)
                                }
                                idx == current -> {
                                    // Active route background + glowing animated segment
                                    drawQuadraticArc(start, ctrl, end, Color.White.copy(alpha = 0.16f), 2.5f)
                                    drawPartialArc(start, ctrl, end, legT, MintAccent, 5f)
                                }
                                else -> {
                                    // Upcoming route preview
                                    drawQuadraticArc(start, ctrl, end, Color.White.copy(alpha = 0.12f), 2f)
                                }
                            }

                            // Airport dots
                            drawCircle(color = PaperCream.copy(alpha = 0.8f), radius = 5f, center = start)
                            drawCircle(color = PaperCream.copy(alpha = 0.8f), radius = 5f, center = end)
                        }

                        // Moving airplane on the active route
                        val active = routes[current]
                        val s = projectPoint(active.start.lat, active.start.lng, size.width, size.height)
                        val e = projectPoint(active.end.lat, active.end.lng, size.width, size.height)
                        val c = arcControlPoint(s, e)
                        val planePos = evalQuadratic(s, c, e, legT)
                        val tangent = evalQuadraticTangent(s, c, e, legT)
                        val angleDeg = (atan2(tangent.y, tangent.x) * 180.0 / PI).toFloat()

                        drawCircle(color = MintAccent.copy(alpha = 0.25f), radius = 26f, center = planePos)
                        drawAirplaneGlyph(planePos, angleDeg, PaperCream, 18f)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                if (activeRoute != null) {
                    val fromLabel = activeRoute.startCity ?: "Origin"
                    val toLabel = activeRoute.endCity ?: "Destination"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$fromLabel  →  $toLabel",
                            color = PaperCream,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${"%,.0f".format(Locale.US, activeRoute.distanceKm)} km",
                            color = SkyAccent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Text(
                        text = "Air routes appear here when your timeline includes flights.",
                        color = PaperCream.copy(alpha = 0.65f),
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CountriesSlide(stats: WrappedStats) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PaperCream)
            .systemBarsPadding()
            .padding(horizontal = 28.dp, vertical = 84.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Countries",
                color = Color(0xFF5A5D66),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "${stats.totalCountriesCount}",
                    color = InkDark,
                    fontSize = 76.sp,
                    lineHeight = 76.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-3).sp
                )
                Text(
                    text = "across ${stats.totalContinentsCount}\n${if (stats.totalContinentsCount == 1) "continent" else "continents"}",
                    color = Color(0xFF4B4E58),
                    fontSize = 20.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.padding(top = 24.dp)
        ) {
            stats.countriesByContinent.forEach { group ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(color = InkDark.copy(alpha = 0.14f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = group.continent,
                            color = Color(0xFF5A5D66),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = group.countries.size.toString(),
                            color = InkDark,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        group.countries.forEach { country ->
                            Surface(
                                color = InkDark.copy(alpha = 0.07f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = "${country.flagEmoji} ${country.name}",
                                    color = InkDark,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CitiesSlide(stats: WrappedStats) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateNight)
            .systemBarsPadding()
            .padding(horizontal = 28.dp, vertical = 84.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Cities",
                color = SandAccent,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (stats.cities.isNotEmpty()) {
                    "${stats.cities.size} places away from home"
                } else {
                    "Mostly stayed local"
                },
                color = PaperCream,
                fontSize = 36.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1).sp
            )
        }

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            stats.cities.take(18).forEach { city ->
                Surface(
                    color = Color.White.copy(alpha = 0.09f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(text = city.flagEmoji, fontSize = 17.sp)
                        Text(
                            text = city.name,
                            color = PaperCream,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun ModesSlide(stats: WrappedStats, isActive: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EspressoDark)
            .systemBarsPadding()
            .padding(horizontal = 28.dp, vertical = 84.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Transport",
                color = SandAccent,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            stats.topMode?.let { top ->
                Text(
                    text = "${top.category.displayName} led at ${top.sharePercent.toInt()}%",
                    color = PaperCream,
                    fontSize = 34.sp,
                    lineHeight = 38.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.8).sp
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            stats.modeBreakdowns.take(6).forEach { mode ->
                val barFraction by animateFloatAsState(
                    targetValue = if (isActive) (mode.sharePercent / 100f).coerceIn(0.03f, 1f) else 0f,
                    animationSpec = tween(700, easing = FastOutSlowInEasing),
                    label = "mode_${mode.category.name}"
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = mode.category.displayName,
                            color = PaperCream,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "${"%,.0f".format(Locale.US, mode.distanceKm)} km  ·  ${mode.sharePercent.toInt()}%",
                            color = PaperCream.copy(alpha = 0.72f),
                            fontSize = 14.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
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

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun HumanPowerSlide(stats: WrappedStats, isActive: Boolean) {
    val hp = stats.humanPowered
    val animatedKm by animateFloatAsState(
        targetValue = if (isActive) hp.totalKm.toFloat() else 0f,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "human_km"
    )
    val bikeFrac by animateFloatAsState(
        targetValue = if (isActive) (hp.bikeSharePercent / 100f).coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "bike_frac"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PineDeep)
            .systemBarsPadding()
            .padding(horizontal = 28.dp, vertical = 84.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Human power",
                color = MintAccent,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "%,.0f km".format(Locale.US, animatedKm),
                color = PaperCream,
                fontSize = 60.sp,
                lineHeight = 62.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-2).sp
            )
            Text(
                text = "Bike vs. foot relative share",
                color = PaperCream.copy(alpha = 0.7f),
                fontSize = 17.sp
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
            // Split ratio bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .clip(CircleShape)
                    .background(CoralAccent.copy(alpha = 0.85f))
            ) {
                if (bikeFrac > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(bikeFrac)
                            .background(MintAccent)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "BIKE",
                            color = MintAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp
                        )
                        Text(
                            text = "${hp.bikeSharePercent.toInt()}%",
                            color = PaperCream,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "%,.0f km".format(Locale.US, hp.bikeKm),
                            color = PaperCream.copy(alpha = 0.72f),
                            fontSize = 15.sp
                        )
                    }
                }

                Surface(
                    color = Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "FOOT",
                            color = CoralAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp
                        )
                        Text(
                            text = "${hp.footSharePercent.toInt()}%",
                            color = PaperCream,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "%,.0f km".format(Locale.US, hp.footKm),
                            color = PaperCream.copy(alpha = 0.72f),
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun RecapPosterSlide(
    stats: WrappedStats,
    onShare: () -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(InkDark)
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 80.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = PaperCream,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Map Wrapped",
                        color = Color(0xFF5A5D66),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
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
                    fontSize = 34.sp,
                    lineHeight = 38.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.8).sp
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
                        value = "%,.0f km".format(Locale.US, stats.humanPowered.totalKm),
                        label = "Human power",
                        valueColor = InkDark,
                        labelColor = Color(0xFF5A5D66)
                    )
                }

                if (stats.cities.isNotEmpty()) {
                    Text(
                        text = stats.cities.take(8).joinToString(" · ") { it.name },
                        color = Color(0xFF454852),
                        fontSize = 13.sp,
                        lineHeight = 19.sp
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

        Spacer(modifier = Modifier.height(18.dp))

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
            Text("Share image", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }

        Spacer(modifier = Modifier.height(10.dp))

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
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            color = labelColor,
            fontSize = 12.sp
        )
    }
}

// --- Map & flight arc drawing helpers ---

private fun projectPoint(lat: Double, lng: Double, width: Float, height: Float): Offset {
    // Equirectangular projection framed from -60° to +78° latitude
    val x = ((lng.toFloat() + 180f) / 360f) * width
    val clampedLat = lat.toFloat().coerceIn(-60f, 78f)
    val y = ((78f - clampedLat) / 138f) * height
    return Offset(x, y)
}

private fun arcControlPoint(start: Offset, end: Offset): Offset {
    val midX = (start.x + end.x) / 2f
    val midY = (start.y + end.y) / 2f
    val dist = hypot(end.x - start.x, end.y - start.y)
    return Offset(midX, midY - min(dist * 0.28f, 160f))
}

private fun evalQuadratic(p0: Offset, p1: Offset, p2: Offset, t: Float): Offset {
    val mt = 1f - t
    return Offset(
        x = mt * mt * p0.x + 2f * mt * t * p1.x + t * t * p2.x,
        y = mt * mt * p0.y + 2f * mt * t * p1.y + t * t * p2.y
    )
}

private fun evalQuadraticTangent(p0: Offset, p1: Offset, p2: Offset, t: Float): Offset {
    return Offset(
        x = 2f * (1f - t) * (p1.x - p0.x) + 2f * t * (p2.x - p1.x),
        y = 2f * (1f - t) * (p1.y - p0.y) + 2f * t * (p2.y - p1.y)
    )
}

private fun DrawScope.drawWorldOutline(worldMap: WorldMapOutline, fillColor: Color) {
    val w = size.width
    val h = size.height
    for (ring in worldMap.rings) {
        if (ring.size < 6) continue
        val path = Path()
        val firstX = ((ring[0] + 180f) / 360f) * w
        val firstY = ((78f - ring[1].coerceIn(-60f, 78f)) / 138f) * h
        path.moveTo(firstX, firstY)
        var i = 2
        while (i < ring.size) {
            val x = ((ring[i] + 180f) / 360f) * w
            val y = ((78f - ring[i + 1].coerceIn(-60f, 78f)) / 138f) * h
            path.lineTo(x, y)
            i += 2
        }
        path.close()
        drawPath(path, color = fillColor)
    }
}

private fun DrawScope.drawQuadraticArc(
    start: Offset,
    ctrl: Offset,
    end: Offset,
    color: Color,
    strokeWidth: Float
) {
    val path = Path().apply {
        moveTo(start.x, start.y)
        quadraticTo(ctrl.x, ctrl.y, end.x, end.y)
    }
    drawPath(path, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
}

private fun DrawScope.drawPartialArc(
    start: Offset,
    ctrl: Offset,
    end: Offset,
    tMax: Float,
    color: Color,
    strokeWidth: Float
) {
    val steps = 20
    val path = Path().apply {
        moveTo(start.x, start.y)
        for (i in 1..steps) {
            val t = tMax * (i.toFloat() / steps)
            val pt = evalQuadratic(start, ctrl, end, t)
            lineTo(pt.x, pt.y)
        }
    }
    drawPath(path, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
}

private fun DrawScope.drawAirplaneGlyph(
    center: Offset,
    angleDeg: Float,
    color: Color,
    scale: Float
) {
    rotate(degrees = angleDeg, pivot = center) {
        val plane = Path().apply {
            // Nose pointing right (+X)
            moveTo(center.x + scale * 1.15f, center.y)
            lineTo(center.x + scale * 0.2f, center.y - scale * 0.22f)
            lineTo(center.x - scale * 0.15f, center.y - scale * 0.95f)
            lineTo(center.x - scale * 0.42f, center.y - scale * 0.95f)
            lineTo(center.x - scale * 0.2f, center.y - scale * 0.2f)
            lineTo(center.x - scale * 0.78f, center.y - scale * 0.16f)
            lineTo(center.x - scale * 1.02f, center.y - scale * 0.48f)
            lineTo(center.x - scale * 1.18f, center.y - scale * 0.48f)
            lineTo(center.x - scale * 1.02f, center.y)
            lineTo(center.x - scale * 1.18f, center.y + scale * 0.48f)
            lineTo(center.x - scale * 1.02f, center.y + scale * 0.48f)
            lineTo(center.x - scale * 0.78f, center.y + scale * 0.16f)
            lineTo(center.x - scale * 0.2f, center.y + scale * 0.2f)
            lineTo(center.x - scale * 0.42f, center.y + scale * 0.95f)
            lineTo(center.x - scale * 0.15f, center.y + scale * 0.95f)
            lineTo(center.x + scale * 0.2f, center.y + scale * 0.22f)
            close()
        }
        drawPath(plane, color = color)
    }
}
