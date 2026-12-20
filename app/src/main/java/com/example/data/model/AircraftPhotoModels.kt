package com.example.data.model

data class AircraftPhotoMetadata(
    val photoId: String,
    val thumbnailUrl: String,
    val largeThumbnailUrl: String,
    val sourceLinkUrl: String,
    val photographer: String,
    val sourceName: String = "Planespotters.net"
)

sealed interface AircraftPhotoLookupState {
    data object Loading : AircraftPhotoLookupState
    data class Loaded(val photo: AircraftPhotoMetadata) : AircraftPhotoLookupState
    data class Unavailable(val reason: String? = null) : AircraftPhotoLookupState
}
