@file:OptIn(ExperimentalMaterial3Api::class)

package app.weatheroutfit.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.weatheroutfit.R
import app.weatheroutfit.domain.model.ColdProfile
import app.weatheroutfit.domain.model.Presentation
import app.weatheroutfit.domain.model.WeatherSource
import app.weatheroutfit.ui.Fmt
import app.weatheroutfit.ui.descriptionRes
import app.weatheroutfit.ui.nameRes
import java.time.ZoneId

/**
 * Top line: "Weather source: <underlined, clickable name>"  +  last successful update time  +  small spinner.
 * [source] must be the source of the data that is on screen, never the one the user just tapped.
 */
@Composable
fun SourceHeader(
    source: WeatherSource,
    updatedMs: Long?,
    zone: ZoneId,
    busy: Boolean,
    stale: Boolean,
    onSourceClick: () -> Unit,
    onMenuClick: () -> Unit
) {
    val locale = LocalConfiguration.current.locales[0]
    val name = stringResource(source.nameRes())
    val clickLabel = stringResource(R.string.cd_change_source)
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.source_prefix), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    name,
                    style = MaterialTheme.typography.labelMedium.copy(textDecoration = TextDecoration.Underline),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clickable(onClickLabel = clickLabel, role = Role.Button, onClick = onSourceClick)
                        .padding(vertical = 8.dp)
                )
            }
            Text(
                text = if (updatedMs != null) stringResource(R.string.updated_at, Fmt.dateTime(updatedMs, zone, locale))
                else stringResource(R.string.not_updated_yet),
                style = MaterialTheme.typography.labelSmall,
                color = if (stale) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (stale) Text(
                stringResource(R.string.data_stale), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        if (busy) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
        }
        IconButton(onClick = onMenuClick) {
            GlyphIcon(Glyph.MENU, MaterialTheme.colorScheme.onSurface, stringResource(R.string.cd_settings))
        }
    }
}

@Composable
fun WeatherSourceDialog(
    selected: WeatherSource,
    onSelect: (WeatherSource) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.source_dialog_title)) },
        text = {
            Column {
                WeatherSource.entries.forEach { s ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable(role = Role.RadioButton) { onSelect(s) } // caller closes the dialog immediately
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = s == selected, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(stringResource(s.nameRes()), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(s.descriptionRes()), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}

@Composable
fun PreferenceSelectors(
    profile: ColdProfile,
    presentation: Presentation,
    onProfile: (ColdProfile) -> Unit,
    onPresentation: (Presentation) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.pref_title), style = MaterialTheme.typography.labelLarge)
        val profiles = listOf(
            ColdProfile.COLD to stringResource(R.string.profile_cold),
            ColdProfile.NORMAL to stringResource(R.string.profile_normal),
            ColdProfile.HOT to stringResource(R.string.profile_hot)
        )
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            profiles.forEachIndexed { i, (p, label) ->
                SegmentedButton(
                    selected = p == profile, onClick = { onProfile(p) },
                    shape = SegmentedButtonDefaults.itemShape(i, profiles.size), label = { Text(label, maxLines = 1) }
                )
            }
        }
        Text(stringResource(R.string.style_title), style = MaterialTheme.typography.labelLarge)
        val styles = listOf(
            Presentation.MALE to stringResource(R.string.style_male),
            Presentation.FEMALE to stringResource(R.string.style_female)
        )
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            styles.forEachIndexed { i, (p, label) ->
                SegmentedButton(
                    selected = p == presentation, onClick = { onPresentation(p) },
                    shape = SegmentedButtonDefaults.itemShape(i, styles.size), label = { Text(label, maxLines = 1) }
                )
            }
        }
    }
}
