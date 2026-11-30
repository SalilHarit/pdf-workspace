package org.codeforgelabs.pdfworkspace.feature.workspace

import android.os.Bundle
import androidx.core.os.bundleOf
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.codeforgelabs.pdfworkspace.core.model.DocumentId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MultiTabPersistenceTest {
    @Test
    fun legacyManagedAliasesMergeAndKeepTheActiveLocationAndDraftGuard() {
        val documentId = DocumentId.random().value.toString()
        val savedTabs = arrayListOf(
            bundleOf(
                "tabId" to "first-managed",
                "documentId" to documentId,
                "uri" to "managed:$documentId:parent",
                "rootId" to "parent",
                "name" to "Report.pdf",
                "hasUnsavedDrafts" to true,
            ),
            bundleOf(
                "tabId" to "external",
                "documentId" to DocumentId.random().value.toString(),
                "uri" to "content://provider/report.pdf",
                "name" to "Report.pdf",
            ),
            bundleOf(
                "tabId" to "active-alias",
                "documentId" to documentId,
                "uri" to "managed:$documentId:child",
                "rootId" to "child",
                "name" to "Report.pdf",
                "active" to true,
            ),
        )
        val saved = Bundle().apply { putParcelableArrayList("workspaceTabs", savedTabs) }

        val restored = IntentCoordinator(saved)
        val managed = restored.tabs.single { it.isManaged }
        assertEquals(listOf("first-managed", "external"), restored.tabs.map { it.id })
        assertEquals(managed, restored.tabs.single { it.isActive })
        assertEquals("child", managed.rootId)
        assertFalse(restored.closeTab(managed.id))
        assertEquals(restored.tabs, IntentCoordinator(restored.saveState()).tabs)
    }

    @Test
    fun draftStatusSurvivesRestoreAndStillGuardsClosing() {
        val original = IntentCoordinator()
        original.openDocument("content://provider/document.pdf", "Document")
        val tab = original.tabs.single()
        original.markTabDraftStatus(tab.id, hasDrafts = true)

        val restored = IntentCoordinator(original.saveState())
        val restoredTab = restored.tabs.single()

        assertTrue(restoredTab.isActive)
        assertTrue(restoredTab.hasUnsavedDrafts)
        assertFalse(restored.closeTab(restoredTab.id))
        assertTrue(restored.closeTab(restoredTab.id, force = true))
    }

    @Test
    fun malformedAndDuplicateRestoredEntriesAreIgnored() {
        val saved = Bundle().apply {
            putParcelableArrayList(
                "workspaceTabs",
                arrayListOf(
                    bundleOf(
                        "tabId" to "good",
                        "documentId" to DocumentId.random().value.toString(),
                        "uri" to "content://provider/good.pdf",
                        "name" to "Good",
                        "active" to false,
                    ),
                    bundleOf(
                        "tabId" to "bad-id",
                        "documentId" to "not-a-uuid",
                        "uri" to "content://provider/bad.pdf",
                        "name" to "Bad",
                        "active" to true,
                    ),
                    bundleOf(
                        "tabId" to "duplicate-uri",
                        "documentId" to DocumentId.random().value.toString(),
                        "uri" to "content://provider/good.pdf",
                        "name" to "Duplicate",
                        "active" to true,
                    ),
                ),
            )
        }

        val restored = IntentCoordinator(saved)

        assertEquals(1, restored.tabs.size)
        assertEquals("Good", restored.tabs.single().displayName)
        assertTrue(restored.tabs.single().isActive)
        assertFalse(restored.tabs.single().isSuspended)
    }

    @Test
    fun fiftyLogicalTabsRetainIdentityAndSingleActiveTabAfterRestore() {
        val original = IntentCoordinator()
        repeat(50) { index ->
            original.openDocument("content://provider/document-$index.pdf", "Document $index")
        }
        val selected = original.tabs[17]
        original.activateTab(selected.id)

        val restored = IntentCoordinator(original.saveState())

        assertEquals(50, restored.tabs.size)
        assertEquals(50, restored.tabs.map { it.documentId }.distinct().size)
        assertEquals(selected.id, restored.tabs.single { it.isActive }.id)
        assertEquals(49, restored.tabs.count { it.isSuspended })
    }

    @Test
    fun savesAndRestoresTabOrderAndActiveSelection() {
        val original = IntentCoordinator()
        original.openDocument("content://provider/one.pdf", "One")
        original.openDocument("content://provider/two.pdf", "Two")
        val firstTab = original.tabs.first { it.displayName == "One" }
        original.activateTab(firstTab.id)

        val restored = IntentCoordinator(original.saveState())

        assertEquals(listOf("One", "Two"), restored.tabs.map { it.displayName })
        assertTrue(restored.tabs.single { it.displayName == "One" }.isActive)
        assertFalse(restored.tabs.single { it.displayName == "Two" }.isActive)
        assertEquals(firstTab.documentId, restored.tabs.first().documentId)
    }
}
