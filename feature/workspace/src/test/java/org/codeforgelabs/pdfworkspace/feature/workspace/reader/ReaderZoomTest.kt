package org.codeforgelabs.pdfworkspace.feature.workspace.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderZoomTest {
    @Test
    fun zoomIsClampedToSupportedRange() {
        assertEquals(0.5f, ReaderZoom.coerce(0.1f), 0.0001f)
        assertEquals(5f, ReaderZoom.coerce(8f), 0.0001f)
    }

    @Test
    fun zoomPreservesValidValue() {
        assertEquals(1.75f, ReaderZoom.coerce(1.75f), 0.0001f)
    }

    @Test
    fun nonFiniteZoomFallsBackToFit() {
        assertEquals(1f, ReaderZoom.coerce(Float.NaN), 0.0001f)
        assertEquals(1f, ReaderZoom.coerce(Float.POSITIVE_INFINITY), 0.0001f)
    }
}
