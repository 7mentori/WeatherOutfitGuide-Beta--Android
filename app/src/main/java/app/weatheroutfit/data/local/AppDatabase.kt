package app.weatheroutfit.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

@Database(
    entities = [
        ClothingItemEntity::class,
        OutfitTemplateEntity::class,
        WeatherModifierEntity::class,
        SavedLocationEntity::class,
        WeatherCacheEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun clothingDao(): ClothingDao
    abstract fun locationDao(): LocationDao
    abstract fun weatherCacheDao(): WeatherCacheDao

    companion object {
        const val NAME = "weather_outfit.db"

        /**
         * Add a Migration(from, to) here for every schema bump. User data tables (saved_locations,
         * weather_cache) must be migrated, never dropped; seed tables are rebuilt from SeedData
         * (see SeedInitializer) so they only need a structural migration.
         */
        val MIGRATIONS: Array<Migration> = emptyArray()

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME)
                .addMigrations(*MIGRATIONS)
                .build()
    }
}
