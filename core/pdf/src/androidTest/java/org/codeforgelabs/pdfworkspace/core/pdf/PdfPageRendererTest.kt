package org.codeforgelabs.pdfworkspace.core.pdf

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PdfPageRendererTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val renderer = PdfPageRenderer(context.contentResolver)

    @Test
    fun rendersTheRequestedTileAtTheCorrectPageCoordinates() = runBlocking {
        val file = File.createTempFile("reader-tile-", ".pdf", context.cacheDir)
        try {
            val pdf = PdfDocument()
            try {
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(400, 600, 1).create())
                val paint = Paint().apply { color = Color.RED }
                page.canvas.drawRect(0f, 0f, 200f, 300f, paint)
                paint.color = Color.BLUE
                page.canvas.drawRect(200f, 300f, 400f, 600f, paint)
                pdf.finishPage(page)
                file.outputStream().use(pdf::writeTo)
            } finally {
                pdf.close()
            }
            assertNull(renderer.useDocument(Uri.fromFile(file)) { pdf ->
                assertNull(pdf.renderTile(1, PdfTile(0, 0, 2, 2)))
                val regions = listOf(PdfTile(0, 0, 2, 2) to Color.RED, PdfTile(1, 1, 2, 2) to Color.BLUE)
                for ((region, color) in regions) {
                    val tile = checkNotNull(pdf.renderTile(0, region))
                    try {
                        assertEquals(512, tile.width)
                        assertEquals(768, tile.height)
                        assertEquals(color, tile.getPixel(tile.width / 2, tile.height / 2))
                    } finally {
                        tile.recycle()
                    }
                }
            })
        } finally {
            file.delete()
        }
    }

    @Test
    fun rendersRequestedPagesInOneSessionWithinTheBitmapLimit() = runBlocking {
        val file = File.createTempFile("reader-fixture", ".pdf", context.cacheDir)
        try {
            SyntheticPdfGenerator.createSyntheticPdf(file, pageCount = 3, pageWidth = 2400, pageHeight = 3600)
            val failure = renderer.useDocument(Uri.fromFile(file)) { document ->
                assertEquals(3, document.pageCount)
                assertEquals(2f / 3f, document.firstPageAspectRatio, 0.001f)
                assertNull(document.renderPage(3))

                for ((index, color) in listOf(1 to Color.WHITE, 0 to Color.LTGRAY, 2 to Color.LTGRAY)) {
                    val page = checkNotNull(document.renderPage(index)).bitmap
                    try {
                        assertEquals(1067, page.width)
                        assertEquals(1600, page.height)
                        assertEquals(Color.red(color), Color.red(page.getPixel(100, 400)))
                    } finally {
                        page.recycle()
                    }
                }
                val detail = checkNotNull(document.renderPage(1, PdfRasterQuality.DETAIL))
                try {
                    assertEquals(1600, detail.bitmap.width)
                    assertEquals(2400, detail.bitmap.height)
                    assertEquals(2f / 3f, detail.aspectRatio, 0f)
                    assertEquals(Color.WHITE, detail.bitmap.getPixel(150, 600))
                } finally {
                    detail.bitmap.recycle()
                }
            }
            assertNull(failure)
        } finally {
            file.delete()
        }
    }

    @Test
    fun cancellationClosesTheRendererAndAllowsAnotherSession() = runBlocking {
        val file = File.createTempFile("reader-cancel-fixture", ".pdf", context.cacheDir)
        try {
            SyntheticPdfGenerator.createSyntheticPdf(file)
            val opened = CompletableDeferred<PdfPages>()
            val job = launch {
                renderer.useDocument(Uri.fromFile(file)) {
                    opened.complete(it)
                    awaitCancellation()
                }
            }
            val previous = opened.await()
            job.cancelAndJoin()
            assertNull(previous.renderPage(0))

            assertNull(renderer.useDocument(Uri.fromFile(file)) {
                val page = it.renderPage(0)
                assertNotNull(page)
                page?.bitmap?.recycle()
            })
        } finally {
            file.delete()
        }
    }

    @Test
    fun repeatedOpenRenderCloseSessionsRemainUsable() = runBlocking {
        val file = File.createTempFile("reader-repeat-fixture", ".pdf", context.cacheDir)
        try {
            SyntheticPdfGenerator.createSyntheticPdf(file, pageCount = 2)

            repeat(12) { index ->
                assertNull(renderer.useDocument(Uri.fromFile(file)) { document ->
                    assertEquals(2, document.pageCount)
                    val bitmap = checkNotNull(document.renderPage(index % document.pageCount)).bitmap
                    bitmap.recycle()
                })
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun repeatedCancellationLetsTheQueuedDocumentRenderItsOwnPages() = runBlocking {
        val portrait = File.createTempFile("reader-portrait-", ".pdf", context.cacheDir)
        val landscape = File.createTempFile("reader-landscape-", ".pdf", context.cacheDir)
        try {
            SyntheticPdfGenerator.createSyntheticPdf(portrait, pageCount = 2, pageWidth = 400, pageHeight = 600)
            SyntheticPdfGenerator.createSyntheticPdf(landscape, pageCount = 3, pageWidth = 600, pageHeight = 400)
            withTimeout(30_000) {
                repeat(12) {
                    val opened = CompletableDeferred<PdfPages>()
                    val outgoing = launch {
                        renderer.useDocument(Uri.fromFile(portrait)) { document ->
                            opened.complete(document)
                            awaitCancellation()
                        }
                    }
                    val oldDocument = opened.await()
                    assertEquals(2, oldDocument.pageCount)
                    val incoming = async(start = CoroutineStart.UNDISPATCHED) {
                        renderer.useDocument(Uri.fromFile(landscape)) { document ->
                            assertEquals(3, document.pageCount)
                            val detail = checkNotNull(document.renderPage(2, PdfRasterQuality.DETAIL))
                            try {
                                assertEquals(2400, detail.bitmap.width)
                                assertEquals(1600, detail.bitmap.height)
                            } finally {
                                detail.bitmap.recycle()
                            }
                        }
                    }
                    outgoing.cancelAndJoin()
                    assertNull(incoming.await())
                    assertNull(oldDocument.renderPage(0, PdfRasterQuality.DETAIL))
                }
            }
        } finally {
            portrait.delete()
            landscape.delete()
        }
    }

    @Test
    fun classifiesMalformedAndUnavailableFiles() = runBlocking {
        val file = File.createTempFile("invalid-reader-fixture", ".pdf", context.cacheDir)
        try {
            file.writeText("Invalid PDF fixture")
            assertEquals(PdfReadFailure.INVALID_PDF, renderer.useDocument(Uri.fromFile(file)) { error("Invalid PDF opened") })
        } finally {
            file.delete()
        }
        assertEquals(PdfReadFailure.UNAVAILABLE, renderer.useDocument(Uri.fromFile(file)) { error("Missing PDF opened") })
    }
}
