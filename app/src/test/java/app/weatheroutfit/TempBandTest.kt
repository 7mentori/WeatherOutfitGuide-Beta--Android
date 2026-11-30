package app.weatheroutfit

import app.weatheroutfit.domain.outfit.TempBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TempBandTest {
    @Test fun `8_0 is extreme cold and 8_01 is not`() {
        assertEquals(TempBand.EXTREME_COLD, TempBand.fromApparent(8.0))
        assertEquals(TempBand.B09_11, TempBand.fromApparent(8.01))
    }

    @Test fun `26_5 belongs to 27-29`() {
        assertEquals(TempBand.B24_26, TempBand.fromApparent(26.49))
        assertEquals(TempBand.B27_29, TempBand.fromApparent(26.5))
    }

    @Test fun `every documented boundary`() {
        val cases = listOf(
            -30.0 to TempBand.EXTREME_COLD, 8.0 to TempBand.EXTREME_COLD, 11.49 to TempBand.B09_11,
            11.5 to TempBand.B12_14, 14.49 to TempBand.B12_14, 14.5 to TempBand.B15_17,
            17.49 to TempBand.B15_17, 17.5 to TempBand.B18_20, 20.49 to TempBand.B18_20,
            20.5 to TempBand.B21_23, 23.49 to TempBand.B21_23, 23.5 to TempBand.B24_26,
            29.49 to TempBand.B27_29, 29.5 to TempBand.B30_PLUS, 45.0 to TempBand.B30_PLUS
        )
        cases.forEach { (t, band) -> assertEquals("t=$t", band, TempBand.fromApparent(t)) }
    }

    @Test fun `no gaps - sweep is total and monotonic`() {
        var prev = TempBand.fromApparent(-40.0).ordinal
        var t = -40.0
        while (t <= 60.0) {
            val o = TempBand.fromApparent(t).ordinal
            assertTrue("went backwards at $t", o >= prev)
            prev = o
            t += 0.01
        }
    }
}
