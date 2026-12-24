package com.nsjzj.localmusic

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object TrackStorage {
    private const val PREFS = "local_music_library"
    private const val KEY_TRACKS = "tracks"

    fun load(context: Context): List<LocalTrack> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_TRACKS, "[]") ?: "[]"
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val audioUri = item.optString("audioUri")
                    if (audioUri.isBlank()) continue
                    add(LocalTrack(
                        id = item.optString("id"),
                        title = item.optString("title", "بدون عنوان"),
                        artist = item.optString("artist", "فنان غير معروف"),
                        audioUri = audioUri,
                        artworkUri = item.optString("artworkUri").takeIf { it.isNotBlank() },
                        lyrics = item.optString("lyrics"),
                        liked = item.optBoolean("liked", false),
                        disliked = item.optBoolean("disliked", false),
                        saved = item.optBoolean("saved", false)
                    ))
                }
            }
        } catch (_: Exception) { emptyList() }
    }

    fun save(context: Context, tracks: List<LocalTrack>) {
        val array = JSONArray()
        tracks.forEach { track ->
            array.put(JSONObject().apply {
                put("id", track.id)
                put("title", track.title)
                put("artist", track.artist)
                put("audioUri", track.audioUri)
                put("artworkUri", track.artworkUri ?: "")
                put("lyrics", track.lyrics)
                put("liked", track.liked)
                put("disliked", track.disliked)
                put("saved", track.saved)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_TRACKS, array.toString()).apply()
    }
}
