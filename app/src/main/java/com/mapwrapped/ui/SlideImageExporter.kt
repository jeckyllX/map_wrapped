package com.mapwrapped.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.mapwrapped.data.WorldMapOutline
import com.mapwrapped.data.WrappedStats
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

/**
 * Renders any Wrapped slide into a 1080x1920 (9:16 Instagram Story) PNG
 * and shares it via FileProvider + ACTION_SEND (`image/png`).
 */
object SlideImageExporter {

    private const val WIDTH = 1080
    private const val HEIGHT = 1920

    private const val INK_DARK = 0xFF121316.toInt()
    private const val PAPER_CREAM = 0xFFF4F1EA.toInt()
    private const val FOREST_DEEP = 0xFF0E2921.toInt()
    private const val SPACE_NIGHT = 0xFF070C16.toInt()
    private const val ESPRESSO_DARK = 0xFF1B1715.toInt()
    private const val PINE_DEEP = 0xFF142E27.toInt()
    private const val MINT_ACCENT = 0xFF34D399.toInt()
    private const val SKY_ACCENT = 0xFF60A5FA.toInt()
    private const val SAND_ACCENT = 0xFFE6C79C.toInt()
    private const val CORAL_ACCENT = 0xFFF28B66.toInt()
    private const val MUTED_LIGHT = 0xFFB0B5C0.toInt()
    private const val MUTED_DARK = 0xFF5A5D66.toInt()

    fun shareSlideImage(
        context: Context,
        stats: WrappedStats,
        worldMap: WorldMapOutline,
        pageIndex: Int
    ) {
        val uri = renderToCacheUri(context, stats, worldMap, pageIndex)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share to Instagram or apps"))
    }

    private fun renderToCacheUri(
        context: Context,
        stats: WrappedStats,
        worldMap: WorldMapOutline,
        pageIndex: Int
    ): Uri {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        when (pageIndex) {
            0 -> drawCover(canvas, stats)
            1 -> drawDistance(canvas, stats)
            2 -> drawFlightGlobe(canvas, stats, worldMap)
            3 -> drawCountries(canvas, stats)
            4 -> drawModes(canvas, stats)
            5 -> drawHumanPower(canvas, stats)
            else -> drawRecapPoster(canvas, stats, worldMap)
        }

        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "map_wrapped_${stats.periodLabel}_$pageIndex.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bitmap.recycle()

        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    private fun paint(color: Int, sizePx: Float, bold: Boolean = false): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = sizePx
        typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun drawFooter(canvas: Canvas, fgColor: Int) {
        val p = paint(fgColor, 28f, bold = false).apply { alpha = 120 }
        canvas.drawText("github.com/jeckyllX/map_wrapped", 96f, HEIGHT - 96f, p)
    }

    private fun drawHeader(canvas: Canvas, periodLabel: String, fgColor: Int) {
        val p = paint(fgColor, 34f, bold = false).apply { alpha = 165 }
        canvas.drawText(periodLabel, 96f, 150f, p)
    }

    private fun drawCover(canvas: Canvas, stats: WrappedStats) {
        canvas.drawColor(INK_DARK)
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; alpha = 14; style = Paint.Style.STROKE; strokeWidth = 3f
        }
        for (r in 1..6) {
            canvas.drawCircle(WIDTH * 0.82f, HEIGHT * 0.24f, r * 220f, ringPaint)
        }

        drawHeader(canvas, "Map Wrapped", PAPER_CREAM)
        canvas.drawText("Map Wrapped", 96f, 700f, paint(MINT_ACCENT, 42f, bold = true))
        canvas.drawText(stats.periodLabel, 96f, 920f, paint(PAPER_CREAM, 250f, bold = true))
        canvas.drawText(stats.persona.title, 96f, 1020f, paint(PAPER_CREAM, 64f, bold = true).apply { alpha = 210 })

        val div = Paint().apply { color = Color.WHITE; alpha = 35; strokeWidth = 3f }
        canvas.drawLine(96f, 1540f, WIDTH - 96f, 1540f, div)

        canvas.drawText("%,.0f".format(Locale.US, stats.totalDistanceKm), 96f, 1650f, paint(PAPER_CREAM, 58f, bold = true))
        canvas.drawText("km", 96f, 1700f, paint(MUTED_LIGHT, 32f))

        canvas.drawText("${stats.totalCountriesCount}", 500f, 1650f, paint(PAPER_CREAM, 58f, bold = true))
        canvas.drawText("countries", 500f, 1700f, paint(MUTED_LIGHT, 32f))

        canvas.drawText("${stats.activeDaysCount}", 790f, 1650f, paint(PAPER_CREAM, 58f, bold = true))
        canvas.drawText("days out", 790f, 1700f, paint(MUTED_LIGHT, 32f))
        drawFooter(canvas, PAPER_CREAM)
    }

    private fun drawDistance(canvas: Canvas, stats: WrappedStats) {
        canvas.drawColor(FOREST_DEEP)
        val cx = WIDTH * 0.5f
        val cy = HEIGHT * 0.42f
        val baseR = WIDTH * 0.42f
        val ringBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; alpha = 18; style = Paint.Style.STROKE; strokeWidth = 4f
        }
        canvas.drawCircle(cx, cy, baseR, ringBg)
        canvas.drawCircle(cx, cy, baseR * 1.28f, ringBg)

        val arcP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MINT_ACCENT; alpha = 70; style = Paint.Style.STROKE; strokeWidth = 14f; strokeCap = Paint.Cap.ROUND
        }
        val sweep = (stats.earthCircumferenceRatio.coerceIn(0.05, 1.0) * 360.0).toFloat()
        canvas.drawArc(RectF(cx - baseR, cy - baseR, cx + baseR, cy + baseR), -90f, sweep, false, arcP)

        drawHeader(canvas, stats.periodLabel, PAPER_CREAM)
        canvas.drawText("Distance", 96f, 700f, paint(MINT_ACCENT, 40f, bold = true))
        canvas.drawText("%,.0f km".format(Locale.US, stats.totalDistanceKm), 96f, 870f, paint(PAPER_CREAM, 148f, bold = true))
        val earthLine = if (stats.earthCircumferenceRatio >= 1.0) {
            "${"%.1f".format(Locale.US, stats.earthCircumferenceRatio)}× around the Earth"
        } else {
            "${"%.0f".format(Locale.US, stats.earthCircumferenceRatio * 100)}% around the Earth"
        }
        canvas.drawText(earthLine, 96f, 975f, paint(PAPER_CREAM, 52f).apply { alpha = 210 })

        val div = Paint().apply { color = Color.WHITE; alpha = 35; strokeWidth = 3f }
        canvas.drawLine(96f, 1540f, WIDTH - 96f, 1540f, div)

        canvas.drawText("${"%.0f".format(Locale.US, stats.totalMovingHours)} hrs", 96f, 1650f, paint(PAPER_CREAM, 56f, bold = true))
        canvas.drawText("Traveling", 96f, 1700f, paint(PAPER_CREAM, 32f).apply { alpha = 155 })

        canvas.drawText("${stats.activeDaysCount}", 470f, 1650f, paint(PAPER_CREAM, 56f, bold = true))
        canvas.drawText("Days out", 470f, 1700f, paint(PAPER_CREAM, 32f).apply { alpha = 155 })

        canvas.drawText("${stats.longestStreakDays} d", 770f, 1650f, paint(PAPER_CREAM, 56f, bold = true))
        canvas.drawText("Best streak", 770f, 1700f, paint(PAPER_CREAM, 32f).apply { alpha = 155 })
        drawFooter(canvas, PAPER_CREAM)
    }

    private fun drawFlightGlobe(canvas: Canvas, stats: WrappedStats, worldMap: WorldMapOutline) {
        canvas.drawColor(SPACE_NIGHT)
        drawHeader(canvas, stats.periodLabel, PAPER_CREAM)

        canvas.drawText("Routes", 96f, 340f, paint(SKY_ACCENT, 40f, bold = true))
        canvas.drawText(
            "%,.0f km in the air".format(Locale.US, stats.totalFlightKm),
            96f,
            455f,
            paint(PAPER_CREAM, 88f, bold = true)
        )

        val cx = WIDTH / 2f
        val cy = 1040f
        val radius = 430f

        // Center camera on average of flight points (or Atlantic view default)
        val firstRoute = stats.flightRoutes.firstOrNull()
        val (camLat, camLng) = if (firstRoute != null) {
            val mid = GlobeMath.slerp(
                GlobeMath.latLngToVec3(firstRoute.start.lat, firstRoute.start.lng),
                GlobeMath.latLngToVec3(firstRoute.end.lat, firstRoute.end.lng),
                0.5,
                1.0
            )
            GlobeMath.vec3ToLatLng(mid)
        } else {
            20.0 to 0.0
        }

        // Glow + ocean sphere
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, cy, radius * 1.25f, 0x3D60A5FA, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(cx, cy, radius * 1.25f, glow)

        val sphere = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx - radius * 0.3f, cy - radius * 0.3f, radius * 1.45f, 0xFF183052.toInt(), 0xFF0A1426.toInt(), Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(cx, cy, radius, sphere)

        // Graticule
        val grat = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; alpha = 18; style = Paint.Style.STROKE; strokeWidth = 2f
        }
        for (lat in -60..60 step 30) {
            val p = Path()
            var started = false
            for (lng in -180..180 step 10) {
                val pt = GlobeMath.projectLatLng(lat.toDouble(), lng.toDouble(), camLat, camLng, cx, cy, radius)
                if (pt.visible) {
                    if (!started) { p.moveTo(pt.x, pt.y); started = true } else p.lineTo(pt.x, pt.y)
                } else started = false
            }
            canvas.drawPath(p, grat)
        }

        // Landmasses
        val land = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF28476E.toInt() }
        for (ring in worldMap.rings) {
            if (ring.size < 6) continue
            val p = Path()
            var vis = 0
            var started = false
            var i = 0
            while (i < ring.size) {
                val pt = GlobeMath.projectLatLng(ring[i + 1].toDouble(), ring[i].toDouble(), camLat, camLng, cx, cy, radius)
                if (pt.visible) {
                    vis++
                    if (!started) { p.moveTo(pt.x, pt.y); started = true } else p.lineTo(pt.x, pt.y)
                } else started = false
                i += 2
            }
            if (vis >= 3) { p.close(); canvas.drawPath(p, land) }
        }

        // Flight arcs
        val arcP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MINT_ACCENT; alpha = 215; style = Paint.Style.STROKE; strokeWidth = 6f; strokeCap = Paint.Cap.ROUND
        }
        val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PAPER_CREAM }
        for (route in stats.flightRoutes) {
            val va = GlobeMath.latLngToVec3(route.start.lat, route.start.lng)
            val vb = GlobeMath.latLngToVec3(route.end.lat, route.end.lng)
            val p = Path()
            var started = false
            for (step in 0..32) {
                val t = step / 32.0
                val alt = 1.0 + 0.10 * sin(t * PI)
                val pt = GlobeMath.project(GlobeMath.slerp(va, vb, t, alt), camLat, camLng, cx, cy, radius)
                if (pt.z > -0.02f) {
                    if (!started) { p.moveTo(pt.x, pt.y); started = true } else p.lineTo(pt.x, pt.y)
                } else started = false
            }
            canvas.drawPath(p, arcP)
            val ps = GlobeMath.project(va, camLat, camLng, cx, cy, radius)
            if (ps.visible) canvas.drawCircle(ps.x, ps.y, 7f, dotP)
            val pe = GlobeMath.project(vb, camLat, camLng, cx, cy, radius)
            if (pe.visible) canvas.drawCircle(pe.x, pe.y, 7f, dotP)
        }

        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SKY_ACCENT; alpha = 75; style = Paint.Style.STROKE; strokeWidth = 3f
        }
        canvas.drawCircle(cx, cy, radius, rim)
        drawFooter(canvas, PAPER_CREAM)
    }

    private fun drawCountries(canvas: Canvas, stats: WrappedStats) {
        canvas.drawColor(PAPER_CREAM)
        drawHeader(canvas, stats.periodLabel, INK_DARK)

        canvas.drawText("Countries", 96f, 340f, paint(MUTED_DARK, 40f, bold = true))
        canvas.drawText("${stats.totalCountriesCount}", 96f, 520f, paint(INK_DARK, 180f, bold = true))
        canvas.drawText(
            "across ${stats.totalContinentsCount} ${if (stats.totalContinentsCount == 1) "continent" else "continents"}",
            360f,
            495f,
            paint(MUTED_DARK, 48f, bold = true)
        )

        var y = 620f
        val div = Paint().apply { color = INK_DARK; alpha = 32; strokeWidth = 3f }
        val chipBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK_DARK; alpha = 18 }
        val chipText = paint(INK_DARK, 40f)

        for (group in stats.countriesByContinent) {
            if (y > HEIGHT - 240f) break
            canvas.drawLine(96f, y, WIDTH - 96f, y, div)
            y += 58f
            canvas.drawText(group.continent, 96f, y, paint(MUTED_DARK, 36f, bold = true))
            canvas.drawText(group.countries.size.toString(), WIDTH - 140f, y, paint(INK_DARK, 36f, bold = true))
            y += 42f

            var x = 96f
            val chipH = 74f
            for (country in group.countries) {
                val label = "${country.flagEmoji} ${country.name}"
                val w = chipText.measureText(label) + 52f
                if (x + w > WIDTH - 96f) {
                    x = 96f
                    y += chipH + 20f
                }
                if (y > HEIGHT - 200f) break
                canvas.drawRoundRect(RectF(x, y, x + w, y + chipH), 24f, 24f, chipBg)
                canvas.drawText(label, x + 26f, y + 49f, chipText)
                x += w + 18f
            }
            y += chipH + 62f
        }
        drawFooter(canvas, INK_DARK)
    }

    private fun drawModes(canvas: Canvas, stats: WrappedStats) {
        canvas.drawColor(ESPRESSO_DARK)
        drawHeader(canvas, stats.periodLabel, PAPER_CREAM)

        canvas.drawText("Transport", 96f, 420f, paint(SAND_ACCENT, 40f, bold = true))
        stats.topMode?.let { top ->
            canvas.drawText(
                "${top.category.displayName} led at ${top.sharePercent.toInt()}%",
                96f,
                530f,
                paint(PAPER_CREAM, 82f, bold = true)
            )
        }

        var y = 720f
        val namePaint = paint(PAPER_CREAM, 46f, bold = true)
        val kmPaint = paint(PAPER_CREAM, 40f).apply { alpha = 180; textAlign = Paint.Align.RIGHT }
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; alpha = 32 }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SAND_ACCENT }
        val barWidth = WIDTH - 192f

        stats.modeBreakdowns.take(6).forEach { mode ->
            canvas.drawText(mode.category.displayName, 96f, y, namePaint)
            canvas.drawText(
                "${"%,.0f".format(Locale.US, mode.distanceKm)} km  ·  ${mode.sharePercent.toInt()}%",
                WIDTH - 96f,
                y,
                kmPaint
            )
            val top = y + 28f
            canvas.drawRoundRect(RectF(96f, top, 96f + barWidth, top + 24f), 12f, 12f, trackPaint)
            val frac = (mode.sharePercent / 100f).coerceIn(0.03f, 1f)
            canvas.drawRoundRect(RectF(96f, top, 96f + barWidth * frac, top + 24f), 12f, 12f, fillPaint)
            y += 155f
        }
        drawFooter(canvas, PAPER_CREAM)
    }

    private fun drawHumanPower(canvas: Canvas, stats: WrappedStats) {
        canvas.drawColor(PINE_DEEP)
        drawHeader(canvas, stats.periodLabel, PAPER_CREAM)

        val hp = stats.humanPowered
        canvas.drawText("Human power", 96f, 520f, paint(MINT_ACCENT, 40f, bold = true))
        canvas.drawText("%,.0f km".format(Locale.US, hp.totalKm), 96f, 690f, paint(PAPER_CREAM, 152f, bold = true))
        canvas.drawText("Bike vs. foot relative share", 96f, 775f, paint(PAPER_CREAM, 42f).apply { alpha = 180 })

        val barW = WIDTH - 192f
        val barTop = 940f
        val barH = 52f
        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CORAL_ACCENT }
        val bikePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = MINT_ACCENT }
        canvas.drawRoundRect(RectF(96f, barTop, 96f + barW, barTop + barH), 26f, 26f, footPaint)
        val bikeFrac = (hp.bikeSharePercent / 100f).coerceIn(0f, 1f)
        if (bikeFrac > 0.01f) {
            canvas.drawRoundRect(RectF(96f, barTop, 96f + barW * bikeFrac, barTop + barH), 26f, 26f, bikePaint)
        }

        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; alpha = 22 }
        val cardW = (barW - 36f) / 2f
        val cTop = 1050f
        val cBot = 1380f
        canvas.drawRoundRect(RectF(96f, cTop, 96f + cardW, cBot), 38f, 38f, cardBg)
        canvas.drawText("BIKE", 140f, cTop + 76f, paint(MINT_ACCENT, 34f, bold = true))
        canvas.drawText("${hp.bikeSharePercent.toInt()}%", 140f, cTop + 195f, paint(PAPER_CREAM, 108f, bold = true))
        canvas.drawText("%,.0f km".format(Locale.US, hp.bikeKm), 140f, cTop + 275f, paint(PAPER_CREAM, 40f).apply { alpha = 185 })

        val rightX = 96f + cardW + 36f
        canvas.drawRoundRect(RectF(rightX, cTop, rightX + cardW, cBot), 38f, 38f, cardBg)
        canvas.drawText("FOOT", rightX + 44f, cTop + 76f, paint(CORAL_ACCENT, 34f, bold = true))
        canvas.drawText("${hp.footSharePercent.toInt()}%", rightX + 44f, cTop + 195f, paint(PAPER_CREAM, 108f, bold = true))
        canvas.drawText("%,.0f km".format(Locale.US, hp.footKm), rightX + 44f, cTop + 275f, paint(PAPER_CREAM, 40f).apply { alpha = 185 })

        drawFooter(canvas, PAPER_CREAM)
    }

    private fun drawRecapPoster(canvas: Canvas, stats: WrappedStats, worldMap: WorldMapOutline) {
        canvas.drawColor(INK_DARK)
        val hp = stats.humanPowered

        val card = RectF(64f, 120f, WIDTH - 64f, HEIGHT - 120f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PAPER_CREAM }
        canvas.drawRoundRect(card, 54f, 54f, cardPaint)

        val left = 124f
        val right = WIDTH - 124f
        val contentW = right - left

        // Header
        canvas.drawText("MAP WRAPPED", left, 225f, paint(MUTED_DARK, 28f, bold = true))
        canvas.drawText(stats.periodLabel, left, 320f, paint(INK_DARK, 96f, bold = true))

        val badgePaint = paint(PAPER_CREAM, 34f, bold = true)
        val badgeW = badgePaint.measureText(stats.persona.title) + 64f
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK_DARK }
        canvas.drawRoundRect(RectF(right - badgeW, 240f, right, 316f), 22f, 22f, badgeBg)
        canvas.drawText(stats.persona.title, right - badgeW + 32f, 290f, badgePaint)

        val div = Paint().apply { color = INK_DARK; alpha = 30; strokeWidth = 3f }
        canvas.drawLine(left, 375f, right, 375f, div)

        // Hero distance + mini 3D globe
        canvas.drawText("TOTAL DISTANCE", left, 455f, paint(MUTED_DARK, 26f, bold = true))
        canvas.drawText("%,.0f km".format(Locale.US, stats.totalDistanceKm), left, 560f, paint(INK_DARK, 96f, bold = true))
        val earthText = if (stats.earthCircumferenceRatio >= 1.0) {
            "${"%.1f".format(Locale.US, stats.earthCircumferenceRatio)}× around Earth"
        } else {
            "${"%.0f".format(Locale.US, stats.earthCircumferenceRatio * 100)}% around Earth"
        }
        canvas.drawText(earthText, left, 618f, paint(0xFF0E7C5B.toInt(), 36f, bold = true))

        // Mini 3D globe on right centered on average of all routes
        val gCx = right - 140f
        val gCy = 525f
        val gR = 135f
        val (camLat, camLng) = if (stats.flightRoutes.isNotEmpty()) {
            var sx = 0.0; var sy = 0.0; var sz = 0.0
            for (route in stats.flightRoutes) {
                val a = GlobeMath.latLngToVec3(route.start.lat, route.start.lng)
                val b = GlobeMath.latLngToVec3(route.end.lat, route.end.lng)
                sx += a.x + b.x; sy += a.y + b.y; sz += a.z + b.z
            }
            GlobeMath.vec3ToLatLng(GlobeMath.Vec3(sx, sy, sz))
        } else {
            20.0 to 10.0
        }
        canvas.drawCircle(gCx, gCy, gR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0C1B2E.toInt() })
        val miniLand = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF3A6594.toInt() }
        for (ring in worldMap.rings) {
            if (ring.size < 6) continue
            val p = Path(); var vis = 0; var started = false; var i = 0
            while (i < ring.size) {
                val pt = GlobeMath.projectLatLng(ring[i + 1].toDouble(), ring[i].toDouble(), camLat, camLng, gCx, gCy, gR)
                if (pt.visible) { vis++; if (!started) { p.moveTo(pt.x, pt.y); started = true } else p.lineTo(pt.x, pt.y) } else started = false
                i += 2
            }
            if (vis >= 3) { p.close(); canvas.drawPath(p, miniLand) }
        }
        val miniGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = MINT_ACCENT; alpha = 120; style = Paint.Style.STROKE; strokeWidth = 7f; strokeCap = Paint.Cap.ROUND }
        val miniCore = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; alpha = 235; style = Paint.Style.STROKE; strokeWidth = 2.6f; strokeCap = Paint.Cap.ROUND }
        val dotHalo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = MINT_ACCENT; alpha = 110 }
        val dotCore = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val airports = linkedSetOf<Pair<Double, Double>>()
        for (route in stats.flightRoutes) {
            val va = GlobeMath.latLngToVec3(route.start.lat, route.start.lng)
            val vb = GlobeMath.latLngToVec3(route.end.lat, route.end.lng)
            val p = Path(); var started = false
            for (s in 0..24) {
                val t = s / 24.0
                val pt = GlobeMath.project(GlobeMath.slerp(va, vb, t, 1.0 + 0.1 * sin(t * PI)), camLat, camLng, gCx, gCy, gR)
                if (pt.z > -0.02f) { if (!started) { p.moveTo(pt.x, pt.y); started = true } else p.lineTo(pt.x, pt.y) } else started = false
            }
            canvas.drawPath(p, miniGlow)
            canvas.drawPath(p, miniCore)
            airports.add(route.start.lat to route.start.lng)
            airports.add(route.end.lat to route.end.lng)
        }
        airports.forEach { (lat, lng) ->
            val pt = GlobeMath.projectLatLng(lat, lng, camLat, camLng, gCx, gCy, gR)
            if (pt.visible) {
                canvas.drawCircle(pt.x, pt.y, 9f, dotHalo)
                canvas.drawCircle(pt.x, pt.y, 4.5f, dotCore)
            }
        }
        canvas.drawCircle(gCx, gCy, gR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SKY_ACCENT; alpha = 90; style = Paint.Style.STROKE; strokeWidth = 3f })

        // Unified Countries band (no hours tile)
        val bandTop = 695f
        val bandBot = 925f
        val tileBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK_DARK; alpha = 14 }
        canvas.drawRoundRect(RectF(left, bandTop, right, bandBot), 28f, 28f, tileBg)
        canvas.drawText("${stats.totalCountriesCount}", left + 36f, bandTop + 88f, paint(INK_DARK, 72f, bold = true))
        val cWord = if (stats.totalCountriesCount == 1) "country" else "countries"
        val ctWord = if (stats.totalContinentsCount == 1) "continent" else "continents"
        canvas.drawText(
            "$cWord across ${stats.totalContinentsCount} $ctWord",
            left + 152f,
            bandTop + 76f,
            paint(MUTED_DARK, 34f, bold = true)
        )
        if (stats.totalCountriesCount > 0) {
            val flags = stats.countriesByContinent
                .flatMap { it.countries }
                .take(14)
                .joinToString("  ") { it.flagEmoji }
            canvas.drawText(flags, left + 36f, bandTop + 178f, paint(INK_DARK, 48f))
        }

        // Transport bars with subtle per-mode colors, km & all modes
        canvas.drawText("TRANSPORT", left, 1005f, paint(MUTED_DARK, 26f, bold = true))
        var ty = 1072f
        val trackP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK_DARK; alpha = 22 }
        val rightStatP = paint(MUTED_DARK, 28f, bold = false).apply { textAlign = Paint.Align.RIGHT }
        stats.modeBreakdowns.take(6).forEach { mode ->
            val pctText = if (mode.sharePercent < 1f && mode.distanceKm > 0.0) "<1%" else "${kotlin.math.round(mode.sharePercent).toInt()}%"
            val barColor = when (mode.category) {
                com.mapwrapped.data.TransportCategory.FLYING -> 0xFF1D4E89.toInt()
                com.mapwrapped.data.TransportCategory.DRIVING -> 0xFF8A5A32.toInt()
                com.mapwrapped.data.TransportCategory.CYCLING -> 0xFF0E9F6E.toInt()
                com.mapwrapped.data.TransportCategory.TRANSIT -> 0xFF4A5568.toInt()
                com.mapwrapped.data.TransportCategory.WALKING -> 0xFFD96B43.toInt()
                com.mapwrapped.data.TransportCategory.RUNNING -> 0xFFC84B31.toInt()
                com.mapwrapped.data.TransportCategory.WATER -> 0xFF0E7490.toInt()
                com.mapwrapped.data.TransportCategory.OTHER -> INK_DARK
            }
            val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = barColor }
            canvas.drawText(mode.category.displayName, left, ty, paint(INK_DARK, 32f, bold = true))
            canvas.drawText("${"%,.0f".format(Locale.US, mode.distanceKm)} km  ·  $pctText", right, ty, rightStatP)
            canvas.drawRoundRect(RectF(left, ty + 14f, right, ty + 30f), 8f, 8f, trackP)
            val frac = (mode.sharePercent / 100f).coerceIn(0.025f, 1f)
            canvas.drawRoundRect(RectF(left, ty + 14f, left + contentW * frac, ty + 30f), 8f, 8f, fillP)
            ty += 68f
        }

        val hpLineY = ty + 10f
        canvas.drawLine(left, hpLineY, right, hpLineY, div)

        // Human power split bar (sums to 100%)
        val bikePct = kotlin.math.round(hp.bikeSharePercent).toInt()
        val footPct = if (hp.totalKm > 0.0) (100 - bikePct).coerceAtLeast(0) else 0
        canvas.drawText("HUMAN POWER", left, hpLineY + 58f, paint(MUTED_DARK, 26f, bold = true))
        canvas.drawText(
            "%,.0f km".format(Locale.US, hp.totalKm),
            right,
            hpLineY + 58f,
            paint(INK_DARK, 36f, bold = true).apply { textAlign = Paint.Align.RIGHT }
        )
        canvas.drawRoundRect(RectF(left, hpLineY + 88f, right, hpLineY + 116f), 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CORAL_ACCENT })
        val bFrac = (hp.bikeSharePercent / 100f).coerceIn(0f, 1f)
        if (bFrac > 0.01f) {
            canvas.drawRoundRect(RectF(left, hpLineY + 88f, left + contentW * bFrac, hpLineY + 116f), 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0E9F6E.toInt() })
        }
        canvas.drawText(
            "Bike $bikePct% (${"%,.0f".format(Locale.US, hp.bikeKm)} km)",
            left,
            hpLineY + 166f,
            paint(0xFF0E7C5B.toInt(), 29f, bold = true)
        )
        canvas.drawText(
            "Foot $footPct% (${"%,.0f".format(Locale.US, hp.footKm)} km)",
            right,
            hpLineY + 166f,
            paint(0xFFB55436.toInt(), 29f, bold = true).apply { textAlign = Paint.Align.RIGHT }
        )

        canvas.drawText("github.com/jeckyllX/map_wrapped", left, HEIGHT - 170f, paint(MUTED_DARK, 26f))
    }
}
