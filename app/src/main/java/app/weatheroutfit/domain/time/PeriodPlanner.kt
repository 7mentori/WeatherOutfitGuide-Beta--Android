package app.weatheroutfit.domain.time

import app.weatheroutfit.core.AppConfig
import app.weatheroutfit.domain.model.DayPart
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** A forecast window [startMs, endMs) - left-closed, right-open so boundary hours are never counted twice. */
data class PeriodWindow(
    val part: DayPart,
    /** 0 = today, 1 = tomorrow, 2 = day after tomorrow, relative to the LOCATION's local date. */
    val dayOffset: Int,
    val startMs: Long,
    val endMs: Long
)

object PeriodPlanner {

    /** Night mode = 18:00-23:59 local time of the selected location. 00:00-17:59 is day mode. */
    fun isNightMode(nowMs: Long, zone: ZoneId): Boolean =
        Instant.ofEpochMilli(nowMs).atZone(zone).hour >= AppConfig.NIGHT_START_HOUR

    fun plan(nowMs: Long, zone: ZoneId): List<PeriodWindow> {
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()

        fun window(part: DayPart, offset: Int): PeriodWindow {
            val date = today.plusDays(offset.toLong())
            val (s, e) = when (part) {
                DayPart.DAYTIME -> date.atTime(AppConfig.DAY_START_HOUR, 0) to date.atTime(AppConfig.NIGHT_START_HOUR, 0)
                DayPart.MORNING -> date.atTime(AppConfig.DAY_START_HOUR, 0) to date.atTime(AppConfig.MORNING_END_HOUR, 0)
                DayPart.NIGHT -> date.atTime(AppConfig.NIGHT_START_HOUR, 0) to date.plusDays(1).atTime(AppConfig.DAY_START_HOUR, 0)
            }
            return PeriodWindow(part, offset, s.toEpochMs(zone), e.toEpochMs(zone))
        }

        return if (isNightMode(nowMs, zone)) {
            listOf(
                window(DayPart.NIGHT, 0),    // today night (never skipped)
                window(DayPart.DAYTIME, 1),  // tomorrow day
                window(DayPart.NIGHT, 1),    // tomorrow night
                window(DayPart.MORNING, 2)   // day after tomorrow morning
            )
        } else {
            listOf(
                window(DayPart.DAYTIME, 0),  // today day
                window(DayPart.NIGHT, 0),    // today night
                window(DayPart.MORNING, 1),  // tomorrow morning
                window(DayPart.NIGHT, 1)     // tomorrow night
            )
        }
    }

    // atZone resolves local times in DST gaps/overlaps deterministically; epoch result is a real instant.
    private fun LocalDateTime.toEpochMs(zone: ZoneId): Long = atZone(zone).toInstant().toEpochMilli()
}
