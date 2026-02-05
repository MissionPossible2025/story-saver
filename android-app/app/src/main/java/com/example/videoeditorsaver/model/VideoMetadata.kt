package com.example.videoeditorsaver.model

data class VideoMetadata(
    val videoUrl: String?,
    val thumbnailUrl: String?,
    val durationSeconds: Long?,
    val width: Int?,
    val height: Int?
)
