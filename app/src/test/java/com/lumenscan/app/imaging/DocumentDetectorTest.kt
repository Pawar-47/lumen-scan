package com.lumenscan.app.imaging

import com.lumenscan.app.imaging.geometry.DocumentQuad
import com.lumenscan.app.imaging.geometry.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Executable evidence for SCN-006 … SCN-009 and TEST-003.
 *
 * The fixtures are synthetic luminance planes — a bright page rasterised onto a dark desk at known
 * corners — so the expected answer is exact rather than eyeballed. This is the part of the scanner
 * that used to be untestable because it needed a camera; the detection maths no longer does.
 */
class DocumentDetectorTest {

    @Test
    fun `axis aligned page is found with accurate corners`() {
        val expected = DocumentQuad(
            topLeft = Vec2(0.15f, 0.10f),
            topRight = Vec2(0.85f, 0.10f),
            bottomRight = Vec2(0.85f, 0.90f),
            bottomLeft = Vec2(0.15f, 0.90f)
        )
        val frame = render(width = 320, height = 240, quad = expected, background = 40, paper = 225)

        val detected = DocumentDetector.detectQuad(frame, 320, 240)

        assertNotNull("A clean page on a dark desk must be detected", detected)
        assertTrue(
            "Corner error ${DocumentDetector.cornerError(expected, detected!!)} exceeds 0.03",
            DocumentDetector.cornerError(expected, detected) < 0.03f
        )
        assertTrue(detected.isConvex())
    }

    @Test
    fun `tilted page is found - the case a projection profile cannot do`() {
        val expected = DocumentQuad(
            topLeft = Vec2(0.22f, 0.16f),
            topRight = Vec2(0.82f, 0.26f),
            bottomRight = Vec2(0.72f, 0.88f),
            bottomLeft = Vec2(0.14f, 0.79f)
        )
        val frame = render(width = 320, height = 400, quad = expected, background = 35, paper = 230)

        val detected = DocumentDetector.detectQuad(frame, 320, 400)

        assertNotNull("A rotated page must still be found", detected)
        assertTrue(
            "Corner error ${DocumentDetector.cornerError(expected, detected!!)} exceeds 0.05",
            DocumentDetector.cornerError(expected, detected) < 0.05f
        )
        // The outline must be a real quadrilateral, not an axis-aligned box.
        val tilt = detected.topRight.y - detected.topLeft.y
        assertTrue("The top edge should be tilted, was $tilt", abs(tilt) > 0.03f)
    }

    @Test
    fun `text inside the page does not break the outline`() {
        val expected = DocumentQuad(
            topLeft = Vec2(0.12f, 0.12f),
            topRight = Vec2(0.88f, 0.12f),
            bottomRight = Vec2(0.88f, 0.88f),
            bottomLeft = Vec2(0.12f, 0.88f)
        )
        val frame = render(width = 300, height = 300, quad = expected, background = 30, paper = 235)
        // Twelve dark text bands inside the paper, like a printed page.
        for (band in 0 until 12) {
            val y = (0.18f + band * 0.05f) * 300
            for (row in y.toInt() until (y + 4).toInt()) {
                for (x in (0.18f * 300).toInt() until (0.80f * 300).toInt()) {
                    if ((x / 3) % 2 == 0) frame[row * 300 + x] = 20
                }
            }
        }

        val detected = DocumentDetector.detectQuad(frame, 300, 300)

        assertNotNull("Printed text must not hide the page", detected)
        assertTrue(DocumentDetector.cornerError(expected, detected!!) < 0.05f)
    }

    @Test
    fun `a page in shadow is still found`() {
        val expected = DocumentQuad(
            topLeft = Vec2(0.16f, 0.14f),
            topRight = Vec2(0.84f, 0.14f),
            bottomRight = Vec2(0.84f, 0.86f),
            bottomLeft = Vec2(0.16f, 0.86f)
        )
        val frame = render(width = 300, height = 300, quad = expected, background = 45, paper = 210)
        // Right half of the paper falls to 108, barely above the desk at 45.
        for (y in 0 until 300) {
            for (x in 150 until 300) {
                val index = y * 300 + x
                if (frame[index] > 100) frame[index] = (frame[index] * 0.48f).toInt()
            }
        }

        val detected = DocumentDetector.detectQuad(frame, 300, 300)

        assertNotNull("A half-shadowed page must still be detected", detected)
        assertTrue(DocumentDetector.cornerError(expected, detected!!) < 0.08f)
    }

    @Test
    fun `an empty frame returns nothing rather than a guess`() {
        val flat = IntArray(200 * 200) { 128 }
        assertNull(DocumentDetector.detectQuad(flat, 200, 200))

        val dark = IntArray(200 * 200) { 12 }
        assertNull(DocumentDetector.detectQuad(dark, 200, 200))
    }

    @Test
    fun `a speck of paper is rejected`() {
        val frame = IntArray(200 * 200) { 30 }
        for (y in 90 until 130) for (x in 90 until 130) frame[y * 200 + x] = 220

        val detected = DocumentDetector.detectQuad(frame, 200, 200)

        // 1600 px of 40 000 is 4% of the frame — far too small to be the document being scanned.
        assertNull("A 4% blob must not become the crop", detected)
    }

    @Test
    fun `otsu splits a two tone plane in the middle`() {
        val plane = IntArray(1000) { if (it < 500) 20 else 220 }
        val threshold = DocumentDetector.otsuThreshold(plane, 100, 10)
        assertEquals(true, threshold in 20..219)
    }

    @Test
    fun `a page inside the frame is not reported as clipped`() {
        val page = DocumentQuad(
            Vec2(0.18f, 0.14f), Vec2(0.84f, 0.16f), Vec2(0.82f, 0.86f), Vec2(0.16f, 0.84f)
        )
        val frame = render(width = 320, height = 400, quad = page, background = 38, paper = 226)

        val detection = DocumentDetector.detect(frame, 320, 400)

        assertNotNull(detection)
        assertEquals(false, detection!!.clipped)
    }

    @Test
    fun `a page cut off by the frame is flagged so auto capture waits`() {
        // Half a sheet: the outline runs off the left and bottom edges of the viewfinder.
        val page = DocumentQuad(
            Vec2(0f, 0.18f), Vec2(0.62f, 0.18f), Vec2(0.62f, 1f), Vec2(0f, 1f)
        )
        val frame = render(width = 320, height = 400, quad = page, background = 36, paper = 228)

        val detection = DocumentDetector.detect(frame, 320, 400)

        assertNotNull("The visible part is still a page outline", detection)
        assertEquals("Touching the border must be reported as clipped", true, detection!!.clipped)
    }

    @Test
    fun `a bright patch with no edges is not treated as a page`() {
        // A gentle vertical gradient with a soft blob: geometry alone would like it, but there is
        // no luminance step anywhere, so it cannot be paper on a desk.
        val frame = IntArray(240 * 240) { index ->
            val y = index / 240
            150 + (y * 60 / 240)
        }
        assertNull(DocumentDetector.detectQuad(frame, 240, 240))
    }

    @Test
    fun `coverage uses the real polygon area`() {
        val half = DocumentQuad(
            Vec2(0f, 0f), Vec2(1f, 0f), Vec2(1f, 0.5f), Vec2(0f, 0.5f)
        )
        assertEquals(0.5f, DocumentDetector.coverageOf(half), 0.001f)
        assertTrue(DocumentDetector.coverageOf(null) == 0f)
    }

    /** Rasterises a solid convex quad: paper inside, background outside. */
    private fun render(width: Int, height: Int, quad: DocumentQuad, background: Int, paper: Int): IntArray {
        val frame = IntArray(width * height)
        val corners = quad.corners
        for (y in 0 until height) {
            val py = (y + 0.5f) / height
            for (x in 0 until width) {
                val px = (x + 0.5f) / width
                var inside = true
                var sign = 0
                for (i in 0 until 4) {
                    val a = corners[i]
                    val b = corners[(i + 1) % 4]
                    val cross = (b.x - a.x) * (py - a.y) - (b.y - a.y) * (px - a.x)
                    val current = if (cross >= 0f) 1 else -1
                    if (sign == 0) sign = current else if (current != sign) {
                        inside = false
                        break
                    }
                }
                frame[y * width + x] = if (inside) paper else background
            }
        }
        return frame
    }
}
