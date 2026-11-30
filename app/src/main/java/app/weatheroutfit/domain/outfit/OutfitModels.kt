package app.weatheroutfit.domain.outfit

import app.weatheroutfit.domain.model.ColdProfile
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

data class OutfitTemplate(
    val band: TempBand,
    val profile: ColdProfile,
    val presentation: Presentation,
    val itemIds: List<String>,
    val optionalItemIds: List<String>
)

enum class ModifierKind { RAIN, THUNDER, WIND, UV, HEAT }

data class WeatherModifier(
    val kind: ModifierKind,
    val level: String,
    val addItemIds: List<String>,
    val tip: AdviceKey
)

data class OutfitCatalog(
    val items: Map<String, ClothingItem>,
    val templates: Map<TemplateKey, OutfitTemplate>,
    val modifiers: Map<Pair<ModifierKind, String>, WeatherModifier>
)

data class TemplateKey(val band: TempBand, val profile: ColdProfile, val presentation: Presentation)

/** Stable keys for reminder texts; the UI maps them to string resources (no UI text in the domain). */
enum class AdviceKey {
    TIP_RAIN_POP_ONLY, TIP_RAIN_LIGHT, TIP_RAIN_MODERATE, TIP_RAIN_HEAVY,
    TIP_THUNDER, TIP_WIND, TIP_WIND_RAIN,
    TIP_UV_MODERATE, TIP_UV_HIGH, TIP_UV_VERY_HIGH, TIP_UV_EXTREME,
    TIP_HEAT_HYDRATE, TIP_NO_RAIN_AMOUNT,
    ALERT_HEAVY_RAIN, ALERT_THUNDER, ALERT_STRONG_WIND, ALERT_LOW_TEMP, ALERT_HIGH_TEMP,
    NOTE_FALLBACK_TEMP
}

enum class AdviceKind { NORMAL, EXTREME_COLD, INSUFFICIENT_DATA }

data class OutfitAdvice(
    val kind: AdviceKind,
    val band: TempBand?,
    val referenceTempC: Double?,
    val usedFallbackTemp: Boolean,
    /** Items worn (drives both the text and the illustration so they can never disagree). */
    val itemIds: List<String>,
    /** "Can bring" items - listed in text only, not drawn. */
    val optionalItemIds: List<String>,
    val tips: List<AdviceKey>,
    val popLevel: PopLevel?,
    val rainIntensity: RainIntensity?,
    val uvLevel: UvLevel?
)
