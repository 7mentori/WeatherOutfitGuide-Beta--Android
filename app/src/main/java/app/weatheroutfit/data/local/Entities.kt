package app.weatheroutfit.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "clothing_items")
data class ClothingItemEntity(
    @PrimaryKey val id: String,
    val category: String,
    val nameKey: String,
    val warmth: Int,
    val breathability: Int,
    val minTempC: Int,
    val maxTempC: Int,
    val windproof: Boolean,
    val waterproof: Boolean,
    val layerId: String
)

/** Gender clothing database: (slot, level, presentation) -> space separated clothing item ids (may be empty). */
@Entity(
    tableName = "outfit_options",
    indices = [Index(value = ["slot", "level", "presentation"], unique = true)]
)
data class OutfitOptionEntity(
    @PrimaryKey val id: String,
    val slot: String,
    val level: String,
    val presentation: String,
    val itemIds: String
)

@Entity(tableName = "weather_modifiers", primaryKeys = ["kind", "level"])
data class WeatherModifierEntity(
    val kind: String,
    val level: String,
    val addItemIds: String,
    val tipKey: String
)

@Entity(tableName = "saved_locations")
data class SavedLocationEntity(
    @PrimaryKey val id: String,
    val name: String,
    val admin: String?,
    val country: String?,
    val countryCode: String?,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String,
    val isGps: Boolean,
    val sortOrder: Int,
    val addedAtMs: Long,
    /** Resolved CWA county key / township (null until first successful CWA resolution). */
    val cwaCountyKey: String?,
    val cwaTownship: String?
)

/** One row per (location, source): different sources never overwrite each other. */
@Entity(
    tableName = "weather_cache",
    primaryKeys = ["locationId", "sourceId"],
    foreignKeys = [ForeignKey(
        entity = SavedLocationEntity::class,
        parentColumns = ["id"],
        childColumns = ["locationId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class WeatherCacheEntity(
    val locationId: String,
    val sourceId: String,
    val payloadJson: String,
    /** Time of the last SUCCESSFUL fetch that was written to this row. */
    val lastSuccessMs: Long,
    val coverageStartMs: Long,
    val coverageEndMs: Long,
    val schemaVersion: Int
)
