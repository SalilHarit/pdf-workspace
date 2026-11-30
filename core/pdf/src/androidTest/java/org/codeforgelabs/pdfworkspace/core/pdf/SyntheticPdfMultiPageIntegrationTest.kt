package org.codeforgelabs.pdfworkspace.core.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Integration test rendering a multi-page synthetic document on device/AVD.
 * Validates deterministic handle management and rendering across multiple sequential pages.
 */
@RunWith(AndroidJUnit4::class)
class SyntheticPdfMultiPageIntegrationTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun testMultiPageSequentialRenderCycle() {
        val testFile = File(context.cacheDir, "ten_page_synthetic.pdf")
        val totalPages = 10
        SyntheticPdfGenerator.createSyntheticPdf(testFile, pageCount = totalPages, pageWidth = 500, pageHeight = 700)

        assertTrue(testFile.exists())
        assertEquals(totalPages, 10)

        val pfd = ParcelFileDescriptor.open(testFile, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(pfd)

        assertEquals("Total page count must equal 10", 10, renderer.pageCount)

        // Iterate through all 10 pages, rendering each to a recycled bitmap
        val bitmap = Bitmap.createBitmap(500, 700, Bitmap.Config.ARGB_8888)

        for (pageIndex in 0 until totalPages) {
            val page = renderer.openPage(pageIndex)
            assertEquals(500, page.width)
            assertEquals(700, page.height)

            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            assertNotNull(bitmap)

            page.close() // Close deterministically before next openPage
        }

        renderer.close()
        pfd.close()
        testFile.delete()
    }
}

