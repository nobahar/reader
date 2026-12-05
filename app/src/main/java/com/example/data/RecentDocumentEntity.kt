package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recent_documents")
data class RecentDocumentEntity(
    @PrimaryKey
    val uriString: String,
    val displayName: String,
    val extension: String, // "pdf" or "spdf"
    val fileSizeBytes: Long,
    val pageCount: Int,
    val lastPageIndex: Int = 0,
    val lastOpenedAt: Long,
    val isPinned: Boolean = false,
    val searchableText: String = "",
)
