package org.codeforgelabs.pdfworkspace.feature.workspace.explorer

import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.codeforgelabs.pdfworkspace.core.database.entity.RootEntity
import org.codeforgelabs.pdfworkspace.core.filesystem.SafDocument
import org.codeforgelabs.pdfworkspace.feature.workspace.R
import org.codeforgelabs.pdfworkspace.feature.workspace.reader.ReaderDocument

@Composable
fun ExplorerScreen(
    state: ExplorerUiState,
    onSelectRoot: (RootEntity) -> Unit,
    onOpenFolder: (SafDocument) -> Unit,
    onOpenPdf: (ReaderDocument) -> Unit,
    onNavigateToBreadcrumb: (Int) -> Unit,
    onSearch: (String) -> Unit,
    onSort: (SortOrder) -> Unit,
    onRefresh: () -> Unit,
    onRequestAddRoot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) {
            Text("Explore", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            if (state.currentRoot != null) {
                TextButton(onClick = onRequestAddRoot, enabled = !state.isAddingRoot) { Text("Add folder") }
            }
        }
        state.rootError?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        if (state.currentRoot != null) {
            FolderLocation(state, onSelectRoot, onNavigateToBreadcrumb)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp),
            ) {
                TextField(
                    value = state.searchQuery,
                    onValueChange = onSearch,
                    placeholder = { Text("Filter by name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    shape = MaterialTheme.shapes.medium,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.weight(1f).semantics { contentDescription = "Filter by name" },
                )
                SortMenu(state.sortOrder, onSort)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }

        key(state.currentRoot?.id, state.activeDocumentId) {
            FolderContents(state, onOpenFolder, onOpenPdf, onRefresh, onRequestAddRoot, Modifier.weight(1f))
        }
    }
}

@Composable
private fun FolderLocation(
    state: ExplorerUiState,
    onSelectRoot: (RootEntity) -> Unit,
    onNavigateToBreadcrumb: (Int) -> Unit,
) {
    val activeRoot = state.currentRoot ?: return
    val canSwitch = state.authorizedRoots.size > 1
    val nested = state.breadcrumbs.size > 1
    val path = rememberScrollState()
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(state.breadcrumbs, path.maxValue) {
        if (path.maxValue != Int.MAX_VALUE) path.scrollTo(path.maxValue)
    }

    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (canSwitch || nested) {
            Box(modifier = if (nested) Modifier.widthIn(max = 140.dp) else Modifier) {
                TextButton(
                    onClick = { if (canSwitch) expanded = true else onNavigateToBreadcrumb(0) },
                    contentPadding = PaddingValues(end = 8.dp),
                ) {
                    Text(
                        activeRoot.displayName,
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (canSwitch) Text(" ▾")
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    state.authorizedRoots.forEach { root ->
                        DropdownMenuItem(
                            text = { Text(root.displayName) },
                            modifier = Modifier.semantics { selected = root.id == activeRoot.id },
                            trailingIcon = if (root.id == activeRoot.id) { { Text("✓") } } else null,
                            onClick = {
                                expanded = false
                                if (root.id == activeRoot.id) onNavigateToBreadcrumb(0) else onSelectRoot(root)
                            },
                        )
                    }
                }
            }
        } else {
            Text(activeRoot.displayName, style = MaterialTheme.typography.titleSmall)
        }

        if (nested) {
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(path),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (index in 1..state.breadcrumbs.lastIndex) {
                    val crumb = state.breadcrumbs[index]
                    Text("/", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (index == state.breadcrumbs.lastIndex) {
                        Text(
                            crumb.displayName,
                            modifier = Modifier.padding(start = 8.dp).widthIn(max = 176.dp),
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        TextButton(
                            onClick = { onNavigateToBreadcrumb(index) },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Text(
                                crumb.displayName,
                                modifier = Modifier.widthIn(max = 176.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SortMenu(order: SortOrder, onSort: (SortOrder) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }) { Text("Sort") }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            SortOrder.entries.forEach { option ->
                DropdownMenuItem(
                    modifier = Modifier.semantics { selected = option == order },
                    text = { Text(option.label) },
                    trailingIcon = if (option == order) { { Text("✓") } } else null,
                    onClick = {
                        expanded = false
                        onSort(option)
                    },
                )
            }
        }
    }
}

@Composable
private fun FolderContents(
    state: ExplorerUiState,
    onOpenFolder: (SafDocument) -> Unit,
    onOpenPdf: (ReaderDocument) -> Unit,
    onRefresh: () -> Unit,
    onRequestAddRoot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var anchorId by rememberSaveable { mutableStateOf<String?>(null) }
    var anchorOffset by rememberSaveable { mutableStateOf(0) }
    val visibleItems by produceState<List<SafDocument>?>(null, state.items, state.searchQuery, state.sortOrder) {
        value = withContext(Dispatchers.Default) { state.filteredItems }
    }

    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val items = visibleItems
        when {
            state.isLoading -> CircularProgressIndicator()
            state.loadFailure != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(state.loadFailure.message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                when (state.loadFailure) {
                    ExplorerLoadFailure.ACCESS_LOST -> TextButton(
                        onClick = onRequestAddRoot,
                        enabled = !state.isAddingRoot,
                    ) { Text("Choose folder again") }
                    ExplorerLoadFailure.FOLDER_UNAVAILABLE -> TextButton(onClick = onRefresh) { Text("Retry") }
                    ExplorerLoadFailure.SAVED_FOLDERS -> Unit
                }
            }
            state.currentRoot == null -> Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Add a folder to browse its PDFs.", textAlign = TextAlign.Center)
                Button(onClick = onRequestAddRoot, enabled = !state.isAddingRoot) { Text("Add folder") }
            }
            state.items.isEmpty() -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("This folder contains no PDFs or subfolders.", textAlign = TextAlign.Center)
                TextButton(onClick = onRefresh) { Text("Refresh") }
            }
            items == null -> CircularProgressIndicator()
            items.isEmpty() -> Text("No matching files or folders.")
            else -> {
                val listState = remember {
                    val index = items.indexOfFirst { state.rowKey(it) == anchorId || it.documentId == anchorId }
                    LazyListState(index.coerceAtLeast(0), if (index >= 0) anchorOffset else 0)
                }
                LaunchedEffect(listState) {
                    snapshotFlow {
                        val row = listState.layoutInfo.visibleItemsInfo.firstOrNull {
                            it.index == listState.firstVisibleItemIndex
                        }
                        row?.key as? String to listState.firstVisibleItemScrollOffset
                    }.collect { (id, offset) ->
                        if (id != null) {
                            anchorId = id
                            anchorOffset = offset
                        }
                    }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(items, key = state::rowKey, contentType = { it.isFolder }) { item ->
                        val id = state.documentIds[item.documentId]
                        val root = state.currentRoot
                        val open: (() -> Unit)? = when {
                            item.isFolder -> ({ onOpenFolder(item) })
                            id != null && root != null -> ({ onOpenPdf(ReaderDocument(id, root.id, item.displayName)) })
                            else -> null
                        }
                        DocumentListItem(item, open)
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentListItem(item: SafDocument, onOpen: (() -> Unit)?) {
    val size = if (!item.isFolder && item.sizeBytes > 0) {
        Formatter.formatShortFileSize(LocalContext.current, item.sizeBytes)
    } else {
        null
    }
    val row = Modifier.fillMaxWidth().heightIn(min = 52.dp)
    val interaction = if (onOpen != null) {
        row.clickable(role = Role.Button, onClickLabel = if (item.isFolder) "Open folder" else "Open PDF", onClick = onOpen)
    } else {
        row
    }
    Row(
        modifier = interaction.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            painter = painterResource(if (item.isFolder) R.drawable.explore_folder else R.drawable.explore_pdf),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = item.displayName,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (size != null) {
            Text(
                text = size,
                modifier = Modifier.widthIn(max = 88.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
