package app.weatheroutfit.core

import android.content.Context
import app.weatheroutfit.BuildConfig
import app.weatheroutfit.data.local.AppDatabase
import app.weatheroutfit.data.local.SettingsStore
import app.weatheroutfit.data.local.seed.SeedInitializer
import app.weatheroutfit.data.location.GpsLocator
import app.weatheroutfit.data.remote.cwa.CwaProvider
import app.weatheroutfit.data.remote.openmeteo.OpenMeteoProvider
import app.weatheroutfit.data.repository.LocationRepository
import app.weatheroutfit.data.repository.RefreshCoordinator
import app.weatheroutfit.data.repository.WeatherRepository
import app.weatheroutfit.domain.model.WeatherSource
import app.weatheroutfit.domain.outfit.OutfitCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface CatalogState {
    data object Loading : CatalogState
    data class Ready(val catalog: OutfitCatalog) : CatalogState
    data class Failed(val message: String?) : CatalogState
}

/** Manual dependency container (no DI framework: the graph is small). */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: AppDatabase = AppDatabase.build(appContext)
    val settingsStore = SettingsStore(appContext)
    val gpsLocator = GpsLocator(appContext)

    private val providers = mapOf(
        WeatherSource.CWA to CwaProvider(NetworkModule.cwaApi, BuildConfig.CWA_API_KEY),
        WeatherSource.OPEN_METEO to OpenMeteoProvider(NetworkModule.openMeteoApi)
    )
    val weatherRepository = WeatherRepository(database, providers, RefreshCoordinator(appScope), NetworkModule.json)
    val locationRepository = LocationRepository(database.locationDao(), settingsStore, NetworkModule.geocodingApi)

    private val seedInitializer = SeedInitializer(database.clothingDao(), settingsStore)
    private val _catalog = MutableStateFlow<CatalogState>(CatalogState.Loading)
    val catalog: StateFlow<CatalogState> = _catalog

    init {
        appScope.launch {
            _catalog.value = try {
                seedInitializer.ensureSeeded()
                CatalogState.Ready(seedInitializer.loadCatalog())
            } catch (t: Throwable) {
                CatalogState.Failed(t.message)
            }
        }
    }
}
