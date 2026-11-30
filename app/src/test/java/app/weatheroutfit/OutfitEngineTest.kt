package app.weatheroutfit

import app.weatheroutfit.domain.model.AlertKind
import app.weatheroutfit.domain.model.ColdProfile
import app.weatheroutfit.domain.model.DayPart
import app.weatheroutfit.domain.model.Presentation
import app.weatheroutfit.domain.model.RainIntensity
import app.weatheroutfit.domain.model.WeatherAlert
import app.weatheroutfit.domain.outfit.AdviceKey
import app.weatheroutfit.domain.outfit.AdviceKind
import app.weatheroutfit.domain.outfit.OutfitEngine
import app.weatheroutfit.domain.outfit.TempBand
import app.weatheroutfit.domain.weather.Coverage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OutfitEngineTest {
    private val engine = OutfitEngine(Fx.catalog)
    private fun advise(
        p: app.weatheroutfit.domain.weather.PeriodWeather,
        c: ColdProfile = ColdProfile.NORMAL, g: Presentation = Presentation.MALE
    ) = engine.advise(p, c, g)

    @Test fun `extreme cold at 8_0 for every profile and style shows only the snowman`() {
        for (c in ColdProfile.entries) for (g in Presentation.entries) {
            val a = advise(Fx.period(apparentMin = 8.0), c, g)
            assertEquals(AdviceKind.EXTREME_COLD, a.kind)
            assertEquals(listOf("snowman_set"), a.itemIds)
        }
    }

    @Test fun `8_01 is a normal outfit`() {
        assertEquals(AdviceKind.NORMAL, advise(Fx.period(apparentMin = 8.01)).kind)
    }

    @Test fun `26_5 uses the 27-29 band`() {
        assertEquals(TempBand.B27_29, advise(Fx.period(apparentMin = 26.5)).band)
    }

    @Test fun `cold normal hot always differ in every band and style`() {
        val temps = listOf(31.0, 28.0, 25.0, 22.0, 19.0, 16.0, 13.0, 10.0)
        for (t in temps) for (g in Presentation.entries) {
            val sigs = ColdProfile.entries.map { c ->
                val a = advise(Fx.period(apparentMin = t), c, g)
                a.itemIds to a.optionalItemIds
            }
            assertEquals("t=$t $g", 3, sigs.toSet().size)
        }
    }

    @Test fun `presentation changes style but not the band`() {
        for (t in listOf(31.0, 22.0, 16.0, 10.0)) {
            val m = advise(Fx.period(apparentMin = t), g = Presentation.MALE)
            val f = advise(Fx.period(apparentMin = t), g = Presentation.FEMALE)
            assertEquals(m.band, f.band)
            assertNotEquals("t=$t", m.itemIds to m.optionalItemIds, f.itemIds to f.optionalItemIds)
        }
    }

    @Test fun `light rain adds an umbrella and no warm layer`() {
        val dry = advise(Fx.period(apparentMin = 25.0))
        val wet = advise(Fx.period(apparentMin = 25.0, pop = 70, intensity = RainIntensity.LIGHT))
        assertEquals(dry.band, wet.band)
        assertEquals(dry.itemIds + "acc_umbrella", wet.itemIds)
        assertTrue(AdviceKey.TIP_RAIN_LIGHT in wet.tips)
    }

    @Test fun `heavy rain adds umbrella waterproof shoes and replaces sneakers`() {
        val a = advise(Fx.period(apparentMin = 19.0, pop = 90, intensity = RainIntensity.HEAVY))
        assertTrue("acc_umbrella" in a.itemIds && "shoes_rain" in a.itemIds && "outer_rain" in a.itemIds)
        assertFalse("shoes_sneakers" in a.itemIds)
    }

    @Test fun `heavy rain in hot weather does not force a jacket`() {
        val a = advise(Fx.period(apparentMin = 31.0, pop = 90, intensity = RainIntensity.HEAVY))
        assertFalse("outer_rain" in a.itemIds)
        assertTrue("acc_umbrella" in a.itemIds)
    }

    @Test fun `probability only source never invents an intensity`() {
        val a = advise(Fx.period(apparentMin = 22.0, pop = 85, intensity = null, quantitative = false))
        assertNull(a.rainIntensity)
        assertTrue(AdviceKey.TIP_RAIN_POP_ONLY in a.tips)
        assertTrue(AdviceKey.TIP_NO_RAIN_AMOUNT in a.tips)
        assertTrue(listOf(AdviceKey.TIP_RAIN_LIGHT, AdviceKey.TIP_RAIN_MODERATE, AdviceKey.TIP_RAIN_HEAVY).none { it in a.tips })
    }

    @Test fun `no rain no rain gear`() {
        val a = advise(Fx.period(apparentMin = 22.0, pop = 10, intensity = RainIntensity.NONE))
        assertFalse("acc_umbrella" in a.itemIds)
        assertTrue(a.tips.none { it.name.startsWith("TIP_RAIN") })
    }

    @Test fun `high UV adds hat and sunglasses in daytime`() {
        val a = advise(Fx.period(apparentMin = 28.0, uv = 7.0))
        assertTrue("acc_sun_hat" in a.itemIds && "acc_sunglasses" in a.itemIds)
        assertTrue(AdviceKey.TIP_UV_HIGH in a.tips)
    }

    @Test fun `no sun hat when it is cold even if UV is high`() {
        val a = advise(Fx.period(apparentMin = 10.0, uv = 7.0))
        assertFalse("acc_sun_hat" in a.itemIds)
    }

    @Test fun `night never shows sun protection`() {
        val a = advise(Fx.period(apparentMin = 28.0, uv = 9.0, part = DayPart.NIGHT))
        assertNull(a.uvLevel)
        assertTrue(a.tips.none { it.name.startsWith("TIP_UV") })
    }

    @Test fun `heat reminder is separate from UV`() {
        val a = advise(Fx.period(apparentMin = 31.0, apparentMax = 33.0, uv = 1.0))
        assertTrue(AdviceKey.TIP_HEAT_HYDRATE in a.tips)
        assertTrue(a.tips.none { it.name.startsWith("TIP_UV") })
    }

    @Test fun `strong wind swaps a light jacket for a windbreaker without changing the band`() {
        val calm = advise(Fx.period(apparentMin = 16.0))
        val windy = advise(Fx.period(apparentMin = 16.0, gust = 15.0))
        assertEquals(calm.band, windy.band)
        assertTrue("outer_light" in calm.itemIds)
        assertTrue("outer_windbreaker" in windy.itemIds && "outer_light" !in windy.itemIds)
        assertTrue(AdviceKey.TIP_WIND in windy.tips)
    }

    @Test fun `wind plus rain gives the umbrella warning`() {
        val a = advise(Fx.period(apparentMin = 20.0, wind = 9.0, pop = 80, intensity = RainIntensity.MODERATE))
        assertTrue(AdviceKey.TIP_WIND_RAIN in a.tips)
    }

    @Test fun `official thunder alert shows the safety reminder`() {
        val a = advise(Fx.period(apparentMin = 24.0, alerts = listOf(WeatherAlert(AlertKind.THUNDERSTORM))))
        assertTrue(AdviceKey.ALERT_THUNDER in a.tips)
    }

    @Test fun `forecast thunder adds the thunder tip`() {
        assertTrue(AdviceKey.TIP_THUNDER in advise(Fx.period(apparentMin = 24.0, thunder = true)).tips)
    }

    @Test fun `official heavy rain alert beats a low pop`() {
        val a = advise(Fx.period(apparentMin = 24.0, pop = 10, alerts = listOf(WeatherAlert(AlertKind.HEAVY_RAIN))))
        assertTrue(AdviceKey.TIP_RAIN_HEAVY in a.tips && AdviceKey.ALERT_HEAVY_RAIN in a.tips)
    }

    @Test fun `falls back to actual temperature when feels-like is missing`() {
        val a = advise(Fx.period(apparentMin = null, apparentMax = null, tempMin = 12.0, tempMax = 14.0))
        assertTrue(a.usedFallbackTemp)
        assertEquals(TempBand.B12_14, a.band)
        assertTrue(AdviceKey.NOTE_FALLBACK_TEMP in a.tips)
    }

    @Test fun `period without data gives insufficient data and no outfit`() {
        val a = advise(Fx.period(apparentMin = null, apparentMax = null, tempMin = null, tempMax = null, coverage = Coverage.NONE))
        assertEquals(AdviceKind.INSUFFICIENT_DATA, a.kind)
        assertTrue(a.itemIds.isEmpty())
    }
}
