package app.weatheroutfit.domain.weather

import app.weatheroutfit.core.AppConfig
import app.weatheroutfit.domain.model.RainIntensity

/** UI hint classes for precipitation probability (an APP reminder scale, not an official CWA scale). */
enum class PopLevel { LOW, SHORT, WATCH, CARRY, HIGH }

/** WHO / ECMWF style UV classes (0-2 low, 3-5 moderate, 6-7 high, 8-10 very high, 11+ extreme). */
enum class UvLevel { LOW, MODERATE, HIGH, VERY_HIGH, EXTREME }

object RainAdvisor {
    fun popLevel(pop: Int): PopLevel = when {
        pop < 20 -> PopLevel.LOW
        pop < 40 -> PopLevel.SHORT
        pop < 60 -> PopLevel.WATCH
        pop < 80 -> PopLevel.CARRY
        else -> PopLevel.HIGH
    }

    /** Hourly intensity from mm/h. NEVER derived from probability. */
    fun intensity(mmPerHour: Double): RainIntensity = when {
        mmPerHour <= 0.0 -> RainIntensity.NONE
        mmPerHour <= AppConfig.RAIN_LIGHT_MAX_MM_H -> RainIntensity.LIGHT
        mmPerHour <= AppConfig.RAIN_MODERATE_MAX_MM_H -> RainIntensity.MODERATE
        else -> RainIntensity.HEAVY
    }
}

object UvAdvisor {
    fun level(uv: Double): UvLevel = when {
        uv < 3.0 -> UvLevel.LOW
        uv < 6.0 -> UvLevel.MODERATE
        uv < 8.0 -> UvLevel.HIGH
        uv < 11.0 -> UvLevel.VERY_HIGH
        else -> UvLevel.EXTREME
    }
}

/** Wind classes (doc section 6A). Wind never changes the temperature, it only adds windproof layers / reminders. */
enum class WindLevel { CALM, LIGHT, MODERATE, STRONG, GALE }

object WindAdvisor {
    /** Sustained speed classes are left-closed ([8,10) strong, >=10 gale); a gust >= 13.9 m/s counts as at least strong. */
    fun level(speedMs: Double?, gustMs: Double?): WindLevel {
        val bySpeed = when {
            speedMs == null -> WindLevel.CALM
            speedMs < AppConfig.WIND_LIGHT_MIN_MS -> WindLevel.CALM
            speedMs < AppConfig.WIND_MODERATE_MIN_MS -> WindLevel.LIGHT
            speedMs < AppConfig.WIND_STRONG_MIN_MS -> WindLevel.MODERATE
            speedMs < AppConfig.WIND_GALE_MIN_MS -> WindLevel.STRONG
            else -> WindLevel.GALE
        }
        val byGust = if (gustMs != null && gustMs >= AppConfig.STRONG_WIND_GUST_MS) WindLevel.STRONG else WindLevel.CALM
        return if (byGust.ordinal > bySpeed.ordinal) byGust else bySpeed
    }
}
