package app.weatheroutfit

import app.weatheroutfit.core.AppConfig
import app.weatheroutfit.core.LocaleUtil
import app.weatheroutfit.data.local.seed.SeedData
import app.weatheroutfit.data.remote.cwa.CwaGeography
import app.weatheroutfit.data.repository.RefreshCoordinator
import app.weatheroutfit.domain.model.CachedWeather
import app.weatheroutfit.domain.model.WeatherSnapshot
import app.weatheroutfit.domain.model.WeatherSource
import app.weatheroutfit.domain.weather.RefreshPolicy
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RefreshPolicyTest {
    private val iv = AppConfig.WEATHER_AUTO_REFRESH_INTERVAL_MS
    @Test fun `interval is 30 minutes`() = assertEquals(30L * 60 * 1000, iv)
    @Test fun `no previous success refreshes`() = assertTrue(RefreshPolicy.shouldAutoRefresh(null, 1_000))
    @Test fun `29 59 does not refresh`() = assertFalse(RefreshPolicy.shouldAutoRefresh(0, iv - 1))
    @Test fun `exactly 30 00 refreshes`() = assertTrue(RefreshPolicy.shouldAutoRefresh(0, iv))
    @Test fun `older than 30 min refreshes`() = assertTrue(RefreshPolicy.shouldAutoRefresh(0, iv + 1))
}

class LocaleUtilTest {
    private fun trad(tag: String) = LocaleUtil.isTraditionalChinese(Locale.forLanguageTag(tag))
    @Test fun `traditional chinese variants`() {
        listOf("zh-TW", "zh-HK", "zh-MO", "zh-Hant", "zh-Hant-TW", "zh-Hant-HK", "zh-Hant-MO").forEach { assertTrue(it, trad(it)) }
    }
    @Test fun `simplified and others are english`() {
        listOf("zh-CN", "zh-SG", "zh-Hans", "zh-Hans-CN", "zh-Hans-TW", "en-US", "ja-JP", "ko-KR").forEach { assertFalse(it, trad(it)) }
    }
    @Test fun `geocoding language`() {
        assertEquals("zh", LocaleUtil.geocodingLanguage(Locale.forLanguageTag("zh-TW")))
        assertEquals("en", LocaleUtil.geocodingLanguage(Locale.forLanguageTag("zh-CN")))
    }
}

class CwaGeographyTest {
    @Test fun `dataset ids follow the verified odd even pattern and are unique`() {
        val all = CwaGeography.counties
        assertEquals(22, all.size)
        all.forEachIndexed { i, c ->
            assertEquals("F-D0047-%03d".format(1 + 4 * i), c.threeDayId)
            assertEquals("F-D0047-%03d".format(3 + 4 * i), c.weekId)
        }
        assertEquals(44, all.flatMap { listOf(it.threeDayId, it.weekId) }.toSet().size)
    }
    @Test fun `ids confirmed from CWA data gov pages`() {
        assertEquals("F-D0047-007", CwaGeography.byKey("taoyuan")!!.weekId)
        assertEquals("F-D0047-075", CwaGeography.byKey("taichung")!!.weekId)
        assertEquals("F-D0047-087", CwaGeography.byKey("kinmen")!!.weekId)
        assertEquals("F-D0047-063", CwaGeography.byKey("taipei")!!.weekId)
    }
    @Test fun `taiwan gate`() {
        assertTrue(CwaGeography.isLikelyTaiwan(25.03, 121.56))   // Taipei
        assertTrue(CwaGeography.isLikelyTaiwan(23.57, 119.58))   // Penghu
        assertFalse(CwaGeography.isLikelyTaiwan(35.68, 139.69))  // Tokyo
        assertFalse(CwaGeography.isLikelyTaiwan(31.23, 121.47))  // Shanghai
    }
    @Test fun `nearest candidate`() {
        assertEquals("taipei", CwaGeography.candidateCounties(25.04, 121.55).first().key)
    }
}

class SeedDataTest {
    @Test fun `every band profile and style has a template`() {
        assertEquals(48, SeedData.templates.size)
        assertEquals(48, SeedData.templates.map { it.id }.toSet().size)
        assertEquals(48, SeedData.templates.map { Triple(it.bandKey, it.profile, it.presentation) }.toSet().size)
    }
    @Test fun `all referenced ids exist`() {
        val ids = SeedData.items.map { it.id }.toSet()
        SeedData.templates.forEach { t -> (t.itemIds + " " + t.optionalItemIds).split(' ').filter { it.isNotBlank() }.forEach { assertTrue(it, it in ids) } }
        SeedData.modifiers.forEach { m -> m.addItemIds.split(' ').filter { it.isNotBlank() }.forEach { assertTrue(it, it in ids) } }
    }
    @Test fun `catalog maps without dropping rows`() {
        assertEquals(SeedData.items.size, Fx.catalog.items.size)
        assertEquals(48, Fx.catalog.templates.size)
        assertEquals(SeedData.modifiers.size, Fx.catalog.modifiers.size)
    }
}

class SerializationTest {
    @Test fun `snapshot survives a json round trip including nulls`() {
        val snap = WeatherSnapshot(
            "l", WeatherSource.OPEN_METEO, "Asia/Taipei", listOf(Fx.slot(0, pop = null, precip = null)), emptyList(), null,
            Fx.capsFull, emptyList(), 0, Fx.HOUR
        )
        val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
        val s = json.encodeToString(WeatherSnapshot.serializer(), snap)
        assertEquals(snap, json.decodeFromString(WeatherSnapshot.serializer(), s))
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class RefreshCoordinatorTest {
    @Test fun `concurrent requests for the same key run once`() = runTest {
        val coordinator = RefreshCoordinator(this)
        val runs = AtomicInteger()
        val results = (1..3).map {
            async { coordinator.run("loc|src") { runs.incrementAndGet(); delay(100); "done" } }
        }.awaitAll()
        assertEquals(1, runs.get())
        assertTrue(results.all { it.getOrNull() == "done" })
        advanceUntilIdle()
        coordinator.run("loc|src") { runs.incrementAndGet(); "again" }
        assertEquals(2, runs.get())
    }

    @Test fun `different keys run independently`() = runTest {
        val coordinator = RefreshCoordinator(this)
        val runs = AtomicInteger()
        listOf("a|cwa", "a|open_meteo", "b|cwa").map { k -> async { coordinator.run(k) { runs.incrementAndGet(); delay(10) } } }.awaitAll()
        assertEquals(3, runs.get())
    }

    @Test fun `a failure is returned as Result and does not poison the next call`() = runTest {
        val coordinator = RefreshCoordinator(this)
        val first = coordinator.run("k") { error("boom") }
        assertTrue(first.isFailure)
        advanceUntilIdle()
        assertEquals("ok", coordinator.run("k") { "ok" }.getOrNull())
    }
}
