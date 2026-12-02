package app.weatheroutfit.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ClothingItemEntity::class,
        OutfitOptionEntity::class,
        WeatherModifierEntity::class,
        SavedLocationEntity::class,
        WeatherCacheEntity::class
    ],
    version = 2,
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
        /**
         * v1 -> v2: the (band x profile x style) template table is replaced by the gender clothing database
         * (outfit_options) of the new rule engine. User data (saved_locations, weather_cache) is untouched; the seed
         * tables are refilled by SeedInitializer because SEED_VERSION was raised to 2 and the new table is empty.
         * The CREATE statements mirror exactly what Room generates for OutfitOptionEntity.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `outfit_templates`")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `outfit_options` (`id` TEXT NOT NULL, `slot` TEXT NOT NULL, " +
                        "`level` TEXT NOT NULL, `presentation` TEXT NOT NULL, `itemIds` TEXT NOT NULL, PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_outfit_options_slot_level_presentation` " +
                        "ON `outfit_options` (`slot`, `level`, `presentation`)"
                )
            }
        }

        val MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME)
                .addMigrations(*MIGRATIONS)
                .build()
    }
}
