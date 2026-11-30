package org.codeforgelabs.pdfworkspace.core.database

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.codeforgelabs.pdfworkspace.core.database.entity.RootEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DocumentMetadataRepositoryTest {
    private lateinit var database: WorkspaceDatabase
    private lateinit var repository: DocumentMetadataRepository

    @Before
    fun openDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            WorkspaceDatabase::class.java,
        ).build()
        repository = DocumentMetadataRepository(database)
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun overlappingGrantsShareOneDocumentAndKeepBothUris() = runBlocking {
        val parent = addRoot("parent")
        val child = addRoot("child")
        val first = async { repository.recordFolder(parent.id, "fixture", listOf(pdf(parent, "pdf"))) }
        val second = async { repository.recordFolder(child.id, "fixture", listOf(pdf(child, "pdf"))) }
        val id = first.await().getValue("pdf")
        assertEquals(id, second.await().getValue("pdf"))

        database.rootDao().upsertRoot(parent.copy(displayName = "Parent renamed"))
        val original = checkNotNull(database.documentDao().getById(id.value.toString()))
        database.documentDao().upsert(original.copy(pageCount = 3))

        assertEquals(id, repository.recordFolder(parent.id, "fixture", listOf(pdf(parent, "pdf"))).getValue("pdf"))
        val uris = database.documentLocationDao().getByDocumentId(id.value.toString()).map { it.uri }.toSet()
        assertEquals(setOf(pdf(parent, "pdf").uri, pdf(child, "pdf").uri), uris)
        assertEquals(3, database.documentDao().getById(id.value.toString())?.pageCount)
    }

    @Test
    fun equalNamesAndProviderIdsFromDifferentAuthoritiesKeepDistinctIdentities() = runBlocking {
        val root = addRoot("first")
        val other = addRoot("second", authority = "another")
        val items = repository.recordFolder(root.id, "fixture", listOf(pdf(root, "one"), pdf(root, "two")))
        val outside = repository.recordFolder(other.id, "another", listOf(pdf(other, "one")))
        assertNotEquals(items.getValue("one"), items.getValue("two"))
        assertNotEquals(items.getValue("one"), outside.getValue("one"))
    }

    @Test
    fun changedMetadataKeepsIdentityAndUpdatesVersionOnce() = runBlocking {
        val root = addRoot("first")
        val fixture = pdf(root, "pdf")
        val id = repository.recordFolder(root.id, "fixture", listOf(fixture)).getValue("pdf")
        val key = id.value.toString()
        val original = checkNotNull(database.documentDao().getById(key))
        database.documentDao().upsert(original.copy(pageCount = 3))

        val updated = fixture.copy(sizeBytes = 500, modifiedAtEpochMs = 2)
        repeat(2) {
            assertEquals(id, repository.recordFolder(root.id, "fixture", listOf(updated)).getValue("pdf"))
        }

        val stored = checkNotNull(database.documentDao().getById(key))
        assertEquals(500L, stored.sizeBytes)
        assertEquals(2L, stored.contentVersion)
        assertNull(stored.pageCount)
    }

    @Test
    fun repeatedIdenticalFolderReconciliationIsIdempotent() = runBlocking {
        val root = addRoot("repeat")
        val observed = pdf(root, "stable-pdf")
        val firstId = repository.recordFolder(root.id, "fixture", listOf(observed, observed)).getValue("stable-pdf")
        val key = firstId.value.toString()
        val original = checkNotNull(database.documentDao().getById(key))
        database.documentDao().upsert(original.copy(pageCount = 7))

        repeat(3) {
            val result = repository.recordFolder(root.id, "fixture", listOf(observed))
            assertEquals(firstId, result.getValue("stable-pdf"))
        }

        val stored = checkNotNull(database.documentDao().getById(key))
        val locations = database.documentLocationDao().getByDocumentId(key)
        assertEquals(1L, stored.contentVersion)
        assertEquals(7, stored.pageCount)
        assertEquals(1, locations.size)
        assertEquals(observed.uri, locations.single().uri)
    }

    @Test
    fun failedLocationWriteRollsBackDocumentReconciliation() = runBlocking {
        val root = addRoot("rollback")
        database.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER reject_document_location
            BEFORE INSERT ON document_locations
            BEGIN
                SELECT RAISE(ABORT, 'injected location write failure');
            END
            """.trimIndent(),
        )

        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking {
                repository.recordFolder(root.id, "fixture", listOf(pdf(root, "pdf")))
            }
        }

        assertEquals(0, database.documentDao().observeAll().first().size)
        database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM document_locations").use { cursor ->
            assertEquals(true, cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }

        database.openHelper.writableDatabase.execSQL("DROP TRIGGER reject_document_location")
        val recoveredId = repository.recordFolder(root.id, "fixture", listOf(pdf(root, "pdf"))).getValue("pdf")
        assertEquals(
            recoveredId,
            repository.recordFolder(root.id, "fixture", listOf(pdf(root, "pdf"))).getValue("pdf"),
        )
        assertEquals(1, database.documentDao().observeAll().first().size)
        assertEquals(1, database.documentLocationDao().getByDocumentId(recoveredId.value.toString()).size)
    }

    private suspend fun addRoot(id: String, authority: String = "fixture"): RootEntity =
        RootEntity(id, "content://$authority/tree/$id", id, 1, 0).also { database.rootDao().upsertRoot(it) }

    private fun pdf(root: RootEntity, id: String) =
        ObservedPdf(id, "${root.treeUri}/document/$id", "sample.pdf", "application/pdf", 100, 1)
}
