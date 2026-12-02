package app.weatheroutfit.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ClothingDao {
    @Query("SELECT * FROM clothing_items") suspend fun items(): List<ClothingItemEntity>
    @Query("SELECT * FROM outfit_options") suspend fun options(): List<OutfitOptionEntity>
    @Query("SELECT * FROM weather_modifiers") suspend fun modifiers(): List<WeatherModifierEntity>
    @Query("SELECT COUNT(*) FROM clothing_items") suspend fun itemCount(): Int
    @Query("SELECT COUNT(*) FROM outfit_options") suspend fun optionCount(): Int

    @Upsert suspend fun upsertItems(items: List<ClothingItemEntity>)
    @Upsert suspend fun upsertOptions(items: List<OutfitOptionEntity>)
    @Upsert suspend fun upsertModifiers(items: List<WeatherModifierEntity>)

    @Query("DELETE FROM clothing_items") suspend fun clearItems()
    @Query("DELETE FROM outfit_options") suspend fun clearOptions()
    @Query("DELETE FROM weather_modifiers") suspend fun clearModifiers()

    @Transaction
    suspend fun replaceAll(
        items: List<ClothingItemEntity>,
        options: List<OutfitOptionEntity>,
        modifiers: List<WeatherModifierEntity>
    ) {
        clearItems(); clearOptions(); clearModifiers()
        upsertItems(items); upsertOptions(options); upsertModifiers(modifiers)
    }
}

@Dao
interface LocationDao {
    @Query("SELECT * FROM saved_locations ORDER BY isGps DESC, sortOrder ASC, addedAtMs ASC")
    fun observeAll(): Flow<List<SavedLocationEntity>>

    @Query("SELECT * FROM saved_locations WHERE id = :id") suspend fun get(id: String): SavedLocationEntity?
    @Query("SELECT COUNT(*) FROM saved_locations WHERE isGps = 0") suspend fun savedCount(): Int
    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM saved_locations") suspend fun maxSortOrder(): Int

    @Upsert suspend fun upsert(entity: SavedLocationEntity)
    @Query("DELETE FROM saved_locations WHERE id = :id") suspend fun delete(id: String)
    @Query("DELETE FROM weather_cache WHERE locationId = :id") suspend fun clearCache(id: String)

    @Query(
        "UPDATE saved_locations SET timeZoneId = :tz, " +
            "cwaCountyKey = COALESCE(:county, cwaCountyKey), cwaTownship = COALESCE(:township, cwaTownship) " +
            "WHERE id = :id"
    )
    suspend fun updateResolved(id: String, tz: String, county: String?, township: String?)
}

@Dao
interface WeatherCacheDao {
    @Query("SELECT * FROM weather_cache WHERE locationId = :locationId AND sourceId = :sourceId")
    fun observe(locationId: String, sourceId: String): Flow<WeatherCacheEntity?>

    @Query("SELECT * FROM weather_cache WHERE locationId = :locationId AND sourceId = :sourceId")
    suspend fun get(locationId: String, sourceId: String): WeatherCacheEntity?

    @Upsert suspend fun upsert(entity: WeatherCacheEntity)
}
