package com.nova.downloader

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import dev.ffmpegkit_maintained.ytdlp.DownloadProgressCallback
import dev.ffmpegkit_maintained.ytdlp.YtDlp
import dev.ffmpegkit_maintained.ytdlp.YtDlpRequest
import java.io.File
import java.util.concurrent.Executors

object YtDlpDownloader {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    fun initialize(context: Context) {
        YtDlp.init(context.applicationContext)
    }

    fun download(
        context: Context,
        url: String,
        selectedFormat: VideoFormatChoice?,
        audioOnly: Boolean,
        onProgress: (Float, Long) -> Unit,
        onComplete: (Boolean, String) -> Unit
    ) {
        worker.execute {
            val folder = File(context.cacheDir, "nova-${System.currentTimeMillis()}")
            try {
                if (!folder.mkdirs()) throw IllegalStateException("تعذر تجهيز مجلد مؤقت")
                val resultFile = if (audioOnly) {
                    downloadSegment(
                        url = url,
                        folder = folder,
                        template = File(folder, "%(title).120B.%(ext)s").absolutePath,
                        format = "bestaudio",
                        progressScale = 1f,
                        progressOffset = 0f,
                        onProgress = onProgress
                    )
                } else {
                    val videoFile = downloadSegment(
                        url = url,
                        folder = folder,
                        template = File(folder, "video_%(title).120B.%(ext)s").absolutePath,
                        format = selectedFormat?.formatId ?: "bestvideo[height<=2160]",
                        progressScale = if (selectedFormat?.hasAudio == true) 1f else 0.5f,
                        progressOffset = 0f,
                        onProgress = onProgress
                    )

                    if (selectedFormat?.hasAudio == true) {
                        val namedVideo = File(folder, videoFile.name.removePrefix("video_"))
                        if (!videoFile.renameTo(namedVideo)) {
                            videoFile.copyTo(namedVideo, overwrite = true)
                            videoFile.delete()
                        }
                        namedVideo
                    } else {
                        val audioFile = downloadSegment(
                            url = url,
                            folder = folder,
                            template = File(folder, "audio_%(title).120B.%(ext)s").absolutePath,
                            format = "bestaudio",
                            progressScale = 0.5f,
                            progressOffset = 50f,
                            onProgress = onProgress
                        )

                        main.post { onProgress(98f, 0L) }
                        val videoTitle = videoFile.name.removePrefix("video_").substringBeforeLast('.', "video")
                        val merged = File(folder, "$videoTitle.mkv")
                        val command = "-y -i ${quote(videoFile.absolutePath)} -i ${quote(audioFile.absolutePath)} " +
                            "-map 0:v:0 -map 1:a:0 -c copy ${quote(merged.absolutePath)}"
                        val session = FFmpegKit.execute(command)
                        if (!ReturnCode.isSuccess(session.returnCode)) {
                            val detail = session.failStackTrace?.takeIf { it.isNotBlank() }
                                ?: session.output?.takeLast(500)
                                ?: "تعذر دمج الصوت مع الفيديو"
                            throw IllegalStateException(detail)
                        }
                        merged
                    }
                }
                val savedAs = saveToDownloads(context, resultFile)
                main.post { onComplete(true, "اكتمل التنزيل: $savedAs") }
            } catch (error: Exception) {
                val message = error.cause?.message ?: error.message ?: "حدث خطأ غير معروف"
                main.post { onComplete(false, "تعذر التنزيل: $message") }
            } finally {
                folder.deleteRecursively()
            }
        }
    }

    private fun downloadSegment(
        url: String,
        folder: File,
        template: String,
        format: String,
        progressScale: Float,
        progressOffset: Float,
        onProgress: (Float, Long) -> Unit
    ): File {
        val request = YtDlpRequest(url)
            .setOutputTemplate(template)
            .addOption("--no-playlist")
            .addOption("-f", format)
        val future = YtDlp.executeAsync(request, DownloadProgressCallback { progress, eta, _ ->
            val scaled = (progressOffset + progress.coerceIn(0f, 100f) * progressScale).coerceIn(0f, 99f)
            main.post { onProgress(scaled, eta) }
        })
        val response = future.get()
        if (!response.isSuccess) {
            throw IllegalStateException("تعذر تنزيل أحد مسارات الوسائط")
        }
        val prefix = File(template.substringBefore("%(")).name
        return folder.listFiles()
            ?.filter { it.isFile && it.name.startsWith(prefix) && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl") }
            ?.maxByOrNull { it.length() }
            ?: throw IllegalStateException("لم يتم العثور على ملف التنزيل")
    }

    private fun quote(path: String): String = "\"" + path.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    private fun saveToDownloads(context: Context, source: File): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, source.name)
                put(MediaStore.Downloads.MIME_TYPE, mimeType(source.name))
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Nova Downloader")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri: Uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("تعذر إنشاء الملف في مجلد التنزيلات")
            try {
                resolver.openOutputStream(uri)?.use { output ->
                    source.inputStream().use { input -> input.copyTo(output) }
                } ?: throw IllegalStateException("تعذر فتح الملف للحفظ")
                val complete = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(uri, complete, null, null)
                return source.name
            } catch (error: Exception) {
                resolver.delete(uri, null, null)
                throw error
            }
        }
        val targetDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: throw IllegalStateException("مساحة التخزين غير متاحة")
        if (!targetDir.exists()) targetDir.mkdirs()
        val target = File(targetDir, source.name)
        source.copyTo(target, overwrite = true)
        return target.absolutePath
    }

    private fun mimeType(name: String): String {
        val extension = name.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "application/octet-stream"
    }
}
