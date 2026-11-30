package app.weatheroutfit.domain.outfit

import app.weatheroutfit.core.AppConfig

/**
 * Gap-free float partition of apparent temperature (rounded-integer bands of the spec table):
 *   T <= 8.0 -> EXTREME_COLD | 8.0 < T < 11.5 -> 9-11 | [11.5,14.5) -> 12-14 | [14.5,17.5) -> 15-17
 *   [17.5,20.5) -> 18-20 | [20.5,23.5) -> 21-23 | [23.5,26.5) -> 24-26 | [26.5,29.5) -> 27-29 | >= 29.5 -> 30+
 */
enum class TempBand(val key: String) {
    EXTREME_COLD("extreme"),
    B09_11("b09_11"),
    B12_14("b12_14"),
    B15_17("b15_17"),
    B18_20("b18_20"),
    B21_23("b21_23"),
    B24_26("b24_26"),
    B27_29("b27_29"),
    B30_PLUS("b30_plus");

    companion object {
        fun fromApparent(t: Double, extremeMaxC: Double = AppConfig.EXTREME_COLD_THRESHOLD_C): TempBand {
            require(!t.isNaN()) { "temperature must not be NaN" }
            return when {
                t <= extremeMaxC -> EXTREME_COLD
                t < 11.5 -> B09_11
                t < 14.5 -> B12_14
                t < 17.5 -> B15_17
                t < 20.5 -> B18_20
                t < 23.5 -> B21_23
                t < 26.5 -> B24_26
                t < 29.5 -> B27_29
                else -> B30_PLUS
            }
        }

        fun fromKey(key: String): TempBand? = entries.firstOrNull { it.key == key }
    }
}
