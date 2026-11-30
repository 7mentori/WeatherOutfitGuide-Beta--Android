package app.weatheroutfit.data.remote.cwa

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * DTOs follow the key names in CWA's official product document "預報-精緻化天氣預報-368鄉鎮預報"
 * (revised 2026/01/06): Locations > LocationsName / Location > LocationName, Geocode, Latitude, Longitude,
 * WeatherElement > ElementName, Time > DataTime | StartTime+EndTime, ElementValue (objects with keys such as
 * Temperature, ApparentTemperature, ProbabilityOfPrecipitation, Weather, WeatherCode, UVIndex ...).
 * NOT yet verified against a live response (needs an API key) - see docs/TECHNICAL_SPECIFICATION.md.
 */
@Serializable
data class CwaResponseDto(
    @SerialName("success") val success: String? = null,
    @SerialName("records") val records: CwaRecordsDto? = null
)

@Serializable
data class CwaRecordsDto(@SerialName("Locations") val locations: List<CwaLocationsDto> = emptyList())

@Serializable
data class CwaLocationsDto(
    @SerialName("LocationsName") val locationsName: String? = null,
    @SerialName("Location") val location: List<CwaLocationDto> = emptyList()
)

@Serializable
data class CwaLocationDto(
    @SerialName("LocationName") val locationName: String? = null,
    @SerialName("Geocode") val geocode: String? = null,
    @SerialName("Latitude") val latitude: JsonElement? = null,
    @SerialName("Longitude") val longitude: JsonElement? = null,
    @SerialName("WeatherElement") val weatherElement: List<CwaElementDto> = emptyList()
)

@Serializable
data class CwaElementDto(
    @SerialName("ElementName") val elementName: String? = null,
    @SerialName("Time") val time: List<CwaTimeDto> = emptyList()
)

@Serializable
data class CwaTimeDto(
    @SerialName("DataTime") val dataTime: String? = null,
    @SerialName("StartTime") val startTime: String? = null,
    @SerialName("EndTime") val endTime: String? = null,
    @SerialName("ElementValue") val elementValue: List<Map<String, JsonElement>> = emptyList()
)

interface CwaApi {
    /** datasetId e.g. F-D0047-063 (Taipei 7-day). Authorization may be passed as a query parameter. */
    @GET("api/v1/rest/datastore/{datasetId}")
    suspend fun forecast(
        @Path("datasetId") datasetId: String,
        @Query("Authorization") apiKey: String,
        @Query("LocationName") locationName: String? = null,
        @Query("format") format: String = "JSON"
    ): CwaResponseDto
}
