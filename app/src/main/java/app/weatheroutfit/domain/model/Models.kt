package app.weatheroutfit.domain.model

import java.time.ZoneId
import kotlinx.serialization.Serializable

enum class WeatherSource(val id: String) {
    CWA("cwa"),
    OPEN_METEO("open_meteo");

    companion object {
        fun fromId(id: String?): WeatherSource? = entries.firstOrNull { it.id == id }
    }
}

/** App-internal unified condition. Provider codes are converted to this BEFORE choosing an icon / text. */
enum class WeatherCondition {
    CLEAR, MOSTLY_CLEAR, PARTLY_CLOUDY, CLOUDY, OVERCAST,
    SHOWERS, RAIN, HEAVY_RAIN, THUNDERSTORM, SNOW, FOG, UNKNOWN
}

enum class RainIntensity { NONE, LIGHT, MODERATE, HEAVY }
enum class UvKind { NONE, HOURLY, WINDOW_PEAK }
enum class CompassDirection { N, NE, E, SE, S, SW, W, NW }
enum class AlertKind { HEAVY_RAIN, THUNDERSTORM, STRONG_WIND, LOW_TEMPERATURE, HIGH_TEMPERATURE, OTHER }
enum class DayPart { DAYTIME, NIGHT, MORNING }
enum class ColdProfile { COLD, NORMAL, HOT }
enum class Presentation { MALE, FEMALE }
enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class UserSettings(
    val profile: ColdProfile = ColdProfile.NORMAL,
    val presentation: Presentation = Presentation.MALE,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val activeSource: WeatherSource = WeatherSource.CWA,
    val currentLocationId: String? = null
)

data class LocationInfo(
    val id: String,
    val name: String,
    val admin: String?,
    val country: String?,
    val countryCode: String?,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String,
    val isGps: Boolean,
    val cwaCountyKey: String? = null,
    val cwaTownship: String? = null
) {
    val zone: ZoneId
        get() = runCatching { ZoneId.of(timeZoneId) }.getOrElse { ZoneId.systemDefault() }

    companion object {
        const val GPS_ID = "gps"
    }
}

/**
 * One forecast time slot [startMs, endMs). Times are epoch millis (UTC instants) so DST can never
 * corrupt them. null always means "provider did not supply this value" - never a made-up number.
 */
@Serializable
data class ForecastSlot(
    val startMs: Long,
    val endMs: Long,
    val tempMinC: Double? = null,
    val tempMaxC: Double? = null,
    val apparentMinC: Double? = null,
    val apparentMaxC: Double? = null,
    val popPercent: Int? = null,
    /** Accumulated precipitation over the slot in mm; null when the source has no quantitative rain. */
    val precipMm: Double? = null,
    val humidityPercent: Int? = null,
    val windSpeedMs: Double? = null,
    val windGustMs: Double? = null,
    val windDirection: CompassDirection? = null,
    val uvIndex: Double? = null,
    val condition: WeatherCondition = WeatherCondition.UNKNOWN
)

@Serializable
data class DailyForecast(
    /** ISO local date of the forecast location, e.g. 2026-11-28. */
    val dateIso: String,
    val highC: Double? = null,
    val lowC: Double? = null,
    val popPercent: Int? = null,
    val condition: WeatherCondition = WeatherCondition.UNKNOWN
)

@Serializable
data class CurrentWeather(
    val tempC: Double? = null,
    val apparentC: Double? = null,
    val condition: WeatherCondition = WeatherCondition.UNKNOWN,
    val windMs: Double? = null,
    val humidityPercent: Int? = null,
    val timeMs: Long = 0L,
    /** true when derived from the forecast slot covering "now" (CWA has no observation in this dataset). */
    val isForecastDerived: Boolean = true
)

@Serializable
data class SourceCapabilities(
    val hasQuantitativePrecip: Boolean,
    val uvKind: UvKind,
    val hasWindGust: Boolean
)

@Serializable
data class WeatherAlert(
    val kind: AlertKind,
    val startMs: Long? = null,
    val endMs: Long? = null
)

@Serializable
data class WeatherSnapshot(
    val locationId: String,
    val source: WeatherSource,
    val zoneId: String,
    val slots: List<ForecastSlot>,
    val daily: List<DailyForecast>,
    val current: CurrentWeather?,
    val capabilities: SourceCapabilities,
    val alerts: List<WeatherAlert> = emptyList(),
    val coverageStartMs: Long,
    val coverageEndMs: Long
)

/** What the repository hands to the UI: a snapshot plus when it was last successfully fetched. */
data class CachedWeather(val snapshot: WeatherSnapshot, val lastSuccessMs: Long)
