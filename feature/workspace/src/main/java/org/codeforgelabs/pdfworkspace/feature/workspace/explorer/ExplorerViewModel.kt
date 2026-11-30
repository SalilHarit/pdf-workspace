package org.codeforgelabs.pdfworkspace.feature.workspace.explorer

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.codeforgelabs.pdfworkspace.core.database.DocumentMetadataRepository
import org.codeforgelabs.pdfworkspace.core.database.ObservedPdf
import org.codeforgelabs.pdfworkspace.core.database.entity.RootEntity
import org.codeforgelabs.pdfworkspace.core.filesystem.SafDocument
import org.codeforgelabs.pdfworkspace.core.filesystem.SafTreeTraverser

class ExplorerViewModel(
    private val roots: ExplorerRootRepository,
    private val safTreeTraverser: SafTreeTraverser,
    private val metadata: DocumentMetadataRepository,
    private val savedState: SavedStateHandle,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ExplorerUiState(isLoading = true))
    val uiState = _uiState.asStateFlow()
    private var folderLoad: Job? = null
    private var rootRegistration: Job? = null

    init {
        viewModelScope.launch {
            roots.roots.catch {
                _uiState.update { it.copy(isLoading = false, loadFailure = ExplorerLoadFailure.SAVED_FOLDERS) }
            }.collect { authorized ->
                _uiState.update { it.copy(authorizedRoots = authorized) }
                val current = _uiState.value.currentRoot
                val matching = authorized.firstOrNull { it.id == current?.id }
                val savedRootId = savedState.get<String>("root")
                val restored = authorized.firstOrNull { it.id == savedRootId }
                when {
                    matching != null -> _uiState.update { it.copy(currentRoot = matching) }
                    restored != null -> restoreRoot(restored)
                    authorized.isNotEmpty() -> selectRoot(authorized.first())
                    else -> _uiState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    fun selectRoot(root: RootEntity) {
        if (_uiState.value.currentRoot?.id == root.id) return
        openPath(root, listOf(BreadcrumbItem(null, root.displayName)))
    }

    fun openFolder(folder: SafDocument) {
        val current = _uiState.value
        val root = current.currentRoot ?: return
        if (!folder.isFolder || current.isLoading) return
        openPath(root, current.breadcrumbs + BreadcrumbItem(folder.documentId, folder.displayName))
    }

    fun navigateToBreadcrumb(index: Int) {
        val current = _uiState.value
        val root = current.currentRoot ?: return
        if (index !in 0 until current.breadcrumbs.lastIndex) return
        openPath(root, current.breadcrumbs.take(index + 1))
    }

    fun navigateBack() = navigateToBreadcrumb(_uiState.value.breadcrumbs.lastIndex - 1)

    fun setSearchQuery(query: String) {
        savedState["query"] = query
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setSortOrder(order: SortOrder) {
        savedState["sort"] = order.name
        _uiState.update { it.copy(sortOrder = order) }
    }

    fun refresh() {
        val current = _uiState.value
        val root = current.currentRoot ?: return
        loadFolder(root, current.activeDocumentId)
    }

    fun registerRoot(treeUri: Uri, resultFlags: Int) {
        if (rootRegistration?.isActive == true) return
        _uiState.update { it.copy(rootError = null, isAddingRoot = true) }
        rootRegistration = viewModelScope.launch {
            try {
                val root = withContext(ioDispatcher) { roots.authorize(treeUri, resultFlags) }
                if (_uiState.value.currentRoot?.id == root.id) refresh() else selectRoot(root)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(rootError = "Couldn't save folder access. Choose the folder again.") }
            } finally {
                _uiState.update { it.copy(isAddingRoot = false) }
            }
        }
    }

    fun dismissRootError() {
        _uiState.update { it.copy(rootError = null) }
    }

    private fun restoreRoot(root: RootEntity) {
        val ids = savedState.get<ArrayList<String>>("folderIds").orEmpty()
        val names = savedState.get<ArrayList<String>>("folderNames").orEmpty()
        val path = listOf(BreadcrumbItem(null, root.displayName)) + ids.zip(names, ::BreadcrumbItem)
        openPath(root, path, savedState.get<String>("query").orEmpty())
    }

    private fun openPath(root: RootEntity, path: List<BreadcrumbItem>, query: String = "") {
        val folders = path.drop(1)
        savedState["root"] = root.id
        savedState["folderIds"] = ArrayList(folders.mapNotNull { it.documentId })
        savedState["folderNames"] = ArrayList(folders.map { it.displayName })
        savedState["query"] = query
        _uiState.update {
            it.copy(
                currentRoot = root,
                breadcrumbs = path,
                searchQuery = query,
                sortOrder = SortOrder.entries.firstOrNull { order -> order.name == savedState.get<String>("sort") }
                    ?: SortOrder.NAME_ASC,
                items = emptyList(),
                documentIds = emptyMap(),
            )
        }
        loadFolder(root, path.last().documentId)
    }

    private fun loadFolder(root: RootEntity, documentId: String?) {
        folderLoad?.cancel()
        _uiState.update { it.copy(isLoading = true, loadFailure = null) }
        folderLoad = viewModelScope.launch {
            try {
                val (items, ids) = withContext(ioDispatcher) {
                    val supported = safTreeTraverser.queryChildren(root.treeUri, documentId)
                        .filter { it.isFolder || it.isPdf }
                        .distinctBy { it.documentId }
                    val pdfs = supported.filterNot { it.isFolder }.map { pdf ->
                        ObservedPdf(
                            providerDocumentId = pdf.documentId,
                            uri = safTreeTraverser.buildDocumentUri(root.treeUri, pdf.documentId),
                            displayName = pdf.displayName,
                            mimeType = pdf.mimeType,
                            sizeBytes = pdf.sizeBytes,
                            modifiedAtEpochMs = pdf.lastModifiedEpochMs,
                        )
                    }
                    val authority = requireNotNull(Uri.parse(root.treeUri).encodedAuthority)
                    supported to metadata.recordFolder(root.id, authority, pdfs)
                }
                _uiState.update { it.copy(items = items, documentIds = ids, isLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                showFolderError(ExplorerLoadFailure.ACCESS_LOST)
            } catch (_: Exception) {
                showFolderError(ExplorerLoadFailure.FOLDER_UNAVAILABLE)
            }
        }
    }

    private fun showFolderError(failure: ExplorerLoadFailure) {
        _uiState.update { it.copy(items = emptyList(), documentIds = emptyMap(), isLoading = false, loadFailure = failure) }
    }
}
