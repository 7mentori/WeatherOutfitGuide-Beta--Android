package app.weatheroutfit.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import app.weatheroutfit.domain.model.ThemeMode

/** App-specific semantic colours. High=orange, Low=blue, Rain=green keep their MEANING in both themes. */
data class WeatherColors(
    val high: Color,
    val low: Color,
    val rain: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val illustrationBackground: Color,
    val gridLine: Color
)

private val LightWeatherColors = WeatherColors(
    high = Color(0xFFF57C00), low = Color(0xFF1E6FE0), rain = Color(0xFF1E9E57),
    warning = Color(0xFFB26A00), warningContainer = Color(0xFFFFF1D6), onWarningContainer = Color(0xFF5B3A00),
    illustrationBackground = Color(0xFFEAF1FF), gridLine = Color(0xFFD5DBE8)
)
private val DarkWeatherColors = WeatherColors(
    high = Color(0xFFFFA040), low = Color(0xFF64A8FF), rain = Color(0xFF4DD187),
    warning = Color(0xFFFFC266), warningContainer = Color(0xFF4A3510), onWarningContainer = Color(0xFFFFE2B0),
    illustrationBackground = Color(0xFF263149), gridLine = Color(0xFF3A4458)
)

val LocalWeatherColors = staticCompositionLocalOf { LightWeatherColors }

private val LightScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF2F6FED), onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FF), onPrimaryContainer = Color(0xFF0B2A6B),
    secondary = Color(0xFF5A6B8C), onSecondary = Color.White,
    background = Color(0xFFF4F6FB), onBackground = Color(0xFF1B1F2A),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF1B1F2A),
    surfaceVariant = Color(0xFFE8EDF6), onSurfaceVariant = Color(0xFF465065),
    outline = Color(0xFF9AA4B8), error = Color(0xFFB3261E), errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B)
)
private val DarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF8AB4FF), onPrimary = Color(0xFF0B2A6B),
    primaryContainer = Color(0xFF1E3B7A), onPrimaryContainer = Color(0xFFDCE6FF),
    secondary = Color(0xFFB4C2E0), onSecondary = Color(0xFF1B2A4A),
    background = Color(0xFF0F131B), onBackground = Color(0xFFE6E9F0),
    surface = Color(0xFF171C27), onSurface = Color(0xFFE6E9F0),
    surfaceVariant = Color(0xFF232A38), onSurfaceVariant = Color(0xFFA9B2C5),
    outline = Color(0xFF6B7690), error = Color(0xFFFFB4AB), errorContainer = Color(0xFF601410),
    onErrorContainer = Color(0xFFF9DEDC)
)

/** SYSTEM follows the phone live (isSystemInDarkTheme recomposes on change); LIGHT / DARK ignore it. */
@Composable
fun resolveDarkTheme(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/** Dynamic colour is intentionally NOT used: it would break the fixed chart colour semantics. */
@Composable
fun WeatherOutfitTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalWeatherColors provides if (darkTheme) DarkWeatherColors else LightWeatherColors) {
        MaterialTheme(colorScheme = if (darkTheme) DarkScheme else LightScheme, content = content)
    }
}
