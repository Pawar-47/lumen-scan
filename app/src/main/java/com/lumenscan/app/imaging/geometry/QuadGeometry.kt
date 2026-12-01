package com.lumenscan.app.imaging.geometry

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Pure geometry for document outlines (SCN-006 … SCN-009).
 *
 * Deliberately free of `android.graphics`: this is the part that needs to be provable, so it runs
 * unchanged on the JVM under unit tests. The Android layer only converts to and from `PointF`.
 */
data class Vec2(val x: Float, val y: Float) {

    fun distanceTo(other: Vec2): Float = hypot((x - other.x).toDouble(), (y - other.y).toDouble()).toFloat()
}

/** A document outline in normalised (0..1) image coordinates, clockwise from the top-left corner. */
data class DocumentQuad(
    val topLeft: Vec2,
    val topRight: Vec2,
    val bottomRight: Vec2,
    val bottomLeft: Vec2
) {
    val corners: List<Vec2> get() = listOf(topLeft, topRight, bottomRight, bottomLeft)

    /** Polygon area (shoelace), not the bounding-box area — a tilted page has less of both. */
    fun area(): Float {
        var total = 0f
        val c = corners
        for (i in 0 until 4) {
            val a = c[i]
            val b = c[(i + 1) % 4]
            total += a.x * b.y - b.x * a.y
        }
        return abs(total) / 2f
    }

    fun isConvex(): Boolean {
        val c = corners
        var sign = 0
        for (i in 0 until 4) {
            val a = c[i]
            val b = c[(i + 1) % 4]
            val d = c[(i + 2) % 4]
            val cross = (b.x - a.x) * (d.y - b.y) - (b.y - a.y) * (d.x - b.x)
            if (abs(cross) < 1e-6f) return false
            val current = if (cross > 0f) 1 else -1
            if (sign == 0) sign = current else if (current != sign) return false
        }
        return true
    }

    /** Smallest interior angle in degrees; a sliver has a very small one. */
    fun minInteriorAngle(): Float {
        val c = corners
        var smallest = 180f
        for (i in 0 until 4) {
            val current = c[i]
            val previous = c[(i + 3) % 4]
            val following = c[(i + 1) % 4]
            val ax = previous.x - current.x
            val ay = previous.y - current.y
            val bx = following.x - current.x
            val by = following.y - current.y
            val lenA = hypot(ax.toDouble(), ay.toDouble()).toFloat()
            val lenB = hypot(bx.toDouble(), by.toDouble()).toFloat()
            if (lenA < 1e-4f || lenB < 1e-4f) return 0f
            val cosine = ((ax * bx + ay * by) / (lenA * lenB)).coerceIn(-1f, 1f)
            val degrees = Math.toDegrees(kotlin.math.acos(cosine).toDouble()).toFloat()
            if (degrees < smallest) smallest = degrees
        }
        return smallest
    }

    /** Longest side over shortest side; a page is between about 0.4 and 2.5. */
    fun aspectRatio(): Float {
        val c = corners
        var shortest = Float.MAX_VALUE
        var longest = 0f
        for (i in 0 until 4) {
            val length = c[i].distanceTo(c[(i + 1) % 4])
            if (length < shortest) shortest = length
            if (length > longest) longest = length
        }
        if (shortest < 1e-4f) return Float.MAX_VALUE
        return longest / shortest
    }

    companion object {
        val FULL = DocumentQuad(Vec2(0f, 0f), Vec2(1f, 0f), Vec2(1f, 1f), Vec2(0f, 1f))

        /** Sorts arbitrary points clockwise (screen coordinates) and rotates the list to start at the top-left. */
        fun ordered(points: List<Vec2>): DocumentQuad? {
            if (points.size != 4) return null
            val cx = points.sumOf { it.x.toDouble() }.toFloat() / 4f
            val cy = points.sumOf { it.y.toDouble() }.toFloat() / 4f
            val clockwise = points.sortedBy { atan2((it.y - cy).toDouble(), (it.x - cx).toDouble()) }
            val startIndex = clockwise.indices.minByOrNull { clockwise[it].x + clockwise[it].y } ?: 0
            val rotated = (0 until 4).map { clockwise[(startIndex + it) % 4] }
            return DocumentQuad(rotated[0], rotated[1], rotated[2], rotated[3])
        }
    }
}

/** A line through [origin] along [direction]. */
data class Line(val origin: Vec2, val direction: Vec2)

object QuadGeometry {

    /** Andrew's monotone chain; returns the hull counter-clockwise with no repeated endpoint. */
    fun convexHull(points: List<Vec2>): List<Vec2> {
        if (points.size < 3) return points
        val sorted = points.sortedWith(compareBy({ it.x }, { it.y }))
        val lower = ArrayList<Vec2>(sorted.size)
        for (point in sorted) {
            while (lower.size >= 2 && cross(lower[lower.size - 2], lower[lower.size - 1], point) <= 0f) {
                lower.removeAt(lower.size - 1)
            }
            lower.add(point)
        }
        val upper = ArrayList<Vec2>(sorted.size)
        for (index in sorted.indices.reversed()) {
            val point = sorted[index]
            while (upper.size >= 2 && cross(upper[upper.size - 2], upper[upper.size - 1], point) <= 0f) {
                upper.removeAt(upper.size - 1)
            }
            upper.add(point)
        }
        lower.removeAt(lower.size - 1)
        upper.removeAt(upper.size - 1)
        return lower + upper
    }

    /**
     * Reduces a convex hull to its four dominant corners by repeatedly dropping the vertex whose
     * removal costs the least area (Visvalingam). Collinear boundary points cost nothing, so they go
     * first; what remains are the page corners.
     */
    fun simplifyToQuad(hull: List<Vec2>): List<Vec2>? {
        if (hull.size < 4) return null
        val points = hull.toMutableList()
        while (points.size > 4) {
            var cheapestIndex = 0
            var cheapestCost = Float.MAX_VALUE
            for (index in points.indices) {
                val previous = points[(index + points.size - 1) % points.size]
                val next = points[(index + 1) % points.size]
                val cost = abs(cross(previous, points[index], next))
                if (cost < cheapestCost) {
                    cheapestCost = cost
                    cheapestIndex = index
                }
            }
            points.removeAt(cheapestIndex)
        }
        return points
    }

    /**
     * Snaps the four simplified corners onto lines fitted through the hull points belonging to each
     * side. This is what turns a staircase of mask pixels into an accurate tilted page.
     */
    fun refine(hull: List<Vec2>, corners: List<Vec2>, tolerance: Float): List<Vec2>? {
        if (corners.size != 4 || hull.size < 16) return null
        val lines = ArrayList<Line>(4)
        for (side in 0 until 4) {
            val from = corners[side]
            val to = corners[(side + 1) % 4]
            val assigned = hull.filter { point -> nearestSide(point, corners) == side }
            if (assigned.size < 6) return null
            val line = fitLine(assigned + listOf(from, to)) ?: return null
            lines.add(line)
        }
        val refined = ArrayList<Vec2>(4)
        for (corner in 0 until 4) {
            val intersection = intersect(lines[(corner + 3) % 4], lines[corner]) ?: return null
            if (intersection.distanceTo(corners[corner]) > tolerance) return null
            refined.add(intersection)
        }
        return refined
    }

    fun fitLine(points: List<Vec2>): Line? {
        if (points.size < 3) return null
        var meanX = 0f
        var meanY = 0f
        for (point in points) {
            meanX += point.x
            meanY += point.y
        }
        meanX /= points.size
        meanY /= points.size

        var sxx = 0f
        var sxy = 0f
        var syy = 0f
        for (point in points) {
            val dx = point.x - meanX
            val dy = point.y - meanY
            sxx += dx * dx
            sxy += dx * dy
            syy += dy * dy
        }
        if (sxx + syy < 1e-6f) return null
        val theta = 0.5f * atan2(2f * sxy, sxx - syy)
        return Line(Vec2(meanX, meanY), Vec2(cos(theta), sin(theta)))
    }

    fun intersect(a: Line, b: Line): Vec2? {
        val denominator = a.direction.x * b.direction.y - a.direction.y * b.direction.x
        if (abs(denominator) < 1e-6f) return null
        val dx = b.origin.x - a.origin.x
        val dy = b.origin.y - a.origin.y
        val t = (dx * b.direction.y - dy * b.direction.x) / denominator
        return Vec2(a.origin.x + t * a.direction.x, a.origin.y + t * a.direction.y)
    }

    /** Index of the side of [corners] whose segment lies closest to [point]. */
    fun nearestSide(point: Vec2, corners: List<Vec2>): Int {
        var bestSide = 0
        var bestDistance = Float.MAX_VALUE
        for (side in 0 until 4) {
            val distance = distanceToSegment(point, corners[side], corners[(side + 1) % 4])
            if (distance < bestDistance) {
                bestDistance = distance
                bestSide = side
            }
        }
        return bestSide
    }

    fun distanceToSegment(point: Vec2, from: Vec2, to: Vec2): Float {
        val dx = to.x - from.x
        val dy = to.y - from.y
        val lengthSquared = dx * dx + dy * dy
        if (lengthSquared < 1e-8f) return point.distanceTo(from)
        val t = (((point.x - from.x) * dx + (point.y - from.y) * dy) / lengthSquared).coerceIn(0f, 1f)
        return point.distanceTo(Vec2(from.x + t * dx, from.y + t * dy))
    }

    /** Twice the signed triangle area; used as the removal cost. */
    fun cross(a: Vec2, b: Vec2, c: Vec2): Float =
        (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)
}
