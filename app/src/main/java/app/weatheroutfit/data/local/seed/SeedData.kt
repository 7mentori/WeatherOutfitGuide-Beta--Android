package app.weatheroutfit.data.local.seed

import app.weatheroutfit.data.local.ClothingItemEntity
import app.weatheroutfit.data.local.OutfitTemplateEntity
import app.weatheroutfit.data.local.WeatherModifierEntity
import app.weatheroutfit.domain.model.ColdProfile
import app.weatheroutfit.domain.model.Presentation
import app.weatheroutfit.domain.outfit.TempBand

/**
 * Initial clothing database shipped with the APK.
 * Template content follows the specification table literally where it names clothes; male/female differ in
 * STYLE (e.g. skirt + tights vs trousers) while keeping the same warmth class.
 * Row format for item(): id, category, warmth(0-10), breathability(0-10), minC, maxC, windproof, waterproof, layer.
 */
object SeedData {

    private fun item(
        id: String, category: String, warmth: Int, breath: Int, minC: Int, maxC: Int,
        wind: Boolean = false, water: Boolean = false, layer: String = id
    ) = ClothingItemEntity(id, category, "clothing_$id", warmth, breath, minC, maxC, wind, water, layer)

    val items: List<ClothingItemEntity> = listOf(
        // TOP
        item("top_sleeveless", "TOP", 0, 10, 28, 45),
        item("top_light_short", "TOP", 1, 10, 27, 45),
        item("top_short_sleeve", "TOP", 2, 8, 22, 45),
        item("top_thin_long", "TOP", 3, 7, 18, 26),
        item("top_knit_top", "TOP", 4, 5, 13, 22),
        item("top_long", "TOP", 4, 6, 12, 22),
        item("top_thick_long", "TOP", 5, 5, 8, 18),
        item("top_thermal", "TOP", 6, 3, -10, 12),
        item("top_sweater", "TOP", 7, 3, 5, 15),
        // OUTER
        item("outer_light", "OUTER", 3, 7, 15, 24),
        item("outer_cardigan", "OUTER", 3, 6, 15, 24),
        item("outer_windbreaker", "OUTER", 4, 4, 10, 22, wind = true),
        item("outer_rain", "OUTER", 3, 2, 10, 25, wind = true, water = true),
        item("outer_thick", "OUTER", 7, 3, 0, 14),
        item("outer_down", "OUTER", 9, 2, -20, 8, wind = true),
        // BOTTOM
        item("bottom_shorts", "BOTTOM", 0, 10, 26, 45),
        item("bottom_short_skirt", "BOTTOM", 0, 10, 26, 45),
        item("bottom_light_pants", "BOTTOM", 2, 8, 22, 45),
        item("bottom_long_skirt", "BOTTOM", 2, 8, 18, 40),
        item("bottom_pants", "BOTTOM", 4, 6, 10, 28),
        item("bottom_thick_pants", "BOTTOM", 6, 3, -5, 14),
        // LEGWEAR
        item("legwear_tights", "LEGWEAR", 3, 5, 8, 20),
        item("legwear_thermal_tights", "LEGWEAR", 6, 3, -5, 12),
        // SHOES
        item("shoes_sandals", "SHOES", 0, 10, 24, 45),
        item("shoes_sneakers", "SHOES", 3, 6, 5, 40),
        item("shoes_warm", "SHOES", 7, 3, -10, 12),
        item("shoes_rain", "SHOES", 3, 2, -5, 40, water = true),
        // ACCESSORY
        item("acc_sun_hat", "ACCESSORY", 0, 8, 15, 45),
        item("acc_sunglasses", "ACCESSORY", 0, 10, -10, 45),
        item("acc_umbrella", "ACCESSORY", 0, 10, -10, 45, water = true),
        item("acc_beanie", "ACCESSORY", 4, 3, -20, 10),
        item("acc_scarf", "ACCESSORY", 4, 3, -20, 12),
        item("acc_gloves", "ACCESSORY", 4, 3, -20, 8),
        // SUN PROTECTION
        item("acc_sunscreen", "SUN_PROTECTION", 0, 10, -10, 45, layer = "none"),
        item("outer_sun_shirt", "SUN_PROTECTION", 1, 9, 20, 45, layer = "none"),
        // SPECIAL
        item("snowman_set", "SPECIAL", 10, 0, -50, 8, layer = "snowman")
    )

    private fun t(band: TempBand, profile: String, pres: String, main: String, optional: String = "") =
        OutfitTemplateEntity(
            id = "${band.key}_${profile}_$pres",
            bandKey = band.key, profile = profile, presentation = pres,
            itemIds = main, optionalItemIds = optional
        )

    private const val C = "COLD"
    private const val N = "NORMAL"
    private const val H = "HOT"
    private const val M = "MALE"
    private const val F = "FEMALE"

    val templates: List<OutfitTemplateEntity> = listOf(
        // ---- 30 C and above ----
        t(TempBand.B30_PLUS, C, M, "top_short_sleeve bottom_light_pants shoes_sneakers"),
        t(TempBand.B30_PLUS, C, F, "top_short_sleeve bottom_long_skirt shoes_sneakers"),
        t(TempBand.B30_PLUS, N, M, "top_short_sleeve bottom_shorts shoes_sneakers"),
        t(TempBand.B30_PLUS, N, F, "top_short_sleeve bottom_light_pants shoes_sneakers"),
        t(TempBand.B30_PLUS, H, M, "top_light_short bottom_shorts shoes_sandals"),
        t(TempBand.B30_PLUS, H, F, "top_sleeveless bottom_short_skirt shoes_sandals"),
        // ---- 27-29 ----
        t(TempBand.B27_29, C, M, "top_short_sleeve bottom_light_pants shoes_sneakers"),
        t(TempBand.B27_29, C, F, "top_short_sleeve bottom_long_skirt shoes_sneakers"),
        t(TempBand.B27_29, N, M, "top_short_sleeve bottom_pants shoes_sneakers"),
        t(TempBand.B27_29, N, F, "top_short_sleeve bottom_short_skirt shoes_sneakers"),
        t(TempBand.B27_29, H, M, "top_light_short bottom_shorts shoes_sandals"),
        t(TempBand.B27_29, H, F, "top_light_short bottom_short_skirt shoes_sandals"),
        // ---- 24-26 ----
        t(TempBand.B24_26, C, M, "top_short_sleeve bottom_light_pants shoes_sneakers"),
        t(TempBand.B24_26, C, F, "top_short_sleeve bottom_light_pants shoes_sneakers", "outer_cardigan"),
        t(TempBand.B24_26, N, M, "top_short_sleeve bottom_pants shoes_sneakers"),
        t(TempBand.B24_26, N, F, "top_short_sleeve bottom_long_skirt shoes_sneakers"),
        t(TempBand.B24_26, H, M, "top_short_sleeve bottom_shorts shoes_sneakers"),
        t(TempBand.B24_26, H, F, "top_short_sleeve bottom_short_skirt shoes_sandals"),
        // ---- 21-23 ----
        t(TempBand.B21_23, C, M, "top_thin_long bottom_pants shoes_sneakers"),
        t(TempBand.B21_23, C, F, "top_knit_top bottom_pants shoes_sneakers"),
        t(TempBand.B21_23, N, M, "top_short_sleeve bottom_pants shoes_sneakers", "outer_light"),
        t(TempBand.B21_23, N, F, "top_short_sleeve bottom_long_skirt shoes_sneakers", "outer_cardigan"),
        t(TempBand.B21_23, H, M, "top_short_sleeve bottom_light_pants shoes_sneakers"),
        t(TempBand.B21_23, H, F, "top_light_short bottom_long_skirt shoes_sandals"),
        // ---- 18-20 ----
        t(TempBand.B18_20, C, M, "top_long outer_light bottom_pants shoes_sneakers"),
        t(TempBand.B18_20, C, F, "top_knit_top outer_cardigan bottom_pants shoes_sneakers"),
        t(TempBand.B18_20, N, M, "top_thin_long bottom_pants shoes_sneakers"),
        t(TempBand.B18_20, N, F, "top_thin_long bottom_long_skirt shoes_sneakers"),
        t(TempBand.B18_20, H, M, "top_short_sleeve outer_light bottom_light_pants shoes_sneakers"),
        t(TempBand.B18_20, H, F, "top_short_sleeve outer_cardigan bottom_light_pants shoes_sneakers"),
        // ---- 15-17 ----
        t(TempBand.B15_17, C, M, "top_sweater outer_windbreaker bottom_pants shoes_sneakers"),
        t(TempBand.B15_17, C, F, "top_sweater outer_windbreaker bottom_long_skirt legwear_thermal_tights shoes_sneakers"),
        t(TempBand.B15_17, N, M, "top_long outer_light bottom_pants shoes_sneakers"),
        t(TempBand.B15_17, N, F, "top_knit_top outer_light bottom_long_skirt legwear_tights shoes_sneakers"),
        t(TempBand.B15_17, H, M, "top_long bottom_pants shoes_sneakers", "outer_light"),
        t(TempBand.B15_17, H, F, "top_long bottom_pants shoes_sneakers", "outer_cardigan"),
        // ---- 12-14 ----
        t(TempBand.B12_14, C, M, "top_sweater outer_thick bottom_pants shoes_sneakers"),
        t(TempBand.B12_14, C, F, "top_sweater outer_thick bottom_long_skirt legwear_thermal_tights shoes_sneakers"),
        t(TempBand.B12_14, N, M, "top_thick_long outer_thick bottom_pants shoes_sneakers"),
        t(TempBand.B12_14, N, F, "top_knit_top outer_thick bottom_long_skirt legwear_tights shoes_sneakers"),
        t(TempBand.B12_14, H, M, "top_long outer_windbreaker bottom_pants shoes_sneakers"),
        t(TempBand.B12_14, H, F, "top_long outer_windbreaker bottom_long_skirt legwear_tights shoes_sneakers"),
        // ---- 9-11 ----
        t(TempBand.B09_11, C, M, "top_thermal top_sweater outer_thick bottom_thick_pants shoes_warm"),
        t(TempBand.B09_11, C, F, "top_thermal top_sweater outer_thick bottom_long_skirt legwear_thermal_tights shoes_warm"),
        t(TempBand.B09_11, N, M, "top_sweater outer_thick bottom_pants shoes_warm"),
        t(TempBand.B09_11, N, F, "top_sweater outer_thick bottom_long_skirt legwear_tights shoes_warm"),
        t(TempBand.B09_11, H, M, "top_thick_long outer_thick bottom_pants shoes_sneakers"),
        t(TempBand.B09_11, H, F, "top_thick_long outer_thick bottom_long_skirt legwear_tights shoes_sneakers")
    )

    private fun m(kind: String, level: String, add: String, tip: String) = WeatherModifierEntity(kind, level, add, tip)

    val modifiers: List<WeatherModifierEntity> = listOf(
        m("RAIN", "POP_ONLY", "acc_umbrella", "TIP_RAIN_POP_ONLY"),
        m("RAIN", "LIGHT", "acc_umbrella", "TIP_RAIN_LIGHT"),
        m("RAIN", "MODERATE", "acc_umbrella", "TIP_RAIN_MODERATE"),
        m("RAIN", "HEAVY", "acc_umbrella shoes_rain outer_rain", "TIP_RAIN_HEAVY"),
        m("THUNDER", "ANY", "acc_umbrella", "TIP_THUNDER"),
        m("WIND", "STRONG", "", "TIP_WIND"),
        m("WIND", "STRONG_RAIN", "", "TIP_WIND_RAIN"),
        m("UV", "MODERATE", "acc_sunscreen", "TIP_UV_MODERATE"),
        m("UV", "HIGH", "acc_sun_hat acc_sunglasses acc_sunscreen", "TIP_UV_HIGH"),
        m("UV", "VERY_HIGH", "acc_sun_hat acc_sunglasses acc_sunscreen outer_sun_shirt", "TIP_UV_VERY_HIGH"),
        m("UV", "EXTREME", "acc_sun_hat acc_sunglasses acc_sunscreen outer_sun_shirt", "TIP_UV_EXTREME"),
        m("HEAT", "HOT", "", "TIP_HEAT_HYDRATE")
    )
}
