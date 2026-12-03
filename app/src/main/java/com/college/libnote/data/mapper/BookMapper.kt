package com.college.libnote.data.mapper

import androidx.core.text.HtmlCompat
import com.college.libnote.data.local.CachedBookEntity
import com.college.libnote.data.local.SavedBookEntity
import com.college.libnote.data.remote.VolumeItemDto
import com.college.libnote.domain.model.Book
import com.college.libnote.domain.model.SavedBook

fun VolumeItemDto.toDomain(): Book {
    val info = this.volumeInfo
    val rawThumb = info.imageLinks?.thumbnail ?: info.imageLinks?.smallThumbnail
    val secureThumb = rawThumb?.replace("http://", "https://")

    val cleanDescription = info.description?.let {
        HtmlCompat.fromHtml(it, HtmlCompat.FROM_HTML_MODE_LEGACY).toString().trim()
    }?.takeIf { it.isNotBlank() } ?: "Аннотация отсутствует в базе данных."

    val year = info.publishedDate?.take(4)?.takeIf { it.all(Char::isDigit) } ?: "Год не указан"

    return Book(
        id = id,
        title = info.title?.takeIf { it.isNotBlank() } ?: "Без названия",
        authors = info.authors?.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: "Автор не указан",
        publishedYear = year,
        description = cleanDescription,
        categories = info.categories?.flatMap { it.split("/") }
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinct()
            ?: emptyList(),
        thumbnailUrl = secureThumb
    )
}

fun Book.toCachedEntity(queryTag: String, timestamp: Long): CachedBookEntity =
    CachedBookEntity(
        id = id,
        title = title,
        authors = authors,
        publishedYear = publishedYear,
        description = description,
        categoriesSerialized = categories.joinToString("|"),
        thumbnailUrl = thumbnailUrl,
        searchQueryTag = queryTag,
        cachedAtMillis = timestamp
    )

fun CachedBookEntity.toDomain(): Book =
    Book(
        id = id,
        title = title,
        authors = authors,
        publishedYear = publishedYear,
        description = description,
        categories = categoriesSerialized.split("|").filter { it.isNotBlank() },
        thumbnailUrl = thumbnailUrl
    )

fun SavedBookEntity.toBook(): Book =
    Book(
        id = bookId,
        title = title,
        authors = authors,
        publishedYear = publishedYear,
        description = description,
        categories = categoriesSerialized.split("|").filter { it.isNotBlank() },
        thumbnailUrl = thumbnailUrl
    )

fun SavedBookEntity.toDomain(): SavedBook =
    SavedBook(
        book = toBook(),
        userNote = userNote,
        savedAtMillis = savedAtMillis,
        metadataUpdatedAtMillis = metadataUpdatedAtMillis
    )
