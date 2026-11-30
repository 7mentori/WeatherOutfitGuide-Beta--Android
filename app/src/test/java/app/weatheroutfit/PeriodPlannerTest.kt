package app.weatheroutfit

import app.weatheroutfit.domain.model.DayPart
import app.weatheroutfit.domain.time.PeriodPlanner
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PeriodPlannerTest {
    private val taipei = ZoneId.of("Asia/Taipei")
    private val ny = ZoneId.of("America/New_York")

    private fun at(zone: ZoneId, y: Int, m: Int, d: Int, h: Int, min: Int) =
        LocalDateTime.of(y, m, d, h, min).atZone(zone).toInstant().toEpochMilli()

    @Test fun `mode boundaries 17-59 18-00 23-59 00-00`() {
        assertFalse(PeriodPlanner.isNightMode(at(taipei, 2026, 11, 29, 17, 59), taipei))
        assertTrue(PeriodPlanner.isNightMode(at(taipei, 2026, 11, 29, 18, 0), taipei))
        assertTrue(PeriodPlanner.isNightMode(at(taipei, 2026, 11, 29, 23, 59), taipei))
        assertFalse(PeriodPlanner.isNightMode(at(taipei, 2026, 11, 30, 0, 0), taipei))
    }

    @Test fun `day mode order`() {
        val p = PeriodPlanner.plan(at(taipei, 2026, 11, 29, 10, 0), taipei)
        assertEquals(listOf(DayPart.DAYTIME, DayPart.NIGHT, DayPart.MORNING, DayPart.NIGHT), p.map { it.part })
        assertEquals(listOf(0, 0, 1, 1), p.map { it.dayOffset })
    }

    @Test fun `night mode starts with TODAY night never tomorrow night`() {
        val now = at(taipei, 2026, 11, 29, 20, 0)
        val p = PeriodPlanner.plan(now, taipei)
        assertEquals(listOf(DayPart.NIGHT, DayPart.DAYTIME, DayPart.NIGHT, DayPart.MORNING), p.map { it.part })
        assertEquals(listOf(0, 1, 1, 2), p.map { it.dayOffset })
        assertEquals(at(taipei, 2026, 11, 29, 18, 0), p[0].startMs)
        assertEquals(at(taipei, 2026, 11, 30, 6, 0), p[0].endMs)
    }

    @Test fun `windows never overlap (right-open)`() {
        listOf(10, 20).forEach { h ->
            val p = PeriodPlanner.plan(at(taipei, 2026, 11, 29, h, 0), taipei).sortedBy { it.startMs }
            p.zipWithNext().forEach { (a, b) -> assertTrue(b.startMs >= a.endMs) }
        }
    }

    @Test fun `uses the location zone not the phone zone`() {
        val instant = Instant.parse("2026-11-28T10:30:00Z").toEpochMilli()
        assertTrue(PeriodPlanner.isNightMode(instant, taipei))   // 18:30 in Taipei
        assertFalse(PeriodPlanner.isNightMode(instant, ny))      // 05:30 in New York
    }

    @Test fun `DST spring forward makes the night window 11 hours`() {
        val p = PeriodPlanner.plan(at(ny, 2026, 3, 7, 20, 0), ny)
        assertEquals(Duration.ofHours(11), Duration.ofMillis(p[0].endMs - p[0].startMs))
    }

    @Test fun `DST fall back makes the night window 13 hours`() {
        val p = PeriodPlanner.plan(at(ny, 2026, 10, 31, 20, 0), ny)
        assertEquals(Duration.ofHours(13), Duration.ofMillis(p[0].endMs - p[0].startMs))
    }

    @Test fun `crossing midnight at the location rolls the date`() {
        val before = PeriodPlanner.plan(at(taipei, 2026, 11, 29, 23, 59), taipei)
        val after = PeriodPlanner.plan(at(taipei, 2026, 11, 30, 0, 0), taipei)
        assertEquals(DayPart.NIGHT, before[0].part)
        assertEquals(DayPart.DAYTIME, after[0].part)
        assertEquals(at(taipei, 2026, 11, 30, 6, 0), after[0].startMs)
    }
}
