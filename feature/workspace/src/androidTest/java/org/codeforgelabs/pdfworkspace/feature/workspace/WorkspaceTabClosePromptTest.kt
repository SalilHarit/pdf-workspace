package org.codeforgelabs.pdfworkspace.feature.workspace

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.codeforgelabs.pdfworkspace.core.model.DocumentId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkspaceTabClosePromptTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun draftTabRequiresExplicitDiscardConfirmation() {
        val tab = WorkspaceTab(
            id = "draft-tab",
            documentId = DocumentId.random(),
            uriString = "managed:draft",
            displayName = "Draft.pdf",
            isActive = true,
            isSuspended = false,
            hasUnsavedDrafts = true,
        )
        val closeRequests = mutableListOf<Pair<WorkspaceTab, Boolean>>()

        composeRule.setContent {
            WorkspaceTabStrip(
                tabs = listOf(tab),
                onSelectTab = {},
                onCloseTab = { requestedTab, force -> closeRequests += requestedTab to force },
            )
        }

        composeRule.onNodeWithContentDescription("Close Draft.pdf").performClick()
        composeRule.onNodeWithText("Discard unsaved draft?").assertIsDisplayed()
        assertEquals(0, closeRequests.size)

        composeRule.onNodeWithText("Keep editing").performClick()
        assertEquals(
            0,
            composeRule.onAllNodesWithText("Discard unsaved draft?").fetchSemanticsNodes().size,
        )
        assertEquals(0, closeRequests.size)

        composeRule.onNodeWithContentDescription("Close Draft.pdf").performClick()
        composeRule.onNodeWithText("Discard draft").performClick()
        assertEquals(listOf(tab to true), closeRequests)
    }
}
