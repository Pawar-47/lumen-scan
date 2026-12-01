package com.lumenscan.app.pdf

import java.io.Closeable
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * One recognised line, in **image pixel** coordinates of the page bitmap.
 *
 * PDF-027 / OCR-033: the searchable text layer. The box is the one ML Kit reported, so the invisible
 * text sits exactly over the ink it describes and selection in a PDF reader is not random.
 */
data class PdfTextItem(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

/**
 * A minimal, streaming PDF writer that produces an image page plus an invisible text layer
 * (PDF-027, PDF-028).
 *
 * Why not the platform `PdfDocument`: it can draw a bitmap but it cannot write a text object, so a
 * PDF built with it is never searchable. Why not a PDF library: the whole file format needed here is
 * a catalogue, a page tree, a base-14 font, DCTDecode image XObjects and content streams — a few
 * hundred lines of pure Kotlin, no dependency, no proguard keep rules, no 10 MB of code shipped for
 * one feature. Images are JPEG so nothing is re-encoded, and pages are written as they arrive, so a
 * hundred-page document never holds more than one page in memory.
 *
 * The text is drawn with `3 Tr` (invisible render mode): it can be selected, searched and copied,
 * but it never changes what the page looks like. Characters outside WinAnsiEncoding are
 * transliterated where an obvious Latin equivalent exists and otherwise omitted from the layer —
 * stated plainly in KNOWN_LIMITATIONS rather than silently corrupting the output.
 */
class TextPdfWriter(private val sink: OutputStream, private val title: String? = null) : Closeable {

    private val out = CountingStream(sink)
    private val offsets = HashMap<Int, Long>()
    private val pageObjects = ArrayList<Int>()
    private var nextObject = 4
    private var closed = false

    private val creationDate: String =
        SimpleDateFormat("yyyyMMddHHmmss", Locale.US).format(Date())

    init {
        write("%PDF-1.4\n")
        out.write(byteArrayOf(0x25, 0xE2.toByte(), 0xE3.toByte(), 0xCF.toByte(), 0xD3.toByte(), 0x0A))
    }

    val pageCount: Int get() = pageObjects.size

    /**
     * Appends one page: [jpeg] rendered inside the margins of a [pageWidth] × [pageHeight] point page,
     * with [text] placed in image coordinates over it.
     */
    fun addPage(
        jpeg: ByteArray,
        imageWidth: Int,
        imageHeight: Int,
        pageWidth: Float,
        pageHeight: Float,
        margin: Float,
        text: List<PdfTextItem>
    ) {
        require(imageWidth > 0 && imageHeight > 0) { "An image page needs a positive size" }
        check(!closed) { "The document is already closed" }

        val scale = min(
            (pageWidth - 2 * margin) / imageWidth,
            (pageHeight - 2 * margin) / imageHeight
        )
        val drawWidth = imageWidth * scale
        val drawHeight = imageHeight * scale
        val offsetX = (pageWidth - drawWidth) / 2f
        val offsetY = (pageHeight - drawHeight) / 2f

        val imageObject = nextObject++
        val contentObject = nextObject++
        val pageObject = nextObject++

        // --- image XObject -------------------------------------------------
        beginObject(imageObject)
        write(
            "<< /Type /XObject /Subtype /Image /Width $imageWidth /Height $imageHeight " +
                "/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode " +
                "/Length ${jpeg.size} >>\nstream\n"
        )
        out.write(jpeg)
        write("\nendstream\nendobj\n")

        // --- content stream ------------------------------------------------
        val content = buildContent(
            imageObject = imageObject,
            drawWidth = drawWidth,
            drawHeight = drawHeight,
            offsetX = offsetX,
            offsetY = offsetY,
            baselineTop = pageHeight - offsetY,
            scale = scale,
            text = text
        )
        val contentBytes = content.toByteArray(Charsets.US_ASCII)
        beginObject(contentObject)
        write("<< /Length ${contentBytes.size} >>\nstream\n")
        out.write(contentBytes)
        write("\nendstream\nendobj\n")

        // --- page ----------------------------------------------------------
        beginObject(pageObject)
        write(
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${number(pageWidth)} ${number(pageHeight)}] " +
                "/Resources << /ProcSet [/PDF /ImageC /Text] /Font << /F1 3 0 R >> " +
                "/XObject << /Im0 $imageObject 0 R >> >> /Contents $contentObject 0 R >>\nendobj\n"
        )
        pageObjects.add(pageObject)
    }

    override fun close() {
        if (closed) return
        closed = true

        writeFont()
        writePages()
        writeCatalog()
        val infoObject = nextObject++
        beginObject(infoObject)
        val infoTitle = if (title.isNullOrBlank()) "" else " /Title (${escape(title)})"
        write("<< /Producer (Lumen Scan) /Creator (Lumen Scan)$infoTitle /CreationDate (D:$creationDate) >>\nendobj\n")

        val xrefOffset = out.count()
        val size = nextObject
        write("xref\n0 $size\n")
        write("0000000000 65535 f \n")
        for (objectId in 1 until size) {
            val offset = offsets[objectId] ?: 0L
            write(String.format(Locale.US, "%010d 00000 n \n", offset))
        }
        write("trailer\n<< /Size $size /Root 1 0 R /Info $infoObject 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")
        out.flush()
        sink.flush()
    }

    private fun buildContent(
        imageObject: Int,
        drawWidth: Float,
        drawHeight: Float,
        offsetX: Float,
        offsetY: Float,
        baselineTop: Float,
        scale: Float,
        text: List<PdfTextItem>
    ): String {
        val builder = StringBuilder(256 + text.size * 96)
        builder.append("q\n")
        builder.append("${number(drawWidth)} 0 0 ${number(drawHeight)} ${number(offsetX)} ${number(offsetY)} cm\n")
        builder.append("/Im0 Do\n")
        builder.append("Q\n")
        builder.append("BT\n3 Tr\n")
        builder.append("/F1 10 Tf\n")
        builder.append("ET\n")
        for (item in text) {
            val encoded = escape(item.text)
            if (encoded.isEmpty()) continue
            val boxWidth = (item.right - item.left) * scale
            val boxHeight = (item.bottom - item.top) * scale
            if (boxWidth <= 0.4f || boxHeight <= 0.4f) continue
            val fontSize = (boxHeight * 0.82f).coerceIn(2f, 72f)
            val baseline = baselineTop - item.top * scale - boxHeight * 0.80f
            // Horizontal scaling keeps the selection highlight inside the line box even though the
            // base-14 font's metrics differ from the scanner's font.
            val estimatedWidth = 0.5f * fontSize * encoded.length
            val horizontalScale = if (estimatedWidth <= 0.01f) 100f else (boxWidth / estimatedWidth * 100f)
                .coerceIn(25f, 300f)
            builder.append("BT\n")
            builder.append("/F1 ${number(fontSize)} Tf\n")
            builder.append("3 Tr\n")
            builder.append("${number(horizontalScale)} Tz\n")
            builder.append("1 0 0 1 ${number(offsetX + item.left * scale)} ${number(baseline)} Tm\n")
            builder.append("($encoded) Tj\n")
            builder.append("ET\n")
        }
        return builder.toString()
    }

    private fun writeFont() {
        beginObject(3)
        write("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>\nendobj\n")
    }

    private fun writePages() {
        beginObject(2)
        val kids = pageObjects.joinToString(" ") { "$it 0 R" }
        write("<< /Type /Pages /Count ${pageObjects.size} /Kids [$kids] >>\nendobj\n")
    }

    private fun writeCatalog() {
        beginObject(1)
        write("<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
    }

    private fun beginObject(id: Int) {
        offsets[id] = out.count()
        write("$id 0 obj\n")
    }

    private fun write(value: String) {
        out.write(value.toByteArray(Charsets.ISO_8859_1))
    }

    private fun number(value: Float): String =
        if (kotlin.math.abs(value - value.toInt()) < 0.005f) {
            value.toInt().toString()
        } else {
            String.format(Locale.US, "%.2f", value)
        }

    /** Escapes a PDF literal string and folds characters WinAnsi cannot carry. */
    fun escape(text: String): String {
        val builder = StringBuilder(text.length + 8)
        for (character in text) {
            val folded = FOLDED[character] ?: character.toString()
            for (result in folded) {
                val code = result.code
                when {
                    result == '\\' -> builder.append("\\\\")
                    result == '(' -> builder.append("\\(")
                    result == ')' -> builder.append("\\)")
                    code in 32..126 -> builder.append(result)
                    code in 160..255 -> builder.append('\\').append(Integer.toOctalString(code).padStart(3, '0'))
                    else -> Unit // not representable in WinAnsi; omitted rather than corrupted
                }
            }
        }
        return builder.toString()
    }

    /** Counts bytes so the cross-reference table can be written without buffering the document. */
    private class CountingStream(private val delegate: OutputStream) : OutputStream() {

        private var position = 0L

        fun count(): Long = position

        override fun write(b: Int) {
            delegate.write(b)
            position++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            delegate.write(b, off, len)
            position += len
        }

        override fun flush() = delegate.flush()

        override fun close() = delegate.close()
    }

    private companion object {
        /** Latin letters outside WinAnsi that have an obvious ASCII or WinAnsi equivalent. */
        val FOLDED: Map<Char, String> = mapOf(
            'ı' to "i", 'İ' to "I", 'ş' to "s", 'Ş' to "S", 'ğ' to "g", 'Ğ' to "G",
            'ç' to "c", 'Ç' to "C", 'ö' to "o", 'Ö' to "O", 'ü' to "u", 'Ü' to "U",
            'ł' to "l", 'Ł' to "L", 'đ' to "d", 'Đ' to "D", 'ż' to "z", 'Ż' to "Z",
            'ź' to "z", 'Ź' to "Z", 'ś' to "s", 'Ś' to "S", 'ć' to "c", 'Ć' to "C",
            'ń' to "n", 'Ń' to "N", 'ą' to "a", 'Ą' to "A", 'ę' to "e", 'Ę' to "E",
            'œ' to "oe", 'Œ' to "OE", 'æ' to "ae", 'Æ' to "AE", 'ø' to "o", 'Ø' to "O",
            'å' to "a", 'Å' to "A", 'ß' to "ss", 'þ' to "th", 'ð' to "d",
            '\u2018' to "'", '\u2019' to "'", '\u201C' to "\"", '\u201D' to "\"",
            '\u2013' to "-", '\u2014' to "-", '\u2026' to "...", '\u00A0' to " "
        )
    }
}
