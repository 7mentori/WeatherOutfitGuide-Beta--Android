package app.weatheroutfit.core

import java.util.Locale

object LocaleUtil {
    /**
     * zh-TW / zh-HK / zh-MO / zh-Hant(-*) => Traditional Chinese UI. Everything else (incl. zh-CN, zh-SG, zh-Hans) => English.
     * (Android resource qualifiers do the real selection; this is used for non-resource decisions such as the geocoding language.)
     */
    fun isTraditionalChinese(locale: Locale): Boolean {
        if (!locale.language.equals("zh", ignoreCase = true)) return false
        val script = locale.script
        if (script.isNotEmpty()) return script.equals("Hant", ignoreCase = true)
        return locale.country.uppercase() in setOf("TW", "HK", "MO")
    }

    fun geocodingLanguage(locale: Locale): String = if (isTraditionalChinese(locale)) "zh" else "en"
}
