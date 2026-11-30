package app.weatheroutfit.data.repository

import app.weatheroutfit.core.AppConfig
import app.weatheroutfit.data.local.LocationDao
import app.weatheroutfit.data.local.SavedLocationEntity
import app.weatheroutfit.data.local.SettingsStore
import app.weatheroutfit.data.remote.openmeteo.GeocodingApi
import app.weatheroutfit.data.remote.openmeteo.GeocodingResultDto
import app.weatheroutfit.data.remote.toWeatherError
import app.weatheroutfit.domain.model.LocationInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class AddResult { ADDED, ALREADY_SAVED, LIMIT_REACHED }

class LocationRepository(
    private val dao: LocationDao,
    private val settings: SettingsStore,
    private val geocoding: GeocodingApi,
    private val clock: () -> Long = System::currentTimeMillis
) {
    fun observeAll(): Flow<List<LocationInfo>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    /** Up to 10 candidates from the Open-Meteo Geocoding API (GeoNames). Throws WeatherError on failure. */
    suspend fun search(query: String, languageTag: String): List<LocationInfo> {
        try {
            val res = geocoding.search(query.trim(), AppConfig.SEARCH_RESULT_LIMIT, languageTag).results
            return res.take(AppConfig.SEARCH_RESULT_LIMIT).map { it.toCandidate() }
        } catch (t: Throwable) {
            throw t.toWeatherError()
        }
    }

    suspend fun add(candidate: LocationInfo): AddResult {
        if (dao.get(candidate.id) != null) return AddResult.ALREADY_SAVED
        if (dao.savedCount() >= AppConfig.MAX_SAVED_LOCATIONS) return AddResult.LIMIT_REACHED
        dao.upsert(candidate.toEntity(dao.maxSortOrder() + 1, clock()))
        settings.setCurrentLocation(candidate.id)
        return AddResult.ADDED
    }

    suspend fun select(id: String) = settings.setCurrentLocation(id)

    suspend fun remove(id: String, currentId: String?, fallbackId: String?) {
        dao.delete(id) // weather_cache rows are removed by the foreign key cascade
        if (currentId == id) settings.setCurrentLocation(fallbackId)
    }

    /** One-shot GPS fix (user triggered). No background tracking is ever started. */
    suspend fun saveGpsLocation(name: String, countryCode: String?, lat: Double, lon: Double, tzId: String): LocationInfo {
        val existing = dao.get(LocationInfo.GPS_ID)
        val info = LocationInfo(
            id = LocationInfo.GPS_ID, name = name, admin = null, country = null, countryCode = countryCode,
            latitude = lat, longitude = lon, timeZoneId = tzId, isGps = true
        )
        // A moved GPS fix (> ~3 km) invalidates the resolved CWA township AND any cached weather for "gps",
        // otherwise old-place data would be shown under the new place name.
        val moved = existing == null || kotlin.math.abs(existing.latitude - lat) > 0.03 || kotlin.math.abs(existing.longitude - lon) > 0.03
        if (moved && existing != null) dao.clearCache(LocationInfo.GPS_ID)
        val keep = if (moved) info else info.copy(cwaCountyKey = existing?.cwaCountyKey, cwaTownship = existing?.cwaTownship)
        dao.upsert(keep.toEntity(0, existing?.addedAtMs ?: clock()).copy(
            cwaCountyKey = keep.cwaCountyKey, cwaTownship = keep.cwaTownship))
        settings.setCurrentLocation(LocationInfo.GPS_ID)
        return info
    }

    private fun GeocodingResultDto.toCandidate() = LocationInfo(
        id = "om_$id", name = name, admin = admin1 ?: admin2, country = country, countryCode = countryCode,
        latitude = latitude, longitude = longitude, timeZoneId = timezone ?: "UTC", isGps = false
    )

    private fun LocationInfo.toEntity(sort: Int, added: Long) = SavedLocationEntity(
        id = id, name = name, admin = admin, country = country, countryCode = countryCode,
        latitude = latitude, longitude = longitude, timeZoneId = timeZoneId, isGps = isGps,
        sortOrder = sort, addedAtMs = added,
        cwaCountyKey = cwaCountyKey, cwaTownship = cwaTownship
    )

    private fun SavedLocationEntity.toDomain() = LocationInfo(
        id, name, admin, country, countryCode, latitude, longitude, timeZoneId, isGps, cwaCountyKey, cwaTownship
    )
}
