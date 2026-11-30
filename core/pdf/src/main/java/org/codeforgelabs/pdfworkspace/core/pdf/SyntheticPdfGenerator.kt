package org.codeforgelabs.pdfworkspace.core.pdf

import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.FileOutputStream

/**
 * Generates synthetic PDF fixtures for tests without checking in or referencing user PDFs.
 * Uses Android framework's built-in [PdfDocument] API.
 */
object SyntheticPdfGenerator {

    /**
     * Creates a synthetic multi-page PDF file at [targetFile] with [pageCount] pages.
     * Each page contains a page header and a colored background.
     */
    fun createSyntheticPdf(
        targetFile: File,
        pageCount: Int = 3,
        pageWidth: Int = 595,  // Standard A4 width in pt
        pageHeight: Int = 842, // Standard A4 height in pt
    ): File {
        val document = PdfDocument()
        val textPaint = Paint().apply {
            color = Color.BLACK
            textSize = 24f
            isAntiAlias = true
        }

        try {
            for (pageNumber in 1..pageCount) {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                val page = document.startPage(pageInfo)
                val canvas = page.canvas

                // Background tint
                canvas.drawColor(if (pageNumber % 2 == 0) Color.WHITE else Color.LTGRAY)

                // Page text
                canvas.drawText("Synthetic PDF Page $pageNumber of $pageCount", 50f, 100f, textPaint)
                canvas.drawText("Generated for PDF Workspace Automated Testing", 50f, 140f, textPaint)

                document.finishPage(page)
            }

            FileOutputStream(targetFile).use { out ->
                document.writeTo(out)
            }
        } finally {
            document.close()
        }

        return targetFile
    }
}

