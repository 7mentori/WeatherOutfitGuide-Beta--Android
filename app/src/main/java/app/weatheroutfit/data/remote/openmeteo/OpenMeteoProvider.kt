package app.weatheroutfit.data.remote.openmeteo

import app.weatheroutfit.data.remote.ProviderResult
import app.weatheroutfit.data.remote.WeatherProvider
import app.weatheroutfit.data.remote.toWeatherError
import app.weatheroutfit.data.remote.withRetry
import app.weatheroutfit.domain.model.LocationInfo
import app.weatheroutfit.domain.model.WeatherSource

class OpenMeteoProvider(private val api: OpenMeteoApi) : WeatherProvider {
    override val source = WeatherSource.OPEN_METEO

    override suspend fun fetch(location: LocationInfo, nowMs: Long): ProviderResult {
        try {
            val dto = withRetry { api.forecast(location.latitude, location.longitude) }
            val snapshot = OpenMeteoMapper.map(dto, location.id)
            return ProviderResult(snapshot, resolvedZoneId = snapshot.zoneId)
        } catch (t: Throwable) {
            throw t.toWeatherError()
        }
    }
}
