package app.kod.weather.ui.home.cards

import app.kod.weather.ui.theme.Figures
import app.kod.weather.ui.settings.Fmt
import app.kod.weather.ui.settings.LocalFmt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kod.weather.domain.Hour
import app.kod.weather.domain.Weather
import app.kod.weather.ui.scene.LocalPalette
import app.kod.weather.ui.scene.contrast
import app.kod.weather.ui.shortDay
import java.time.LocalTime

private const val HOURS = 24
private const val STEP = 3
private val COLUMN = 52.dp

// Every-third-hour grid rows, top to bottom (dp): time, icon, temperature, rain chance, wind arrow, wind speed.
private const val G_ICON = 22f
private const val G_TEMP = 52f
private const val G_RAIN = 76f
private const val G_ARROW = 94f
private const val G_WIND = 112f
private const val GRID_HEIGHT = 128f

// Rows, top to bottom (dp): time, condition icon, temperature curve, rain chance (only when there is any), wind.
private const val ICON_TOP = 24f
private const val ICON = 22f
private const val CURVE_TOP = 78f
private const val CURVE_BOTTOM = 112f
private const val ROW_AFTER_CURVE = 126f
private const val RAIN_ROW = 22f
private const val WIND_ROW = 32f
private const val RAIN_SHOWN = 10

@Composable
fun HourlyCard(weather: Weather) {
    val p = LocalPalette.current
    val hours = weather.hours.take(HOURS)
    if (hours.isEmpty()) return
    val f = LocalFmt.current
    var expanded by rememberSaveable { mutableStateOf(false) }

    SceneCard {
        CardTitle("Next 24 hours")
        Text(summary(hours, f), style = TextStyle(fontSize = 15.sp, color = p.onCard))
        if (expanded) EveryHour(hours) else EveryThirdHour(hours.filterIndexed { i, _ -> i % STEP == 0 })
        // Accent only where it reads as body text (ContrastTest guarantees 3:1, text wants 4.5:1).
        val linkColor = if (contrast(p.accent, p.card) >= 4.5) p.accent else p.onCard
        TextButton(
            onClick = { expanded = !expanded },
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
        ) {
            Text(
                if (expanded) "Show every 3 hours" else "Show every hour",
                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = linkColor),
            )
        }
    }
}

/**
 * Eight equal columns that fit the card, one per third hour. One Canvas rather than ~50 small composables,
 * so the card costs almost nothing while pages swipe.
 */
@Composable
private fun EveryThirdHour(hours: List<Hour>) {
    val p = LocalPalette.current
    val f = LocalFmt.current
    val measurer = rememberTextMeasurer()
    Canvas(Modifier.fillMaxWidth().height(GRID_HEIGHT.dp)) {
        val col = size.width / hours.size
        val timeStyle = Figures.copy(fontSize = 12.sp, color = p.onCardVariant)
        val wordStyle = TextStyle(fontSize = 12.sp, color = p.onCard, fontWeight = FontWeight.Bold)
        val tempStyle = Figures.copy(fontSize = 16.sp, color = p.onCard, fontWeight = FontWeight.SemiBold)
        val rainStyle = Figures.copy(fontSize = 11.sp, color = p.rain)
        val windStyle = Figures.copy(fontSize = 12.sp, color = p.onCardVariant)
        val iconPx = ICON.dp.toPx()
        hours.forEachIndexed { i, h ->
            val cx = col * i + col / 2
            fun text(s: String, style: TextStyle, top: Float) {
                val m = measurer.measure(s, style)
                drawText(m, topLeft = Offset(cx - m.size.width / 2, top.dp.toPx()))
            }
            // Three-hour steps rarely land on midnight, so the weekday marks the first column of a new day.
            val newDay = i > 0 && h.time.toLocalDate() != hours[i - 1].time.toLocalDate()
            val (label, isWord) = if (newDay) h.time.toLocalDate().shortDay() to true else timeLabel(h, i, f)
            text(label, if (isWord) wordStyle else timeStyle, 0f)
            translate(cx - iconPx / 2, G_ICON.dp.toPx()) { conditionGlyph(h.condition, h.isDay, p, iconPx) }
            text(f.temp(h.temperature), tempStyle, G_TEMP)
            // The row keeps its height when dry, so columns line up across cards and days.
            if (h.precipitationProbability >= RAIN_SHOWN) text("${h.precipitationProbability}%", rainStyle, G_RAIN)
            windArrow(Offset(cx, (G_ARROW + 6.5f).dp.toPx()), h.wind.direction, 13.dp.toPx(), p.onCard)
            text(windLabel(h, i, f), windStyle, G_WIND)
        }
    }
}

/** All 24 hours with the temperature curve, scrolled sideways. */
@Composable
private fun EveryHour(hours: List<Hour>) {
    val p = LocalPalette.current
    val measurer = rememberTextMeasurer()
    val f = LocalFmt.current
    val showRain = hours.any { it.precipitationProbability >= RAIN_SHOWN }
    val windTop = ROW_AFTER_CURVE + if (showRain) RAIN_ROW else 0f

    Canvas(
        Modifier
            .horizontalScroll(rememberScrollState())
            .width(COLUMN * hours.size)
            .height((windTop + WIND_ROW).dp),
    ) {
        val col = COLUMN.toPx()
        fun x(i: Int) = col * i + col / 2
        val minT = hours.minOf { it.temperature }
        val maxT = hours.maxOf { it.temperature }
        val range = (maxT - minT).coerceAtLeast(1.0)
        val top = CURVE_TOP.dp.toPx()
        val bottom = CURVE_BOTTOM.dp.toPx()
        // A flat day sits in the middle of the band instead of on its floor.
        val pad = if (maxT - minT < 1.0) (bottom - top) / 2 else 0f
        fun y(t: Double) = (bottom - pad - (t - minT) / range * (bottom - top - 2 * pad)).toFloat()

        // Smooth curve with level tangents at each hour, so it passes through every point without overshooting.
        val curve = Path()
        hours.forEachIndexed { i, h ->
            if (i == 0) {
                curve.moveTo(x(0), y(h.temperature))
            } else {
                val px = x(i - 1)
                val py = y(hours[i - 1].temperature)
                val cx = x(i)
                val mid = (px + cx) / 2
                curve.cubicTo(mid, py, mid, y(h.temperature), cx, y(h.temperature))
            }
        }
        drawPath(curve, p.onCard.copy(alpha = 0.45f), style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))

        val timeStyle = Figures.copy(fontSize = 12.sp, color = p.onCardVariant)
        // "Now" and weekdays are words, so they use the system font like the 10-day list.
        val wordStyle = TextStyle(fontSize = 12.sp, color = p.onCard, fontWeight = FontWeight.Bold)
        val tempStyle = Figures.copy(fontSize = 15.sp, color = p.onCard, fontWeight = FontWeight.SemiBold)
        val rainStyle = Figures.copy(fontSize = 12.sp, color = p.rain)
        val windStyle = Figures.copy(fontSize = 12.sp, color = p.onCardVariant)
        val iconPx = ICON.dp.toPx()

        hours.forEachIndexed { i, h ->
            val cx = x(i)

            val (label, isWord) = timeLabel(h, i, f)
            val time = measurer.measure(label, if (isWord) wordStyle else timeStyle)
            drawText(time, topLeft = Offset(cx - time.size.width / 2, 0f))

            translate(cx - iconPx / 2, ICON_TOP.dp.toPx()) { conditionGlyph(h.condition, h.isDay, p, iconPx) }

            val ty = y(h.temperature)
            drawCircle(p.onCard, 2.5.dp.toPx(), Offset(cx, ty))
            val temp = measurer.measure(f.temp(h.temperature), tempStyle)
            drawText(temp, topLeft = Offset(cx - temp.size.width / 2, ty - temp.size.height - 3.dp.toPx()))

            if (showRain && h.precipitationProbability >= RAIN_SHOWN) {
                val pct = measurer.measure("${h.precipitationProbability}%", rainStyle)
                drawText(pct, topLeft = Offset(cx - pct.size.width / 2, ROW_AFTER_CURVE.dp.toPx()))
            }

            windArrow(Offset(cx, (windTop + 6f).dp.toPx()), h.wind.direction, 12.dp.toPx(), p.onCard)
            val wind = measurer.measure(windLabel(h, i, f), windStyle)
            drawText(wind, topLeft = Offset(cx - wind.size.width / 2, (windTop + 14f).dp.toPx()))
        }
    }
}

/** "Now" first, the weekday at midnight so the day change is visible, the hour otherwise; true for words. */
private fun timeLabel(h: Hour, index: Int, f: Fmt): Pair<String, Boolean> = when {
    index == 0 -> "Now" to true
    h.time.toLocalTime() == LocalTime.MIDNIGHT -> h.time.toLocalDate().shortDay() to true
    else -> f.hour(h.time) to false
}

/** Wind speed, with the unit on the first column only so the row still says what the numbers are. */
private fun windLabel(h: Hour, index: Int, f: Fmt): String =
    if (index == 0) f.wind(h.wind.speed) else f.windValue(h.wind.speed)

/** One plain sentence about the hours the card shows, agreeing with the rain row under the curve. */
private fun summary(hours: List<Hour>, f: Fmt): String {
    val wetStart = hours.firstOrNull { it.precipitationProbability >= 50 }
    val wettest = hours.maxBy { it.precipitationProbability }
    val peakGust = hours.maxBy { it.wind.gusts }
    val parts = mutableListOf<String>()
    parts += when {
        wetStart != null -> {
            // The condition names what falls only when it is precipitation; a cloudy hour with a high chance is still rain.
            val c = wetStart.condition
            val what = if (c.isWet || c.isSnowy) c.label else if (wetStart.temperature <= 0) "Snow" else "Rain"
            val label = if (wetStart == hours.first()) "now" else "from ${f.time(wetStart.time)}"
            "$what likely $label"
        }
        wettest.precipitationProbability >= RAIN_SHOWN ->
            "Small chance of rain, up to ${wettest.precipitationProbability}% around ${f.time(wettest.time)}"
        else -> "No rain expected in the next 24 hours"
    }
    if (peakGust.wind.gusts >= 40) {
        parts += "gusts up to ${f.wind(peakGust.wind.gusts)} around ${f.time(peakGust.time)}"
    }
    return parts.joinToString(", ") + "."
}
