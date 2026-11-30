package org.codeforgelabs.pdfworkspace.feature.workspace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Connective and isolated workflow tests for external PDF intent resolution (Invariant 18, R06).
 * Verifies single-instance tab focus and prevention of duplicate tabs.
 */
class IntentCoordinatorConnectiveWorkflowTest {

    private lateinit var coordinator: IntentCoordinator

    @Before
    fun setUp() {
        coordinator = IntentCoordinator()
    }

    @Test
    fun testIsolatedOpenCreatesActiveTab() {
        val result = coordinator.openDocument(
            uriString = "content://com.android.providers.media/documents/101",
            displayName = "contract.pdf",
            mimeType = "application/pdf",
        )

        assertTrue(result is IntentCoordinator.OpenResult.OpenedNewTab)
        assertEquals(1, coordinator.tabs.size)
        assertTrue(coordinator.tabs[0].isActive)
    }

    @Test
    fun testRejectsNonPdfMimeType() {
        val result = coordinator.openDocument(
            uriString = "content://downloads/image.png",
            displayName = "image.png",
            mimeType = "image/png",
        )

        assertTrue(result is IntentCoordinator.OpenResult.Rejected)
        assertEquals(0, coordinator.tabs.size)
    }

    @Test
    fun testConnectiveIntentFocusesExistingTabWithoutDuplication() {
        // Step 1: User opens Document A
        coordinator.openDocument(
            uriString = "content://docs/docA.pdf",
            displayName = "docA.pdf",
        )
        assertEquals(1, coordinator.tabs.size)
        assertTrue(coordinator.tabs[0].isActive)

        // Step 2: User opens Document B
        coordinator.openDocument(
            uriString = "content://docs/docB.pdf",
            displayName = "docB.pdf",
        )
        assertEquals(2, coordinator.tabs.size)
        val tabA = coordinator.tabs.first { it.displayName == "docA.pdf" }
        val tabB = coordinator.tabs.first { it.displayName == "docB.pdf" }
        assertTrue("Tab B must be active", tabB.isActive)
        assertTrue("Tab A must be suspended", tabA.isSuspended)

        // Step 3: Connective workflow - external app triggers ACTION_VIEW on Document A again
        val secondResult = coordinator.openDocument(
            uriString = "content://docs/docA.pdf",
            displayName = "docA.pdf",
        )

        assertTrue(
            "Must focus existing instance rather than creating a duplicate tab",
            secondResult is IntentCoordinator.OpenResult.FocusedExistingTab,
        )
        assertEquals("Total tab count must remain 2", 2, coordinator.tabs.size)

        val updatedTabA = coordinator.tabs.first { it.displayName == "docA.pdf" }
        val updatedTabB = coordinator.tabs.first { it.displayName == "docB.pdf" }
        assertTrue("Existing Tab A must be focused and active", updatedTabA.isActive)
        assertTrue("Background Tab B must be suspended", updatedTabB.isSuspended)
    }
}

