@file:OptIn(ExperimentalMaterial3Api::class)

package app.weatheroutfit.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.weatheroutfit.R
import app.weatheroutfit.core.AppConfig
import app.weatheroutfit.core.CatalogState
import app.weatheroutfit.domain.model.ColdProfile
import app.weatheroutfit.domain.model.DayPart
import app.weatheroutfit.domain.model.LocationInfo
import app.weatheroutfit.domain.model.RainIntensity
import app.weatheroutfit.domain.model.WeatherError
import app.weatheroutfit.domain.model.WeatherSource
import app.weatheroutfit.domain.outfit.AdviceKey
import app.weatheroutfit.domain.outfit.AdviceKind
import app.weatheroutfit.domain.outfit.OutfitCatalog
import app.weatheroutfit.domain.weather.Coverage
import app.weatheroutfit.domain.weather.UvLevel
import app.weatheroutfit.ui.Fmt
import app.weatheroutfit.ui.clothingName
import app.weatheroutfit.ui.components.ForecastChart
import app.weatheroutfit.ui.components.Glyph
import app.weatheroutfit.ui.components.GlyphIcon
import app.weatheroutfit.ui.components.OutfitIllustration
import app.weatheroutfit.ui.components.PreferenceSelectors
import app.weatheroutfit.ui.components.SourceHeader
import app.weatheroutfit.ui.components.WeatherIcon
import app.weatheroutfit.ui.components.WeatherSourceDialog
import app.weatheroutfit.ui.labelRes
import app.weatheroutfit.ui.messageRes
import app.weatheroutfit.ui.nameRes
import app.weatheroutfit.ui.periodLabelRes
import app.weatheroutfit.ui.textRes
import app.weatheroutfit.ui.theme.LocalWeatherColors
import java.time.Instant
import java.util.Locale

@Composable
fun HomeScreen(vm: HomeViewModel, onOpenLocations: () -> Unit, onOpenSettings: () -> Unit) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { vm.onForeground() }
    var showSource by remember { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    val context = LocalContext.current
    val catalog: OutfitCatalog? = (state.catalog as? CatalogState.Ready)?.catalog
    val itemName: (String) -> String = remember(catalog, locale) {
        { id ->
            val item = catalog?.items?.get(id)
            if (item != null) clothingName(context, item.nameKey, id) else id
        }
    }
    val snapshot = state.cached?.snapshot

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        SourceHeader(
            source = state.displayedSource,
            updatedMs = state.cached?.lastSuccessMs,
            zone = state.zone,
            busy = state.isBusy,
            stale = state.isStale,
            onSourceClick = { showSource = true },
            onMenuClick = onOpenSettings
        )
        val pull = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = state.isManualRefreshing,
            onRefresh = vm::onPullRefresh,
            state = pull,
            modifier = Modifier.weight(1f)
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.locationsLoaded && state.current == null) {
                    item { NoLocationCard(onOpenLocations) }
                    return@LazyColumn
                }
                val loc = state.current
                if (loc != null) {
                    if (state.error != null) item {
                        ErrorBanner(state.error!!, hasOldData = snapshot != null, onRetry = vm::onRetry,
                            onDismiss = vm::dismissError, onChangeSource = { showSource = true })
                    }
                    if (snapshot != null) {
                        item { CurrentWeatherCard(state, loc, locale, onOpenLocations) }
                    } else if (state.isBusy) {
                        item { SkeletonCard(120.dp) }
                    } else {
                        item { LocationTitleOnly(loc, onOpenLocations) }
                    }
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.padding(16.dp)) {
                                PreferenceSelectors(
                                    state.settings.profile, state.settings.presentation, vm::onProfile, vm::onPresentation
                                )
                            }
                        }
                    }
                    if (snapshot != null) {
                        if (state.catalog is CatalogState.Failed) item { SimpleNote(stringResource(R.string.err_seed_failed)) }
                        items(state.periods, key = { "${it.weather.window.dayOffset}_${it.weather.window.part}" }) { p ->
                            PeriodCard(p, state, itemName, locale)
                        }
                        item { ChartCard(state) }
                        item { Footer(state.displayedSource) }
                    } else if (state.isBusy) {
                        items(4) { SkeletonCard(220.dp) }
                    }
                }
            }
            PullHint(pull.distanceFraction, state.isManualRefreshing)
        }
    }

    if (showSource) {
        WeatherSourceDialog(
            selected = state.displayedSource,
            onSelect = { showSource = false; vm.onSelectSource(it) },  // dialog closes immediately, fetch starts at once
            onDismiss = { showSource = false }
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.PullHint(fraction: Float, refreshing: Boolean) {
    if (fraction > 0.02f && !refreshing) {
        Surface(
            Modifier.align(Alignment.TopCenter).padding(top = 64.dp),
            shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Text(
                stringResource(if (fraction >= 1f) R.string.pull_release else R.string.pull_hint),
                Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun locationDisplayName(loc: LocationInfo): String =
    loc.name.ifBlank { stringResource(R.string.my_location) }

@Composable
private fun LocationTitleOnly(loc: LocationInfo, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.clickable(onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            GlyphIcon(Glyph.PIN, MaterialTheme.colorScheme.primary, null)
            Spacer(Modifier.width(8.dp))
            Text(locationDisplayName(loc), style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun CurrentWeatherCard(state: HomeUiState, loc: LocationInfo, locale: Locale, onOpenLocations: () -> Unit) {
    val cur = state.cached?.snapshot?.current
    val hour = Instant.ofEpochMilli(state.nowMs).atZone(state.zone).hour
    val night = hour < AppConfig.DAY_START_HOUR || hour >= AppConfig.NIGHT_START_HOUR
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(16.dp)) {
            Row(
                Modifier.clickable(onClickLabel = stringResource(R.string.cd_change_location), onClick = onOpenLocations),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlyphIcon(Glyph.PIN, MaterialTheme.colorScheme.onPrimaryContainer, null)
                Spacer(Modifier.width(6.dp))
                Text(
                    locationDisplayName(loc),
                    style = MaterialTheme.typography.titleLarge.copy(textDecoration = TextDecoration.Underline),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            val sub = listOfNotNull(loc.admin, loc.country).joinToString(", ")
            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                WeatherIcon(cur?.condition ?: app.weatheroutfit.domain.model.WeatherCondition.UNKNOWN,
                    stringResource((cur?.condition ?: app.weatheroutfit.domain.model.WeatherCondition.UNKNOWN).labelRes()),
                    size = 64.dp, night = night)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(Fmt.degrees(cur?.tempC), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(
                        stringResource(R.string.feels_like, Fmt.degrees(cur?.apparentC)),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        stringResource((cur?.condition ?: app.weatheroutfit.domain.model.WeatherCondition.UNKNOWN).labelRes()),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            val extra = buildList {
                cur?.humidityPercent?.let { add(stringResource(R.string.humidity_value, it)) }
                cur?.windMs?.let { add(stringResource(R.string.wind_value, String.format(locale, "%.1f", it))) }
            }.joinToString(" · ")
            if (extra.isNotBlank()) Text(extra, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
            if (cur?.isForecastDerived == true) Text(
                stringResource(R.string.current_forecast_note), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun PeriodCard(p: PeriodUi, state: HomeUiState, itemName: (String) -> String, locale: Locale) {
    val w = p.weather
    val a = p.advice
    val wc = LocalWeatherColors.current
    val zone = state.zone
    val label = stringResource(periodLabelRes(w.window.part, w.window.dayOffset))
    val dateText = Fmt.monthDay(w.window.startMs, zone, locale)
    val timeText = "${Fmt.time(w.window.startMs, zone, locale)}–${Fmt.time(w.window.endMs, zone, locale)}"
    val catalog = (state.catalog as? CatalogState.Ready)?.catalog
    val sep = stringResource(R.string.list_separator)
    fun names(ids: List<String>): String =
        ids.sortedBy { catalog?.items?.get(it)?.category?.ordinal ?: 99 }.joinToString(sep, transform = itemName)

    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("$dateText · $timeText", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                WeatherIcon(w.condition, stringResource(w.condition.labelRes()), size = 44.dp, night = w.window.part == DayPart.NIGHT)
            }

            if (a.kind == AdviceKind.INSUFFICIENT_DATA) {
                Text(stringResource(R.string.period_no_data), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
            if (w.coverage == Coverage.PARTIAL) {
                Text(stringResource(R.string.period_partial_data), style = MaterialTheme.typography.labelSmall, color = wc.warning)
            }

            val wearText = names(a.wearIds)
            val outfitDesc = stringResource(R.string.cd_outfit_illustration, wearText)

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.width(112.dp).height(160.dp).clip(RoundedCornerShape(16.dp)).background(wc.illustrationBackground)
                ) {
                    OutfitIllustration(
                        itemIds = a.illustrationIds, presentation = state.settings.presentation,
                        extremeCold = a.kind == AdviceKind.EXTREME_COLD, contentDescription = outfitDesc,
                        modifier = Modifier.fillMaxSize().padding(6.dp)
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (a.kind == AdviceKind.EXTREME_COLD) {
                        Text(stringResource(R.string.fully_equipped), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = wc.low)
                    } else {
                        Text(stringResource(R.string.outfit_title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(wearText.replace(sep, " + "), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.temp_range, Fmt.range(w.tempMinC, w.tempMaxC)), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.feels_range, Fmt.range(w.apparentMinC, w.apparentMaxC)), style = MaterialTheme.typography.bodySmall)
                    val wind = buildList {
                        w.windMaxMs?.let { v ->
                            val num = String.format(locale, "%.1f", v)
                            val dir = w.windDirection
                            add(
                                if (dir != null) stringResource(R.string.wind_value_dir, num, stringResource(dir.labelRes()))
                                else stringResource(R.string.wind_value, num)
                            )
                        }
                        w.humidityPercent?.let { add(stringResource(R.string.humidity_value, it)) }
                    }.joinToString(" · ")
                    if (wind.isNotBlank()) Text(wind, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // ---- what to carry / alternatives / sun protection ----
            if (a.kind == AdviceKind.EXTREME_COLD) {
                Text(stringResource(R.string.fully_equipped_desc), style = MaterialTheme.typography.bodySmall)
            }
            if (a.bringIds.isNotEmpty()) Line(R.string.line_bring, names(a.bringIds))
            if (a.optionalIds.isNotEmpty()) Line(R.string.line_optional, names(a.optionalIds))
            if (a.altBottomIds.isNotEmpty()) Line(R.string.line_alt_bottom, names(a.altBottomIds))
            if (a.sunIds.isNotEmpty()) Line(R.string.line_sun, names(a.sunIds))

            // ---- rain ----
            val pop = w.popMaxPercent
            if (pop != null || (w.rainIntensity != null && w.rainIntensity != RainIntensity.NONE)) {
                val parts = buildList {
                    if (pop != null && a.popLevel != null) {
                        add(stringResource(R.string.rain_chance, pop) + " · " + stringResource(a.popLevel.labelRes()))
                    }
                    if (w.rainIntensity != null && w.rainIntensity != RainIntensity.NONE) {
                        val mm = w.precipPeakMmPerHour?.let { String.format(locale, "%.1f", it) } ?: "–"
                        val tot = w.precipTotalMm?.let { String.format(locale, "%.1f", it) } ?: "–"
                        add(stringResource(w.rainIntensity.labelRes()) + " · " + stringResource(R.string.rain_amounts, mm, tot))
                    }
                }
                Text(parts.joinToString("\n"), style = MaterialTheme.typography.bodySmall)
            }

            // ---- UV (only when it matters, never at night) ----
            val uv = w.uvIndex
            if (uv != null && a.uvLevel != null && a.uvLevel != UvLevel.LOW) {
                val uvText = String.format(locale, "%.0f", uv)
                val base = stringResource(if (w.uvIsWindowPeak) R.string.uv_value_peak else R.string.uv_value, uvText)
                Text(base + " · " + stringResource(a.uvLevel.labelRes()), style = MaterialTheme.typography.bodySmall)
            }

            // ---- reminders ----
            a.tips.forEach { tip -> TipRow(tip) }

            // ---- how the result was derived (doc section 15 items 9 and 10) ----
            if (a.personalMinC != null && a.personalMaxC != null) {
                val offsetLabel = stringResource(
                    when (state.settings.profile) {
                        ColdProfile.COLD -> R.string.offset_cold
                        ColdProfile.NORMAL -> R.string.offset_normal
                        ColdProfile.HOT -> R.string.offset_hot
                    }
                )
                Text(
                    stringResource(R.string.basis_line, Fmt.range(a.personalMinC, a.personalMaxC), offsetLabel, Fmt.degrees(a.deltaC)),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (a.gaps.isNotEmpty()) {
                // map is inline (composable calls allowed); joinToString's transform is NOT inline
                val gapNames = a.gaps.map { stringResource(it.labelRes()) }
                Text(
                    stringResource(R.string.gap_title, gapNames.joinToString(sep)),
                    style = MaterialTheme.typography.labelSmall, color = wc.warning
                )
            }
        }
    }
}

@Composable
private fun Line(@androidx.annotation.StringRes labelRes: Int, text: String) {
    Text(
        stringResource(R.string.line_format, stringResource(labelRes), text),
        style = MaterialTheme.typography.bodySmall
    )
}

private val WARNING_TIPS = setOf(
    AdviceKey.TIP_THUNDER, AdviceKey.TIP_RAIN_HEAVY, AdviceKey.TIP_RAIN_MUST, AdviceKey.TIP_WIND_RAIN,
    AdviceKey.TIP_WIND_GALE, AdviceKey.TIP_UV_VERY_HIGH, AdviceKey.TIP_UV_EXTREME, AdviceKey.TIP_SCORCHING,
    AdviceKey.ALERT_HEAVY_RAIN, AdviceKey.ALERT_THUNDER, AdviceKey.ALERT_STRONG_WIND,
    AdviceKey.ALERT_LOW_TEMP, AdviceKey.ALERT_HIGH_TEMP
)

@Composable
private fun TipRow(tip: AdviceKey) {
    val wc = LocalWeatherColors.current
    val warn = tip in WARNING_TIPS
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (warn) wc.warningContainer else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            stringResource(tip.textRes()), Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.bodySmall,
            color = if (warn) wc.onWarningContainer else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ChartCard(state: HomeUiState) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(vertical = 16.dp)) {
            Text(stringResource(R.string.chart_title), Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            if (state.daily.isEmpty()) {
                Text(stringResource(R.string.chart_no_data), Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall)
            } else ForecastChart(state.daily)
        }
    }
}

@Composable
private fun ErrorBanner(
    err: UiError, hasOldData: Boolean, onRetry: () -> Unit, onDismiss: () -> Unit, onChangeSource: () -> Unit
) {
    val e = err.error
    val detail = if (e is WeatherError.Http) stringResource(e.messageRes(), e.code) else stringResource(e.messageRes())
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(R.string.err_update_failed, stringResource(err.source.nameRes())),
                style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
            if (hasOldData) Text(
                stringResource(R.string.err_kept_old), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
                if (e is WeatherError.UnsupportedLocation || e is WeatherError.MissingApiKey) {
                    TextButton(onClick = onChangeSource) { Text(stringResource(R.string.action_change_source)) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_dismiss)) }
            }
        }
    }
}

@Composable
private fun NoLocationCard(onOpen: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.no_location_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.no_location_body), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onOpen) { Text(stringResource(R.string.action_choose_location)) }
        }
    }
}

@Composable
private fun SkeletonCard(height: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    )
}

@Composable
private fun SimpleNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

@Composable
private fun Footer(source: WeatherSource) {
    val uri = LocalUriHandler.current
    Column(Modifier.fillMaxWidth().navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (source == WeatherSource.OPEN_METEO) {
            Text(
                stringResource(R.string.attribution_open_meteo),
                style = MaterialTheme.typography.labelMedium.copy(textDecoration = TextDecoration.Underline),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable { uri.openUri(AppConfig.OPEN_METEO_HOME_URL) }
            )
        } else {
            Text(
                stringResource(R.string.attribution_cwa),
                style = MaterialTheme.typography.labelMedium.copy(textDecoration = TextDecoration.Underline),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable { uri.openUri(AppConfig.CWA_HOME_URL) }
            )
        }
        Text(stringResource(R.string.footer_disclaimer), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
