package app.kod.weather.ui.home.cards

import app.kod.weather.ui.settings.LocalFmt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kod.weather.domain.MoonMath
import app.kod.weather.domain.Weather
import app.kod.weather.ui.durationHm
import app.kod.weather.ui.scene.LocalPalette
import app.kod.weather.ui.signedDurationMs
import app.kod.weather.ui.theme.Figures
import app.kod.weather.ui.theme.NumberFamily
import app.kod.weather.ui.theme.TABULAR
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun SunMoonCard(weather: Weather) {
    val p = LocalPalette.current
    val today = weather.today ?: return
    val now = weather.current.time
    val polar = today.daylight <= 0.0
    val allDay = today.daylight >= 86_000
    // Open-Meteo reports 00:00 for both during polar night; hide them.
    val sunrise = today.sunrise.takeUnless { polar || allDay }
    val sunset = today.sunset.takeUnless { polar || allDay }
    val phase = MoonMath.phase(now.toInstant(ZoneOffset.UTC))
    val f = LocalFmt.current

    SceneCard {
        CardTitle("Sun and moon")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            SunRing(
                now = now,
                sunrise = sunrise,
                sunset = sunset,
                nextSunrise = weather.days.getOrNull(1)?.sunrise,
                polar = polar,
                allDay = allDay,
                modifier = Modifier.size(148.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SunTime("Sunrise", sunrise?.let(f::time) ?: "–")
                SunTime("Sunset", sunset?.let(f::time) ?: "–")
                Column {
                    Text(
                        when {
                            polar -> "No daylight today"
                            allDay -> "Daylight all day"
                            else -> "${today.daylight.durationHm()} of daylight"
                        },
                        style = TextStyle(fontSize = 12.sp, color = p.onCardVariant),
                    )
                    val yesterday = weather.yesterdayDaylight
                    if (yesterday != null && !polar && !allDay && yesterday > 0 && yesterday < 86_000) {
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(fontFamily = NumberFamily, fontFeatureSettings = TABULAR, color = p.onCard)) {
                                    append((today.daylight - yesterday).signedDurationMs())
                                }
                                append(" vs yesterday")
                            },
                            style = TextStyle(fontSize = 12.sp, color = p.onCardVariant),
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = p.onCardVariant.copy(alpha = 0.2f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            MoonGlyph(phase, southern = weather.place.latitude < 0, Modifier.size(40.dp))
            Column {
                Text(
                    "${MoonMath.name(phase)} · ${(MoonMath.illumination(phase) * 100).roundToInt()}%",
                    style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Medium, color = p.onCard),
                )
                val days = MoonMath.daysToFull(phase)
                Text(
                    when (days) {
                        0 -> "Full moon tonight"
                        1 -> "Full moon tomorrow"
                        else -> "Full moon in $days days"
                    },
                    style = TextStyle(fontSize = 13.sp, color = p.onCardVariant),
                )
            }
        }
    }
}

@Composable
private fun SunTime(label: String, time: String) {
    val p = LocalPalette.current
    Column {
        Text(label, style = TextStyle(fontSize = 12.sp, color = p.onCardVariant))
        Text(time, style = Figures.copy(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = p.onCard))
    }
}

/** Hours since local midnight, as a fraction. */
private fun LocalDateTime.hourOfDay(): Float = hour + minute / 60f

/**
 * The whole day as a clock face: midnight at the bottom, noon at the top. The daylight arc is faint for
 * the day and solid for the part already gone; the dot is the sun now. Built once per forecast.
 */
@Composable
private fun SunRing(
    now: LocalDateTime,
    sunrise: LocalDateTime?,
    sunset: LocalDateTime?,
    nextSunrise: LocalDateTime?,
    polar: Boolean,
    allDay: Boolean,
    modifier: Modifier,
) {
    val p = LocalPalette.current
    val measurer = rememberTextMeasurer()
    val isUp = allDay || (sunrise != null && sunset != null && now >= sunrise && now < sunset)
    val (big, small) = when {
        polar -> "Polar" to "night"
        allDay -> "Midnight" to "sun"
        sunrise == null || sunset == null -> "" to ""
        isUp -> Duration.between(now, sunset).seconds.toDouble().durationHm() to "of light left"
        else -> {
            val next = if (now < sunrise) sunrise else nextSunrise ?: sunrise.plusDays(1)
            Duration.between(now, next).seconds.toDouble().durationHm() to "until sunrise"
        }
    }
    Spacer(
        modifier.drawWithCache {
            val stroke = 10.dp.toPx()
            val dotR = 8.dp.toPx()
            val c = size.center
            val r = size.minDimension / 2 - dotR - 3.dp.toPx()
            val arcBox = Rect(c, r)
            // Compose angles start at 3 o'clock and run clockwise, so midnight (bottom) is 90°.
            fun angle(h: Float) = 90f + h * 15f
            val labelStyle = Figures.copy(fontSize = 10.sp, color = p.onCardVariant)
            val labels = listOf(0, 6, 12, 18).map { h ->
                val m = measurer.measure("%02d".format(h), labelStyle)
                val a = Math.toRadians(angle(h.toFloat()).toDouble())
                val at = c + Offset((cos(a) * (r - 20.dp.toPx())).toFloat(), (sin(a) * (r - 20.dp.toPx())).toFloat())
                m to at - Offset(m.size.width / 2f, m.size.height / 2f)
            }
            val bigText = measurer.measure(big, Figures.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = p.onCard))
            val smallText = measurer.measure(small, TextStyle(fontSize = 11.sp, color = p.onCardVariant))
            val textTop = c.y - (bigText.size.height + smallText.size.height) / 2f
            val nowA = Math.toRadians(angle(now.hourOfDay()).toDouble())
            val sun = c + Offset((cos(nowA) * r).toFloat(), (sin(nowA) * r).toFloat())
            val ring = Stroke(stroke)
            val arc = Stroke(stroke, cap = StrokeCap.Round)
            onDrawBehind {
                drawCircle(p.onCardVariant.copy(alpha = 0.22f), r, c, style = ring)
                if (allDay) {
                    drawCircle(p.sunInk.copy(alpha = 0.45f), r, c, style = ring)
                } else if (sunrise != null && sunset != null) {
                    val rise = sunrise.hourOfDay()
                    val set = sunset.hourOfDay().let { if (it <= rise) it + 24 else it }
                    drawArc(p.sunInk.copy(alpha = 0.35f), angle(rise), (set - rise) * 15f, false,
                        arcBox.topLeft, arcBox.size, style = arc)
                    val gone = (now.hourOfDay().coerceIn(rise, set) - rise)
                    if (gone > 0f) {
                        drawArc(p.sunInk, angle(rise), gone * 15f, false, arcBox.topLeft, arcBox.size, style = arc)
                    }
                }
                labels.forEach { (m, at) -> drawText(m, topLeft = at) }
                drawText(bigText, topLeft = Offset(c.x - bigText.size.width / 2f, textTop))
                drawText(smallText, topLeft = Offset(c.x - smallText.size.width / 2f, textTop + bigText.size.height))
                drawCircle(p.card, dotR + 3.dp.toPx(), sun)
                drawCircle(if (isUp) p.sunInk else p.onCardVariant, dotR, sun)
            }
        },
    )
}

@Composable
private fun MoonGlyph(phase: Double, southern: Boolean, modifier: Modifier) {
    val p = LocalPalette.current
    Canvas(modifier) {
        val r = size.minDimension / 2
        val disc = Path().apply { addOval(Rect(center, r)) }
        clipPath(disc) {
            // Dark side reads on both light and dark cards.
            drawCircle(androidx.compose.ui.graphics.lerp(p.card, p.onCard, 0.35f), r, center)
            val lit = Color(0xFFF7EBC0)
            // Lit part: full disc minus a shifted shadow disc. Northern view: waxing = right side lit.
            val north = if (phase <= 0.5) -(phase * 4 * r).toFloat() else ((1 - phase) * 4 * r).toFloat()
            val shift = if (southern) -north else north
            val litPath = Path().apply {
                addOval(Rect(center, r))
                val shadow = Path().apply { addOval(Rect(center + Offset(shift, 0f), r * 1.02f)) }
                op(this, shadow, androidx.compose.ui.graphics.PathOperation.Difference)
            }
            drawPath(litPath, lit)
        }
    }
}
