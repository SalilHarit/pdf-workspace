package org.codeforgelabs.pdfworkspace.feature.workspace.reader

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import org.codeforgelabs.pdfworkspace.core.pdf.PdfPageLink
import org.codeforgelabs.pdfworkspace.core.pdf.PdfReadFailure
import kotlin.math.ceil
import kotlin.math.roundToInt

internal data class VisiblePageCandidate(val pageIndex: Int, val visiblePixels: Int)

internal fun prioritizeVisiblePages(candidates: List<VisiblePageCandidate>): List<Int> =
    candidates
        .filter { it.visiblePixels > 0 }
        .sortedByDescending { it.visiblePixels }
        .map { it.pageIndex }

private fun LazyListLayoutInfo.visiblePageCandidates(): List<VisiblePageCandidate> =
    visibleItemsInfo.mapNotNull { item ->
        val visiblePixels =
            minOf(item.offset + item.size, viewportEndOffset) -
                maxOf(item.offset, viewportStartOffset)
        if (visiblePixels > 0) VisiblePageCandidate(item.index, visiblePixels) else null
    }

private fun LazyListLayoutInfo.visibleTileRequests(
    viewportWidth: Float,
    viewportHeight: Float,
    horizontalScroll: Int,
    zoom: Float,
    rightToLeft: Boolean,
    aspects: Map<Int, Float>,
): List<ReaderTile> {
    if (zoom < TILE_ZOOM || viewportWidth <= 0f || viewportHeight <= 0f) return emptyList()
    val pageWidth = viewportWidth * zoom
    val viewportLeft = if (rightToLeft) pageWidth - viewportWidth - horizontalScroll else horizontalScroll.toFloat()
    val bucketRatio = ceil(zoom) / zoom
    return visibleItemsInfo.asSequence().sortedByDescending { item ->
        minOf(item.offset + item.size, viewportEndOffset) - maxOf(item.offset, viewportStartOffset)
    }.flatMap { item ->
        val aspect = aspects[item.index] ?: return@flatMap emptySequence()
        val fittedHeight = minOf(viewportWidth / aspect, viewportHeight * 2) * zoom
        val fittedWidth = minOf(pageWidth, fittedHeight * aspect)
        val left = (pageWidth - fittedWidth) / 2
        val top = item.offset + (item.size - fittedHeight) / 2
        visibleTiles(
            item.index,
            fittedWidth * bucketRatio,
            fittedHeight * bucketRatio,
            (viewportLeft - left) / fittedWidth,
            (viewportStartOffset - top) / fittedHeight,
            (viewportLeft + viewportWidth - left) / fittedWidth,
            (viewportEndOffset - top) / fittedHeight,
        ).asSequence()
    }.take(MAX_VISIBLE_TILES).toList()
}

@Composable
fun ReaderScreen(
    state: ReaderUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onVisiblePages: (List<Int>) -> Unit,
    onSetCurrentPage: (Int) -> Unit,
    onSetZoom: (Float) -> Unit,
    onToggleDoubleTapZoom: () -> Unit,
    onJumpToPage: (Int) -> Unit,
    onPageRequestHandled: (Long) -> Unit,
    onReturnToJumpOrigin: () -> Unit,
    modifier: Modifier = Modifier,
    onFollowLink: (Int, Int) -> Unit = { _, target -> onJumpToPage(target) },
    onVisibleTiles: (List<ReaderTile>) -> Unit = {},
) {
    val listState = key(state.document.id) { rememberLazyListState() }

    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextButton(onClick = onBack) { Text("Back") }
            Text(
                state.document.displayName,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (state.hasJumpOrigin) {
                TextButton(onClick = onReturnToJumpOrigin) { Text("Return") }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        val count = state.pageCount
        if (count != null) {
            ReaderPages(
                state,
                count,
                listState,
                onVisiblePages,
                onVisibleTiles,
                onSetCurrentPage,
                onSetZoom,
                onToggleDoubleTapZoom,
                onJumpToPage,
                onFollowLink,
                onPageRequestHandled,
                onRetry,
                Modifier.weight(1f),
            )
        } else {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                val failure = state.failure
                if (failure == null) {
                    CircularProgressIndicator()
                } else {
                    val canRetry = failure == PdfReadFailure.UNAVAILABLE || failure == PdfReadFailure.ACCESS_DENIED
                    ReaderError(failure.message(), if (canRetry) onRetry else null)
                }
            }
        }
    }
}

@Composable
private fun ReaderPages(
    state: ReaderUiState,
    count: Int,
    listState: LazyListState,
    onVisiblePages: (List<Int>) -> Unit,
    onVisibleTiles: (List<ReaderTile>) -> Unit,
    onSetCurrentPage: (Int) -> Unit,
    onSetZoom: (Float) -> Unit,
    onToggleDoubleTapZoom: () -> Unit,
    onJumpToPage: (Int) -> Unit,
    onFollowLink: (Int, Int) -> Unit,
    onPageRequestHandled: (Long) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestVisibilityCallback by rememberUpdatedState(onVisiblePages)
    val latestTileCallback by rememberUpdatedState(onVisibleTiles)
    val latestAspectRatios by rememberUpdatedState(state.pageAspectRatios)
    val latestZoom by rememberUpdatedState(state.zoom)
    val latestSetZoom by rememberUpdatedState(onSetZoom)
    val latestToggleZoom by rememberUpdatedState(onToggleDoubleTapZoom)
    val horizontalScroll = key(state.document.id) { rememberScrollState() }
    var anchorPage by rememberSaveable(state.document.id) { mutableIntStateOf(-1) }
    var anchorAspect by rememberSaveable(state.document.id) { mutableFloatStateOf(1f) }
    var restorationPending by remember(listState, count) { mutableStateOf(true) }
    var showJumpDialog by rememberSaveable(state.document.id) { mutableStateOf(false) }
    var jumpPageText by rememberSaveable(state.document.id) { mutableStateOf("") }

    val request = state.pageRequest
    LaunchedEffect(listState, count, request) {
        if (request != null) {
            listState.scrollToItem(request.page.coerceIn(0, count - 1))
            restorationPending = false
            onPageRequestHandled(request.id)
        } else if (restorationPending) {
            val restored = state.currentPage.coerceIn(0, count - 1)
            if (restored != listState.firstVisibleItemIndex) listState.scrollToItem(restored)
            restorationPending = false
        }
    }

    LaunchedEffect(listState, count) {
        snapshotFlow { prioritizeVisiblePages(listState.layoutInfo.visiblePageCandidates()) }
            .filter { it.isNotEmpty() }
            .collect { latestVisibilityCallback(it) }
    }
    LaunchedEffect(listState) {
        snapshotFlow {
            val index = listState.firstVisibleItemIndex
            latestAspectRatios[index]?.let { index to it }
        }.filterNotNull().collect { (index, aspect) ->
            anchorPage = index
            anchorAspect = aspect
        }
    }

    val currentPage by remember(listState) {
        derivedStateOf {
            val layout = listState.layoutInfo
            layout.visiblePageCandidates().maxByOrNull { it.visiblePixels }?.pageIndex
                ?: listState.firstVisibleItemIndex
        }
    }

    LaunchedEffect(currentPage, restorationPending, request) {
        if (!restorationPending && request == null && listState.layoutInfo.visibleItemsInfo.isNotEmpty()) {
            onSetCurrentPage(currentPage.coerceIn(0, count - 1))
        }
    }

    Column(modifier) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        var pinchZoom: Float? = null
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.count { it.pressed } >= 2) {
                                val zoom = ReaderZoom.coerce((pinchZoom ?: latestZoom) * event.calculateZoom())
                                pinchZoom = zoom
                                latestSetZoom(zoom)
                            }
                            if (pinchZoom != null) event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { latestToggleZoom() })
                },
        ) {
            val viewportWidth = maxWidth
            val pageWidth = viewportWidth * state.zoom
            val contentWidth = maxOf(viewportWidth, pageWidth)
            val minimumPageHeight = maxHeight / 4
            val maximumFitHeight = maxHeight * 2
            val widthPx = with(LocalDensity.current) { viewportWidth.toPx() }
            val heightPx = with(LocalDensity.current) { maxHeight.toPx() }
            val rightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
            LaunchedEffect(request, listState, horizontalScroll, widthPx, heightPx, state.pageAspectRatios, state.zoom) {
                if (request == null || (request.targetX == null && request.targetY == null)) return@LaunchedEffect
                val page = request.page.coerceIn(0, count - 1)
                val aspect = state.pageAspectRatios[page] ?: state.defaultPageAspectRatio
                val pageWidthPx = widthPx * state.zoom
                val pageHeightPx = minOf(widthPx / aspect, heightPx * 2f) * state.zoom
                val targetY = request.targetY?.coerceIn(0f, 1f)
                if (targetY != null) {
                    val offset = (targetY * pageHeightPx - heightPx / 3f).roundToInt().coerceAtLeast(0)
                    listState.scrollToItem(page, offset)
                }
                val targetX = request.targetX?.coerceIn(0f, 1f)
                if (targetX != null) {
                    val fittedWidthPx = minOf(pageWidthPx, pageHeightPx * aspect)
                    val pageLeftPx = (pageWidthPx - fittedWidthPx) / 2f
                    val targetXPx = pageLeftPx + targetX * fittedWidthPx
                    val scroll = (targetXPx - widthPx / 2f).roundToInt()
                    horizontalScroll.scrollTo(scroll.coerceIn(0, horizontalScroll.maxValue))
                }
            }
            LaunchedEffect(listState, horizontalScroll, widthPx, heightPx, rightToLeft) {
                snapshotFlow {
                    listState.layoutInfo.visibleTileRequests(
                        widthPx, heightPx, horizontalScroll.value, latestZoom, rightToLeft, latestAspectRatios,
                    )
                }.collect { latestTileCallback(it) }
            }
            Box(Modifier.fillMaxSize().horizontalScroll(horizontalScroll)) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.width(contentWidth).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                ) {
                    items(count, key = { it }) { index ->
                        val aspect = state.pageAspectRatios[index]
                            ?: if (index == anchorPage) anchorAspect else state.defaultPageAspectRatio
                        val pageHeight = minOf(viewportWidth / aspect, maximumFitHeight) * state.zoom
                        Box(
                            Modifier.fillMaxWidth().height(maxOf(pageHeight, minimumPageHeight)),
                            contentAlignment = Alignment.Center,
                        ) {
                            PageView(
                                index = index,
                                bitmap = state.visiblePages[index],
                                failed = index in state.failedPages,
                                onRetry = onRetry,
                                links = state.visibleLinks[index].orEmpty(),
                                tiles = if (state.zoom >= TILE_ZOOM) {
                                    state.visibleTiles.filterKeys { it.pageIndex == index }
                                } else {
                                    emptyMap()
                                },
                                onFollowLink = { target -> onFollowLink(index, target) },
                                onDoubleTap = onToggleDoubleTapZoom,
                                modifier = Modifier.width(pageWidth).height(pageHeight),
                            )
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { onSetZoom(state.zoom - 0.25f) }) { Text("−") }
            Text(
                text = "Page ${currentPage.coerceIn(0, count - 1) + 1} of $count",
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = { onSetZoom(state.zoom + 0.25f) }) { Text("+") }
            TextButton(onClick = { onSetZoom(1f) }) { Text("${(state.zoom * 100).toInt()}%") }
            TextButton(onClick = {
                jumpPageText = (currentPage + 1).toString()
                showJumpDialog = true
            }) { Text("Go") }
        }
        if (showJumpDialog) {
            AlertDialog(
                onDismissRequest = { showJumpDialog = false },
                title = { Text("Go to page") },
                text = {
                    OutlinedTextField(
                        value = jumpPageText,
                        onValueChange = { jumpPageText = it.filter(Char::isDigit) },
                        label = { Text("Page (1-$count)") },
                        singleLine = true,
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        jumpPageText.toIntOrNull()?.minus(1)?.let(onJumpToPage)
                        showJumpDialog = false
                    }) { Text("Go") }
                },
                dismissButton = {
                    TextButton(onClick = { showJumpDialog = false }) { Text("Cancel") }
                },
            )
        }
    }
}

@Composable
private fun PageView(
    index: Int,
    bitmap: Bitmap?,
    failed: Boolean,
    onRetry: () -> Unit,
    links: List<PdfPageLink>,
    tiles: Map<ReaderTile, Bitmap>,
    onFollowLink: (Int) -> Unit,
    onDoubleTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (bitmap != null) {
        val image = remember(bitmap) { bitmap.asImageBitmap() }
        val tileImages = remember(tiles) { tiles.mapValues { it.value.asImageBitmap() } }
        if (links.isEmpty()) {
            Image(
                image, "PDF page ${index + 1}", modifier.drawPdfTiles(image, tileImages),
                contentScale = ContentScale.Fit,
            )
            return
        }
        val followLink by rememberUpdatedState(onFollowLink)
        val doubleTap by rememberUpdatedState(onDoubleTap)
        BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
            val aspect = bitmap.width.toFloat() / bitmap.height
            val imageWidth = minOf(maxWidth, maxHeight * aspect)
            val imageHeight = imageWidth / aspect
            Box(Modifier.size(imageWidth, imageHeight)) {
                Image(
                    image, "PDF page ${index + 1}", Modifier.fillMaxSize().drawPdfTiles(image, tileImages, fit = false),
                    contentScale = ContentScale.FillBounds,
                )
                for (link in links) {
                    link.bounds.forEachIndexed { region, bounds ->
                        val label = "Jump to page ${link.targetPage + 1}"
                        val accessibility = if (region == 0) {
                            Modifier.semantics {
                                contentDescription = label
                                role = Role.Button
                                onClick(label) {
                                    followLink(link.targetPage)
                                    true
                                }
                            }
                        } else {
                            Modifier
                        }
                        Box(
                            Modifier
                                .absoluteOffset(imageWidth * bounds.left, imageHeight * bounds.top)
                                .size(imageWidth * (bounds.right - bounds.left), imageHeight * (bounds.bottom - bounds.top))
                                .pointerInput(link.targetPage) {
                                    detectTapGestures(
                                        onDoubleTap = { doubleTap() },
                                        onTap = { point ->
                                            if (point.x >= 0 && point.x < size.width && point.y >= 0 && point.y < size.height) {
                                                followLink(link.targetPage)
                                            }
                                        },
                                    )
                                }
                                .then(accessibility),
                        )
                    }
                }
            }
        }
    } else {
        Box(
            modifier.background(MaterialTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (failed) ReaderError("Couldn't render page ${index + 1}.", onRetry)
            else CircularProgressIndicator(Modifier.padding(12.dp))
        }
    }
}

private fun Modifier.drawPdfTiles(
    preview: ImageBitmap,
    tiles: Map<ReaderTile, ImageBitmap>,
    fit: Boolean = true,
): Modifier {
    if (tiles.isEmpty()) return this
    return drawWithContent {
        drawContent()
        val scale = minOf(size.width / preview.width, size.height / preview.height)
        val width = if (fit) preview.width * scale else size.width
        val height = if (fit) preview.height * scale else size.height
        val originX = ((size.width - width) / 2).roundToInt()
        val originY = ((size.height - height) / 2).roundToInt()
        for ((tile, image) in tiles) {
            val region = tile.region
            val left = (region.left * width).roundToInt()
            val top = (region.top * height).roundToInt()
            val right = (region.right * width).roundToInt()
            val bottom = (region.bottom * height).roundToInt()
            if (right > left && bottom > top) {
                drawImage(
                    image,
                    dstOffset = IntOffset(originX + left, originY + top),
                    dstSize = IntSize(right - left, bottom - top),
                )
            }
        }
    }
}

@Composable
private fun ReaderError(message: String, onRetry: (() -> Unit)?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        if (onRetry != null) TextButton(onClick = onRetry) { Text("Retry") }
    }
}

private fun PdfReadFailure.message(): String = when (this) {
    PdfReadFailure.ACCESS_DENIED -> "Access was lost. Go back and restore folder access."
    PdfReadFailure.UNAVAILABLE -> "Couldn't open this file. Check that it's still available."
    PdfReadFailure.PASSWORD_OR_SECURITY -> "This PDF requires a password or uses unsupported encryption."
    PdfReadFailure.NON_SEEKABLE -> "This provider doesn't support direct PDF reading. Try a local copy."
    PdfReadFailure.INVALID_PDF -> "This PDF couldn't be read. Try another copy."
}
