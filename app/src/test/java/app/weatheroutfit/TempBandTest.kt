package app.weatheroutfit

import app.weatheroutfit.domain.outfit.TempBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bands are right-closed intervals on the PERSONAL temperature (rule engine doc section 9). */
class TempBandTest {
    @Test fun `every boundary belongs to the lower band`() {
        val cases = listOf(
            -30.0 to TempBand.EXTREME_COLD, 8.0 to TempBand.EXTREME_COLD, 8.01 to TempBand.COLD,
            12.0 to TempBand.COLD, 12.01 to TempBand.CHILLY, 16.0 to TempBand.CHILLY, 16.01 to TempBand.COOL,
            20.0 to TempBand.COOL, 20.01 to TempBand.COMFORT, 24.0 to TempBand.COMFORT, 24.01 to TempBand.WARM,
            28.0 to TempBand.WARM, 28.01 to TempBand.HOT, 32.0 to TempBand.HOT, 32.01 to TempBand.SCORCHING,
            50.0 to TempBand.SCORCHING
        )
        cases.forEach { (t, band) -> assertEquals("t=$t", band, TempBand.fromPersonal(t)) }
    }

    @Test fun `no gaps - sweep is total and monotonic`() {
        var prev = TempBand.fromPersonal(-40.0).ordinal
        var t = -40.0
        while (t <= 60.0) {
            val o = TempBand.fromPersonal(t).ordinal
            assertTrue("went backwards at $t", o >= prev)
            prev = o
            t += 0.01
        }
    }

    @Test fun `eight bands`() = assertEquals(8, TempBand.entries.size)
}
