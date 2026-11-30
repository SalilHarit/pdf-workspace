package org.codeforgelabs.pdfworkspace.core.database

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.codeforgelabs.pdfworkspace.core.database.entity.DocumentEntity
import org.codeforgelabs.pdfworkspace.core.database.entity.RootEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

/**
 * Connected instrumentation test for Room database operations and schema validation on device/AVD.
 */
@RunWith(AndroidJUnit4::class)
class WorkspaceDatabaseTest {

    private lateinit var db: WorkspaceDatabase

    @get:Rule
    val migrations = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), WorkspaceDatabase::class.java)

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
    fun insertAndRetrieveDocument() = runBlocking {
        val doc = DocumentEntity(
            id = "test-uuid-001",
            displayName = "sample.pdf",
            mimeType = "application/pdf",
            sizeBytes = 1024L,
            modifiedAtEpochMs = System.currentTimeMillis(),
            pageCount = 5,
            contentVersion = 1L,
            status = "INDEXED",
        )

        db.documentDao().upsert(doc)
        val retrieved = db.documentDao().getById("test-uuid-001")

        assertNotNull(retrieved)
        assertEquals("sample.pdf", retrieved?.displayName)
        assertEquals(5, retrieved?.pageCount)
    }

    @Test
    fun insertAndRetrieveRootEntity() = runBlocking {
        val root = RootEntity(
            id = "root-01",
            treeUri = "content://com.android.externalstorage.documents/tree/primary%3APDFs",
            displayName = "PDFs",
            permissionFlags = 3,
            lastScannedEpochMs = 1700000000000L,
        )

        db.rootDao().upsertRoot(root)
        val retrieved = db.rootDao().getRootById("root-01")

        assertNotNull(retrieved)
        assertEquals("PDFs", retrieved?.displayName)
        assertEquals("content://com.android.externalstorage.documents/tree/primary%3APDFs", retrieved?.treeUri)

        val rootsList = db.rootDao().observeAllRoots().first()
        assertEquals(1, rootsList.size)
        assertEquals("root-01", rootsList[0].id)
    }

    @Test
    fun deleteRootEntity() = runBlocking {
        val root = RootEntity(
            id = "root-to-delete",
            treeUri = "content://com.android.externalstorage.documents/tree/primary%3AArchive",
            displayName = "Archive",
            permissionFlags = 1,
            lastScannedEpochMs = 1700000000000L,
        )

        db.rootDao().upsertRoot(root)
        db.rootDao().deleteRootById("root-to-delete")

        val retrieved = db.rootDao().getRootById("root-to-delete")
        assertNull(retrieved)
    }

    @Test
    fun migrateVersionOnePreservesDocumentsAndCreatesRootsTable() {
        val name = "workspace-v1-migration-test.db"
        migrations.createDatabase(name, 1).use {
            it.execSQL(
                """
                INSERT INTO documents (id, displayName, mimeType, sizeBytes, modifiedAtEpochMs, pageCount, contentVersion, status)
                VALUES ('document-1', 'fixture.pdf', 'application/pdf', 100, 0, 1, 1, 'INDEXED')
                """.trimIndent(),
            )
        }

        migrations.runMigrationsAndValidate(name, 2, true, WorkspaceDatabase.MIGRATION_1_2).use {
            it.query("SELECT displayName FROM documents WHERE id = 'document-1'").use { document ->
                assertEquals(true, document.moveToFirst())
                assertEquals("fixture.pdf", document.getString(0))
            }
            it.query("SELECT COUNT(*) FROM roots").use { roots ->
                assertEquals(true, roots.moveToFirst())
                assertEquals(0, roots.getInt(0))
            }
        }
    }

    @Test
    fun migrateVersionTwoPreservesRootsAndDocuments() {
        val name = "workspace-v2-migration-test.db"
        migrations.createDatabase(name, 2).use {
            it.execSQL("INSERT INTO roots VALUES ('root-1', 'content://fixture/tree/root', 'Fixtures', 1, 0)")
            it.execSQL("INSERT INTO documents VALUES ('document-1', 'fixture.pdf', 'application/pdf', 100, 0, 1, 1, 'ACTIVE')")
        }

        migrations.runMigrationsAndValidate(name, 3, true, WorkspaceDatabase.MIGRATION_2_3).use {
            it.execSQL(
                "INSERT INTO document_locations VALUES ('root-1', 'fixture-1', 'document-1', 'fixture', " +
                    "'content://fixture/tree/root/document/fixture-1')",
            )
            it.query(
                "SELECT roots.displayName, documents.displayName FROM document_locations " +
                    "JOIN roots ON roots.id = rootId JOIN documents ON documents.id = documentId",
            ).use { rows ->
                assertEquals(true, rows.moveToFirst())
                assertEquals("Fixtures", rows.getString(0))
                assertEquals("fixture.pdf", rows.getString(1))
            }
        }
    }
}
