package app.weatheroutfit

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.weatheroutfit.core.AppContainer
import app.weatheroutfit.ui.home.HomeScreen
import app.weatheroutfit.ui.home.HomeViewModel
import app.weatheroutfit.ui.home.VmFactory
import app.weatheroutfit.ui.location.LocationScreen
import app.weatheroutfit.ui.location.LocationViewModel
import app.weatheroutfit.ui.settings.SettingsSheet
import app.weatheroutfit.ui.theme.WeatherOutfitTheme
import app.weatheroutfit.ui.theme.resolveDarkTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as WeatherOutfitApp).container
        setContent { AppRoot(container) }
    }
}

@Composable
private fun AppRoot(container: AppContainer) {
    val factory = remember { VmFactory(container) }
    val homeVm: HomeViewModel = viewModel(factory = factory)
    val state by homeVm.uiState.collectAsStateWithLifecycle()
    val dark = resolveDarkTheme(state.settings.theme)

    // Status/navigation bar icon colours follow the APP theme (not the phone's) when the user forces light/dark.
    val activity = LocalContext.current as ComponentActivity
    DisposableEffect(dark) {
        val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        onDispose { }
    }

    WeatherOutfitTheme(darkTheme = dark) {
        var showLocations by rememberSaveable { mutableStateOf(false) }
        var showSettings by rememberSaveable { mutableStateOf(false) }

        if (showLocations) {
            BackHandler { showLocations = false }
            val locationVm: LocationViewModel = viewModel(factory = factory)
            LocationScreen(
                vm = locationVm,
                currentId = state.current?.id,
                activeSource = state.settings.activeSource,
                onBack = { showLocations = false }
            )
        } else {
            HomeScreen(homeVm, onOpenLocations = { showLocations = true }, onOpenSettings = { showSettings = true })
        }
        if (showSettings) {
            SettingsSheet(theme = state.settings.theme, onTheme = homeVm::onTheme, onDismiss = { showSettings = false })
        }
    }
}
