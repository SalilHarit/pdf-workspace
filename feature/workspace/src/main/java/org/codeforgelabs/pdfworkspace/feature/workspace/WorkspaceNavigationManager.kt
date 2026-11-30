package org.codeforgelabs.pdfworkspace.feature.workspace

/**
 * Top-level destination routes in PDF Workspace.
 */
enum class TopLevelDestination {
    HOME,
    EXPLORE,
    WORKSPACE,
    ACTIVITY,
}

/**
 * Breadcrumb element in the Explore folder hierarchy.
 */
data class BreadcrumbItem(
    val folderId: String,
    val displayName: String,
)

/**
 * Internal jump origin anchor for return-to-origin pill navigation.
 */
data class JumpOrigin(
    val documentIdString: String,
    val originPage: Int,
    val originZoom: Float,
)

/**
 * Manages top-level navigation, hierarchical breadcrumbs, and internal jump stacks.
 */
class WorkspaceNavigationManager {

    var currentDestination: TopLevelDestination = TopLevelDestination.HOME
        private set

    private val _breadcrumbs = mutableListOf<BreadcrumbItem>()
    val breadcrumbs: List<BreadcrumbItem> get() = _breadcrumbs.toList()

    private val _jumpStack = ArrayDeque<JumpOrigin>()
    val hasJumpOrigin: Boolean get() = _jumpStack.isNotEmpty()

    fun navigateTo(destination: TopLevelDestination) {
        currentDestination = destination
    }

    // --- Explore Breadcrumbs ---

    fun setRootFolder(rootId: String, rootName: String) {
        _breadcrumbs.clear()
        _breadcrumbs.add(BreadcrumbItem(rootId, rootName))
    }

    fun enterSubfolder(folderId: String, folderName: String) {
        _breadcrumbs.add(BreadcrumbItem(folderId, folderName))
    }

    /**
     * Navigates back to an ancestor breadcrumb item, trimming all descendants.
     */
    fun jumpToBreadcrumb(targetFolderId: String): Boolean {
        val index = _breadcrumbs.indexOfFirst { it.folderId == targetFolderId }
        if (index < 0) return false
        while (_breadcrumbs.size > index + 1) {
            _breadcrumbs.removeAt(_breadcrumbs.size - 1)
        }
        return true
    }

    // --- Reader Internal Jump Navigation ---

    fun recordJump(documentIdString: String, fromPage: Int, fromZoom: Float) {
        _jumpStack.addLast(JumpOrigin(documentIdString, fromPage, fromZoom))
    }

    fun popJumpOrigin(): JumpOrigin? {
        return if (_jumpStack.isNotEmpty()) _jumpStack.removeLast() else null
    }
}

