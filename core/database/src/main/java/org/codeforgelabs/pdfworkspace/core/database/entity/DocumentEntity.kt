package org.codeforgelabs.pdfworkspace.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Persisted document metadata record (v1 baseline).
 * [id] is the stable instance UUID (distinct from location or content hash).
 */
@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey
    val id: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val modifiedAtEpochMs: Long,
    val pageCount: Int?,
    val contentVersion: Long,
    val status: String,
)

