package org.codeforgelabs.pdfworkspace.feature.workspace.reader

import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import androidx.core.os.bundleOf
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.codeforgelabs.pdfworkspace.core.database.DocumentMetadataRepository
import org.codeforgelabs.pdfworkspace.core.model.DocumentId
import org.codeforgelabs.pdfworkspace.core.pdf.PdfPageLink
import org.codeforgelabs.pdfworkspace.core.pdf.PdfPageRenderer
import org.codeforgelabs.pdfworkspace.core.pdf.PdfPages
import org.codeforgelabs.pdfworkspace.core.pdf.PdfRasterQuality
import org.codeforgelabs.pdfworkspace.core.pdf.PdfReadFailure
import org.codeforgelabs.pdfworkspace.feature.workspace.JumpOrigin

object ReaderZoom {
    const val MIN = 0.5f
    const val MAX = 5f
    fun coerce(value: Float): Float = if (value.isFinite()) value.coerceIn(MIN, MAX) else 1f
}

internal data class ReaderPosition(val page: Int, val zoom: Float)

internal object ReaderPositionStore {
    private const val POSITIONS = "readingPositions"

    fun managedKey(document: ReaderDocument): String = "document:${document.id.value}"

    fun externalKey(uri: Uri): String = "uri:$uri"

    fun restore(
        savedState: SavedStateHandle,
        key: String,
        legacy: Bundle?,
    ): ReaderPosition {
        val saved = savedState.get<Bundle>(POSITIONS)?.getBundle(key) ?: legacy
        return ReaderPosition(
            page = saved?.getInt("page", 0)?.coerceAtLeast(0) ?: 0,
            zoom = saved?.getFloat("zoom", 1f)?.let(ReaderZoom::coerce) ?: 1f,
        )
    }

    fun save(savedState: SavedStateHandle, key: String, position: ReaderPosition) {
        val positions = (savedState.get<Bundle>(POSITIONS) ?: Bundle()).let(::Bundle)
        positions.putBundle(
            key,
            bundleOf(
                "page" to position.page.coerceAtLeast(0),
                "zoom" to ReaderZoom.coerce(position.zoom),
            ),
        )
        savedState[POSITIONS] = positions
    }
}

data class ReaderDocument(val id: DocumentId, val rootId: String, val displayName: String)

data class ReaderPageRequest(
    val page: Int,
    val id: Long,
    val targetX: Float? = null,
    val targetY: Float? = null,
)

data class ReaderUiState(
    val document: ReaderDocument,
    val pageCount: Int? = null,
    val defaultPageAspectRatio: Float = 1f,
    val visiblePages: Map<Int, Bitmap> = emptyMap(),
    val visibleLinks: Map<Int, List<PdfPageLink>> = emptyMap(),
    val visibleTiles: Map<ReaderTile, Bitmap> = emptyMap(),
    val pageAspectRatios: Map<Int, Float> = emptyMap(),
    val failedPages: Set<Int> = emptySet(),
    val currentPage: Int = 0,
    val zoom: Float = 1f,
    val hasJumpOrigin: Boolean = false,
    val pageRequest: ReaderPageRequest? = null,
    val failure: PdfReadFailure? = null,
)

class ReaderViewModel(
    private val metadata: DocumentMetadataRepository,
    private val renderer: PdfPageRenderer,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val _uiState = MutableStateFlow<ReaderUiState?>(null)
    val uiState = _uiState.asStateFlow()
    private val viewport = MutableStateFlow(ReaderViewport())
    private var renderJob: Job? = null
    private var pageRequestId = 0L
    private val jumpStack = ArrayDeque<JumpOrigin>()

    init {
        savedState.get<Bundle>(OPEN_DOCUMENT)?.let { bundle ->
            val id = bundle.getString("id")
            val root = bundle.getString("root")
            val name = bundle.getString("name")
            val externalUri = bundle.getString("uri")
            if (externalUri != null && id != null && name != null) {
                openExternal(ReaderDocument(DocumentId.fromString(id), root.orEmpty(), name), Uri.parse(externalUri))
            } else if (id != null && root != null && name != null) {
                open(ReaderDocument(DocumentId.fromString(id), root, name))
            }
        }
    }

    fun open(document: ReaderDocument) {
        renderJob?.cancel()
        viewport.value = ReaderViewport()
        val legacy = savedState.get<Bundle>(OPEN_DOCUMENT)?.takeIf { bundle ->
            bundle.getString("id") == document.id.value.toString()
        }
        val position = ReaderPositionStore.restore(
            savedState,
            ReaderPositionStore.managedKey(document),
            legacy,
        )
        savedState[OPEN_DOCUMENT] = bundleOf(
            "id" to document.id.value.toString(),
            "root" to document.rootId,
            "name" to document.displayName,
            "page" to position.page,
            "zoom" to position.zoom,
        )
        _uiState.value = ReaderUiState(document, currentPage = position.page, zoom = position.zoom)
        restoreJumpOrigins(document.id.value.toString())
        renderJob = viewModelScope.launch {
            val failure = try {
                val location = metadata.findLocation(document.id, document.rootId)
                if (location == null) {
                    PdfReadFailure.UNAVAILABLE
                } else {
                    renderer.useDocument(Uri.parse(location), ::renderViewport)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                PdfReadFailure.UNAVAILABLE
            }
            if (failure != null) _uiState.value = ReaderUiState(document, failure = failure)
        }
    }

    fun openExternal(document: ReaderDocument, uri: Uri) {
        renderJob?.cancel()
        viewport.value = ReaderViewport()
        val legacy = savedState.get<Bundle>(OPEN_DOCUMENT)
            ?.takeIf { it.getString("uri") == uri.toString() }
        val position = ReaderPositionStore.restore(
            savedState,
            ReaderPositionStore.externalKey(uri),
            legacy,
        )
        savedState[OPEN_DOCUMENT] = bundleOf(
            "id" to document.id.value.toString(),
            "root" to document.rootId,
            "name" to document.displayName,
            "uri" to uri.toString(),
            "page" to position.page,
            "zoom" to position.zoom,
        )
        _uiState.value = ReaderUiState(document, currentPage = position.page, zoom = position.zoom)
        restoreJumpOrigins(document.id.value.toString())
        renderJob = viewModelScope.launch {
            val failure = try {
                renderer.useDocument(uri, ::renderViewport)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                PdfReadFailure.UNAVAILABLE
            }
            if (failure != null) _uiState.value = ReaderUiState(document, failure = failure)
        }
    }

    fun showPages(indices: List<Int>) {
        viewport.update { it.copy(indices = indices) }
    }

    fun showTiles(tiles: List<ReaderTile>) {
        viewport.update { it.copy(tiles = tiles) }
    }

    fun setCurrentPage(page: Int) {
        val state = _uiState.value ?: return
        if (state.pageRequest != null || state.currentPage == page) return
        _uiState.value = state.copy(currentPage = page)
        updateSavedReadingState(page = page)
    }

    fun setZoom(zoom: Float) {
        val state = _uiState.value ?: return
        val coerced = ReaderZoom.coerce(zoom)
        if (state.zoom == coerced) return
        _uiState.value = state.copy(zoom = coerced)
        updateSavedReadingState(zoom = coerced)
    }

    fun toggleDoubleTapZoom() {
        val next = if ((_uiState.value?.zoom ?: 1f) > 1f) 1f else 2f
        setZoom(next)
    }

    fun jumpToPage(targetPage: Int) {
        val state = _uiState.value ?: return
        val pageCount = state.pageCount ?: return
        val page = targetPage.coerceIn(0, pageCount - 1)
        jump(state, state.currentPage, page)
    }

    fun followInternalLink(sourcePage: Int, targetPage: Int) {
        val state = _uiState.value ?: return
        val link = state.visibleLinks[sourcePage]?.firstOrNull { it.targetPage == targetPage } ?: return
        jump(state, sourcePage, link)
    }

    private fun jump(state: ReaderUiState, sourcePage: Int, targetPage: Int) {
        jump(state, sourcePage, PdfPageLink(targetPage, emptyList()))
    }

    private fun jump(state: ReaderUiState, sourcePage: Int, link: PdfPageLink) {
        if (jumpStack.size >= MAX_JUMP_ORIGINS) jumpStack.removeFirst()
        jumpStack.addLast(JumpOrigin(state.document.id.value.toString(), sourcePage, state.zoom))
        val zoom = link.targetZoom?.let(ReaderZoom::coerce) ?: state.zoom
        requestPage(
            state,
            link.targetPage,
            zoom,
            targetX = link.targetX,
            targetY = link.targetY,
        )
    }

    fun returnToJumpOrigin() {
        val state = _uiState.value ?: return
        val origin = jumpStack.removeLastOrNull() ?: return
        if (origin.documentIdString != state.document.id.value.toString()) {
            jumpStack.addLast(origin)
            return
        }
        val page = origin.originPage.coerceIn(0, (state.pageCount ?: 1) - 1)
        requestPage(state, page, origin.originZoom)
    }

    fun acknowledgePageRequest(id: Long) {
        _uiState.update { state ->
            if (state?.pageRequest?.id == id) state.copy(pageRequest = null) else state
        }
    }

    private fun requestPage(
        state: ReaderUiState,
        page: Int,
        zoom: Float,
        targetX: Float? = null,
        targetY: Float? = null,
    ) {
        _uiState.value = state.copy(
            currentPage = page,
            zoom = zoom,
            hasJumpOrigin = jumpStack.isNotEmpty(),
            pageRequest = ReaderPageRequest(page, ++pageRequestId, targetX, targetY),
        )
        updateSavedReadingState(page = page, zoom = zoom)
        persistJumpOrigins()
    }

    fun retry() {
        val document = _uiState.value?.document ?: return
        val externalUri = savedState.get<Bundle>(OPEN_DOCUMENT)
            ?.takeIf { it.getString("id") == document.id.value.toString() }
            ?.getString("uri")
        if (externalUri == null) {
            open(document)
        } else {
            openExternal(document, Uri.parse(externalUri))
        }
    }

    private fun updateSavedReadingState(page: Int? = null, zoom: Float? = null) {
        val bundle = savedState.get<Bundle>(OPEN_DOCUMENT) ?: return
        val nextPosition = ReaderPosition(
            page = page ?: bundle.getInt("page", 0),
            zoom = zoom ?: bundle.getFloat("zoom", 1f),
        )
        val uri = bundle.getString("uri")
        val key = if (uri != null) {
            ReaderPositionStore.externalKey(Uri.parse(uri))
        } else {
            "document:${bundle.getString("id")}"
        }
        ReaderPositionStore.save(savedState, key, nextPosition)
        savedState[OPEN_DOCUMENT] = bundleOf(
            "id" to bundle.getString("id"),
            "root" to bundle.getString("root"),
            "name" to bundle.getString("name"),
            "uri" to bundle.getString("uri"),
            "page" to nextPosition.page,
            "zoom" to nextPosition.zoom,
        )
    }

    private fun restoreJumpOrigins(documentId: String) {
        jumpStack.clear()
        savedState.get<ArrayList<Bundle>>(JUMP_ORIGINS)?.takeLast(MAX_JUMP_ORIGINS)?.forEach { bundle ->
            val id = bundle.getString("documentId") ?: return@forEach
            if (id == documentId) {
                jumpStack.addLast(
                    JumpOrigin(
                        documentIdString = id,
                        originPage = bundle.getInt("page", 0).coerceAtLeast(0),
                        originZoom = bundle.getFloat("zoom", 1f).let(ReaderZoom::coerce),
                    ),
                )
            }
        }
        _uiState.update { it?.copy(hasJumpOrigin = jumpStack.isNotEmpty()) }
    }

    private fun persistJumpOrigins() {
        val bundles = ArrayList<Bundle>(jumpStack.size)
        jumpStack.forEach { origin ->
            bundles += bundleOf(
                "documentId" to origin.documentIdString,
                "page" to origin.originPage.coerceAtLeast(0),
                "zoom" to ReaderZoom.coerce(origin.originZoom),
            )
        }
        savedState[JUMP_ORIGINS] = bundles
    }

    fun close() {
        renderJob?.cancel()
        viewport.value = ReaderViewport()
        jumpStack.clear()
        savedState.remove<Bundle>(OPEN_DOCUMENT)
        savedState.remove<ArrayList<Bundle>>(JUMP_ORIGINS)
        _uiState.value = null
    }

    private suspend fun renderViewport(document: PdfPages): Unit = coroutineScope {
        _uiState.update { it?.copy(pageCount = document.pageCount, defaultPageAspectRatio = document.firstPageAspectRatio) }
        launch {
            uiState.map { it?.zoom ?: 1f }.distinctUntilChanged().collectLatest { zoom ->
                val quality = if (zoom in DETAIL_ZOOM..<TILE_ZOOM) {
                    PdfRasterQuality.DETAIL
                } else {
                    PdfRasterQuality.STANDARD
                }
                if (viewport.value.quality == quality) return@collectLatest
                if (quality == PdfRasterQuality.DETAIL) delay(DETAIL_DELAY_MS)
                viewport.update { it.copy(quality = quality) }
            }
        }
        renderViewportPages(document, viewport, MAX_CACHE_BYTES) { rendered ->
            _uiState.update { state ->
                state?.copy(
                    visiblePages = rendered.pages.mapValues { it.value.bitmap },
                    visibleLinks = rendered.pages.mapValues { it.value.links }.filterValues { it.isNotEmpty() },
                    visibleTiles = rendered.tiles,
                    pageAspectRatios = rendered.aspectRatios,
                    failedPages = rendered.failures,
                )
            }
        }
    }

    private companion object {
        const val OPEN_DOCUMENT = "openDocument"
        const val JUMP_ORIGINS = "readerJumpOrigins"
        const val MAX_CACHE_BYTES = 48 * 1024 * 1024
        const val MAX_JUMP_ORIGINS = 32
        const val DETAIL_ZOOM = 1.5f
        const val DETAIL_DELAY_MS = 150L
    }
}
