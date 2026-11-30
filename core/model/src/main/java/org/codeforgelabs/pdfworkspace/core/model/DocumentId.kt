package org.codeforgelabs.pdfworkspace.core.model

import java.util.UUID

/**
 * Immutable identifier for a user-managed document instance.
 * Stable across app-managed moves; paths are mutable locations.
 */
@JvmInline
value class DocumentId(val value: UUID) {
    companion object {
        fun random(): DocumentId = DocumentId(UUID.randomUUID())
        fun fromString(s: String): DocumentId = DocumentId(UUID.fromString(s))
    }
}

/** Mime type constants for supported document types. */
object MimeTypes {
    const val PDF = "application/pdf"
}

