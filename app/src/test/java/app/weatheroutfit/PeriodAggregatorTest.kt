package app.weatheroutfit

import app.weatheroutfit.domain.model.DayPart
import app.weatheroutfit.domain.model.RainIntensity
import app.weatheroutfit.domain.model.WeatherCondition
import app.weatheroutfit.domain.weather.Coverage
import app.weatheroutfit.domain.weather.PeriodAggregator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PeriodAggregatorTest {
    private val h = Fx.HOUR

    @Test fun `boundary hour is counted in exactly one window`() {
        val slots = (0 until 24).map { Fx.slot(it * h, temp = it.toDouble()) }
        val a = PeriodAggregator.aggregate(Fx.window(DayPart.MORNING, 0, 0, 6 * h), slots, Fx.capsFull)
        val b = PeriodAggregator.aggregate(Fx.window(DayPart.DAYTIME, 0, 6 * h, 12 * h), slots, Fx.capsFull)
        assertEquals(5.0, a.tempMaxC!!, 0.0)   // hour 6 belongs to b, not a
        assertEquals(6.0, b.tempMinC!!, 0.0)
    }

    @Test fun `no data gives NONE coverage - nothing is invented`() {
        val p = PeriodAggregator.aggregate(Fx.window(end = 12 * h), emptyList(), Fx.capsFull)
        assertEquals(Coverage.NONE, p.coverage)
        assertNull(p.tempMinC); assertNull(p.popMaxPercent); assertNull(p.rainIntensity)
    }

    @Test fun `partial coverage is reported`() {
        val slots = (0 until 6).map { Fx.slot(it * h) }
        assertEquals(Coverage.PARTIAL, PeriodAggregator.aggregate(Fx.window(end = 12 * h), slots, Fx.capsFull).coverage)
    }

    @Test fun `pop is the maximum inside the window`() {
        val slots = listOf(Fx.slot(0, pop = 10), Fx.slot(h, pop = 70), Fx.slot(2 * h, pop = 30))
        assertEquals(70, PeriodAggregator.aggregate(Fx.window(end = 3 * h), slots, Fx.capsFull).popMaxPercent)
    }

    @Test fun `intensity comes from hourly mm and total is the sum`() {
        val slots = listOf(Fx.slot(0, precip = 1.0), Fx.slot(h, precip = 8.0), Fx.slot(2 * h, precip = 0.0))
        val p = PeriodAggregator.aggregate(Fx.window(end = 3 * h), slots, Fx.capsFull)
        assertEquals(RainIntensity.HEAVY, p.rainIntensity)
        assertEquals(9.0, p.precipTotalMm!!, 1e-9)
        assertEquals(8.0, p.precipPeakMmPerHour!!, 1e-9)
    }

    @Test fun `3-hour accumulation is converted to mm per hour not treated as hourly`() {
        val slots = listOf(Fx.slot(0, durationMs = 3 * h, precip = 6.0)) // 6 mm over 3 h = 2 mm/h -> light
        val p = PeriodAggregator.aggregate(Fx.window(end = 3 * h), slots, Fx.capsFull)
        assertEquals(RainIntensity.LIGHT, p.rainIntensity)
    }

    @Test fun `source without quantitative rain never reports an intensity`() {
        val slots = listOf(Fx.slot(0, pop = 90, precip = null))
        val p = PeriodAggregator.aggregate(Fx.window(end = h), slots, Fx.capsCwa)
        assertNull(p.rainIntensity)
        assertEquals(90, p.popMaxPercent)
    }

    @Test fun `night window never carries UV`() {
        val slots = listOf(Fx.slot(0, uv = 5.0))
        assertNull(PeriodAggregator.aggregate(Fx.window(DayPart.NIGHT, end = h), slots, Fx.capsFull).uvIndex)
        assertNotNull(PeriodAggregator.aggregate(Fx.window(DayPart.DAYTIME, end = h), slots, Fx.capsFull).uvIndex)
    }

    @Test fun `thunder is kept even when it is not the dominant weather`() {
        val slots = listOf(
            Fx.slot(0, condition = WeatherCondition.CLEAR), Fx.slot(h, condition = WeatherCondition.CLEAR),
            Fx.slot(2 * h, condition = WeatherCondition.CLEAR), Fx.slot(3 * h, condition = WeatherCondition.THUNDERSTORM)
        )
        val p = PeriodAggregator.aggregate(Fx.window(end = 4 * h), slots, Fx.capsFull)
        assertEquals(true, p.hasThunder)
        assertEquals(WeatherCondition.THUNDERSTORM, p.condition)
    }
}
