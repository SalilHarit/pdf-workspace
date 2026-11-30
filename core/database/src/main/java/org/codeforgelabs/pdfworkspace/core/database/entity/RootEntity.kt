package org.codeforgelabs.pdfworkspace.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Persisted Storage Access Framework (SAF) authorized root folder.
 * [treeUri] is the persistable content URI granted via ACTION_OPEN_DOCUMENT_TREE.
 */
@Entity(tableName = "roots")
data class RootEntity(
    @PrimaryKey
    val id: String,
    val treeUri: String,
    val displayName: String,
    val permissionFlags: Int,
    val lastScannedEpochMs: Long,
)

