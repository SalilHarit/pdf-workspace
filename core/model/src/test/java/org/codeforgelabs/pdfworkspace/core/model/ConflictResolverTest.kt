package org.codeforgelabs.pdfworkspace.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Unit tests for filename conflict resolution (Keep Both policy, R11).
 */
class ConflictResolverTest {

    @Test
    fun testStandardFilenameCollision() {
        val resolved = ConflictResolver.resolveKeepBoth("report.pdf", setOf("report.pdf"))
        assertEquals("report-1.pdf", resolved)
    }

    @Test
    fun testNumberedFilenameCollisionIncrements() {
        val resolved = ConflictResolver.resolveKeepBoth(
            "invoice-1.pdf",
            setOf("invoice-1.pdf", "invoice.pdf")
        )
        assertEquals("invoice-2.pdf", resolved)
    }

    @Test
    fun testAvoidsExistingSequences() {
        val existing = setOf("data.pdf", "data-1.pdf", "data-2.pdf", "data-3.pdf")
        val resolved = ConflictResolver.resolveKeepBoth("data.pdf", existing)
        assertEquals("data-4.pdf", resolved)
    }

    @Test
    fun testFilenameWithoutExtension() {
        val resolved = ConflictResolver.resolveKeepBoth("README", setOf("README"))
        assertEquals("README-1", resolved)
    }

    @Test
    fun testCompoundExtensionPreservation() {
        val resolved = ConflictResolver.resolveKeepBoth("archive.tar.gz", setOf("archive.tar.gz"))
        assertEquals("archive.tar-1.gz", resolved)
    }
}

