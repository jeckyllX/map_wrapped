package com.mapwrapped.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.mapwrapped.data.WrappedStats
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Renders any Wrapped slide into a crisp 1080x1920 (9:16 Instagram Story) PNG
 * and shares it via Android's FileProvider + ACTION_SEND (`image/png`).
 */
object SlideImageExporter {

    private const val WIDTH = 1080
    private const val HEIGHT = 1920

    private const val INK_DARK = 0xFF121316.toInt()
    private const val PAPER_CREAM = 0xFFF4F1EA.toInt()
    private const val FOREST_DEEP = 0xFF0E2921.toInt()
    private const val SLATE_NIGHT = 0xFF111824.toInt()
    private const val ESPRESSO_DARK = 0xFF1B1715.toInt()
    private const val PINE_DEEP = 0xFF142E27.toInt()
    private const val MINT_ACCENT = 0xFF34D399.toInt()
    private const val SAND_ACCENT = 0xFFE6C79C.toInt()
    private const val MUTED_LIGHT = 0xFFB0B5C0.toInt()
    private const val MUTED_DARK = 0xFF5A5D66.toInt()

    fun shareSlideImage(context: Context, stats: WrappedStats, pageIndex: Int) {
        val uri = renderToCacheUri(context, stats, pageIndex)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share to Instagram or apps"))
    }

    private fun renderToCacheUri(context: Context, stats: WrappedStats, pageIndex: Int): Uri {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        when (pageIndex) {
            0 -> drawCover(canvas, stats)
            1 -> drawDistance(canvas, stats)
            2 -> drawCountries(canvas, stats)
            3 -> drawCities(canvas, stats)
            4 -> drawModes(canvas, stats)
            5 -> drawFootAndBike(canvas, stats)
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
        val p = paint(fgColor, 28f, bold = false).apply { alpha = 120 }
        canvas.drawText("github.com/jeckyllX/map_wrapped", 96f, HEIGHT - 96f, p)
    }

    private fun drawHeader(canvas: Canvas, periodLabel: String, fgColor: Int) {
        val p = paint(fgColor, 34f, bold = false).apply { alpha = 165 }
        canvas.drawText(periodLabel, 96f, 150f, p)
    }

    private fun drawCover(canvas: Canvas, stats: WrappedStats) {
        canvas.drawColor(INK_DARK)
        drawHeader(canvas, "Map Wrapped", PAPER_CREAM)

        canvas.drawText(stats.periodLabel, 96f, 820f, paint(PAPER_CREAM, 220f, bold = true))
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = MINT_ACCENT; strokeWidth = 8f }
        canvas.drawLine(96f, 890f, 240f, 890f, linePaint)

        val summary = buildList {
            if (stats.totalCountriesCount > 0) {
                add("${stats.totalCountriesCount} ${if (stats.totalCountriesCount == 1) "country" else "countries"}")
            }
            if (stats.cities.isNotEmpty()) {
                add("${stats.cities.size} ${if (stats.cities.size == 1) "city" else "cities"}")
            }
            add("${"%,.0f".format(Locale.US, stats.totalDistanceKm)} km")
        }.joinToString(", ")
        canvas.drawText(summary, 96f, 990f, paint(MUTED_LIGHT, 48f))
        drawFooter(canvas, PAPER_CREAM)
    }

    private fun drawDistance(canvas: Canvas, stats: WrappedStats) {
        canvas.drawColor(FOREST_DEEP)
        drawHeader(canvas, stats.periodLabel, PAPER_CREAM)

        canvas.drawText("Distance", 96f, 680f, paint(MINT_ACCENT, 40f, bold = true))
        canvas.drawText(
            "%,.0f km".format(Locale.US, stats.totalDistanceKm),
            96f,
            850f,
            paint(PAPER_CREAM, 148f, bold = true)
        )
        val earthLine = if (stats.earthCircumferenceRatio >= 1.0) {
            "${"%.1f".format(Locale.US, stats.earthCircumferenceRatio)}× around the Earth"
        } else {
            "${"%.0f".format(Locale.US, stats.earthCircumferenceRatio * 100)}% around the Earth"
        }
        canvas.drawText(earthLine, 96f, 955f, paint(PAPER_CREAM, 52f).apply { alpha = 210 })

        val div = Paint().apply { color = Color.WHITE; alpha = 35; strokeWidth = 3f }
        canvas.drawLine(96f, 1060f, WIDTH - 96f, 1060f, div)

        canvas.drawText("${"%.0f".format(Locale.US, stats.totalMovingHours)} hrs", 96f, 1170f, paint(PAPER_CREAM, 62f, bold = true))
        canvas.drawText("Traveling", 96f, 1225f, paint(PAPER_CREAM, 34f).apply { alpha = 155 })

        canvas.drawText("${stats.activeDaysCount}", 540f, 1170f, paint(PAPER_CREAM, 62f, bold = true))
        canvas.drawText("Days out", 540f, 1225f, paint(PAPER_CREAM, 34f).apply { alpha = 155 })
        drawFooter(canvas, PAPER_CREAM)
    }

    private fun drawCountries(canvas: Canvas, stats: WrappedStats) {
        canvas.drawColor(PAPER_CREAM)
        drawHeader(canvas, stats.periodLabel, INK_DARK)

        canvas.drawText("Countries", 96f, 340f, paint(MUTED_DARK, 40f, bold = true))
        canvas.drawText(
            "${stats.totalCountriesCount} across ${stats.totalContinentsCount} ${if (stats.totalContinentsCount == 1) "continent" else "continents"}",
            96f,
            445f,
            paint(INK_DARK, 76f, bold = true)
        )

        var y = 550f
        val div = Paint().apply { color = INK_DARK; alpha = 32; strokeWidth = 3f }
        val chipBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK_DARK; alpha = 18 }
        val chipText = paint(INK_DARK, 38f, bold = false)

        for (group in stats.countriesByContinent) {
            if (y > HEIGHT - 240f) break
            canvas.drawLine(96f, y, WIDTH - 96f, y, div)
            y += 58f
            canvas.drawText(group.continent, 96f, y, paint(MUTED_DARK, 36f, bold = true))
            canvas.drawText(group.countries.size.toString(), WIDTH - 140f, y, paint(INK_DARK, 36f, bold = true))
            y += 40f

            var x = 96f
            val chipH = 68f
            for (country in group.countries) {
                val label = "${country.flagEmoji} ${country.name}"
                val w = chipText.measureText(label) + 48f
                if (x + w > WIDTH - 96f) {
                    x = 96f
                    y += chipH + 18f
                }
                if (y > HEIGHT - 200f) break
                canvas.drawRoundRect(RectF(x, y, x + w, y + chipH), 22f, 22f, chipBg)
                canvas.drawText(label, x + 24f, y + 46f, chipText)
                x += w + 18f
            }
            y += chipH + 56f
        }
        drawFooter(canvas, INK_DARK)
    }

    private fun drawCities(canvas: Canvas, stats: WrappedStats) {
        canvas.drawColor(SLATE_NIGHT)
        drawHeader(canvas, stats.periodLabel, PAPER_CREAM)

        canvas.drawText("Cities", 96f, 340f, paint(SAND_ACCENT, 40f, bold = true))
        canvas.drawText("${stats.cities.size} away from home", 96f, 445f, paint(PAPER_CREAM, 76f, bold = true))

        var y = 580f
        val div = Paint().apply { color = Color.WHITE; alpha = 22; strokeWidth = 2f }
        val namePaint = paint(PAPER_CREAM, 48f, bold = true)
        val daysPaint = paint(PAPER_CREAM, 38f).apply { alpha = 150; textAlign = Paint.Align.RIGHT }

        stats.cities.take(10).forEachIndexed { idx, city ->
            if (idx > 0) {
                canvas.drawLine(96f, y - 58f, WIDTH - 96f, y - 58f, div)
            }
            canvas.drawText("${city.flagEmoji}  ${city.name}", 96f, y, namePaint)
            val dText = if (city.daysCount == 1) "1 day" else "${city.daysCount} days"
            canvas.drawText(dText, WIDTH - 96f, y, daysPaint)
            y += 110f
        }
        drawFooter(canvas, PAPER_CREAM)
    }

    private fun drawModes(canvas: Canvas, stats: WrappedStats) {
        canvas.drawColor(ESPRESSO_DARK)
        drawHeader(canvas, stats.periodLabel, PAPER_CREAM)

        canvas.drawText("Transport", 96f, 430f, paint(SAND_ACCENT, 40f, bold = true))
        stats.topMode?.let { top ->
            canvas.drawText(
                "${top.category.displayName} · ${top.sharePercent.toInt()}%",
                96f,
                535f,
                paint(PAPER_CREAM, 82f, bold = true)
            )
        }

        var y = 700f
        val namePaint = paint(PAPER_CREAM, 44f, bold = true)
        val kmPaint = paint(PAPER_CREAM, 40f).apply { alpha = 175; textAlign = Paint.Align.RIGHT }
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; alpha = 32 }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SAND_ACCENT }
        val barWidth = WIDTH - 192f

        stats.modeBreakdowns.take(6).forEach { mode ->
            canvas.drawText(mode.category.displayName, 96f, y, namePaint)
            canvas.drawText("%,.0f km".format(Locale.US, mode.distanceKm), WIDTH - 96f, y, kmPaint)
            val top = y + 26f
            canvas.drawRoundRect(RectF(96f, top, 96f + barWidth, top + 18f), 9f, 9f, trackPaint)
            val frac = (mode.sharePercent / 100f).coerceIn(0.03f, 1f)
            canvas.drawRoundRect(RectF(96f, top, 96f + barWidth * frac, top + 18f), 9f, 9f, fillPaint)
            y += 140f
        }
        drawFooter(canvas, PAPER_CREAM)
    }

    private fun drawFootAndBike(canvas: Canvas, stats: WrappedStats) {
        canvas.drawColor(PINE_DEEP)
        drawHeader(canvas, stats.periodLabel, PAPER_CREAM)

        val hp = stats.humanPowered
        canvas.drawText("Foot & bike", 96f, 680f, paint(MINT_ACCENT, 40f, bold = true))
        canvas.drawText(
            "%,.0f km".format(Locale.US, hp.totalKm),
            96f,
            850f,
            paint(PAPER_CREAM, 148f, bold = true)
        )

        val div = Paint().apply { color = Color.WHITE; alpha = 35; strokeWidth = 3f }
        canvas.drawLine(96f, 960f, WIDTH - 96f, 960f, div)

        canvas.drawText("%,.0f km".format(Locale.US, hp.cyclingKm), 96f, 1080f, paint(PAPER_CREAM, 60f, bold = true))
        canvas.drawText("Cycling", 96f, 1135f, paint(PAPER_CREAM, 34f).apply { alpha = 155 })

        canvas.drawText("%,.0f km".format(Locale.US, hp.walkingKm), 540f, 1080f, paint(PAPER_CREAM, 60f, bold = true))
        canvas.drawText("Walking", 540f, 1135f, paint(PAPER_CREAM, 34f).apply { alpha = 155 })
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

        canvas.drawText("%,.0f km".format(Locale.US, stats.humanPowered.totalKm), left + 620f, 785f, paint(INK_DARK, 58f, bold = true))
        canvas.drawText("Foot & bike", left + 620f, 838f, paint(MUTED_DARK, 32f))

        if (stats.cities.isNotEmpty()) {
            canvas.drawLine(left, 915f, right, 915f, div)
            canvas.drawText("Cities", left, 985f, paint(MUTED_DARK, 32f, bold = true))
            val cityNames = stats.cities.take(8).map { it.name }
            val line1 = cityNames.take(4).joinToString(" · ")
            val line2 = cityNames.drop(4).joinToString(" · ")
            canvas.drawText(line1, left, 1055f, paint(INK_DARK, 38f, bold = false))
            if (line2.isNotBlank()) {
                canvas.drawText(line2, left, 1115f, paint(INK_DARK, 38f, bold = false))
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
