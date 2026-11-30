package app.weatheroutfit.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.weatheroutfit.R
import app.weatheroutfit.domain.model.DailyForecast
import app.weatheroutfit.domain.model.WeatherCondition
import app.weatheroutfit.ui.Fmt
import app.weatheroutfit.ui.labelRes
import app.weatheroutfit.ui.theme.LocalWeatherColors
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private val RAINY = setOf(
    WeatherCondition.SHOWERS, WeatherCondition.RAIN, WeatherCondition.HEAVY_RAIN, WeatherCondition.THUNDERSTORM
)

/**
 * 7-day chart: max temp (orange, solid), min temp (blue, solid), rain probability (green, dashed).
 * Left axis = degrees C, right axis = 0-100 %. Missing values (null) break the line - they are never
 * drawn as 0 and never interpolated across.
 */
@Composable
fun ForecastChart(days: List<DailyForecast>, modifier: Modifier = Modifier) {
    if (days.isEmpty()) return
    val wc = LocalWeatherColors.current
    val textMeasurer = rememberTextMeasurer()
    val axisColor = MaterialTheme.colorScheme.onSurfaceVariant
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = axisColor, fontSize = 10.sp)
    val locale = LocalConfiguration.current.locales[0]
    val n = days.size

    val temps = days.flatMap { listOfNotNull(it.highC, it.lowC) }
    var tMin = floor((temps.minOrNull() ?: 0.0) / 5.0) * 5.0
    var tMax = ceil((temps.maxOrNull() ?: 10.0) / 5.0) * 5.0
    if (tMax - tMin < 10.0) { tMax += 5.0; tMin -= 5.0 }
    val hasMissingPop = days.any { it.popPercent == null }
    val hasMissingTemp = days.any { it.highC == null || it.lowC == null }

    val sidePad = 40.dp
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(170.dp)) {
            val left = sidePad.toPx(); val right = sidePad.toPx()
            val top = 10.dp.toPx(); val bottom = 10.dp.toPx()
            val w = size.width - left - right
            val h = size.height - top - bottom
            fun x(i: Int) = left + w * (i + 0.5f) / n
            fun yT(v: Double) = top + h * (1f - ((v - tMin) / (tMax - tMin)).toFloat())
            fun yP(v: Double) = top + h * (1f - (v / 100.0).toFloat())

            for (k in 0..4) {
                val y = top + h * k / 4f
                drawLine(wc.gridLine, Offset(left, y), Offset(left + w, y), 1.dp.toPx())
                val tv = tMax - (tMax - tMin) * k / 4.0
                drawText(textMeasurer, "${tv.roundToInt()}°", Offset(4.dp.toPx(), y - 7.dp.toPx()), labelStyle)
                drawText(textMeasurer, "${100 - 25 * k}%", Offset(left + w + 6.dp.toPx(), y - 7.dp.toPx()), labelStyle)
            }

            series(days.map { it.popPercent?.toDouble() }, ::x, ::yP, wc.rain, 2.5.dp.toPx(), dashed = true)
            series(days.map { it.highC }, ::x, ::yT, wc.high, 3.dp.toPx(), dashed = false)
            series(days.map { it.lowC }, ::x, ::yT, wc.low, 3.dp.toPx(), dashed = false)
        }

        // Day labels + weather icon under each x position (same horizontal padding as the plot area)
        Row(Modifier.fillMaxWidth().padding(horizontal = sidePad)) {
            days.forEach { d ->
                val desc = stringResource(d.condition.labelRes())
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(Fmt.weekday(d.dateIso, locale), style = MaterialTheme.typography.labelSmall, color = axisColor)
                    Text(Fmt.dayOfMonth(d.dateIso), style = MaterialTheme.typography.labelSmall, color = axisColor)
                    WeatherIcon(d.condition, desc, size = 28.dp)
                    if (d.condition in RAINY) UmbrellaIcon(stringResource(R.string.cd_umbrella), size = 14.dp, tint = wc.rain)
                    else Spacer(Modifier.size(14.dp))
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
        ) {
            LegendItem(wc.high, false, stringResource(R.string.chart_high))
            LegendItem(wc.low, false, stringResource(R.string.chart_low))
            LegendItem(wc.rain, true, stringResource(R.string.chart_rain))
        }
        if (hasMissingPop || hasMissingTemp) {
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.chart_missing_note), style = MaterialTheme.typography.labelSmall,
                color = axisColor, modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
}

private fun DrawScope.series(
    values: List<Double?>, x: (Int) -> Float, y: (Double) -> Float, color: Color, strokeWidth: Float, dashed: Boolean
) {
    val style = Stroke(
        width = strokeWidth, cap = StrokeCap.Round,
        pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(strokeWidth * 4f, strokeWidth * 3f), 0f) else null
    )
    var path = Path()
    var open = false
    values.forEachIndexed { i, v ->
        if (v == null) {
            if (open) { drawPath(path, color, style = style); path = Path(); open = false }
        } else {
            val px = x(i); val py = y(v)
            if (!open) { path.moveTo(px, py); open = true } else path.lineTo(px, py)
        }
    }
    if (open) drawPath(path, color, style = style)
    values.forEachIndexed { i, v -> if (v != null) drawCircle(color, strokeWidth * 1.3f, Offset(x(i), y(v))) }
}

@Composable
private fun LegendItem(color: Color, dashed: Boolean, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics { contentDescription = label }) {
        Canvas(Modifier.width(24.dp).height(4.dp)) {
            drawLine(
                color, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 3.dp.toPx(), StrokeCap.Round,
                pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) else null
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
