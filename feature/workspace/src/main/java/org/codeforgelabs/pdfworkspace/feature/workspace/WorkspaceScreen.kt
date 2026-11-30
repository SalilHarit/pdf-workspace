package org.codeforgelabs.pdfworkspace.feature.workspace

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.codeforgelabs.pdfworkspace.feature.workspace.explorer.ExplorerScreen
import org.codeforgelabs.pdfworkspace.feature.workspace.explorer.ExplorerViewModel
import org.codeforgelabs.pdfworkspace.feature.workspace.reader.ReaderDocument
import org.codeforgelabs.pdfworkspace.feature.workspace.reader.ReaderScreen
import org.codeforgelabs.pdfworkspace.feature.workspace.reader.ReaderViewModel

@Composable
fun WorkspaceScreen(
    viewModel: ExplorerViewModel,
    readerViewModel: ReaderViewModel,
    tabs: List<WorkspaceTab>,
    onOpenPdf: (ReaderDocument) -> Unit,
    onSelectTab: (WorkspaceTab) -> Unit,
    onCloseTab: (WorkspaceTab, Boolean) -> Unit,
    onRequestAddRoot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val reader by readerViewModel.uiState.collectAsStateWithLifecycle()
    val screenState = rememberSaveableStateHolder()
    val openReader = reader
    if (openReader != null) {
        BackHandler(onBack = readerViewModel::close)
        Column(modifier) {
            if (tabs.isNotEmpty()) WorkspaceTabStrip(tabs, onSelectTab, onCloseTab)
            ReaderScreen(
                state = openReader,
                onBack = readerViewModel::close,
                onRetry = readerViewModel::retry,
                onVisiblePages = readerViewModel::showPages,
                onVisibleTiles = readerViewModel::showTiles,
                onSetCurrentPage = readerViewModel::setCurrentPage,
                onSetZoom = readerViewModel::setZoom,
                onToggleDoubleTapZoom = readerViewModel::toggleDoubleTapZoom,
                onJumpToPage = readerViewModel::jumpToPage,
                onFollowLink = readerViewModel::followInternalLink,
                onPageRequestHandled = readerViewModel::acknowledgePageRequest,
                onReturnToJumpOrigin = readerViewModel::returnToJumpOrigin,
                modifier = Modifier.weight(1f),
            )
        }
        return
    }

    BackHandler(enabled = state.breadcrumbs.size > 1, onBack = viewModel::navigateBack)
    screenState.SaveableStateProvider("explore") {
        Column(modifier) {
            if (tabs.isNotEmpty()) WorkspaceTabStrip(tabs, onSelectTab, onCloseTab)
            ExplorerScreen(
                state = state,
                onSelectRoot = viewModel::selectRoot,
                onOpenFolder = viewModel::openFolder,
                onOpenPdf = onOpenPdf,
                onNavigateToBreadcrumb = viewModel::navigateToBreadcrumb,
                onSearch = viewModel::setSearchQuery,
                onSort = viewModel::setSortOrder,
                onRefresh = viewModel::refresh,
                onRequestAddRoot = onRequestAddRoot,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
internal fun WorkspaceTabStrip(
    tabs: List<WorkspaceTab>,
    onSelectTab: (WorkspaceTab) -> Unit,
    onCloseTab: (WorkspaceTab, Boolean) -> Unit,
) {
    var pendingDraftClose by remember { mutableStateOf<WorkspaceTab?>(null) }
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEach { tab ->
            TextButton(
                onClick = { onSelectTab(tab) },
                modifier = Modifier.heightIn(min = 48.dp).semantics {
                    selected = tab.isActive
                    role = Role.Tab
                },
            ) {
                Text(
                    text = tab.displayName,
                    color = if (tab.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
            TextButton(
                onClick = {
                    if (tab.hasUnsavedDrafts) {
                        pendingDraftClose = tab
                    } else {
                        onCloseTab(tab, false)
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp).semantics {
                    contentDescription = "Close ${tab.displayName}"
                },
            ) {
                Text("×")
            }
        }
    }
    pendingDraftClose?.let { tab ->
        AlertDialog(
            onDismissRequest = { pendingDraftClose = null },
            title = { Text("Discard unsaved draft?") },
            text = { Text("Closing ${tab.displayName} will discard its unsaved draft. Saving drafts is not available yet.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDraftClose = null
                    onCloseTab(tab, true)
                }) {
                    Text("Discard draft")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDraftClose = null }) {
                    Text("Keep editing")
                }
            },
        )
    }
}
