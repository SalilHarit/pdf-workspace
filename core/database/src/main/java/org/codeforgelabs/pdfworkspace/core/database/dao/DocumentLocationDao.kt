package org.codeforgelabs.pdfworkspace.core.database.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import androidx.room.Upsert
import org.codeforgelabs.pdfworkspace.core.database.entity.DocumentEntity
import org.codeforgelabs.pdfworkspace.core.database.entity.DocumentLocationEntity

data class LocatedDocument(
    @Embedded(prefix = "location_") val location: DocumentLocationEntity,
    @Embedded val document: DocumentEntity,
)

@Dao
interface DocumentLocationDao {
    @Query(
        """
        SELECT documents.*, locations.rootId AS location_rootId,
               locations.providerDocumentId AS location_providerDocumentId,
               locations.documentId AS location_documentId,
               locations.providerAuthority AS location_providerAuthority,
               locations.uri AS location_uri
        FROM document_locations AS locations
        JOIN documents ON documents.id = locations.documentId
        WHERE locations.providerAuthority = :authority AND locations.providerDocumentId IN (:providerIds)
        """,
    )
    suspend fun findByProvider(authority: String, providerIds: List<String>): List<LocatedDocument>

    @Query("SELECT * FROM document_locations WHERE documentId = :documentId")
    suspend fun getByDocumentId(documentId: String): List<DocumentLocationEntity>

    @Upsert
    suspend fun upsertAll(locations: List<DocumentLocationEntity>)
}
