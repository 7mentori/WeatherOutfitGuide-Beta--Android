package app.weatheroutfit.data.remote.openmeteo

import app.weatheroutfit.domain.model.CompassDirection
import app.weatheroutfit.domain.model.CurrentWeather
import app.weatheroutfit.domain.model.DailyForecast
import app.weatheroutfit.domain.model.ForecastSlot
import app.weatheroutfit.domain.model.SourceCapabilities
import app.weatheroutfit.domain.model.UvKind
import app.weatheroutfit.domain.model.WeatherCondition
import app.weatheroutfit.domain.model.WeatherError
import app.weatheroutfit.domain.model.WeatherSnapshot
import app.weatheroutfit.domain.model.WeatherSource
import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.roundToInt

object OpenMeteoMapper {
    private const val HOUR_MS = 3_600_000L

    /** WMO weather interpretation codes (Open-Meteo docs) -> app condition. */
    fun condition(code: Int?): WeatherCondition = when (code) {
        0 -> WeatherCondition.CLEAR
        1 -> WeatherCondition.MOSTLY_CLEAR
        2 -> WeatherCondition.PARTLY_CLOUDY
        3 -> WeatherCondition.OVERCAST
        45, 48 -> WeatherCondition.FOG
        51, 53, 55, 56, 57 -> WeatherCondition.SHOWERS
        61, 63, 66, 67 -> WeatherCondition.RAIN
        65 -> WeatherCondition.HEAVY_RAIN
        71, 73, 75, 77, 85, 86 -> WeatherCondition.SNOW
        80, 81 -> WeatherCondition.SHOWERS
        82 -> WeatherCondition.HEAVY_RAIN
        95, 96, 99 -> WeatherCondition.THUNDERSTORM
        else -> WeatherCondition.UNKNOWN
    }

    fun compass(deg: Double?): CompassDirection? {
        if (deg == null || deg.isNaN()) return null
        val idx = (((deg % 360.0) + 360.0) % 360.0 / 45.0).roundToInt() % 8
        return CompassDirection.entries[idx] // N, NE, E, SE, S, SW, W, NW
    }

    fun map(dto: OpenMeteoResponseDto, locationId: String): WeatherSnapshot {
        if (dto.error == true) throw WeatherError.Unknown(dto.reason)
        val h = dto.hourly ?: throw WeatherError.EmptyData
        if (h.time.isEmpty()) throw WeatherError.EmptyData

        // Open-Meteo: precipitation & precipitation_probability are values of the PRECEDING hour, so the value
        // stored at index i+1 describes the slot [time[i], time[i]+1h). Instantaneous variables use index i.
        val slots = h.time.indices.map { i ->
            val start = h.time[i] * 1000L
            val temp = h.temperature2m.getOrNull(i)
            val app = h.apparentTemperature.getOrNull(i)
            ForecastSlot(
                startMs = start, endMs = start + HOUR_MS,
                tempMinC = temp, tempMaxC = temp,
                apparentMinC = app, apparentMaxC = app,
                popPercent = h.precipitationProbability.getOrNull(i + 1)?.roundToInt(),
                precipMm = h.precipitation.getOrNull(i + 1),
                humidityPercent = h.humidity.getOrNull(i)?.roundToInt(),
                windSpeedMs = h.windSpeed10m.getOrNull(i),
                windGustMs = h.windGusts10m.getOrNull(i),
                windDirection = compass(h.windDirection10m.getOrNull(i)),
                uvIndex = h.uvIndex.getOrNull(i),
                condition = condition(h.weatherCode.getOrNull(i))
            )
        }

        val offset = ZoneOffset.ofTotalSeconds(dto.utcOffsetSeconds)
        val d = dto.daily
        val daily = if (d == null) emptyList() else d.time.indices.map { i ->
            DailyForecast(
                // docs: daily unix timestamps must be formatted with utc_offset_seconds to get the local date
                dateIso = Instant.ofEpochSecond(d.time[i]).atOffset(offset).toLocalDate().toString(),
                highC = d.temperature2mMax.getOrNull(i),
                lowC = d.temperature2mMin.getOrNull(i),
                popPercent = d.precipitationProbabilityMax.getOrNull(i)?.roundToInt(),
                condition = condition(d.weatherCode.getOrNull(i))
            )
        }

        val c = dto.current
        val current = if (c != null) {
            CurrentWeather(
                tempC = c.temperature2m, apparentC = c.apparentTemperature, condition = condition(c.weatherCode),
                windMs = c.windSpeed10m, humidityPercent = c.humidity?.roundToInt(),
                timeMs = (c.time ?: slots.first().startMs / 1000L) * 1000L, isForecastDerived = false
            )
        } else null

        return WeatherSnapshot(
            locationId = locationId,
            source = WeatherSource.OPEN_METEO,
            zoneId = dto.timezone ?: "UTC",
            slots = slots,
            daily = daily,
            current = current,
            capabilities = SourceCapabilities(
                hasQuantitativePrecip = h.precipitation.any { it != null },
                uvKind = if (h.uvIndex.any { it != null }) UvKind.HOURLY else UvKind.NONE,
                hasWindGust = h.windGusts10m.any { it != null }
            ),
            coverageStartMs = slots.first().startMs,
            coverageEndMs = slots.last().endMs
        )
    }
}
