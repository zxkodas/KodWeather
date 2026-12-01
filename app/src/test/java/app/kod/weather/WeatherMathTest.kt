package app.kod.weather

import app.kod.weather.domain.ComfortMath
import app.kod.weather.domain.Condition
import app.kod.weather.domain.Hour
import app.kod.weather.domain.MoonMath
import app.kod.weather.domain.Outlook
import app.kod.weather.domain.Wind
import app.kod.weather.ui.durationHm
import app.kod.weather.ui.signedDurationMs
import app.kod.weather.domain.WindMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class WeatherMathTest {

    @Test fun compassPoints() {
        assertEquals("N", WindMath.compassPoint(0.0))
        assertEquals("N", WindMath.compassPoint(359.0))
        assertEquals("SSE", WindMath.compassPoint(157.5))
        assertEquals("NNW", WindMath.compassPoint(337.0))
        assertEquals("W", WindMath.compassPoint(-90.0))
    }

    @Test fun beaufortScale() {
        assertEquals(0, WindMath.beaufort(0.5))
        assertEquals(4, WindMath.beaufort(22.0))
        assertEquals(5, WindMath.beaufort(35.0))
        assertEquals(8, WindMath.beaufort(70.0))
        assertEquals(12, WindMath.beaufort(140.0))
    }

    @Test fun windChillMatchesEnvironmentCanadaTable() {
        // EC table: -30 °C at 30 km/h ≈ -46.
        assertEquals(-46.0, ComfortMath.windChill(-30.0, 30.0)!!, 1.0)
        assertNull(ComfortMath.windChill(15.0, 30.0))
        assertNull(ComfortMath.windChill(-5.0, 3.0))
    }

    @Test fun heatIndexMatchesNwsChart() {
        // NWS chart: 32 °C (90 °F) at 60 % ≈ 100 °F ≈ 38 °C.
        assertEquals(38.0, ComfortMath.heatIndex(32.0, 60.0)!!, 1.5)
        assertNull(ComfortMath.heatIndex(20.0, 80.0))
    }

    @Test fun moonPhaseKnownDates() {
        // Full moon on 2024-04-23 23:49 UTC.
        val full = MoonMath.phase(LocalDateTime.of(2024, 4, 23, 23, 49).toInstant(ZoneOffset.UTC))
        assertEquals(0.5, full, 0.03)
        // New moon on 2024-04-08 18:21 UTC (the eclipse).
        val new = MoonMath.phase(LocalDateTime.of(2024, 4, 8, 18, 21).toInstant(ZoneOffset.UTC))
        assertTrue(new < 0.03 || new > 0.97)
    }

    @Test fun daysToFullJustPastFull() {
        // Named "Full moon" a few hours after the exact instant: must not say "in 29 days".
        assertEquals("Full moon", MoonMath.name(0.51))
        assertEquals(0, MoonMath.daysToFull(0.51))
        assertEquals(0, MoonMath.daysToFull(0.49))
        assertEquals(28, MoonMath.daysToFull(0.53))
        assertEquals(14, MoonMath.daysToFull(0.0))
    }

    @Test fun wmoCodes() {
        assertEquals(Condition.Clear, Condition.fromWmo(0))
        assertEquals(Condition.Thunderstorm, Condition.fromWmo(95))
        assertEquals(Condition.HeavySnow, Condition.fromWmo(75))
        assertTrue(Condition.fromWmo(63).isWet)
        assertTrue(Condition.fromWmo(86).isSnowy)
    }

    private val start = LocalDateTime.of(2026, 11, 25, 12, 0)

    private fun hour(
        i: Int,
        speed: Double = 10.0,
        from: Double = 270.0,
        gust: Double = speed * 1.5,
        rain: Double = 0.0,
        uv: Double? = null,
        pressure: Double? = null,
    ) = Hour(
        start.plusHours(i.toLong()), 15.0, 15.0, 0, rain, Condition.PartlyCloudy, true,
        Wind(speed, from, gust), null, null, pressure, uv,
    )

    @Test fun windRoseNamesTheLeadingPoints() {
        val west = (0 until 24).map { hour(it, from = if (it < 14) 270.0 else 292.5) }
        assertEquals("W to WNW", Outlook.dominantPoints(Outlook.windRose(west)))
        val allWest = (0 until 24).map { hour(it, from = 268.0) }
        assertEquals("W", Outlook.dominantPoints(Outlook.windRose(allWest)))
        val calm = (0 until 24).map { hour(it, speed = 0.5) }
        assertEquals("Calm", Outlook.dominantPoints(Outlook.windRose(calm)))
        val swirl = (0 until 16).map { hour(it, from = it * 22.5) }
        assertEquals("Variable", Outlook.dominantPoints(Outlook.windRose(swirl)))
        // Order is clockwise even across north.
        val north = (0 until 24).map { hour(it, from = if (it < 13) 0.0 else 337.5) }
        assertEquals("NNW to N", Outlook.dominantPoints(Outlook.windRose(north)))
    }

    @Test fun peakGustAndPressure() {
        val hours = (0 until 30).map { hour(it, gust = if (it == 5) 126.0 else if (it == 27) 200.0 else 60.0, pressure = 1004.0 - it * 0.5) }
        val peak = Outlook.peakGust(hours)!!
        assertEquals(126.0, peak.hour.wind.gusts, 0.0)
        assertEquals(5, peak.hoursFromNow)
        assertEquals(-3.0, Outlook.pressureChange(hours)!!, 1e-9)
        assertNull(Outlook.pressureChange(hours.take(3)))
    }

    @Test fun uvAndRainWindows() {
        val hours = (0 until 24).map { hour(it, uv = listOf(1.0, 3.5, 6.0, 4.0, 2.0).getOrElse(it) { 0.0 }, rain = if (it in 8..9) 0.4 else 0.0) }
        val uv = Outlook.uvWindow(hours)!!
        assertEquals(start.plusHours(1), uv.start)
        assertEquals(start.plusHours(4), uv.end)
        assertEquals(6.0, uv.peak, 0.0)
        val rain = Outlook.rainWindow(hours)!!
        assertEquals(start.plusHours(8), rain.start)
        assertEquals(start.plusHours(10), rain.end)
        assertNull(Outlook.rainWindow(hours.map { it.copy(precipitation = 0.05) }))
        assertTrue(Outlook.rainWindow(listOf(hour(0, rain = 1.0)))!!.startsNow)
    }

    @Test fun durations() {
        assertEquals("14 h 36 m", 52_560.0.durationHm())
        assertEquals("38 m", 2_280.0.durationHm())
        assertEquals("+1 m 52 s", 112.0.signedDurationMs())
        assertEquals("\u221248 s", (-48.0).signedDurationMs())
    }
}
