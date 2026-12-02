package app.weatheroutfit.data.local.seed

import app.weatheroutfit.data.local.ClothingItemEntity
import app.weatheroutfit.data.local.OutfitOptionEntity
import app.weatheroutfit.data.local.WeatherModifierEntity
import app.weatheroutfit.domain.model.Presentation
import app.weatheroutfit.domain.outfit.OptionSlot

/**
 * Initial clothing database shipped with the APK (Weather Outfit Rule Engine v1.0).
 * The engine decides abstract levels from temperature; THIS file decides which garments those levels mean
 * for male and female (doc sections 5 and 7). Skirts only ever appear as alternatives (ALT_BOTTOM), never as the default.
 */
object SeedData {

    private fun item(
        id: String, category: String, warmth: Int, breath: Int, minC: Int, maxC: Int,
        wind: Boolean = false, water: Boolean = false, layer: String = id
    ) = ClothingItemEntity(id, category, "clothing_$id", warmth, breath, minC, maxC, wind, water, layer)

    val items: List<ClothingItemEntity> = listOf(
        // TOP
        item("top_ultralight", "TOP", 0, 10, 30, 50),
        item("top_sleeveless", "TOP", 0, 10, 28, 45),
        item("top_quick_dry", "TOP", 1, 10, 27, 45),
        item("top_light_short", "TOP", 1, 10, 24, 45),
        item("top_short_sleeve", "TOP", 2, 8, 20, 45),
        item("top_thin_long", "TOP", 3, 7, 16, 26),
        item("top_knit_top", "TOP", 4, 5, 8, 22),
        item("top_long", "TOP", 4, 6, 8, 22),
        item("top_thick_long", "TOP", 5, 5, 8, 18),
        item("top_thermal", "TOP", 6, 3, -10, 12),
        item("top_sweater", "TOP", 7, 3, -5, 16),
        // OUTER
        item("outer_light", "OUTER", 3, 7, 12, 24),
        item("outer_cardigan", "OUTER", 3, 6, 12, 24),
        item("outer_windbreaker", "OUTER", 4, 4, 8, 24, wind = true),
        item("outer_rain", "OUTER", 3, 2, 8, 30, wind = true, water = true),
        item("outer_thick", "OUTER", 7, 3, 0, 14),
        item("outer_down", "OUTER", 9, 2, -20, 8, wind = true),
        // BOTTOM
        item("bottom_shorts", "BOTTOM", 0, 10, 24, 45),
        item("bottom_short_skirt", "BOTTOM", 0, 10, 24, 45),
        item("bottom_light_pants", "BOTTOM", 2, 8, 18, 45),
        item("bottom_long_skirt", "BOTTOM", 2, 8, 12, 40),
        item("bottom_pants", "BOTTOM", 4, 6, 12, 28),
        item("bottom_thick_pants", "BOTTOM", 6, 3, 0, 14),
        item("bottom_fleece_pants", "BOTTOM", 8, 2, -20, 8),
        // LEGWEAR
        item("legwear_tights", "LEGWEAR", 3, 5, 8, 20),
        item("legwear_thermal_tights", "LEGWEAR", 6, 3, -5, 12),
        // SHOES
        item("shoes_sandals", "SHOES", 0, 10, 24, 45),
        item("shoes_sneakers", "SHOES", 3, 6, 5, 40),
        item("shoes_warm", "SHOES", 7, 3, -10, 8),
        item("shoes_rain", "SHOES", 3, 2, -5, 40, water = true),
        // ACCESSORY
        item("acc_sun_hat", "ACCESSORY", 0, 8, 16, 50),
        item("acc_sunglasses", "ACCESSORY", 0, 10, -10, 50),
        item("acc_umbrella", "ACCESSORY", 0, 10, -10, 50, water = true),
        item("acc_umbrella_compact", "ACCESSORY", 0, 10, -10, 50, water = true, layer = "none"),
        item("acc_beanie", "ACCESSORY", 4, 3, -20, 8),
        item("acc_scarf", "ACCESSORY", 4, 3, -20, 8),
        item("acc_gloves", "ACCESSORY", 4, 3, -20, 8),
        // SUN PROTECTION
        item("acc_sunscreen", "SUN_PROTECTION", 0, 10, -10, 50, layer = "none"),
        item("outer_sun_shirt", "SUN_PROTECTION", 1, 9, 20, 50, layer = "none"),
        // SPECIAL
        item("snowman_set", "SPECIAL", 10, 0, -50, 8, layer = "snowman")
    )

    private fun o(slot: OptionSlot, level: String, male: String, female: String): List<OutfitOptionEntity> =
        listOf(
            OutfitOptionEntity("${slot.name}_${level}_M", slot.name, level, Presentation.MALE.name, male),
            OutfitOptionEntity("${slot.name}_${level}_F", slot.name, level, Presentation.FEMALE.name, female)
        )

    val options: List<OutfitOptionEntity> = listOf(
        // ---- TOP: decided by the personal MAXIMUM band ----
        o(OptionSlot.TOP, "EXTREME_COLD", "top_thermal top_sweater", "top_thermal top_sweater"),
        o(OptionSlot.TOP, "COLD", "top_long top_sweater", "top_long top_knit_top"),
        o(OptionSlot.TOP, "CHILLY", "top_long", "top_long"),
        o(OptionSlot.TOP, "COOL", "top_thin_long", "top_thin_long"),
        o(OptionSlot.TOP, "COMFORT", "top_short_sleeve", "top_short_sleeve"),
        o(OptionSlot.TOP, "WARM", "top_light_short", "top_light_short"),
        o(OptionSlot.TOP, "HOT", "top_quick_dry", "top_quick_dry"),
        o(OptionSlot.TOP, "SCORCHING", "top_ultralight", "top_ultralight"),
        // ---- BOTTOM: decided by the personal MINIMUM (and MAXIMUM above 24 C) ----
        o(OptionSlot.BOTTOM, "FLEECE", "bottom_fleece_pants", "bottom_fleece_pants"),
        o(OptionSlot.BOTTOM, "THICK", "bottom_thick_pants", "bottom_thick_pants"),
        o(OptionSlot.BOTTOM, "REGULAR", "bottom_pants", "bottom_pants"),
        o(OptionSlot.BOTTOM, "LIGHT", "bottom_light_pants", "bottom_light_pants"),
        o(OptionSlot.BOTTOM, "SHORTS", "bottom_shorts", "bottom_shorts"),
        // ---- ALT_BOTTOM: optional alternatives, women's skirts are never the default ----
        o(OptionSlot.ALT_BOTTOM, "FLEECE", "", ""),
        o(OptionSlot.ALT_BOTTOM, "THICK", "", "bottom_long_skirt legwear_thermal_tights"),
        o(OptionSlot.ALT_BOTTOM, "REGULAR", "", "bottom_long_skirt legwear_tights"),
        o(OptionSlot.ALT_BOTTOM, "LIGHT", "", "bottom_long_skirt"),
        o(OptionSlot.ALT_BOTTOM, "LIGHT_HOT", "bottom_shorts", "bottom_shorts bottom_short_skirt"),
        o(OptionSlot.ALT_BOTTOM, "SHORTS", "bottom_light_pants", "bottom_light_pants bottom_short_skirt"),
        // ---- OUTER: decided by the personal MINIMUM band ----
        o(OptionSlot.OUTER, "EXTREME", "outer_down", "outer_down"),
        o(OptionSlot.OUTER, "HEAVY", "outer_thick", "outer_thick"),
        o(OptionSlot.OUTER, "MEDIUM", "outer_light", "outer_cardigan"),
        o(OptionSlot.OUTER, "LIGHT", "outer_light", "outer_light"),
        o(OptionSlot.OUTER, "WINDPROOF", "outer_windbreaker", "outer_windbreaker"),
        // ---- SHOES / EXTRA ----
        o(OptionSlot.SHOES, "DEFAULT", "shoes_sneakers", "shoes_sneakers"),
        o(OptionSlot.SHOES, "EXTREME", "shoes_warm", "shoes_warm"),
        o(OptionSlot.EXTRA, "EXTREME", "acc_scarf acc_gloves acc_beanie", "acc_scarf acc_gloves acc_beanie")
    ).flatten()

    private fun m(kind: String, level: String, add: String, tip: String) = WeatherModifierEntity(kind, level, add, tip)

    val modifiers: List<WeatherModifierEntity> = listOf(
        // rain probability table (doc 6C): optional folding umbrella / umbrella / umbrella + waterproof layer / must prepare
        m("RAIN", "POP_SHORT", "acc_umbrella_compact", "TIP_RAIN_OPTIONAL"),
        m("RAIN", "POP_WATCH", "acc_umbrella", "TIP_RAIN_BRING"),
        m("RAIN", "POP_CARRY", "acc_umbrella outer_rain", "TIP_RAIN_SHELL"),
        m("RAIN", "POP_HIGH", "acc_umbrella outer_rain", "TIP_RAIN_MUST"),
        // real hourly intensity (doc 6C / 11): shoes_rain REPLACES the default shoes
        m("RAIN", "LIGHT", "acc_umbrella", "TIP_RAIN_LIGHT"),
        m("RAIN", "MODERATE", "acc_umbrella shoes_rain", "TIP_RAIN_MODERATE"),
        m("RAIN", "HEAVY", "acc_umbrella outer_rain shoes_rain", "TIP_RAIN_HEAVY"),
        m("THUNDER", "ANY", "acc_umbrella", "TIP_THUNDER"),
        // wind (doc 6A): the windbreaker itself is a gender-database row (OUTER/WINDPROOF)
        m("WIND", "MODERATE", "", "TIP_WIND_MODERATE"),
        m("WIND", "STRONG", "", "TIP_WIND"),
        m("WIND", "GALE", "", "TIP_WIND_GALE"),
        m("WIND", "STRONG_RAIN", "", "TIP_WIND_RAIN"),
        // UV (doc 6D)
        m("UV", "MODERATE", "acc_sunscreen", "TIP_UV_MODERATE"),
        m("UV", "HIGH", "acc_sun_hat acc_sunglasses acc_sunscreen", "TIP_UV_HIGH"),
        m("UV", "VERY_HIGH", "acc_sun_hat acc_sunglasses acc_sunscreen outer_sun_shirt", "TIP_UV_VERY_HIGH"),
        m("UV", "EXTREME", "acc_sun_hat acc_sunglasses acc_sunscreen outer_sun_shirt", "TIP_UV_EXTREME"),
        // heat (separate from UV)
        m("HEAT", "HOT", "", "TIP_HEAT_HYDRATE"),
        m("HEAT", "SCORCHING", "", "TIP_SCORCHING"),
        // humidity (doc 6B): material advice only
        m("HUMIDITY", "MID", "", "TIP_HUMID_BREATHABLE"),
        m("HUMIDITY", "HIGH", "", "TIP_HUMID_SWEAT"),
        m("HUMIDITY", "VERY", "", "TIP_HUMID_AVOID_HEAVY")
    )
}
