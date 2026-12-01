package app.kod.weather.ui.home.cards

import app.kod.weather.ui.theme.Figures
import app.kod.weather.ui.settings.LocalFmt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    val days = weather.days.take(DAYS)
    if (days.isEmpty()) return

    SceneCard {
        CardTitle("$DAYS-day forecast")
        Column {
            days.forEachIndexed { i, day ->
                DayRow(day, if (i == 0) "Today" else day.date.shortDay())
            }
        }
    }
}

private val GLYPH = 22.dp
private val GAP = 6.dp
private val LABEL = 44.dp
private val TEMP = 34.dp

/** Where the condition (line one) and the rain/gust line (line two) both start. */
private val DETAIL_START = GLYPH + GAP + LABEL + GAP

/**
 * Line one: icon, day, condition, high and low. Line two, under the condition: rain on the left,
 * the strongest gust pinned to the right edge so it lines up with the low temperature on every row.
 */
@Composable
private fun DayRow(day: Day, label: String) {
    val p = LocalPalette.current
    val f = LocalFmt.current
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ConditionIcon(day.condition, isDay = true, size = GLYPH)
            Spacer(Modifier.width(GAP))
            Text(
                label,
                style = TextStyle(fontSize = 15.sp, fontWeight = if (label == "Today") FontWeight.Bold else FontWeight.Normal, color = p.onCard),
                maxLines = 1,
                modifier = Modifier.width(LABEL),
            )
            Spacer(Modifier.width(GAP))
            // Daily codes describe the daytime sky, so "Sunny" rather than "Clear".
            Text(
                day.condition.labelFor(isDay = true),
                style = TextStyle(fontSize = 13.sp, color = p.onCardVariant),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                f.temp(day.max),
                style = Figures.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = p.onCard),
                textAlign = TextAlign.End,
                modifier = Modifier.width(TEMP),
            )
            Text(
                f.temp(day.min),
                style = Figures.copy(fontSize = 15.sp, color = p.onCardVariant),
                textAlign = TextAlign.End,
                modifier = Modifier.width(TEMP),
            )
        }
        Row(Modifier.fillMaxWidth().padding(start = DETAIL_START), verticalAlignment = Alignment.CenterVertically) {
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            val strong = day.gustMax >= 50
            val gustColor = if (strong) p.gust else p.onCardVariant
            Canvas(Modifier.padding(start = 8.dp, end = 4.dp).size(12.dp)) {
                windArrow(center, day.windDirection, size.width, gustColor)
            }
            Text(
                buildAnnotatedString {
                    append("gusts ")
                    withStyle(figure) { append(f.windValue(day.gustMax)) }
                    append(" ${f.windUnit} ${WindMath.compassPoint(day.windDirection)}")
                },
                style = TextStyle(fontSize = 12.sp, color = gustColor, fontWeight = if (strong) FontWeight.SemiBold else FontWeight.Normal),
                maxLines = 1,
            )
        }
    }
}
