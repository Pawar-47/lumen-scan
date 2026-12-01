package com.lumenscan.app.imaging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Executable evidence for the exposure fix (IMG-003, IMG-007, IMG-017).
 *
 * These run on plain `IntArray`s because the curve maths is deliberately free of `android.graphics`:
 * the bug being fixed ("auto correction over-exposes and burns colour") is a tone-mapping bug, and a
 * tone mapping can be checked exactly without a phone.
 */
class ToneCurveTest {

    /** A flat histogram over the whole range: the simplest well-exposed photo. */
    private fun gradient(): IntArray = IntArray(2560) { it % 256 }

    @Test
    fun `curve never runs backwards`() {
        val curve = ToneCurve.auto(gradient())
        for (value in 1..255) {
            assertTrue(
                "curve[$value]=${curve[value]} is darker than curve[${value - 1}]=${curve[value - 1]}",
                curve[value] >= curve[value - 1]
            )
        }
    }

    @Test
    fun `highlights keep separation instead of clipping to white`() {
        val curve = ToneCurve.auto(gradient())

        // Mid and high tones must stay distinct and ordered...
        assertTrue("200 should stay below 230", curve[200] < curve[230])
        assertTrue("230 should stay below 250", curve[230] < curve[250])
        // ...and the shoulder must not push them to pure white.
        assertTrue("230 was burnt to ${curve[230]}", curve[230] < 250)
        // Paper white is still reachable.
        assertEquals(255, curve[255])
    }

    @Test
    fun `almost nothing is clipped to pure white`() {
        val curve = ToneCurve.auto(gradient())
        val clipped = (0..255).count { curve[it] == 255 }
        assertTrue("$clipped of 256 tones clip to white", clipped <= 6)
    }

    @Test
    fun `document mode whitens paper and darkens ink`() {
        // 85 % paper at 232, 15 % ink at 44 — a printed page filling the frame.
        val luma = IntArray(1000) { if (it % 100 < 15) 44 else 232 }
        val curve = ToneCurve.document(luma)

        assertTrue("ink at 44 mapped to ${curve[44]}", curve[44] <= 20)
        assertTrue("paper at 232 mapped to ${curve[232]}", curve[232] >= 240)
    }

    @Test
    fun `a flat plane is left untouched`() {
        val flat = IntArray(400) { 128 }
        val curve = ToneCurve.auto(flat)
        for (value in 0..255) assertEquals(value, curve[value])
    }

    @Test
    fun `deep shadows still reach black`() {
        val curve = ToneCurve.auto(gradient())
        assertTrue("black point mapped to ${curve[0]}", curve[0] <= 4)
        assertTrue("shadow at 20 mapped to ${curve[20]}", curve[20] < 40)
    }
}
