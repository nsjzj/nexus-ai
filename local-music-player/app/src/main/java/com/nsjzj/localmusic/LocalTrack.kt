package com.nsjzj.localmusic

data class LocalTrack(
    val id: String,
    val title: String,
    val artist: String,
    val audioUri: String,
    val artworkUri: String?,
    val lyrics: String = "",
    val liked: Boolean = false,
    val disliked: Boolean = false,
    val saved: Boolean = false
)
