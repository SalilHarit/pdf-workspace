package org.codeforgelabs.pdfworkspace.core.pdf

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertNull
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class PdfPageRenderBoundaryTest {
    @Test
    fun cancellationIsPropagatedInsteadOfReportedAsAnUnavailablePage() = runTest {
        val started = CompletableDeferred<Unit>()
        val render = async {
            renderPageOrNull {
                started.complete(Unit)
                awaitCancellation()
            }
        }

        started.await()
        render.cancel()
        try {
            render.await()
            fail("Expected page render cancellation to propagate")
        } catch (_: CancellationException) {
            // Expected: cancellation must not be converted to a null page result.
        }
    }

    @Test
    fun invalidPageStateRemainsARecoverableMissingPage() = runTest {
        assertNull(renderPageOrNull<Any> { throw IllegalStateException("Page is closed") })
    }

    @Test
    fun internalLinkRetainsSamePageAndExactDestinationAnchor() {
        val link = PdfPageLink(
            targetPage = 4,
            bounds = listOf(PdfLinkBounds(0.1f, 0.2f, 0.3f, 0.25f)),
            targetX = 0.45f,
            targetY = 0.72f,
            targetZoom = 1.5f,
        )

        assertEquals(4, link.targetPage)
        assertEquals(0.45f, link.targetX)
        assertEquals(0.72f, link.targetY)
        assertEquals(1.5f, link.targetZoom)
        assertEquals(true, link.isSamePage(4))
        assertEquals(false, link.isSamePage(3))
    }
}
