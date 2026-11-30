package app.weatheroutfit.domain.weather

import app.weatheroutfit.domain.model.AlertKind
import app.weatheroutfit.domain.model.CompassDirection
import app.weatheroutfit.domain.model.DayPart
import app.weatheroutfit.domain.model.ForecastSlot
import app.weatheroutfit.domain.model.RainIntensity
import app.weatheroutfit.domain.model.SourceCapabilities
import app.weatheroutfit.domain.model.UvKind
import app.weatheroutfit.domain.model.WeatherAlert
import app.weatheroutfit.domain.model.WeatherCondition
import app.weatheroutfit.domain.time.PeriodWindow
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class Coverage { FULL, PARTIAL, NONE }

data class PeriodWeather(
    val window: PeriodWindow,
    val coverage: Coverage,
    val tempMinC: Double?,
    val tempMaxC: Double?,
    val apparentMinC: Double?,
    val apparentMaxC: Double?,
    /** Highest probability inside the window = period RISK value (not a per-hour probability). */
    val popMaxPercent: Int?,
    val precipTotalMm: Double?,
    val precipPeakMmPerHour: Double?,
    /** null = source has no quantitative rain data => intensity must not be guessed. */
    val rainIntensity: RainIntensity?,
    val windMaxMs: Double?,
    val gustMaxMs: Double?,
    val windDirection: CompassDirection?,
    val humidityPercent: Int?,
    val uvIndex: Double?,
    val uvIsWindowPeak: Boolean,
    val condition: WeatherCondition,
    val hasThunder: Boolean,
    val alerts: List<WeatherAlert>,
    val hasQuantitativePrecip: Boolean
)

object PeriodAggregator {

    private const val FULL_COVERAGE_RATIO = 0.95

    fun aggregate(
        window: PeriodWindow,
        slots: List<ForecastSlot>,
        caps: SourceCapabilities,
        alerts: List<WeatherAlert> = emptyList()
    ): PeriodWeather {
        // Left-closed / right-open: a slot belongs to the window that contains its START instant.
        val inWin = slots.filter { it.startMs >= window.startMs && it.startMs < window.endMs }

        val covered = inWin.sumOf { max(0L, min(it.endMs, window.endMs) - it.startMs) }
        val ratio = covered.toDouble() / (window.endMs - window.startMs).toDouble()
        val coverage = when {
            inWin.isEmpty() -> Coverage.NONE
            ratio >= FULL_COVERAGE_RATIO -> Coverage.FULL
            else -> Coverage.PARTIAL
        }

        val precipSlots = inWin.filter { it.precipMm != null }
        val peak = precipSlots.maxOfOrNull { (it.precipMm ?: 0.0) / hoursOf(it) }
        val total = if (precipSlots.isEmpty()) null else precipSlots.sumOf { it.precipMm ?: 0.0 }
        val intensity = if (caps.hasQuantitativePrecip && peak != null) RainAdvisor.intensity(peak) else null

        // UV is never reported for the night window (no sun exposure advice at night).
        val uv = if (window.part == DayPart.NIGHT) null else inWin.mapNotNull { it.uvIndex }.maxOrNull()

        val windiest = inWin.filter { it.windSpeedMs != null }.maxByOrNull { it.windSpeedMs ?: 0.0 }

        return PeriodWeather(
            window = window,
            coverage = coverage,
            tempMinC = inWin.mapNotNull { it.tempMinC }.minOrNull(),
            tempMaxC = inWin.mapNotNull { it.tempMaxC }.maxOrNull(),
            apparentMinC = inWin.mapNotNull { it.apparentMinC }.minOrNull(),
            apparentMaxC = inWin.mapNotNull { it.apparentMaxC }.maxOrNull(),
            popMaxPercent = inWin.mapNotNull { it.popPercent }.maxOrNull(),
            precipTotalMm = total,
            precipPeakMmPerHour = peak,
            rainIntensity = intensity,
            windMaxMs = inWin.mapNotNull { it.windSpeedMs }.maxOrNull(),
            gustMaxMs = inWin.mapNotNull { it.windGustMs }.maxOrNull(),
            windDirection = windiest?.windDirection,
            humidityPercent = inWin.mapNotNull { it.humidityPercent }.average().takeIf { !it.isNaN() }?.roundToInt(),
            uvIndex = uv,
            uvIsWindowPeak = caps.uvKind == UvKind.WINDOW_PEAK,
            condition = dominantCondition(inWin),
            hasThunder = inWin.any { it.condition == WeatherCondition.THUNDERSTORM } ||
                alerts.any { it.kind == AlertKind.THUNDERSTORM && overlaps(it, window) },
            alerts = alerts.filter { overlaps(it, window) },
            hasQuantitativePrecip = caps.hasQuantitativePrecip
        )
    }

    private fun hoursOf(s: ForecastSlot): Double = max(1.0 / 60.0, (s.endMs - s.startMs) / 3_600_000.0)

    private fun overlaps(a: WeatherAlert, w: PeriodWindow): Boolean =
        (a.startMs == null || a.startMs < w.endMs) && (a.endMs == null || a.endMs > w.startMs)

    private val severe = listOf(
        WeatherCondition.THUNDERSTORM, WeatherCondition.SNOW, WeatherCondition.HEAVY_RAIN, WeatherCondition.RAIN
    )
    private val skyOrder = listOf(
        WeatherCondition.CLEAR, WeatherCondition.MOSTLY_CLEAR, WeatherCondition.PARTLY_CLOUDY,
        WeatherCondition.CLOUDY, WeatherCondition.OVERCAST
    )

    /** Important phenomena win; light showers/fog need a meaningful share; otherwise the dominant sky state. */
    internal fun dominantCondition(slots: List<ForecastSlot>): WeatherCondition {
        val known = slots.map { it.condition }.filter { it != WeatherCondition.UNKNOWN }
        if (known.isEmpty()) return WeatherCondition.UNKNOWN
        severe.firstOrNull { it in known }?.let { return it }
        val n = known.size.toDouble()
        if (known.count { it == WeatherCondition.SHOWERS } / n >= 0.25) return WeatherCondition.SHOWERS
        if (known.count { it == WeatherCondition.FOG } / n >= 0.34) return WeatherCondition.FOG
        val sky = known.filter { it in skyOrder }
        if (sky.isEmpty()) return known.first()
        // mode; ties resolved towards the cloudier state
        return skyOrder.reversed().maxByOrNull { c -> sky.count { it == c } } ?: sky.first()
    }
}
