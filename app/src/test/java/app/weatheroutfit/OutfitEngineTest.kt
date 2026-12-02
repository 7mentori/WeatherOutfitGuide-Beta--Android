package app.weatheroutfit

import app.weatheroutfit.domain.model.AlertKind
import app.weatheroutfit.domain.model.ColdProfile
import app.weatheroutfit.domain.model.DayPart
import app.weatheroutfit.domain.model.Presentation
import app.weatheroutfit.domain.model.RainIntensity
import app.weatheroutfit.domain.model.WeatherAlert
import app.weatheroutfit.domain.outfit.AdviceKey
import app.weatheroutfit.domain.outfit.AdviceKind
import app.weatheroutfit.domain.outfit.DataGap
import app.weatheroutfit.domain.outfit.OutfitAdvice
import app.weatheroutfit.domain.outfit.OutfitEngine
import app.weatheroutfit.domain.outfit.TempBand
import app.weatheroutfit.domain.weather.Coverage
import app.weatheroutfit.domain.weather.PeriodWeather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OutfitEngineTest {
    private val engine = OutfitEngine(Fx.catalog)
    private fun advise(p: PeriodWeather, c: ColdProfile = ColdProfile.NORMAL, g: Presentation = Presentation.MALE) =
        engine.advise(p, c, g)
    private fun at(t: Double, c: ColdProfile = ColdProfile.NORMAL, g: Presentation = Presentation.MALE) =
        advise(Fx.period(apparentMin = t), c, g)
    private val longSleeves = listOf("top_long", "top_thin_long", "top_thick_long", "top_sweater", "top_knit_top")

    // ---------------- personal temperature ----------------

    @Test fun `personal temperature is feels-like plus the offset`() {
        assertEquals(18.0, at(20.0, ColdProfile.COLD).personalMinC!!, 1e-9)
        assertEquals(20.0, at(20.0, ColdProfile.NORMAL).personalMinC!!, 1e-9)
        assertEquals(22.0, at(20.0, ColdProfile.HOT).personalMinC!!, 1e-9)
    }

    @Test fun `male and female use the same temperature algorithm`() {
        for (t in listOf(5.0, 14.0, 22.0, 30.0)) {
            val m = at(t, g = Presentation.MALE); val f = at(t, g = Presentation.FEMALE)
            assertEquals(m.band, f.band); assertEquals(m.personalMinC, f.personalMinC); assertEquals(m.layering, f.layering)
        }
    }

    // ---------------- extreme cold (personal MIN <= 8) ----------------

    @Test fun `extreme cold uses the PERSONAL minimum`() {
        assertEquals(AdviceKind.EXTREME_COLD, at(8.0, ColdProfile.NORMAL).kind)
        assertEquals(AdviceKind.EXTREME_COLD, at(10.0, ColdProfile.COLD).kind)   // 10 - 2 = 8
        assertEquals(AdviceKind.NORMAL, at(10.0, ColdProfile.NORMAL).kind)
        assertEquals(AdviceKind.NORMAL, at(8.0, ColdProfile.HOT).kind)           // 8 + 2 = 10 -> cold band, not extreme
        assertEquals(AdviceKind.NORMAL, at(8.01).kind)
    }

    @Test fun `extreme cold gives a concrete full set for both genders - no skirts`() {
        for (g in Presentation.entries) {
            val a = at(0.0, g = g)
            listOf("top_thermal", "top_sweater", "outer_down", "bottom_fleece_pants", "shoes_warm", "acc_scarf", "acc_gloves", "acc_beanie")
                .forEach { assertTrue("$g missing $it", it in a.wearIds) }
            assertTrue(a.altBottomIds.isEmpty())
            assertFalse(a.wearIds.any { it.contains("skirt") })
        }
    }

    @Test fun `extreme cold wins even when the afternoon is warm`() {
        assertEquals(AdviceKind.EXTREME_COLD, advise(Fx.period(apparentMin = 8.0, apparentMax = 25.0)).kind)
    }

    // ---------------- doc section 8 example: feels 17-29, wind 3.0, RH 66, pop 10, UV 5 ----------------

    private val example = Fx.period(apparentMin = 17.0, apparentMax = 29.0, tempMin = 17.0, tempMax = 28.0,
        wind = 3.0, humidity = 66, pop = 10, uv = 5.0)

    @Test fun `the reported 17-29 day never gets long sleeves for any profile or style`() {
        for (c in ColdProfile.entries) for (g in Presentation.entries) {
            val a = advise(example, c, g)
            assertTrue("$c/$g wears ${a.wearIds}", a.wearIds.none { it in longSleeves })
            assertTrue(a.layering)                                  // delta T = 12 >= 8
            assertTrue(AdviceKey.NOTE_LAYERING in a.tips)
        }
    }

    @Test fun `example - normal male`() {
        val a = advise(example)                                     // personal 17 .. 29
        assertEquals(TempBand.HOT, a.band)                          // top follows the maximum (28 < 29 <= 32)
        assertTrue("top_quick_dry" in a.wearIds && "bottom_pants" in a.wearIds && "shoes_sneakers" in a.wearIds)
        assertTrue("outer_light" in a.bringIds && "outer_light" !in a.wearIds)   // 16 < 17 <= 20 -> carry a thin jacket
        assertTrue("acc_sunscreen" in a.sunIds)                     // UV 5
        assertTrue(AdviceKey.TIP_HUMID_BREATHABLE in a.tips)        // RH 66
        assertTrue("acc_umbrella" !in a.bringIds && "acc_umbrella_compact" !in a.optionalIds)  // pop 10
    }

    @Test fun `example - cold male`() {
        val a = advise(example, ColdProfile.COLD)                   // personal 15 .. 27
        assertEquals(TempBand.WARM, a.band)
        assertTrue("top_light_short" in a.wearIds && "bottom_pants" in a.wearIds)
        assertTrue("outer_light" in a.bringIds)                     // 12 < 15 <= 16, delta >= 8 -> carry
    }

    @Test fun `example - hot male offers shorts as an alternative`() {
        val a = advise(example, ColdProfile.HOT)                    // personal 19 .. 31
        assertTrue("top_quick_dry" in a.wearIds && "bottom_light_pants" in a.wearIds)
        assertTrue("bottom_shorts" in a.altBottomIds)
    }

    @Test fun `example - female uses the female database but the same thresholds`() {
        val n = advise(example, ColdProfile.NORMAL, Presentation.FEMALE)
        assertTrue("top_quick_dry" in n.wearIds && "bottom_pants" in n.wearIds)
        assertTrue("bottom_long_skirt" in n.altBottomIds && "bottom_long_skirt" !in n.wearIds)
        val c = advise(example, ColdProfile.COLD, Presentation.FEMALE)
        assertTrue("outer_cardigan" in c.bringIds)                  // 12-16 band: knit cardigan for women
        val h = advise(example, ColdProfile.HOT, Presentation.FEMALE)
        assertTrue("bottom_shorts" in h.altBottomIds && "bottom_short_skirt" in h.altBottomIds)
    }

    // ---------------- top / bottom / outer rules ----------------

    @Test fun `top follows the maximum, bottom and outer follow the minimum`() {
        val a = advise(Fx.period(apparentMin = 10.0, apparentMax = 26.0))   // personal 10 .. 26
        assertEquals(TempBand.WARM, a.band)
        assertTrue("top_light_short" in a.wearIds)
        assertTrue("bottom_thick_pants" in a.wearIds)                       // minimum 10 <= 12
        assertTrue("outer_thick" in a.bringIds)                             // must prepare a warm coat (carried: delta >= 8)
    }

    @Test fun `layering threshold is exactly 8 degrees`() {
        val wide = advise(Fx.period(apparentMin = 15.0, apparentMax = 23.0))
        assertTrue(wide.layering); assertTrue("outer_light" in wide.bringIds); assertTrue("outer_light" !in wide.wearIds)
        val narrow = advise(Fx.period(apparentMin = 15.0, apparentMax = 22.9))
        assertFalse(narrow.layering); assertTrue("outer_light" in narrow.wearIds)
    }

    @Test fun `bottom boundaries follow the personal minimum`() {
        fun bottom(t: Double) = at(t).wearIds.first { it.startsWith("bottom_") }
        assertEquals("bottom_thick_pants", bottom(12.0)); assertEquals("bottom_pants", bottom(12.01))
        assertEquals("bottom_pants", bottom(18.0)); assertEquals("bottom_light_pants", bottom(18.01))
        assertEquals("bottom_light_pants", bottom(24.0)); assertEquals("bottom_light_pants", bottom(26.0))
        assertEquals("bottom_shorts", bottom(30.0))
    }

    @Test fun `light trousers offer shorts as an alternative only when the maximum exceeds 28`() {
        val cool = advise(Fx.period(apparentMin = 20.0, apparentMax = 26.0))
        assertTrue("bottom_shorts" !in cool.altBottomIds)
        val hot = advise(Fx.period(apparentMin = 20.0, apparentMax = 29.0))
        assertTrue("bottom_shorts" in hot.altBottomIds)
    }

    @Test fun `outer layer table by personal minimum`() {
        assertTrue("outer_thick" in at(10.0).wearIds)               // 8-12 must wear (no big swing)
        assertTrue("outer_light" in at(14.0).wearIds)               // 12-16 wear
        assertTrue("outer_light" in at(18.0).bringIds)              // 16-20 recommend carrying
        assertTrue(at(22.0).let { it.bringIds.none { id -> id.startsWith("outer_") } && it.wearIds.none { id -> id.startsWith("outer_") } })
        assertTrue(at(30.0).let { it.bringIds.isEmpty() && it.optionalIds.isEmpty() })
    }

    @Test fun `skirts are never a default for women`() {
        for (c in ColdProfile.entries) for (t in listOf(-5.0, 5.0, 10.0, 14.0, 18.0, 22.0, 26.0, 30.0, 35.0)) {
            val a = advise(Fx.period(apparentMin = t), c, Presentation.FEMALE)
            assertTrue("$c $t", a.wearIds.none { it.contains("skirt") || it.startsWith("legwear_") })
        }
        assertTrue("bottom_long_skirt" in at(14.0, g = Presentation.FEMALE).altBottomIds)
    }

    @Test fun `colder people are never dressed lighter - monotonic warmth`() {
        fun warmth(a: OutfitAdvice) = a.wearIds.sumOf { Fx.catalog.items[it]?.warmth ?: 0 }
        for (g in Presentation.entries) {
            var t = -10.0
            while (t <= 40.0) {
                val c = warmth(at(t, ColdProfile.COLD, g)); val n = warmth(at(t, ColdProfile.NORMAL, g)); val h = warmth(at(t, ColdProfile.HOT, g))
                assertTrue("t=$t $g cold=$c normal=$n", c >= n)
                assertTrue("t=$t $g normal=$n hot=$h", n >= h)
                t += 0.5
            }
        }
    }

    @Test fun `profiles differ where the offset crosses a band`() {
        assertNotEquals(at(15.0, ColdProfile.COLD).wearIds, at(15.0, ColdProfile.HOT).wearIds)
    }

    // ---------------- rain ----------------

    @Test fun `rain probability table`() {
        assertTrue(advise(Fx.period(pop = 19)).let { "acc_umbrella" !in it.bringIds && it.optionalIds.none { id -> id.startsWith("acc_umbrella") } })
        assertTrue("acc_umbrella_compact" in advise(Fx.period(pop = 20)).optionalIds)
        assertTrue("acc_umbrella_compact" in advise(Fx.period(pop = 39)).optionalIds)
        assertTrue("acc_umbrella" in advise(Fx.period(pop = 40)).bringIds)
        assertTrue("outer_rain" !in advise(Fx.period(pop = 59)).bringIds)
        assertTrue(advise(Fx.period(pop = 60)).bringIds.containsAll(listOf("acc_umbrella", "outer_rain")))
        assertTrue(AdviceKey.TIP_RAIN_SHELL in advise(Fx.period(pop = 79)).tips)
        assertTrue(AdviceKey.TIP_RAIN_MUST in advise(Fx.period(pop = 80)).tips)
    }

    @Test fun `rain never changes what you wear for warmth`() {
        val dry = at(22.0)
        val wet = advise(Fx.period(apparentMin = 22.0, pop = 90))
        assertEquals(dry.wearIds, wet.wearIds)
        assertEquals(dry.band, wet.band)
    }

    @Test fun `real hourly intensity decides shoes and shell`() {
        val light = advise(Fx.period(pop = 70, intensity = RainIntensity.LIGHT))
        assertTrue("acc_umbrella" in light.bringIds); assertTrue("shoes_sneakers" in light.wearIds)
        val mod = advise(Fx.period(pop = 70, intensity = RainIntensity.MODERATE))
        assertTrue("shoes_rain" in mod.wearIds && "shoes_sneakers" !in mod.wearIds)
        val heavy = advise(Fx.period(pop = 90, intensity = RainIntensity.HEAVY))
        assertTrue(heavy.bringIds.containsAll(listOf("acc_umbrella", "outer_rain")) && "shoes_rain" in heavy.wearIds)
        assertTrue(AdviceKey.TIP_RAIN_HEAVY in heavy.tips && AdviceKey.TIP_SHOES_GRIP in heavy.tips)
    }

    @Test fun `source without rainfall amounts never invents an intensity and reports the gap`() {
        val a = advise(Fx.period(pop = 85, intensity = null, quantitative = false))
        assertNull(a.rainIntensity)
        assertTrue(AdviceKey.TIP_RAIN_MUST in a.tips)
        assertTrue(listOf(AdviceKey.TIP_RAIN_LIGHT, AdviceKey.TIP_RAIN_MODERATE, AdviceKey.TIP_RAIN_HEAVY).none { it in a.tips })
        assertTrue(DataGap.RAIN_AMOUNT in a.gaps)
        assertFalse(DataGap.RAIN_AMOUNT in advise(Fx.period(pop = 10, quantitative = false)).gaps)
    }

    @Test fun `thunder adds umbrella and safety reminders`() {
        val a = advise(Fx.period(thunder = true))
        assertTrue("acc_umbrella" in a.bringIds)
        assertTrue(AdviceKey.TIP_THUNDER in a.tips && AdviceKey.TIP_SHOES_GRIP in a.tips)
    }

    // ---------------- wind ----------------

    @Test fun `wind class boundaries are left-closed`() {
        fun tips(w: Double) = advise(Fx.period(apparentMin = 17.0, wind = w)).tips
        assertTrue(AdviceKey.TIP_WIND_MODERATE !in tips(4.99))
        assertTrue(AdviceKey.TIP_WIND_MODERATE in tips(5.0))
        assertTrue(AdviceKey.TIP_WIND in tips(8.0) && AdviceKey.TIP_WIND_MODERATE !in tips(8.0))
        assertTrue(AdviceKey.TIP_WIND_GALE in tips(10.0))
    }

    @Test fun `3 m per second is not strong wind and changes nothing`() {
        val calm = advise(Fx.period(apparentMin = 17.0, wind = 1.0)); val breeze = advise(Fx.period(apparentMin = 17.0, wind = 3.0))
        assertEquals(calm.wearIds, breeze.wearIds); assertEquals(calm.bringIds, breeze.bringIds)
        assertTrue(breeze.tips.none { it.name.startsWith("TIP_WIND") })
    }

    @Test fun `moderate wind in cool weather swaps the thin jacket for a windbreaker`() {
        val a = advise(Fx.period(apparentMin = 17.0, wind = 6.0))
        assertTrue("outer_windbreaker" in a.bringIds && "outer_light" !in a.bringIds)
        assertEquals(at(17.0).band, a.band)                          // wind never changes the temperature
    }

    @Test fun `strong wind up to 24 degrees promotes a windbreaker, hot weather only gets the reminder`() {
        val mild = advise(Fx.period(apparentMin = 22.0, wind = 9.0))
        assertTrue("outer_windbreaker" in mild.bringIds)
        val hot = advise(Fx.period(apparentMin = 28.0, wind = 9.0))
        assertTrue(hot.bringIds.none { it.startsWith("outer_") } && AdviceKey.TIP_WIND in hot.tips)
    }

    @Test fun `gusts count and wind with rain warns about the umbrella`() {
        assertTrue(AdviceKey.TIP_WIND in advise(Fx.period(apparentMin = 17.0, wind = 2.0, gust = 14.0)).tips)
        assertTrue(AdviceKey.TIP_WIND_RAIN in advise(Fx.period(apparentMin = 20.0, wind = 9.0, pop = 80)).tips)
    }

    // ---------------- humidity ----------------

    @Test fun `humidity advice is material only and never changes the temperature`() {
        fun a(rh: Int, t: Double = 20.0) = advise(Fx.period(apparentMin = t, humidity = rh))
        assertTrue(a(40).tips.none { it.name.startsWith("TIP_HUMID") })
        assertTrue(a(60).tips.none { it.name.startsWith("TIP_HUMID") })
        assertTrue(AdviceKey.TIP_HUMID_BREATHABLE in a(61).tips)
        assertTrue(AdviceKey.TIP_HUMID_BREATHABLE in a(75).tips)
        assertTrue(AdviceKey.TIP_HUMID_SWEAT in a(80).tips)
        assertTrue(AdviceKey.TIP_HUMID_AVOID_HEAVY in a(90).tips)
        assertEquals(a(40).personalMaxC, a(90).personalMaxC)
    }

    @Test fun `warm and humid prefers a quick-dry top`() {
        val dry = at(26.0); val humid = advise(Fx.period(apparentMin = 26.0, humidity = 75))
        assertTrue("top_light_short" in dry.wearIds)
        assertTrue("top_quick_dry" in humid.wearIds && "top_light_short" !in humid.wearIds)
        assertTrue(AdviceKey.TIP_HUMID_SWEAT in humid.tips)
        assertTrue("top_quick_dry" !in advise(Fx.period(apparentMin = 26.0, humidity = 74)).wearIds)
    }

    // ---------------- UV and heat ----------------

    @Test fun `UV only adds sun protection never warmth and never at night`() {
        val base = at(26.0)
        val uv9 = advise(Fx.period(apparentMin = 26.0, uv = 9.0))
        assertEquals(base.wearIds, uv9.wearIds)
        assertTrue(uv9.sunIds.containsAll(listOf("acc_sun_hat", "acc_sunglasses", "acc_sunscreen")))
        assertTrue("acc_sun_hat" in uv9.illustrationIds)
        assertTrue(advise(Fx.period(apparentMin = 26.0, uv = 3.0)).sunIds == listOf("acc_sunscreen"))
        val night = advise(Fx.period(apparentMin = 26.0, uv = 9.0, part = DayPart.NIGHT))
        assertNull(night.uvLevel); assertTrue(night.sunIds.isEmpty())
    }

    @Test fun `extreme UV adds a sun-protective top only when it is warm enough`() {
        assertTrue("outer_sun_shirt" in advise(Fx.period(apparentMin = 28.0, uv = 11.0)).sunIds)
        assertTrue("outer_sun_shirt" !in advise(Fx.period(apparentMin = 14.0, uv = 11.0)).sunIds)
        assertTrue("acc_sun_hat" !in advise(Fx.period(apparentMin = 10.0, uv = 7.0)).sunIds)
    }

    @Test fun `heat reminder is separate from UV and scorching gets sun advice`() {
        val a = advise(Fx.period(apparentMin = 31.0, apparentMax = 33.0, uv = 1.0))
        assertTrue(AdviceKey.TIP_HEAT_HYDRATE in a.tips && a.tips.none { it.name.startsWith("TIP_UV") })
        val s = at(34.0)
        assertEquals(TempBand.SCORCHING, s.band); assertTrue("top_ultralight" in s.wearIds && "bottom_shorts" in s.wearIds)
        assertTrue(AdviceKey.TIP_SCORCHING in s.tips)
    }

    // ---------------- alerts and missing data ----------------

    @Test fun `official alerts are surfaced and can force rain gear and wind protection`() {
        val rain = advise(Fx.period(pop = 10, alerts = listOf(WeatherAlert(AlertKind.HEAVY_RAIN))))
        assertTrue(AdviceKey.ALERT_HEAVY_RAIN in rain.tips && rain.bringIds.containsAll(listOf("acc_umbrella", "outer_rain")))
        assertTrue(AdviceKey.ALERT_THUNDER in advise(Fx.period(alerts = listOf(WeatherAlert(AlertKind.THUNDERSTORM)))).tips)
        assertTrue(AdviceKey.TIP_WIND in advise(Fx.period(apparentMin = 17.0, alerts = listOf(WeatherAlert(AlertKind.STRONG_WIND)))).tips)
    }

    @Test fun `missing data is named, never invented`() {
        val a = advise(Fx.period(apparentMin = null, apparentMax = null, tempMin = 12.0, tempMax = 14.0,
            humidity = null, wind = null, pop = null, uv = null))
        assertEquals(setOf(DataGap.FEELS_LIKE, DataGap.HUMIDITY, DataGap.WIND, DataGap.POP, DataGap.UV), a.gaps.toSet())
        assertEquals(12.0, a.personalMinC!!, 1e-9)                    // fell back to the actual temperature
        val night = advise(Fx.period(uv = null, part = DayPart.NIGHT))
        assertFalse(DataGap.UV in night.gaps)
    }

    @Test fun `period without data gives insufficient data and no outfit`() {
        val a = advise(Fx.period(apparentMin = null, apparentMax = null, tempMin = null, tempMax = null, coverage = Coverage.NONE))
        assertEquals(AdviceKind.INSUFFICIENT_DATA, a.kind)
        assertTrue(a.wearIds.isEmpty())
    }

    @Test fun `illustration shows what is worn plus hat sunglasses and umbrella but not carried jackets`() {
        val a = advise(Fx.period(apparentMin = 17.0, apparentMax = 29.0, pop = 50, uv = 7.0))
        assertTrue("outer_light" in a.bringIds && "outer_light" !in a.illustrationIds)
        assertTrue("acc_umbrella" in a.illustrationIds && "acc_sun_hat" in a.illustrationIds)
    }
}
