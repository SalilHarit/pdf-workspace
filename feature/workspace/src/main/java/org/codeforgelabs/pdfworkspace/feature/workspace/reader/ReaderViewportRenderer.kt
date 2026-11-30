package org.codeforgelabs.pdfworkspace.feature.workspace.reader

import android.graphics.Bitmap
import android.util.LruCache
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import org.codeforgelabs.pdfworkspace.core.pdf.PdfPages
import org.codeforgelabs.pdfworkspace.core.pdf.PdfRasterQuality
import org.codeforgelabs.pdfworkspace.core.pdf.RenderedPdfPage

internal data class ReaderViewport(
    val indices: List<Int> = emptyList(),
    val quality: PdfRasterQuality = PdfRasterQuality.STANDARD,
    val tiles: List<ReaderTile> = emptyList(),
)

private data class PageRenderRequest(val index: Int, val quality: PdfRasterQuality)

internal data class RenderedViewport(
    val pages: Map<Int, RenderedPdfPage>,
    val aspectRatios: Map<Int, Float>,
    val failures: Set<Int>,
    val tiles: Map<ReaderTile, Bitmap>,
)

/** Runs in the reader session's coroutine. Viewport changes replace pending work. */
internal suspend fun renderViewportPages(
    document: PdfPages,
    viewport: StateFlow<ReaderViewport>,
    cacheBytes: Int,
    onUpdate: (RenderedViewport) -> Unit,
) {
    val cache = object : LruCache<Int, RenderedPdfPage>(cacheBytes) {
        override fun sizeOf(key: Int, value: RenderedPdfPage): Int = value.bitmap.allocationByteCount
    }
    val aspects = LruCache<Int, Float>(256)
    val failed = LruCache<PageRenderRequest, Boolean>(64)
    val tileCache = object : LruCache<ReaderTile, Bitmap>(TILE_CACHE_BYTES) {
        override fun sizeOf(key: ReaderTile, value: Bitmap): Int = value.allocationByteCount
    }
    val failedTiles = LruCache<ReaderTile, Boolean>(64)
    val session = currentCoroutineContext()
    var requested = ReaderViewport()
    var visiblePages = emptyMap<Int, RenderedPdfPage>()
    var visibleFailures = emptySet<PageRenderRequest>()
    var visibleTileBitmaps = emptyMap<ReaderTile, Bitmap>()

    fun refreshViewport(): Boolean {
        val update = viewport.value
        val indices = update.indices.filter { it in 0 until document.pageCount }.distinct()
        val latest = update.copy(
            indices = indices,
            tiles = update.tiles.filter { it.pageIndex in indices }.distinct().take(MAX_VISIBLE_TILES),
        )
        if (latest == requested) return false
        val indicesChanged = latest.indices != requested.indices
        val tilesChanged = latest.tiles != requested.tiles
        requested = latest
        if (tilesChanged) {
            visibleTileBitmaps = latest.tiles.mapNotNull { tile ->
                (tileCache[tile] ?: visibleTileBitmaps[tile])?.let { tile to it }
            }.toMap()
        }
        if (!indicesChanged) return tilesChanged
        // Keep pages that are still visible even if the byte cache had to evict them.
        visiblePages = latest.indices.mapNotNull { index ->
            (cache[index] ?: visiblePages[index])?.let { index to it }
        }.toMap()
        visibleFailures = latest.indices.flatMap { index ->
            PdfRasterQuality.entries.mapNotNull { quality ->
                val request = PageRenderRequest(index, quality)
                request.takeIf { it in visibleFailures || failed[it] == true }
            }
        }.toSet()
        return true
    }

    fun publish() {
        val failures = visibleFailures.mapNotNull { request ->
            request.index.takeIf { request.quality == PdfRasterQuality.STANDARD && it !in visiblePages }
        }.toSet()
        onUpdate(RenderedViewport(visiblePages, aspects.snapshot(), failures, visibleTileBitmaps))
    }

    fun nextRender(): PageRenderRequest? {
        for (index in requested.indices) {
            if (index in visiblePages) continue
            val desired = PageRenderRequest(index, requested.quality)
            if (desired !in visibleFailures) return desired
            val standard = PageRenderRequest(index, PdfRasterQuality.STANDARD)
            if (standard !in visibleFailures) return standard
        }
        if (requested.quality == PdfRasterQuality.DETAIL) {
            for (index in requested.indices) {
                val detail = PageRenderRequest(index, PdfRasterQuality.DETAIL)
                if (visiblePages[index]?.quality == PdfRasterQuality.STANDARD && detail !in visibleFailures) {
                    return detail
                }
            }
        }
        return null
    }

    viewport.collect {
        while (true) {
            session.ensureActive()
            if (refreshViewport()) publish()
            val request = nextRender()
            if (request == null) {
                val tile = requested.tiles.firstOrNull {
                    it.pageIndex in visiblePages && it !in visibleTileBitmaps && failedTiles[it] != true
                } ?: break
                val bitmap = document.renderTile(tile.pageIndex, tile.region)
                val changed = refreshViewport()
                if (!session.isActive || tile !in requested.tiles) {
                    bitmap?.recycle()
                    session.ensureActive()
                    if (changed) publish()
                    continue
                }
                if (bitmap == null) {
                    failedTiles.put(tile, true)
                } else {
                    tileCache.put(tile, bitmap)
                    visibleTileBitmaps += tile to bitmap
                }
                publish()
                continue
            }
            val index = request.index
            val page = document.renderPage(index, request.quality)
            // The native call may have finished while the user was scrolling.
            if (!session.isActive || index !in viewport.value.indices) {
                page?.bitmap?.recycle()
                session.ensureActive()
                continue
            }
            refreshViewport()
            if (page == null) {
                failed.put(request, true)
                visibleFailures += request
            } else {
                cache.put(index, page)
                aspects.put(index, page.aspectRatio)
                visiblePages += index to page
            }
            publish()
        }
    }
}

private const val TILE_CACHE_BYTES = 16 * 1024 * 1024
