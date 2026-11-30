package app.weatheroutfit.domain.model

sealed class WeatherError(message: String) : Exception(message) {
    data object NoNetwork : WeatherError("no network")
    data object Timeout : WeatherError("timeout")
    data object MissingApiKey : WeatherError("missing CWA api key")
    data object InvalidApiKey : WeatherError("invalid CWA api key")
    data object RateLimited : WeatherError("rate limited")
    data object EmptyData : WeatherError("empty data")
    data object BadFormat : WeatherError("unexpected response format")
    data class Http(val code: Int) : WeatherError("http $code")
    data class UnsupportedLocation(val source: WeatherSource) : WeatherError("unsupported location for ${source.id}")
    data class Unknown(val detail: String?) : WeatherError(detail ?: "unknown")
}
