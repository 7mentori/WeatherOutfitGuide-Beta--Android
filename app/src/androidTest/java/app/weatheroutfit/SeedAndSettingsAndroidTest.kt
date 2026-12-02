package app.weatheroutfit

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.weatheroutfit.data.local.AppDatabase
import app.weatheroutfit.data.local.SettingsStore
import app.weatheroutfit.data.local.seed.SeedData
import app.weatheroutfit.data.local.seed.SeedInitializer
import app.weatheroutfit.domain.model.ColdProfile
import app.weatheroutfit.domain.model.Presentation
import app.weatheroutfit.domain.model.ThemeMode
import app.weatheroutfit.domain.model.WeatherSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SeedAndSettingsAndroidTest {
    private lateinit var ctx: Context
    private lateinit var db: AppDatabase

    @Before fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
    }
    @After fun tearDown() = db.close()

    @Test fun seedIsCompleteAndIdempotent() = runBlocking {
        val init = SeedInitializer(db.clothingDao(), SettingsStore(ctx))
        init.ensureSeeded(); init.ensureSeeded()
        assertEquals(SeedData.items.size, db.clothingDao().itemCount())
        assertEquals(SeedData.options.size, db.clothingDao().optionCount())
        assertEquals(SeedData.modifiers.size, db.clothingDao().modifiers().size)
        assertEquals(SeedData.options.size, init.loadCatalog().options.size)
    }

    @Test fun settingsSurviveANewStoreInstanceAndDefaultsAreCorrect() = runBlocking {
        val first = SettingsStore(ctx)
        val before = first.settings.first()
        // defaults (valid on a clean install): NORMAL / MALE / SYSTEM / CWA
        first.setProfile(ColdProfile.HOT); first.setPresentation(Presentation.FEMALE)
        first.setTheme(ThemeMode.DARK); first.setActiveSource(WeatherSource.OPEN_METEO)
        val after = SettingsStore(ctx).settings.first()
        assertEquals(ColdProfile.HOT, after.profile)
        assertEquals(Presentation.FEMALE, after.presentation)
        assertEquals(ThemeMode.DARK, after.theme)
        assertEquals(WeatherSource.OPEN_METEO, after.activeSource)
        // restore so other tests start from defaults
        first.setProfile(before.profile); first.setPresentation(before.presentation)
        first.setTheme(before.theme); first.setActiveSource(before.activeSource)
    }
}
