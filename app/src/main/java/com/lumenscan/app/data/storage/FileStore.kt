package com.lumenscan.app.data.storage

import android.content.Context
import java.io.File
import java.io.FileOutputStream

/**
 * Owns every file Lumen writes (ARCHITECTURE E4). Layout:
 *
 * files/documents/original/<docId>/<pageId>.jpg  – untouched capture (IMG-001)
 * files/documents/processed/<docId>/<pageId>.jpg – enhanced derivative
 * files/documents/thumbs/<pageId>.jpg            – small preview cache
 * files/documents/pdf/<docId>.pdf                – generated PDF
 * files/exports/                                 – staging for share/export
 * cache/work/                                    – disposable processing scratch
 *
 * A document never depends on a thumbnail or scratch file, so a failed preview cannot
 * make it unreadable (E4).
 */
class FileStore(context: Context) {

    private val appContext = context.applicationContext

    private val root: File get() = File(appContext.filesDir, "documents").apply { mkdirs() }

    fun originalDir(): File = File(root, "original").apply { mkdirs() }
    fun processedDir(): File = File(root, "processed").apply { mkdirs() }
    fun thumbDir(): File = File(root, "thumbs").apply { mkdirs() }
    fun pdfDir(): File = File(root, "pdf").apply { mkdirs() }
    fun exportDir(): File = File(appContext.filesDir, "exports").apply { mkdirs() }
    fun scArtchDir(): File = File(appContext.cacheDir, "work").apply { mkdirs() }

    fun documentDir(kind: String, documentId: String): File =
        File(if (kind == KIND_PROCESSED) processedDir() else originalDir(), documentId)
            .apply { mkdirs() }

    fun pageFile(kind: String, documentId: String, pageId: String): File =
        File(documentDir(kind, documentId), "$pageId.jpg")

    fun thumbFile(pageId: String): File = File(thumbDir(), "$pageId.jpg")

    fun pdfFile(documentId: String): File = File(pdfDir(), "$documentId.pdf")

    fun exportFile(name: String): File = File(exportDir(), name)

    /** Atomic write: data lands in a temp sibling first, so an interrupted save cannot truncate [target]. */
    inline fun <T> atomicWrite(target: File, crossinline block: (FileOutputStream) -> T): File {
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, target.name + ".tmp")
        val result = FileOutputStream(temp).use { out ->
            block(out).also { out.fd.sync() }
        }
        if (target.exists() && !target.delete()) {
            temp.delete()
            error("Unable to replace ${target.name}")
        }
        if (!temp.renameTo(target)) {
            temp.delete()
            error("Unable to finalise ${target.name}")
        }
        @Suppress("UNUSED_VARIABLE") val ignored = result
        return target
    }

    fun deleteDocumentFiles(documentId: String) {
        documentDir(KIND_ORIGINAL, documentId).deleteRecursively()
        documentDir(KIND_PROCESSED, documentId).deleteRecursively()
        pdfFile(documentId).delete()
    }

    fun clearScratch() {
        scArtchDir().listFiles()?.forEach { it.deleteRecursively() }
    }

    fun documentBytes(documentId: String): Long {
        val original = documentDir(KIND_ORIGINAL, documentId).walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val processed = documentDir(KIND_PROCESSED, documentId).walkTopDown().filter { it.isFile }.sumOf { it.length() }
        return original + processed + pdfFile(documentId).length()
    }

    companion object {
        const val KIND_ORIGINAL = "original"
        const val KIND_PROCESSED = "processed"
    }
}
