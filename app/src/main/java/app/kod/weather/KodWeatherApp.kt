package app.kod.weather

import android.app.Application
import app.kod.weather.data.WeatherRepository
import app.kod.weather.data.alerts.AlertsRepository
import app.kod.weather.data.alerts.SmnAlertProvider
import app.kod.weather.data.location.LocationProvider
import app.kod.weather.data.places.PlacesRepository
import app.kod.weather.data.settings.SettingsRepository
import app.kod.weather.data.openmeteo.OpenMeteoApi
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import kotlinx.serialization.json.Json

/** Manual dependency wiring; the app is small enough not to need a DI framework. */
class KodWeatherApp : Application() {

    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    val http by lazy {
        HttpClient(OkHttp) {
            expectSuccess = true
            install(HttpTimeout) {
                requestTimeoutMillis = 20_000
                connectTimeoutMillis = 10_000
            }
            defaultRequest {
                header("User-Agent", "KodWeather/${BuildConfig.VERSION_NAME} (Android weather app)")
            }
        }
    }

    private val openMeteo by lazy { OpenMeteoApi(http) }

    val weatherRepository by lazy { WeatherRepository(openMeteo, filesDir, json) }

    val placesRepository by lazy { PlacesRepository(this, openMeteo, json) }

    val locationProvider by lazy { LocationProvider(this) }

    val settingsRepository by lazy { SettingsRepository(this) }

    val alertsRepository by lazy {
        AlertsRepository(listOf(SmnAlertProvider(http, filesDir)))
    }
}
