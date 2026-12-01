package app.kod.weather.ui.home.cards

import app.kod.weather.ui.theme.Figures
import app.kod.weather.ui.settings.LocalFmt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kod.weather.domain.Day
import app.kod.weather.domain.Weather
import app.kod.weather.domain.WindMath
import app.kod.weather.domain.labelFor
import app.kod.weather.ui.theme.NumberFamily
import app.kod.weather.ui.theme.TABULAR
import app.kod.weather.ui.scene.LocalPalette
import app.kod.weather.ui.shortDay

private const val DAYS = 10

@Composable
fun DailyCard(weather: Weather) {
    val p = LocalPalette.current
    val days = weather.days.take(DAYS)
    if (days.isEmpty()) return
    val lowest = days.minOf { it.min }
    val highest = days.maxOf { it.max }

    SceneCard {
        CardTitle("$DAYS-day forecast", "gusts in ${LocalFmt.current.windUnit}")
        Column {
            days.forEachIndexed { i, day ->
                if (i > 0) HorizontalDivider(color = p.onCardVariant.copy(alpha = 0.15f))
                DayRow(day, if (i == 0) "Today" else day.date.shortDay(), lowest, highest)
            }
        }
    }
}

private val GLYPH = 22.dp
private val GLYPH_GAP = 6.dp

/** Line one: what the day looks like and its temperature range. Line two: rain and the strongest gust. */
@Composable
private fun DayRow(day: Day, label: String, lowest: Double, highest: Double) {
    val p = LocalPalette.current
    val f = LocalFmt.current
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GLYPH_GAP)) {
            ConditionIcon(day.condition, isDay = true, size = GLYPH)
            Text(
                label,
                style = TextStyle(fontSize = 15.sp, fontWeight = if (label == "Today") FontWeight.Bold else FontWeight.Normal, color = p.onCard),
                modifier = Modifier.width(44.dp),
            )
            // Daily codes describe the daytime sky, so "Sunny" rather than "Clear".
            Text(
                day.condition.labelFor(isDay = true),
                style = TextStyle(fontSize = 13.sp, color = p.onCardVariant),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(f.temp(day.min), style = Figures.copy(fontSize = 15.sp, color = p.onCardVariant), modifier = Modifier.width(32.dp), textAlign = TextAlign.End)
            RangeBar(day, lowest, highest, Modifier.width(70.dp).height(6.dp))
            Text(f.temp(day.max), style = Figures.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = p.onCard), modifier = Modifier.width(32.dp))
        }
        Row(
            Modifier.padding(start = GLYPH + GLYPH_GAP),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val figure = SpanStyle(fontFamily = NumberFamily, fontFeatureSettings = TABULAR)
            val wet = day.precipitationProbability >= 10
            Text(
                buildAnnotatedString {
                    if (wet) {
                        withStyle(figure) { append("${day.precipitationProbability}%") }
                        append(" rain")
                        if (day.precipitationSum >= 0.05) {
                            append(" · ")
                            withStyle(figure) { append(f.precip(day.precipitationSum)) }
                        }
                    } else {
                        append("Dry")
                    }
                },
                style = TextStyle(fontSize = 12.sp, color = if (wet) p.rain else p.onCardVariant),
            )
            val strong = day.gustMax >= 50
            val gustColor = if (strong) p.gust else p.onCardVariant
            Canvas(Modifier.padding(start = 6.dp).size(12.dp)) {
                windArrow(center, day.windDirection, size.width, gustColor)
            }
            Text(
                buildAnnotatedString {
                    append("gusts ")
                    withStyle(figure) { append(f.windValue(day.gustMax)) }
                    append(" ${WindMath.compassPoint(day.windDirection)}")
                },
                style = TextStyle(fontSize = 12.sp, color = gustColor, fontWeight = if (strong) FontWeight.SemiBold else FontWeight.Normal),
            )
        }
    }
}

@Composable
private fun RangeBar(day: Day, lowest: Double, highest: Double, modifier: Modifier) {
    val p = LocalPalette.current
    Canvas(modifier) {
        val span = (highest - lowest).coerceAtLeast(1.0)
        val start = ((day.min - lowest) / span * size.width).toFloat()
        val end = ((day.max - lowest) / span * size.width).toFloat()
        val r = CornerRadius(size.height / 2)
        drawRoundRect(p.cardHighlight, cornerRadius = r)
        drawRoundRect(
            Brush.horizontalGradient(listOf(tempColor(day.min), tempColor(day.max)), startX = start, endX = end),
            topLeft = Offset(start, 0f),
            size = Size((end - start).coerceAtLeast(size.height), size.height),
            cornerRadius = r,
        )
    }
}

/** Cold blue to hot orange-red. */
private fun tempColor(t: Double): Color = when {
    t <= -10 -> Color(0xFF7FA8E0)
    t <= 0 -> Color(0xFF8EC9E8)
    t <= 10 -> Color(0xFF7FD1B9)
    t <= 18 -> Color(0xFFD9C890)
    t <= 25 -> Color(0xFFF0B060)
    t <= 32 -> Color(0xFFF08A50)
    else -> Color(0xFFE85A4F)
}
