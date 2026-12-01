package com.lumenscan.app.imaging.enhance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Evidence for the staged enhancement pipeline (IMG-003, IMG-007, IMG-017, IMG-021, TEST-034).
 *
 * These tests use synthetic pages so the expected result is known arithmetically: a gradient is a
 * stand-in for a shadow, a step is a stand-in for ink on paper, and a single bright pixel is sensor
 * noise. They prove the operators do what the pipeline doc says they do — they cannot prove how a
 * real photograph looks, which stays a device test.
 */
class GrayOpsTest {

    private fun plane(width: Int, height: Int, value: (Int, Int) -> Int): IntArray {
        val out = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) out[y * width + x] = value(x, y).coerceIn(0, 255)
        }
        return out
    }

    @Test
    fun boxBlurLeavesAConstantPlaneAlone() {
        val blurred = GrayOps.boxBlur(IntArray(64 * 48) { 120 }, 64, 48, 5)
        assertTrue(blurred.all { it == 120 })
    }

    @Test
    fun flattenEqualisesAShadowAcrossThePage() {
        val width = 1600
        val height = 800
        // Paper lit from the left: about 70 at the shadowed edge, 200 at the lit edge.
        fun paper(x: Int) = 70 + x * 130 / (width - 1)
        // Two stripes of "ink" 60 levels below the paper: one near each end of the shadow.
        val luma = plane(width, height) { x, _ ->
            val base = paper(x)
            if (x in 195..205 || x in 1395..1405) base - 60 else base
        }

        val flattened = GrayOps.flatten(luma, GrayOps.illumination(luma, width, height), 1f)

        val leftPaper = flattened[400 * width + 40]
        val rightPaper = flattened[400 * width + 1560]
        val leftInk = flattened[400 * width + 200]
        val rightInk = flattened[400 * width + 1400]

        // Before: paper spans 70…200. After: both ends read as the same paper white.
        assertTrue("shadowed paper was $leftPaper, lit paper was $rightPaper", kotlin.math.abs(leftPaper - rightPaper) <= 20)
        // And the ink stays clearly below the paper at both ends of the shadow.
        assertTrue("ink under the shadow was $leftInk (paper $leftPaper)", leftInk < leftPaper - 30)
        assertTrue("ink in the light was $rightInk (paper $rightPaper)", rightInk < rightPaper - 30)
    }

    @Test
    fun flattenWithZeroStrengthChangesNothing() {
        val luma = plane(40, 30) { x, y -> (x * 3 + y * 2) % 256 }
        val out = GrayOps.flatten(luma, GrayOps.illumination(luma, 40, 30), 0f)
        assertTrue(luma.contentEquals(out))
    }

    @Test
    fun claheKeepsAUniformPageUniform() {
        val out = GrayOps.clahe(IntArray(120 * 90) { 176 }, 120, 90)
        val first = out.first()
        assertTrue("uniform page became uneven", out.all { it == first })
    }

    @Test
    fun claheExpandsALowContrastRamp() {
        val width = 160
        val height = 100
        // A ramp spanning only 60 levels: the whole page is faint.
        val luma = plane(width, height) { x, _ -> 100 + x * 60 / (width - 1) }
        // A clip limit high enough that no bin is clipped isolates the equalisation itself.
        val out = GrayOps.clahe(luma, width, height, tiles = 2, clipLimit = 20f)
        val left = out[50 * width + 10]
        val right = out[50 * width + 150]
        assertTrue("ramp was not expanded: $left / $right", right - left >= 100)
    }

    @Test
    fun denoiseRemovesAnIsolatedSpeckButKeepsTheEdge() {
        val width = 40
        val height = 40
        val luma = plane(width, height) { x, _ -> if (x < 20) 60 else 200 }
        luma[20 * width + 10] = 80 // a single wrong pixel, inside the noise tolerance

        val out = GrayOps.denoise(luma, width, height, 0.5f)

        assertTrue("speck survived: ${out[20 * width + 10]}", out[20 * width + 10] < 70)
        // The paper-to-ink step must not be smoothed away.
        assertEquals(60, out[20 * width + 18])
        assertEquals(200, out[20 * width + 21])
    }

    @Test
    fun unsharpRestoresEdgeContrast() {
        val width = 30
        val height = 12
        val luma = plane(width, height) { x, _ -> if (x < 15) 100 else 200 }
        val out = GrayOps.unsharp(luma, width, height, 0.6f)
        assertTrue("no dark side", out[6 * width + 14] < 100)
        assertTrue("no bright side", out[6 * width + 15] > 200)
    }

    @Test
    fun sauvolaBinarisesTextUnderUnevenLight() {
        val width = 200
        val height = 100
        // Paper from 85 to 205 across the frame; a block of ink in the middle.
        val luma = plane(width, height) { x, y ->
            val paper = 85 + x * 120 / (width - 1)
            if (x in 90..110 && y in 30..70) paper - 70 else paper
        }

        val binary = GrayOps.sauvola(luma, width, height, 21)

        assertEquals("shadowed paper was not white", 255, binary[50 * width + 5])
        assertEquals("lit paper was not white", 255, binary[50 * width + 194])
        assertEquals("ink under shadow was not black", 0, binary[50 * width + 100])
        assertTrue("output was not binary", binary.all { it == 0 || it == 255 })
    }

    @Test
    fun despeckleRemovesASingleStrayPixel() {
        val width = 20
        val height = 20
        val binary = IntArray(width * height) { 255 }
        binary[7 * width + 7] = 0
        val out = GrayOps.despeckle(binary, width, height)
        assertEquals(255, out[7 * width + 7])
    }

    @Test
    fun blackAndWhitePresetProducesOnlyBlackAndWhite() {
        val width = 120
        val height = 80
        val pixels = IntArray(width * height) { index ->
            val x = index % width
            val y = index / width
            val paper = 90 + x * 110 / (width - 1)
            val ink = x in 40..70 && y in 20..60
            val v = (if (ink) paper - 80 else paper).coerceIn(0, 255)
            (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }

        val out = EnhancementPipeline.apply(
            pixels,
            width,
            height,
            EnhancementOptions.HIGH_CONTRAST_BW
        )

        val values = out.map { it and 0xFF }.toSet()
        assertTrue("greys survived: $values", values.all { it == 0 || it == 255 })
    }

    @Test
    fun grayscalePresetNeverEmitsColour() {
        val pixels = IntArray(60 * 40) { index ->
            val x = index % 60
            val y = index / 60
            val r = (60 + x * 2).coerceAtMost(255)
            val g = (40 + y * 3).coerceAtMost(255)
            val b = 90
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }

        val out = EnhancementPipeline.apply(pixels, 60, 40, EnhancementOptions.GRAYSCALE)

        assertTrue(
            "grayscale preset kept colour",
            out.all { val p = it; ((p shr 16) and 0xFF) == ((p shr 8) and 0xFF) }
        )
    }

    @Test
    fun cleanDocumentPresetPreservesHueOnAColouredStamp() {
        val width = 60
        val height = 40
        // White paper with a red stamp: the red channel must stay dominant.
        val pixels = IntArray(width * height) { index ->
            val x = index % width
            val y = index / width
            val stamp = x in 20..35 && y in 12..28
            val r = if (stamp) 190 else 235
            val g = if (stamp) 40 else 235
            val b = if (stamp) 40 else 235
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }

        val out = EnhancementPipeline.apply(pixels, width, height, EnhancementOptions.CLEAN_DOCUMENT)

        val stamp = out[20 * width + 27]
        val red = (stamp shr 16) and 0xFF
        val green = (stamp shr 8) and 0xFF
        val blue = stamp and 0xFF
        assertTrue("stamp lost its colour: r=$red g=$green b=$blue", red > green + 40 && red > blue + 40)
    }

    @Test
    fun originalPresetIsAnIdentityOnPixels() {
        val pixels = IntArray(30 * 20) { index ->
            val v = (index * 7) % 256
            (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        val out = EnhancementPipeline.apply(pixels, 30, 20, EnhancementOptions.ORIGINAL)
        assertTrue(pixels.contentEquals(out))
    }
}
