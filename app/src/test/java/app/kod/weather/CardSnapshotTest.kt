package app.kod.weather

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.kod.weather.ui.demo.DemoData
import app.kod.weather.ui.home.cards.ComfortCard
import app.kod.weather.ui.home.cards.DailyCard
import app.kod.weather.ui.home.cards.DetailsGrid
import app.kod.weather.ui.home.cards.HourlyCard
import app.kod.weather.ui.home.cards.SunMoonCard
import app.kod.weather.ui.home.cards.WindCard
import app.kod.weather.ui.scene.ScenePalette
import app.kod.weather.ui.scene.SceneSpec
import app.kod.weather.ui.settings.AppSettings
import app.kod.weather.ui.settings.Fmt
import app.kod.weather.ui.settings.LocalFmt
import app.kod.weather.ui.settings.PressureUnit
import app.kod.weather.ui.settings.TempUnit
import app.kod.weather.ui.settings.WindUnit
import app.kod.weather.ui.theme.KodWeatherTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset

/**
 * Composes the home cards below the hero for every demo city and writes one PNG per city to
 * `app/build/card-snapshots/`, for design review without a phone. It passes as long as every card composes
 * and draws; there are no pixel assertions. The gale city is also rendered in imperial units and with the
 * hourly card expanded.
 *
 *     ./gradlew testDebugUnitTest --tests 'app.kod.weather.CardSnapshotTest'
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h3200dp-xxhdpi")
class CardSnapshotTest {
    @get:Rule val compose = createComposeRule()

    private val cities = DemoData.cities(
        today = LocalDate.of(2026, 11, 25),
        now = OffsetDateTime.of(2026, 11, 25, 12, 0, 0, 0, ZoneOffset.ofHours(-3)),
    )
    private val imperial = AppSettings(
        temperature = TempUnit.Fahrenheit, wind = WindUnit.Mph, pressure = PressureUnit.InHg, clock24h = false,
    )

    @Test fun render() {
        val dir = File("build/card-snapshots").apply { mkdirs() }
        var index by mutableIntStateOf(0)
        var settings by mutableStateOf(AppSettings())
        compose.setContent {
            val weather = cities[index].page.weather!!
            val palette = ScenePalette.forSpec(SceneSpec.from(weather))
            KodWeatherTheme(palette) {
                CompositionLocalProvider(LocalFmt provides Fmt(settings)) {
                    // A fresh composition per city, so the hourly card starts collapsed each time.
                    key(index, settings) {
                        Column(
                            Modifier.width(412.dp).background(palette.background).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            HourlyCard(weather)
                            WindCard(weather)
                            DetailsGrid(weather)
                            ComfortCard(weather)
                            SunMoonCard(weather)
                            DailyCard(weather)
                        }
                    }
                }
            }
        }
        fun shoot(name: String) {
            compose.waitForIdle()
            val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
            File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        cities.forEachIndexed { i, city ->
            index = i
            shoot("%02d-%s".format(i + 1, city.page.weather!!.place.name.lowercase().replace(Regex("[^a-z]+"), "-")))
        }
        val gale = cities.indexOfFirst { it.page.weather!!.place.name == "Comodoro Rivadavia" }
        index = gale
        settings = imperial
        shoot("gale-imperial")
        settings = AppSettings()
        compose.waitForIdle()
        compose.onNodeWithText("Show every hour").performClick()
        shoot("gale-hourly-expanded")
    }
}
