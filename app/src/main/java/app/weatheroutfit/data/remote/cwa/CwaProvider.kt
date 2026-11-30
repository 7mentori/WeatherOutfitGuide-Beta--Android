package app.weatheroutfit.data.remote.cwa

import app.weatheroutfit.core.AppConfig
import app.weatheroutfit.data.remote.ProviderResult
import app.weatheroutfit.data.remote.WeatherProvider
import app.weatheroutfit.data.remote.toWeatherError
import app.weatheroutfit.data.remote.withRetry
import app.weatheroutfit.domain.model.LocationInfo
import app.weatheroutfit.domain.model.WeatherError
import app.weatheroutfit.domain.model.WeatherSource
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * Township forecasts from CWA Open Data.
 *  - 3 days / 3-hourly : F-D0047-{001,005,...,085} (per county)  -> temperature, apparent temp, RH, wind, 3h PoP, weather
 *  - 7 days / 12-hourly: F-D0047-{003,007,...,087} (per county)  -> max/min temp, 12h PoP (3 days), UV index, weather
 * No quantitative rainfall exists in these datasets, so rain INTENSITY is never produced for CWA.
 */
class CwaProvider(
    private val api: CwaApi,
    private val apiKey: String
) : WeatherProvider {

    override val source = WeatherSource.CWA

    override suspend fun fetch(location: LocationInfo, nowMs: Long): ProviderResult {
        if (apiKey.isBlank()) throw WeatherError.MissingApiKey
        val taiwan = location.countryCode.equals("TW", ignoreCase = true) ||
            CwaGeography.isLikelyTaiwan(location.latitude, location.longitude)
        if (!taiwan) throw WeatherError.UnsupportedLocation(WeatherSource.CWA)
        try {
            val mappedCounty = CwaGeography.byKey(location.cwaCountyKey)
            val mappedTown = location.cwaTownship
            return if (mappedCounty != null && mappedTown != null) {
                fetchKnown(location, mappedCounty, mappedTown, null, nowMs)
            } else {
                resolveAndFetch(location, nowMs)
            }
        } catch (t: Throwable) {
            throw t.toWeatherError()
        }
    }

    private suspend fun fetchKnown(
        location: LocationInfo, county: CwaCounty, township: String,
        prefetchedThreeDay: CwaLocationDto?, nowMs: Long
    ): ProviderResult = coroutineScope {
        val three = async {
            prefetchedThreeDay ?: CwaMapper.pickLocation(
                withRetry { api.forecast(county.threeDayId, apiKey, township) }.checked(), township
            )
        }
        val week = async {
            CwaMapper.pickLocation(withRetry { api.forecast(county.weekId, apiKey, township) }.checked(), township)
        }
        val threeLoc = three.await() ?: throw WeatherError.EmptyData
        val snapshot = CwaMapper.buildSnapshot(location.id, threeLoc, week.await(), nowMs)
        ProviderResult(snapshot, CwaMapper.TAIPEI.id, county.key, township)
    }

    /** First use of a location: find the nearest township among the closest candidate counties. */
    private suspend fun resolveAndFetch(location: LocationInfo, nowMs: Long): ProviderResult = coroutineScope {
        val candidates = CwaGeography.candidateCounties(location.latitude, location.longitude)
        val responses = candidates.map { c ->
            c to async { withRetry { api.forecast(c.threeDayId, apiKey) }.checked() }
        }.map { (c, d) -> c to d.await() }

        var best: Triple<CwaCounty, CwaLocationDto, Double>? = null
        for ((county, resp) in responses) {
            for (loc in resp.records?.locations.orEmpty().flatMap { it.location }) {
                val (lat, lon) = CwaMapper.township(loc) ?: continue
                val d = CwaGeography.distanceKm(location.latitude, location.longitude, lat, lon)
                if (best == null || d < best.third) best = Triple(county, loc, d)
            }
        }
        val (county, townLoc, dist) = best ?: throw WeatherError.UnsupportedLocation(WeatherSource.CWA)
        if (dist > AppConfig.CWA_MAX_TOWNSHIP_DISTANCE_KM) throw WeatherError.UnsupportedLocation(WeatherSource.CWA)
        val township = townLoc.locationName ?: throw WeatherError.BadFormat
        fetchKnown(location, county, township, townLoc, nowMs)
    }

    private fun CwaResponseDto.checked(): CwaResponseDto {
        if (success != null && !success.equals("true", ignoreCase = true)) throw WeatherError.InvalidApiKey
        return this
    }
}
