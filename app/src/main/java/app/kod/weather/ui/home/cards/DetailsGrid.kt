package app.kod.weather.ui.home.cards

import app.kod.weather.ui.settings.LocalFmt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kod.weather.domain.ComfortMath
import app.kod.weather.domain.Outlook
import app.kod.weather.domain.Weather
import app.kod.weather.ui.scene.LocalPalette
import app.kod.weather.ui.scene.ScenePalette
import app.kod.weather.ui.theme.Figures
import app.kod.weather.ui.whole
import kotlin.math.abs
import kotlin.math.log10

/** Always the same six tiles, in the same order, whatever the weather. */
@Composable
fun DetailsGrid(weather: Weather) {
    val c = weather.current
    val f = LocalFmt.current
    val p = LocalPalette.current
    val next24 = weather.hours.take(24)

    val pressures = weather.hours.take(7).mapNotNull { it.pressure }
    val change = Outlook.pressureChange(weather.hours, 6)
    val pressureCaption = when {
        change == null -> f.pressureUnit
        abs(change) < 0.5 -> "${f.pressureUnit} · steady"
        else -> "${f.pressureUnit} · ${f.pressureDelta(change)} in 6 h"
    }

    val uv = c.uvIndex ?: 0.0
    val uvWindow = Outlook.uvWindow(weather.hours)
    val uvCaption = when {
        uvWindow == null -> ComfortMath.uvLabel(uv)
        uvWindow.startsNow -> "${ComfortMath.uvLabel(uvWindow.peak)} until ${f.hourPhrase(uvWindow.end)}"
        else -> "${ComfortMath.uvLabel(uvWindow.peak)}, ${f.hourPhrase(uvWindow.start)} to ${f.hourPhrase(uvWindow.end)}"
    }

    val aqi = weather.airQuality?.usAqi
    val rain = next24.map { it.precipitation }
    val rainWindow = Outlook.rainWindow(weather.hours)
    val rainCaption = when {
        rainWindow == null -> "No rain expected"
        rainWindow.startsNow -> "Now to ${f.hourPhrase(rainWindow.end)}"
        else -> "${f.hourPhrase(rainWindow.start)} to ${f.hourPhrase(rainWindow.end)}"
    }

    val tiles = listOf(
        Tile("Humidity", "${c.humidity.whole()}%", c.dewPoint?.let { "Dew point ${f.temp(it)}" } ?: "") {
            fillBar(p, (c.humidity / 100).toFloat())
        },
        Tile("Pressure", f.pressureValue(c.pressure), pressureCaption) { sparkline(p, pressures) },
        Tile("UV index", uv.whole(), uvCaption) { uvBands(p, uv) },
        Tile("Air quality", aqi?.toString() ?: "–", aqi?.let { ComfortMath.aqiLabel(it) } ?: "Unavailable") {
            marked(p, aqi?.let { (it / 300f).coerceIn(0f, 1f) })
        },
        Tile(
            "Visibility",
            c.visibility?.let(f::distance) ?: "–",
            c.visibility?.let { if (it >= 10_000) "Clear" else if (it >= 4_000) "Hazy" else "Poor" } ?: "",
        ) {
            // Log scale, 100 m to 50 km: fog, haze and clear air each get a fair share of the track.
            marked(p, c.visibility?.let { (log10(it / 100.0) / log10(500.0)).toFloat().coerceIn(0f, 1f) })
        },
        Tile("Rain next 24 h", f.precip(rain.sum()), rainCaption) { rainBars(p, rain) },
    )

    // One panel with dividers rather than six separate boxes: these are supporting figures.
    val line = p.onCardVariant.copy(alpha = 0.2f)
    SceneCard {
        tiles.chunked(2).forEachIndexed { i, row ->
            if (i > 0) HorizontalDivider(color = line)
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TileView(row[0], Modifier.weight(1f))
                VerticalDivider(color = line)
                TileView(row[1], Modifier.weight(1f))
            }
        }
    }
}

/** [mini] builds its geometry once per size and returns what to draw each time the tile draws. */
private class Tile(
    val label: String,
    val value: String,
    val caption: String,
    val mini: CacheDrawScope.() -> (DrawScope.() -> Unit),
)

@Composable
private fun TileView(tile: Tile, modifier: Modifier) {
    val p = LocalPalette.current
    Column(modifier.padding(vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(tile.label, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = p.onCardVariant))
        Text(tile.value, style = Figures.copy(fontSize = 26.sp, fontWeight = FontWeight.Medium, color = p.onCard))
        Spacer(
            Modifier.fillMaxWidth().height(16.dp).drawWithCache {
                val draw = tile.mini(this)
                onDrawBehind(draw)
            },
        )
        Text(tile.caption, style = TextStyle(fontSize = 13.sp, color = p.onCardVariant))
    }
}

// Mini graphics share one 16dp band: a 6dp track centred at 8dp, markers 5dp in radius.

private fun CacheDrawScope.trackTop() = 5.dp.toPx()
private fun CacheDrawScope.trackHeight() = 6.dp.toPx()

private fun DrawScope.track(p: ScenePalette, top: Float, h: Float) =
    drawRoundRect(p.cardHighlight, Offset(0f, top), Size(size.width, h), CornerRadius(h / 2))

private fun CacheDrawScope.fillBar(p: ScenePalette, fraction: Float): DrawScope.() -> Unit {
    val top = trackTop()
    val h = trackHeight()
    val w = (size.width * fraction.coerceIn(0f, 1f)).coerceAtLeast(h)
    return {
        track(p, top, h)
        drawRoundRect(p.accent, Offset(0f, top), Size(w, h), CornerRadius(h / 2))
    }
}

/** A dot ringed in the card colour at [at] (0..1 along the width), so it stands out on any track. */
private fun DrawScope.marker(p: ScenePalette, at: Float) {
    val r = 5.dp.toPx()
    val c = Offset(r + (size.width - 2 * r) * at.coerceIn(0f, 1f), size.height / 2)
    drawCircle(p.card, r + 2.dp.toPx(), c)
    drawCircle(p.onCard, r, c)
}

/** A track with a marker at [at] (0..1); no marker when the value is missing. */
private fun CacheDrawScope.marked(p: ScenePalette, at: Float?): DrawScope.() -> Unit {
    val top = trackTop()
    val h = trackHeight()
    return {
        track(p, top, h)
        if (at != null) marker(p, at)
    }
}

/** Five bands for the WHO UV categories (0–2, 3–5, 6–7, 8–10, 11+), darker as the risk rises. */
private fun CacheDrawScope.uvBands(p: ScenePalette, uv: Double): DrawScope.() -> Unit {
    val bands = listOf(0.0 to 3.0, 3.0 to 6.0, 6.0 to 8.0, 8.0 to 11.0, 11.0 to 12.0)
    val top = trackTop()
    val h = trackHeight()
    val gap = 2.dp.toPx()
    val scale = size.width / 12f
    val radius = CornerRadius(2.dp.toPx())
    return {
        bands.forEachIndexed { k, (a, b) ->
            drawRoundRect(
                p.onCard.copy(alpha = 0.12f + k * 0.17f),
                Offset((a * scale).toFloat() + gap / 2, top),
                Size(((b - a) * scale).toFloat() - gap, h),
                radius,
            )
        }
        marker(p, (uv / 12).toFloat())
    }
}

/** Pressure over the next six hours, at least a 2 hPa span so small wobbles stay small, with a dot at the end. */
private fun CacheDrawScope.sparkline(p: ScenePalette, values: List<Double>): DrawScope.() -> Unit {
    if (values.size < 2) return { track(p, trackTop(), trackHeight()) }
    val mid = (values.max() + values.min()) / 2
    val span = (values.max() - values.min()).coerceAtLeast(2.0)
    val pad = 3.dp.toPx()
    val dx = (size.width - 2 * pad) / (values.size - 1)
    fun pt(i: Int) = Offset(pad + i * dx, (size.height / 2 - (values[i] - mid) / span * (size.height - 2 * pad)).toFloat())
    val path = Path().apply {
        moveTo(pt(0).x, pt(0).y)
        for (i in 1 until values.size) {
            val a = pt(i - 1)
            val b = pt(i)
            val m = (a.x + b.x) / 2
            cubicTo(m, a.y, m, b.y, b.x, b.y)
        }
    }
    val end = pt(values.size - 1)
    val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
    return {
        drawPath(path, p.onCard, style = stroke)
        drawCircle(p.onCard, 3.dp.toPx(), end)
    }
}

/** One bar per hour; empty hours keep a faint 1dp stub so the time axis stays readable. */
private fun CacheDrawScope.rainBars(p: ScenePalette, mm: List<Double>): DrawScope.() -> Unit {
    if (mm.isEmpty()) return {}
    // At least 1 mm full scale, so a trace of drizzle doesn't look like a downpour.
    val scale = mm.max().coerceAtLeast(1.0)
    val slot = size.width / mm.size
    val barW = (slot - 1.5.dp.toPx()).coerceAtLeast(1f)
    val maxH = size.height - 2.dp.toPx()
    val stub = 1.dp.toPx()
    val wet = mm.indices.filter { mm[it] >= 0.1 }.toSet()
    val dryPath = Path()
    val wetPath = Path()
    mm.forEachIndexed { i, v ->
        val h = if (i in wet) (v / scale * maxH).toFloat().coerceAtLeast(2.dp.toPx()) else stub
        (if (i in wet) wetPath else dryPath).addRect(Rect(i * slot, size.height - h, i * slot + barW, size.height))
    }
    return {
        drawPath(dryPath, p.rain.copy(alpha = 0.25f))
        drawPath(wetPath, p.rain.copy(alpha = 0.85f))
    }
}
