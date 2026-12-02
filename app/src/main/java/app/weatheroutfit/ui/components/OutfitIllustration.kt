package app.weatheroutfit.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.weatheroutfit.domain.model.Presentation
import kotlin.math.min

/**
 * Layered local vector illustration (virtual canvas 200 x 280).
 * The layers are chosen ONLY from the clothing item ids produced by the rule engine, so the picture and the
 * text always describe the same outfit. Male / female differ in base figure (hair, body) and are chosen by [presentation].
 * Extreme cold ignores presentation and always shows the snowman.
 */
@Composable
fun OutfitIllustration(
    itemIds: List<String>,
    presentation: Presentation,
    extremeCold: Boolean,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    Canvas(modifier.semantics { this.contentDescription = contentDescription }) {
        val u = min(size.width / 200f, size.height / 280f)
        translate((size.width - 200f * u) / 2f, (size.height - 280f * u) / 2f) {
            scale(u, u, Offset.Zero) {
                if (extremeCold) snowman() else character(itemIds.toSet(), presentation)
            }
        }
    }
}

private object P {
    val skin = Color(0xFFF1C7A2)
    val skinShade = Color(0xFFE3B08A)
    val hairMale = Color(0xFF3A2A21)
    val hairFemale = Color(0xFF6B3F2A)
    val eye = Color(0xFF2B2B2B)
    val tShirt = Color(0xFF4F8EF7)
    val tLight = Color(0xFF8FD3FE)
    val tQuick = Color(0xFF26C6DA)
    val tUltra = Color(0xFFB2EBF2)
    val tSleeveless = Color(0xFFFF8FA3)
    val tThin = Color(0xFF7BB661)
    val tLong = Color(0xFF5E7CE2)
    val tKnit = Color(0xFFE59AC1)
    val tThick = Color(0xFF8E6CC9)
    val tSweater = Color(0xFFD35D5D)
    val tThermal = Color(0xFF455A64)
    val oLight = Color(0xFFB0BEC5)
    val oCardigan = Color(0xFFD7B98E)
    val oWind = Color(0xFF26A69A)
    val oThick = Color(0xFF37474F)
    val oDown = Color(0xFFEF6C00)
    val oRain = Color(0xFFFFD54F)
    val pantsLight = Color(0xFFD2B48C)
    val pants = Color(0xFF3F51B5)
    val pantsThick = Color(0xFF263238)
    val pantsFleece = Color(0xFF1C2833)
    val shorts = Color(0xFF8D9DB8)
    val skirt = Color(0xFFB57EDC)
    val skirtLong = Color(0xFF9575CD)
    val tights = Color(0xFF3B3B4F)
    val shoeSandal = Color(0xFFC98B5B)
    val shoeSneaker = Color(0xFFFAFAFA)
    val shoeWarm = Color(0xFF6D4C41)
    val shoeRain = Color(0xFFFFC107)
    val scarf = Color(0xFFE53935)
    val beanie = Color(0xFFE53935)
    val hat = Color(0xFFF6E7A1)
    val glove = Color(0xFF455A64)
    val glasses = Color(0xFF212121)
    val snow = Color(0xFFF5FAFF)
    val snowEdge = Color(0xFFB9CCE0)
    val carrot = Color(0xFFFF7043)
    val stick = Color(0xFF6D4C41)
}

private fun DrawScope.rr(c: Color, x: Float, y: Float, w: Float, h: Float, r: Float = 6f) =
    drawRoundRect(c, Offset(x, y), Size(w, h), CornerRadius(r, r))

private fun DrawScope.character(items: Set<String>, pres: Presentation) {
    fun has(id: String) = id in items
    val female = pres == Presentation.FEMALE

    // ---- pick ONE garment per slot by priority (so layers never fight each other) ----
    val top = listOf(
        "top_sweater", "top_knit_top", "top_thick_long", "top_long", "top_thin_long",
        "top_short_sleeve", "top_light_short", "top_quick_dry", "top_ultralight", "top_sleeveless", "top_thermal"
    ).firstOrNull(::has)
    val outer = listOf("outer_down", "outer_thick", "outer_rain", "outer_windbreaker", "outer_cardigan", "outer_light")
        .firstOrNull(::has)
    val bottom = listOf(
        "bottom_long_skirt", "bottom_short_skirt", "bottom_fleece_pants", "bottom_thick_pants",
        "bottom_pants", "bottom_light_pants", "bottom_shorts"
    ).firstOrNull(::has)
    val legwear = listOf("legwear_thermal_tights", "legwear_tights").firstOrNull(::has)
    val shoes = listOf("shoes_rain", "shoes_warm", "shoes_sneakers", "shoes_sandals").firstOrNull(::has)

    // ---- back hair (female) ----
    if (female) rr(P.hairFemale, 74f, 26f, 52f, 78f, 24f)

    // ---- skin layer: legs, arms, neck, head ----
    rr(P.skin, 78f, 168f, 20f, 82f, 8f); rr(P.skin, 102f, 168f, 20f, 82f, 8f)
    rr(P.skin, 54f, 82f, 16f, 76f, 8f); rr(P.skin, 130f, 82f, 16f, 76f, 8f)
    rr(P.skinShade, 93f, 64f, 14f, 18f, 4f)
    drawCircle(P.skin, 22f, Offset(100f, 46f))
    drawCircle(P.skin, 8f, Offset(62f, 160f)); drawCircle(P.skin, 8f, Offset(138f, 160f))

    // ---- hair (front) ----
    val hair = if (female) P.hairFemale else P.hairMale
    drawArc(hair, 180f, 180f, true, Offset(78f, 22f), Size(44f, 38f))
    if (female) { rr(hair, 76f, 36f, 8f, 34f, 4f); rr(hair, 116f, 36f, 8f, 34f, 4f) }
    else rr(hair, 79f, 34f, 42f, 7f, 3f)

    // ---- face ----
    drawCircle(P.eye, 2.6f, Offset(92f, 48f)); drawCircle(P.eye, 2.6f, Offset(108f, 48f))
    drawArc(P.eye, 20f, 140f, false, Offset(92f, 50f), Size(16f, 12f), style = Stroke(2f, cap = StrokeCap.Round))

    // ---- legwear (tights) ----
    legwear?.let {
        val c = P.tights
        rr(c, 78f, 168f, 20f, 82f, 8f); rr(c, 102f, 168f, 20f, 82f, 8f)
    }

    // ---- bottoms ----
    when (bottom) {
        "bottom_shorts" -> { rr(P.shorts, 76f, 166f, 24f, 34f, 6f); rr(P.shorts, 100f, 166f, 24f, 34f, 6f) }
        "bottom_light_pants" -> { rr(P.pantsLight, 76f, 166f, 24f, 84f, 6f); rr(P.pantsLight, 100f, 166f, 24f, 84f, 6f) }
        "bottom_pants" -> { rr(P.pants, 76f, 166f, 24f, 84f, 6f); rr(P.pants, 100f, 166f, 24f, 84f, 6f) }
        "bottom_thick_pants" -> { rr(P.pantsThick, 75f, 166f, 25f, 84f, 6f); rr(P.pantsThick, 100f, 166f, 25f, 84f, 6f) }
        "bottom_fleece_pants" -> { rr(P.pantsFleece, 75f, 166f, 25f, 84f, 6f); rr(P.pantsFleece, 100f, 166f, 25f, 84f, 6f) }
        "bottom_short_skirt" -> drawPath(Path().apply {
            moveTo(70f, 164f); lineTo(130f, 164f); lineTo(140f, 208f); lineTo(60f, 208f); close()
        }, P.skirt)
        "bottom_long_skirt" -> drawPath(Path().apply {
            moveTo(70f, 164f); lineTo(130f, 164f); lineTo(144f, 238f); lineTo(56f, 238f); close()
        }, P.skirtLong)
        else -> Unit
    }

    // ---- shoes ----
    shoes?.let { id ->
        val c = when (id) {
            "shoes_sandals" -> P.shoeSandal; "shoes_sneakers" -> P.shoeSneaker
            "shoes_warm" -> P.shoeWarm; else -> P.shoeRain
        }
        val tall = id == "shoes_warm" || id == "shoes_rain"
        val top0 = if (tall) 232f else 246f
        rr(c, 72f, top0, 30f, 268f - top0, 6f); rr(c, 98f, top0, 30f, 268f - top0, 6f)
    }

    // ---- top (torso + sleeves) ----
    top?.let { id ->
        val c = when (id) {
            "top_sweater" -> P.tSweater; "top_thick_long" -> P.tThick; "top_long" -> P.tLong
            "top_knit_top" -> P.tKnit; "top_thin_long" -> P.tThin; "top_short_sleeve" -> P.tShirt
            "top_light_short" -> P.tLight; "top_quick_dry" -> P.tQuick; "top_ultralight" -> P.tUltra
            "top_sleeveless" -> P.tSleeveless; else -> P.tThermal
        }
        rr(c, 70f, 78f, 60f, 92f, 14f)
        when (id) {
            "top_sleeveless" -> Unit
            "top_short_sleeve", "top_light_short", "top_quick_dry", "top_ultralight" ->
                { rr(c, 54f, 82f, 16f, 30f, 8f); rr(c, 130f, 82f, 16f, 30f, 8f) }
            else -> { rr(c, 54f, 82f, 16f, 76f, 8f); rr(c, 130f, 82f, 16f, 76f, 8f) }
        }
        if (id == "top_sweater" || id == "top_thick_long") rr(c.copy(alpha = 0.75f), 86f, 74f, 28f, 10f, 5f)
        if (id == "top_sweater") for (k in 0 until 3) drawLine(Color(0x33000000), Offset(72f, 104f + k * 22f), Offset(128f, 104f + k * 22f), 2f)
    }

    // ---- outerwear ----
    outer?.let { id ->
        val c = when (id) {
            "outer_down" -> P.oDown; "outer_thick" -> P.oThick; "outer_rain" -> P.oRain
            "outer_windbreaker" -> P.oWind; "outer_cardigan" -> P.oCardigan; else -> P.oLight
        }
        val len = when (id) { "outer_down" -> 132f; "outer_thick" -> 124f; "outer_rain" -> 120f; else -> 96f }
        rr(c, 66f, 76f, 68f, len, 14f)
        rr(c, 52f, 80f, 18f, 80f, 9f); rr(c, 130f, 80f, 18f, 80f, 9f)
        drawLine(Color(0x55000000), Offset(100f, 80f), Offset(100f, 76f + len), 2.5f)         // opening
        if (id == "outer_down") for (k in 0 until 4) drawLine(Color(0x33000000), Offset(68f, 100f + k * 26f), Offset(132f, 100f + k * 26f), 2.5f)
        if (id == "outer_rain") drawArc(c, 180f, 180f, true, Offset(80f, 64f), Size(40f, 30f)) // hood
    }

    // ---- accessories ----
    if (has("acc_gloves")) { drawCircle(P.glove, 9f, Offset(62f, 160f)); drawCircle(P.glove, 9f, Offset(138f, 160f)) }
    if (has("acc_scarf")) { rr(P.scarf, 80f, 70f, 40f, 13f, 6f); rr(P.scarf, 104f, 78f, 12f, 34f, 5f) }
    if (has("acc_beanie")) {
        drawArc(P.beanie, 180f, 180f, true, Offset(76f, 16f), Size(48f, 40f))
        rr(P.beanie.copy(alpha = 0.8f), 76f, 36f, 48f, 9f, 4f)
        drawCircle(P.beanie, 6f, Offset(100f, 16f))
    } else if (has("acc_sun_hat")) {
        drawOval(P.hat, Offset(64f, 26f), Size(72f, 14f))
        drawArc(P.hat, 180f, 180f, true, Offset(80f, 10f), Size(40f, 34f))
        rr(Color(0xFFE57373), 80f, 28f, 40f, 5f, 2f)
    }
    if (has("acc_sunglasses")) {
        rr(P.glasses, 86f, 43f, 13f, 8f, 3f); rr(P.glasses, 101f, 43f, 13f, 8f, 3f)
        drawLine(P.glasses, Offset(99f, 46f), Offset(101f, 46f), 2f)
    }
    if (has("acc_umbrella")) {
        drawLine(Color(0xFF5D4037), Offset(138f, 160f), Offset(150f, 62f), 4f, StrokeCap.Round)
        drawUmbrella(150f, 64f, 0.72f, Color(0xFF42A5F5), Color(0xFF5D4037))
    }
}

private fun DrawScope.snowman() {
    // body
    drawCircle(P.snow, 54f, Offset(100f, 200f)); drawCircle(P.snowEdge, 54f, Offset(100f, 200f), style = Stroke(3f))
    drawCircle(P.snow, 38f, Offset(100f, 120f)); drawCircle(P.snowEdge, 38f, Offset(100f, 120f), style = Stroke(3f))
    drawCircle(P.snow, 28f, Offset(100f, 64f)); drawCircle(P.snowEdge, 28f, Offset(100f, 64f), style = Stroke(3f))
    // winter coat over the belly + buttons
    drawRoundRect(P.oThick, Offset(64f, 98f), Size(72f, 96f), CornerRadius(20f, 20f))
    listOf(124f, 146f, 168f).forEach { drawCircle(Color(0xFFCFD8DC), 4f, Offset(100f, it)) }
    // stick arms with mittens
    drawLine(P.stick, Offset(66f, 124f), Offset(26f, 100f), 5f, StrokeCap.Round)
    drawLine(P.stick, Offset(134f, 124f), Offset(174f, 100f), 5f, StrokeCap.Round)
    drawCircle(P.glove, 10f, Offset(24f, 98f)); drawCircle(P.glove, 10f, Offset(176f, 98f))
    // face
    drawCircle(P.eye, 3f, Offset(91f, 58f)); drawCircle(P.eye, 3f, Offset(109f, 58f))
    drawPath(Path().apply { moveTo(100f, 64f); lineTo(124f, 69f); lineTo(100f, 73f); close() }, P.carrot)
    // beanie + scarf
    drawArc(P.beanie, 180f, 180f, true, Offset(74f, 22f), Size(52f, 40f))
    drawRoundRect(P.beanie.copy(alpha = 0.8f), Offset(74f, 40f), Size(52f, 10f), CornerRadius(5f, 5f))
    drawCircle(P.beanie, 7f, Offset(100f, 22f))
    drawRoundRect(P.scarf, Offset(70f, 86f), Size(60f, 14f), CornerRadius(7f, 7f))
    drawRoundRect(P.scarf, Offset(112f, 94f), Size(14f, 38f), CornerRadius(6f, 6f))
    // winter boots
    drawRoundRect(P.shoeWarm, Offset(62f, 246f), Size(36f, 26f), CornerRadius(8f, 8f))
    drawRoundRect(P.shoeWarm, Offset(102f, 246f), Size(36f, 26f), CornerRadius(8f, 8f))
}
