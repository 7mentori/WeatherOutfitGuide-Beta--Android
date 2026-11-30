package app.weatheroutfit

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ProgressBarRangeInfo
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import app.weatheroutfit.domain.model.ColdProfile
import app.weatheroutfit.domain.model.DailyForecast
import app.weatheroutfit.domain.model.Presentation
import app.weatheroutfit.domain.model.WeatherCondition
import app.weatheroutfit.domain.model.WeatherSource
import app.weatheroutfit.ui.components.ForecastChart
import app.weatheroutfit.ui.components.PreferenceSelectors
import app.weatheroutfit.ui.components.SourceHeader
import app.weatheroutfit.ui.components.WeatherSourceDialog
import app.weatheroutfit.ui.theme.WeatherOutfitTheme
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeControlsUiTest {
    @get:Rule val rule = createComposeRule()
    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun s(id: Int) = ctx.getString(id)

    @Test fun tappingTheSourceNameOpensTheSwitcher() {
        var clicks = 0
        rule.setContent {
            WeatherOutfitTheme(false) {
                SourceHeader(WeatherSource.CWA, 1_700_000_000_000, ZoneId.of("Asia/Taipei"), false, false, { clicks++ }, {})
            }
        }
        rule.onNodeWithText(s(R.string.source_cwa_name)).assertIsDisplayed().performClick()
        assertEquals(1, clicks)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun spinnerOnlyShowsWhileBusy() {
        var busy = androidx.compose.runtime.mutableStateOf(true)
        rule.setContent {
            WeatherOutfitTheme(false) { SourceHeader(WeatherSource.CWA, null, ZoneId.of("UTC"), busy.value, false, {}, {}) }
        }
        rule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
        busy.value = false
        rule.waitForIdle()
        rule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertDoesNotExist()
    }

    @Test fun pickingAnotherSourceReportsIt() {
        var picked: WeatherSource? = null
        rule.setContent { WeatherOutfitTheme(false) { WeatherSourceDialog(WeatherSource.CWA, { picked = it }, {}) } }
        rule.onNodeWithText(s(R.string.source_om_name)).performClick()
        assertEquals(WeatherSource.OPEN_METEO, picked)
    }

    @Test fun profileAndStyleSelectorsAreIndependent() {
        var profile: ColdProfile? = null
        var style: Presentation? = null
        rule.setContent {
            WeatherOutfitTheme(false) {
                PreferenceSelectors(ColdProfile.NORMAL, Presentation.MALE, { profile = it }, { style = it })
            }
        }
        rule.onNodeWithText(s(R.string.profile_hot)).performClick()
        rule.onNodeWithText(s(R.string.style_female)).performClick()
        assertEquals(ColdProfile.HOT, profile)
        assertEquals(Presentation.FEMALE, style)
    }

    @Test fun chartRendersWithMissingValuesAndExplainsTheGap() {
        val days = (0 until 7).map {
            DailyForecast("2026-11-%02d".format(29 + it % 2), if (it == 3) null else 24.0, 18.0, if (it > 2) null else 40, WeatherCondition.RAIN)
        }
        rule.setContent { WeatherOutfitTheme(true) { ForecastChart(days) } }
        rule.onNodeWithText(s(R.string.chart_missing_note)).assertIsDisplayed()
    }
}
