package org.codeforgelabs.pdfworkspace.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/** A URI through which an authorized SAF root can access a document instance. */
@Entity(
    tableName = "document_locations",
    primaryKeys = ["rootId", "providerDocumentId"],
    foreignKeys = [
        ForeignKey(
            entity = RootEntity::class,
            parentColumns = ["id"],
            childColumns = ["rootId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("documentId"), Index(value = ["providerAuthority", "providerDocumentId"])],
)
data class DocumentLocationEntity(
    val rootId: String,
    val providerDocumentId: String,
    val documentId: String,
    val providerAuthority: String,
    val uri: String,
)
