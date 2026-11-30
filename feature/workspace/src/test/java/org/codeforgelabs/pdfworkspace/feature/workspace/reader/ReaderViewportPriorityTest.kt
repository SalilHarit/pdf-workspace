package org.codeforgelabs.pdfworkspace.feature.workspace.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderViewportPriorityTest {
    @Test
    fun rendersPageWithLargestVisibleAreaFirst() {
        val candidates =
            listOf(
                VisiblePageCandidate(pageIndex = 2, visiblePixels = 180),
                VisiblePageCandidate(pageIndex = 3, visiblePixels = 620),
                VisiblePageCandidate(pageIndex = 4, visiblePixels = 340),
            )

        assertEquals(listOf(3, 4, 2), prioritizeVisiblePages(candidates))
    }

    @Test
    fun preservesOriginalOrderForTiesAndDropsNonVisiblePages() {
        val candidates =
            listOf(
                VisiblePageCandidate(pageIndex = 5, visiblePixels = 200),
                VisiblePageCandidate(pageIndex = 6, visiblePixels = 0),
                VisiblePageCandidate(pageIndex = 4, visiblePixels = 200),
            )

        assertEquals(listOf(5, 4), prioritizeVisiblePages(candidates))
    }
}
