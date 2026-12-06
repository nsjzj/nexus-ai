package com.nova.downloader

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalLayoutDirection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import android.os.Build
import android.provider.MediaStore

private val Bg = Color(0xFF0B1020)
private val Panel = Color(0xFF151D31)
private val Accent = Color(0xFF7C8CFF)
private val Muted = Color(0xFF9AA6C2)

class MainActivity : ComponentActivity() {
    private var sharedUrl by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sharedUrl = extractSharedUrl(intent)
        setContent { NovaApp(sharedUrl) }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sharedUrl = extractSharedUrl(intent)
    }

    private fun extractSharedUrl(intent: android.content.Intent?): String {
        if (intent == null) return ""
        val raw = when (intent.action) {
            android.content.Intent.ACTION_SEND -> intent.getStringExtra(android.content.Intent.EXTRA_TEXT)
            android.content.Intent.ACTION_VIEW -> intent.dataString
            else -> null
        }?.trim().orEmpty()
        return Regex("https?://[^\\s]+").find(raw)?.value?.trimEnd('.', ',', ')', ']') ?: raw
    }
}

@Composable
fun NovaApp(initialSharedUrl: String = "") {
    var url by remember { mutableStateOf(initialSharedUrl) }
    var selectedTab by remember { mutableStateOf(0) }
    LaunchedEffect(initialSharedUrl) {
        if (initialSharedUrl.isNotBlank()) {
            url = initialSharedUrl
            selectedTab = 0
        }
    }
    val context = LocalContext.current
    var engineReady by remember { mutableStateOf(false) }
    var engineError by remember { mutableStateOf<String?>(null) }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf<Float?>(null) }
    var downloadStatus by remember { mutableStateOf("جاري تجهيز محرك التنزيل...") }
    var formatChoices by remember { mutableStateOf<List<VideoFormatChoice>>(emptyList()) }
    var selectedFormatId by remember { mutableStateOf("best") }
    var isAnalyzing by remember { mutableStateOf(false) }
    var selectedType by remember { mutableStateOf("فيديو") }
    val scope = rememberCoroutineScope()

    suspend fun analyzeVideo(targetUrl: String) {
        if (targetUrl.isBlank() || isDirectFileUrl(targetUrl)) return
        isAnalyzing = true
        downloadStatus = "جاري تحليل الجودات المتاحة..."
        val result = runCatching {
            withContext(Dispatchers.IO) {
                YtDlpFormatExtractor.fetchVideoFormats(context.applicationContext, targetUrl)
            }
        }
        if (url.trim() == targetUrl) {
            result.onSuccess { formats ->
                formatChoices = formats
                selectedFormatId = "best"
                downloadStatus = if (formats.isEmpty()) {
                    "ما حصلنا صيغ فيديو متاحة لهذا الرابط"
                } else {
                    "تم العثور على ${formats.size} جودة متاحة"
                }
            }.onFailure { error ->
                formatChoices = emptyList()
                downloadStatus = "تعذر تحليل الرابط: ${error.message ?: "تحقق من الرابط وحاول مرة ثانية"}"
            }
        }
        isAnalyzing = false
    }

    LaunchedEffect(engineReady, initialSharedUrl) {
        if (engineReady && initialSharedUrl.isNotBlank() && !isDirectFileUrl(initialSharedUrl)) {
            analyzeVideo(initialSharedUrl.trim())
        }
    }

    LaunchedEffect(Unit) {
        try {
            withContext(Dispatchers.IO) { YtDlpDownloader.initialize(context.applicationContext) }
            engineReady = true
            downloadStatus = "محرك التنزيل جاهز"
        } catch (error: Exception) {
            engineError = error.message ?: "تعذر تشغيل محرك التنزيل"
            downloadStatus = engineError ?: "تعذر تشغيل محرك التنزيل"
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            background = Bg,
            surface = Panel,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Scaffold(
                containerColor = Bg,
                bottomBar = {
                    NavigationBar(containerColor = Panel, contentColor = Color.White) {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = { Icon(Icons.Default.Home, null) },
                            label = { Text("الرئيسية") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = { Icon(Icons.Default.MusicNote, null) },
                            label = { Text("الموسيقى") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            icon = { Icon(Icons.Default.Download, null) },
                            label = { Text("التحميلات") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 3,
                            onClick = { selectedTab = 3 },
                            icon = { Icon(Icons.Default.Settings, null) },
                            label = { Text("الإعدادات") }
                        )
                    }
                }
            ) { padding ->
                when (selectedTab) {
                    0 -> HomeScreen(
                        url = url,
                        onUrlChange = {
                            url = it
                            formatChoices = emptyList()
                            selectedFormatId = "best"
                        },
                        onAnalyze = { scope.launch { analyzeVideo(url.trim()) } },
                        formatChoices = formatChoices,
                        selectedFormatId = selectedFormatId,
                        onFormatChange = { selectedFormatId = it },
                        isAnalyzing = isAnalyzing,
                        onDownload = {
                            if (selectedType == "فيديو" && !isDirectFileUrl(url) && formatChoices.isEmpty()) {
                                Toast.makeText(context, "حلّل الرابط أولاً عشان تظهر الجودات المتاحة", Toast.LENGTH_LONG).show()
                                return@HomeScreen
                            }
                            if (!engineReady) {
                                Toast.makeText(context, engineError ?: "انتظر حتى يجهز محرك التنزيل", Toast.LENGTH_LONG).show()
                            } else if (isDirectFileUrl(url)) {
                                val result = startDirectDownload(context, url)
                                Toast.makeText(context, result, Toast.LENGTH_LONG).show()
                                if (result.startsWith("بدأ")) url = ""
                            } else {
                                isDownloading = true
                                downloadProgress = 0f
                                downloadStatus = "جاري بدء التنزيل..."
                                YtDlpDownloader.download(
                                    context = context,
                                    url = url.trim(),
                                    selectedFormat = if (selectedType == "فيديو") {
                                        if (selectedFormatId == "best") formatChoices.firstOrNull()
                                        else formatChoices.firstOrNull { it.formatId == selectedFormatId }
                                    } else null,
                                    audioOnly = selectedType == "صوت",
                                    onProgress = { value, eta ->
                                        downloadProgress = value
                                        downloadStatus = if (eta > 0) "جارٍ التنزيل — الوقت المتبقي تقريباً $eta ثانية" else "جارٍ التنزيل..."
                                    },
                                    onComplete = { success, message ->
                                        isDownloading = false
                                        downloadStatus = message
                                        downloadProgress = if (success) 100f else null
                                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                                        if (success) {
                                            url = ""
                                            formatChoices = emptyList()
                                            selectedFormatId = "best"
                                        }
                                    }
                                )
                            }
                        },
                        engineReady = engineReady,
                        isDownloading = isDownloading,
                        downloadProgress = downloadProgress,
                        downloadStatus = downloadStatus,
                        selectedType = selectedType,
                        onTypeChange = { selectedType = it },
                        modifier = Modifier.padding(padding)
                    )
                    1 -> MusicLibraryScreen(Modifier.padding(padding))
                    2 -> DownloadsScreen(context, Modifier.padding(padding))
                    else -> SettingsScreen(Modifier.padding(padding))
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun HomeScreen(
    url: String,
    onUrlChange: (String) -> Unit,
    onAnalyze: () -> Unit,
    formatChoices: List<VideoFormatChoice>,
    selectedFormatId: String,
    onFormatChange: (String) -> Unit,
    isAnalyzing: Boolean,
    onDownload: () -> Unit,
    engineReady: Boolean,
    isDownloading: Boolean,
    downloadProgress: Float?,
    downloadStatus: String,
    selectedType: String,
    onTypeChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        contentPadding = PaddingValues(top = 28.dp, bottom = 24.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = Accent.copy(alpha = 0.18f), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Default.Downloading, null, tint = Accent, modifier = Modifier.padding(12.dp).size(28.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Nova Downloader", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("حمّل ملفاتك وأدرها بسهولة", color = Muted, fontSize = 13.sp)
                }
            }
        }
        item {
            Surface(color = Panel, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("رابط التحميل", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = url,
                            onValueChange = onUrlChange,
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("https://example.com/video.mp4", color = Muted) },
                            leadingIcon = { Icon(Icons.Default.Link, null, tint = Accent) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Accent,
                                unfocusedBorderColor = Muted.copy(alpha = 0.35f),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("فيديو", "صوت").forEach { kind ->
                            FilterChip(
                                selected = selectedType == kind,
                                onClick = { onTypeChange(kind) },
                                label = { Text(kind) },
                                leadingIcon = {
                                    Icon(
                                        if (kind == "فيديو") Icons.Default.Videocam else Icons.Default.MusicNote,
                                        contentDescription = null
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (selectedType == "فيديو") {
                        OutlinedButton(
                            onClick = onAnalyze,
                            enabled = url.isNotBlank() && engineReady && !isAnalyzing,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (isAnalyzing) "جاري تحليل الفيديو..." else "تحليل الجودات المتاحة")
                        }
                        var qualityMenuExpanded by remember { mutableStateOf(false) }
                        val selectedFormatLabel = when {
                            selectedFormatId == "best" -> "أفضل جودة متاحة"
                            else -> formatChoices.firstOrNull { it.formatId == selectedFormatId }?.label ?: "اختر الجودة"
                        }
                        ExposedDropdownMenuBox(
                            expanded = qualityMenuExpanded,
                            onExpandedChange = { qualityMenuExpanded = !qualityMenuExpanded }
                        ) {
                            OutlinedTextField(
                                value = selectedFormatLabel,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("جودة الفيديو المتاحة") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = qualityMenuExpanded) },
                                modifier = Modifier.menuAnchor().fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Accent,
                                    unfocusedBorderColor = Muted.copy(alpha = 0.35f),
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )
                            ExposedDropdownMenu(
                                expanded = qualityMenuExpanded,
                                onDismissRequest = { qualityMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("أفضل جودة متاحة") },
                                    onClick = {
                                        onFormatChange("best")
                                        qualityMenuExpanded = false
                                    }
                                )
                                formatChoices.forEach { format ->
                                    DropdownMenuItem(
                                        text = { Text(format.label) },
                                        onClick = {
                                            onFormatChange(format.formatId)
                                            qualityMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        Text("جودة الصوت: أفضل مسار صوتي متاح", color = Muted, fontSize = 13.sp)
                    }
                    Button(
                        onClick = onDownload,
                        enabled = url.isNotBlank() && engineReady && !isDownloading,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.Download, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isDownloading) "جاري التنزيل..." else if (!engineReady) "جاري تجهيز المحرك..." else "ابدأ التحميل", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    downloadProgress?.let { progressValue ->
                        LinearProgressIndicator(
                            progress = { (progressValue / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = Accent
                        )
                    }
                    Text(
                        downloadStatus,
                        color = if (downloadStatus.startsWith("تعذر")) Color(0xFFFF8A80) else Muted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                    Text(
                        if (selectedType == "فيديو")
                            "اعرض الجودات الفعلية للرابط أولاً. إذا كانت الصورة والصوت منفصلين، يدمجهما التطبيق في ملف فيديو واحد."
                        else
                            "سيتم تنزيل المسار الصوتي المتاح كما هو، مثل M4A أو Opus؛ لا يلزم تحويله إلى MP3 حتى يعمل في المشغّل.",
                        color = Muted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }
        item {
            Text("مميزات التطبيق", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            FeatureRow(Icons.Default.Speed, "تحميل عبر مدير أندرويد", "متابعة التحميل وإشعارات النظام")
            FeatureRow(Icons.Default.Folder, "حفظ في مجلد التنزيلات", "الوصول إلى الملفات من مدير الملفات")
            FeatureRow(Icons.Default.Security, "تحميل آمن", "لا يتجاوز DRM أو قيود الوصول")
        }
    }
}

@Composable
private fun FeatureRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Accent, modifier = Modifier.size(25.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = Muted, fontSize = 12.sp)
            }
        }
    }
}

private data class DownloadEntry(val id: Long, val title: String, val status: String, val downloaded: Long, val total: Long)

@Composable
private fun DownloadsScreen(context: Context, modifier: Modifier = Modifier) {
    var entries by remember { mutableStateOf(emptyList<DownloadEntry>()) }
    fun refresh() {
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val cursor = manager.query(DownloadManager.Query())
        val result = mutableListOf<DownloadEntry>()
        cursor?.use {
            val idCol = it.getColumnIndex(DownloadManager.COLUMN_ID)
            val titleCol = it.getColumnIndex(DownloadManager.COLUMN_TITLE)
            val statusCol = it.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val downloadedCol = it.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val totalCol = it.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            while (it.moveToNext()) {
                val statusCode = if (statusCol >= 0) it.getInt(statusCol) else -1
                val statusText = when (statusCode) {
                    DownloadManager.STATUS_PENDING -> "بانتظار البدء"
                    DownloadManager.STATUS_RUNNING -> "جارٍ التحميل"
                    DownloadManager.STATUS_PAUSED -> "متوقف مؤقتاً"
                    DownloadManager.STATUS_SUCCESSFUL -> "اكتمل"
                    DownloadManager.STATUS_FAILED -> "فشل"
                    else -> "غير معروف"
                }
                result.add(DownloadEntry(
                    id = if (idCol >= 0) it.getLong(idCol) else 0L,
                    title = if (titleCol >= 0) it.getString(titleCol) ?: "ملف" else "ملف",
                    status = statusText,
                    downloaded = if (downloadedCol >= 0) it.getLong(downloadedCol) else 0L,
                    total = if (totalCol >= 0) it.getLong(totalCol) else -1L
                ))
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val projection = arrayOf(
                MediaStore.Downloads._ID,
                MediaStore.Downloads.DISPLAY_NAME,
                MediaStore.Downloads.SIZE
            )
            val savedCursor = context.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                projection,
                "${MediaStore.Downloads.RELATIVE_PATH}=?",
                arrayOf(Environment.DIRECTORY_DOWNLOADS + "/Nova Downloader/"),
                "${MediaStore.Downloads.DATE_ADDED} DESC"
            )
            savedCursor?.use {
                val savedId = it.getColumnIndex(MediaStore.Downloads._ID)
                val savedName = it.getColumnIndex(MediaStore.Downloads.DISPLAY_NAME)
                val savedSize = it.getColumnIndex(MediaStore.Downloads.SIZE)
                while (it.moveToNext()) {
                    val size = if (savedSize >= 0) it.getLong(savedSize) else 0L
                    result.add(
                        DownloadEntry(
                            id = if (savedId >= 0) -it.getLong(savedId) else 0L,
                            title = if (savedName >= 0) it.getString(savedName) ?: "ملف" else "ملف",
                            status = "اكتمل",
                            downloaded = size,
                            total = size
                        )
                    )
                }
            }
        }
        entries = result
    }
    LaunchedEffect(Unit) { refresh() }
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("التحميلات", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = { refresh() }) {
                Icon(Icons.Default.Refresh, null)
                Text("تحديث")
            }
        }
        if (entries.isEmpty()) {
            Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Download, null, tint = Accent, modifier = Modifier.size(34.dp))
                    Text("ما فيه تحميلات حالياً", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("التحميلات الجديدة بتظهر هنا.", color = Muted, fontSize = 12.sp)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(entries.size) { index ->
                    val entry = entries[index]
                    Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(entry.title, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(entry.status, color = Accent, fontSize = 12.sp)
                            if (entry.total > 0L) {
                                LinearProgressIndicator(
                                    progress = { (entry.downloaded.toFloat() / entry.total.toFloat()).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = Accent
                                )
                                Text("\${entry.downloaded / 1024} KB / \${entry.total / 1024} KB", color = Muted, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("الإعدادات", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        FeatureRow(Icons.Default.Language, "اللغة", "العربية")
        FeatureRow(Icons.Default.DarkMode, "المظهر", "داكن")
        FeatureRow(Icons.Default.Info, "حول التطبيق", "Nova Downloader 0.1.0")
    }
}

private fun isDirectFileUrl(rawUrl: String): Boolean {
    val path = Uri.parse(rawUrl.trim()).lastPathSegment?.lowercase() ?: return false
    return listOf(".mp4", ".m4v", ".mkv", ".webm", ".mp3", ".m4a", ".wav", ".flac", ".zip", ".pdf", ".apk", ".jpg", ".jpeg", ".png").any { path.endsWith(it) }
}

private fun startDirectDownload(context: Context, rawUrl: String): String {
    return try {
        val uri = Uri.parse(rawUrl.trim())
        if (uri.scheme !in listOf("http", "https") || uri.host.isNullOrBlank()) {
            return "أدخل رابطاً صحيحاً يبدأ بـ http أو https"
        }
        val fileName = uri.lastPathSegment?.takeIf { it.contains('.') } ?: "nova-download"
        val request = DownloadManager.Request(uri)
            .setTitle(fileName)
            .setDescription("يتم التنزيل بواسطة Nova Downloader")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        manager.enqueue(request)
        "بدأ التحميل. تابع تقدمه من إشعارات أندرويد."
    } catch (_: Exception) {
        "تعذر بدء التحميل. تحقق من الرابط وحاول مرة أخرى."
    }
}
