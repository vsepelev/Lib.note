package com.college.libnote.data.repository

import com.college.libnote.BuildConfig
import com.college.libnote.data.local.LibnoteDao
import com.college.libnote.data.local.SavedBookEntity
import com.college.libnote.data.mapper.toBook
import com.college.libnote.data.mapper.toCachedEntity
import com.college.libnote.data.mapper.toDomain
import com.college.libnote.data.remote.GoogleBooksApi
import com.college.libnote.domain.model.Book
import com.college.libnote.domain.model.SavedBook
import com.college.libnote.util.ContentFilter
import com.college.libnote.util.NetworkMonitor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

sealed interface SearchResult {
    data class Success(
        val books: List<Book>,
        val isFromCache: Boolean,
        val lastUpdatedMillis: Long,
        val isStale: Boolean
    ) : SearchResult
    data object Empty : SearchResult
    data object NoCacheOffline : SearchResult
    data class Error(val message: String) : SearchResult
}

class BookRepository(
    private val api: GoogleBooksApi,
    private val dao: LibnoteDao,
    private val networkMonitor: NetworkMonitor
) {
    companion object {
        val CACHE_TTL_MILLIS = TimeUnit.DAYS.toMillis(7)
    }

    suspend fun searchBooks(rawQuery: String): SearchResult {
        val normalizedTag = rawQuery.trim().lowercase()
        if (normalizedTag.isEmpty()) return SearchResult.Empty

        ContentFilter.filterSearchResults(rawQuery, emptyList()).onFailure { err ->
            return SearchResult.Error(err.message ?: "Доступ к материалам ограничен законодательством РФ.")
        }

        val now = System.currentTimeMillis()
        val cached = dao.getCachedSearch(normalizedTag)
            .filter { ContentFilter.isBookAllowedLocal(it.toDomain()) }
        val cachedTimestamp = cached.maxOfOrNull { it.cachedAtMillis } ?: 0L
        val isCacheStale = (now - cachedTimestamp) > CACHE_TTL_MILLIS

        if (!networkMonitor.isOnline()) {
            return if (cached.isNotEmpty()) {
                SearchResult.Success(
                    books = cached.map { it.toDomain() },
                    isFromCache = true,
                    lastUpdatedMillis = cachedTimestamp,
                    isStale = isCacheStale
                )
            } else {
                SearchResult.NoCacheOffline
            }
        }

        return try {
            val response = api.searchVolumes(
                query = rawQuery.trim(),
                apiKey = BuildConfig.GOOGLE_BOOKS_API_KEY
            )
            val allowedDtos = ContentFilter.filterSearchResults(rawQuery, response.items)
                .getOrElse { err ->
                    return SearchResult.Error(err.message ?: "Доступ к материалам ограничен законодательством РФ.")
                }
            val books = allowedDtos.map { it.toDomain() }

            if (books.isEmpty()) {
                SearchResult.Empty
            } else {
                dao.clearCacheForQuery(normalizedTag)
                dao.upsertCachedBooks(books.map { it.toCachedEntity(normalizedTag, now) })
                SearchResult.Success(
                    books = books,
                    isFromCache = false,
                    lastUpdatedMillis = now,
                    isStale = false
                )
            }
        } catch (e: Exception) {
            if (cached.isNotEmpty()) {
                SearchResult.Success(
                    books = cached.map { it.toDomain() },
                    isFromCache = true,
                    lastUpdatedMillis = cachedTimestamp,
                    isStale = isCacheStale
                )
            } else {
                SearchResult.Error(e.localizedMessage ?: "Ошибка сети или Google Books API")
            }
        }
    }

    suspend fun getBookDetails(bookId: String): Pair<Book?, String> {
        val saved = dao.getSavedBookById(bookId)
        val initialNote = saved?.userNote ?: ""

        if (networkMonitor.isOnline()) {
            try {
                val dto = api.getVolumeById(bookId, BuildConfig.GOOGLE_BOOKS_API_KEY)
                val allowed = ContentFilter.filterSearchResults(dto.volumeInfo.title.orEmpty(), listOf(dto)).getOrNull()
                if (allowed.isNullOrEmpty()) return null to ""

                val remoteBook = dto.toDomain()
                dao.upsertCachedBooks(listOf(remoteBook.toCachedEntity("detail_$bookId", System.currentTimeMillis())))
                return remoteBook to initialNote
            } catch (_: Exception) { }
        }

        if (saved != null) {
            val book = saved.toBook()
            return if (ContentFilter.isBookAllowedLocal(book)) book to saved.userNote else null to ""
        }
        val cached = dao.getCachedBookById(bookId)?.toDomain()
        return if (cached != null && ContentFilter.isBookAllowedLocal(cached)) {
            cached to initialNote
        } else {
            null to ""
        }
    }

    fun observeSavedBooks(): Flow<List<SavedBook>> =
        dao.observeSavedBooks().map { list ->
            list.map { it.toDomain() }.filter { ContentFilter.isBookAllowedLocal(it.book) }
        }

    suspend fun saveBookWithNote(book: Book, note: String) {
        if (!ContentFilter.isBookAllowedLocal(book)) return
        val now = System.currentTimeMillis()
        dao.upsertSavedBook(
            SavedBookEntity(
                bookId = book.id,
                title = book.title,
                authors = book.authors,
                publishedYear = book.publishedYear,
                description = book.description,
                categoriesSerialized = book.categories.joinToString("|"),
                thumbnailUrl = book.thumbnailUrl,
                userNote = note.trim(),
                savedAtMillis = now,
                metadataUpdatedAtMillis = now
            )
        )
    }

    suspend fun deleteSavedBook(bookId: String) = dao.deleteSavedBook(bookId)

    suspend fun refreshSavedBooksMetadata(): Result<Int> {
        if (!networkMonitor.isOnline()) {
            return Result.failure(IllegalStateException("Нет подключения к интернету"))
        }
        return try {
            val savedList = dao.getAllSavedBooksOnce()
            var updatedCount = 0
            val now = System.currentTimeMillis()
            for (item in savedList) {
                val dto = api.getVolumeById(item.bookId, BuildConfig.GOOGLE_BOOKS_API_KEY)
                val allowed = ContentFilter.filterSearchResults(dto.volumeInfo.title.orEmpty(), listOf(dto)).getOrNull()
                if (allowed.isNullOrEmpty()) {
                    dao.deleteSavedBook(item.bookId)
                    continue
                }
                val fresh = dto.toDomain()
                dao.updateSavedBookMetadata(
                    bookId = item.bookId,
                    title = fresh.title,
                    authors = fresh.authors,
                    publishedYear = fresh.publishedYear,
                    description = fresh.description,
                    categoriesSerialized = fresh.categories.joinToString("|"),
                    thumbnailUrl = fresh.thumbnailUrl,
                    updatedAt = now
                )
                updatedCount++
            }
            Result.success(updatedCount)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
