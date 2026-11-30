package org.codeforgelabs.pdfworkspace.feature.workspace.explorer

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.codeforgelabs.pdfworkspace.core.database.DocumentMetadataRepository
import org.codeforgelabs.pdfworkspace.core.database.WorkspaceDatabase
import org.codeforgelabs.pdfworkspace.core.database.entity.RootEntity
import org.codeforgelabs.pdfworkspace.core.filesystem.AndroidSafTreeTraverser
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 29) // ContentResolver.wrap(ContentProvider)
class ExplorerRecoveryTest {
    private lateinit var database: WorkspaceDatabase
    private lateinit var explorer: ExplorerViewModel
    private val store = ViewModelStore()
    private val provider = FixtureProvider()

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, WorkspaceDatabase::class.java).build()
        database.rootDao().upsertRoot(
            RootEntity("fixture-root", "content://fixture.documents/tree/root", "Fixtures", 1, 0),
        )
        val factory = viewModelFactory {
            initializer {
                ExplorerViewModel(
                    ExplorerRootRepository(database, context.contentResolver),
                    AndroidSafTreeTraverser(ContentResolver.wrap(provider)),
                    DocumentMetadataRepository(database),
                    SavedStateHandle(),
                )
            }
        }
        explorer = withContext(Dispatchers.Main) { ViewModelProvider(store, factory)[ExplorerViewModel::class.java] }
    }

    @After
    fun tearDown() = runBlocking {
        withContext(Dispatchers.Main) { store.clear() }
        database.close()
    }

    @Test
    fun accessLossClearsStaleRowsAndRecoveryKeepsDocumentIdentity() = runBlocking {
        val original = openFixtureFolder()
        val originalId = original.documentIds.getValue("fixture-pdf")

        provider.result = ListingResult.ACCESS_LOST
        withContext(Dispatchers.Main) { explorer.refresh() }
        val failure = awaitState { it.loadFailure == ExplorerLoadFailure.ACCESS_LOST }
        assertTrue(failure.items.isEmpty())
        assertTrue(failure.documentIds.isEmpty())
        assertEquals("fixture-folder", failure.activeDocumentId)

        provider.result = ListingResult.PDF
        withContext(Dispatchers.Main) { explorer.refresh() }
        val recovered = awaitState { it.documentIds.containsKey("fixture-pdf") }
        assertEquals(original.currentRoot?.id, recovered.currentRoot?.id)
        assertEquals(original.activeDocumentId, recovered.activeDocumentId)
        assertEquals(originalId, recovered.documentIds.getValue("fixture-pdf"))
    }

    @Test
    fun providerErrorsStayDistinctFromLegitimateEmptyFolder() = runBlocking {
        openFixtureFolder()

        for (result in listOf(ListingResult.NO_CURSOR, ListingResult.CURSOR_ERROR)) {
            provider.result = result
            withContext(Dispatchers.Main) { explorer.refresh() }
            val failure = awaitState { it.loadFailure == ExplorerLoadFailure.FOLDER_UNAVAILABLE }
            assertTrue(failure.items.isEmpty())
        }

        provider.result = ListingResult.EMPTY
        withContext(Dispatchers.Main) { explorer.refresh() }
        val recovered = awaitState { it.loadFailure == null && it.items.isEmpty() }
        assertEquals("fixture-root", recovered.currentRoot?.id)
        assertEquals("fixture-folder", recovered.activeDocumentId)
    }

    private suspend fun openFixtureFolder(): ExplorerUiState {
        val root = awaitState { it.items.singleOrNull()?.isFolder == true }
        withContext(Dispatchers.Main) { explorer.openFolder(root.items.single()) }
        return awaitState { it.documentIds.containsKey("fixture-pdf") }
    }

    private suspend fun awaitState(matches: (ExplorerUiState) -> Boolean): ExplorerUiState =
        withTimeout(5_000) { explorer.uiState.first { !it.isLoading && matches(it) } }

    private enum class ListingResult { PDF, EMPTY, ACCESS_LOST, NO_CURSOR, CURSOR_ERROR }

    private class FixtureProvider : ContentProvider() {
        @Volatile
        var result = ListingResult.PDF

        override fun onCreate() = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor? {
            val response = result
            if (response == ListingResult.ACCESS_LOST) throw SecurityException("Synthetic access loss")
            if (response == ListingResult.NO_CURSOR) return null
            return MatrixCursor(AndroidSafTreeTraverser.PROJECTION).apply {
                when (response) {
                    ListingResult.PDF -> if (DocumentsContract.getDocumentId(uri) == "root") {
                        addRow(arrayOf("fixture-folder", "Nested", DocumentsContract.Document.MIME_TYPE_DIR, 0L, 1L))
                    } else {
                        addRow(arrayOf("fixture-pdf", "fixture.pdf", "application/pdf", 100L, 1L))
                    }
                    ListingResult.CURSOR_ERROR -> setExtras(
                        Bundle().apply { putString(DocumentsContract.EXTRA_ERROR, "Synthetic unavailable folder") },
                    )
                    else -> Unit
                }
            }
        }

        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri = throw UnsupportedOperationException()
        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
            throw UnsupportedOperationException()

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
            throw UnsupportedOperationException()
    }
}
