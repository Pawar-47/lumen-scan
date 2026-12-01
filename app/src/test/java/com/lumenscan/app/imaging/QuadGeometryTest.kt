package com.lumenscan.app.imaging

import com.lumenscan.app.imaging.geometry.DocumentQuad
import com.lumenscan.app.imaging.geometry.QuadGeometry
import com.lumenscan.app.imaging.geometry.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Executable evidence for the outline geometry (SCN-006 … SCN-009). */
class QuadGeometryTest {

    @Test
    fun `convex hull drops interior points and collinear runs`() {
        val points = listOf(
            Vec2(0f, 0f), Vec2(0.5f, 0f), Vec2(1f, 0f),
            Vec2(1f, 0.5f), Vec2(1f, 1f),
            Vec2(0.5f, 1f), Vec2(0f, 1f),
            Vec2(0f, 0.5f),
            Vec2(0.5f, 0.5f) // interior, must vanish
        )

        val hull = QuadGeometry.convexHull(points)

        assertEquals("Collinear edge points collapse into the corner", 4, hull.size)
        assertFalse(hull.contains(Vec2(0.5f, 0.5f)))
    }

    @Test
    fun `hull with staircase noise simplifies to the four dominant corners`() {
        val boundary = ArrayList<Vec2>()
        // A noisy rectangle boundary: three points per side plus sub-pixel jitter.
        for (step in 0..10) {
            val t = step / 10f
            boundary.add(Vec2(t, 0f + if (step % 2 == 0) 0.002f else 0f))
            boundary.add(Vec2(1f - if (step % 2 == 0) 0.002f else 0f, t))
            boundary.add(Vec2(1f - t, 1f - if (step % 2 == 0) 0.002f else 0f))
            boundary.add(Vec2(0f + if (step % 2 == 0) 0.002f else 0f, 1f - t))
        }

        val hull = QuadGeometry.convexHull(boundary)
        val quad = QuadGeometry.simplifyToQuad(hull)

        assertNotNull(quad)
        assertEquals(4, quad!!.size)
        val area = DocumentQuad.ordered(quad)!!.area()
        assertTrue("Simplified area $area should be close to 1", area > 0.95f)
    }

    @Test
    fun `ordering starts at the top left and runs clockwise`() {
        val shuffled = listOf(Vec2(1f, 1f), Vec2(0f, 1f), Vec2(1f, 0f), Vec2(0f, 0f))

        val ordered = DocumentQuad.ordered(shuffled)

        assertNotNull(ordered)
        assertEquals(0f, ordered!!.topLeft.x, 0.001f)
        assertEquals(0f, ordered.topLeft.y, 0.001f)
        assertEquals(1f, ordered.topRight.x, 0.001f)
        assertEquals(1f, ordered.bottomRight.y, 0.001f)
        assertEquals(1f, ordered.bottomLeft.y, 0.001f)
        assertTrue(ordered.isConvex())
    }

    @Test
    fun `a bow tie is not convex`() {
        val bowTie = DocumentQuad(
            topLeft = Vec2(0f, 0f),
            topRight = Vec2(1f, 1f),
            bottomRight = Vec2(1f, 0f),
            bottomLeft = Vec2(0f, 1f)
        )
        assertFalse(bowTie.isConvex())
    }

    @Test
    fun `area is the polygon area not the bounding box`() {
        val diamond = DocumentQuad(
            topLeft = Vec2(0.5f, 0f),
            topRight = Vec2(1f, 0.5f),
            bottomRight = Vec2(0.5f, 1f),
            bottomLeft = Vec2(0f, 0.5f)
        )
        assertEquals(0.5f, diamond.area(), 0.001f)
        assertEquals(90f, diamond.minInteriorAngle(), 0.5f)
        assertEquals(1f, diamond.aspectRatio(), 0.01f)
    }

    @Test
    fun `line fitting and intersection recover a corner`() {
        val horizontal = QuadGeometry.fitLine(listOf(Vec2(0f, 0f), Vec2(0.5f, 0f), Vec2(1f, 0.02f), Vec2(0.2f, 0f)))
        val vertical = QuadGeometry.fitLine(listOf(Vec2(0f, 0f), Vec2(0f, 0.5f), Vec2(0.01f, 1f)))
        assertNotNull(horizontal)
        assertNotNull(vertical)

        val corner = QuadGeometry.intersect(horizontal!!, vertical!!)

        assertNotNull(corner)
        assertEquals(0f, corner!!.x, 0.05f)
        assertEquals(0f, corner.y, 0.05f)
    }

    @Test
    fun `parallel lines have no intersection`() {
        val a = QuadGeometry.fitLine(listOf(Vec2(0f, 0f), Vec2(1f, 0f), Vec2(0.5f, 0f)))
        val b = QuadGeometry.fitLine(listOf(Vec2(0f, 1f), Vec2(1f, 1f), Vec2(0.5f, 1f)))
        assertNull(QuadGeometry.intersect(a!!, b!!))
    }

    @Test
    fun `a quad without four points is rejected`() {
        assertNull(DocumentQuad.ordered(listOf(Vec2(0f, 0f), Vec2(1f, 0f), Vec2(1f, 1f))))
    }
}
