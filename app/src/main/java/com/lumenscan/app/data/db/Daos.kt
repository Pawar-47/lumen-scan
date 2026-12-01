package com.lumenscan.app.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {

    @Query("SELECT * FROM documents ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE isFavorite = 1 ORDER BY updatedAt DESC")
    fun observeFavorites(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE folderId = :folderId ORDER BY updatedAt DESC")
    fun observeInFolder(folderId: String): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id")
    fun observe(id: String): Flow<DocumentEntity?>

    @Query("SELECT * FROM documents WHERE id = :id")
    suspend fun get(id: String): DocumentEntity?

    /** Name match plus full-text match against OCR blocks (OCR-016 / AI-005). */
    @Query(
        "SELECT * FROM documents WHERE name LIKE '%' || :query || '%' " +
            "OR id IN (SELECT documentId FROM ocr_blocks WHERE text LIKE '%' || :query || '%') " +
            "ORDER BY updatedAt DESC"
    )
    fun search(query: String): Flow<List<DocumentEntity>>

    @Upsert
    suspend fun upsert(document: DocumentEntity)

    @Upsert
    suspend fun upsertAll(documents: List<DocumentEntity>)

    @Query("UPDATE documents SET isFavorite = :favorite, updatedAt = :now WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean, now: Long)

    @Query("UPDATE documents SET folderId = :folderId, updatedAt = :now WHERE id IN (:ids)")
    suspend fun moveTo(ids: List<String>, folderId: String?, now: Long)

    @Query("UPDATE documents SET name = :name, updatedAt = :now WHERE id = :id")
    suspend fun rename(id: String, name: String, now: Long)

    @Query("UPDATE documents SET pageCount = :count, sizeBytes = :size, pdfPath = :pdfPath, updatedAt = :now WHERE id = :id")
    suspend fun updateAggregates(id: String, count: Int, size: Long, pdfPath: String?, now: Long)

    @Query("DELETE FROM documents WHERE id IN (:ids)")
    suspend fun delete(ids: List<String>)

    @Query("SELECT COUNT(*) FROM documents")
    suspend fun count(): Int
}

@Dao
interface PageDao {

    @Query("SELECT * FROM pages WHERE documentId = :documentId ORDER BY position ASC")
    fun observe(documentId: String): Flow<List<PageEntity>>

    @Query("SELECT * FROM pages WHERE documentId = :documentId ORDER BY position ASC")
    suspend fun get(documentId: String): List<PageEntity>

    @Query("SELECT * FROM pages WHERE id = :id")
    suspend fun getById(id: String): PageEntity?

    @Upsert
    suspend fun upsert(page: PageEntity)

    @Upsert
    suspend fun upsertAll(pages: List<PageEntity>)

    @Query("DELETE FROM pages WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM pages WHERE documentId = :documentId")
    suspend fun deleteForDocument(documentId: String)

    @Transaction
    suspend fun reorder(documentId: String, orderedIds: List<String>) {
        // Two passes avoid unique-index collisions on (documentId, position).
        orderedIds.forEachIndexed { index, id ->
            val page = getById(id) ?: return@forEachIndexed
            upsert(page.copy(position = -1 - index))
        }
        orderedIds.forEachIndexed { index, id ->
            val page = getById(id) ?: return@forEachIndexed
            upsert(page.copy(position = index))
        }
    }
}

@Dao
interface OcrDao {

    @Query("SELECT * FROM ocr_blocks WHERE documentId = :documentId ORDER BY pagePosition ASC, top ASC")
    fun observe(documentId: String): Flow<List<OcrBlockEntity>>

    @Query("SELECT * FROM ocr_blocks WHERE documentId = :documentId AND pagePosition = :position")
    suspend fun forPage(documentId: String, position: Int): List<OcrBlockEntity>

    @Upsert
    suspend fun upsertAll(blocks: List<OcrBlockEntity>)

    @Query("DELETE FROM ocr_blocks WHERE documentId = :documentId")
    suspend fun deleteForDocument(documentId: String)
}

@Dao
interface FolderDao {

    @Query(
        "SELECT folders.id, folders.name, folders.parentId, folders.createdAt, folders.updatedAt, " +
            "(SELECT COUNT(*) FROM documents WHERE documents.folderId = folders.id) AS documentCount " +
            "FROM folders ORDER BY folders.name COLLATE NOCASE ASC"
    )
    fun observeAllWithCounts(): Flow<List<FolderWithCount>>

    @Query("SELECT * FROM folders WHERE id = :id")
    suspend fun get(id: String): FolderEntity?

    @Query("SELECT * FROM folders WHERE parentId IS :parentId ORDER BY name COLLATE NOCASE ASC")
    suspend fun children(parentId: String?): List<FolderEntity>

    @Upsert
    suspend fun upsert(folder: FolderEntity)

    @Query("UPDATE folders SET name = :name, updatedAt = :now WHERE id = :id")
    suspend fun rename(id: String, name: String, now: Long)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface SignatureDao {

    @Query("SELECT * FROM signatures ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SignatureEntity>>

    @Upsert
    suspend fun upsert(signature: SignatureEntity)

    @Query("DELETE FROM signatures WHERE id = :id")
    suspend fun delete(id: String)
}
