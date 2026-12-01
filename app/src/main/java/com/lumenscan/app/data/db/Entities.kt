package com.lumenscan.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Document kinds. Kept as a String column so new kinds stay migration-free (DATA_DOC_TYPE). */
object DocType {
    const val SCAN = "SCAN"
    const val PDF = "PDF"
    const val IMAGE = "IMAGE"
    const val IMPORTED = "IMPORTED"
}

@Entity(tableName = "folders", indices = [Index("parentId")])
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val parentId: String? = null,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "documents",
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folderId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("folderId"), Index("updatedAt"), Index("name")]
)
data class DocumentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String = DocType.SCAN,
    val folderId: String? = null,
    val isFavorite: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val pageCount: Int = 0,
    val sizeBytes: Long = 0L,
    val pdfPath: String? = null,
    val isProtected: Boolean = false,
    val ocrLanguage: String? = null
)

@Entity(
    tableName = "pages",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("documentId"), Index(value = ["documentId", "position"], unique = true)]
)
data class PageEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val position: Int,
    val originalPath: String,
    val processedPath: String? = null,
    val enhancement: String = "AUTO",
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val rotationDegrees: Int = 0,
    val cornersJson: String? = null,
    val width: Int = 0,
    val height: Int = 0
)

@Entity(
    tableName = "ocr_blocks",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("documentId")]
)
data class OcrBlockEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val pagePosition: Int,
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val languageTag: String,
    val createdAt: Long
)

@Entity(tableName = "signatures")
data class SignatureEntity(
    @PrimaryKey val id: String,
    val label: String,
    val path: String,
    val createdAt: Long
)

data class FolderWithCount(
    val id: String,
    val name: String,
    val parentId: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val documentCount: Int
)
