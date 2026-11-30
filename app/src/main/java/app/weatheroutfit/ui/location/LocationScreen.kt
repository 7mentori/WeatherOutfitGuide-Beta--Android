package app.weatheroutfit.ui.location

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.weatheroutfit.R
import app.weatheroutfit.core.AppConfig
import app.weatheroutfit.core.LocaleUtil
import app.weatheroutfit.data.remote.cwa.CwaGeography
import app.weatheroutfit.data.repository.AddResult
import app.weatheroutfit.domain.model.LocationInfo
import app.weatheroutfit.domain.model.WeatherError
import app.weatheroutfit.domain.model.WeatherSource
import app.weatheroutfit.ui.components.Glyph
import app.weatheroutfit.ui.components.GlyphIcon
import app.weatheroutfit.ui.messageRes

private fun cwaCovers(l: LocationInfo) =
    l.countryCode.equals("TW", ignoreCase = true) || CwaGeography.isLikelyTaiwan(l.latitude, l.longitude)

@Composable
fun LocationScreen(vm: LocationViewModel, currentId: String?, activeSource: WeatherSource, onBack: () -> Unit) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val saved by vm.saved.collectAsStateWithLifecycle()
    val search by vm.search.collectAsStateWithLifecycle()
    val gps by vm.gps.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(locale) { vm.setLanguage(LocaleUtil.geocodingLanguage(locale)) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.locate(locale, onBack) else vm.onPermissionDenied()
    }
    fun onGpsClick() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (granted) vm.locate(locale, onBack) else permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                GlyphIcon(Glyph.BACK, MaterialTheme.colorScheme.onSurface, stringResource(R.string.cd_back))
            }
            Text(stringResource(R.string.location_title), style = MaterialTheme.typography.titleLarge)
        }

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                OutlinedTextField(
                    value = query, onValueChange = { query = it; vm.onQuery(it); vm.clearMessage() },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(stringResource(R.string.search_hint)) },
                    leadingIcon = { GlyphIcon(Glyph.SEARCH, MaterialTheme.colorScheme.onSurfaceVariant, null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton(onClick = { query = ""; vm.onQuery("") }) {
                            GlyphIcon(Glyph.CLOSE, MaterialTheme.colorScheme.onSurfaceVariant, stringResource(R.string.cd_clear))
                        }
                    }
                )
            }
            item {
                OutlinedButton(onClick = ::onGpsClick, Modifier.fillMaxWidth(), enabled = gps != GpsStatus.LOCATING) {
                    GlyphIcon(Glyph.CROSSHAIR, MaterialTheme.colorScheme.primary, null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (gps == GpsStatus.LOCATING) R.string.gps_locating else R.string.gps_use_current))
                }
                val gpsMsg = when (gps) {
                    GpsStatus.PERMISSION_DENIED -> R.string.gps_permission_denied
                    GpsStatus.SERVICES_OFF -> R.string.gps_services_off
                    GpsStatus.UNAVAILABLE -> R.string.gps_unavailable
                    else -> null
                }
                if (gpsMsg != null) Text(stringResource(gpsMsg), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            if (message == AddResult.LIMIT_REACHED) item {
                Text(stringResource(R.string.limit_reached, AppConfig.MAX_SAVED_LOCATIONS), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            // ---- search results ----
            when (val s = search) {
                SearchState.Idle -> Unit
                SearchState.Loading -> item { CircularProgressIndicator(Modifier.padding(8.dp)) }
                SearchState.Empty -> item { Text(stringResource(R.string.search_empty), style = MaterialTheme.typography.bodyMedium) }
                is SearchState.Error -> item {
                    val e = s.error
                    Text(
                        if (e is WeatherError.Http) stringResource(e.messageRes(), e.code) else stringResource(e.messageRes()),
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium
                    )
                }
                is SearchState.Results -> {
                    item { Text(stringResource(R.string.search_results), style = MaterialTheme.typography.titleSmall) }
                    items(s.items, key = { "r_" + it.id }) { cand ->
                        val already = saved.any { it.id == cand.id }
                        Row(
                            Modifier.fillMaxWidth().clickable(role = Role.Button) { vm.add(cand) { onBack() } }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(cand.name, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    listOfNotNull(cand.admin, cand.country).joinToString(", "),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                stringResource(if (already) R.string.already_saved else R.string.action_add),
                                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }

            // ---- saved locations ----
            item {
                Spacer(Modifier.padding(top = 8.dp))
                Text(
                    stringResource(R.string.saved_locations, saved.count { !it.isGps }, AppConfig.MAX_SAVED_LOCATIONS),
                    style = MaterialTheme.typography.titleSmall
                )
            }
            if (saved.isEmpty()) item { Text(stringResource(R.string.saved_empty), style = MaterialTheme.typography.bodySmall) }
            items(saved, key = { "s_" + it.id }) { loc ->
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.RadioButton) { vm.select(loc.id) { onBack() } },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = loc.id == currentId, onClick = null)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                        val title = loc.name.ifBlank { stringResource(R.string.my_location) }
                        Text(if (loc.isGps) stringResource(R.string.gps_row, title) else title, style = MaterialTheme.typography.bodyLarge)
                        val sub = listOfNotNull(loc.admin, loc.country).joinToString(", ")
                        if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (activeSource == WeatherSource.CWA && !cwaCovers(loc)) {
                            Text(stringResource(R.string.cwa_not_covered_hint), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                    if (!loc.isGps) IconButton(onClick = { vm.remove(loc.id, currentId) }) {
                        GlyphIcon(Glyph.TRASH, MaterialTheme.colorScheme.onSurfaceVariant, stringResource(R.string.cd_delete_location, loc.name))
                    }
                }
            }
            item {
                Text(
                    stringResource(R.string.attribution_geocoding), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp)
                )
            }
        }
    }
}
