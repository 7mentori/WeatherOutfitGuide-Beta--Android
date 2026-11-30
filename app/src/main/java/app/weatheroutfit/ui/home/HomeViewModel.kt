package app.weatheroutfit.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.weatheroutfit.core.AppConfig
import app.weatheroutfit.core.AppContainer
import app.weatheroutfit.core.CatalogState
import app.weatheroutfit.data.remote.toWeatherError
import app.weatheroutfit.domain.model.CachedWeather
import app.weatheroutfit.domain.model.ColdProfile
import app.weatheroutfit.domain.model.DailyForecast
import app.weatheroutfit.domain.model.LocationInfo
import app.weatheroutfit.domain.model.Presentation
import app.weatheroutfit.domain.model.ThemeMode
import app.weatheroutfit.domain.model.UserSettings
import app.weatheroutfit.domain.model.WeatherError
import app.weatheroutfit.domain.model.WeatherSource
import app.weatheroutfit.domain.outfit.OutfitAdvice
import app.weatheroutfit.domain.outfit.OutfitEngine
import app.weatheroutfit.domain.time.PeriodPlanner
import app.weatheroutfit.domain.weather.RefreshPolicy
import app.weatheroutfit.domain.weather.PeriodAggregator
import app.weatheroutfit.domain.weather.PeriodWeather
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RefreshMode { IDLE, AUTO, MANUAL, CHANGING_SOURCE }

data class UiError(val error: WeatherError, val source: WeatherSource)
data class PeriodUi(val weather: PeriodWeather, val advice: OutfitAdvice)

data class HomeUiState(
    val settings: UserSettings = UserSettings(),
    val locationsLoaded: Boolean = false,
    val locations: List<LocationInfo> = emptyList(),
    val current: LocationInfo? = null,
    val cached: CachedWeather? = null,
    val periods: List<PeriodUi> = emptyList(),
    val daily: List<DailyForecast> = emptyList(),
    val zone: ZoneId = ZoneId.systemDefault(),
    val loadingFromDb: Boolean = true,
    val refreshMode: RefreshMode = RefreshMode.IDLE,
    val pendingSource: WeatherSource? = null,
    val error: UiError? = null,
    val catalog: CatalogState = CatalogState.Loading,
    val nowMs: Long = 0L,
    val isStale: Boolean = false
) {
    /** Source of the data that is ACTUALLY on screen (never the one the user just tapped). */
    val displayedSource: WeatherSource get() = cached?.snapshot?.source ?: settings.activeSource
    /** Top spinner: database read OR any network refresh. One flag => no flicker between the two phases. */
    val isBusy: Boolean get() = loadingFromDb || refreshMode != RefreshMode.IDLE
    /** true only while the pull-to-refresh gesture's own refresh is running. */
    val isManualRefreshing: Boolean get() = refreshMode == RefreshMode.MANUAL
}

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val container: AppContainer,
    private val clock: () -> Long = System::currentTimeMillis
) : ViewModel() {

    private val repo = container.weatherRepository
    private val settingsStore = container.settingsStore

    private data class Transient(
        val loadingDb: Boolean = true,
        val refreshCount: Int = 0,
        val mode: RefreshMode = RefreshMode.IDLE,
        val pendingSource: WeatherSource? = null,
        val error: UiError? = null
    )
    private data class Target(val locationId: String, val source: WeatherSource)

    private val transient = MutableStateFlow(Transient())
    private val cachedState = MutableStateFlow<CachedWeather?>(null)
    private var latestLocations: List<LocationInfo> = emptyList()
    private var latestSettings: UserSettings = UserSettings()

    private val settingsFlow = settingsStore.settings.distinctUntilChanged()
    private val locationsFlow = container.locationRepository.observeAll()

    private fun resolveCurrent(s: UserSettings, l: List<LocationInfo>): LocationInfo? =
        l.firstOrNull { it.id == s.currentLocationId } ?: l.firstOrNull()

    private val targetFlow: Flow<Target?> = combine(settingsFlow, locationsFlow) { s, l ->
        latestSettings = s
        latestLocations = l
        resolveCurrent(s, l)?.let { Target(it.id, s.activeSource) }
    }.distinctUntilChanged()

    private val tick: Flow<Long> = flow {
        while (true) {
            val n = clock()
            emit(n)
            delay(60_000L - n % 60_000L) // re-plan periods every minute (midnight / 18:00 switches)
        }
    }

    init {
        viewModelScope.launch {
            targetFlow.flatMapLatest { t ->
                if (t == null) {
                    cachedState.value = null
                    transient.update { it.copy(loadingDb = false) }
                    emptyFlow<Pair<Target, CachedWeather?>>()
                } else {
                    transient.update { it.copy(loadingDb = true) }
                    repo.observe(t.locationId, t.source).map { t to it }
                }
            }.collect { (t, cached) ->
                cachedState.value = cached
                val loc = latestLocations.firstOrNull { it.id == t.locationId }
                val need = loc != null && isStaleForAutoRefresh(cached?.lastSuccessMs)
                // ONE atomic update: leave "reading DB" and enter "refreshing" together => no spinner gap.
                transient.update {
                    it.copy(
                        loadingDb = false,
                        refreshCount = it.refreshCount + if (need) 1 else 0,
                        mode = if (need) RefreshMode.AUTO else it.mode,
                        error = if (need) null else it.error
                    )
                }
                if (need && loc != null) launchRefresh(loc, t.source, RefreshMode.AUTO, alreadyCounted = true)
            }
        }
    }

    private fun isStaleForAutoRefresh(lastSuccessMs: Long?): Boolean =
        RefreshPolicy.shouldAutoRefresh(lastSuccessMs, clock())

    private val stage1: Flow<HomeUiState> = combine(
        settingsFlow, locationsFlow, cachedState, transient, container.catalog
    ) { settings, locs, cached, tr, catalog ->
        val current = resolveCurrent(settings, locs)
        HomeUiState(
            settings = settings,
            locationsLoaded = true,
            locations = locs,
            current = current,
            cached = cached?.takeIf { it.snapshot.locationId == current?.id },
            loadingFromDb = tr.loadingDb,
            refreshMode = tr.mode,
            pendingSource = tr.pendingSource,
            error = tr.error,
            catalog = catalog
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(stage1, tick) { s, now -> derive(s, now) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    /** Pure recomputation: profile / presentation changes and clock ticks never need the network. */
    private fun derive(s: HomeUiState, now: Long): HomeUiState {
        val snap = s.cached?.snapshot
        val zone = snap?.let { runCatching { ZoneId.of(it.zoneId) }.getOrNull() } ?: s.current?.zone ?: ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toString()
        val catalog = (s.catalog as? CatalogState.Ready)?.catalog
        val periods = if (snap != null && catalog != null) {
            val engine = OutfitEngine(catalog)
            PeriodPlanner.plan(now, zone).map { w ->
                val pw = PeriodAggregator.aggregate(w, snap.slots, snap.capabilities, snap.alerts)
                PeriodUi(pw, engine.advise(pw, s.settings.profile, s.settings.presentation))
            }
        } else emptyList()
        return s.copy(
            periods = periods,
            daily = snap?.daily?.filter { it.dateIso >= today }?.take(7).orEmpty(),
            zone = zone,
            nowMs = now,
            isStale = s.cached?.let { now - it.lastSuccessMs >= AppConfig.STALE_DATA_THRESHOLD_MS } ?: false
        )
    }

    // ---------------- user actions ----------------

    /** App returned to foreground / started: refresh only if last SUCCESS is >= 30 min old (or missing). */
    fun onForeground() {
        viewModelScope.launch {
            val loc = resolveCurrent(latestSettings, latestLocations) ?: return@launch
            val source = latestSettings.activeSource
            if (repo.isRefreshing(loc.id, source)) return@launch
            if (isStaleForAutoRefresh(repo.lastSuccessMs(loc.id, source))) {
                launchRefresh(loc, source, RefreshMode.AUTO, alreadyCounted = false)
            }
        }
    }

    /** Pull-to-refresh: ignores the 30-minute rule. */
    fun onPullRefresh() {
        val loc = resolveCurrent(latestSettings, latestLocations) ?: return
        launchRefresh(loc, latestSettings.activeSource, RefreshMode.MANUAL, alreadyCounted = false)
    }

    fun onRetry() = onPullRefresh()

    /** Source switch: the ACTIVE source is only changed after the new source fetched and stored successfully. */
    fun onSelectSource(source: WeatherSource) {
        val loc = resolveCurrent(latestSettings, latestLocations) ?: return
        val displayed = cachedState.value?.snapshot?.source ?: latestSettings.activeSource
        if (source == displayed && source == latestSettings.activeSource) return
        launchRefresh(loc, source, RefreshMode.CHANGING_SOURCE, alreadyCounted = false)
    }

    fun onSelectLocation(id: String) { viewModelScope.launch { container.locationRepository.select(id) } }
    fun onProfile(v: ColdProfile) { viewModelScope.launch { settingsStore.setProfile(v) } }
    fun onPresentation(v: Presentation) { viewModelScope.launch { settingsStore.setPresentation(v) } }
    fun onTheme(v: ThemeMode) { viewModelScope.launch { settingsStore.setTheme(v) } }
    fun dismissError() { transient.update { it.copy(error = null) } }

    private fun launchRefresh(loc: LocationInfo, source: WeatherSource, mode: RefreshMode, alreadyCounted: Boolean) {
        viewModelScope.launch {
            if (!alreadyCounted) {
                transient.update {
                    it.copy(
                        refreshCount = it.refreshCount + 1, mode = mode, error = null,
                        pendingSource = if (mode == RefreshMode.CHANGING_SOURCE) source else it.pendingSource
                    )
                }
            }
            val result = repo.refresh(loc, source)
            if (result.isSuccess && mode == RefreshMode.CHANGING_SOURCE) settingsStore.setActiveSource(source)
            transient.update {
                val n = (it.refreshCount - 1).coerceAtLeast(0)
                it.copy(
                    refreshCount = n,
                    mode = if (n == 0) RefreshMode.IDLE else it.mode,
                    pendingSource = if (n == 0) null else it.pendingSource,
                    error = result.exceptionOrNull()?.let { e -> UiError(e.toWeatherError(), source) }
                        ?: if (result.isSuccess) null else it.error
                )
            }
        }
    }
}

class VmFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(HomeViewModel::class.java) -> HomeViewModel(container) as T
        modelClass.isAssignableFrom(app.weatheroutfit.ui.location.LocationViewModel::class.java) ->
            app.weatheroutfit.ui.location.LocationViewModel(container) as T
        else -> throw IllegalArgumentException("Unknown ViewModel ${modelClass.name}")
    }
}
