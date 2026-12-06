package com.nova.downloader

import android.content.Context
import com.chaquo.python.PyObject
import com.chaquo.python.Python
import dev.ffmpegkit_maintained.ytdlp.YtDlp

data class VideoFormatChoice(
    val formatId: String,
    val height: Int,
    val extension: String,
    val hasAudio: Boolean,
    val bitrate: Double,
    val label: String
)

object YtDlpFormatExtractor {
    fun fetchVideoFormats(context: Context, url: String): List<VideoFormatChoice> {
        YtDlp.init(context.applicationContext)
        val python = Python.getInstance()
        val ytDlp = python.getModule("yt_dlp")

        // yt-dlp expects a real Python dict. Passing Kotlin mapOf() directly
        // exposes java.util.LinkedHashMap, whose get() does not accept Python's
        // optional default argument and causes: get takes 1 argument (2 given).
        val options = python.builtins.callAttr("dict")
        options.callAttr("__setitem__", "quiet", true)
        options.callAttr("__setitem__", "no_warnings", true)
        options.callAttr("__setitem__", "skip_download", true)
        options.callAttr("__setitem__", "noplaylist", true)

        val downloader = ytDlp.callAttr("YoutubeDL", options)
        val info = downloader.callAttr("extract_info", url, false)
            ?: throw IllegalStateException("تعذر قراءة معلومات الفيديو")
        val formatsObject = info.callAttr("get", "formats")
            ?: throw IllegalStateException("لم يتم العثور على صيغ للفيديو")

        val parsed = formatsObject.asList().mapNotNull { format ->
            parseFormat(format)
        }

        return parsed
            .groupBy { it.height }
            .values
            .mapNotNull { formats -> formats.maxByOrNull { it.bitrate } }
            .sortedByDescending { it.height }
    }

    private fun parseFormat(format: PyObject): VideoFormatChoice? {
        fun value(name: String): String? {
            return format.callAttr("get", name)?.toString()
                ?.takeIf { it.isNotBlank() && it != "None" }
        }

        val id = value("format_id") ?: return null
        val videoCodec = value("vcodec") ?: "none"
        if (videoCodec == "none") return null
        val height = value("height")?.toIntOrNull()?.takeIf { it > 0 } ?: return null
        val audioCodec = value("acodec") ?: "none"
        val extension = value("ext")?.uppercase() ?: "VIDEO"
        val bitrate = value("tbr")?.toDoubleOrNull() ?: 0.0
        val audioIncluded = audioCodec != "none"
        val label = "${height}p · $extension" +
            if (audioIncluded) " · صوت مدمج" else " · يحتاج دمج الصوت"

        return VideoFormatChoice(
            formatId = id,
            height = height,
            extension = extension,
            hasAudio = audioIncluded,
            bitrate = bitrate,
            label = label
        )
    }
}
