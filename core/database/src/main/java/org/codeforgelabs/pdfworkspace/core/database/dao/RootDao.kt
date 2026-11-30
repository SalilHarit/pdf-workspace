package org.codeforgelabs.pdfworkspace.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import org.codeforgelabs.pdfworkspace.core.database.entity.RootEntity

@Dao
interface RootDao {
    @Query("SELECT * FROM roots ORDER BY displayName ASC")
    fun observeAllRoots(): Flow<List<RootEntity>>

    @Query("SELECT * FROM roots WHERE id = :id")
    suspend fun getRootById(id: String): RootEntity?

    @Query("SELECT * FROM roots WHERE treeUri = :treeUri")
    suspend fun getRootByUri(treeUri: String): RootEntity?

    @Upsert
    suspend fun upsertRoot(root: RootEntity)

    @Query("DELETE FROM roots WHERE id = :id")
    suspend fun deleteRootById(id: String)
}

