package app.weatheroutfit.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.weatheroutfit.domain.model.ColdProfile
import app.weatheroutfit.domain.model.Presentation
import app.weatheroutfit.domain.model.ThemeMode
import app.weatheroutfit.domain.model.UserSettings
import app.weatheroutfit.domain.model.WeatherSource
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * Simple user settings (profile, male/female, theme, ACTIVE source, current location).
 * "Last successful update time" is NOT stored here: it lives per (location, source) in WeatherCache.
 */
class SettingsStore(private val context: Context) {
    private val kProfile = stringPreferencesKey("profile")
    private val kPresentation = stringPreferencesKey("presentation")
    private val kTheme = stringPreferencesKey("theme")
    private val kSource = stringPreferencesKey("active_source")
    private val kLocation = stringPreferencesKey("current_location")
    private val kSeed = intPreferencesKey("seed_version")

    val settings: Flow<UserSettings> = context.settingsDataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { p ->
            UserSettings(
                profile = p[kProfile].toEnum(ColdProfile.NORMAL),
                presentation = p[kPresentation].toEnum(Presentation.MALE),
                theme = p[kTheme].toEnum(ThemeMode.SYSTEM),
                activeSource = WeatherSource.fromId(p[kSource]) ?: WeatherSource.CWA,
                currentLocationId = p[kLocation]
            )
        }

    suspend fun setProfile(v: ColdProfile) = edit { it[kProfile] = v.name }
    suspend fun setPresentation(v: Presentation) = edit { it[kPresentation] = v.name }
    suspend fun setTheme(v: ThemeMode) = edit { it[kTheme] = v.name }
    suspend fun setActiveSource(v: WeatherSource) = edit { it[kSource] = v.id }
    suspend fun setCurrentLocation(id: String?) = edit { if (id == null) it.remove(kLocation) else it[kLocation] = id }
    suspend fun seedVersion(): Int = context.settingsDataStore.data.first()[kSeed] ?: 0
    suspend fun setSeedVersion(v: Int) = edit { it[kSeed] = v }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.settingsDataStore.edit { block(it) }
    }

    private inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
        this?.let { s -> enumValues<E>().firstOrNull { it.name == s } } ?: default
}
