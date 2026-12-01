package app.kod.weather.ui.home.cards

import app.kod.weather.ui.settings.LocalFmt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kod.weather.domain.Outlook
import app.kod.weather.domain.Weather
import app.kod.weather.domain.WindMath
import app.kod.weather.ui.scene.LocalPalette
import app.kod.weather.ui.scene.ScenePalette
import app.kod.weather.ui.theme.Figures
import app.kod.weather.ui.theme.NumberFamily
import app.kod.weather.ui.theme.TABULAR
import app.kod.weather.ui.whole
import kotlin.math.cos
import kotlin.math.sin

private val TileShape = RoundedCornerShape(18.dp)
private val TileFill = Color.Black.copy(alpha = 0.16f)

/**
 * The panel the app is built around, so it gets the most weight: its background is a slice of the
 * current sky, the figures are the largest on the page after the hero, and four instrument tiles
 * read the next day's wind. Every drawing is static and cached, so swiping pages never redraws it.
 */
@Composable
fun WindCard(weather: Weather) {
    val p = LocalPalette.current
    val wind = weather.current.wind
    val force = WindMath.beaufort(wind.speed)
    val f = LocalFmt.current

    SceneCard(brush = Brush.verticalGradient(listOf(p.windCard, p.windCardEnd))) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Wind",
                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = p.onWindVariant),
                modifier = Modifier.weight(1f),
            )
            Text(
                "Beaufort $force · ${WindMath.beaufortLabel(force).lowercase()}",
                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = p.onWind),
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        Row {
            Stat("Speed", f.windValue(wind.speed), f.windUnit, Modifier.weight(1f))
            Stat("Gusts", f.windValue(wind.gusts), f.windUnit, Modifier.weight(1f), ScenePalette.SUN)
            Stat("From", WindMath.compassPoint(wind.direction), "${wind.direction.whole()}°", Modifier.weight(1f))
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RoseTile(weather)
            BeaufortTile(force, WindMath.beaufort(wind.gusts))
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HeightTile(weather)
            PeakGustTile(weather)
        }
    }
}

@Composable
private fun Stat(label: String, value: String, unit: String, modifier: Modifier = Modifier, valueColor: Color? = null) {
    val p = LocalPalette.current
    Column(modifier) {
        Text(label, style = TextStyle(fontSize = 12.sp, color = p.onWindVariant))
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontSize = 28.sp, fontFamily = NumberFamily, fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = TABULAR, color = valueColor ?: p.onWind)) { append(value) }
                withStyle(SpanStyle(fontSize = 12.sp, color = p.onWindVariant)) { append(" $unit") }
            },
        )
    }
}

@Composable
private fun RowScope.WindTile(label: String, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    Column(
        Modifier.weight(1f).fillMaxHeight().background(TileFill, TileShape).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, style = TextStyle(fontSize = 12.sp, color = p.onWindVariant))
        content()
    }
}

@Composable
private fun TileCaption(text: String, color: Color? = null) {
    Text(text, style = TextStyle(fontSize = 12.sp, color = color ?: LocalPalette.current.onWindVariant))
}

/** Where the next 24 hours of wind come from: petal length follows the summed speed per sector. */
@Composable
private fun RowScope.RoseTile(weather: Weather) {
    val p = LocalPalette.current
    val hours = weather.hours.take(24)
    val rose = remember(hours) { Outlook.windRose(hours) }
    val caption = remember(rose) { Outlook.dominantPoints(rose) }
    val measurer = rememberTextMeasurer()
    WindTile("Direction, next 24 h") {
        Spacer(
            Modifier
                .size(100.dp)
                .align(Alignment.CenterHorizontally)
                .drawWithCache {
                    val c = size.center
                    val r = 36.dp.toPx()
                    val max = rose.max()
                    // One wedge per sector with wind; at most 16 paths, built once per forecast.
                    val petals = rose.indices.filter { rose[it] > 0 }.map { i ->
                        val weight = (rose[i] / max).toFloat()
                        val len = r * (0.2f + 0.8f * weight)
                        val path = Path().apply {
                            moveTo(c.x, c.y)
                            arcTo(Rect(c, len), (i * 22.5f - 90f) - 9f, 18f, false)
                            close()
                        }
                        path to (0.35f + 0.6f * weight)
                    }
                    val letterStyle = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = p.onWindVariant)
                    val letters = listOf("N" to 0.0, "E" to 90.0, "S" to 180.0, "W" to 270.0).map { (l, deg) ->
                        val m = measurer.measure(l, letterStyle)
                        val a = Math.toRadians(deg)
                        val pos = c + Offset((sin(a) * (r + 9.dp.toPx())).toFloat(), (-cos(a) * (r + 9.dp.toPx())).toFloat())
                        m to pos - Offset(m.size.width / 2f, m.size.height / 2f)
                    }
                    val ring = Stroke(1.dp.toPx())
                    onDrawBehind {
                        drawCircle(p.onWindVariant.copy(alpha = 0.35f), r, c, style = ring)
                        drawCircle(p.onWindVariant.copy(alpha = 0.2f), r / 2, c, style = ring)
                        petals.forEach { (path, alpha) -> drawPath(path, p.onWind.copy(alpha = alpha)) }
                        letters.forEach { (m, at) -> drawText(m, topLeft = at) }
                    }
                },
        )
        TileCaption(if (caption == "Calm" || caption == "Variable") caption else "Mostly $caption")
    }
}

/** The 0–12 scale: filled up to the current force, gust force outlined in the gust colour. */
@Composable
private fun RowScope.BeaufortTile(force: Int, gustForce: Int) {
    val p = LocalPalette.current
    WindTile("Beaufort") {
        Spacer(
            Modifier.fillMaxWidth().height(48.dp).drawWithCache {
                val gap = 3.dp.toPx()
                val barW = (size.width - gap * 12) / 13
                val minH = 8.dp.toPx()
                val radius = CornerRadius(2.dp.toPx())
                val outline = Stroke(1.2.dp.toPx())
                val bars = (0..12).map { i ->
                    val h = minH + (size.height - minH) * i / 12f
                    Offset(i * (barW + gap), size.height - h) to Size(barW, h)
                }
                onDrawBehind {
                    bars.forEachIndexed { i, (at, sz) ->
                        when {
                            i == force -> drawRoundRect(p.onWind, at, sz, radius)
                            i < force -> drawRoundRect(p.onWind.copy(alpha = 0.45f), at, sz, radius)
                            i <= gustForce -> drawRoundRect(ScenePalette.SUN, at, sz, radius, style = outline)
                            else -> drawRoundRect(p.onWindVariant.copy(alpha = 0.35f), at, sz, radius, style = outline)
                        }
                    }
                }
            },
        )
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontSize = 20.sp, fontFamily = NumberFamily, fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = TABULAR, color = p.onWind)) { append("$force") }
                withStyle(SpanStyle(fontSize = 13.sp, color = p.onWind)) { append(" ${WindMath.beaufortLabel(force)}") }
            },
        )
        if (gustForce > force) {
            TileCaption("Gusts reach $gustForce, ${WindMath.beaufortLabel(gustForce).lowercase()}", ScenePalette.SUN)
        }
    }
}

/** Wind now at 120, 80 and 10 m; heights the model doesn't give are left out. */
@Composable
private fun RowScope.HeightTile(weather: Weather) {
    val p = LocalPalette.current
    val f = LocalFmt.current
    val upper = weather.hours.firstOrNull()
    val rows = listOfNotNull(
        upper?.windSpeed120m?.let { "120 m" to it },
        upper?.windSpeed80m?.let { "80 m" to it },
        "10 m" to weather.current.wind.speed,
    )
    val scale = (rows.maxOf { it.second } * 1.1).coerceAtLeast(10.0)
    WindTile("By height") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { (label, kmh) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(label, style = TextStyle(fontSize = 12.sp, color = p.onWindVariant), modifier = Modifier.width(36.dp))
                    val fill = (kmh / scale).toFloat().coerceIn(0f, 1f)
                    val surface = label == "10 m"
                    Spacer(
                        Modifier.weight(1f).height(6.dp).drawBehind {
                            val r = CornerRadius(size.height / 2)
                            drawRoundRect(Color.Black.copy(alpha = 0.22f), cornerRadius = r)
                            drawRoundRect(
                                p.onWind.copy(alpha = if (surface) 1f else 0.7f),
                                size = Size((size.width * fill).coerceAtLeast(size.height), size.height),
                                cornerRadius = r,
                            )
                        },
                    )
                    Text(
                        f.windValue(kmh),
                        style = Figures.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.onWind),
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(28.dp),
                    )
                }
            }
        }
    }
}

/** The strongest gust in the next 24 hours and when it comes. */
@Composable
private fun RowScope.PeakGustTile(weather: Weather) {
    val p = LocalPalette.current
    val f = LocalFmt.current
    val peak = Outlook.peakGust(weather.hours, 24)
    WindTile("Peak gust, 24 h") {
        if (peak == null) {
            TileCaption("No forecast")
            return@WindTile
        }
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontSize = 26.sp, fontFamily = NumberFamily, fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = TABULAR, color = ScenePalette.SUN)) { append(f.windValue(peak.hour.wind.gusts)) }
                withStyle(SpanStyle(fontSize = 12.sp, color = p.onWindVariant)) { append(" ${f.windUnit}") }
            },
        )
        TileCaption(
            when (peak.hoursFromNow) {
                0 -> "Now"
                else -> "${f.hourPhrase(peak.hour.time)}, in ${peak.hoursFromNow} h"
            },
        )
    }
}
