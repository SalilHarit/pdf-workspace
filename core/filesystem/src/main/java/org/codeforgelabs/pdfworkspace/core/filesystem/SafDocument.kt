package org.codeforgelabs.pdfworkspace.core.filesystem

/**
 * Immutable representation of a document or folder item discovered in a SAF tree.
 */
data class SafDocument(
    val documentId: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModifiedEpochMs: Long,
    val isFolder: Boolean,
) {
    val isPdf: Boolean
        get() = mimeType.equals("application/pdf", ignoreCase = true) || displayName.endsWith(".pdf", ignoreCase = true)

    companion object {
        const val MIME_TYPE_DIRECTORY = "vnd.android.document/directory"
    }
}

