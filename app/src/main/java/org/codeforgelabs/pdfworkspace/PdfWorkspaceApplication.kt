package org.codeforgelabs.pdfworkspace

import android.app.Application
import androidx.room.Room
import org.codeforgelabs.pdfworkspace.core.database.WorkspaceDatabase

class PdfWorkspaceApplication : Application() {
    val database by lazy {
        Room.databaseBuilder(this, WorkspaceDatabase::class.java, WorkspaceDatabase.DATABASE_NAME)
            .addMigrations(WorkspaceDatabase.MIGRATION_1_2, WorkspaceDatabase.MIGRATION_2_3)
            .build()
    }
}
