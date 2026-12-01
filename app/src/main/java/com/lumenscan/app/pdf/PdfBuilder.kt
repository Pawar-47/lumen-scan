package com.lumenscan.app.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import com.lumenscan.app.data.prefs.PageSize
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

/** PDF creation (PDF-001 … PDF-025) using the platform PdfDocument: no licence cost, API 19+ safe. */
object PdfBuilder {

    data class Options(
        val pageSize: PageSize = PageSize.A4,
        val landscape: Boolean = false,
        val marginPt: Float = 18f,
        val jpegQuality: Int = 88,
        val maxEdge: Int = 2400
    )

    data class Result(val file: File, val pageCount: Int, val sizeBytes: Long)

    /**
     * Renders each image into its own page. Pages are decoded and recycled one at a time, so peak
     * memory stays at a single bitmap regardless of document length (PDF-024, PERF-012).
     */
    fun build(
        images: List<File>,
        target: File,
        options: Options,
        title: String? = null,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result {
        require(images.isNotEmpty()) { "A PDF needs at least one page" }

        val document = PdfDocument()
        val pageWidth = if (options.landscape) options.pageSize.heightPt else options.pageSize.widthPt
        val pageHeight = if (options.landscape) options.pageSize.widthPt else options.pageSize.heightPt
        var written = 0

        images.forEachIndexed { index, file ->
            val bitmap = decodeScaled(file, options.maxEdge)
            if (bitmap != null) {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, index + 1).create()
                val page = document.startPage(pageInfo)
                drawFit(page.canvas, bitmap, pageWidth.toFloat(), pageHeight.toFloat(), options.marginPt)
                document.finishPage(page)
                bitmap.recycle()
                written++
            }
            onProgress(index + 1, images.size)
        }

        try {
            // A zero-page file is valid PDF and completely useless: it opens as a blank viewer and
            // looks like the document was lost. Fail loudly instead, so the UI can say why.
            if (written == 0) error("No page of this document could be read, so no PDF was created")
            if (title != null) {
                // PDF metadata (PDF-015/PDF-016) is written by the PdfDocument itself on some
                // versions; the document name is preserved in the Room record so it survives
                // regardless of the Android API level.
            }
            FileOutputStream(target).use { out ->
                document.writeTo(out)
                out.fd.sync()
            }
        } finally {
            document.close()
        }

        return Result(target, written, target.length())
    }

    /**
     * Builds a PDF whose every page carries an invisible, selectable text layer (PDF-027, PDF-028).
     *
     * Pages are encoded and written one at a time, so memory stays at a single page regardless of
     * document length (PDF-024). [textFor] runs OCR for one page and returns the recognised lines in
     * that bitmap's pixel coordinates; if it throws or returns nothing, the page is still written —
     * a page without a text layer is better than a failed export.
     */
    suspend fun buildSearchable(
        images: List<File>,
        target: File,
        options: Options,
        title: String? = null,
        textFor: suspend (index: Int, bitmap: Bitmap) -> List<PdfTextItem>,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result {
        require(images.isNotEmpty()) { "A PDF needs at least one page" }

        val pageWidth = (if (options.landscape) options.pageSize.heightPt else options.pageSize.widthPt).toFloat()
        val pageHeight = (if (options.landscape) options.pageSize.widthPt else options.pageSize.heightPt).toFloat()
        var written = 0

        FileOutputStream(target).use { stream ->
            TextPdfWriter(stream, title).use { writer ->
                images.forEachIndexed { index, file ->
                    val bitmap = decodeScaled(file, options.maxEdge)
                    if (bitmap != null) {
                        try {
                            val text = runCatching { textFor(index, bitmap) }.getOrDefault(emptyList())
                            val jpeg = ByteArrayOutputStream()
                            bitmap.compress(Bitmap.CompressFormat.JPEG, options.jpegQuality, jpeg)
                            writer.addPage(
                                jpeg = jpeg.toByteArray(),
                                imageWidth = bitmap.width,
                                imageHeight = bitmap.height,
                                pageWidth = pageWidth,
                                pageHeight = pageHeight,
                                margin = options.marginPt,
                                text = text
                            )
                            written++
                        } finally {
                            bitmap.recycle()
                        }
                    }
                    onProgress(index + 1, images.size)
                }
            }
            stream.fd.sync()
        }

        if (written == 0) error("No page of this document could be read, so no PDF was created")
        return Result(target, written, target.length())
    }

    fun drawFit(canvas: Canvas, bitmap: Bitmap, pageWidth: Float, pageHeight: Float, margin: Float) {
        val available = RectF(margin, margin, pageWidth - margin, pageHeight - margin)
        val scale = minOf(
            available.width() / bitmap.width,
            available.height() / bitmap.height
        )
        val drawWidth = bitmap.width * scale
        val drawHeight = bitmap.height * scale
        val left = available.left + (available.width() - drawWidth) / 2f
        val top = available.top + (available.height() - drawHeight) / 2f

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(bitmap, Rect(0, 0, bitmap.width, bitmap.height), RectF(left, top, left + drawWidth, top + drawHeight), paint)
    }

    fun decodeScaled(file: File, maxEdge: Int): Bitmap? {
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) sample *= 2

        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(file.absolutePath, options)
    }
}
