package com.college.libnote.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_books")
data class CachedBookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val authors: String,
    val publishedYear: String,
    val description: String,
    val categoriesSerialized: String,
    val thumbnailUrl: String?,
    val searchQueryTag: String,
    val cachedAtMillis: Long
)

@Entity(tableName = "saved_books")
data class SavedBookEntity(
    @PrimaryKey val bookId: String,
    val title: String,
    val authors: String,
    val publishedYear: String,
    val description: String,
    val categoriesSerialized: String,
    val thumbnailUrl: String?,
    val userNote: String,
    val savedAtMillis: Long,
    val metadataUpdatedAtMillis: Long
)
