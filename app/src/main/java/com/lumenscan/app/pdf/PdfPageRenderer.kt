package com.lumenscan.app.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.Closeable
import java.io.File

/**
 * Thin, explicit wrapper over PdfRenderer (PDF-V-001 … PDF-V-016). One page is open at a time and
 * every page is closed before the next, which is what PdfRenderer requires and what keeps large
 * files openable (PDF-V-013, PERF-012).
 */
class PdfPageRenderer private constructor(
    private val file: File,
    private val descriptor: ParcelFileDescriptor,
    private val renderer: PdfRenderer
) : Closeable {

    val pageCount: Int get() = renderer.pageCount

    fun pageSize(index: Int): Pair<Int, Int> = renderer.openPage(index).use { page ->
        page.width to page.height
    }

    /** Renders at [targetWidth] px wide, preserving aspect ratio, white background. */
    fun render(index: Int, targetWidth: Int): Bitmap? {
        if (index !in 0 until renderer.pageCount) return null
        return renderer.openPage(index).use { page ->
            val ratio = targetWidth.toFloat() / page.width
            val width = targetWidth.coerceAtLeast(1)
            val height = (page.height * ratio).toInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        }
    }

    override fun close() {
        runCatching { renderer.close() }
        runCatching { descriptor.close() }
    }

    companion object {
        fun open(file: File): PdfPageRenderer {
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(descriptor)
            return PdfPageRenderer(file, descriptor, renderer)
        }
    }
}
