package org.codeforgelabs.pdfworkspace.core.model

/**
 * Utility for resolving filename collisions according to the non-destructive
 * "Keep Both" policy (R11, ADR-007).
 *
 * Example:
 * - "invoice.pdf" -> "invoice-1.pdf"
 * - "invoice-1.pdf" -> "invoice-2.pdf"
 * - "archive.tar.gz" -> "archive-1.tar.gz"
 * - "no_extension" -> "no_extension-1"
 */
object ConflictResolver {

    private val NUMBERED_SUFFIX_REGEX = Regex("^(.*?)-(\\d+)$")

    /**
     * Given an existing [targetName] that collides with a destination file,
     * returns a new distinct filename by incrementing the numerical suffix.
     * Checks against [existingNames] set to avoid recursive collisions.
     */
    fun resolveKeepBoth(
        targetName: String,
        existingNames: Set<String> = emptySet(),
    ): String {
        val (baseName, extension) = splitNameAndExtension(targetName)
        var candidateBase = baseName
        var candidateSuffix = 1

        val match = NUMBERED_SUFFIX_REGEX.matchEntire(baseName)
        if (match != null) {
            candidateBase = match.groupValues[1]
            candidateSuffix = match.groupValues[2].toIntOrNull()?.plus(1) ?: 1
        }

        while (true) {
            val candidateName = if (extension.isEmpty()) {
                "$candidateBase-$candidateSuffix"
            } else {
                "$candidateBase-$candidateSuffix.$extension"
            }
            if (candidateName !in existingNames) {
                return candidateName
            }
            candidateSuffix++
        }
    }

    private fun splitNameAndExtension(filename: String): Pair<String, String> {
        val dotIndex = filename.lastIndexOf('.')
        return if (dotIndex > 0 && dotIndex < filename.length - 1) {
            filename.substring(0, dotIndex) to filename.substring(dotIndex + 1)
        } else {
            filename to ""
        }
    }
}

