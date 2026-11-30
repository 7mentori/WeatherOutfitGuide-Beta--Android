package app.weatheroutfit.data.repository

import androidx.room.withTransaction
import app.weatheroutfit.core.AppConfig
import app.weatheroutfit.data.local.AppDatabase
import app.weatheroutfit.data.local.WeatherCacheEntity
import app.weatheroutfit.data.remote.WeatherProvider
import app.weatheroutfit.domain.model.CachedWeather
import app.weatheroutfit.domain.model.LocationInfo
import app.weatheroutfit.domain.model.WeatherError
import app.weatheroutfit.domain.model.WeatherSnapshot
import app.weatheroutfit.domain.model.WeatherSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

/**
 * Single place that talks to providers AND the cache.
 *  - cache rows are keyed (locationId, sourceId): sources never overwrite each other
 *  - lastSuccessMs is written in the same DB transaction as the payload => it always means
 *    "time of the latest successful fetch that is stored here"
 *  - a failed refresh throws BEFORE anything is written, so the previous successful data stays untouched
 */
class WeatherRepository(
    private val db: AppDatabase,
    private val providers: Map<WeatherSource, WeatherProvider>,
    private val coordinator: RefreshCoordinator,
    private val json: Json,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val cacheDao = db.weatherCacheDao()
    private val locationDao = db.locationDao()

    fun observe(locationId: String, source: WeatherSource): Flow<CachedWeather?> =
        cacheDao.observe(locationId, source.id).map { it?.toCached() }

    suspend fun lastSuccessMs(locationId: String, source: WeatherSource): Long? =
        cacheDao.get(locationId, source.id)?.takeIf { it.schemaVersion == AppConfig.CACHE_SCHEMA_VERSION }?.lastSuccessMs

    suspend fun refresh(location: LocationInfo, source: WeatherSource): Result<CachedWeather> =
        coordinator.run(key(location.id, source)) { doRefresh(location, source) }

    suspend fun isRefreshing(locationId: String, source: WeatherSource): Boolean =
        coordinator.isInFlight(key(locationId, source))

    private fun key(locationId: String, source: WeatherSource) = "$locationId|${source.id}"

    private suspend fun doRefresh(location: LocationInfo, source: WeatherSource): CachedWeather {
        val provider = providers[source] ?: throw WeatherError.Unknown("no provider for ${source.id}")
        val result = provider.fetch(location, clock())
        val snapshot = result.snapshot
        val payload = json.encodeToString(WeatherSnapshot.serializer(), snapshot)
        val now = clock() // "last successful update" = moment the data was stored, not request start
        db.withTransaction {
            cacheDao.upsert(
                WeatherCacheEntity(
                    locationId = location.id, sourceId = source.id, payloadJson = payload,
                    lastSuccessMs = now, coverageStartMs = snapshot.coverageStartMs,
                    coverageEndMs = snapshot.coverageEndMs, schemaVersion = AppConfig.CACHE_SCHEMA_VERSION
                )
            )
            locationDao.updateResolved(location.id, result.resolvedZoneId, result.cwaCountyKey, result.cwaTownship)
        }
        return CachedWeather(snapshot, now)
    }

    private fun WeatherCacheEntity.toCached(): CachedWeather? {
        if (schemaVersion != AppConfig.CACHE_SCHEMA_VERSION) return null
        return runCatching { CachedWeather(json.decodeFromString(WeatherSnapshot.serializer(), payloadJson), lastSuccessMs) }
            .getOrNull()
    }
}
