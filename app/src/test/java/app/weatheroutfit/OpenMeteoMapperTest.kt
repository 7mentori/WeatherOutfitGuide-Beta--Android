package app.weatheroutfit

import app.weatheroutfit.data.remote.openmeteo.OpenMeteoMapper
import app.weatheroutfit.data.remote.openmeteo.OpenMeteoResponseDto
import app.weatheroutfit.domain.model.CompassDirection
import app.weatheroutfit.domain.model.UvKind
import app.weatheroutfit.domain.model.WeatherCondition
import app.weatheroutfit.domain.model.WeatherError
import java.time.Instant
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Synthetic sample written from the documented Open-Meteo variable names (not a captured live response). */
class OpenMeteoMapperTest {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true; explicitNulls = false }
    private val t0 = Instant.parse("2026-11-28T16:00:00Z").epochSecond // 2026-11-29 00:00 in Taipei

    private fun sample(uv: String = "[0.0, 0.5, null]") = json.decodeFromString<OpenMeteoResponseDto>(
        """{"latitude":25.04,"longitude":121.5,"utc_offset_seconds":28800,"timezone":"Asia/Taipei",
        "current":{"time":$t0,"temperature_2m":19.5,"apparent_temperature":18.0,"weather_code":3,"wind_speed_10m":4.2,"relative_humidity_2m":80},
        "hourly":{"time":[$t0,${t0 + 3600},${t0 + 7200}],
          "temperature_2m":[18.0,19.0,null],"apparent_temperature":[16.0,17.5,18.0],
          "relative_humidity_2m":[80,78,75],"precipitation_probability":[10,40,90],
          "precipitation":[0.0,1.2,3.4],"weather_code":[3,61,95],
          "wind_speed_10m":[3.0,4.0,5.0],"wind_gusts_10m":[6.0,8.0,9.0],"wind_direction_10m":[0,90,225],
          "uv_index":$uv},
        "daily":{"time":[$t0,${t0 + 86400}],"weather_code":[61,3],"temperature_2m_max":[22.0,null],
          "temperature_2m_min":[16.0,15.0],"precipitation_probability_max":[80,null]}}"""
    )

    @Test fun `hourly slots keep unix instants`() {
        val s = OpenMeteoMapper.map(sample(), "x").slots
        assertEquals(3, s.size)
        assertEquals(t0 * 1000, s[0].startMs)
        assertEquals(Fx.HOUR, s[0].endMs - s[0].startMs)
    }

    @Test fun `precipitation and probability describe the PRECEDING hour so they shift by one slot`() {
        val s = OpenMeteoMapper.map(sample(), "x").slots
        assertEquals(1.2, s[0].precipMm!!, 1e-9)   // value stored at index 1 covers slot 0
        assertEquals(40, s[0].popPercent)
        assertEquals(3.4, s[1].precipMm!!, 1e-9)
        assertNull(s[2].precipMm)                  // no following value => unknown, not 0
    }

    @Test fun `nulls stay null`() {
        val s = OpenMeteoMapper.map(sample(), "x").slots
        assertNull(s[2].tempMinC)
        assertNull(s[2].uvIndex)
    }

    @Test fun `daily date is formatted with utc_offset_seconds and missing values stay null`() {
        val d = OpenMeteoMapper.map(sample(), "x").daily
        assertEquals("2026-11-29", d[0].dateIso)
        assertEquals("2026-11-30", d[1].dateIso)
        assertNull(d[1].highC); assertNull(d[1].popPercent)
        assertEquals(80, d[0].popPercent)
    }

    @Test fun `wmo codes and compass`() {
        val s = OpenMeteoMapper.map(sample(), "x").slots
        assertEquals(WeatherCondition.OVERCAST, s[0].condition)
        assertEquals(WeatherCondition.RAIN, s[1].condition)
        assertEquals(WeatherCondition.THUNDERSTORM, s[2].condition)
        assertEquals(CompassDirection.N, s[0].windDirection)
        assertEquals(CompassDirection.E, s[1].windDirection)
        assertEquals(CompassDirection.SW, s[2].windDirection)
        assertEquals(WeatherCondition.HEAVY_RAIN, OpenMeteoMapper.condition(65))
        assertEquals(WeatherCondition.UNKNOWN, OpenMeteoMapper.condition(null))
    }

    @Test fun `capabilities and zone`() {
        val snap = OpenMeteoMapper.map(sample(), "x")
        assertEquals(true, snap.capabilities.hasQuantitativePrecip)
        assertEquals(UvKind.HOURLY, snap.capabilities.uvKind)
        assertEquals("Asia/Taipei", snap.zoneId)
        assertEquals(false, snap.current!!.isForecastDerived)
    }

    @Test fun `no uv data means uv kind none`() {
        assertEquals(UvKind.NONE, OpenMeteoMapper.map(sample("[null,null,null]"), "x").capabilities.uvKind)
    }

    @Test fun `api error and empty hourly are errors not empty screens`() {
        assertThrows(WeatherError::class.java) {
            OpenMeteoMapper.map(json.decodeFromString("""{"error":true,"reason":"bad"}"""), "x")
        }
        assertThrows(WeatherError.EmptyData::class.java) {
            OpenMeteoMapper.map(json.decodeFromString("""{"hourly":{"time":[]}}"""), "x")
        }
    }
}
