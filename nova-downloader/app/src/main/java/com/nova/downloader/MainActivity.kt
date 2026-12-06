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

private val Bg = Color(0xFF0B1020)
private val Panel = Color(0xFF151D31)
private val Accent = Color(0xFF7C8CFF)
private val Muted = Color(0xFF9AA6C2)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NovaApp() }
    }
}

@Composable
fun NovaApp() {
    var url by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(0) }
    var started by remember { mutableIntStateOf(0) }
    val context = LocalContext.current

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
                            icon = { Icon(Icons.Default.Download, null) },
                            label = { Text("التحميلات") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            icon = { Icon(Icons.Default.Settings, null) },
                            label = { Text("الإعدادات") }
                        )
                    }
                }
            ) { padding ->
                when (selectedTab) {
                    0 -> HomeScreen(
                        url = url,
                        onUrlChange = { url = it },
                        onDownload = {
                            val result = startDirectDownload(context, url)
                            Toast.makeText(context, result, Toast.LENGTH_LONG).show()
                            if (result.startsWith("بدأ")) {
                                started += 1
                                url = ""
                            }
                        },
                        modifier = Modifier.padding(padding)
                    )
                    1 -> DownloadsScreen(started, Modifier.padding(padding))
                    else -> SettingsScreen(Modifier.padding(padding))
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    url: String,
    onUrlChange: (String) -> Unit,
    onDownload: () -> Unit,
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
                    Button(
                        onClick = onDownload,
                        enabled = url.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.Download, null)
                        Spacer(Modifier.width(8.dp))
                        Text("ابدأ التحميل", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "الإصدار الأول يدعم روابط الملفات المباشرة. دعم روابط مواقع الفيديو وقوائم التشغيل يحتاج محرك استخراج متوافق.",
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

@Composable
private fun DownloadsScreen(count: Int, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("التحميلات", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Text("التحميلات التي بدأت من Nova", color = Muted)
                Text("$count", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                Text("يمكنك متابعة الحالة من إشعارات أندرويد وتطبيق التنزيلات.", color = Muted, fontSize = 12.sp)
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
