package org.codeforgelabs.pdfworkspace.core.filesystem

import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import java.io.IOException

/**
 * Storage Access Framework (SAF) tree traverser.
 *
 * Invariant: Never use DocumentFile.listFiles() which performs O(N) binder IPC calls.
 * Uses direct ContentResolver cursor queries on DocumentsContract child URIs with strict projections.
 */
interface SafTreeTraverser {
    /**
     * Queries direct child documents and directories under [parentDocumentId] within [treeUri].
     * If [parentDocumentId] is null, the root document ID of the tree is queried.
     * Provider and permission failures propagate to the caller.
     */
    fun queryChildren(
        treeUri: String,
        parentDocumentId: String? = null,
    ): List<SafDocument>

    /**
     * Resolves the individual Document URI string from the tree URI and document ID.
     */
    fun buildDocumentUri(treeUri: String, documentId: String): String
}

/**
 * Production implementation of [SafTreeTraverser] executing direct ContentResolver cursor queries.
 */
class AndroidSafTreeTraverser(
    private val contentResolver: ContentResolver,
) : SafTreeTraverser {

    override fun queryChildren(
        treeUri: String,
        parentDocumentId: String?,
    ): List<SafDocument> {
        val parsedTreeUri = Uri.parse(treeUri)
        val targetDocId = parentDocumentId ?: DocumentsContract.getTreeDocumentId(parsedTreeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(parsedTreeUri, targetDocId)
        val cursor = contentResolver.query(childrenUri, PROJECTION, null, null, null)
            ?: throw IOException("Storage provider returned no cursor")

        return cursor.use {
            if (!it.extras.getString(DocumentsContract.EXTRA_ERROR).isNullOrBlank()) {
                throw IOException("Storage provider reported a folder error")
            }
            SafCursorParser.parse(it)
        }
    }

    override fun buildDocumentUri(treeUri: String, documentId: String): String {
        return DocumentsContract.buildDocumentUriUsingTree(Uri.parse(treeUri), documentId).toString()
    }

    companion object {
        val PROJECTION = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
    }
}

/**
 * Parses a cursor projected with [AndroidSafTreeTraverser.PROJECTION] into strongly typed [SafDocument] records.
 */
object SafCursorParser {
    fun parse(cursor: Cursor): List<SafDocument> {
        val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
        val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
        val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
        val modifiedIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

        val results = ArrayList<SafDocument>(cursor.count.coerceAtLeast(0))

        while (cursor.moveToNext()) {
            val docId = if (idIdx >= 0 && !cursor.isNull(idIdx)) cursor.getString(idIdx) else null
            if (docId.isNullOrEmpty()) continue

            val displayName = if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                cursor.getString(nameIdx)
            } else {
                "Unknown"
            }

            val mimeType = if (mimeIdx >= 0 && !cursor.isNull(mimeIdx)) {
                cursor.getString(mimeIdx)
            } else {
                "application/octet-stream"
            }

            val sizeBytes = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                cursor.getLong(sizeIdx)
            } else {
                0L
            }

            val lastModified = if (modifiedIdx >= 0 && !cursor.isNull(modifiedIdx)) {
                cursor.getLong(modifiedIdx)
            } else {
                0L
            }

            val isFolder = mimeType == DocumentsContract.Document.MIME_TYPE_DIR ||
                mimeType == SafDocument.MIME_TYPE_DIRECTORY

            results.add(
                SafDocument(
                    documentId = docId,
                    displayName = displayName,
                    mimeType = mimeType,
                    sizeBytes = sizeBytes,
                    lastModifiedEpochMs = lastModified,
                    isFolder = isFolder,
                ),
            )
        }

        return results
    }
}
