package app.weatheroutfit.data.remote.openmeteo

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Query

/** Field names per https://open-meteo.com/en/docs (hourly/daily/current variables). */
@Serializable
data class OpenMeteoResponseDto(
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("utc_offset_seconds") val utcOffsetSeconds: Int = 0,
    val timezone: String? = null,
    val current: OmCurrentDto? = null,
    val hourly: OmHourlyDto? = null,
    val daily: OmDailyDto? = null,
    val error: Boolean? = null,
    val reason: String? = null
)

@Serializable
data class OmCurrentDto(
    val time: Long? = null,
    @SerialName("temperature_2m") val temperature2m: Double? = null,
    @SerialName("apparent_temperature") val apparentTemperature: Double? = null,
    @SerialName("relative_humidity_2m") val humidity: Double? = null,
    @SerialName("weather_code") val weatherCode: Int? = null,
    @SerialName("wind_speed_10m") val windSpeed10m: Double? = null
)

@Serializable
data class OmHourlyDto(
    val time: List<Long> = emptyList(),
    @SerialName("temperature_2m") val temperature2m: List<Double?> = emptyList(),
    @SerialName("apparent_temperature") val apparentTemperature: List<Double?> = emptyList(),
    @SerialName("relative_humidity_2m") val humidity: List<Double?> = emptyList(),
    @SerialName("precipitation_probability") val precipitationProbability: List<Double?> = emptyList(),
    val precipitation: List<Double?> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int?> = emptyList(),
    @SerialName("wind_speed_10m") val windSpeed10m: List<Double?> = emptyList(),
    @SerialName("wind_gusts_10m") val windGusts10m: List<Double?> = emptyList(),
    @SerialName("wind_direction_10m") val windDirection10m: List<Double?> = emptyList(),
    @SerialName("uv_index") val uvIndex: List<Double?> = emptyList()
)

@Serializable
data class OmDailyDto(
    val time: List<Long> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int?> = emptyList(),
    @SerialName("temperature_2m_max") val temperature2mMax: List<Double?> = emptyList(),
    @SerialName("temperature_2m_min") val temperature2mMin: List<Double?> = emptyList(),
    @SerialName("precipitation_probability_max") val precipitationProbabilityMax: List<Double?> = emptyList()
)

interface OpenMeteoApi {
    /**
     * timeformat=unixtime => timestamps are real UTC instants (DST-safe; utc_offset_seconds is fixed at request time).
     * wind_speed_unit=ms  => metres per second. timezone=auto => IANA zone of the coordinates is returned.
     */
    @GET("v1/forecast")
    suspend fun forecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("hourly") hourly: String = HOURLY,
        @Query("daily") daily: String = DAILY,
        @Query("current") current: String = CURRENT,
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 8,
        @Query("timeformat") timeFormat: String = "unixtime",
        @Query("wind_speed_unit") windSpeedUnit: String = "ms"
    ): OpenMeteoResponseDto

    companion object {
        const val HOURLY = "temperature_2m,apparent_temperature,relative_humidity_2m,precipitation_probability," +
            "precipitation,weather_code,wind_speed_10m,wind_gusts_10m,wind_direction_10m,uv_index"
        const val DAILY = "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max"
        const val CURRENT = "temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m"
    }
}
