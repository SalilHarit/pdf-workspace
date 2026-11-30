package org.codeforgelabs.pdfworkspace.feature.workspace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Navigation state machine tests validating 4-destination navigation,
 * hierarchical breadcrumb ancestor traversal, and internal jump origin stacks.
 */
class WorkspaceNavigationStateTest {

    private lateinit var navManager: WorkspaceNavigationManager

    @Before
    fun setUp() {
        navManager = WorkspaceNavigationManager()
    }

    @Test
    fun testTopLevelNavigationTransitions() {
        assertEquals(TopLevelDestination.HOME, navManager.currentDestination)

        navManager.navigateTo(TopLevelDestination.EXPLORE)
        assertEquals(TopLevelDestination.EXPLORE, navManager.currentDestination)

        navManager.navigateTo(TopLevelDestination.WORKSPACE)
        assertEquals(TopLevelDestination.WORKSPACE, navManager.currentDestination)

        navManager.navigateTo(TopLevelDestination.ACTIVITY)
        assertEquals(TopLevelDestination.ACTIVITY, navManager.currentDestination)
    }

    @Test
    fun testBreadcrumbHierarchyAndAncestorJump() {
        navManager.setRootFolder("root_0", "Internal Storage")
        assertEquals(1, navManager.breadcrumbs.size)
        assertEquals("Internal Storage", navManager.breadcrumbs[0].displayName)

        navManager.enterSubfolder("folder_1", "Documents")
        navManager.enterSubfolder("folder_2", "Invoices")
        navManager.enterSubfolder("folder_3", "2026")
        assertEquals(4, navManager.breadcrumbs.size)

        // Jump back to "Documents" (folder_1)
        val jumped = navManager.jumpToBreadcrumb("folder_1")
        assertTrue("Jump to ancestor must succeed", jumped)
        assertEquals("Breadcrumbs must be trimmed to 2 items", 2, navManager.breadcrumbs.size)
        assertEquals("folder_1", navManager.breadcrumbs.last().folderId)
        assertEquals("Documents", navManager.breadcrumbs.last().displayName)
    }

    @Test
    fun testInternalJumpOriginStack() {
        assertFalse(navManager.hasJumpOrigin)
        assertNull(navManager.popJumpOrigin())

        // User reads page 5, zoom 1.5x, clicks link jumping to page 82
        navManager.recordJump("doc-123", fromPage = 5, fromZoom = 1.5f)
        assertTrue(navManager.hasJumpOrigin)

        // User reads page 82, clicks citation jumping to bibliography page 110
        navManager.recordJump("doc-123", fromPage = 82, fromZoom = 1.0f)

        // Tap "Return to origin" #1
        val firstPop = navManager.popJumpOrigin()
        assertNotNull(firstPop)
        assertEquals(82, firstPop?.originPage)

        // Tap "Return to origin" #2
        val secondPop = navManager.popJumpOrigin()
        assertNotNull(secondPop)
        assertEquals(5, secondPop?.originPage)
        assertEquals(1.5f, secondPop?.originZoom ?: 0f, 0.01f)

        // Stack exhausted
        assertFalse(navManager.hasJumpOrigin)
        assertNull(navManager.popJumpOrigin())
    }
}

