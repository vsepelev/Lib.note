package com.college.libnote.domain.model

import kotlinx.serialization.Serializable

data class Book(
    val id: String,
    val title: String,
    val authors: String,
    val publishedYear: String,
    val description: String,
    val categories: List<String>,
    val thumbnailUrl: String?
)

data class SavedBook(
    val book: Book,
    val userNote: String,
    val savedAtMillis: Long,
    val metadataUpdatedAtMillis: Long
)

@Serializable
data class VolumesResponseDto(
    val totalItems: Int = 0,
    val items: List<VolumeItemDto> = emptyList()
)

@Serializable
data class VolumeItemDto(
    val id: String,
    val volumeInfo: VolumeInfoDto = VolumeInfoDto()
)

@Serializable
data class VolumeInfoDto(
    val title: String? = null,
    val authors: List<String>? = null,
    val publishedDate: String? = null,
    val description: String? = null,
    val categories: List<String>? = null,
    val imageLinks: ImageLinksDto? = null
)

@Serializable
data class ImageLinksDto(
    val smallThumbnail: String? = null,
    val thumbnail: String? = null
)
