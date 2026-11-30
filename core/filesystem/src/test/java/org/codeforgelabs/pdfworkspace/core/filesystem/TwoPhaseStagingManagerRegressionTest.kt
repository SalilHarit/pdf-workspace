package org.codeforgelabs.pdfworkspace.core.filesystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Regression and fault-injection test suite for TwoPhaseStagingManager (R29, Invariant 19).
 * Verifies source preservation across injected I/O failures, checksum corruption, and commit failures.
 */
class TwoPhaseStagingManagerRegressionTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var stagingDir: File
    private lateinit var sourceDir: File
    private lateinit var targetDir: File
    private lateinit var manager: TwoPhaseStagingManager

    @Before
    fun setUp() {
        stagingDir = tempFolder.newFolder("staging")
        sourceDir = tempFolder.newFolder("source")
        targetDir = tempFolder.newFolder("target")
        manager = TwoPhaseStagingManager(stagingDir)
    }

    @Test
    fun testSuccessfulMoveVerifiesIntegrityAndCleansSource() {
        val sourceFile = File(sourceDir, "document.pdf").apply { writeText("Sample valid PDF content bytes") }
        val targetFile = File(targetDir, "document.pdf")

        val result = manager.safeMove(sourceFile, targetFile)

        assertTrue("Move should succeed cleanly", result is TwoPhaseStagingManager.StagingResult.Success)
        assertTrue("Destination file must exist", targetFile.exists())
        assertEquals("Sample valid PDF content bytes", targetFile.readText())
        assertEquals(sha256(targetFile), (result as TwoPhaseStagingManager.StagingResult.Success).sha256)
        assertFalse("Source file must be removed only after verified commit", sourceFile.exists())
    }

    @Test
    fun destinationConflictPreservesSourceAndExistingDestination() {
        val sourceFile = File(sourceDir, "report.pdf").apply { writeText("new source bytes") }
        val targetFile = File(targetDir, "report.pdf").apply { writeText("existing destination bytes") }

        val results = List(2) { manager.safeMove(sourceFile, targetFile) }

        assertEquals(
            listOf(
                TwoPhaseStagingManager.StagingResult.DestinationConflict(targetFile),
                TwoPhaseStagingManager.StagingResult.DestinationConflict(targetFile),
            ),
            results,
        )
        assertEquals("new source bytes", sourceFile.readText())
        assertEquals("existing destination bytes", targetFile.readText())
        assertTrue("Rejected operation should clean up staging files", stagingDir.listFiles().isNullOrEmpty())
    }

    @Test
    fun testFaultInjectionStagedCorruptionPreservesSourceIntact() {
        val sourceFile = File(sourceDir, "critical_contract.pdf").apply {
            writeText("Original unmodified legal document content")
        }
        val targetFile = File(targetDir, "critical_contract.pdf")

        // Simulate bit rot / network glitch / truncated stream during staging
        val result = manager.safeMove(sourceFile, targetFile, simulateCorruption = true)

        assertTrue("Checksum mismatch must be flagged", result is TwoPhaseStagingManager.StagingResult.ChecksumMismatch)
        assertTrue("CRITICAL: Source file must remain completely intact", sourceFile.exists())
        assertEquals(
            "Original unmodified legal document content",
            sourceFile.readText()
        )
        assertFalse("Destination file must not be committed with corrupt data", targetFile.exists())
        assertTrue("Corrupt staged bytes must be removed", stagingDir.listFiles().isNullOrEmpty())
    }

    @Test
    fun testFaultInjectionCommitFailurePreservesSourceIntact() {
        val sourceFile = File(sourceDir, "important_paper.pdf").apply {
            writeText("Unpublished research paper draft")
        }
        val targetFile = File(targetDir, "important_paper.pdf")

        // Simulate crash / full disk / revoked permission during destination commit
        val result = manager.safeMove(sourceFile, targetFile, simulateCommitFailure = true)

        assertTrue("Commit failure must be reported", result is TwoPhaseStagingManager.StagingResult.CommitFailed)
        val commitFailed = result as TwoPhaseStagingManager.StagingResult.CommitFailed
        assertTrue("Source file integrity confirmation flag must be true", commitFailed.sourceIntact)
        assertTrue("CRITICAL: Source file must still exist after commit failure", sourceFile.exists())
        assertEquals("Unpublished research paper draft", sourceFile.readText())
        assertTrue("Failed commit staging bytes must be removed", stagingDir.listFiles().isNullOrEmpty())
    }

    @Test
    fun missingSourceFailsWithoutCreatingDestinationOrStage() {
        val sourceFile = File(sourceDir, "missing.pdf")
        val targetFile = File(targetDir, "missing.pdf")

        val result = manager.safeMove(sourceFile, targetFile)

        assertTrue(result is TwoPhaseStagingManager.StagingResult.StagingFailed)
        assertFalse(sourceFile.exists())
        assertFalse(targetFile.exists())
        assertTrue(stagingDir.listFiles().isNullOrEmpty())
    }

    @Test
    fun crossFilesystemFallbackCopiesAndVerifiesBeforeRemovingSource() {
        val sourceFile = File(sourceDir, "fallback.pdf").apply { writeText("verified fallback bytes") }
        val targetFile = File(targetDir, "fallback.pdf")
        val operations = object : StagingFileOperations {
            private var moveCount = 0

            override fun move(source: Path, destination: Path) {
                moveCount++
                if (moveCount == 1) throw IOException("Simulated cross-filesystem move")
                Files.move(source, destination)
            }

            override fun deleteSource(source: File): Boolean = source.delete()
        }

        val result = TwoPhaseStagingManager(stagingDir, operations).safeMove(sourceFile, targetFile)

        assertTrue("Verified fallback should complete", result is TwoPhaseStagingManager.StagingResult.Success)
        assertEquals("verified fallback bytes", targetFile.readText())
        assertEquals(sha256(targetFile), (result as TwoPhaseStagingManager.StagingResult.Success).sha256)
        assertFalse("Source is removed only after fallback destination verification", sourceFile.exists())
        assertTrue(stagingDir.listFiles().isNullOrEmpty())
    }

    @Test
    fun sourceCleanupFailureReportsCommittedCopyAndRetainsSource() {
        val sourceFile = File(sourceDir, "retained.pdf").apply { writeText("source retained bytes") }
        val targetFile = File(targetDir, "retained.pdf")
        val operations = object : StagingFileOperations {
            override fun move(source: Path, destination: Path) {
                Files.move(source, destination)
            }

            override fun deleteSource(source: File): Boolean = false
        }

        val result = TwoPhaseStagingManager(stagingDir, operations).safeMove(sourceFile, targetFile)

        assertTrue(result is TwoPhaseStagingManager.StagingResult.CommitFailed)
        assertTrue((result as TwoPhaseStagingManager.StagingResult.CommitFailed).sourceIntact)
        assertEquals("source retained bytes", sourceFile.readText())
        assertEquals("source retained bytes", targetFile.readText())
        assertTrue(stagingDir.listFiles().isNullOrEmpty())
    }

    @Test
    fun destinationChangedAfterCommitIsReportedWithoutDeletingEitherCopy() {
        val sourceFile = File(sourceDir, "changed.pdf").apply { writeText("original source bytes") }
        val targetFile = File(targetDir, "changed.pdf")
        val operations = object : StagingFileOperations {
            override fun move(source: Path, destination: Path) {
                Files.move(source, destination)
                targetFile.writeText("changed after commit")
            }

            override fun deleteSource(source: File): Boolean = source.delete()
        }

        val result = TwoPhaseStagingManager(stagingDir, operations).safeMove(sourceFile, targetFile)

        assertTrue(result is TwoPhaseStagingManager.StagingResult.ChecksumMismatch)
        assertEquals("original source bytes", sourceFile.readText())
        assertEquals("changed after commit", targetFile.readText())
        assertTrue(stagingDir.listFiles().isNullOrEmpty())
    }

    @Test
    fun sourceChangedDuringCommitIsRetainedAlongsideVerifiedDestination() {
        val sourceFile = File(sourceDir, "source-changed.pdf").apply { writeText("original source bytes") }
        val targetFile = File(targetDir, "source-changed.pdf")
        val operations = object : StagingFileOperations {
            override fun move(source: Path, destination: Path) {
                Files.move(source, destination)
                sourceFile.writeText("source changed concurrently")
            }

            override fun deleteSource(source: File): Boolean = source.delete()
        }

        val result = TwoPhaseStagingManager(stagingDir, operations).safeMove(sourceFile, targetFile)

        assertTrue(result is TwoPhaseStagingManager.StagingResult.ChecksumMismatch)
        assertEquals("source changed concurrently", sourceFile.readText())
        assertEquals("original source bytes", targetFile.readText())
        assertTrue(stagingDir.listFiles().isNullOrEmpty())
    }

    @Test
    fun concurrentMovesToSameDestinationCommitOneAndPreserveTheLoser() {
        repeat(10) { attempt ->
            val firstSource = File(sourceDir, "first-$attempt.pdf").apply { writeText("first bytes $attempt") }
            val secondSource = File(sourceDir, "second-$attempt.pdf").apply { writeText("second bytes $attempt") }
            val destination = File(targetDir, "shared-$attempt.pdf")
            val moveBarrier = CyclicBarrier(2)
            val operations = object : StagingFileOperations {
                override fun move(source: Path, destination: Path) {
                    moveBarrier.await(10, TimeUnit.SECONDS)
                    Files.move(source, destination)
                }

                override fun deleteSource(source: File): Boolean = source.delete()
            }
            val concurrentManager = TwoPhaseStagingManager(stagingDir, operations)
            val executor = Executors.newFixedThreadPool(2)

            try {
                val first = executor.submit<TwoPhaseStagingManager.StagingResult> {
                    concurrentManager.safeMove(firstSource, destination)
                }
                val second = executor.submit<TwoPhaseStagingManager.StagingResult> {
                    concurrentManager.safeMove(secondSource, destination)
                }
                val results = listOf(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS))
                val success = results.filterIsInstance<TwoPhaseStagingManager.StagingResult.Success>()
                val conflicts = results.filterIsInstance<TwoPhaseStagingManager.StagingResult.DestinationConflict>()

                assertEquals("Exactly one commit must win", 1, success.size)
                assertEquals("The competing commit must report a conflict", 1, conflicts.size)
                assertTrue(destination.exists())
                assertEquals(
                    1,
                    listOf(firstSource, secondSource).count { it.exists() },
                )
                val destinationBytes = destination.readText()
                if (destinationBytes == "first bytes $attempt") {
                    assertFalse(firstSource.exists())
                    assertEquals("second bytes $attempt", secondSource.readText())
                } else {
                    assertEquals("second bytes $attempt", destinationBytes)
                    assertEquals("first bytes $attempt", firstSource.readText())
                    assertFalse(secondSource.exists())
                }
                assertTrue(stagingDir.listFiles().isNullOrEmpty())
            } finally {
                executor.shutdownNow()
            }
        }
    }

    private fun sha256(file: File): String =
        MessageDigest.getInstance("SHA-256")
            .digest(file.readBytes())
            .joinToString("") { "%02x".format(it) }
}
