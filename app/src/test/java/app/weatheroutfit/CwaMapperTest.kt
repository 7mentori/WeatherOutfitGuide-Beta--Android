package app.weatheroutfit

import app.weatheroutfit.data.remote.cwa.CwaMapper
import app.weatheroutfit.data.remote.cwa.CwaResponseDto
import app.weatheroutfit.domain.model.CompassDirection
import app.weatheroutfit.domain.model.UvKind
import app.weatheroutfit.domain.model.WeatherCondition
import app.weatheroutfit.domain.model.WeatherSource
import java.time.Instant
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * IMPORTANT: the JSON below is a SYNTHETIC sample written from the key names in CWA's official product document
 * (368 township forecast, revised 2026/01/06). It was NOT captured from the live API (no API key / no network was
 * available while developing), so these tests prove the mapping logic, not the live response shape.
 */
class CwaMapperTest {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true; explicitNulls = false }

    private fun el(name: String, vararg times: String) =
        """{"ElementName":"$name","Time":[${times.joinToString(",")}]}"""
    private fun instant(t: String, v: String) = """{"DataTime":"$t","ElementValue":[$v]}"""
    private fun span(s: String, e: String, v: String) = """{"StartTime":"$s","EndTime":"$e","ElementValue":[$v]}"""
    private fun loc(vararg elements: String) = """
        {"success":"true","records":{"Locations":[{"LocationsName":"臺北市","Location":[
          {"LocationName":"中正區","Geocode":"63000010","Latitude":"25.03","Longitude":"121.52",
           "WeatherElement":[${elements.joinToString(",")}]}]}]}}""".trimIndent()

    private val threeDay = loc(
        el("溫度", instant("2026-11-29T06:00:00+08:00", """{"Temperature":"18"}"""), instant("2026-11-29T09:00:00+08:00", """{"Temperature":"21"}"""),
            instant("2026-11-29T12:00:00+08:00", """{"Temperature":"24"}""")),
        el("體感溫度", instant("2026-11-29T06:00:00+08:00", """{"ApparentTemperature":"17"}"""), instant("2026-11-29T09:00:00+08:00", """{"ApparentTemperature":"-"}""")),
        el("3小時降雨機率",
            span("2026-11-29T06:00:00+08:00", "2026-11-29T09:00:00+08:00", """{"ProbabilityOfPrecipitation":"70"}"""),
            span("2026-11-29T09:00:00+08:00", "2026-11-29T12:00:00+08:00", """{"ProbabilityOfPrecipitation":"-"}""")),
        el("天氣現象",
            span("2026-11-29T06:00:00+08:00", "2026-11-29T09:00:00+08:00", """{"Weather":"多雲短暫雨","WeatherCode":"09"}"""),
            span("2026-11-29T09:00:00+08:00", "2026-11-29T12:00:00+08:00", """{"Weather":"多雲時晴","WeatherCode":"03"}""")),
        el("風速", instant("2026-11-29T06:00:00+08:00", """{"WindSpeed":"3","BeaufortScale":"2"}""")),
        el("風向", instant("2026-11-29T06:00:00+08:00", """{"WindDirection":"東北風"}"""))
    )

    private val week = loc(
        el("最高溫度", span("2026-11-29T06:00:00+08:00", "2026-11-29T18:00:00+08:00", """{"MaxTemperature":"26"}"""),
            span("2026-11-29T18:00:00+08:00", "2026-11-30T06:00:00+08:00", """{"MaxTemperature":"21"}""")),
        el("最低溫度", span("2026-11-29T06:00:00+08:00", "2026-11-29T18:00:00+08:00", """{"MinTemperature":"19"}"""),
            span("2026-11-29T18:00:00+08:00", "2026-11-30T06:00:00+08:00", """{"MinTemperature":"17"}""")),
        el("12小時降雨機率", span("2026-11-29T06:00:00+08:00", "2026-11-29T18:00:00+08:00", """{"ProbabilityOfPrecipitation":"-"}"""),
            span("2026-11-29T18:00:00+08:00", "2026-11-30T06:00:00+08:00", """{"ProbabilityOfPrecipitation":"-"}""")),
        el("紫外線指數", span("2026-11-29T06:00:00+08:00", "2026-11-29T18:00:00+08:00", """{"UVIndex":"7","UVExposureLevel":"高量級"}"""),
            span("2026-11-29T18:00:00+08:00", "2026-11-30T06:00:00+08:00", """{"UVIndex":"-","UVExposureLevel":"-"}""")),
        el("天氣現象", span("2026-11-29T06:00:00+08:00", "2026-11-29T18:00:00+08:00", """{"Weather":"晴時多雲","WeatherCode":"02"}"""),
            span("2026-11-29T18:00:00+08:00", "2026-11-30T06:00:00+08:00", """{"Weather":"多雲","WeatherCode":"04"}"""))
    )

    private fun snapshot(withWeek: Boolean = true): app.weatheroutfit.domain.model.WeatherSnapshot {
        val t = CwaMapper.pickLocation(json.decodeFromString<CwaResponseDto>(threeDay), "中正區")!!
        val w = if (withWeek) CwaMapper.pickLocation(json.decodeFromString<CwaResponseDto>(week), "中正區") else null
        return CwaMapper.buildSnapshot("loc1", t, w, Instant.parse("2026-11-28T22:30:00Z").toEpochMilli())
    }

    @Test fun `three-hour slots are built from the interval entries`() {
        val s = snapshot().slots
        assertEquals(2, s.size)
        assertEquals(Instant.parse("2026-11-28T22:00:00Z").toEpochMilli(), s[0].startMs)
        assertEquals(3 * Fx.HOUR, s[0].endMs - s[0].startMs)
    }

    @Test fun `values are mapped and missing markers become null not zero`() {
        val s = snapshot().slots
        assertEquals(18.0, s[0].tempMinC!!, 0.0)
        assertEquals(17.0, s[0].apparentMinC!!, 0.0)
        assertEquals(70, s[0].popPercent)
        assertNull(s[1].popPercent)          // "-" => null, never 0
        assertNull(s[1].apparentMinC)        // "-" => null
        assertEquals(CompassDirection.NE, s[0].windDirection)
    }

    @Test fun `CWA has no quantitative rain so precipMm is always null`() {
        val snap = snapshot()
        assertTrue(snap.slots.all { it.precipMm == null })
        assertEquals(false, snap.capabilities.hasQuantitativePrecip)
        assertEquals(WeatherSource.CWA, snap.source)
        assertEquals("Asia/Taipei", snap.zoneId)
    }

    @Test fun `weather text is converted to the unified condition`() {
        val s = snapshot().slots
        assertEquals(WeatherCondition.SHOWERS, s[0].condition)
        assertEquals(WeatherCondition.PARTLY_CLOUDY, s[1].condition)
    }

    @Test fun `daily uses 12-hour max min and keeps missing pop as null`() {
        val d = snapshot().daily
        assertEquals(1, d.size)
        assertEquals("2026-11-29", d[0].dateIso)
        assertEquals(26.0, d[0].highC!!, 0.0)
        assertEquals(17.0, d[0].lowC!!, 0.0)
        assertNull(d[0].popPercent)
        assertEquals(WeatherCondition.MOSTLY_CLEAR, d[0].condition)
    }

    @Test fun `UV is a daytime window peak attached only inside the window`() {
        val snap = snapshot()
        assertEquals(UvKind.WINDOW_PEAK, snap.capabilities.uvKind)
        assertTrue(snap.slots.all { it.uvIndex == 7.0 })   // both slots lie in 06:00-18:00
    }

    @Test fun `without the week dataset there is simply no UV and no daily data`() {
        val snap = snapshot(withWeek = false)
        assertEquals(UvKind.NONE, snap.capabilities.uvKind)
        assertTrue(snap.daily.isEmpty())
    }

    @Test fun `classification of CWA weather text`() {
        val c = CwaMapper::classify
        assertEquals(WeatherCondition.CLEAR, c("晴天", null))
        assertEquals(WeatherCondition.MOSTLY_CLEAR, c("晴時多雲", null))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, c("多雲時晴", null))
        assertEquals(WeatherCondition.CLOUDY, c("多雲", null))
        assertEquals(WeatherCondition.OVERCAST, c("陰天", null))
        assertEquals(WeatherCondition.SHOWERS, c("陰短暫雨", null))
        assertEquals(WeatherCondition.RAIN, c("陰有雨", null))
        assertEquals(WeatherCondition.THUNDERSTORM, c("午後短暫雷陣雨", null))
        assertEquals(WeatherCondition.FOG, c("多雲有霧", null))
        assertEquals(WeatherCondition.SNOW, c("陰有雪", null))
        assertEquals(WeatherCondition.CLEAR, c(null, "01"))
        assertEquals(WeatherCondition.UNKNOWN, c(null, null))
    }

    @Test fun `timestamps keep their offset`() {
        assertEquals(Instant.parse("2026-11-29T10:00:00Z").toEpochMilli(), CwaMapper.parseTimeMs("2026-11-29T18:00:00+08:00"))
        assertNotNull(CwaMapper.parseTimeMs("2026-11-29 18:00:00"))
        assertNull(CwaMapper.parseTimeMs("garbage"))
    }
}
