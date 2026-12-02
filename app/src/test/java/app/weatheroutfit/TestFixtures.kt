package app.weatheroutfit

import app.weatheroutfit.data.local.seed.CatalogMapper
import app.weatheroutfit.data.local.seed.SeedData
import app.weatheroutfit.domain.model.DayPart
import app.weatheroutfit.domain.model.ForecastSlot
import app.weatheroutfit.domain.model.RainIntensity
import app.weatheroutfit.domain.model.SourceCapabilities
import app.weatheroutfit.domain.model.UvKind
import app.weatheroutfit.domain.model.WeatherAlert
import app.weatheroutfit.domain.model.WeatherCondition
import app.weatheroutfit.domain.outfit.OutfitCatalog
import app.weatheroutfit.domain.time.PeriodWindow
import app.weatheroutfit.domain.weather.Coverage
import app.weatheroutfit.domain.weather.PeriodWeather

object Fx {
    val catalog: OutfitCatalog by lazy { CatalogMapper.toCatalog(SeedData.items, SeedData.options, SeedData.modifiers) }

    const val HOUR = 3_600_000L

    fun window(part: DayPart = DayPart.DAYTIME, offset: Int = 0, start: Long = 0L, end: Long = 12 * HOUR) =
        PeriodWindow(part, offset, start, end)

    /** Builds a PeriodWeather directly so engine rules can be tested in isolation. */
    fun period(
        apparentMin: Double? = 20.0,
        apparentMax: Double? = apparentMin,
        tempMin: Double? = apparentMin,
        tempMax: Double? = apparentMax,
        pop: Int? = null,
        intensity: RainIntensity? = null,
        quantitative: Boolean = true,
        wind: Double? = 1.0,
        gust: Double? = null,
        humidity: Int? = 50,
        uv: Double? = null,
        part: DayPart = DayPart.DAYTIME,
        thunder: Boolean = false,
        alerts: List<WeatherAlert> = emptyList(),
        coverage: Coverage = Coverage.FULL,
        condition: WeatherCondition = WeatherCondition.CLEAR
    ) = PeriodWeather(
        window = window(part), coverage = coverage,
        tempMinC = tempMin, tempMaxC = tempMax, apparentMinC = apparentMin, apparentMaxC = apparentMax,
        popMaxPercent = pop, precipTotalMm = null, precipPeakMmPerHour = null, rainIntensity = intensity,
        windMaxMs = wind, gustMaxMs = gust, windDirection = null, humidityPercent = humidity,
        uvIndex = uv, uvIsWindowPeak = false, condition = condition, hasThunder = thunder,
        alerts = alerts, hasQuantitativePrecip = quantitative
    )

    fun slot(
        startMs: Long, durationMs: Long = HOUR, temp: Double? = 20.0, apparent: Double? = temp,
        pop: Int? = null, precip: Double? = null, uv: Double? = null,
        condition: WeatherCondition = WeatherCondition.CLEAR
    ) = ForecastSlot(
        startMs = startMs, endMs = startMs + durationMs, tempMinC = temp, tempMaxC = temp,
        apparentMinC = apparent, apparentMaxC = apparent, popPercent = pop, precipMm = precip,
        uvIndex = uv, condition = condition
    )

    val capsFull = SourceCapabilities(hasQuantitativePrecip = true, uvKind = UvKind.HOURLY, hasWindGust = true)
    val capsCwa = SourceCapabilities(hasQuantitativePrecip = false, uvKind = UvKind.WINDOW_PEAK, hasWindGust = false)
}
