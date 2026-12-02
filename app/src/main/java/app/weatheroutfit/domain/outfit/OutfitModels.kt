package app.weatheroutfit.domain.outfit

import app.weatheroutfit.domain.model.Presentation
import app.weatheroutfit.domain.model.RainIntensity
import app.weatheroutfit.domain.weather.PopLevel
import app.weatheroutfit.domain.weather.UvLevel

enum class ClothingCategory { TOP, OUTER, BOTTOM, LEGWEAR, SHOES, ACCESSORY, SUN_PROTECTION, SPECIAL }

data class ClothingItem(
    val id: String,
    val category: ClothingCategory,
    val nameKey: String,
    val warmth: Int,
    val breathability: Int,
    val minTempC: Int,
    val maxTempC: Int,
    val windproof: Boolean,
    val waterproof: Boolean,
    val layerId: String
)

/**
 * Gender clothing database (doc sections 5 and 7). The temperature algorithm is IDENTICAL for male and female;
 * only these rows differ. Each row = (slot, level, presentation) -> clothing item ids.
 */
enum class OptionSlot { TOP, BOTTOM, ALT_BOTTOM, OUTER, SHOES, EXTRA }

data class OptionKey(val slot: OptionSlot, val level: String, val presentation: Presentation)

enum class ModifierKind { RAIN, THUNDER, WIND, UV, HEAT, HUMIDITY }

data class WeatherModifier(
    val kind: ModifierKind,
    val level: String,
    val addItemIds: List<String>,
    val tip: AdviceKey
)

data class OutfitCatalog(
    val items: Map<String, ClothingItem>,
    val options: Map<OptionKey, List<String>>,
    val modifiers: Map<Pair<ModifierKind, String>, WeatherModifier>
)

/** Stable keys for reminder texts; the UI maps them to string resources (no UI text in the domain). */
enum class AdviceKey {
    TIP_RAIN_OPTIONAL, TIP_RAIN_BRING, TIP_RAIN_SHELL, TIP_RAIN_MUST,
    TIP_RAIN_LIGHT, TIP_RAIN_MODERATE, TIP_RAIN_HEAVY,
    TIP_THUNDER, TIP_SHOES_GRIP,
    TIP_WIND_MODERATE, TIP_WIND, TIP_WIND_GALE, TIP_WIND_RAIN,
    TIP_UV_MODERATE, TIP_UV_HIGH, TIP_UV_VERY_HIGH, TIP_UV_EXTREME,
    TIP_HEAT_HYDRATE, TIP_SCORCHING,
    TIP_HUMID_BREATHABLE, TIP_HUMID_SWEAT, TIP_HUMID_AVOID_HEAVY,
    ALERT_HEAVY_RAIN, ALERT_THUNDER, ALERT_STRONG_WIND, ALERT_LOW_TEMP, ALERT_HIGH_TEMP,
    NOTE_LAYERING
}

/** Inputs the engine needed but the weather source did not provide (the doc forbids inventing them). */
enum class DataGap { FEELS_LIKE, HUMIDITY, WIND, POP, UV, RAIN_AMOUNT }

enum class AdviceKind { NORMAL, EXTREME_COLD, INSUFFICIENT_DATA }

/**
 * Result of the rule engine for one period.
 *  wearIds     - worn: top, outer (only when worn), bottom, shoes, extreme-cold accessories
 *  bringIds    - carried: umbrella, rain shell, jacket that is carried (layering)
 *  optionalIds - optional to bring (folding umbrella, optional jacket)
 *  altBottomIds- equally valid alternative bottoms (shorts, skirts) - never the default
 *  sunIds      - sun protection (sunscreen, hat, sunglasses, sun-protective top)
 *  illustrationIds - what the figure shows (worn items + hat/sunglasses + umbrella)
 */
data class OutfitAdvice(
    val kind: AdviceKind,
    val band: TempBand? = null,
    val personalOffsetC: Int = 0,
    val personalMinC: Double? = null,
    val personalMaxC: Double? = null,
    val deltaC: Double? = null,
    val layering: Boolean = false,
    val wearIds: List<String> = emptyList(),
    val bringIds: List<String> = emptyList(),
    val optionalIds: List<String> = emptyList(),
    val altBottomIds: List<String> = emptyList(),
    val sunIds: List<String> = emptyList(),
    val illustrationIds: List<String> = emptyList(),
    val tips: List<AdviceKey> = emptyList(),
    val gaps: List<DataGap> = emptyList(),
    val popLevel: PopLevel? = null,
    val rainIntensity: RainIntensity? = null,
    val uvLevel: UvLevel? = null
)
