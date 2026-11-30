package app.weatheroutfit.data.remote.cwa

import app.weatheroutfit.domain.model.CompassDirection
import app.weatheroutfit.domain.model.CurrentWeather
import app.weatheroutfit.domain.model.DailyForecast
import app.weatheroutfit.domain.model.ForecastSlot
import app.weatheroutfit.domain.model.SourceCapabilities
import app.weatheroutfit.domain.model.UvKind
import app.weatheroutfit.domain.model.WeatherCondition
import app.weatheroutfit.domain.model.WeatherError
import app.weatheroutfit.domain.model.WeatherSnapshot
import app.weatheroutfit.domain.model.WeatherSource
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Raw CWA time entry: [startMs, endMs) interval (or instant when endMs == null) with all ElementValue keys merged. */
internal data class CwaPoint(val startMs: Long, val endMs: Long?, val values: Map<String, String>)

object CwaMapper {
    val TAIPEI: ZoneId = ZoneId.of("Asia/Taipei")
    private const val HOUR_MS = 3_600_000L

    fun parseTimeMs(s: String?): Long? {
        if (s.isNullOrBlank()) return null
        return runCatching { OffsetDateTime.parse(s.trim()).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching {
                LocalDateTime.parse(s.trim().replace(' ', 'T')).atZone(TAIPEI).toInstant().toEpochMilli()
            }.getOrNull()
    }

    internal fun JsonElement?.asText(): String? = when (this) {
        null, JsonNull -> null
        is JsonPrimitive -> contentOrNull
        else -> toString()
    }

    /** "-" and blanks are CWA's missing markers => null (never 0). */
    private fun Map<String, String>.num(key: String): Double? =
        this[key]?.trim()?.takeIf { it.isNotEmpty() && it != "-" }?.toDoubleOrNull()

    internal fun points(loc: CwaLocationDto): List<CwaPoint> =
        loc.weatherElement.flatMap { el ->
            el.time.mapNotNull { t ->
                val start = parseTimeMs(t.startTime ?: t.dataTime) ?: return@mapNotNull null
                val end = if (t.startTime != null) parseTimeMs(t.endTime) else null
                val merged = LinkedHashMap<String, String>()
                t.elementValue.forEach { m -> m.forEach { (k, v) -> v.asText()?.let { merged[k] = it } } }
                CwaPoint(start, end, merged)
            }
        }

    fun township(loc: CwaLocationDto): Pair<Double, Double>? {
        val lat = loc.latitude.asText()?.toDoubleOrNull() ?: return null
        val lon = loc.longitude.asText()?.toDoubleOrNull() ?: return null
        return lat to lon
    }

    /** Picks the matching township entry out of a response (filter by name, else the only/first entry). */
    fun pickLocation(resp: CwaResponseDto, township: String?): CwaLocationDto? {
        val all = resp.records?.locations.orEmpty().flatMap { it.location }
        return all.firstOrNull { township != null && it.locationName == township } ?: all.firstOrNull()
    }

    /** CWA weather text is the primary key (official wording, stable); numeric code is only a fallback. */
    fun classify(text: String?, code: String?): WeatherCondition {
        val t = text.orEmpty()
        if (t.isNotBlank()) {
            return when {
                t.contains("雷") -> WeatherCondition.THUNDERSTORM
                t.contains("雪") -> WeatherCondition.SNOW
                t.contains("雨") ->
                    if (t.contains("短暫") || t.contains("陣雨")) WeatherCondition.SHOWERS else WeatherCondition.RAIN
                t.contains("霧") -> WeatherCondition.FOG
                t.startsWith("晴時多雲") -> WeatherCondition.MOSTLY_CLEAR
                t.startsWith("晴") -> WeatherCondition.CLEAR
                t.startsWith("多雲時晴") -> WeatherCondition.PARTLY_CLOUDY
                t.startsWith("多雲時陰") -> WeatherCondition.CLOUDY
                t.startsWith("多雲") -> WeatherCondition.CLOUDY
                t.startsWith("陰") -> WeatherCondition.OVERCAST
                else -> fromCode(code)
            }
        }
        return fromCode(code)
    }

    private fun fromCode(code: String?): WeatherCondition = when (code?.trim()?.toIntOrNull()) {
        1 -> WeatherCondition.CLEAR
        2 -> WeatherCondition.MOSTLY_CLEAR
        3 -> WeatherCondition.PARTLY_CLOUDY
        4, 5 -> WeatherCondition.CLOUDY
        6, 7 -> WeatherCondition.OVERCAST
        in 8..14 -> WeatherCondition.RAIN
        in 15..22 -> WeatherCondition.THUNDERSTORM
        else -> WeatherCondition.UNKNOWN
    }

    fun compass(text: String?): CompassDirection? {
        val t = text ?: return null
        return when {
            t.contains("東北") -> CompassDirection.NE
            t.contains("東南") -> CompassDirection.SE
            t.contains("西北") -> CompassDirection.NW
            t.contains("西南") -> CompassDirection.SW
            t.contains("北") -> CompassDirection.N
            t.contains("東") -> CompassDirection.E
            t.contains("南") -> CompassDirection.S
            t.contains("西") -> CompassDirection.W
            else -> null
        }
    }

    /**
     * 3-day dataset -> slots. Slot windows come from the interval entries (3-hour PoP / weather);
     * instant entries (DataTime) are assigned to the window containing them (min/max over contained instants).
     */
    internal fun threeDaySlots(pts: List<CwaPoint>): List<ForecastSlot> {
        val intervals = pts.filter { it.endMs != null }
        val windows: List<Pair<Long, Long>> =
            if (intervals.isNotEmpty()) {
                intervals.map { it.startMs to it.endMs!! }.distinct().sortedBy { it.first }
            } else {
                val inst = pts.map { it.startMs }.distinct().sorted()
                val step = inst.zipWithNext { a, b -> b - a }.minOrNull() ?: HOUR_MS
                inst.map { it to it + step }
            }
        return windows.map { (s, e) ->
            val inside = pts.filter { it.startMs >= s && it.startMs < e }
            fun nums(k: String) = inside.mapNotNull { it.values.num(k) }
            val text = inside.firstNotNullOfOrNull { it.values["Weather"] }
            val code = inside.firstNotNullOfOrNull { it.values["WeatherCode"] }
            ForecastSlot(
                startMs = s, endMs = e,
                tempMinC = nums("Temperature").minOrNull(), tempMaxC = nums("Temperature").maxOrNull(),
                apparentMinC = nums("ApparentTemperature").minOrNull(),
                apparentMaxC = nums("ApparentTemperature").maxOrNull(),
                popPercent = nums("ProbabilityOfPrecipitation").maxOrNull()?.toInt(),
                precipMm = null, // CWA township forecast has no quantitative rain: never invented
                humidityPercent = nums("RelativeHumidity").average().takeIf { !it.isNaN() }?.toInt(),
                windSpeedMs = nums("WindSpeed").maxOrNull(),
                windDirection = compass(inside.firstNotNullOfOrNull { it.values["WindDirection"] }),
                condition = classify(text, code)
            )
        }
    }

    /** 7-day 12-hour entries -> per local day high/low/PoP/condition, plus UV windows. */
    internal fun daily(weekPts: List<CwaPoint>): List<DailyForecast> {
        val iv = weekPts.filter { it.endMs != null }
        return iv.groupBy { Instant.ofEpochMilli(it.startMs).atZone(TAIPEI).toLocalDate() }
            .toSortedMap()
            .map { (date, list) ->
                val dayPart = list.firstOrNull { Instant.ofEpochMilli(it.startMs).atZone(TAIPEI).hour == 6 } ?: list.first()
                DailyForecast(
                    dateIso = date.toString(),
                    highC = list.mapNotNull { it.values.num("MaxTemperature") }.maxOrNull(),
                    lowC = list.mapNotNull { it.values.num("MinTemperature") }.minOrNull(),
                    popPercent = list.mapNotNull { it.values.num("ProbabilityOfPrecipitation") }.maxOrNull()?.toInt(),
                    condition = classify(dayPart.values["Weather"], dayPart.values["WeatherCode"])
                )
            }
    }

    /** Attach the 12-hour UV maximum to every 3-hour slot inside that window (kind = WINDOW_PEAK). */
    internal fun attachUv(slots: List<ForecastSlot>, weekPts: List<CwaPoint>): List<ForecastSlot> {
        val uvWindows = weekPts.filter { it.endMs != null }
            .mapNotNull { p -> p.values.num("UVIndex")?.let { Triple(p.startMs, p.endMs!!, it) } }
        if (uvWindows.isEmpty()) return slots
        return slots.map { s ->
            val w = uvWindows.firstOrNull { s.startMs >= it.first && s.startMs < it.second }
            if (w != null) s.copy(uvIndex = w.third) else s
        }
    }

    fun buildSnapshot(
        locationId: String,
        threeDay: CwaLocationDto,
        week: CwaLocationDto?,
        nowMs: Long
    ): WeatherSnapshot {
        val weekPts = week?.let(::points).orEmpty()
        val slots = attachUv(threeDaySlots(points(threeDay)), weekPts)
        if (slots.isEmpty()) throw WeatherError.EmptyData
        val currentSlot = slots.firstOrNull { nowMs >= it.startMs && nowMs < it.endMs } ?: slots.first()
        val hasUv = slots.any { it.uvIndex != null }
        return WeatherSnapshot(
            locationId = locationId,
            source = WeatherSource.CWA,
            zoneId = TAIPEI.id,
            slots = slots,
            daily = daily(weekPts),
            current = CurrentWeather(
                tempC = currentSlot.tempMaxC, apparentC = currentSlot.apparentMaxC,
                condition = currentSlot.condition, windMs = currentSlot.windSpeedMs,
                humidityPercent = currentSlot.humidityPercent, timeMs = currentSlot.startMs,
                isForecastDerived = true
            ),
            capabilities = SourceCapabilities(
                hasQuantitativePrecip = false,
                uvKind = if (hasUv) UvKind.WINDOW_PEAK else UvKind.NONE,
                hasWindGust = false
            ),
            alerts = emptyList(), // official warnings: schema not verified in v1, see spec chapter 5
            coverageStartMs = slots.minOf { it.startMs },
            coverageEndMs = slots.maxOf { it.endMs }
        )
    }
}
