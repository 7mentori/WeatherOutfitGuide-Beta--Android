package app.weatheroutfit

import android.content.res.Configuration
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocaleResourceAndroidTest {
    private fun fullyEquipped(tag: String): String {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val cfg = Configuration(ctx.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
        return ctx.createConfigurationContext(cfg).getString(R.string.fully_equipped)
    }

    @Test fun traditionalChineseLocalesShowTraditionalChinese() {
        listOf("zh-TW", "zh-HK", "zh-MO", "zh-Hant", "zh-Hant-TW").forEach { assertEquals(it, "全副武裝！", fullyEquipped(it)) }
    }

    @Test fun simplifiedChineseAndEverythingElseShowEnglish() {
        listOf("zh-CN", "zh-SG", "zh-Hans", "zh-Hans-CN", "ja-JP", "ko-KR", "fr-FR", "en-US").forEach {
            assertEquals(it, "Fully Equipped!", fullyEquipped(it))
        }
    }
}
