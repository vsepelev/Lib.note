package com.college.libnote.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface LibnoteDao {
    @Query("SELECT * FROM cached_books WHERE searchQueryTag = :queryTag ORDER BY title ASC")
    suspend fun getCachedSearch(queryTag: String): List<CachedBookEntity>

    @Query("SELECT * FROM cached_books WHERE id = :bookId LIMIT 1")
    suspend fun getCachedBookById(bookId: String): CachedBookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedBooks(books: List<CachedBookEntity>)

    @Query("DELETE FROM cached_books WHERE searchQueryTag = :queryTag")
    suspend fun clearCacheForQuery(queryTag: String)

    @Query("SELECT * FROM saved_books ORDER BY savedAtMillis DESC")
    fun observeSavedBooks(): Flow<List<SavedBookEntity>>

    @Query("SELECT * FROM saved_books")
    suspend fun getAllSavedBooksOnce(): List<SavedBookEntity>

    @Query("SELECT * FROM saved_books WHERE bookId = :bookId LIMIT 1")
    suspend fun getSavedBookById(bookId: String): SavedBookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedBook(book: SavedBookEntity)

    @Query("DELETE FROM saved_books WHERE bookId = :bookId")
    suspend fun deleteSavedBook(bookId: String)

    @Query("""
        UPDATE saved_books 
        SET title = :title, 
            authors = :authors, 
            publishedYear = :publishedYear, 
            description = :description, 
            categoriesSerialized = :categoriesSerialized, 
            thumbnailUrl = :thumbnailUrl,
            metadataUpdatedAtMillis = :updatedAt
        WHERE bookId = :bookId
    """)
    suspend fun updateSavedBookMetadata(
        bookId: String,
        title: String,
        authors: String,
        publishedYear: String,
        description: String,
        categoriesSerialized: String,
        thumbnailUrl: String?,
        updatedAt: Long
    )
}
