package org.codeforgelabs.pdfworkspace.feature.workspace

import org.codeforgelabs.pdfworkspace.core.model.DocumentId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Isolated multi-tab session tests validating active tab promotion and draft guardrails.
 */
class MultiTabSessionTest {
    private lateinit var coordinator: IntentCoordinator

    @Before
    fun setUp() {
        coordinator = IntentCoordinator()
    }

    @Test
    fun testClosingActiveTabPromotesAdjacentTab() {
        coordinator.openDocument("content://docs/1.pdf", "File 1")
        coordinator.openDocument("content://docs/2.pdf", "File 2")
        coordinator.openDocument("content://docs/3.pdf", "File 3")

        val tab3 = coordinator.tabs.first { it.displayName == "File 3" }
        assertTrue(tab3.isActive)

        // Close File 3 (active tab)
        val closed = coordinator.closeTab(tab3.id)
        assertTrue(closed)
        assertEquals(2, coordinator.tabs.size)

        // Adjacent tab (File 2) must be promoted to active
        val remainingTab = coordinator.tabs.first { it.displayName == "File 2" }
        assertTrue("Adjacent remaining tab must become active", remainingTab.isActive)
        assertFalse(remainingTab.isSuspended)
    }

    @Test
    fun testDraftGuardPreventsAccidentalTabClosure() {
        coordinator.openDocument("content://docs/report.pdf", "Report")
        val tab = coordinator.tabs[0]

        // Mark that user drew uncommitted annotations
        coordinator.markTabDraftStatus(tab.id, hasDrafts = true)

        // Attempt closing without force
        val closedWithoutForce = coordinator.closeTab(tab.id, force = false)
        assertFalse("Closing a tab with uncommitted drafts must be guarded", closedWithoutForce)
        assertEquals(1, coordinator.tabs.size)

        // Forced close (e.g. user confirms 'Discard')
        val closedWithForce = coordinator.closeTab(tab.id, force = true)
        assertTrue("Forced close must proceed", closedWithForce)
        assertEquals(0, coordinator.tabs.size)
    }

    @Test
    fun activatingTabSuspendsPreviousTab() {
        coordinator.openDocument("content://docs/first.pdf", "First")
        coordinator.openDocument("content://docs/second.pdf", "Second")
        val first = coordinator.tabs.first { it.displayName == "First" }

        val activated = coordinator.activateTab(first.id)

        assertEquals(first.id, activated?.id)
        assertTrue(coordinator.tabs.first { it.displayName == "First" }.isActive)
        assertTrue(coordinator.tabs.first { it.displayName == "Second" }.isSuspended)
    }

    @Test
    fun closingActiveTabPromotesNeighbor() {
        coordinator.openDocument("content://docs/first.pdf", "First")
        coordinator.openDocument("content://docs/second.pdf", "Second")
        val second = coordinator.tabs.first { it.displayName == "Second" }

        assertTrue(coordinator.closeTab(second.id))
        assertTrue(coordinator.tabs.single().isActive)
        assertEquals("First", coordinator.tabs.single().displayName)
    }

    @Test
    fun openingManagedAliasesFocusesOneTabAndUpdatesItsRoot() {
        val documentId = DocumentId.random()
        coordinator.openManagedDocument(documentId, "parent", "Report.pdf")
        val first = coordinator.tabs.single()
        coordinator.markTabDraftStatus(first.id, hasDrafts = true)
        coordinator.openManagedDocument(DocumentId.random(), "child", "Report.pdf")
        coordinator.openDocument("content://provider/Report.pdf", "Report.pdf")

        val result = coordinator.openManagedDocument(documentId, "child", "Report.pdf")
        assertTrue(result is IntentCoordinator.OpenResult.FocusedExistingTab)
        val focused = (result as IntentCoordinator.OpenResult.FocusedExistingTab).tab
        assertEquals(first.id, focused.id)
        assertEquals(documentId, focused.documentId)
        assertEquals("child", focused.rootId)
        assertTrue(focused.hasUnsavedDrafts)
        assertEquals(3, coordinator.tabs.size)
        assertEquals(focused, coordinator.tabs.single { it.isActive })
        assertEquals(1, coordinator.tabs.count { it.documentId == documentId })
    }
}
