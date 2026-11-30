package org.codeforgelabs.pdfworkspace.core.pdf

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException
import kotlin.math.roundToInt

enum class PdfReadFailure {
    ACCESS_DENIED,
    UNAVAILABLE,
    PASSWORD_OR_SECURITY,
    NON_SEEKABLE,
    INVALID_PDF,
}

data class PdfLinkBounds(val left: Float, val top: Float, val right: Float, val bottom: Float)

data class PdfPageLink(
    val targetPage: Int,
    val bounds: List<PdfLinkBounds>,
    val targetX: Float? = null,
    val targetY: Float? = null,
    val targetZoom: Float? = null,
) {
    fun isSamePage(sourcePage: Int): Boolean = targetPage == sourcePage
}

/** A cell in a grid laid over the page, measured from its top-left corner. */
data class PdfTile(val column: Int, val row: Int, val columns: Int, val rows: Int) {
    init {
        require(columns in 1..MAX_GRID_EDGE && rows in 1..MAX_GRID_EDGE)
        require(column in 0 until columns && row in 0 until rows)
    }

    val left: Float get() = column.toFloat() / columns
    val top: Float get() = row.toFloat() / rows
    val right: Float get() = (column + 1).toFloat() / columns
    val bottom: Float get() = (row + 1).toFloat() / rows

    companion object {
        const val MAX_GRID_EDGE = 64
    }
}

enum class PdfRasterQuality(val maxEdge: Int) {
    STANDARD(1600),
    DETAIL(2400),
}

data class RenderedPdfPage(
    val bitmap: Bitmap,
    val links: List<PdfPageLink>,
    val quality: PdfRasterQuality = PdfRasterQuality.STANDARD,
    val aspectRatio: Float = bitmap.width.toFloat() / bitmap.height,
)

interface PdfPages {
    val pageCount: Int
    val firstPageAspectRatio: Float

    /** Returns a page with a caller-owned bitmap, or null if the page cannot be rendered. */
    suspend fun renderPage(index: Int, quality: PdfRasterQuality = PdfRasterQuality.STANDARD): RenderedPdfPage?

    /** Returns a caller-owned regional raster, or null if tiles are unavailable. */
    suspend fun renderTile(index: Int, tile: PdfTile): Bitmap? = null
}

internal suspend fun <T> renderPageOrNull(render: suspend () -> T): T? {
    return try {
        render()
    } catch (failure: CancellationException) {
        throw failure
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: IllegalStateException) {
        null
    }
}

/** Opens one read-only document and serializes its native calls on a worker. */
class PdfPageRenderer(private val resolver: ContentResolver) {
    private val worker = Dispatchers.IO.limitedParallelism(1)
    private val sessionLock = Mutex()

    /** Keeps the native document alive for [read] and closes it even if the caller cancels. */
    suspend fun useDocument(uri: Uri, read: suspend (PdfPages) -> Unit): PdfReadFailure? = sessionLock.withLock {
        var renderer: PdfRenderer? = null
        try {
            val opened = withContext(worker) {
                val descriptor = try {
                    resolver.openFileDescriptor(uri, "r") ?: return@withContext OpenResult.Failed(PdfReadFailure.UNAVAILABLE)
                } catch (_: SecurityException) {
                    return@withContext OpenResult.Failed(PdfReadFailure.ACCESS_DENIED)
                } catch (_: FileNotFoundException) {
                    return@withContext OpenResult.Failed(PdfReadFailure.UNAVAILABLE)
                }

                val native = try {
                    PdfRenderer(descriptor)
                } catch (failure: Exception) {
                    runCatching { descriptor.close() }
                    return@withContext OpenResult.Failed(
                        when (failure) {
                            is SecurityException -> PdfReadFailure.PASSWORD_OR_SECURITY
                            is IllegalArgumentException -> PdfReadFailure.NON_SEEKABLE
                            is IOException -> PdfReadFailure.INVALID_PDF
                            else -> throw failure
                        },
                    )
                }
                renderer = native
                ensureActive()
                if (native.pageCount == 0) return@withContext OpenResult.Failed(PdfReadFailure.INVALID_PDF)

                val aspect = native.openPage(0).use { page -> page.aspectRatio() }
                    ?: return@withContext OpenResult.Failed(PdfReadFailure.INVALID_PDF)
                OpenResult.Ready(NativePages(native, native.pageCount, aspect))
            }

            when (opened) {
                is OpenResult.Failed -> opened.failure
                is OpenResult.Ready -> {
                    read(opened.pages)
                    null
                }
            }
        } finally {
            renderer?.let { native ->
                withContext(NonCancellable + worker) { native.close() }
            }
        }
    }

    private inner class NativePages(
        private val renderer: PdfRenderer,
        override val pageCount: Int,
        override val firstPageAspectRatio: Float,
    ) : PdfPages {
        override suspend fun renderPage(index: Int, quality: PdfRasterQuality): RenderedPdfPage? =
            renderRaster(index) { page, allocate ->
                val scale = quality.maxEdge.toDouble() / maxOf(page.width, page.height)
                val width = (page.width * scale).roundToInt().coerceIn(1, quality.maxEdge)
                val height = (page.height * scale).roundToInt().coerceIn(1, quality.maxEdge)
                val bitmap = allocate(width, height)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                val links = if (Build.VERSION.SDK_INT >= 35) {
                    renderPageOrNull { page.readInternalLinks(pageCount) }.orEmpty()
                } else {
                    emptyList()
                }
                RenderedPdfPage(bitmap, links, quality, page.width.toFloat() / page.height)
            }

        override suspend fun renderTile(index: Int, tile: PdfTile): Bitmap? =
            renderRaster(index) { page, allocate ->
                val regionWidth = page.width.toDouble() / tile.columns
                val regionHeight = page.height.toDouble() / tile.rows
                val scale = TILE_EDGE.toDouble() / maxOf(regionWidth, regionHeight)
                val bitmap = allocate(
                    (regionWidth * scale).roundToInt().coerceIn(1, TILE_EDGE),
                    (regionHeight * scale).roundToInt().coerceIn(1, TILE_EDGE),
                )
                val scaleX = (bitmap.width / regionWidth).toFloat()
                val scaleY = (bitmap.height / regionHeight).toFloat()
                val transform = Matrix().apply {
                    setScale(scaleX, scaleY)
                    postTranslate(-tile.column * bitmap.width.toFloat(), -tile.row * bitmap.height.toFloat())
                }
                page.render(bitmap, null, transform, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap
            }

        private suspend fun <T> renderRaster(
            index: Int,
            render: suspend (PdfRenderer.Page, (Int, Int) -> Bitmap) -> T,
        ): T? = renderPageOrNull {
            var pendingBitmap: Bitmap? = null
            try {
                val rendered = withContext(worker) {
                    ensureActive()
                    if (index !in 0 until pageCount) return@withContext null
                    renderer.openPage(index).use { page ->
                        if (page.width <= 0 || page.height <= 0) return@withContext null
                        val result = render(page) { width, height ->
                            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
                                pendingBitmap = bitmap
                                bitmap.eraseColor(Color.WHITE)
                            }
                        }
                        ensureActive()
                        result
                    }
                }
                pendingBitmap = null
                rendered
            } finally {
                // The result can be dropped by cancellation while returning from the worker.
                pendingBitmap?.recycle()
            }
        }
    }

    @android.annotation.TargetApi(35)
    private fun PdfRenderer.Page.readInternalLinks(pageCount: Int): List<PdfPageLink> =
        gotoLinks.asSequence().mapNotNull { link ->
            val target = link.destination.pageNumber
            if (target !in 0 until pageCount) return@mapNotNull null
            val regions = link.bounds.asSequence()
                .filter { it.left.isFinite() && it.top.isFinite() && it.right.isFinite() && it.bottom.isFinite() }
                .map {
                    PdfLinkBounds(
                        (it.left / width).coerceIn(0f, 1f),
                        (it.top / height).coerceIn(0f, 1f),
                        (it.right / width).coerceIn(0f, 1f),
                        (it.bottom / height).coerceIn(0f, 1f),
                    )
                }
                .filter { it.left < it.right && it.top < it.bottom }
                .take(MAX_LINK_REGIONS)
                .toList()
            regions.takeIf { it.isNotEmpty() }?.let {
                val destination = link.destination
                PdfPageLink(
                    targetPage = target,
                    bounds = it,
                    targetX = destination.xCoordinate
                        .takeIf { x -> x.isFinite() && x >= 0f }
                        ?.div(width.toFloat())
                        ?.coerceIn(0f, 1f),
                    targetY = destination.yCoordinate
                        .takeIf { y -> y.isFinite() && y >= 0f }
                        ?.div(height.toFloat())
                        ?.coerceIn(0f, 1f),
                    targetZoom = destination.zoom
                        .takeIf { zoom -> zoom.isFinite() && zoom > 0f }
                        ?.coerceIn(MIN_LINK_ZOOM, MAX_LINK_ZOOM),
                )
            }
        }.take(MAX_PAGE_LINKS).toList()

    private fun PdfRenderer.Page.aspectRatio(): Float? =
        if (width > 0 && height > 0) width.toFloat() / height else null

    private sealed interface OpenResult {
        data class Ready(val pages: PdfPages) : OpenResult
        data class Failed(val failure: PdfReadFailure) : OpenResult
    }

    private companion object {
        const val TILE_EDGE = 768
        const val MAX_PAGE_LINKS = 128
        const val MAX_LINK_REGIONS = 8
        const val MIN_LINK_ZOOM = 0.5f
        const val MAX_LINK_ZOOM = 5f
    }
}
