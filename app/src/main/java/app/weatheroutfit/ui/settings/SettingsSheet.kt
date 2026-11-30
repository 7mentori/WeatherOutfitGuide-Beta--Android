@file:OptIn(ExperimentalMaterial3Api::class)

package app.weatheroutfit.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.weatheroutfit.BuildConfig
import app.weatheroutfit.R
import app.weatheroutfit.core.AppConfig
import app.weatheroutfit.domain.model.ThemeMode

@Composable
fun SettingsSheet(theme: ThemeMode, onTheme: (ThemeMode) -> Unit, onDismiss: () -> Unit) {
    val uri = LocalUriHandler.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.padding(top = 6.dp))
            Text(stringResource(R.string.theme_title), style = MaterialTheme.typography.titleSmall)
            listOf(
                ThemeMode.SYSTEM to R.string.theme_system,
                ThemeMode.LIGHT to R.string.theme_light,
                ThemeMode.DARK to R.string.theme_dark
            ).forEach { (mode, label) ->
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.RadioButton) { onTheme(mode) }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = mode == theme, onClick = null)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(label))
                }
            }
            Spacer(Modifier.padding(top = 8.dp))
            Text(stringResource(R.string.about_title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.about_data_sources), style = MaterialTheme.typography.bodySmall)
            Text(
                stringResource(R.string.attribution_open_meteo),
                style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.Underline),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable { uri.openUri(AppConfig.OPEN_METEO_HOME_URL) }
            )
            Text(
                stringResource(R.string.attribution_cwa),
                style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.Underline),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable { uri.openUri(AppConfig.CWA_HOME_URL) }
            )
            Text(stringResource(R.string.about_non_commercial), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.padding(bottom = 16.dp))
        }
    }
}
