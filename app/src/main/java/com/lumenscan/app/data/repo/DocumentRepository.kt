package com.lumenscan.app.data.repo

import android.graphics.BitmapFactory
import com.lumenscan.app.data.db.DocType
import com.lumenscan.app.data.db.DocumentDao
import com.lumenscan.app.data.db.DocumentEntity
import com.lumenscan.app.data.db.FolderDao
import com.lumenscan.app.data.db.FolderEntity
import com.lumenscan.app.data.db.FolderWithCount
import com.lumenscan.app.data.db.OcrBlockEntity
import com.lumenscan.app.data.db.OcrDao
import com.lumenscan.app.data.db.PageDao
import com.lumenscan.app.data.db.PageEntity
import com.lumenscan.app.data.db.SignatureDao
import com.lumenscan.app.data.db.SignatureEntity
import com.lumenscan.app.data.prefs.Enhancement
import com.lumenscan.app.data.storage.FileStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** One captured page on its way into a document. */
data class PageDraft(
    val id: String = UUID.randomUUID().toString(),
    val originalPath: String,
    val processedPath: String? = null,
    val enhancement: Enhancement = Enhancement.AUTO,
    val cornersJson: String? = null,
    val width: Int = 0,
    val height: Int = 0
)

/**
 * The single write path for documents, pages, folders, OCR text and signatures (E5: no business
 * logic in composables). Every method that touches files or SQL runs on Dispatchers.IO and is
 * wrapped so a failure surfaces as a Result instead of a crash (REL-001, REL-010).
 */
class DocumentRepository(
    private val documents: DocumentDao,
    private val pages: PageDao,
    private val ocr: OcrDao,
    private val folders: FolderDao,
    private val signatures: SignatureDao,
    private val fileStore: FileStore
) {

    fun observeDocuments(): Flow<List<DocumentEntity>> = documents.observeAll()
    fun observeFavorites(): Flow<List<DocumentEntity>> = documents.observeFavorites()
    fun observeDocument(id: String): Flow<DocumentEntity?> = documents.observe(id)
    fun observePages(documentId: String): Flow<List<PageEntity>> = pages.observe(documentId)
    fun observeOcr(documentId: String): Flow<List<OcrBlockEntity>> = ocr.observe(documentId)
    fun observeFolders(): Flow<List<FolderWithCount>> = folders.observeAllWithCounts()
    fun observeSignatures(): Flow<List<SignatureEntity>> = signatures.observeAll()
    fun search(query: String): Flow<List<DocumentEntity>> = documents.search(query)

    suspend fun document(id: String): DocumentEntity? = withContext(Dispatchers.IO) { documents.get(id) }
    suspend fun pagesOf(documentId: String): List<PageEntity> = withContext(Dispatchers.IO) { pages.get(documentId) }

    /**
     * SCP-018 / SCP-020: a scan session becomes one document with its pages in order.
     *
     * The captured files are **copied into the document's own directory** (`original/<docId>/`, and
     * `processed/<docId>/` for the enhanced derivative) before the rows are written. Scans used to
     * keep pointing at the transient `original/session-…/` folder, which meant [FileStore]'s
     * per-document bookkeeping saw nothing: cover art was blank in the library, sizes were 0 B,
     * deleting a document leaked its files, and any cleanup of session folders would have emptied a
     * saved scan. One write path now owns those paths.
     */
    suspend fun saveScan(name: String, drafts: List<PageDraft>): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(drafts.isNotEmpty()) { "A document needs at least one page" }
            val documentId = UUID.randomUUID().toString()
            val now = System.currentTimeMillis()

            val rows = drafts.mapIndexed { index, draft ->
                val originalSource = File(draft.originalPath)
                require(originalSource.exists() && originalSource.length() > 0) {
                    "Page ${index + 1} could not be read"
                }
                val originalTarget = fileStore.pageFile(FileStore.KIND_ORIGINAL, documentId, draft.id)
                originalSource.copyTo(originalTarget, overwrite = true)

                val processedTarget = draft.processedPath?.let { path ->
                    val processedSource = File(path)
                    if (!processedSource.exists() || processedSource.length() == 0L) {
                        null
                    } else {
                        fileStore.pageFile(FileStore.KIND_PROCESSED, documentId, draft.id).also { target ->
                            processedSource.copyTo(target, overwrite = true)
                        }
                    }
                }

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(originalTarget.absolutePath, bounds)

                PageEntity(
                    id = draft.id,
                    documentId = documentId,
                    position = index,
                    originalPath = originalTarget.absolutePath,
                    processedPath = processedTarget?.absolutePath,
                    enhancement = draft.enhancement.name,
                    cornersJson = draft.cornersJson,
                    width = draft.width.takeIf { it > 0 } ?: bounds.outWidth.coerceAtLeast(0),
                    height = draft.height.takeIf { it > 0 } ?: bounds.outHeight.coerceAtLeast(0)
                )
            }

            documents.upsert(
                DocumentEntity(
                    id = documentId,
                    name = name.trim().ifEmpty { defaultName() },
                    type = DocType.SCAN,
                    createdAt = now,
                    updatedAt = now,
                    pageCount = rows.size
                )
            )

            rows.forEach { pages.upsert(it) }

            refreshAggregates(documentId)
            documentId
        }
    }

    suspend fun importImage(file: File, name: String? = null): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val documentId = UUID.randomUUID().toString()
            val pageId = UUID.randomUUID().toString()
            val target = fileStore.pageFile(FileStore.KIND_ORIGINAL, documentId, pageId)
            file.copyTo(target, overwrite = true)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(target.absolutePath, bounds)
            val now = System.currentTimeMillis()
            documents.upsert(
                DocumentEntity(
                    id = documentId,
                    name = name ?: target.nameWithoutExtension,
                    type = DocType.IMAGE,
                    createdAt = now,
                    updatedAt = now,
                    pageCount = 1
                )
            )
            pages.upsert(
                PageEntity(
                    id = pageId,
                    documentId = documentId,
                    position = 0,
                    originalPath = target.absolutePath,
                    width = bounds.outWidth.coerceAtLeast(0),
                    height = bounds.outHeight.coerceAtLeast(0)
                )
            )
            refreshAggregates(documentId)
            documentId
        }
    }

    suspend fun importPdf(file: File, name: String? = null): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val documentId = UUID.randomUUID().toString()
            val target = fileStore.pdfFile(documentId)
            file.copyTo(target, overwrite = true)
            val pageCount = runCatching { com.lumenscan.app.pdf.PdfPageRenderer.open(target).use { it.pageCount } }
                .getOrDefault(0)
            val now = System.currentTimeMillis()
            documents.upsert(
                DocumentEntity(
                    id = documentId,
                    name = name ?: target.nameWithoutExtension,
                    type = DocType.PDF,
                    createdAt = now,
                    updatedAt = now,
                    pageCount = pageCount,
                    pdfPath = target.absolutePath,
                    sizeBytes = target.length()
                )
            )
            documentId
        }
    }

    suspend fun renameDocument(id: String, name: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = name.trim()
            require(clean.isNotEmpty()) { "Name cannot be empty" }
            documents.rename(id, clean, System.currentTimeMillis())
        }
    }

    suspend fun setFavorite(id: String, favorite: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { documents.setFavorite(id, favorite, System.currentTimeMillis()) }
    }

    suspend fun moveTo(documents: List<String>, folderId: String?): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { this@DocumentRepository.documents.moveTo(documents, folderId, System.currentTimeMillis()) }
    }

    /** DOC-022 / DOC-031: rows first (cascade removes pages + OCR), then files. */
    suspend fun delete(ids: List<String>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            documents.delete(ids)
            ids.forEach { fileStore.deleteDocumentFiles(it) }
        }
    }

    suspend fun duplicate(id: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val source = documents.get(id) ?: error("Document not found")
            val copies = pages.get(id)
            val newId = UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            documents.upsert(source.copy(id = newId, name = "${source.name} copy", createdAt = now, updatedAt = now))
            copies.forEach { page ->
                val newPageId = UUID.randomUUID().toString()
                val target = fileStore.pageFile(FileStore.KIND_ORIGINAL, newId, newPageId)
                File(page.originalPath).takeIf { it.exists() }?.copyTo(target, overwrite = true)
                pages.upsert(page.copy(id = newPageId, documentId = newId, originalPath = target.absolutePath, processedPath = null))
            }
            refreshAggregates(newId)
            newId
        }
    }

    /**
     * Moves a document saved by an older build into the per-document layout.
     *
     * Early builds kept scan pages in a transient `original/session-…/` folder. Those rows still
     * open, but their cover art, size and deletion never worked. Running this when a document is
     * opened repairs it in place: files are copied to `original/<docId>/` and `processed/<docId>/`,
     * the rows are repointed, and the old copies are removed only after a length check confirms the
     * copy is complete. Idempotent, so it is safe to call on every open.
     */
    suspend fun normaliseStorage(documentId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val pageList = pages.get(documentId)
            var changed = false
            pageList.forEach { page ->
                val canonicalOriginal = fileStore.pageFile(FileStore.KIND_ORIGINAL, documentId, page.id)
                val currentOriginal = File(page.originalPath)
                if (currentOriginal.absolutePath == canonicalOriginal.absolutePath || !currentOriginal.exists()) {
                    return@forEach
                }
                if (!canonicalOriginal.exists()) {
                    currentOriginal.copyTo(canonicalOriginal, overwrite = true)
                }
                var updated = page.copy(originalPath = canonicalOriginal.absolutePath)

                page.processedPath?.let { path ->
                    val currentProcessed = File(path)
                    if (currentProcessed.exists() && currentProcessed.absolutePath != canonicalOriginal.absolutePath) {
                        val canonicalProcessed = fileStore.pageFile(FileStore.KIND_PROCESSED, documentId, page.id)
                        if (!canonicalProcessed.exists()) {
                            currentProcessed.copyTo(canonicalProcessed, overwrite = true)
                        }
                        if (canonicalProcessed.length() == currentProcessed.length()) {
                            currentProcessed.delete()
                        }
                        updated = updated.copy(processedPath = canonicalProcessed.absolutePath)
                    }
                }

                if (canonicalOriginal.length() == currentOriginal.length()) currentOriginal.delete()
                pages.upsert(updated)
                changed = true
            }
            if (changed) refreshAggregates(documentId)
        }
    }

    suspend fun updatePage(page: PageEntity): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { pages.upsert(page) }
    }

    suspend fun deletePage(documentId: String, pageId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            pages.delete(pageId)
            pages.get(documentId).forEachIndexed { index, page ->
                if (page.position != index) pages.upsert(page.copy(position = index))
            }
            refreshAggregates(documentId)
        }
    }

    /** PAG-007 / SCP-019: append a picked image to an existing document, at the end of the page list. */
    suspend fun addPageFromImage(documentId: String, file: File): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            documents.get(documentId) ?: error("Document not found")
            require(file.exists() && file.length() > 0) { "The selected image could not be read" }
            val pageId = UUID.randomUUID().toString()
            val target = fileStore.pageFile(FileStore.KIND_ORIGINAL, documentId, pageId)
            file.copyTo(target, overwrite = true)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(target.absolutePath, bounds)
            pages.upsert(
                PageEntity(
                    id = pageId,
                    documentId = documentId,
                    position = pages.get(documentId).size,
                    originalPath = target.absolutePath,
                    width = bounds.outWidth.coerceAtLeast(0),
                    height = bounds.outHeight.coerceAtLeast(0)
                )
            )
            refreshAggregates(documentId)
            pageId
        }
    }

    suspend fun reorderPages(documentId: String, orderedIds: List<String>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            pages.reorder(documentId, orderedIds)
            refreshAggregates(documentId)
        }
    }

    suspend fun attachPdf(documentId: String, pdf: File): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            documents.updateAggregates(documentId, pages.get(documentId).size, pdf.length(), pdf.absolutePath, System.currentTimeMillis())
        }
    }

    suspend fun saveOcrBlocks(blocks: List<OcrBlockEntity>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { ocr.upsertAll(blocks) }
    }

    suspend fun clearOcr(documentId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { ocr.deleteForDocument(documentId) }
    }

    // ---- folders -------------------------------------------------------------------------

    suspend fun createFolder(name: String, parentId: String? = null): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = name.trim()
            require(clean.isNotEmpty()) { "Folder name cannot be empty" }
            require(clean.none { it == '/' || it == '\\' }) { "Folder names cannot contain slashes" }
            val siblings = folders.children(parentId)
            require(siblings.none { it.name.equals(clean, ignoreCase = true) }) { "A folder with that name already exists" }
            val id = UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            folders.upsert(FolderEntity(id = id, name = clean, parentId = parentId, createdAt = now, updatedAt = now))
            id
        }
    }

    suspend fun renameFolder(id: String, name: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = name.trim()
            require(clean.isNotEmpty()) { "Folder name cannot be empty" }
            folders.rename(id, clean, System.currentTimeMillis())
        }
    }

    /** FLD-007: deleting a folder never deletes its documents — they move to the library root. */
    suspend fun deleteFolder(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { folders.delete(id) }
    }

    suspend fun saveSignature(label: String, file: File): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val id = UUID.randomUUID().toString()
            signatures.upsert(SignatureEntity(id = id, label = label.trim().ifEmpty { "Signature" }, path = file.absolutePath, createdAt = System.currentTimeMillis()))
            id
        }
    }

    suspend fun deleteSignature(id: String, path: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            File(path).delete()
            signatures.delete(id)
        }
    }

    private suspend fun refreshAggregates(documentId: String) {
        val pageList = pages.get(documentId)
        val size = fileStore.documentBytes(documentId)
        val existing = documents.get(documentId) ?: return
        documents.updateAggregates(
            id = documentId,
            count = pageList.size,
            size = size,
            pdfPath = existing.pdfPath,
            now = System.currentTimeMillis()
        )
    }

    private fun defaultName(): String {
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd HH.mm", java.util.Locale.getDefault()).format(java.util.Date())
        return "Scan $stamp"
    }
}
