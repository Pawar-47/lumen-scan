package com.lumenscan.app.imaging

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import kotlin.math.hypot

/**
 * Perspective correction (SCN-017, IMG-015).
 *
 * Builds a projective homography from the four selected corners onto a rectangle whose size is
 * derived from the quad's edge lengths, then resamples through a 24x24 mesh — one drawBitmapMesh
 * call, no external native library, bilinear filtering on.
 *
 * The homography is solved exactly from the 4 point correspondences via an 8x8 linear system
 * (Gaussian elimination with partial pivoting), not approximated.
 */
object PerspectiveCorrector {

    private const val MESH = 24

    fun correct(source: Bitmap, quad: Quad): Bitmap {
        if (!quad.isValid()) return source

        val points = quad.scaledTo(source.width, source.height)
        val width = ((distance(points[0], points[1]) + distance(points[3], points[2])) / 2f)
            .toInt().coerceAtLeast(16)
        val height = ((distance(points[0], points[3]) + distance(points[1], points[2])) / 2f)
            .toInt().coerceAtLeast(16)

        val destination = listOf(
            PointF(0f, 0f),
            PointF(width.toFloat(), 0f),
            PointF(width.toFloat(), height.toFloat()),
            PointF(0f, height.toFloat())
        )

        val matrix = solveHomography(destination, points) ?: return source

        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val vertices = FloatArray((MESH + 1) * (MESH + 1) * 2)
        var index = 0
        for (row in 0..MESH) {
            val v = row / MESH.toFloat() * height
            for (column in 0..MESH) {
                val u = column / MESH.toFloat() * width
                val denominator = matrix[6] * u + matrix[7] * v + 1f
                val x = (matrix[0] * u + matrix[1] * v + matrix[2]) / denominator
                val y = (matrix[3] * u + matrix[4] * v + matrix[5]) / denominator
                vertices[index++] = x
                vertices[index++] = y
            }
        }

        canvas.drawBitmapMesh(source, MESH, MESH, vertices, 0, null, 0, paint)
        return out
    }

    // Solves for the 8 unknowns h0..h7 such that mapping (u,v) through the homography lands on (x,y):
    //   x = (h0*u + h1*v + h2) / (h6*u + h7*v + 1)
    //   y = (h3*u + h4*v + h5) / (h6*u + h7*v + 1)
    fun solveHomography(from: List<PointF>, to: List<PointF>): FloatArray? {
        if (from.size != 4 || to.size != 4) return null
        val a = Array(8) { DoubleArray(9) }
        for (i in 0 until 4) {
            val u = from[i].x.toDouble()
            val v = from[i].y.toDouble()
            val x = to[i].x.toDouble()
            val y = to[i].y.toDouble()

            a[i * 2] = doubleArrayOf(u, v, 1.0, 0.0, 0.0, 0.0, -u * x, -v * x, x)
            a[i * 2 + 1] = doubleArrayOf(0.0, 0.0, 0.0, u, v, 1.0, -u * y, -v * y, y)
        }

        for (column in 0 until 8) {
            var pivot = column
            for (row in column + 1 until 8) {
                if (kotlin.math.abs(a[row][column]) > kotlin.math.abs(a[pivot][column])) pivot = row
            }
            if (kotlin.math.abs(a[pivot][column]) < 1e-10) return null
            val swap = a[column]; a[column] = a[pivot]; a[pivot] = swap

            val divisor = a[column][column]
            for (k in column..8) a[column][k] /= divisor

            for (row in 0 until 8) {
                if (row == column) continue
                val factor = a[row][column]
                if (factor == 0.0) continue
                for (k in column..8) a[row][k] -= factor * a[column][k]
            }
        }

        return FloatArray(8) { a[it][8].toFloat() }
    }

    private fun distance(a: PointF, b: PointF): Float =
        hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble()).toFloat()
}
