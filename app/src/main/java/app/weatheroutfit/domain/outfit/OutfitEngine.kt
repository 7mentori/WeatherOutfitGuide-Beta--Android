package app.weatheroutfit.domain.outfit

import app.weatheroutfit.core.AppConfig
import app.weatheroutfit.domain.model.AlertKind
import app.weatheroutfit.domain.model.ColdProfile
import app.weatheroutfit.domain.model.Presentation
import app.weatheroutfit.domain.model.RainIntensity
import app.weatheroutfit.domain.weather.Coverage
import app.weatheroutfit.domain.weather.PeriodWeather
import app.weatheroutfit.domain.weather.RainAdvisor
import app.weatheroutfit.domain.weather.UvAdvisor
import app.weatheroutfit.domain.weather.UvLevel
import app.weatheroutfit.domain.model.DayPart

/**
 * Pure, data-driven rule engine (no Android, no UI text).
 * Priority: 1) extreme cold  2) band + profile + presentation template  3) weather modifiers.
 * Presentation (male/female) only selects the template STYLE; it never changes the band.
 * Apparent temperature already contains wind/humidity effects, so they are NOT subtracted again.
 * Rain never adds warmth layers.
 */
class OutfitEngine(private val catalog: OutfitCatalog) {

    fun advise(period: PeriodWeather, profile: ColdProfile, presentation: Presentation): OutfitAdvice {
        val usedFallback = period.apparentMinC == null && period.tempMinC != null
        val ref = period.apparentMinC ?: period.tempMinC
        if (period.coverage == Coverage.NONE || ref == null) return insufficient()

        val band = TempBand.fromApparent(ref)
        val tips = mutableListOf<AdviceKey>()
        period.alerts.forEach { alertTip(it.kind)?.let(tips::add) }

        val rainLevel = rainLevel(period)
        val popLevel = period.popMaxPercent?.let(RainAdvisor::popLevel)

        val items: MutableList<String>
        val optional: MutableList<String>
        if (band == TempBand.EXTREME_COLD) {
            items = mutableListOf(SNOWMAN_ID)
            optional = mutableListOf()
        } else {
            val template = catalog.templates[TemplateKey(band, profile, presentation)]
                ?: catalog.templates[TemplateKey(band, profile, otherPresentation(presentation))]
                ?: return insufficient()
            items = template.itemIds.toMutableList()
            optional = template.optionalItemIds.toMutableList()
        }
        val extreme = band == TempBand.EXTREME_COLD

        // ---- rain (items only for non-extreme; safety tips always) ----
        if (rainLevel != null) {
            catalog.modifiers[ModifierKind.RAIN to rainLevel]?.let { m ->
                if (!extreme) items += m.addItemIds
                tips += m.tip
            }
        }
        if (period.hasThunder) {
            catalog.modifiers[ModifierKind.THUNDER to "ANY"]?.let { m ->
                if (!extreme) items += m.addItemIds
                tips += m.tip
            }
        }
        if (!period.hasQuantitativePrecip && (period.popMaxPercent ?: 0) >= 20) tips += AdviceKey.TIP_NO_RAIN_AMOUNT

        // ---- wind ----
        val strongWind = (period.windMaxMs ?: 0.0) >= AppConfig.STRONG_WIND_SUSTAINED_MS ||
            (period.gustMaxMs ?: 0.0) >= AppConfig.STRONG_WIND_GUST_MS ||
            period.alerts.any { it.kind == AlertKind.STRONG_WIND }
        if (strongWind) {
            val key = if (rainLevel != null) "STRONG_RAIN" else "STRONG"
            catalog.modifiers[ModifierKind.WIND to key]?.let { tips += it.tip }
            if (!extreme && band !in WARM_BANDS) {
                val idx = items.indexOfFirst { it == "outer_light" || it == "outer_cardigan" }
                when {
                    idx >= 0 -> items[idx] = "outer_windbreaker"
                    items.none { it.startsWith("outer_") } && "outer_windbreaker" !in optional -> optional += "outer_windbreaker"
                }
            }
        }

        // ---- UV (never at night) ----
        var uvLevel: UvLevel? = null
        if (period.window.part != DayPart.NIGHT && period.uvIndex != null) {
            val lvl = UvAdvisor.level(period.uvIndex)
            uvLevel = lvl
            val key = when (lvl) {
                UvLevel.LOW -> null
                UvLevel.MODERATE -> "MODERATE"
                UvLevel.HIGH -> "HIGH"
                UvLevel.VERY_HIGH -> "VERY_HIGH"
                UvLevel.EXTREME -> "EXTREME"
            }
            if (key != null) catalog.modifiers[ModifierKind.UV to key]?.let { m ->
                if (!extreme) items += m.addItemIds
                tips += m.tip
            }
        }

        // ---- heat (separate from UV) ----
        if ((period.apparentMaxC ?: period.tempMaxC ?: Double.NEGATIVE_INFINITY) >= AppConfig.HOT_APPARENT_C) {
            catalog.modifiers[ModifierKind.HEAT to "HOT"]?.let { tips += it.tip }
        }
        if (usedFallback) tips += AdviceKey.NOTE_FALLBACK_TEMP

        val resolved = if (extreme) items.distinct() else resolveConflicts(items.distinct(), band)
        return OutfitAdvice(
            kind = if (extreme) AdviceKind.EXTREME_COLD else AdviceKind.NORMAL,
            band = band,
            referenceTempC = ref,
            usedFallbackTemp = usedFallback,
            itemIds = resolved,
            optionalItemIds = optional.distinct().filter { it !in resolved },
            tips = tips.distinct(),
            popLevel = popLevel,
            rainIntensity = period.rainIntensity,
            uvLevel = uvLevel
        )
    }

    /** Intensity (real mm/h data) takes precedence; with probability only we just say "carry an umbrella". */
    internal fun rainLevel(p: PeriodWeather): String? {
        if (p.alerts.any { it.kind == AlertKind.HEAVY_RAIN }) return "HEAVY"
        when (p.rainIntensity) {
            RainIntensity.HEAVY -> return "HEAVY"
            RainIntensity.MODERATE -> return "MODERATE"
            RainIntensity.LIGHT -> return "LIGHT"
            else -> Unit
        }
        return if ((p.popMaxPercent ?: 0) >= 60) "POP_ONLY" else null
    }

    private fun resolveConflicts(ids: List<String>, band: TempBand): List<String> {
        var out = ids
        if ("shoes_rain" in out) out = out.filterNot { it == "shoes_sandals" || it == "shoes_sneakers" }
        if ("outer_rain" in out &&
            (band == TempBand.B30_PLUS || band == TempBand.B27_29 || "outer_thick" in out || "outer_down" in out)
        ) out = out.filterNot { it == "outer_rain" }
        if (band.ordinal < TempBand.B18_20.ordinal) out = out.filterNot { it == "acc_sun_hat" }
        if (band.ordinal < TempBand.B21_23.ordinal) out = out.filterNot { it == "outer_sun_shirt" }
        return out
    }

    private fun alertTip(kind: AlertKind): AdviceKey? = when (kind) {
        AlertKind.HEAVY_RAIN -> AdviceKey.ALERT_HEAVY_RAIN
        AlertKind.THUNDERSTORM -> AdviceKey.ALERT_THUNDER
        AlertKind.STRONG_WIND -> AdviceKey.ALERT_STRONG_WIND
        AlertKind.LOW_TEMPERATURE -> AdviceKey.ALERT_LOW_TEMP
        AlertKind.HIGH_TEMPERATURE -> AdviceKey.ALERT_HIGH_TEMP
        AlertKind.OTHER -> null
    }

    private fun otherPresentation(p: Presentation) = if (p == Presentation.MALE) Presentation.FEMALE else Presentation.MALE

    private fun insufficient() = OutfitAdvice(
        AdviceKind.INSUFFICIENT_DATA, null, null, false, emptyList(), emptyList(), emptyList(), null, null, null
    )

    companion object {
        const val SNOWMAN_ID = "snowman_set"
        private val WARM_BANDS = setOf(TempBand.B30_PLUS, TempBand.B27_29, TempBand.B24_26)
    }
}
