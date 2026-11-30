package org.codeforgelabs.pdfworkspace.feature.workspace

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalPdfIntentResolverTest {
    @Test
    fun persistsOnlyReadGrantsExplicitlyMarkedPersistable() {
        assertTrue(
            ExternalUriAccessPolicy.shouldPersistReadGrant(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
            ),
        )
        assertFalse(ExternalUriAccessPolicy.shouldPersistReadGrant(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        assertFalse(ExternalUriAccessPolicy.shouldPersistReadGrant(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION))
    }

    @Test
    fun temporaryAccessNoticeOnlyAppliesToReadGrantsWithoutPersistability() {
        assertTrue(
            ExternalUriAccessPolicy.requiresTemporaryAccessNotice(Intent.FLAG_GRANT_READ_URI_PERMISSION),
        )
        assertFalse(
            ExternalUriAccessPolicy.requiresTemporaryAccessNotice(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
            ),
        )
        assertFalse(ExternalUriAccessPolicy.requiresTemporaryAccessNotice(0))
    }

    @Test
    fun resolvesViewIntentByMime() {
        val result = ExternalPdfIntentResolver.resolve(
            Intent.ACTION_VIEW,
            "content://provider/document/report.pdf",
            "application/pdf",
            emptyList(),
        )
        assertEquals("report.pdf", result?.displayName)
        assertEquals("application/pdf", result?.mimeType)
    }

    @Test
    fun malformedUriEscapesDoNotCrashDisplayNameResolution() {
        val result = ExternalPdfIntentResolver.resolve(
            Intent.ACTION_VIEW,
            "content://provider/document/report%2.pdf",
            "application/pdf",
            emptyList(),
        )

        assertEquals("report%2.pdf", result?.displayName)
    }

    @Test
    fun resolvesSendClipItemAndSkipsNonPdfClip() {
        val result = ExternalPdfIntentResolver.resolve(
            Intent.ACTION_SEND,
            null,
            null,
            listOf("content://provider/image" to "image/png", "content://provider/report.PDF" to "application/pdf"),
        )
        assertEquals("report.PDF", result?.displayName)
    }

    @Test
    fun resolvesSendStreamWhenClipDataDoesNotContainPdf() {
        val result = ExternalPdfIntentResolver.resolve(
            Intent.ACTION_SEND,
            null,
            "application/pdf",
            listOf("content://provider/image" to "image/png"),
            listOf("content://provider/shared-document" to "application/pdf"),
        )

        assertEquals("shared-document", result?.displayName)
    }

    @Test
    fun resolvesFirstPdfFromSendMultipleStreams() {
        val results = ExternalPdfIntentResolver.resolveAll(
            Intent.ACTION_SEND_MULTIPLE,
            null,
            "application/pdf",
            emptyList(),
            listOf(
                "content://provider/photo" to "image/jpeg",
                "content://provider/first.pdf" to "application/pdf",
                "content://provider/second.pdf" to "application/pdf",
            ),
        )

        assertEquals(listOf("first.pdf", "second.pdf"), results.map { it.displayName })
    }

    @Test
    fun rejectsUnsupportedActionAndMime() {
        assertNull(ExternalPdfIntentResolver.resolve(Intent.ACTION_EDIT, "file:///tmp/report.pdf", null, emptyList()))
        assertNull(ExternalPdfIntentResolver.resolve(Intent.ACTION_VIEW, "file:///tmp/report.txt", "text/plain", emptyList()))
    }

    @Test
    fun rejectsBlankPdfUri() {
        assertNull(
            ExternalPdfIntentResolver.resolve(
                Intent.ACTION_SEND,
                "",
                "application/pdf",
                emptyList(),
            ),
        )
    }

    @Test
    fun deDuplicatesClipAndStreamCandidates() {
        val results = ExternalPdfIntentResolver.resolveAll(
            Intent.ACTION_SEND,
            null,
            null,
            listOf("content://provider/report.pdf" to "application/pdf"),
            listOf("content://provider/report.pdf" to "application/pdf"),
        )

        assertEquals(listOf("report.pdf"), results.map { it.displayName })
    }
}
