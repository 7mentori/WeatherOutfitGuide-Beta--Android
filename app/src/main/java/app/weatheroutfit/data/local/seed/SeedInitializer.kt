package app.weatheroutfit.data.local.seed

import app.weatheroutfit.core.AppConfig
import app.weatheroutfit.data.local.ClothingDao
import app.weatheroutfit.data.local.ClothingItemEntity
import app.weatheroutfit.data.local.OutfitTemplateEntity
import app.weatheroutfit.data.local.WeatherModifierEntity
import app.weatheroutfit.data.local.SettingsStore
import app.weatheroutfit.domain.model.ColdProfile
import app.weatheroutfit.domain.model.Presentation
import app.weatheroutfit.domain.outfit.AdviceKey
import app.weatheroutfit.domain.outfit.ClothingCategory
import app.weatheroutfit.domain.outfit.ClothingItem
import app.weatheroutfit.domain.outfit.ModifierKind
import app.weatheroutfit.domain.outfit.OutfitCatalog
import app.weatheroutfit.domain.outfit.OutfitTemplate
import app.weatheroutfit.domain.outfit.TempBand
import app.weatheroutfit.domain.outfit.TemplateKey
import app.weatheroutfit.domain.outfit.WeatherModifier

class SeedInitializer(private val dao: ClothingDao, private val settings: SettingsStore) {

    /** Idempotent. Re-seeds when seed tables are empty or SEED_VERSION increased. Throws on failure. */
    suspend fun ensureSeeded() {
        val stored = settings.seedVersion()
        val empty = dao.itemCount() == 0 || dao.templateCount() == 0
        if (empty || stored < AppConfig.SEED_VERSION) {
            dao.replaceAll(SeedData.items, SeedData.templates, SeedData.modifiers)
            settings.setSeedVersion(AppConfig.SEED_VERSION)
        }
    }

    suspend fun loadCatalog(): OutfitCatalog = CatalogMapper.toCatalog(dao.items(), dao.templates(), dao.modifiers())
}

/** Entity -> domain conversion (pure, unit-testable). Unknown rows are skipped instead of crashing. */
object CatalogMapper {
    fun toCatalog(
        items: List<ClothingItemEntity>,
        templates: List<OutfitTemplateEntity>,
        modifiers: List<WeatherModifierEntity>
    ): OutfitCatalog {
        val itemMap = items.mapNotNull { e ->
            val cat = runCatching { ClothingCategory.valueOf(e.category) }.getOrNull() ?: return@mapNotNull null
            e.id to ClothingItem(e.id, cat, e.nameKey, e.warmth, e.breathability, e.minTempC, e.maxTempC, e.windproof, e.waterproof, e.layerId)
        }.toMap()

        val templateMap = templates.mapNotNull { e ->
            val band = TempBand.fromKey(e.bandKey) ?: return@mapNotNull null
            val profile = runCatching { ColdProfile.valueOf(e.profile) }.getOrNull() ?: return@mapNotNull null
            val pres = runCatching { Presentation.valueOf(e.presentation) }.getOrNull() ?: return@mapNotNull null
            TemplateKey(band, profile, pres) to OutfitTemplate(band, profile, pres, e.itemIds.ids(), e.optionalItemIds.ids())
        }.toMap()

        val modMap = modifiers.mapNotNull { e ->
            val kind = runCatching { ModifierKind.valueOf(e.kind) }.getOrNull() ?: return@mapNotNull null
            val tip = runCatching { AdviceKey.valueOf(e.tipKey) }.getOrNull() ?: return@mapNotNull null
            (kind to e.level) to WeatherModifier(kind, e.level, e.addItemIds.ids(), tip)
        }.toMap()

        return OutfitCatalog(itemMap, templateMap, modMap)
    }

    private fun String.ids(): List<String> = split(' ').filter { it.isNotBlank() }
}
