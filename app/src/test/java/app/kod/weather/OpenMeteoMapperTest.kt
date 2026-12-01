package app.kod.weather

import app.kod.weather.data.openmeteo.ForecastResponse
import app.kod.weather.data.openmeteo.toWeather
import app.kod.weather.domain.Place
import app.kod.weather.domain.Weather
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class OpenMeteoMapperTest {
    // Same settings as KodWeatherApp.json.
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true }
    private val place = Place("test", "Comodoro Rivadavia", "Chubut, Argentina", -45.86, -67.48, "AR")

    private fun load(name: String): Weather {
        val text = javaClass.getResource("/openmeteo/$name")!!.readText()
        return json.decodeFromString<ForecastResponse>(text).toWeather(place, LocalDateTime.of(2026, 11, 25, 12, 50), null)
    }

    @Test fun pastDayFeedsYesterdayDaylightOnly() {
        val w = load("forecast_past_day.json")
        assertEquals(LocalDate.of(2026, 11, 25), w.today!!.date)
        assertEquals(2, w.days.size)
        assertEquals(54819.73, w.yesterdayDaylight!!, 0.001)
        assertEquals(54943.29, w.today!!.daylight, 0.001)
    }

    @Test fun hoursStartAtTheCurrentHour() {
        val w = load("forecast_past_day.json")
        assertEquals(LocalDateTime.of(2026, 11, 25, 12, 0), w.hours.first().time)
        assertEquals(3, w.hours.size)
    }

    @Test fun windAloftAndDailyFieldsParse() {
        val w = load("forecast_past_day.json")
        assertEquals(79.0, w.hours[0].windSpeed80m!!, 0.0)
        assertEquals(84.0, w.hours[0].windSpeed120m!!, 0.0)
        assertNull(w.hours[2].windSpeed80m)
        assertEquals(95.0, w.hours[2].windSpeed120m!!, 0.0)
        assertEquals(0, w.hours[2].precipitationProbability)
        assertEquals(6.4, w.days[1].precipitationSum, 0.0)
        assertEquals(248.0, w.days[1].windDirection, 0.0)
        assertEquals(64.0, w.days[1].gustMax, 0.0)
    }

    @Test fun noPastDayMeansNoComparison() {
        val text = javaClass.getResource("/openmeteo/forecast_past_day.json")!!.readText()
        val r = json.decodeFromString<ForecastResponse>(text)
        val d = r.daily
        val trimmed = r.copy(
            daily = d.copy(
                time = d.time.drop(1), weatherCode = d.weatherCode.drop(1), temperatureMax = d.temperatureMax.drop(1),
                temperatureMin = d.temperatureMin.drop(1), precipitationSum = d.precipitationSum.drop(1),
                precipitationProbabilityMax = d.precipitationProbabilityMax.drop(1), windSpeedMax = d.windSpeedMax.drop(1),
                windGustsMax = d.windGustsMax.drop(1), windDirectionDominant = d.windDirectionDominant.drop(1),
                sunrise = d.sunrise.drop(1), sunset = d.sunset.drop(1), daylightDuration = d.daylightDuration.drop(1),
                uvIndexMax = d.uvIndexMax.drop(1),
            ),
        )
        val w = trimmed.toWeather(place, LocalDateTime.of(2026, 11, 25, 12, 50), null)
        assertNull(w.yesterdayDaylight)
        assertEquals(LocalDate.of(2026, 11, 25), w.today!!.date)
    }
}
