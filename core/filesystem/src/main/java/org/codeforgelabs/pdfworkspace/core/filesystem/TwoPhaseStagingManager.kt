package org.codeforgelabs.pdfworkspace.core.filesystem

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

interface StagingFileOperations {
    fun move(source: Path, destination: Path)

    fun deleteSource(source: File): Boolean
}

private object DefaultStagingFileOperations : StagingFileOperations {
    override fun move(source: Path, destination: Path) {
        Files.move(source, destination)
    }

    override fun deleteSource(source: File): Boolean = source.delete()
}

/**
 * Two-phase staging protocol manager for file operations (docs/03-architecture.md).
 * Invariant: Source file is NEVER deleted until destination is confirmed and checksum verified.
 */
class TwoPhaseStagingManager(
    private val stagingDir: File,
    private val fileOperations: StagingFileOperations = DefaultStagingFileOperations,
) {
    init {
        stagingDir.mkdirs()
    }

    sealed interface StagingResult {
        data class Success(val destinationFile: File, val sha256: String) : StagingResult
        data class ChecksumMismatch(val expected: String, val actual: String) : StagingResult
        data class DestinationConflict(val destinationFile: File) : StagingResult
        data class StagingFailed(val cause: Throwable) : StagingResult
        data class CommitFailed(val cause: Throwable, val sourceIntact: Boolean) : StagingResult
    }

    /**
     * Executes safe two-phase move from [sourceFile] to [destinationFile].
     * If any failure occurs, [sourceFile] is guaranteed to remain untouched.
     */
    fun safeMove(
        sourceFile: File,
        destinationFile: File,
        simulateCorruption: Boolean = false,
        simulateCommitFailure: Boolean = false,
    ): StagingResult {
        if (!sourceFile.exists()) {
            return StagingResult.StagingFailed(IllegalArgumentException("Source file does not exist: ${sourceFile.path}"))
        }
        if (destinationFile.exists()) {
            return StagingResult.DestinationConflict(destinationFile)
        }

        val sourceSha256 = try {
            calculateSha256(sourceFile)
        } catch (failure: Exception) {
            return StagingResult.StagingFailed(failure)
        }
        val stagingFile = try {
            File.createTempFile("stage_", ".stage", stagingDir)
        } catch (failure: Exception) {
            return StagingResult.StagingFailed(failure)
        }

        // Phase 1: Stream to staging
        try {
            FileInputStream(sourceFile).use { input ->
                FileOutputStream(stagingFile).use { output ->
                    input.copyTo(output)
                }
            }

            if (simulateCorruption) {
                // Deliberately corrupt staging file for testing fault injection
                FileOutputStream(stagingFile, true).use { it.write("corrupted_tail".toByteArray()) }
            }

            val stagedSha256 = calculateSha256(stagingFile)
            if (sourceSha256 != stagedSha256) {
                stagingFile.delete()
                return StagingResult.ChecksumMismatch(expected = sourceSha256, actual = stagedSha256)
            }
        } catch (t: Exception) {
            stagingFile.delete()
            return StagingResult.StagingFailed(t)
        }

        // Phase 2: Commit to destination
        if (simulateCommitFailure) {
            stagingFile.delete()
            // Source must remain completely intact!
            return StagingResult.CommitFailed(
                cause = IllegalStateException("Simulated destination write failure"),
                sourceIntact = sourceFile.exists() && calculateSha256(sourceFile) == sourceSha256,
            )
        }

        try {
            destinationFile.parentFile?.mkdirs()
            try {
                fileOperations.move(stagingFile.toPath(), destinationFile.toPath())
            } catch (_: FileAlreadyExistsException) {
                return StagingResult.DestinationConflict(destinationFile)
            } catch (_: IOException) {
                val destinationParent = destinationFile.absoluteFile.parentFile
                    ?: throw IOException("Destination has no parent directory: ${destinationFile.path}")
                val commitFile = Files.createTempFile(destinationParent.toPath(), ".${destinationFile.name}.", ".staging")
                try {
                    Files.copy(stagingFile.toPath(), commitFile, StandardCopyOption.REPLACE_EXISTING)
                    val stagedCommitSha256 = calculateSha256(commitFile.toFile())
                    if (stagedCommitSha256 != sourceSha256) {
                        return StagingResult.ChecksumMismatch(sourceSha256, stagedCommitSha256)
                    }
                    try {
                        fileOperations.move(commitFile, destinationFile.toPath())
                    } catch (_: FileAlreadyExistsException) {
                        return StagingResult.DestinationConflict(destinationFile)
                    }
                } finally {
                    Files.deleteIfExists(commitFile)
                }
            }

            // Verify final destination before touching source
            val finalSha256 = calculateSha256(destinationFile)
            if (finalSha256 != sourceSha256) {
                return StagingResult.ChecksumMismatch(expected = sourceSha256, actual = finalSha256)
            }

            // Phase 3: Finalize and delete source only after verified destination commit
            val currentSourceSha256 = calculateSha256(sourceFile)
            if (currentSourceSha256 != sourceSha256) {
                return StagingResult.ChecksumMismatch(expected = sourceSha256, actual = currentSourceSha256)
            }
            if (!fileOperations.deleteSource(sourceFile) && sourceFile.exists()) {
                return StagingResult.CommitFailed(
                    cause = IOException("Destination committed, but source cleanup failed: ${sourceFile.path}"),
                    sourceIntact = calculateSha256(sourceFile) == sourceSha256,
                )
            }

            return StagingResult.Success(destinationFile, finalSha256)
        } catch (_: FileAlreadyExistsException) {
            return StagingResult.DestinationConflict(destinationFile)
        } catch (t: Exception) {
            return StagingResult.CommitFailed(
                cause = t,
                sourceIntact = sourceFile.exists() && calculateSha256(sourceFile) == sourceSha256,
            )
        } finally {
            stagingFile.delete()
        }
    }

    private fun calculateSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buffer = ByteArray(8192)
            var bytesRead: Int
            while (fis.read(buffer).also { bytesRead = it } != -1) {
                digest.update(buffer, 0, bytesRead)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
