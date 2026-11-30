package org.codeforgelabs.pdfworkspace.feature.workspace.explorer

import org.codeforgelabs.pdfworkspace.core.database.entity.RootEntity
import org.codeforgelabs.pdfworkspace.core.filesystem.SafDocument
import org.codeforgelabs.pdfworkspace.core.model.DocumentId

data class BreadcrumbItem(
    val documentId: String?,
    val displayName: String,
)

enum class SortOrder(val label: String) {
    NAME_ASC("Name A–Z"),
    NAME_DESC("Name Z–A"),
    DATE_DESC("Recently modified"),
    SIZE_DESC("Largest first"),
}

enum class ExplorerLoadFailure(val message: String) {
    SAVED_FOLDERS("Couldn't load saved folders."),
    ACCESS_LOST("Folder access was lost. Choose the folder again to restore access."),
    FOLDER_UNAVAILABLE("Couldn't load this folder."),
}

data class ExplorerUiState(
    val authorizedRoots: List<RootEntity> = emptyList(),
    val currentRoot: RootEntity? = null,
    val breadcrumbs: List<BreadcrumbItem> = emptyList(),
    val items: List<SafDocument> = emptyList(),
    val documentIds: Map<String, DocumentId> = emptyMap(),
    val searchQuery: String = "",
    val sortOrder: SortOrder = SortOrder.NAME_ASC,
    val isLoading: Boolean = false,
    val loadFailure: ExplorerLoadFailure? = null,
    val isAddingRoot: Boolean = false,
    val rootError: String? = null,
) {
    val activeDocumentId: String?
        get() = breadcrumbs.lastOrNull()?.documentId

    fun rowKey(item: SafDocument): String = documentIds[item.documentId]?.let { "pdf:${it.value}" }
        ?: "provider:${item.documentId}"

    val filteredItems: List<SafDocument>
        get() {
            val matching = if (searchQuery.isBlank()) {
                items
            } else {
                items.filter { it.displayName.contains(searchQuery, ignoreCase = true) }
            }

            return when (sortOrder) {
                SortOrder.NAME_ASC -> matching.sortedWith(
                    compareBy<SafDocument> { !it.isFolder }
                        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.displayName },
                )
                SortOrder.NAME_DESC -> matching.sortedWith(
                    compareBy<SafDocument> { !it.isFolder }
                        .thenByDescending(String.CASE_INSENSITIVE_ORDER) { it.displayName },
                )
                SortOrder.DATE_DESC -> matching.sortedWith(
                    compareBy<SafDocument> { !it.isFolder }
                        .thenByDescending { it.lastModifiedEpochMs },
                )
                SortOrder.SIZE_DESC -> matching.sortedWith(
                    compareBy<SafDocument> { !it.isFolder }
                        .thenByDescending { it.sizeBytes },
                )
            }
        }
}

