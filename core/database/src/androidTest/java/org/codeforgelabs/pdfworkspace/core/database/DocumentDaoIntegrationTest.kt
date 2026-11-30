package org.codeforgelabs.pdfworkspace.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.codeforgelabs.pdfworkspace.core.database.entity.DocumentEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

/**
 * Integration tests validating DocumentDao transactional behavior and Flow emissions.
 */
@RunWith(AndroidJUnit4::class)
class DocumentDaoIntegrationTest {

    private lateinit var db: WorkspaceDatabase

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, WorkspaceDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    @Throws(IOException::class)
    fun closeDb() {
        db.close()
    }

    @Test
    fun testObserveAllEmitsOrderedList() = runBlocking {
        val doc1 = DocumentEntity(
            id = "doc-01",
            displayName = "older.pdf",
            mimeType = "application/pdf",
            sizeBytes = 2048L,
            modifiedAtEpochMs = 1000L,
            pageCount = 2,
            contentVersion = 1L,
            status = "ACTIVE",
        )
        val doc2 = DocumentEntity(
            id = "doc-02",
            displayName = "newer.pdf",
            mimeType = "application/pdf",
            sizeBytes = 4096L,
            modifiedAtEpochMs = 2000L,
            pageCount = 4,
            contentVersion = 1L,
            status = "ACTIVE",
        )

        db.documentDao().upsert(doc1)
        db.documentDao().upsert(doc2)

        val list = db.documentDao().observeAll().first()

        assertEquals("Must contain 2 items", 2, list.size)
        assertEquals("Newer item must be first (ordered by modified DESC)", "doc-02", list[0].id)
        assertEquals("Older item must be second", "doc-01", list[1].id)
    }

    @Test
    fun testDeleteRemovesDocument() = runBlocking {
        val doc = DocumentEntity(
            id = "doc-delete-test",
            displayName = "temporary.pdf",
            mimeType = "application/pdf",
            sizeBytes = 1024L,
            modifiedAtEpochMs = 5000L,
            pageCount = 1,
            contentVersion = 1L,
            status = "ACTIVE",
        )

        db.documentDao().upsert(doc)
        assertEquals("doc-delete-test", db.documentDao().getById("doc-delete-test")?.id)

        db.documentDao().deleteById("doc-delete-test")
        assertNull("Deleted document must return null", db.documentDao().getById("doc-delete-test"))
    }
}

