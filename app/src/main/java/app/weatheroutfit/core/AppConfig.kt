package app.weatheroutfit.core

/** All tunable thresholds live here so that no magic number is scattered across the code base. */
object AppConfig {
    /** Auto refresh is allowed when the last SUCCESSFUL update is at least this old. */
    const val WEATHER_AUTO_REFRESH_INTERVAL_MS: Long = 30L * 60L * 1000L

    /** Cached data older than this is flagged as possibly outdated in the UI. */
    const val STALE_DATA_THRESHOLD_MS: Long = 3L * 60L * 60L * 1000L

    // ---- Weather Outfit Rule Engine v1.0 parameters (all thresholds live here) ----

    /** Personal feels-like offset P: T_personal = T_feels_like + P  (cold -2, normal 0, hot +2). */
    const val PERSONAL_OFFSET_COLD_C = -2.0
    const val PERSONAL_OFFSET_NORMAL_C = 0.0
    const val PERSONAL_OFFSET_HOT_C = 2.0

    /** Personal feels-like minimum at or below this => extreme cold ("Fully Equipped"). */
    const val EXTREME_COLD_THRESHOLD_C: Double = 8.0

    /** Upper bounds (INCLUSIVE) of the personal feels-like bands: <=8, <=12, <=16, <=20, <=24, <=28, <=32, >32. */
    val BAND_UPPER_BOUNDS_C: DoubleArray = doubleArrayOf(8.0, 12.0, 16.0, 20.0, 24.0, 28.0, 32.0)

    /** Delta T (personal max - personal min) at or above this => layered (easy on/off) outfit. */
    const val LAYERING_DELTA_C = 8.0

    /** Bottoms are chosen from the personal MINIMUM: <=12 warm, <=18 regular, <=24 light, above that by the maximum. */
    const val BOTTOM_THICK_MAX_C = 12.0
    const val BOTTOM_REGULAR_MAX_C = 18.0
    const val BOTTOM_LIGHT_MAX_C = 24.0

    /** With a light-trousers outfit, shorts are offered as an alternative when the personal maximum exceeds this. */
    const val SHORTS_CONSIDER_ABOVE_C = 28.0

    /** "Cool" for wind purposes: moderate wind recommends a windbreaker at or below this personal minimum. */
    const val WIND_COOL_MAX_C = 20.0
    const val WIND_STRONG_COOL_MAX_C = 24.0

    /** Wind classes in m/s, left-closed: [3,5) light, [5,8) moderate, [8,10) strong, >=10 gale. */
    const val WIND_LIGHT_MIN_MS = 3.0
    const val WIND_MODERATE_MIN_MS = 5.0
    const val WIND_STRONG_MIN_MS = 8.0
    const val WIND_GALE_MIN_MS = 10.0
    /** Gust at or above this counts as at least "strong" wind (Beaufort 7). */
    const val STRONG_WIND_GUST_MS = 13.9

    /** Humidity (%), right-closed: <=40 dry, <=60 comfortable, <=75 breathable, <=85 sweat/quick-dry, >85 avoid heavy. */
    const val HUMIDITY_COMFORT_MAX_PCT = 60
    const val HUMIDITY_BREATHABLE_MAX_PCT = 75
    const val HUMIDITY_SWEAT_MAX_PCT = 85
    /** Quick-dry priority when personal max >= 24 C and humidity >= 75 %. */
    const val SWEAT_PRIORITY_MIN_TEMP_C = 24.0
    const val SWEAT_PRIORITY_MIN_HUMIDITY_PCT = 75

    /** Hourly rain intensity classes (mm per hour). */
    const val RAIN_LIGHT_MAX_MM_H = 2.5
    const val RAIN_MODERATE_MAX_MM_H = 7.5

    /** Raw feels-like at or above this adds the hydration reminder (separate from UV). */
    const val HOT_APPARENT_C = 30.0

    /** Personal maximum above this is "scorching": strong sun protection reminder. */
    const val SCORCHING_ABOVE_C = 32.0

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

    /** A GPS fix further than this from every CWA township point is treated as "not covered by CWA". */
    const val CWA_MAX_TOWNSHIP_DISTANCE_KM = 20.0

    /** Bump when WeatherSnapshot's JSON shape changes; old cache rows are then ignored. */
    const val CACHE_SCHEMA_VERSION = 1

    /** Bump when seed data changes; SeedInitializer re-seeds when the stored version is lower. */
    const val SEED_VERSION = 2

    const val DAY_START_HOUR = 6
    const val NIGHT_START_HOUR = 18
    const val MORNING_END_HOUR = 12
}
