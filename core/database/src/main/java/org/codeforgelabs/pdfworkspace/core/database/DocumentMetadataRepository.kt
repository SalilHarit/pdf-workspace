package org.codeforgelabs.pdfworkspace.core.database

import androidx.room.withTransaction
import org.codeforgelabs.pdfworkspace.core.database.entity.DocumentEntity
import org.codeforgelabs.pdfworkspace.core.database.entity.DocumentLocationEntity
import org.codeforgelabs.pdfworkspace.core.model.DocumentId

data class ObservedPdf(
    val providerDocumentId: String,
    val uri: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val modifiedAtEpochMs: Long,
)

class DocumentMetadataRepository(private val database: WorkspaceDatabase) {
    private val documents = database.documentDao()
    private val locations = database.documentLocationDao()

    /** Resolves the chosen root's access URI for a workspace document. */
    suspend fun findLocation(id: DocumentId, rootId: String): String? =
        locations.getByDocumentId(id.value.toString()).firstOrNull { it.rootId == rootId }?.uri

    /** Reconciles PDFs returned by a single folder listing and returns UUIDs keyed by provider ID. */
    suspend fun recordFolder(
        rootId: String,
        authority: String,
        pdfs: List<ObservedPdf>,
    ): Map<String, DocumentId> {
        if (pdfs.isEmpty()) return emptyMap()

        return database.withTransaction {
            buildMap {
                // Keep the IN query below SQLite's bind-variable limit on older Android versions.
                for (batch in pdfs.distinctBy { it.providerDocumentId }.chunked(500)) {
                    val byProviderId = locations.findByProvider(authority, batch.map { it.providerDocumentId })
                        .groupBy { it.location.providerDocumentId }
                    val changedDocuments = mutableListOf<DocumentEntity>()
                    val changedLocations = mutableListOf<DocumentLocationEntity>()

                    for (pdf in batch) {
                        val matches = byProviderId[pdf.providerDocumentId].orEmpty()
                        val previous = matches.firstOrNull()?.document
                        val id = previous?.let { DocumentId.fromString(it.id) } ?: DocumentId.random()
                        val metadata = pdf.toMetadata(id, previous)
                        if (metadata != previous) changedDocuments.add(metadata)

                        val location = DocumentLocationEntity(
                            rootId = rootId,
                            providerDocumentId = pdf.providerDocumentId,
                            documentId = metadata.id,
                            providerAuthority = authority,
                            uri = pdf.uri,
                        )
                        if (matches.none { it.location == location }) changedLocations.add(location)
                        put(pdf.providerDocumentId, id)
                    }

                    if (changedDocuments.isNotEmpty()) documents.upsertAll(changedDocuments)
                    if (changedLocations.isNotEmpty()) locations.upsertAll(changedLocations)
                }
            }
        }
    }

    private fun ObservedPdf.toMetadata(id: DocumentId, previous: DocumentEntity?): DocumentEntity {
        val size = sizeBytes.takeIf { it > 0 } ?: previous?.sizeBytes ?: 0
        val modified = modifiedAtEpochMs.takeIf { it > 0 } ?: previous?.modifiedAtEpochMs ?: 0
        val contentChanged = previous != null &&
            (previous.sizeBytes != size || previous.modifiedAtEpochMs != modified)
        return DocumentEntity(
            id = id.value.toString(),
            displayName = displayName,
            mimeType = mimeType,
            sizeBytes = size,
            modifiedAtEpochMs = modified,
            pageCount = previous?.pageCount?.takeUnless { contentChanged },
            contentVersion = when {
                previous == null -> 1L
                contentChanged -> previous.contentVersion + 1
                else -> previous.contentVersion
            },
            status = previous?.status ?: "ACTIVE",
        )
    }
}
