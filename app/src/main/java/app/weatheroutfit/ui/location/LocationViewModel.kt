package app.weatheroutfit.ui.location

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.weatheroutfit.core.AppConfig
import app.weatheroutfit.core.AppContainer
import app.weatheroutfit.data.location.GpsResult
import app.weatheroutfit.data.repository.AddResult
import app.weatheroutfit.domain.model.LocationInfo
import app.weatheroutfit.domain.model.WeatherError
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SearchState {
    data object Idle : SearchState
    data object Loading : SearchState
    data object Empty : SearchState
    data class Results(val items: List<LocationInfo>) : SearchState
    data class Error(val error: WeatherError) : SearchState
}

enum class GpsStatus { IDLE, LOCATING, PERMISSION_DENIED, SERVICES_OFF, UNAVAILABLE }

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class LocationViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.locationRepository
    private val query = MutableStateFlow("")
    private val languageTag = MutableStateFlow("en")

    val saved: StateFlow<List<LocationInfo>> = repo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val search: StateFlow<SearchState> = query
        .debounce(AppConfig.SEARCH_DEBOUNCE_MS)
        .map { it.trim() }
        .distinctUntilChanged()
        .flatMapLatest { q ->
            if (q.length < AppConfig.SEARCH_MIN_QUERY_LENGTH) flowOf<SearchState>(SearchState.Idle)
            else flow<SearchState> {
                emit(SearchState.Loading)
                emit(
                    try {
                        val r = repo.search(q, languageTag.value)
                        if (r.isEmpty()) SearchState.Empty else SearchState.Results(r)
                    } catch (e: WeatherError) {
                        SearchState.Error(e)
                    }
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchState.Idle)

    private val _gps = MutableStateFlow(GpsStatus.IDLE)
    val gps: StateFlow<GpsStatus> = _gps

    private val _message = MutableStateFlow<AddResult?>(null)
    val message: StateFlow<AddResult?> = _message

    fun setLanguage(tag: String) { languageTag.value = tag }
    fun onQuery(q: String) { query.value = q }
    fun clearMessage() { _message.value = null }

    fun add(candidate: LocationInfo, onDone: () -> Unit) {
        viewModelScope.launch {
            val r = repo.add(candidate)
            if (r == AddResult.ADDED || r == AddResult.ALREADY_SAVED) {
                if (r == AddResult.ALREADY_SAVED) repo.select(candidate.id)
                onDone()
            } else _message.value = r
        }
    }

    fun select(id: String, onDone: () -> Unit) { viewModelScope.launch { repo.select(id); onDone() } }

    fun remove(id: String, currentId: String?) {
        viewModelScope.launch {
            val fallback = saved.value.firstOrNull { it.id != id }?.id
            repo.remove(id, currentId, fallback)
        }
    }

    /** Called after the permission dialog was granted (or already granted). One fix, no tracking. */
    fun locate(locale: Locale, onDone: () -> Unit) {
        viewModelScope.launch {
            _gps.value = GpsStatus.LOCATING
            when (val r = container.gpsLocator.currentFix()) {
                is GpsResult.Fix -> {
                    val (name, cc) = container.gpsLocator.reverse(r.lat, r.lon, locale)
                    repo.saveGpsLocation(name.orEmpty(), cc, r.lat, r.lon, ZoneId.systemDefault().id)
                    _gps.value = GpsStatus.IDLE
                    onDone()
                }
                GpsResult.PermissionDenied -> _gps.value = GpsStatus.PERMISSION_DENIED
                GpsResult.ServicesOff -> _gps.value = GpsStatus.SERVICES_OFF
                GpsResult.Unavailable -> _gps.value = GpsStatus.UNAVAILABLE
            }
        }
    }

    fun onPermissionDenied() { _gps.value = GpsStatus.PERMISSION_DENIED }
}
