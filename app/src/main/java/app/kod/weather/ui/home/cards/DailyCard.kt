package app.kod.weather.ui.home.cards

import app.kod.weather.ui.theme.Figures
import app.kod.weather.ui.settings.LocalFmt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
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
private val GAP = 8.dp
private val TEMP = 34.dp

/** The glyphs leave ~3 of 24 units empty on the left; pulling them in lines the icons up with the card title. */
private val GLYPH_INSET = (-2.5).dp

/** Where the day name (line one) and the detail line (line two) both start. */
private val TEXT_START = GLYPH + GLYPH_INSET + GAP

/**
 * Line one: icon, day, high and low. Line two, under the day: condition and rain on the left, the strongest
 * gust on the right with its arrow last, so arrows and text both end on the same edge as the low temperature.
 */
@Composable
private fun DayRow(day: Day, label: String) {
    val p = LocalPalette.current
    val f = LocalFmt.current
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ConditionIcon(day.condition, isDay = true, size = GLYPH, modifier = Modifier.offset(x = GLYPH_INSET))
            Spacer(Modifier.width(GLYPH_INSET + GAP))
            Text(
                label,
                style = TextStyle(fontSize = 15.sp, fontWeight = if (label == "Today") FontWeight.Bold else FontWeight.Normal, color = p.onCard),
                maxLines = 1,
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
        Row(Modifier.fillMaxWidth().padding(start = TEXT_START), verticalAlignment = Alignment.CenterVertically) {
            val figure = SpanStyle(fontFamily = NumberFamily, fontFeatureSettings = TABULAR)
            Text(
                buildAnnotatedString {
                    // Daily codes describe the daytime sky, so "Sunny" rather than "Clear".
                    append(day.condition.labelFor(isDay = true))
                    // Under 10 % the chance is noise; the hourly card hides it the same way.
                    if (day.precipitationProbability >= 10) {
                        append(" · ")
                        withStyle(SpanStyle(color = p.rain)) {
                            withStyle(figure) { append("${day.precipitationProbability}%") }
                            append(" rain")
                            if (day.precipitationSum >= 0.05) {
                                append(" · ")
                                withStyle(figure) { append(f.precip(day.precipitationSum)) }
                            }
                        }
                    }
                },
                style = TextStyle(fontSize = 12.sp, color = p.onCardVariant),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            val strong = day.gustMax >= 50
            val gustColor = if (strong) p.gust else p.onCardVariant
            Text(
                buildAnnotatedString {
                    append("gusts ")
                    withStyle(figure) { append(f.windValue(day.gustMax)) }
                    append(" ${f.windUnit} ${WindMath.compassPoint(day.windDirection)}")
                },
                style = TextStyle(fontSize = 12.sp, color = gustColor, fontWeight = if (strong) FontWeight.SemiBold else FontWeight.Normal),
                maxLines = 1,
                modifier = Modifier.padding(start = 8.dp),
            )
            Canvas(Modifier.padding(start = 5.dp).size(12.dp)) {
                windArrow(center, day.windDirection, size.width, gustColor)
            }
        }
    }
}
