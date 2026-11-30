package org.codeforgelabs.pdfworkspace.feature.workspace.reader

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.codeforgelabs.pdfworkspace.core.model.DocumentId
import org.codeforgelabs.pdfworkspace.core.pdf.PdfTile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReaderScreenRestoreTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun restoredPageIsNotOverwrittenByInitialPageOne() {
        val publishedPages = mutableListOf<Int>()
        val state = ReaderUiState(
            document = ReaderDocument(
                id = DocumentId.random(),
                rootId = "root",
                displayName = "Restored.pdf",
            ),
            pageCount = 10,
            currentPage = 7,
            zoom = 1.5f,
        )

        composeRule.setContent {
            ReaderScreen(
                state = state,
                onBack = {},
                onRetry = {},
                onVisiblePages = {},
                onSetCurrentPage = { publishedPages += it },
                onSetZoom = {},
                onToggleDoubleTapZoom = {},
                onJumpToPage = {},
                onPageRequestHandled = {},
                onReturnToJumpOrigin = {},
            )
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Page 8 of 10").assertIsDisplayed()
        assertFalse(publishedPages.contains(0))
        assertTrue(publishedPages.contains(7))
    }

    @Test
    fun zoomEnlargesThePageAndSupportsPanAndPinch() {
        val bitmap = Bitmap.createBitmap(80, 120, Bitmap.Config.ARGB_8888)
        var state by mutableStateOf(
            ReaderUiState(
                document = ReaderDocument(DocumentId.random(), "root", "Zoom.pdf"),
                pageCount = 1,
                defaultPageAspectRatio = 2f / 3f,
                visiblePages = mapOf(0 to bitmap),
            ),
        )
        composeRule.setContent {
            ReaderScreen(
                state = state,
                onBack = {},
                onRetry = {},
                onVisiblePages = {},
                onSetCurrentPage = {},
                onSetZoom = { state = state.copy(zoom = it) },
                onToggleDoubleTapZoom = {},
                onJumpToPage = {},
                onPageRequestHandled = {},
                onReturnToJumpOrigin = {},
            )
        }

        val page = composeRule.onNodeWithContentDescription("PDF page 1")
        val originalWidth = page.fetchSemanticsNode().size.width
        composeRule.onNodeWithText("+").performClick()
        composeRule.onNodeWithText("+").performClick()
        composeRule.onNodeWithText("150%").assertIsDisplayed()
        assertTrue(page.fetchSemanticsNode().size.width > originalWidth * 1.45f)

        val pan = composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange))
        pan.performTouchInput { swipeLeft() }
        val range = pan.fetchSemanticsNode().config[SemanticsProperties.HorizontalScrollAxisRange]
        assertTrue(range.value() > 0f)

        composeRule.onNodeWithText("150%").performClick()
        composeRule.onNodeWithText("+").performClick()
        pan.performTouchInput {
            pinch(
                start0 = Offset(width * 0.38f, height * 0.5f),
                end0 = Offset(width * 0.28f, height * 0.5f),
                start1 = Offset(width * 0.62f, height * 0.5f),
                end1 = Offset(width * 0.72f, height * 0.5f),
            )
        }
        composeRule.runOnIdle { assertTrue(state.zoom > 2f) }
    }

    @Test
    fun highZoomDrawsTileOverThePreviewAndRequestsDifferentTilesAfterPanning() {
        val preview = Bitmap.createBitmap(80, 120, Bitmap.Config.ARGB_8888)
            .apply { eraseColor(android.graphics.Color.WHITE) }
        val detail = Bitmap.createBitmap(80, 120, Bitmap.Config.ARGB_8888)
            .apply { eraseColor(android.graphics.Color.RED) }
        val document = ReaderDocument(DocumentId.random(), "root", "Tiles.pdf")
        var requested = emptyList<ReaderTile>()
        composeRule.setContent {
            ReaderScreen(
                state = ReaderUiState(
                    document = document,
                    pageCount = 1,
                    defaultPageAspectRatio = 2f / 3f,
                    visiblePages = mapOf(0 to preview),
                    visibleTiles = mapOf(ReaderTile(0, PdfTile(0, 0, 4, 4)) to detail),
                    pageAspectRatios = mapOf(0 to 2f / 3f),
                    zoom = 3f,
                ),
                onBack = {},
                onRetry = {},
                onVisiblePages = {},
                onSetCurrentPage = {},
                onSetZoom = {},
                onToggleDoubleTapZoom = {},
                onJumpToPage = {},
                onPageRequestHandled = {},
                onReturnToJumpOrigin = {},
                onVisibleTiles = { requested = it },
            )
        }
        val page = composeRule.onNodeWithContentDescription("PDF page 1")
        val capture = page.captureToImage().toPixelMap()
        assertEquals(Color.Red, capture[capture.width / 5, capture.height / 10])
        assertEquals(Color.White, capture[capture.width * 9 / 10, capture.height / 10])
        val initial = composeRule.runOnIdle { requested }
        assertTrue(initial.isNotEmpty() && initial.size <= MAX_VISIBLE_TILES)
        val pan = composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange))
        pan.performTouchInput { swipeLeft() }
        composeRule.runOnIdle {
            assertTrue(requested.any { it !in initial && it.region.column > 0 })
        }
    }
}
