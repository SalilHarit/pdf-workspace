package org.codeforgelabs.pdfworkspace.core.filesystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafDocumentTest {

    @Test
    fun testPdfDetectionByMimeType() {
        val doc = SafDocument(
            documentId = "doc-1",
            displayName = "contract",
            mimeType = "application/pdf",
            sizeBytes = 1024L,
            lastModifiedEpochMs = 123456789L,
            isFolder = false,
        )

        assertTrue("MIME type application/pdf must be identified as PDF", doc.isPdf)
        assertFalse(doc.isFolder)
    }

    @Test
    fun testPdfDetectionByExtension() {
        val doc = SafDocument(
            documentId = "doc-2",
            displayName = "invoice.PDF",
            mimeType = "application/octet-stream",
            sizeBytes = 2048L,
            lastModifiedEpochMs = 123456789L,
            isFolder = false,
        )

        assertTrue("File ending with .PDF must be identified as PDF", doc.isPdf)
    }

    @Test
    fun testNonPdfFile() {
        val doc = SafDocument(
            documentId = "doc-3",
            displayName = "image.png",
            mimeType = "image/png",
            sizeBytes = 4096L,
            lastModifiedEpochMs = 123456789L,
            isFolder = false,
        )

        assertFalse(doc.isPdf)
    }

    @Test
    fun testFolderDetection() {
        val folder = SafDocument(
            documentId = "folder-1",
            displayName = "Documents",
            mimeType = SafDocument.MIME_TYPE_DIRECTORY,
            sizeBytes = 0L,
            lastModifiedEpochMs = 123456789L,
            isFolder = true,
        )

        assertTrue(folder.isFolder)
        assertFalse(folder.isPdf)
        assertEquals("Documents", folder.displayName)
    }
}

