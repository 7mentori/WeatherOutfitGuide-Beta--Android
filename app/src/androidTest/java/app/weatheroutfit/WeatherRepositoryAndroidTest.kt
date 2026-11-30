package app.weatheroutfit

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.weatheroutfit.data.local.AppDatabase
import app.weatheroutfit.data.local.SavedLocationEntity
import app.weatheroutfit.data.remote.ProviderResult
import app.weatheroutfit.data.remote.WeatherProvider
import app.weatheroutfit.data.repository.RefreshCoordinator
import app.weatheroutfit.data.repository.WeatherRepository
import app.weatheroutfit.domain.model.ForecastSlot
import app.weatheroutfit.domain.model.LocationInfo
import app.weatheroutfit.domain.model.SourceCapabilities
import app.weatheroutfit.domain.model.UvKind
import app.weatheroutfit.domain.model.WeatherError
import app.weatheroutfit.domain.model.WeatherSnapshot
import app.weatheroutfit.domain.model.WeatherSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private class FakeProvider(override val source: WeatherSource) : WeatherProvider {
    var failure: Throwable? = null
    var calls = 0
    var marker = 20.0
    override suspend fun fetch(location: LocationInfo, nowMs: Long): ProviderResult {
        calls++
        failure?.let { throw it }
        val slot = ForecastSlot(0, 3_600_000, tempMinC = marker, tempMaxC = marker)
        val snap = WeatherSnapshot(
            location.id, source, "Asia/Taipei", listOf(slot), emptyList(), null,
            SourceCapabilities(false, UvKind.NONE, false), emptyList(), 0, 3_600_000
        )
        return ProviderResult(snap, "Asia/Taipei", "taipei", "中正區")
    }
}

@RunWith(AndroidJUnit4::class)
class WeatherRepositoryAndroidTest {
    private lateinit var db: AppDatabase
    private lateinit var cwa: FakeProvider
    private lateinit var om: FakeProvider
    private lateinit var repo: WeatherRepository
    private var now = 1_000L
    private val loc = LocationInfo("l1", "Taipei", null, "Taiwan", "TW", 25.03, 121.56, "Asia/Taipei", false)

    @Before fun setUp() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        db.locationDao().upsert(SavedLocationEntity("l1", "Taipei", null, "Taiwan", "TW", 25.03, 121.56, "Asia/Taipei", false, 1, 0, null, null))
        cwa = FakeProvider(WeatherSource.CWA); om = FakeProvider(WeatherSource.OPEN_METEO)
        repo = WeatherRepository(
            db, mapOf(WeatherSource.CWA to cwa, WeatherSource.OPEN_METEO to om),
            RefreshCoordinator(CoroutineScope(Dispatchers.Default)), Json { ignoreUnknownKeys = true }, clock = { now }
        )
    }

    @After fun tearDown() = db.close()

    @Test fun lastSuccessIsNullBeforeAnySuccess() = runBlocking {
        assertNull(repo.lastSuccessMs("l1", WeatherSource.CWA))
    }

    @Test fun successStoresDataAndTheSuccessTime() = runBlocking {
        now = 5_000
        assertTrue(repo.refresh(loc, WeatherSource.CWA).isSuccess)
        assertEquals(5_000L, repo.lastSuccessMs("l1", WeatherSource.CWA))
        // learned township is written back to the location in the same transaction
        assertEquals("中正區", db.locationDao().get("l1")!!.cwaTownship)
    }

    @Test fun failedRefreshKeepsOldDataAndOldTime() = runBlocking {
        now = 5_000; cwa.marker = 21.0
        repo.refresh(loc, WeatherSource.CWA)
        now = 9_000; cwa.marker = 99.0; cwa.failure = WeatherError.NoNetwork
        val r = repo.refresh(loc, WeatherSource.CWA)
        assertTrue(r.isFailure)
        assertEquals(5_000L, repo.lastSuccessMs("l1", WeatherSource.CWA))          // not 9_000
        val kept = db.weatherCacheDao().get("l1", "cwa")!!
        assertTrue(kept.payloadJson.contains("21.0") && !kept.payloadJson.contains("99.0"))
    }

    @Test fun sourcesNeverOverwriteEachOther() = runBlocking {
        now = 1_000; repo.refresh(loc, WeatherSource.CWA)
        now = 2_000; repo.refresh(loc, WeatherSource.OPEN_METEO)
        assertEquals(1_000L, repo.lastSuccessMs("l1", WeatherSource.CWA))
        assertEquals(2_000L, repo.lastSuccessMs("l1", WeatherSource.OPEN_METEO))
    }

    @Test fun deletingALocationRemovesItsCache() = runBlocking {
        repo.refresh(loc, WeatherSource.CWA)
        assertNotNull(db.weatherCacheDao().get("l1", "cwa"))
        db.locationDao().delete("l1")
        assertNull(db.weatherCacheDao().get("l1", "cwa"))
    }
}
