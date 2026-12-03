package com.college.libnote.data.remote

import kotlinx.serialization.Serializable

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
    val imageLinks: ImageLinksDto? = null,
    val maturityRating: String? = null
)

@Serializable
data class ImageLinksDto(
    val smallThumbnail: String? = null,
    val thumbnail: String? = null
)
