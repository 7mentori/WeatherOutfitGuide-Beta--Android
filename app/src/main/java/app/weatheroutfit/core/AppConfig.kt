package app.weatheroutfit.core

/** All tunable thresholds live here so that no magic number is scattered across the code base. */
object AppConfig {
    /** Auto refresh is allowed when the last SUCCESSFUL update is at least this old. */
    const val WEATHER_AUTO_REFRESH_INTERVAL_MS: Long = 30L * 60L * 1000L

    /** Cached data older than this is flagged as possibly outdated in the UI. */
    const val STALE_DATA_THRESHOLD_MS: Long = 3L * 60L * 60L * 1000L

    /** Apparent temperature (period minimum) at or below this => "Fully Equipped" mode. */
    const val EXTREME_COLD_THRESHOLD_C: Double = 8.0

    const val MAX_SAVED_LOCATIONS = 10
    const val SEARCH_DEBOUNCE_MS = 400L
    const val SEARCH_RESULT_LIMIT = 10
    const val SEARCH_MIN_QUERY_LENGTH = 2
    const val NETWORK_TIMEOUT_SECONDS = 15L
    const val NETWORK_CALL_TIMEOUT_SECONDS = 30L

    const val CWA_BASE_URL = "https://opendata.cwa.gov.tw/"
    const val OPEN_METEO_FORECAST_BASE_URL = "https://api.open-meteo.com/"
    const val OPEN_METEO_GEOCODING_BASE_URL = "https://geocoding-api.open-meteo.com/"
    const val OPEN_METEO_HOME_URL = "https://open-meteo.com/"
    const val CWA_HOME_URL = "https://www.cwa.gov.tw/"

    /** Hourly rain intensity classes (mm per hour). Spec table; adjust here if a better Taiwan table is adopted. */
    const val RAIN_LIGHT_MAX_MM_H = 2.5
    const val RAIN_MODERATE_MAX_MM_H = 7.5

    /** Beaufort 5 (8.0 m/s) sustained or Beaufort 7 gust (13.9 m/s). */
    const val STRONG_WIND_SUSTAINED_MS = 8.0
    const val STRONG_WIND_GUST_MS = 13.9

    const val HOT_APPARENT_C = 30.0

    /** A GPS fix further than this from every CWA township point is treated as "not covered by CWA". */
    const val CWA_MAX_TOWNSHIP_DISTANCE_KM = 20.0

    /** Bump when WeatherSnapshot's JSON shape changes; old cache rows are then ignored. */
    const val CACHE_SCHEMA_VERSION = 1

    /** Bump when seed data changes; SeedInitializer re-seeds when the stored version is lower. */
    const val SEED_VERSION = 1

    const val DAY_START_HOUR = 6
    const val NIGHT_START_HOUR = 18
    const val MORNING_END_HOUR = 12
}
