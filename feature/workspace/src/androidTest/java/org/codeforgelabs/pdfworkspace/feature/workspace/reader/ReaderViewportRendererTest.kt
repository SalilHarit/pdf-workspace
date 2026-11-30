package org.codeforgelabs.pdfworkspace.feature.workspace.reader

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.codeforgelabs.pdfworkspace.core.database.DocumentMetadataRepository
import org.codeforgelabs.pdfworkspace.core.database.WorkspaceDatabase
import org.codeforgelabs.pdfworkspace.core.model.DocumentId
import org.codeforgelabs.pdfworkspace.core.pdf.PdfLinkBounds
import org.codeforgelabs.pdfworkspace.core.pdf.PdfPageLink
import org.codeforgelabs.pdfworkspace.core.pdf.PdfPageRenderer
import org.codeforgelabs.pdfworkspace.core.pdf.PdfPages
import org.codeforgelabs.pdfworkspace.core.pdf.PdfRasterQuality
import org.codeforgelabs.pdfworkspace.core.pdf.PdfTile
import org.codeforgelabs.pdfworkspace.core.pdf.RenderedPdfPage
import org.codeforgelabs.pdfworkspace.core.pdf.SyntheticPdfGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ReaderViewportRendererTest {
    @Test
    fun panningDiscardsUnpublishedTilesAndReusesCachedDetail() = runBlocking {
        val preview = page()
        val left = ReaderTile(0, PdfTile(0, 0, 2, 1))
        val right = ReaderTile(0, PdfTile(1, 0, 2, 1))
        val stale = page().bitmap
        val detail = page().bitmap
        val viewport = MutableStateFlow(ReaderViewport(listOf(0), tiles = listOf(left)))
        val latest = MutableStateFlow<RenderedViewport?>(null)
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val calls = mutableListOf<PdfTile>()
        val source = object : PdfPages by pages({ _, _ -> preview }) {
            override suspend fun renderTile(index: Int, tile: PdfTile): Bitmap {
                calls += tile
                if (tile == left.region) {
                    started.complete(Unit)
                    finish.await()
                    return stale
                }
                return detail
            }
        }
        val render = launch {
            renderViewportPages(source, viewport, preview.bitmap.allocationByteCount) { latest.value = it }
        }
        try {
            withTimeout(5_000) {
                started.await()
                assertSame(preview, latest.value?.pages?.get(0))
                viewport.value = ReaderViewport(listOf(0), tiles = listOf(right))
                finish.complete(Unit)
                val refined = latest.filterNotNull().first { it.tiles[right] === detail }
                assertSame(preview, refined.pages[0])
                assertEquals(setOf(right), refined.tiles.keys)
                assertTrue(stale.isRecycled)

                viewport.value = ReaderViewport(listOf(0))
                latest.filterNotNull().first { it.tiles.isEmpty() }
                viewport.value = ReaderViewport(listOf(0), tiles = listOf(right))
                latest.filterNotNull().first { it.tiles[right] === detail }
                assertEquals(listOf(left.region, right.region), calls)
            }
        } finally {
            render.cancelAndJoin()
            preview.bitmap.recycle()
            if (!stale.isRecycled) stale.recycle()
            detail.recycle()
        }
    }

    @Test
    fun readerZoomRequestsAHigherResolutionRasterFromTheNativeRenderer() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fixture = File.createTempFile("reader-zoom-", ".pdf", context.cacheDir)
        val database = Room.inMemoryDatabaseBuilder(context, WorkspaceDatabase::class.java).build()
        val reader = ReaderViewModel(
            DocumentMetadataRepository(database),
            PdfPageRenderer(context.contentResolver),
            SavedStateHandle(),
        )
        try {
            SyntheticPdfGenerator.createSyntheticPdf(fixture, pageCount = 1)
            withContext(Dispatchers.Main) {
                reader.openExternal(ReaderDocument(DocumentId.random(), "", fixture.name), Uri.fromFile(fixture))
                reader.showPages(listOf(0))
            }
            withTimeout(10_000) {
                val preview = reader.uiState.filterNotNull().first { it.visiblePages[0]?.height == 1600 }
                withContext(Dispatchers.Main) { reader.setZoom(1.5f) }
                val detail = reader.uiState.filterNotNull().first { it.visiblePages[0]?.height == 2400 }
                assertEquals(preview.pageAspectRatios, detail.pageAspectRatios)
                assertEquals(1.5f, detail.zoom, 0f)
            }
        } finally {
            withContext(Dispatchers.Main) { reader.close() }
            database.close()
            fixture.delete()
        }
    }

    @Test
    fun retainsUsefulWorkAndDiscardsThePageThatScrolledAway() = runBlocking {
        val first = page(listOf(PdfPageLink(3, listOf(PdfLinkBounds(0f, 0f, 0.5f, 0.5f)))))
        val stale = page()
        val last = page()
        val viewport = MutableStateFlow(ReaderViewport(listOf(1, 0)))
        val latest = MutableStateFlow<RenderedViewport?>(null)
        val publishedPages = mutableListOf<Set<Int>>()
        val starts = Channel<Int>(Channel.RENDEZVOUS)
        val finishFirst = CompletableDeferred<Unit>()
        val finishStale = CompletableDeferred<Unit>()
        val source = pages { index, _ ->
            starts.send(index)
            when (index) {
                1 -> first.also { finishFirst.await() }
                2 -> stale.also { finishStale.await() }
                3 -> last
                else -> error("Obsolete queued page $index was rendered")
            }
        }
        val render = launch {
            renderViewportPages(source, viewport, first.bitmap.allocationByteCount * 3) {
                publishedPages += it.pages.keys
                latest.value = it
            }
        }
        try {
            withTimeout(5_000) {
                assertEquals(1, starts.receive())
                viewport.value = ReaderViewport(listOf(2, 1, 3))
                finishFirst.complete(Unit)
                assertEquals(2, starts.receive())
                assertSame(first, latest.value?.pages?.get(1))

                viewport.value = ReaderViewport(listOf(3))
                finishStale.complete(Unit)
                assertEquals(3, starts.receive())
                latest.filterNotNull().first { it.pages.keys == setOf(3) }
                assertTrue(stale.bitmap.isRecycled)
                assertTrue(publishedPages.none { 2 in it })

                viewport.value = ReaderViewport(listOf(1, 3))
                val restored = latest.filterNotNull().first { it.pages.keys == setOf(1, 3) }
                assertSame(first, restored.pages[1])
                assertEquals(first.links, restored.pages[1]?.links)
            }
        } finally {
            render.cancelAndJoin()
            first.bitmap.recycle()
            if (!stale.bitmap.isRecycled) stale.bitmap.recycle()
            last.bitmap.recycle()
        }
    }

    @Test
    fun keepsStillVisiblePagesAfterTheByteCacheEvictsThem() = runBlocking {
        val first = page()
        val second = page()
        val viewport = MutableStateFlow(ReaderViewport(listOf(0, 1)))
        val latest = MutableStateFlow<RenderedViewport?>(null)
        val renderCalls = mutableListOf<Int>()
        val render = launch {
            renderViewportPages(
                pages { index, _ ->
                    renderCalls += index
                    if (index == 0) first else second
                },
                viewport,
                first.bitmap.allocationByteCount,
            ) { latest.value = it }
        }
        try {
            withTimeout(5_000) {
                latest.filterNotNull().first { it.pages.keys == setOf(0, 1) }
                viewport.value = ReaderViewport(listOf(0))
                val remaining = latest.filterNotNull().first { it.pages.keys == setOf(0) }
                assertSame(first, remaining.pages[0])
                assertEquals(listOf(0, 1), renderCalls)
            }
        } finally {
            render.cancelAndJoin()
            first.bitmap.recycle()
            second.bitmap.recycle()
        }
    }

    @Test
    fun keepsThePreviewDuringRefinementAndReusesDetailAfterZoomOut() = runBlocking {
        val preview = page()
        val detail = page().copy(quality = PdfRasterQuality.DETAIL)
        val fallback = page()
        val viewport = MutableStateFlow(ReaderViewport(listOf(0)))
        val latest = MutableStateFlow<RenderedViewport?>(null)
        val finishDetail = CompletableDeferred<Unit>()
        val detailStarted = CompletableDeferred<Unit>()
        val renderCalls = mutableListOf<Pair<Int, PdfRasterQuality>>()
        val render = launch {
            renderViewportPages(
                pages { index, quality ->
                    renderCalls += index to quality
                    when {
                        index == 0 && quality == PdfRasterQuality.STANDARD -> preview
                        index == 0 -> {
                            detailStarted.complete(Unit)
                            finishDetail.await()
                            detail
                        }
                        quality == PdfRasterQuality.STANDARD -> fallback
                        else -> null
                    }
                },
                viewport,
                preview.bitmap.allocationByteCount * 2,
            ) { latest.value = it }
        }
        try {
            withTimeout(5_000) {
                latest.filterNotNull().first { it.pages[0] === preview }
                viewport.value = ReaderViewport(listOf(0), PdfRasterQuality.DETAIL)
                detailStarted.await()
                assertSame(preview, latest.value?.pages?.get(0))
                finishDetail.complete(Unit)
                latest.filterNotNull().first { it.pages[0] === detail }

                viewport.value = ReaderViewport(listOf(1), PdfRasterQuality.DETAIL)
                val lowerResolution = latest.filterNotNull().first { it.pages[1] === fallback }
                assertTrue(lowerResolution.failures.isEmpty())
                viewport.value = ReaderViewport(listOf(0))
                latest.filterNotNull().first { it.pages[0] === detail }
                assertEquals(
                    listOf(
                        0 to PdfRasterQuality.STANDARD,
                        0 to PdfRasterQuality.DETAIL,
                        1 to PdfRasterQuality.DETAIL,
                        1 to PdfRasterQuality.STANDARD,
                    ),
                    renderCalls,
                )
            }
        } finally {
            render.cancelAndJoin()
            preview.bitmap.recycle()
            detail.bitmap.recycle()
            fallback.bitmap.recycle()
        }
    }

    private fun pages(render: suspend (Int, PdfRasterQuality) -> RenderedPdfPage?) = object : PdfPages {
        override val pageCount = 4
        override val firstPageAspectRatio = 1f

        override suspend fun renderPage(index: Int, quality: PdfRasterQuality): RenderedPdfPage? = render(index, quality)
    }

    private fun page(links: List<PdfPageLink> = emptyList()) =
        RenderedPdfPage(Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888), links)
}
