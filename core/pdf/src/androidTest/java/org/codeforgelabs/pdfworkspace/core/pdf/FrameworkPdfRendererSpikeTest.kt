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
import java.io.FileOutputStream

/**
 * ADR-003 Spike: Validates Android framework PdfRenderer capabilities on active device/AVD.
 * Tests:
 * 1. Open synthetically generated PDF
 * 2. Page count & dimension inspection
 * 3. Rendering page to Bitmap (FOR_DISPLAY mode)
 * 4. Error handling on corrupted / malformed inputs
 */
@RunWith(AndroidJUnit4::class)
class FrameworkPdfRendererSpikeTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun testSyntheticPdfRenderCycle() {
        val testFile = File(context.cacheDir, "synthetic_test_render.pdf")
        SyntheticPdfGenerator.createSyntheticPdf(testFile, pageCount = 3, pageWidth = 400, pageHeight = 600)

        assertTrue("Synthetic PDF exists", testFile.exists())
        assertTrue("Synthetic PDF has content", testFile.length() > 0)

        val pfd = ParcelFileDescriptor.open(testFile, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(pfd)

        assertEquals("Page count must match generated pages", 3, renderer.pageCount)

        // Render Page 0
        val page = renderer.openPage(0)
        assertEquals(400, page.width)
        assertEquals(600, page.height)

        val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

        assertNotNull("Bitmap rendered", bitmap)
        assertEquals(400, bitmap.width)
        assertEquals(600, bitmap.height)

        // Clean up resources deterministically
        page.close()
        renderer.close()
        pfd.close()
        testFile.delete()
    }

    @Test
    fun testMalformedPdfHandling() {
        val corruptedFile = File(context.cacheDir, "corrupted_test.pdf")
        FileOutputStream(corruptedFile).use { out ->
            out.write("Not a real PDF header or content".toByteArray())
        }

        val pfd = ParcelFileDescriptor.open(corruptedFile, ParcelFileDescriptor.MODE_READ_ONLY)
        var exceptionCaught = false
        try {
            PdfRenderer(pfd)
        } catch (e: Exception) {
            exceptionCaught = true
        } finally {
            pfd.close()
            corruptedFile.delete()
        }

        assertTrue("Framework PdfRenderer must reject malformed file with exception", exceptionCaught)
    }
}

