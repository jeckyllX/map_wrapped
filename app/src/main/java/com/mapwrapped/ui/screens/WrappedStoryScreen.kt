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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
import com.mapwrapped.data.WorldMapOutline
import com.mapwrapped.data.WrappedStats
import com.mapwrapped.ui.GlobeMath
import com.mapwrapped.ui.SlideImageExporter
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min

private const val STORY_PAGE_COUNT = 7

private val InkDark = Color(0xFF121316)
private val PaperCream = Color(0xFFF4F1EA)
private val ForestDeep = Color(0xFF0E2921)
private val SpaceNight = Color(0xFF070C16)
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
                2 -> FlightGlobeSlide(stats, worldMap)
                3 -> CountriesSlide(stats)
                4 -> ModesSlide(stats, isActive)
                5 -> HumanPowerSlide(stats, isActive)
                else -> RecapPosterSlide(
                    stats = stats,
                    worldMap = worldMap,
                    onShare = ::shareCurrentSlideImage,
                    onDone = onClose
                )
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
                        value = "${stats.activeDaysCount}",
                        label = "days out",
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
                size = Size(baseR * 2, baseR * 2),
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
private fun FlightGlobeSlide(
    stats: WrappedStats,
    worldMap: WorldMapOutline
) {
    val routes = stats.flightRoutes
    val routeVectors = remember(routes) {
        routes.map {
            GlobeMath.latLngToVec3(it.start.lat, it.start.lng) to
                GlobeMath.latLngToVec3(it.end.lat, it.end.lng)
        }
    }

    val infinite = rememberInfiniteTransition(label = "globe_anim")
    val durationMs = if (routes.isNotEmpty()) (max(routes.size, 1) * 2600).coerceIn(5200, 26000) else 20000
    val cycleProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "globe_progress"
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
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF10203A), SpaceNight),
                    radius = 1400f
                )
            )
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

            // 3D Orthographic Globe with smooth camera tracking & elevated great-circle arcs
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val radius = min(size.width, size.height) * 0.44f

                    // Compute smooth globe camera centered along the active great-circle flight
                    val (camLat, camLng, currentIdx, legT) = if (routeVectors.isNotEmpty()) {
                        val scaled = cycleProgress * routeVectors.size
                        val idx = min(scaled.toInt(), routeVectors.lastIndex)
                        val tRaw = (scaled - idx).toDouble().coerceIn(0.0, 1.0)
                        val tEased = GlobeMath.smoothStep(tRaw)
                        val (va, vb) = routeVectors[idx]
                        val focusVec = GlobeMath.slerp(va, vb, tEased, 1.0)
                        val (lat, lng) = GlobeMath.vec3ToLatLng(focusVec)
                        Quad(lat, lng, idx, tEased.toFloat())
                    } else {
                        Quad(20.0, cycleProgress * 360.0 - 180.0, 0, 0f)
                    }

                    // Atmospheric outer glow
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(SkyAccent.copy(alpha = 0.24f), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = radius * 1.24f
                        ),
                        radius = radius * 1.24f,
                        center = Offset(cx, cy)
                    )

                    // Ocean sphere with subtle top-left lighting
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF183052), Color(0xFF0A1426)),
                            center = Offset(cx - radius * 0.30f, cy - radius * 0.32f),
                            radius = radius * 1.45f
                        ),
                        radius = radius,
                        center = Offset(cx, cy)
                    )

                    // Soft graticule (latitude/longitude lines)
                    drawGlobeGraticule(camLat, camLng, cx, cy, radius, Color.White.copy(alpha = 0.06f))

                    // Landmass polygons projected onto front hemisphere
                    drawGlobeLandmasses(worldMap, camLat, camLng, cx, cy, radius, Color(0xFF28476E))

                    // Crisp horizon rim
                    drawCircle(
                        color = SkyAccent.copy(alpha = 0.28f),
                        radius = radius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.5f)
                    )

                    // Great-circle flight arcs + smooth elevated airplane
                    if (routeVectors.isNotEmpty()) {
                        routeVectors.forEachIndexed { idx, (va, vb) ->
                            when {
                                idx < currentIdx -> {
                                    drawGlobeArc(va, vb, 1.0, camLat, camLng, cx, cy, radius, SkyAccent.copy(alpha = 0.55f), 3.2f)
                                }
                                idx == currentIdx -> {
                                    drawGlobeArc(va, vb, 1.0, camLat, camLng, cx, cy, radius, Color.White.copy(alpha = 0.16f), 2f)
                                    drawGlobeArc(va, vb, legT.toDouble(), camLat, camLng, cx, cy, radius, MintAccent, 5f)
                                }
                                else -> {
                                    drawGlobeArc(va, vb, 1.0, camLat, camLng, cx, cy, radius, Color.White.copy(alpha = 0.10f), 1.8f)
                                }
                            }

                            val ps = GlobeMath.project(va, camLat, camLng, cx, cy, radius)
                            if (ps.visible) {
                                drawCircle(color = PaperCream.copy(alpha = 0.85f), radius = 4.5f, center = Offset(ps.x, ps.y))
                            }
                            val pe = GlobeMath.project(vb, camLat, camLng, cx, cy, radius)
                            if (pe.visible) {
                                drawCircle(color = PaperCream.copy(alpha = 0.85f), radius = 4.5f, center = Offset(pe.x, pe.y))
                            }
                        }

                        // Active airplane positioned slightly elevated off the surface
                        val (va, vb) = routeVectors[currentIdx]
                        val alt = 1.0 + 0.10 * kotlin.math.sin(legT * PI)
                        val pNow = GlobeMath.project(
                            GlobeMath.slerp(va, vb, legT.toDouble(), alt),
                            camLat, camLng, cx, cy, radius
                        )
                        val tNext = (legT + 0.025f).coerceAtMost(1f)
                        val altNext = 1.0 + 0.10 * kotlin.math.sin(tNext * PI)
                        val pNext = GlobeMath.project(
                            GlobeMath.slerp(va, vb, tNext.toDouble(), altNext),
                            camLat, camLng, cx, cy, radius
                        )
                        if (pNow.z > -0.05f) {
                            val angleDeg = (atan2(pNext.y - pNow.y, pNext.x - pNow.x) * 180.0 / PI).toFloat()
                            drawCircle(color = MintAccent.copy(alpha = 0.28f), radius = 26f, center = Offset(pNow.x, pNow.y))
                            drawAirplaneGlyph(Offset(pNow.x, pNow.y), angleDeg, PaperCream, 17f)
                        }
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
                            fontSize = 17.sp,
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

private data class Quad(val lat: Double, val lng: Double, val idx: Int, val legT: Float)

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
    worldMap: WorldMapOutline,
    onShare: () -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val hp = stats.humanPowered

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(InkDark)
            .systemBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 74.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            color = PaperCream,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "MAP WRAPPED",
                            color = Color(0xFF6B6F7A),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp
                        )
                        Text(
                            text = stats.periodLabel,
                            color = InkDark,
                            fontSize = 28.sp,
                            lineHeight = 30.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-1).sp
                        )
                    }
                    Surface(
                        color = InkDark,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = stats.persona.title,
                            color = PaperCream,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                HorizontalDivider(color = InkDark.copy(alpha = 0.10f))

                // Hero row: Distance + Mini 3D Globe
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "TOTAL DISTANCE",
                            color = Color(0xFF6B6F7A),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = "%,.0f km".format(Locale.US, stats.totalDistanceKm),
                            color = InkDark,
                            fontSize = 31.sp,
                            lineHeight = 34.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-1).sp
                        )
                        val earthText = if (stats.earthCircumferenceRatio >= 1.0) {
                            "${"%.1f".format(Locale.US, stats.earthCircumferenceRatio)}× around Earth"
                        } else {
                            "${"%.0f".format(Locale.US, stats.earthCircumferenceRatio * 100)}% around Earth"
                        }
                        Text(
                            text = earthText,
                            color = Color(0xFF0E7C5B),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Canvas(
                        modifier = Modifier
                            .width(96.dp)
                            .height(96.dp)
                    ) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val r = size.width * 0.46f
                        val (camLat, camLng) = averageRouteCamera(stats.flightRoutes)

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF173152), Color(0xFF0B1829)),
                                center = Offset(cx - r * 0.25f, cy - r * 0.25f),
                                radius = r * 1.4f
                            ),
                            radius = r,
                            center = Offset(cx, cy)
                        )
                        drawGlobeGraticule(camLat, camLng, cx, cy, r, Color.White.copy(alpha = 0.08f))
                        drawGlobeLandmasses(worldMap, camLat, camLng, cx, cy, r, Color(0xFF3E6C9E))

                        val airportPoints = linkedSetOf<Pair<Double, Double>>()
                        stats.flightRoutes.forEach { route ->
                            val va = GlobeMath.latLngToVec3(route.start.lat, route.start.lng)
                            val vb = GlobeMath.latLngToVec3(route.end.lat, route.end.lng)
                            drawGlobeArc(va, vb, 1.0, camLat, camLng, cx, cy, r, MintAccent.copy(alpha = 0.45f), 4f)
                            drawGlobeArc(va, vb, 1.0, camLat, camLng, cx, cy, r, Color.White.copy(alpha = 0.92f), 1.5f)
                            airportPoints.add(route.start.lat to route.start.lng)
                            airportPoints.add(route.end.lat to route.end.lng)
                        }
                        airportPoints.forEach { (lat, lng) ->
                            val pt = GlobeMath.projectLatLng(lat, lng, camLat, camLng, cx, cy, r)
                            if (pt.visible) {
                                drawCircle(color = MintAccent.copy(alpha = 0.45f), radius = 5f, center = Offset(pt.x, pt.y))
                                drawCircle(color = Color.White, radius = 2.4f, center = Offset(pt.x, pt.y))
                            }
                        }
                        drawCircle(
                            color = SkyAccent.copy(alpha = 0.35f),
                            radius = r,
                            center = Offset(cx, cy),
                            style = Stroke(1.8f)
                        )
                    }
                }

                // Unified Countries band (no hours tile)
                Surface(
                    color = InkDark.copy(alpha = 0.05f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${stats.totalCountriesCount}",
                                color = InkDark,
                                fontSize = 26.sp,
                                lineHeight = 26.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "${if (stats.totalCountriesCount == 1) "country" else "countries"} across ${stats.totalContinentsCount} ${if (stats.totalContinentsCount == 1) "continent" else "continents"}",
                                color = Color(0xFF4B4F5A),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                        }
                        if (stats.totalCountriesCount > 0) {
                            val flags = stats.countriesByContinent
                                .flatMap { it.countries }
                                .joinToString("  ") { it.flagEmoji }
                            Text(
                                text = flags,
                                fontSize = 17.sp,
                                lineHeight = 24.sp
                            )
                        }
                    }
                }

                // Transport breakdown with subtle per-mode colors, km, and %
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = "TRANSPORT",
                        color = Color(0xFF6B6F7A),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    stats.modeBreakdowns.take(6).forEach { mode ->
                        val pctText = if (mode.sharePercent < 1f && mode.distanceKm > 0.0) {
                            "<1%"
                        } else {
                            "${kotlin.math.round(mode.sharePercent).toInt()}%"
                        }
                        val barColor = modeAccentColor(mode.category)
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = mode.category.displayName,
                                    color = InkDark,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${"%,.0f".format(Locale.US, mode.distanceKm)} km  ·  $pctText",
                                    color = Color(0xFF4B4F5A),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(InkDark.copy(alpha = 0.09f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth((mode.sharePercent / 100f).coerceIn(0.025f, 1f))
                                        .clip(CircleShape)
                                        .background(barColor)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = InkDark.copy(alpha = 0.10f))

                // Human power split bar (sums cleanly to 100%)
                val bikePct = kotlin.math.round(hp.bikeSharePercent).toInt()
                val footPct = if (hp.totalKm > 0.0) (100 - bikePct).coerceAtLeast(0) else 0
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "HUMAN POWER",
                            color = Color(0xFF6B6F7A),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = "%,.0f km".format(Locale.US, hp.totalKm),
                            color = InkDark,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(CoralAccent)
                    ) {
                        val frac = (hp.bikeSharePercent / 100f).coerceIn(0f, 1f)
                        if (frac > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(frac)
                                    .background(Color(0xFF0E9F6E))
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Bike $bikePct% (${"%,.0f".format(Locale.US, hp.bikeKm)} km)",
                            color = Color(0xFF0E7C5B),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Foot $footPct% (${"%,.0f".format(Locale.US, hp.footKm)} km)",
                            color = Color(0xFFB55436),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Subtle footer
                Text(
                    text = "github.com/jeckyllX/map_wrapped",
                    color = Color(0xFF838794),
                    fontSize = 10.sp,
                    modifier = Modifier.clickable {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/jeckyllX/map_wrapped"))
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onShare,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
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
                modifier = Modifier.height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White.copy(alpha = 0.12f),
                    contentColor = PaperCream
                )
            ) {
                Text("Done", fontWeight = FontWeight.Medium, fontSize = 14.sp)
            }
        }
    }
}

private fun modeAccentColor(category: com.mapwrapped.data.TransportCategory): Color = when (category) {
    com.mapwrapped.data.TransportCategory.FLYING -> Color(0xFF1D4E89)
    com.mapwrapped.data.TransportCategory.DRIVING -> Color(0xFF8A5A32)
    com.mapwrapped.data.TransportCategory.CYCLING -> Color(0xFF0E9F6E)
    com.mapwrapped.data.TransportCategory.TRANSIT -> Color(0xFF4A5568)
    com.mapwrapped.data.TransportCategory.WALKING -> Color(0xFFD96B43)
    com.mapwrapped.data.TransportCategory.RUNNING -> Color(0xFFC84B31)
    com.mapwrapped.data.TransportCategory.WATER -> Color(0xFF0E7490)
    com.mapwrapped.data.TransportCategory.OTHER -> InkDark
}

@Composable
private fun InfographicTile(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        color = InkDark.copy(alpha = 0.055f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = value,
                color = InkDark,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = label,
                color = Color(0xFF5A5D66),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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

private fun averageRouteCamera(routes: List<com.mapwrapped.data.FlightRoute>): Pair<Double, Double> {
    if (routes.isEmpty()) return 20.0 to 10.0
    var sx = 0.0
    var sy = 0.0
    var sz = 0.0
    for (route in routes) {
        val a = GlobeMath.latLngToVec3(route.start.lat, route.start.lng)
        val b = GlobeMath.latLngToVec3(route.end.lat, route.end.lng)
        sx += a.x + b.x
        sy += a.y + b.y
        sz += a.z + b.z
    }
    val vec = GlobeMath.Vec3(sx, sy, sz)
    return GlobeMath.vec3ToLatLng(vec)
}

// --- 3D Orthographic Globe drawing helpers ---

private fun DrawScope.drawGlobeGraticule(
    camLat: Double,
    camLng: Double,
    cx: Float,
    cy: Float,
    radius: Float,
    color: Color
) {
    // Parallels
    for (lat in -60..60 step 30) {
        val path = Path()
        var started = false
        for (lng in -180..180 step 10) {
            val pt = GlobeMath.projectLatLng(lat.toDouble(), lng.toDouble(), camLat, camLng, cx, cy, radius)
            if (pt.visible) {
                if (!started) {
                    path.moveTo(pt.x, pt.y)
                    started = true
                } else {
                    path.lineTo(pt.x, pt.y)
                }
            } else {
                started = false
            }
        }
        drawPath(path, color = color, style = Stroke(width = 1.5f))
    }
    // Meridians
    for (lng in -180 until 180 step 30) {
        val path = Path()
        var started = false
        for (lat in -80..80 step 10) {
            val pt = GlobeMath.projectLatLng(lat.toDouble(), lng.toDouble(), camLat, camLng, cx, cy, radius)
            if (pt.visible) {
                if (!started) {
                    path.moveTo(pt.x, pt.y)
                    started = true
                } else {
                    path.lineTo(pt.x, pt.y)
                }
            } else {
                started = false
            }
        }
        drawPath(path, color = color, style = Stroke(width = 1.5f))
    }
}

private fun DrawScope.drawGlobeLandmasses(
    worldMap: WorldMapOutline,
    camLat: Double,
    camLng: Double,
    cx: Float,
    cy: Float,
    radius: Float,
    fillColor: Color
) {
    for (ring in worldMap.rings) {
        if (ring.size < 6) continue
        val path = Path()
        var visibleCount = 0
        var started = false
        var i = 0
        while (i < ring.size) {
            val lng = ring[i].toDouble()
            val lat = ring[i + 1].toDouble()
            val pt = GlobeMath.projectLatLng(lat, lng, camLat, camLng, cx, cy, radius)
            if (pt.visible) {
                visibleCount++
                if (!started) {
                    path.moveTo(pt.x, pt.y)
                    started = true
                } else {
                    path.lineTo(pt.x, pt.y)
                }
            } else {
                started = false
            }
            i += 2
        }
        if (visibleCount >= 3) {
            path.close()
            drawPath(path, color = fillColor)
        }
    }
}

private fun DrawScope.drawGlobeArc(
    a: GlobeMath.Vec3,
    b: GlobeMath.Vec3,
    tMax: Double,
    camLat: Double,
    camLng: Double,
    cx: Float,
    cy: Float,
    radius: Float,
    color: Color,
    strokeWidth: Float
) {
    val steps = 32
    val path = Path()
    var started = false
    for (i in 0..steps) {
        val t = tMax * (i.toDouble() / steps)
        val alt = 1.0 + 0.10 * kotlin.math.sin(t * PI)
        val v = GlobeMath.slerp(a, b, t, alt)
        val pt = GlobeMath.project(v, camLat, camLng, cx, cy, radius)
        if (pt.z > -0.02f) {
            if (!started) {
                path.moveTo(pt.x, pt.y)
                started = true
            } else {
                path.lineTo(pt.x, pt.y)
            }
        } else {
            started = false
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
