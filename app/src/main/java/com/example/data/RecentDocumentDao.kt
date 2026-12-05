package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentDocumentDao {
    @Query("SELECT * FROM recent_documents ORDER BY isPinned DESC, lastOpenedAt DESC")
    fun observeAll(): Flow<List<RecentDocumentEntity>>

    @Query("SELECT * FROM recent_documents WHERE uriString = :uriString LIMIT 1")
    suspend fun getByUri(uriString: String): RecentDocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(document: RecentDocumentEntity)

    @Query("UPDATE recent_documents SET lastPageIndex = :pageIndex, lastOpenedAt = :openedAt WHERE uriString = :uriString")
    suspend fun updateProgress(uriString: String, pageIndex: Int, openedAt: Long)

    @Query("UPDATE recent_documents SET isPinned = :pinned WHERE uriString = :uriString")
    suspend fun setPinned(uriString: String, pinned: Boolean)

    @Query("UPDATE recent_documents SET searchableText = :searchableText WHERE uriString = :uriString")
    suspend fun updateSearchableText(uriString: String, searchableText: String)

    @Query("DELETE FROM recent_documents WHERE uriString = :uriString")
    suspend fun deleteByUri(uriString: String)
}
