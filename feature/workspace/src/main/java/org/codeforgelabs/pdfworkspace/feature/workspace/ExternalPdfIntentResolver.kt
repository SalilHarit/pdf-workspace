package org.codeforgelabs.pdfworkspace.feature.workspace

object ExternalPdfIntentResolver {
    data class Target(val uri: String, val displayName: String, val mimeType: String)

    fun resolve(
        action: String?,
        dataUri: String?,
        dataMimeType: String?,
        clipUris: List<Pair<String, String?>>,
        streamUris: List<Pair<String, String?>> = emptyList(),
    ): Target? = resolveAll(action, dataUri, dataMimeType, clipUris, streamUris).firstOrNull()

    fun resolveAll(
        action: String?,
        dataUri: String?,
        dataMimeType: String?,
        clipUris: List<Pair<String, String?>>,
        streamUris: List<Pair<String, String?>> = emptyList(),
    ): List<Target> {
        if (action !in SUPPORTED_ACTIONS) return emptyList()
        val candidates = when (action) {
            android.content.Intent.ACTION_VIEW -> listOfNotNull(dataUri?.let { it to dataMimeType })
            else -> clipUris + streamUris + listOfNotNull(dataUri?.let { it to dataMimeType })
        }

        return candidates
            .filter { (uri, mime) ->
                uri.isNotBlank() &&
                    (
                        isPdfMime(mime) ||
                            uri.substringBefore('?').substringBefore('#').endsWith(".pdf", ignoreCase = true)
                        )
            }
            .distinctBy { it.first }
            .map { (uri, mime) ->
                val name = uri.substringAfterLast('/').substringBefore('?').substringBefore('#')
                    .let(::decodePathSegment)
                    .ifBlank { "Shared PDF" }
                Target(uri, name, mime?.takeIf(::isPdfMime) ?: "application/pdf")
            }
    }

    private fun isPdfMime(mime: String?): Boolean = mime.equals("application/pdf", ignoreCase = true)

    private fun decodePathSegment(segment: String): String =
        try {
            java.net.URLDecoder.decode(segment.replace("+", "%2B"), Charsets.UTF_8.name())
        } catch (_: IllegalArgumentException) {
            segment
        }

    private val SUPPORTED_ACTIONS = setOf(
        android.content.Intent.ACTION_VIEW,
        android.content.Intent.ACTION_SEND,
        android.content.Intent.ACTION_SEND_MULTIPLE,
    )
}
