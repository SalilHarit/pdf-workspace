package org.codeforgelabs.pdfworkspace.feature.workspace.explorer

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.room.withTransaction
import org.codeforgelabs.pdfworkspace.core.database.WorkspaceDatabase
import org.codeforgelabs.pdfworkspace.core.database.entity.RootEntity
import java.util.UUID

class ExplorerRootRepository(
    private val database: WorkspaceDatabase,
    private val resolver: ContentResolver,
) {
    private val rootDao = database.rootDao()
    val roots = rootDao.observeAllRoots()

    /** Registers a tree while retaining any existing root ID for the same URI. Call off the main thread. */
    suspend fun authorize(treeUri: Uri, resultFlags: Int): RootEntity {
        require(DocumentsContract.isTreeUri(treeUri))
        val readFlag = Intent.FLAG_GRANT_READ_URI_PERMISSION
        if (resultFlags and readFlag == 0) throw SecurityException("No folder read grant")

        val alreadyGranted = resolver.persistedUriPermissions.any { it.uri == treeUri && it.isReadPermission }
        resolver.takePersistableUriPermission(treeUri, readFlag)
        try {
            val treeId = DocumentsContract.getTreeDocumentId(treeUri)
            val documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeId)
            val column = DocumentsContract.Document.COLUMN_DISPLAY_NAME
            val name = resolver.query(documentUri, arrayOf(column), null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(column)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
            }
            return database.withTransaction {
                val existing = rootDao.getRootByUri(treeUri.toString())
                RootEntity(
                    id = existing?.id ?: UUID.randomUUID().toString(),
                    treeUri = treeUri.toString(),
                    displayName = name?.takeIf(String::isNotBlank) ?: existing?.displayName ?: treeId,
                    permissionFlags = readFlag,
                    lastScannedEpochMs = existing?.lastScannedEpochMs ?: 0,
                ).also { rootDao.upsertRoot(it) }
            }
        } catch (failure: Exception) {
            if (!alreadyGranted) {
                try {
                    resolver.releasePersistableUriPermission(treeUri, readFlag)
                } catch (releaseFailure: SecurityException) {
                    failure.addSuppressed(releaseFailure)
                }
            }
            throw failure
        }
    }
}
