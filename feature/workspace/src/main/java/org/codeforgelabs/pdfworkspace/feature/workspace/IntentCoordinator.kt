package org.codeforgelabs.pdfworkspace.feature.workspace

import android.os.Bundle
import org.codeforgelabs.pdfworkspace.core.model.DocumentId

/**
 * Logical state of an open document tab in the workspace.
 */
data class WorkspaceTab(
    val id: String,
    val documentId: DocumentId,
    val uriString: String,
    val displayName: String,
    val isActive: Boolean,
    val isSuspended: Boolean,
    val rootId: String = "",
    val hasUnsavedDrafts: Boolean = false,
) {
    val isManaged: Boolean get() = rootId.isNotBlank()
}

/**
 * Coordinates external and internal open intents.
 * Invariant 18: Focus existing tab if document already open; create new tab if distinct.
 */
@Suppress("DEPRECATION")
class IntentCoordinator(initialState: Bundle? = null) {
    private val _tabs = mutableListOf<WorkspaceTab>()

    init {
        val restoredIds = mutableSetOf<String>()
        var activeTabId: String? = null
        initialState?.getParcelableArrayList<Bundle>(SAVED_TABS)?.forEach { bundle ->
            val id = bundle.getString("documentId") ?: return@forEach
            val tabId = bundle.getString("tabId") ?: return@forEach
            val uri = bundle.getString("uri") ?: return@forEach
            val name = bundle.getString("name") ?: return@forEach
            if (tabId in restoredIds) return@forEach
            val documentId = try {
                DocumentId.fromString(id)
            } catch (_: IllegalArgumentException) {
                return@forEach
            }
            val rootId = bundle.getString("rootId").orEmpty()
            val tab = WorkspaceTab(
                id = tabId,
                documentId = documentId,
                uriString = if (rootId.isNotBlank()) managedKey(documentId) else uri,
                displayName = name,
                isActive = bundle.getBoolean("active"),
                isSuspended = bundle.getBoolean("suspended"),
                rootId = rootId,
                hasUnsavedDrafts = bundle.getBoolean("hasUnsavedDrafts"),
            )
            val index = findTab(tab.uriString, tab.isManaged)
            if (index >= 0) {
                if (!tab.isManaged) return@forEach
                // Older versions saved a separate managed tab for each location.
                val first = _tabs[index]
                val preferred = if (tab.isActive) tab else first
                _tabs[index] = preferred.copy(
                    id = first.id,
                    hasUnsavedDrafts = first.hasUnsavedDrafts || tab.hasUnsavedDrafts,
                )
                if (tab.isActive) activeTabId = first.id
            } else {
                _tabs += tab
                if (tab.isActive) activeTabId = tab.id
            }
            restoredIds += tabId
        }
        if (_tabs.isNotEmpty()) {
            val activeIndex = _tabs.indexOfFirst { it.id == activeTabId }.takeIf { it >= 0 } ?: _tabs.lastIndex
            activateTabAt(activeIndex)
        }
    }

    val tabs: List<WorkspaceTab> get() = _tabs.toList()

    fun saveState(): Bundle = Bundle().apply {
        putParcelableArrayList(
            SAVED_TABS,
            ArrayList(_tabs.map { tab ->
                Bundle().apply {
                    putString("tabId", tab.id)
                    putString("documentId", tab.documentId.value.toString())
                    putString("uri", tab.uriString)
                    putString("name", tab.displayName)
                    putString("rootId", tab.rootId)
                    putBoolean("active", tab.isActive)
                    putBoolean("suspended", tab.isSuspended)
                    putBoolean("hasUnsavedDrafts", tab.hasUnsavedDrafts)
                }
            }),
        )
    }

    sealed interface OpenResult {
        data class FocusedExistingTab(val tab: WorkspaceTab) : OpenResult
        data class OpenedNewTab(val tab: WorkspaceTab) : OpenResult
        data class Rejected(val reason: String) : OpenResult
    }

    /** Opens an external PDF by its received URI. */
    fun openDocument(
        uriString: String,
        displayName: String,
        mimeType: String = "application/pdf",
    ): OpenResult {
        if (!mimeType.equals("application/pdf", ignoreCase = true)) {
            return OpenResult.Rejected("Unsupported MIME type: $mimeType. Only PDF is supported.")
        }

        val existingIndex = findTab(uriString, managed = false)
        if (existingIndex >= 0) {
            return OpenResult.FocusedExistingTab(activateTabAt(existingIndex))
        }

        return addTab(DocumentId.random(), uriString, displayName)
    }

    /** Focuses the tab for [documentId] and selects the root the user just browsed. */
    fun openManagedDocument(documentId: DocumentId, rootId: String, displayName: String): OpenResult {
        if (rootId.isBlank()) return OpenResult.Rejected("Managed PDF requires a folder root.")
        val key = managedKey(documentId)
        val index = findTab(key, managed = true)
        if (index >= 0) {
            _tabs[index] = _tabs[index].copy(rootId = rootId, displayName = displayName)
            return OpenResult.FocusedExistingTab(activateTabAt(index))
        }

        return addTab(documentId, key, displayName, rootId)
    }

    private fun addTab(documentId: DocumentId, key: String, displayName: String, rootId: String = ""): OpenResult {
        _tabs += WorkspaceTab(
            id = "tab_${java.util.UUID.randomUUID()}",
            documentId = documentId,
            uriString = key,
            displayName = displayName,
            isActive = true,
            isSuspended = false,
            rootId = rootId,
            hasUnsavedDrafts = false,
        )
        return OpenResult.OpenedNewTab(activateTabAt(_tabs.lastIndex))
    }

    private fun findTab(key: String, managed: Boolean): Int =
        _tabs.indexOfFirst { it.isManaged == managed && it.uriString == key }

    /**
     * Closes the tab with [tabId].
     * Returns false if tab has uncommitted drafts and [force] is false.
     */
    fun closeTab(tabId: String, force: Boolean = false): Boolean {
        val index = _tabs.indexOfFirst { it.id == tabId }
        if (index < 0) return false

        val tab = _tabs[index]
        if (tab.hasUnsavedDrafts && !force) {
            return false // Prompt user to save or discard
        }

        val wasActive = tab.isActive
        _tabs.removeAt(index)

        // If closed tab was active, activate the nearest remaining tab
        if (wasActive && _tabs.isNotEmpty()) {
            val newActiveIndex = index.coerceAtMost(_tabs.size - 1)
            _tabs[newActiveIndex] = _tabs[newActiveIndex].copy(isActive = true, isSuspended = false)
        }
        return true
    }

    fun activateTab(tabId: String): WorkspaceTab? {
        val index = _tabs.indexOfFirst { it.id == tabId }
        if (index < 0) return null
        return activateTabAt(index)
    }

    private fun activateTabAt(index: Int): WorkspaceTab {
        for (i in _tabs.indices) {
            _tabs[i] = _tabs[i].copy(isActive = i == index, isSuspended = i != index)
        }
        return _tabs[index]
    }

    fun markTabDraftStatus(tabId: String, hasDrafts: Boolean) {
        val index = _tabs.indexOfFirst { it.id == tabId }
        if (index >= 0) {
            _tabs[index] = _tabs[index].copy(hasUnsavedDrafts = hasDrafts)
        }
    }

    private companion object {
        const val SAVED_TABS = "workspaceTabs"
        fun managedKey(documentId: DocumentId): String = "managed:${documentId.value}"
    }
}
