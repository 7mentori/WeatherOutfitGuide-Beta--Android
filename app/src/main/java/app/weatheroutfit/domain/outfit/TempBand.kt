package app.weatheroutfit.domain.outfit

import app.weatheroutfit.core.AppConfig

/**
 * Personal feels-like bands of Weather Outfit Rule Engine v1.0 (right-closed intervals, no gaps, no overlaps):
 *   T <= 8 extreme | 8 < T <= 12 cold | 12 < T <= 16 chilly | 16 < T <= 20 cool
 *   20 < T <= 24 comfortable | 24 < T <= 28 warm | 28 < T <= 32 hot | T > 32 scorching
 * T is the PERSONAL temperature = feels-like + personal offset. Bounds live in AppConfig.BAND_UPPER_BOUNDS_C.
 */
enum class TempBand {
    EXTREME_COLD, COLD, CHILLY, COOL, COMFORT, WARM, HOT, SCORCHING;

    companion object {
        fun fromPersonal(t: Double): TempBand {
            require(!t.isNaN()) { "temperature must not be NaN" }
            val bounds = AppConfig.BAND_UPPER_BOUNDS_C
            for (i in bounds.indices) if (t <= bounds[i]) return entries[i]
            return SCORCHING
        }
    }
}
