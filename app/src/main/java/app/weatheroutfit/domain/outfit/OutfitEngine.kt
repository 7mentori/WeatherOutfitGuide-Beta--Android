package app.weatheroutfit.domain.outfit

import app.weatheroutfit.core.AppConfig
import app.weatheroutfit.domain.model.AlertKind
import app.weatheroutfit.domain.model.ColdProfile
import app.weatheroutfit.domain.model.DayPart
import app.weatheroutfit.domain.model.Presentation
import app.weatheroutfit.domain.model.RainIntensity
import app.weatheroutfit.domain.weather.Coverage
import app.weatheroutfit.domain.weather.PeriodWeather
import app.weatheroutfit.domain.weather.PopLevel
import app.weatheroutfit.domain.weather.RainAdvisor
import app.weatheroutfit.domain.weather.UvAdvisor
import app.weatheroutfit.domain.weather.UvLevel
import app.weatheroutfit.domain.weather.WindAdvisor
import app.weatheroutfit.domain.weather.WindLevel

/**
 * Weather Outfit Rule Engine v1.0 - deterministic, pure Kotlin, no UI text.
 *
 * Order (doc section 7 / 14):
 *  1 official alerts (tips)      2 personal temperature  T = feels-like + P      3 extreme cold (personal MIN <= 8)
 *  4 top  <- personal MAX        5 bottom <- personal MIN (and MAX for shorts)   6 outer <- personal MIN and delta T
 *  7 wind + humidity             8 rain + UV protection  9 gender database      10 result with its derivation
 *
 * Male and female share ONE temperature algorithm; only the option rows (gender database) differ.
 * Feels-like already contains wind chill and humidity, so neither changes the temperature here.
 * Warmth and weather protection are separate: rain / UV never add warm layers.
 */
class OutfitEngine(private val catalog: OutfitCatalog) {

    private enum class OuterMode { NONE, OPTIONAL, CARRY, WEAR }

    fun advise(period: PeriodWeather, profile: ColdProfile, presentation: Presentation): OutfitAdvice {
        // ---- inputs: prefer feels-like, fall back to actual temperature and say so ----
        val minFeels = period.apparentMinC ?: period.tempMinC
        if (period.coverage == Coverage.NONE || minFeels == null) return OutfitAdvice(AdviceKind.INSUFFICIENT_DATA)
        val maxFeels = maxOf(period.apparentMaxC ?: period.tempMaxC ?: minFeels, minFeels)
        val gaps = mutableListOf<DataGap>()
        if (period.apparentMinC == null || period.apparentMaxC == null) gaps += DataGap.FEELS_LIKE

        // ---- personal temperature ----
        val offset = when (profile) {
            ColdProfile.COLD -> AppConfig.PERSONAL_OFFSET_COLD_C
            ColdProfile.NORMAL -> AppConfig.PERSONAL_OFFSET_NORMAL_C
            ColdProfile.HOT -> AppConfig.PERSONAL_OFFSET_HOT_C
        }
        val pMin = minFeels + offset
        val pMax = maxFeels + offset
        val delta = pMax - pMin
        val layering = delta >= AppConfig.LAYERING_DELTA_C
        val extreme = pMin <= AppConfig.EXTREME_COLD_THRESHOLD_C
        val topBand = if (extreme) TempBand.EXTREME_COLD else TempBand.fromPersonal(pMax)
        val outerBand = TempBand.fromPersonal(pMin)

        fun other(p: Presentation) = if (p == Presentation.MALE) Presentation.FEMALE else Presentation.MALE
        fun opt(slot: OptionSlot, level: String): List<String> =
            catalog.options[OptionKey(slot, level, presentation)]
                ?: catalog.options[OptionKey(slot, level, other(presentation))]
                ?: emptyList()
        fun mod(kind: ModifierKind, level: String) = catalog.modifiers[kind to level]

        val tips = mutableListOf<AdviceKey>()
        // 1. official alerts first
        period.alerts.forEach { alertTip(it.kind)?.let(tips::add) }

        // ---- 4/5. main garments ----
        var top = opt(OptionSlot.TOP, topBand.name)
        val bottomLevel = bottomLevel(pMin, pMax, extreme)
        val bottom = opt(OptionSlot.BOTTOM, bottomLevel)
        val altKey = if (bottomLevel == "LIGHT" && pMax > AppConfig.SHORTS_CONSIDER_ABOVE_C) "LIGHT_HOT" else bottomLevel
        val alt = if (extreme) emptyList() else opt(OptionSlot.ALT_BOTTOM, altKey)
        var shoes = opt(OptionSlot.SHOES, if (extreme) "EXTREME" else "DEFAULT")
        val extra = if (extreme) opt(OptionSlot.EXTRA, "EXTREME") else emptyList()
        if (top.isEmpty() || bottom.isEmpty()) return OutfitAdvice(AdviceKind.INSUFFICIENT_DATA) // catalog missing rows

        // ---- 6. outerwear: minimum decides, delta T decides worn vs carried ----
        var outerIds: List<String> = emptyList()
        var outerMode = OuterMode.NONE
        when (outerBand) {
            TempBand.EXTREME_COLD -> { outerIds = opt(OptionSlot.OUTER, "EXTREME"); outerMode = OuterMode.WEAR }
            TempBand.COLD -> {
                outerIds = opt(OptionSlot.OUTER, "HEAVY")
                outerMode = if (layering) OuterMode.CARRY else OuterMode.WEAR
            }
            TempBand.CHILLY -> {
                outerIds = opt(OptionSlot.OUTER, "MEDIUM")
                outerMode = if (layering) OuterMode.CARRY else OuterMode.WEAR
            }
            TempBand.COOL -> { outerIds = opt(OptionSlot.OUTER, "LIGHT"); outerMode = OuterMode.CARRY }
            TempBand.COMFORT -> if (layering) { outerIds = opt(OptionSlot.OUTER, "LIGHT"); outerMode = OuterMode.OPTIONAL }
            else -> Unit
        }

        // ---- 7a. wind: only adds a windproof layer / reminders ----
        var windLevel = WindAdvisor.level(period.windMaxMs, period.gustMaxMs)
        if (period.alerts.any { it.kind == AlertKind.STRONG_WIND } && windLevel.ordinal < WindLevel.STRONG.ordinal) {
            windLevel = WindLevel.STRONG
        }
        if (period.windMaxMs == null) gaps += DataGap.WIND
        val windbreaker = when (windLevel) {
            WindLevel.MODERATE -> pMin <= AppConfig.WIND_COOL_MAX_C
            WindLevel.STRONG, WindLevel.GALE -> pMin <= AppConfig.WIND_STRONG_COOL_MAX_C
            else -> false
        }
        if (windbreaker) {
            outerIds = if (outerIds.isEmpty()) opt(OptionSlot.OUTER, "WINDPROOF")
            else outerIds.map { if (it == "outer_light" || it == "outer_cardigan") "outer_windbreaker" else it }
            if (outerMode == OuterMode.NONE || outerMode == OuterMode.OPTIONAL) outerMode = OuterMode.CARRY
        }
        when (windLevel) {
            WindLevel.MODERATE -> if (windbreaker) mod(ModifierKind.WIND, "MODERATE")?.let { tips += it.tip }
            WindLevel.STRONG -> mod(ModifierKind.WIND, "STRONG")?.let { tips += it.tip }
            WindLevel.GALE -> mod(ModifierKind.WIND, "GALE")?.let { tips += it.tip }
            else -> Unit
        }

        // ---- 7b. humidity: material advice only, never changes the temperature ----
        val rh = period.humidityPercent
        if (rh == null) {
            gaps += DataGap.HUMIDITY
        } else {
            val sweatPriority = pMax >= AppConfig.SWEAT_PRIORITY_MIN_TEMP_C && rh >= AppConfig.SWEAT_PRIORITY_MIN_HUMIDITY_PCT
            when {
                rh > AppConfig.HUMIDITY_SWEAT_MAX_PCT -> {
                    mod(ModifierKind.HUMIDITY, "VERY")?.let { tips += it.tip }
                    if (sweatPriority) mod(ModifierKind.HUMIDITY, "HIGH")?.let { tips += it.tip }
                }
                sweatPriority || rh > AppConfig.HUMIDITY_BREATHABLE_MAX_PCT ->
                    mod(ModifierKind.HUMIDITY, "HIGH")?.let { tips += it.tip }
                rh > AppConfig.HUMIDITY_COMFORT_MAX_PCT ->
                    mod(ModifierKind.HUMIDITY, "MID")?.let { tips += it.tip }
            }
            if (sweatPriority) {
                top = top.map { if (it == "top_short_sleeve" || it == "top_light_short") "top_quick_dry" else it }
            }
        }

        // ---- 8a. rain protection (probability table + real hourly intensity when available) ----
        val popLevel = period.popMaxPercent?.let(RainAdvisor::popLevel)
        if (period.popMaxPercent == null) gaps += DataGap.POP
        val popKey = when (popLevel) {
            PopLevel.SHORT -> "POP_SHORT"
            PopLevel.WATCH -> "POP_WATCH"
            PopLevel.CARRY -> "POP_CARRY"
            PopLevel.HIGH -> "POP_HIGH"
            else -> null
        }
        val intensityKey = when {
            period.alerts.any { it.kind == AlertKind.HEAVY_RAIN } -> "HEAVY"
            period.rainIntensity == RainIntensity.HEAVY -> "HEAVY"
            period.rainIntensity == RainIntensity.MODERATE -> "MODERATE"
            period.rainIntensity == RainIntensity.LIGHT -> "LIGHT"
            else -> null
        }
        val bring = mutableListOf<String>()
        val optional = mutableListOf<String>()
        var rainShoes = false
        for (key in listOfNotNull(popKey, intensityKey)) {
            val m = mod(ModifierKind.RAIN, key) ?: continue
            for (id in m.addItemIds) when {
                id == "shoes_rain" -> rainShoes = true
                key == "POP_SHORT" -> optional += id
                else -> bring += id
            }
        }
        // one rain tip: real intensity beats the probability table
        (intensityKey ?: popKey)?.let { k -> mod(ModifierKind.RAIN, k)?.let { tips += it.tip } }
        if (!period.hasQuantitativePrecip && (period.popMaxPercent ?: 0) >= 20) gaps += DataGap.RAIN_AMOUNT
        if (period.hasThunder) {
            mod(ModifierKind.THUNDER, "ANY")?.let { m -> bring += m.addItemIds; tips += m.tip }
        }
        if (windLevel.ordinal >= WindLevel.STRONG.ordinal && (bring.isNotEmpty() || popKey != null || intensityKey != null)) {
            mod(ModifierKind.WIND, "STRONG_RAIN")?.let { tips += it.tip }
        }
        if (period.hasThunder || intensityKey == "HEAVY" || windLevel.ordinal >= WindLevel.STRONG.ordinal) {
            tips += AdviceKey.TIP_SHOES_GRIP
        }
        if (rainShoes && !extreme) shoes = listOf("shoes_rain")

        // ---- 8b. UV: sun protection only, never at night, never changes warmth ----
        val sun = mutableListOf<String>()
        var uvLevel: UvLevel? = null
        if (period.window.part != DayPart.NIGHT) {
            val uv = period.uvIndex
            if (uv == null) {
                gaps += DataGap.UV
            } else {
                val lvl = UvAdvisor.level(uv)
                uvLevel = lvl
                val key = when (lvl) {
                    UvLevel.LOW -> null
                    UvLevel.MODERATE -> "MODERATE"
                    UvLevel.HIGH -> "HIGH"
                    UvLevel.VERY_HIGH -> "VERY_HIGH"
                    UvLevel.EXTREME -> "EXTREME"
                }
                key?.let { mod(ModifierKind.UV, it) }?.let { m -> sun += m.addItemIds; tips += m.tip }
            }
        }
        val sunItems = sun.filterNot {
            (it == "acc_sun_hat" && topBand.ordinal < TempBand.COOL.ordinal) ||
                (it == "outer_sun_shirt" && topBand.ordinal < TempBand.COMFORT.ordinal)
        }.distinct()

        // ---- heat reminders (separate from UV) ----
        if (maxFeels >= AppConfig.HOT_APPARENT_C) mod(ModifierKind.HEAT, "HOT")?.let { tips += it.tip }
        if (pMax > AppConfig.SCORCHING_ABOVE_C) mod(ModifierKind.HEAT, "SCORCHING")?.let { tips += it.tip }
        if (layering) tips += AdviceKey.NOTE_LAYERING

        // ---- 9/10. assemble ----
        val wear = (top + (if (outerMode == OuterMode.WEAR) outerIds else emptyList()) + bottom + shoes + extra).distinct()
        if (outerMode == OuterMode.CARRY) bring += outerIds
        if (outerMode == OuterMode.OPTIONAL) optional += outerIds
        val bringFinal = bring.distinct().filter { it !in wear }
        val optionalFinal = optional.distinct().filter { it !in wear && it !in bringFinal }
        val illustration = (
            wear + sunItems.filter { it == "acc_sun_hat" || it == "acc_sunglasses" } +
                (if ("acc_umbrella" in bringFinal) listOf("acc_umbrella") else emptyList())
            ).distinct()

        return OutfitAdvice(
            kind = if (extreme) AdviceKind.EXTREME_COLD else AdviceKind.NORMAL,
            band = topBand,
            personalOffsetC = offset.toInt(),
            personalMinC = pMin,
            personalMaxC = pMax,
            deltaC = delta,
            layering = layering,
            wearIds = wear,
            bringIds = bringFinal,
            optionalIds = optionalFinal,
            altBottomIds = alt.filter { it !in wear },
            sunIds = sunItems,
            illustrationIds = illustration,
            tips = tips.distinct(),
            gaps = gaps.distinct(),
            popLevel = popLevel,
            rainIntensity = period.rainIntensity,
            uvLevel = uvLevel
        )
    }

    /** Bottoms follow the personal MINIMUM; above 24 C the maximum decides between light trousers and shorts. */
    private fun bottomLevel(pMin: Double, pMax: Double, extreme: Boolean): String = when {
        extreme -> "FLEECE"
        pMin <= AppConfig.BOTTOM_THICK_MAX_C -> "THICK"
        pMin <= AppConfig.BOTTOM_REGULAR_MAX_C -> "REGULAR"
        pMin <= AppConfig.BOTTOM_LIGHT_MAX_C -> "LIGHT"
        pMax <= AppConfig.SHORTS_CONSIDER_ABOVE_C -> "LIGHT"
        else -> "SHORTS"
    }

    private fun alertTip(kind: AlertKind): AdviceKey? = when (kind) {
        AlertKind.HEAVY_RAIN -> AdviceKey.ALERT_HEAVY_RAIN
        AlertKind.THUNDERSTORM -> AdviceKey.ALERT_THUNDER
        AlertKind.STRONG_WIND -> AdviceKey.ALERT_STRONG_WIND
        AlertKind.LOW_TEMPERATURE -> AdviceKey.ALERT_LOW_TEMP
        AlertKind.HIGH_TEMPERATURE -> AdviceKey.ALERT_HIGH_TEMP
        AlertKind.OTHER -> null
    }
}
