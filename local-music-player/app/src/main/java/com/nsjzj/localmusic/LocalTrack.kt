package com.nsjzj.localmusic

data class LocalTrack(
    val id: String,
    val title: String,
    val artist: String,
    val audioUri: String,
    val artworkUri: String?
)
