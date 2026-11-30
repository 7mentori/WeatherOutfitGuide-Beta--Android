package app.weatheroutfit.core

import app.weatheroutfit.data.remote.cwa.CwaApi
import app.weatheroutfit.data.remote.openmeteo.GeocodingApi
import app.weatheroutfit.data.remote.openmeteo.OpenMeteoApi
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** No logging interceptor on purpose: the CWA key travels as a query parameter and must not hit logs. */
object NetworkModule {
    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(AppConfig.NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(AppConfig.NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(AppConfig.NETWORK_CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }

    private fun retrofit(baseUrl: String): Retrofit =
        Retrofit.Builder().baseUrl(baseUrl).client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    val cwaApi: CwaApi by lazy { retrofit(AppConfig.CWA_BASE_URL).create(CwaApi::class.java) }
    val openMeteoApi: OpenMeteoApi by lazy { retrofit(AppConfig.OPEN_METEO_FORECAST_BASE_URL).create(OpenMeteoApi::class.java) }
    val geocodingApi: GeocodingApi by lazy { retrofit(AppConfig.OPEN_METEO_GEOCODING_BASE_URL).create(GeocodingApi::class.java) }
}
