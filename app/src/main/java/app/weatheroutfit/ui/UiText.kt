package app.weatheroutfit.ui

import android.content.Context
import android.text.format.DateFormat
import androidx.annotation.StringRes
import app.weatheroutfit.R
import app.weatheroutfit.domain.model.AlertKind
import app.weatheroutfit.domain.model.CompassDirection
import app.weatheroutfit.domain.model.DayPart
import app.weatheroutfit.domain.model.RainIntensity
import app.weatheroutfit.domain.model.WeatherCondition
import app.weatheroutfit.domain.model.WeatherError
import app.weatheroutfit.domain.model.WeatherSource
import app.weatheroutfit.domain.outfit.AdviceKey
import app.weatheroutfit.domain.outfit.DataGap
import app.weatheroutfit.domain.weather.PopLevel
import app.weatheroutfit.domain.weather.UvLevel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Domain enums -> string resources. All user-visible text comes from res/values*, never from provider text. */
@StringRes fun WeatherCondition.labelRes(): Int = when (this) {
    WeatherCondition.CLEAR -> R.string.cond_clear
    WeatherCondition.MOSTLY_CLEAR -> R.string.cond_mostly_clear
    WeatherCondition.PARTLY_CLOUDY -> R.string.cond_partly_cloudy
    WeatherCondition.CLOUDY -> R.string.cond_cloudy
    WeatherCondition.OVERCAST -> R.string.cond_overcast
    WeatherCondition.SHOWERS -> R.string.cond_showers
    WeatherCondition.RAIN -> R.string.cond_rain
    WeatherCondition.HEAVY_RAIN -> R.string.cond_heavy_rain
    WeatherCondition.THUNDERSTORM -> R.string.cond_thunderstorm
    WeatherCondition.SNOW -> R.string.cond_snow
    WeatherCondition.FOG -> R.string.cond_fog
    WeatherCondition.UNKNOWN -> R.string.cond_unknown
}

@StringRes fun PopLevel.labelRes(): Int = when (this) {
    PopLevel.LOW -> R.string.pop_low
    PopLevel.SHORT -> R.string.pop_short
    PopLevel.WATCH -> R.string.pop_watch
    PopLevel.CARRY -> R.string.pop_carry
    PopLevel.HIGH -> R.string.pop_high
}

@StringRes fun RainIntensity.labelRes(): Int = when (this) {
    RainIntensity.NONE -> R.string.rain_none
    RainIntensity.LIGHT -> R.string.rain_light
    RainIntensity.MODERATE -> R.string.rain_moderate
    RainIntensity.HEAVY -> R.string.rain_heavy
}

@StringRes fun UvLevel.labelRes(): Int = when (this) {
    UvLevel.LOW -> R.string.uv_low
    UvLevel.MODERATE -> R.string.uv_moderate
    UvLevel.HIGH -> R.string.uv_high
    UvLevel.VERY_HIGH -> R.string.uv_very_high
    UvLevel.EXTREME -> R.string.uv_extreme
}

@StringRes fun CompassDirection.labelRes(): Int = when (this) {
    CompassDirection.N -> R.string.dir_n
    CompassDirection.NE -> R.string.dir_ne
    CompassDirection.E -> R.string.dir_e
    CompassDirection.SE -> R.string.dir_se
    CompassDirection.S -> R.string.dir_s
    CompassDirection.SW -> R.string.dir_sw
    CompassDirection.W -> R.string.dir_w
    CompassDirection.NW -> R.string.dir_nw
}

@StringRes fun WeatherSource.nameRes(): Int =
    if (this == WeatherSource.CWA) R.string.source_cwa_name else R.string.source_om_name

@StringRes fun WeatherSource.descriptionRes(): Int =
    if (this == WeatherSource.CWA) R.string.source_cwa_desc else R.string.source_om_desc

@StringRes fun AdviceKey.textRes(): Int = when (this) {
    AdviceKey.TIP_RAIN_OPTIONAL -> R.string.tip_rain_optional
    AdviceKey.TIP_RAIN_BRING -> R.string.tip_rain_bring
    AdviceKey.TIP_RAIN_SHELL -> R.string.tip_rain_shell
    AdviceKey.TIP_RAIN_MUST -> R.string.tip_rain_must
    AdviceKey.TIP_RAIN_LIGHT -> R.string.tip_rain_light
    AdviceKey.TIP_RAIN_MODERATE -> R.string.tip_rain_moderate
    AdviceKey.TIP_RAIN_HEAVY -> R.string.tip_rain_heavy
    AdviceKey.TIP_THUNDER -> R.string.tip_thunder
    AdviceKey.TIP_SHOES_GRIP -> R.string.tip_shoes_grip
    AdviceKey.TIP_WIND_MODERATE -> R.string.tip_wind_moderate
    AdviceKey.TIP_WIND -> R.string.tip_wind
    AdviceKey.TIP_WIND_GALE -> R.string.tip_wind_gale
    AdviceKey.TIP_WIND_RAIN -> R.string.tip_wind_rain
    AdviceKey.TIP_UV_MODERATE -> R.string.tip_uv_moderate
    AdviceKey.TIP_UV_HIGH -> R.string.tip_uv_high
    AdviceKey.TIP_UV_VERY_HIGH -> R.string.tip_uv_very_high
    AdviceKey.TIP_UV_EXTREME -> R.string.tip_uv_extreme
    AdviceKey.TIP_HEAT_HYDRATE -> R.string.tip_heat_hydrate
    AdviceKey.TIP_SCORCHING -> R.string.tip_scorching
    AdviceKey.TIP_HUMID_BREATHABLE -> R.string.tip_humid_breathable
    AdviceKey.TIP_HUMID_SWEAT -> R.string.tip_humid_sweat
    AdviceKey.TIP_HUMID_AVOID_HEAVY -> R.string.tip_humid_avoid_heavy
    AdviceKey.ALERT_HEAVY_RAIN -> R.string.alert_heavy_rain
    AdviceKey.ALERT_THUNDER -> R.string.alert_thunder
    AdviceKey.ALERT_STRONG_WIND -> R.string.alert_strong_wind
    AdviceKey.ALERT_LOW_TEMP -> R.string.alert_low_temp
    AdviceKey.ALERT_HIGH_TEMP -> R.string.alert_high_temp
    AdviceKey.NOTE_LAYERING -> R.string.note_layering
}

@StringRes fun DataGap.labelRes(): Int = when (this) {
    DataGap.FEELS_LIKE -> R.string.gap_feels_like
    DataGap.HUMIDITY -> R.string.gap_humidity
    DataGap.WIND -> R.string.gap_wind
    DataGap.POP -> R.string.gap_pop
    DataGap.UV -> R.string.gap_uv
    DataGap.RAIN_AMOUNT -> R.string.gap_rain_amount
}

@StringRes fun periodLabelRes(part: DayPart, dayOffset: Int): Int = when {
    part == DayPart.DAYTIME && dayOffset == 0 -> R.string.period_today_day
    part == DayPart.NIGHT && dayOffset == 0 -> R.string.period_today_night
    part == DayPart.MORNING && dayOffset == 1 -> R.string.period_tomorrow_morning
    part == DayPart.DAYTIME && dayOffset == 1 -> R.string.period_tomorrow_day
    part == DayPart.NIGHT && dayOffset == 1 -> R.string.period_tomorrow_night
    part == DayPart.MORNING && dayOffset == 2 -> R.string.period_after_tomorrow_morning
    else -> R.string.period_generic
}

@StringRes fun WeatherError.messageRes(): Int = when (this) {
    WeatherError.NoNetwork -> R.string.err_no_network
    WeatherError.Timeout -> R.string.err_timeout
    WeatherError.MissingApiKey -> R.string.err_missing_key
    WeatherError.InvalidApiKey -> R.string.err_invalid_key
    WeatherError.RateLimited -> R.string.err_rate_limited
    WeatherError.EmptyData -> R.string.err_empty
    WeatherError.BadFormat -> R.string.err_format
    is WeatherError.Http -> R.string.err_http
    is WeatherError.UnsupportedLocation ->
        if (source == WeatherSource.CWA) R.string.err_cwa_unsupported else R.string.err_unsupported
    is WeatherError.Unknown -> R.string.err_unknown
}

/** Clothing names are stored as stable resource KEYS in the database (e.g. clothing_top_sweater). */
fun clothingName(context: Context, nameKey: String, fallback: String): String {
    val id = context.resources.getIdentifier(nameKey, "string", context.packageName)
    return if (id != 0) context.getString(id) else fallback
}

/** Locale aware date/time formatting in the zone of the SELECTED location (not the phone's zone). */
object Fmt {
    private fun fmt(skeleton: String, locale: Locale, zone: ZoneId): DateTimeFormatter =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale).withZone(zone)

    fun dateTime(ms: Long, zone: ZoneId, locale: Locale): String = fmt("MMMdHm", locale, zone).format(Instant.ofEpochMilli(ms))
    fun monthDay(ms: Long, zone: ZoneId, locale: Locale): String = fmt("MMMd", locale, zone).format(Instant.ofEpochMilli(ms))
    fun time(ms: Long, zone: ZoneId, locale: Locale): String = fmt("Hm", locale, zone).format(Instant.ofEpochMilli(ms))
    fun weekday(isoDate: String, locale: Locale): String =
        java.time.LocalDate.parse(isoDate).dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, locale)
    fun dayOfMonth(isoDate: String): String = java.time.LocalDate.parse(isoDate).dayOfMonth.toString()

    fun degrees(v: Double?): String = v?.let { "${Math.round(it)}°" } ?: "–"
    fun range(min: Double?, max: Double?): String = when {
        min == null && max == null -> "–"
        min == null -> degrees(max)
        max == null -> degrees(min)
        Math.round(min) == Math.round(max) -> degrees(min)
        else -> "${Math.round(min)}–${Math.round(max)}°"
    }
}
