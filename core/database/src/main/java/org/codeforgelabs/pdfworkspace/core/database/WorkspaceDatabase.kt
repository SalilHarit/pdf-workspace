package org.codeforgelabs.pdfworkspace.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import org.codeforgelabs.pdfworkspace.core.database.dao.DocumentDao
import org.codeforgelabs.pdfworkspace.core.database.dao.DocumentLocationDao
import org.codeforgelabs.pdfworkspace.core.database.dao.RootDao
import org.codeforgelabs.pdfworkspace.core.database.entity.DocumentEntity
import org.codeforgelabs.pdfworkspace.core.database.entity.DocumentLocationEntity
import org.codeforgelabs.pdfworkspace.core.database.entity.RootEntity

/**
 * Primary local Room database for PDF Workspace.
 */
@Database(
    entities = [
        DocumentEntity::class,
        RootEntity::class,
        DocumentLocationEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class WorkspaceDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
    abstract fun rootDao(): RootDao
    abstract fun documentLocationDao(): DocumentLocationDao

    companion object {
        const val DATABASE_NAME = "pdf_workspace.db"

        /**
         * Migration from Version 1 (documents) to Version 2 (documents + roots).
         * Preserves all existing document metadata without data loss.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `roots` (
                        `id` TEXT NOT NULL,
                        `treeUri` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `permissionFlags` INTEGER NOT NULL,
                        `lastScannedEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `document_locations` (
                        `rootId` TEXT NOT NULL,
                        `providerDocumentId` TEXT NOT NULL,
                        `documentId` TEXT NOT NULL,
                        `providerAuthority` TEXT NOT NULL,
                        `uri` TEXT NOT NULL,
                        PRIMARY KEY(`rootId`, `providerDocumentId`),
                        FOREIGN KEY(`rootId`) REFERENCES `roots`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`documentId`) REFERENCES `documents`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_document_locations_documentId` ON `document_locations` (`documentId`)")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_document_locations_providerAuthority_providerDocumentId` " +
                        "ON `document_locations` (`providerAuthority`, `providerDocumentId`)",
                )
            }
        }
    }
}
