package com.mapwrapped.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.mapwrapped.data.WorldMapOutline
import com.mapwrapped.data.WrappedStats
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.min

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
    private const val OCEAN_NIGHT = 0xFF0A1624.toInt()
    private const val SLATE_NIGHT = 0xFF111824.toInt()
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
            2 -> drawFlightMap(canvas, stats, worldMap)
            3 -> drawCountries(canvas, stats)
            4 -> drawCities(canvas, stats)
            5 -> drawModes(canvas, stats)
            6 -> drawHumanPower(canvas, stats)
            else -> drawRecapPoster(canvas, stats)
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
        val p = paint(fgColor, 28f).apply { alpha = 120 }
        canvas.drawText("github.com/jeckyllX/map_wrapped", 96f, HEIGHT - 96f, p)
    }

    private fun drawHeader(canvas: Canvas, periodLabel: String, fgColor: Int) {
        val p = paint(fgColor, 34f).apply { alpha = 165 }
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

        canvas.drawText("${stats.cities.size}", 810f, 1650f, paint(PAPER_CREAM, 58f, bold = true))
        canvas.drawText("cities", 810f, 1700f, paint(MUTED_LIGHT, 32f))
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

    private fun drawFlightMap(canvas: Canvas, stats: WrappedStats, worldMap: WorldMapOutline) {
        canvas.drawColor(OCEAN_NIGHT)
        drawHeader(canvas, stats.periodLabel, PAPER_CREAM)

        canvas.drawText("Routes", 96f, 340f, paint(SKY_ACCENT, 40f, bold = true))
        canvas.drawText(
            "%,.0f km in the air".format(Locale.US, stats.totalFlightKm),
            96f,
            455f,
            paint(PAPER_CREAM, 88f, bold = true)
        )

        val mapTop = 580f
        val mapH = 760f
        val mapFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1F3652.toInt() }
        for (ring in worldMap.rings) {
            if (ring.size < 6) continue
            val path = Path()
            val x0 = ((ring[0] + 180f) / 360f) * WIDTH
            val y0 = mapTop + ((78f - ring[1].coerceIn(-60f, 78f)) / 138f) * mapH
            path.moveTo(x0, y0)
            var i = 2
            while (i < ring.size) {
                val x = ((ring[i] + 180f) / 360f) * WIDTH
                val y = mapTop + ((78f - ring[i + 1].coerceIn(-60f, 78f)) / 138f) * mapH
                path.lineTo(x, y)
                i += 2
            }
            path.close()
            canvas.drawPath(path, mapFill)
        }

        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MINT_ACCENT; alpha = 190; style = Paint.Style.STROKE; strokeWidth = 5f; strokeCap = Paint.Cap.ROUND
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PAPER_CREAM }
        for (route in stats.flightRoutes) {
            val sx = ((route.start.lng.toFloat() + 180f) / 360f) * WIDTH
            val sy = mapTop + ((78f - route.start.lat.toFloat().coerceIn(-60f, 78f)) / 138f) * mapH
            val ex = ((route.end.lng.toFloat() + 180f) / 360f) * WIDTH
            val ey = mapTop + ((78f - route.end.lat.toFloat().coerceIn(-60f, 78f)) / 138f) * mapH
            val dist = hypot(ex - sx, ey - sy)
            val cx = (sx + ex) / 2f
            val cy = (sy + ey) / 2f - min(dist * 0.28f, 160f)
            val p = Path().apply { moveTo(sx, sy); quadTo(cx, cy, ex, ey) }
            canvas.drawPath(p, arcPaint)
            canvas.drawCircle(sx, sy, 8f, dotPaint)
            canvas.drawCircle(ex, ey, 8f, dotPaint)
        }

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

    private fun drawCities(canvas: Canvas, stats: WrappedStats) {
        canvas.drawColor(SLATE_NIGHT)
        drawHeader(canvas, stats.periodLabel, PAPER_CREAM)

        canvas.drawText("Cities", 96f, 340f, paint(SAND_ACCENT, 40f, bold = true))
        canvas.drawText("${stats.cities.size} places away from home", 96f, 445f, paint(PAPER_CREAM, 76f, bold = true))

        var x = 96f
        var y = 600f
        val chipH = 88f
        val chipBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; alpha = 24 }
        val chipText = paint(PAPER_CREAM, 42f, bold = true)

        for (city in stats.cities.take(18)) {
            val label = "${city.flagEmoji} ${city.name}"
            val w = chipText.measureText(label) + 56f
            if (x + w > WIDTH - 96f) {
                x = 96f
                y += chipH + 24f
            }
            if (y > HEIGHT - 220f) break
            canvas.drawRoundRect(RectF(x, y, x + w, y + chipH), 28f, 28f, chipBg)
            canvas.drawText(label, x + 28f, y + 57f, chipText)
            x += w + 20f
        }
        drawFooter(canvas, PAPER_CREAM)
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

        // Split bar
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

        // Two clean comparison cards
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

    private fun drawRecapPoster(canvas: Canvas, stats: WrappedStats) {
        canvas.drawColor(INK_DARK)

        val card = RectF(84f, 360f, WIDTH - 84f, 1520f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PAPER_CREAM }
        canvas.drawRoundRect(card, 56f, 56f, cardPaint)

        val left = 148f
        val right = WIDTH - 148f
        canvas.drawText("Map Wrapped", left, 470f, paint(MUTED_DARK, 34f, bold = true))
        canvas.drawText(
            stats.periodLabel,
            right,
            470f,
            paint(INK_DARK, 38f, bold = true).apply { textAlign = Paint.Align.RIGHT }
        )

        canvas.drawText(stats.persona.title, left, 600f, paint(INK_DARK, 88f, bold = true))

        val div = Paint().apply { color = INK_DARK; alpha = 30; strokeWidth = 3f }
        canvas.drawLine(left, 670f, right, 670f, div)

        canvas.drawText("%,.0f km".format(Locale.US, stats.totalDistanceKm), left, 785f, paint(INK_DARK, 58f, bold = true))
        canvas.drawText("Distance", left, 838f, paint(MUTED_DARK, 32f))

        canvas.drawText("${stats.totalCountriesCount}", left + 350f, 785f, paint(INK_DARK, 58f, bold = true))
        canvas.drawText("Countries", left + 350f, 838f, paint(MUTED_DARK, 32f))

        canvas.drawText("%,.0f km".format(Locale.US, stats.humanPowered.totalKm), left + 600f, 785f, paint(INK_DARK, 58f, bold = true))
        canvas.drawText("Human power", left + 600f, 838f, paint(MUTED_DARK, 32f))

        if (stats.cities.isNotEmpty()) {
            canvas.drawLine(left, 915f, right, 915f, div)
            canvas.drawText("Cities", left, 985f, paint(MUTED_DARK, 32f, bold = true))
            val cityNames = stats.cities.take(8).map { it.name }
            val line1 = cityNames.take(4).joinToString(" · ")
            val line2 = cityNames.drop(4).joinToString(" · ")
            canvas.drawText(line1, left, 1055f, paint(INK_DARK, 38f))
            if (line2.isNotBlank()) {
                canvas.drawText(line2, left, 1115f, paint(INK_DARK, 38f))
            }
        }

        if (stats.totalCountriesCount > 0) {
            val flags = stats.countriesByContinent
                .flatMap { it.countries }
                .take(14)
                .joinToString(" ") { it.flagEmoji }
            canvas.drawText(flags, left, 1280f, paint(INK_DARK, 46f))
        }

        canvas.drawText("github.com/jeckyllX/map_wrapped", left, 1455f, paint(MUTED_DARK, 28f))
    }
}
