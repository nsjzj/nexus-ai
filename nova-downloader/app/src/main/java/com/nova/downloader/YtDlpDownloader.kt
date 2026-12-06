package com.nova.downloader

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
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
        maxHeight: Int?,
        onProgress: (Float, Long) -> Unit,
        onComplete: (Boolean, String) -> Unit
    ) {
        worker.execute {
            val folder = File(context.cacheDir, "nova-${System.currentTimeMillis()}")
            try {
                if (!folder.mkdirs()) throw IllegalStateException("تعذر تجهيز مجلد مؤقت")
                val template = File(folder, "%(title).120B.%(ext)s").absolutePath
                val format = maxHeight?.let { "best[height<=$it]" } ?: "best"
                val request = YtDlpRequest(url)
                    .setOutputTemplate(template)
                    .addOption("--no-playlist")
                    .addOption("-f", format)
                val future = YtDlp.executeAsync(request, DownloadProgressCallback { progress, eta, _ ->
                    main.post { onProgress(progress.coerceIn(0f, 100f), eta) }
                })
                val response = future.get()
                if (!response.isSuccess) throw IllegalStateException("محرك التنزيل لم يتمكن من إكمال الرابط")
                val file = folder.listFiles()
                    ?.filter { it.isFile && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl") }
                    ?.maxByOrNull { it.length() }
                    ?: throw IllegalStateException("لم يتم العثور على الملف بعد اكتمال التنزيل")
                val savedAs = saveToDownloads(context, file)
                main.post { onComplete(true, "اكتمل التنزيل: $savedAs") }
            } catch (error: Exception) {
                val message = error.cause?.message ?: error.message ?: "حدث خطأ غير معروف"
                main.post { onComplete(false, "تعذر التنزيل: $message") }
            } finally {
                folder.deleteRecursively()
            }
        }
    }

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
