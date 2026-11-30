package app.weatheroutfit.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.weatheroutfit.domain.model.WeatherCondition
import kotlin.math.cos
import kotlin.math.sin

private val SunColor = Color(0xFFFFB300)
private val MoonColor = Color(0xFFFFD66B)
private val CloudLight = Color(0xFFCFD8DC)
private val CloudMid = Color(0xFF9FB0BA)
private val CloudDark = Color(0xFF7D8E99)
private val RainColor = Color(0xFF42A5F5)
private val BoltColor = Color(0xFFFFC107)
private val SnowColor = Color(0xFFB3E5FC)

/**
 * One consistent vector style for every weather glyph (drawn in a 100x100 box).
 * [night] swaps the sun for a moon for clear / partly cloudy sky states.
 */
@Composable
fun WeatherIcon(
    condition: WeatherCondition,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    night: Boolean = false
) {
    val sem = if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier
    Canvas(modifier.size(size).then(sem)) {
        val u = this.size.minDimension / 100f
        scale(u, u, Offset.Zero) { drawCondition(condition, night) }
    }
}

private fun DrawScope.drawCondition(c: WeatherCondition, night: Boolean) {
    when (c) {
        WeatherCondition.CLEAR -> sunOrMoon(50f, 50f, 1f, night)
        WeatherCondition.MOSTLY_CLEAR -> { sunOrMoon(44f, 42f, 0.9f, night); cloud(66f, 68f, 0.6f, CloudLight) }
        WeatherCondition.PARTLY_CLOUDY -> { sunOrMoon(36f, 36f, 0.75f, night); cloud(56f, 60f, 0.85f, CloudLight) }
        WeatherCondition.CLOUDY -> { cloud(38f, 38f, 0.6f, CloudMid); cloud(54f, 56f, 0.95f, CloudLight) }
        WeatherCondition.OVERCAST -> { cloud(38f, 36f, 0.65f, CloudDark); cloud(54f, 54f, 1f, CloudMid) }
        WeatherCondition.SHOWERS -> { sunOrMoon(30f, 28f, 0.5f, night); cloud(52f, 46f, 0.95f, CloudMid); drops(3, 70f) }
        WeatherCondition.RAIN -> { cloud(50f, 40f, 1f, CloudMid); drops(3, 66f) }
        WeatherCondition.HEAVY_RAIN -> { cloud(50f, 36f, 1f, CloudDark); drops(5, 62f); }
        WeatherCondition.THUNDERSTORM -> { cloud(50f, 36f, 1f, CloudDark); bolt(54f, 52f) }
        WeatherCondition.SNOW -> { cloud(50f, 38f, 1f, CloudMid); flakes() }
        WeatherCondition.FOG -> { cloud(50f, 34f, 0.9f, CloudLight); fogLines() }
        WeatherCondition.UNKNOWN -> unknownMark()
    }
}

private fun DrawScope.sunOrMoon(cx: Float, cy: Float, s: Float, night: Boolean) {
    if (night) {
        // crescent = big disc minus a shifted disc (true cut-out, works on any background)
        val disc = Path().apply { addOval(Rect(Offset(cx, cy), 22f * s)) }
        val bite = Path().apply { addOval(Rect(Offset(cx + 11f * s, cy - 6f * s), 19f * s)) }
        drawPath(Path.combine(PathOperation.Difference, disc, bite), MoonColor)
    } else {
        drawCircle(SunColor, 17f * s, Offset(cx, cy))
        for (i in 0 until 8) {
            val a = Math.toRadians(i * 45.0)
            drawLine(
                SunColor,
                Offset(cx + (24f * s) * cos(a).toFloat(), cy + (24f * s) * sin(a).toFloat()),
                Offset(cx + (32f * s) * cos(a).toFloat(), cy + (32f * s) * sin(a).toFloat()),
                strokeWidth = 4f * s, cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.cloud(cx: Float, cy: Float, s: Float, color: Color) {
    drawCircle(color, 14f * s, Offset(cx - 15f * s, cy + 4f * s))
    drawCircle(color, 19f * s, Offset(cx + 1f * s, cy - 5f * s))
    drawCircle(color, 13f * s, Offset(cx + 18f * s, cy + 4f * s))
    drawRoundRect(
        color, Offset(cx - 29f * s, cy + 2f * s), Size(58f * s, 16f * s), CornerRadius(8f * s, 8f * s)
    )
}

private fun DrawScope.drops(n: Int, y: Float) {
    val xs = if (n == 3) listOf(36f, 50f, 64f) else listOf(30f, 40f, 50f, 60f, 70f)
    xs.forEachIndexed { i, x ->
        val yy = y + if (i % 2 == 0) 0f else 6f
        drawLine(RainColor, Offset(x, yy), Offset(x - 5f, yy + 14f), strokeWidth = 4f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.bolt(x: Float, y: Float) {
    val p = Path().apply {
        moveTo(x + 4f, y); lineTo(x - 10f, y + 20f); lineTo(x, y + 20f)
        lineTo(x - 6f, y + 38f); lineTo(x + 14f, y + 14f); lineTo(x + 4f, y + 14f); close()
    }
    drawPath(p, BoltColor)
}

private fun DrawScope.flakes() {
    listOf(34f to 70f, 50f to 78f, 66f to 70f).forEach { (x, y) ->
        for (k in 0 until 3) rotate(k * 60f, Offset(x, y)) {
            drawLine(SnowColor, Offset(x, y - 7f), Offset(x, y + 7f), strokeWidth = 3f, cap = StrokeCap.Round)
        }
    }
}

private fun DrawScope.fogLines() {
    listOf(66f to 70f, 78f to 56f, 90f to 66f).forEach { (y, w) ->
        drawLine(CloudMid, Offset(50f - w / 2f, y - 4f), Offset(50f + w / 2f, y - 4f), strokeWidth = 5f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.unknownMark() {
    drawCircle(CloudMid, 30f, Offset(50f, 50f), style = Stroke(5f))
    drawLine(CloudMid, Offset(40f, 50f), Offset(60f, 50f), strokeWidth = 5f, cap = StrokeCap.Round)
}

/** Umbrella glyph used for "carry an umbrella" in chart cells. Drawn in a 100x100 box. */
@Composable
fun UmbrellaIcon(contentDescription: String?, modifier: Modifier = Modifier, size: Dp = 18.dp, tint: Color = Color(0xFF42A5F5)) {
    val sem = if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier
    Canvas(modifier.size(size).then(sem)) {
        val u = this.size.minDimension / 100f
        scale(u, u, Offset.Zero) { drawUmbrella(50f, 54f, 1f, tint, tint) }
    }
}

fun DrawScope.drawUmbrella(cx: Float, cy: Float, s: Float, canopy: Color, handle: Color) {
    drawArc(
        canopy, 180f, 180f, true,
        topLeft = Offset(cx - 42f * s, cy - 42f * s), size = Size(84f * s, 84f * s)
    )
    drawLine(handle, Offset(cx, cy), Offset(cx, cy + 40f * s), strokeWidth = 5f * s, cap = StrokeCap.Round)
    drawArc(
        handle, 0f, 180f, false,
        topLeft = Offset(cx - 9f * s, cy + 32f * s), size = Size(18f * s, 18f * s),
        style = Stroke(5f * s, cap = StrokeCap.Round)
    )
}

// ---- small UI glyphs (same line style as the weather icons) ----

enum class Glyph { MENU, PIN, CROSSHAIR, SEARCH, CLOSE, BACK, CHECK, TRASH }

@Composable
fun GlyphIcon(glyph: Glyph, tint: Color, contentDescription: String?, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    val sem = if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier
    Canvas(modifier.size(size).then(sem)) {
        val u = this.size.minDimension / 24f
        scale(u, u, Offset.Zero) {
            val sw = Stroke(2.2f, cap = StrokeCap.Round)
            when (glyph) {
                Glyph.MENU -> listOf(6f, 12f, 18f).forEach { drawLine(tint, Offset(4f, it), Offset(20f, it), 2.2f, StrokeCap.Round) }
                Glyph.PIN -> {
                    drawCircle(tint, 7f, Offset(12f, 10f), style = sw)
                    drawCircle(tint, 2.4f, Offset(12f, 10f))
                    drawLine(tint, Offset(12f, 17f), Offset(12f, 22f), 2.2f, StrokeCap.Round)
                }
                Glyph.CROSSHAIR -> {
                    drawCircle(tint, 6f, Offset(12f, 12f), style = sw)
                    drawCircle(tint, 2f, Offset(12f, 12f))
                    drawLine(tint, Offset(12f, 1.5f), Offset(12f, 5f), 2.2f, StrokeCap.Round)
                    drawLine(tint, Offset(12f, 19f), Offset(12f, 22.5f), 2.2f, StrokeCap.Round)
                    drawLine(tint, Offset(1.5f, 12f), Offset(5f, 12f), 2.2f, StrokeCap.Round)
                    drawLine(tint, Offset(19f, 12f), Offset(22.5f, 12f), 2.2f, StrokeCap.Round)
                }
                Glyph.SEARCH -> {
                    drawCircle(tint, 6.5f, Offset(10f, 10f), style = sw)
                    drawLine(tint, Offset(15f, 15f), Offset(21f, 21f), 2.2f, StrokeCap.Round)
                }
                Glyph.CLOSE -> {
                    drawLine(tint, Offset(6f, 6f), Offset(18f, 18f), 2.2f, StrokeCap.Round)
                    drawLine(tint, Offset(18f, 6f), Offset(6f, 18f), 2.2f, StrokeCap.Round)
                }
                Glyph.BACK -> {
                    drawLine(tint, Offset(15f, 5f), Offset(8f, 12f), 2.2f, StrokeCap.Round)
                    drawLine(tint, Offset(8f, 12f), Offset(15f, 19f), 2.2f, StrokeCap.Round)
                }
                Glyph.CHECK -> {
                    drawLine(tint, Offset(5f, 12.5f), Offset(10f, 17.5f), 2.4f, StrokeCap.Round)
                    drawLine(tint, Offset(10f, 17.5f), Offset(19f, 7f), 2.4f, StrokeCap.Round)
                }
                Glyph.TRASH -> {
                    drawLine(tint, Offset(5f, 7f), Offset(19f, 7f), 2.2f, StrokeCap.Round)
                    drawRoundRect(tint, Offset(7f, 9f), Size(10f, 12f), CornerRadius(1.5f, 1.5f), style = sw)
                    drawLine(tint, Offset(10f, 4.5f), Offset(14f, 4.5f), 2.2f, StrokeCap.Round)
                }
            }
        }
    }
}
