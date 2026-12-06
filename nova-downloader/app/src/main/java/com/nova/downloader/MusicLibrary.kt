package com.nova.downloader

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

private data class NovaAudioTrack(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val duration: Long,
    val isVideo: Boolean = false,
    val mimeType: String = ""
) {
    val isMp3: Boolean get() = !isVideo && (mimeType.equals("audio/mpeg", true) || uri.toString().substringBefore('?').endsWith(".mp3", true))
    val storageKey: String get() = (if (isVideo) "video_" else "audio_") + id
}

private object NovaAudioEngine {
    @Volatile private var instance: MediaPlayer? = null
    var currentTrackId: Long? = null

    @Synchronized
    fun get(context: Context): MediaPlayer {
        return instance ?: MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
        }.also { instance = it }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MusicLibraryScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("nova_music_library", Context.MODE_PRIVATE) }
    var tracks by remember { mutableStateOf<List<NovaAudioTrack>>(emptyList()) }
    var audioPermissionGranted by remember {
        mutableStateOf(
            context.checkSelfPermission(
                if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
                else Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var videoPermissionGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= 33)
                context.checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
            else audioPermissionGranted
        )
    }
    val requestedMediaPermissions = remember {
        if (Build.VERSION.SDK_INT >= 33) arrayOf(
            Manifest.permission.READ_MEDIA_AUDIO,
            Manifest.permission.READ_MEDIA_VIDEO
        ) else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    var scanning by remember { mutableStateOf(false) }
    var selectedSection by remember { mutableIntStateOf(0) }
    var currentTrack by remember { mutableStateOf<NovaAudioTrack?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var playbackPosition by remember { mutableIntStateOf(0) }
    var playbackDuration by remember { mutableIntStateOf(0) }
    var customCoverPath by remember { mutableStateOf<String?>(null) }
    var coverBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var cropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var cropZoom by remember { mutableFloatStateOf(1f) }
    var showCoverActions by remember { mutableStateOf(false) }
    var coverTargetTrack by remember { mutableStateOf<NovaAudioTrack?>(null) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var selectedPlaylist by remember { mutableStateOf("قائمتي") }
    val favorites = remember {
        mutableStateListOf<String>().apply {
            addAll(prefs.getStringSet("favorites", emptySet()) ?: emptySet())
        }
    }
    val initialPlaylists = remember { readPlaylists(prefs.getString("playlists_json", null)) }
    val playlists = remember {
        mutableStateMapOf<String, List<String>>().apply {
            initialPlaylists.forEach { (name, ids) -> put(name, ids) }
        }
    }
    val player = remember { NovaAudioEngine.get(context) }

    fun savePlaylists() {
        prefs.edit().putString("playlists_json", writePlaylists(playlists)).apply()
    }

    fun scanAudio() {
        scanning = true
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        audioPermissionGranted = results[Manifest.permission.READ_MEDIA_AUDIO]
            ?: results[Manifest.permission.READ_EXTERNAL_STORAGE]
            ?: audioPermissionGranted
        videoPermissionGranted = if (Build.VERSION.SDK_INT >= 33) {
            results[Manifest.permission.READ_MEDIA_VIDEO] ?: videoPermissionGranted
        } else audioPermissionGranted
        if (audioPermissionGranted) scanAudio()
    }

    val coverPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bitmap = runCatching {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (bitmap != null) {
                cropBitmap = bitmap
                cropZoom = 1f
            }
        }
    }

    LaunchedEffect(scanning) {
        if (!scanning) return@LaunchedEffect
        tracks = withContext(Dispatchers.IO) { queryLocalMedia(context, videoPermissionGranted) }
        scanning = false
    }

    LaunchedEffect(currentTrack?.id) {
        val track = currentTrack ?: return@LaunchedEffect
        customCoverPath = prefs.getString("cover_${track.id}", null)
        coverBitmap = withContext(Dispatchers.IO) {
            customCoverPath?.let { path -> BitmapFactory.decodeFile(path) }
                ?: readEmbeddedArtwork(context, track.uri)
        }
    }

    DisposableEffect(player) {
        player.setOnCompletionListener {
            isPlaying = false
            playbackPosition = playbackDuration
        }
        player.setOnErrorListener { _, _, _ ->
            isPlaying = false
            true
        }
        onDispose {
            player.setOnCompletionListener(null)
            player.setOnErrorListener(null)
        }
    }

    LaunchedEffect(currentTrack?.id, isPlaying) {
        while (isPlaying) {
            playbackPosition = runCatching { player.currentPosition }.getOrDefault(playbackPosition).coerceAtLeast(0)
            delay(450)
        }
    }

    LaunchedEffect(tracks) {
        val playingId = NovaAudioEngine.currentTrackId
        if (playingId != null && currentTrack == null) {
            currentTrack = tracks.firstOrNull { it.id == playingId && !it.isVideo }
            isPlaying = runCatching { player.isPlaying }.getOrDefault(false)
            playbackDuration = runCatching { player.duration }.getOrDefault(0).coerceAtLeast(0)
            playbackPosition = runCatching { player.currentPosition }.getOrDefault(0).coerceAtLeast(0)
        }
    }

    fun playTrack(track: NovaAudioTrack) {
        if (track.isVideo) {
            runCatching {
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW)
                    .setDataAndType(track.uri, "video/*")
                    .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                context.startActivity(intent)
            }
            return
        }
        currentTrack = track
        NovaAudioEngine.currentTrackId = track.id
        isPlaying = false
        runCatching {
            player.reset()
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            player.setDataSource(context, track.uri)
            player.setOnPreparedListener {
                playbackDuration = it.duration.coerceAtLeast(0)
                playbackPosition = 0
                it.start()
                isPlaying = true
            }
            player.prepareAsync()
        }
    }

    fun saveFavorite(track: NovaAudioTrack) {
        val id = track.storageKey
        if (favorites.contains(id)) favorites.remove(id) else favorites.add(id)
        prefs.edit().putStringSet("favorites", favorites.toSet()).apply()
    }

    fun addToPlaylist(track: NovaAudioTrack) {
        val current = playlists[selectedPlaylist].orEmpty()
        if (track.storageKey !in current) {
            playlists[selectedPlaylist] = current + track.storageKey
            savePlaylists()
        }
    }

    fun saveCover() {
        val bitmap = cropBitmap ?: return
        val track = coverTargetTrack?.takeIf { it.isMp3 } ?: return
        val side = (minOf(bitmap.width, bitmap.height) / cropZoom).toInt().coerceAtLeast(1)
        val left = (bitmap.width - side) / 2
        val top = (bitmap.height - side) / 2
        val square = Bitmap.createBitmap(bitmap, left, top, side, side)
        val folder = File(context.filesDir, "covers").apply { mkdirs() }
        val file = File(folder, "audio_${track.id}.jpg")
        FileOutputStream(file).use { square.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        prefs.edit().putString("cover_${track.id}", file.absolutePath).apply()
        if (currentTrack?.id == track.id) {
            customCoverPath = file.absolutePath
            coverBitmap = square
        }
        coverTargetTrack = null
        cropBitmap = null
    }

    val playlistListState = rememberLazyListState()

    fun reorderByDrag(fromKey: String, dragDistance: Float): Boolean {
        val source = playlistListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == fromKey } ?: return false
        val targetY = source.offset + source.size / 2 + dragDistance
        val targetKey = playlistListState.layoutInfo.visibleItemsInfo
            .firstOrNull { targetY >= it.offset && targetY < it.offset + it.size }
            ?.key as? String ?: return false
        if (targetKey == fromKey) return false

        val list = playlists[selectedPlaylist].orEmpty().toMutableList()
        val fromIndex = list.indexOf(fromKey)
        val toIndex = list.indexOf(targetKey)
        if (fromIndex < 0 || toIndex < 0) return false

        val moved = list.removeAt(fromIndex)
        list.add(toIndex, moved)
        playlists[selectedPlaylist] = list
        savePlaylists()
        return true
    }

    val visibleTracks = when (selectedSection) {
        1 -> tracks.filter { it.isVideo }
        2 -> tracks.filter { it.storageKey in favorites }
        3 -> {
            val ids = playlists[selectedPlaylist].orEmpty()
            ids.mapNotNull { key -> tracks.firstOrNull { it.storageKey == key } }
        }
        else -> tracks.filterNot { it.isVideo }
    }

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("مكتبتي الموسيقية", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("${tracks.count { !it.isVideo }} صوت • ${tracks.count { it.isVideo }} فيديو على الجهاز", color = Color(0xFF9AA6C2), fontSize = 12.sp)
            }
            IconButton(onClick = {
                    if (!audioPermissionGranted || (Build.VERSION.SDK_INT >= 33 && !videoPermissionGranted)) {
                        permissionLauncher.launch(requestedMediaPermissions)
                    } else scanAudio()
                }) {
                Icon(Icons.Default.Refresh, contentDescription = "تحديث", tint = Color.White)
            }
        }

        if (currentTrack != null) {
            val topColor = remember(coverBitmap) { sampleColor(coverBitmap, 0.32f, 0.28f) }
            val bottomColor = remember(coverBitmap) { sampleColor(coverBitmap, 0.72f, 0.72f) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.verticalGradient(listOf(topColor, bottomColor, Color(0xFF10121D))))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (currentTrack?.isMp3 == true) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = {
                            coverTargetTrack = currentTrack
                            coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) {
                            Icon(Icons.Default.Image, contentDescription = null)
                            Spacer(Modifier.width(5.dp))
                            Text(if (customCoverPath == null) "اختيار صورة الغلاف" else "تغيير صورة الغلاف")
                        }
                    }
                }
                val artworkModifier = Modifier.size(190.dp)
                Artwork(
                    bitmap = coverBitmap,
                    modifier = if (currentTrack?.isMp3 == true) artworkModifier.combinedClickable(
                        onClick = { },
                        onLongClick = { showCoverActions = true }
                    ) else artworkModifier
                )
                Spacer(Modifier.height(12.dp))
                Text(currentTrack?.title.orEmpty(), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(currentTrack?.artist?.takeIf { it.isNotBlank() } ?: "ملف صوتي من جهازك", color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(formatPlaybackTime(playbackPosition), color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp)
                    Text(formatPlaybackTime(playbackDuration), color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp)
                }
                Slider(
                    value = if (playbackDuration > 0) playbackPosition.toFloat().div(playbackDuration).coerceIn(0f, 1f) else 0f,
                    onValueChange = { value ->
                        playbackPosition = (value * playbackDuration).toInt().coerceIn(0, playbackDuration.coerceAtLeast(0))
                    },
                    onValueChangeFinished = {
                        if (playbackDuration > 0) runCatching { player.seekTo(playbackPosition) }
                    },
                    enabled = playbackDuration > 0,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val audioTracks = tracks.filterNot { it.isVideo }
                    val currentIndex = audioTracks.indexOfFirst { it.id == currentTrack?.id }
                    IconButton(
                        onClick = { if (currentIndex > 0) playTrack(audioTracks[currentIndex - 1]) },
                        enabled = currentIndex > 0
                    ) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "السابق", tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                    IconButton(onClick = { currentTrack?.let { saveFavorite(it) } }) {
                        Icon(
                            if (currentTrack?.let { it.storageKey in favorites } == true) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "المفضلة",
                            tint = if (currentTrack?.let { it.storageKey in favorites } == true) Color(0xFFFF6F91) else Color.White
                        )
                    }
                    IconButton(onClick = {
                        if (player.isPlaying) {
                            player.pause()
                            isPlaying = false
                        } else if (currentTrack != null) {
                            if (playbackPosition > 0 && playbackPosition < playbackDuration) {
                                player.start()
                                isPlaying = true
                            } else currentTrack?.let { playTrack(it) }
                        }
                    }) {
                        Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "تشغيل", tint = Color.White, modifier = Modifier.size(42.dp))
                    }
                    IconButton(
                        onClick = { if (currentIndex >= 0 && currentIndex < audioTracks.lastIndex) playTrack(audioTracks[currentIndex + 1]) },
                        enabled = currentIndex >= 0 && currentIndex < audioTracks.lastIndex
                    ) {
                        Icon(Icons.Default.SkipNext, contentDescription = "التالي", tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("الأغاني", "الفيديوهات", "المفضلة", "قوائم التشغيل").forEachIndexed { index, label ->
                FilterChip(
                    selected = selectedSection == index,
                    onClick = { selectedSection = index },
                    label = { Text(label) }
                )
            }
        }

        if (selectedSection == 3) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                var menuExpanded by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { menuExpanded = true }) { Text(selectedPlaylist) }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        playlists.keys.forEach { name ->
                            DropdownMenuItem(text = { Text(name) }, onClick = {
                                selectedPlaylist = name
                                menuExpanded = false
                            })
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { showCreatePlaylist = true }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("قائمة جديدة")
                }
            }
        }

        if (!audioPermissionGranted) {
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.LibraryMusic, contentDescription = null, tint = Color(0xFF7C8CFF), modifier = Modifier.size(52.dp))
                Text("اسمح للتطبيق بقراءة الصوتيات والفيديوهات", color = Color.White, fontWeight = FontWeight.SemiBold)
                Text("نستخدم الإذن لعرض وسائط جهازك داخل المكتبة فقط.", color = Color(0xFF9AA6C2), fontSize = 12.sp)
                Button(onClick = {
                    permissionLauncher.launch(requestedMediaPermissions)
                }) { Text("السماح بالوصول للوسائط") }
            }
        } else if (scanning) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF7C8CFF))
            }
        } else if (visibleTracks.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    when (selectedSection) {
                        1 -> "ما لقينا فيديوهات محلية على الجهاز"
                        2 -> "ما أضفت أي صوت أو فيديو للمفضلة بعد"
                        3 -> "القائمة فاضية. أضف لها صوت أو فيديو من المكتبة"
                        else -> "ما لقينا ملفات صوتية على الجهاز"
                    },
                    color = Color(0xFF9AA6C2)
                )
            }
        } else {
            LazyColumn(
                state = playlistListState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 18.dp)
            ) {
                items(visibleTracks, key = { it.storageKey }) { track ->
                    AudioTrackRow(
                        track = track,
                        isFavorite = track.storageKey in favorites,
                        isCurrent = currentTrack?.id == track.id && !track.isVideo,
                        onPlay = { playTrack(track) },
                        onCoverLongPress = {
                            coverTargetTrack = track
                            showCoverActions = true
                        },
                        onFavorite = { saveFavorite(track) },
                        onAdd = { addToPlaylist(track) },
                        onMoveUp = {
                            val list = playlists[selectedPlaylist].orEmpty().toMutableList()
                            val index = list.indexOf(track.storageKey)
                            if (index > 0) {
                                val previous = list[index - 1]
                                list[index - 1] = list[index]
                                list[index] = previous
                                playlists[selectedPlaylist] = list
                                savePlaylists()
                            }
                        },
                        onMoveDown = {
                            val list = playlists[selectedPlaylist].orEmpty().toMutableList()
                            val index = list.indexOf(track.storageKey)
                            if (index >= 0 && index < list.lastIndex) {
                                val next = list[index + 1]
                                list[index + 1] = list[index]
                                list[index] = next
                                playlists[selectedPlaylist] = list
                                savePlaylists()
                            }
                        },
                        onDragReorder = { key, distance -> reorderByDrag(key, distance) },
                        showReorder = selectedSection == 3
                    )
                }
            }
        }
    }

    if (showCoverActions && coverTargetTrack?.isMp3 == true) {
        AlertDialog(
            onDismissRequest = { showCoverActions = false; coverTargetTrack = null },
            title = { Text("صورة الغلاف") },
            text = { Text("غيّر صورة هذا الملف أو ارجع للغلاف الأصلي إن كان موجوداً.") },
            confirmButton = {
                TextButton(onClick = {
                    showCoverActions = false
                    coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) {
                    Icon(Icons.Default.Image, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("اختيار من المعرض")
                }
            },
            dismissButton = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        val track = coverTargetTrack
                        if (track != null) {
                            prefs.edit().remove("cover_${track.id}").apply()
                            if (currentTrack?.id == track.id) {
                                customCoverPath = null
                                coverBitmap = readEmbeddedArtwork(context, track.uri)
                            }
                        }
                        coverTargetTrack = null
                        showCoverActions = false
                    }, enabled = customCoverPath != null) {
                        Text("إزالة الصورة")
                    }
                    TextButton(onClick = { showCoverActions = false; coverTargetTrack = null }) {
                        Text("إلغاء")
                    }
                }
            }
        )
    }

    if (showCreatePlaylist) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false },
            title = { Text("إنشاء قائمة تشغيل") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("اسم القائمة") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = newPlaylistName.trim()
                    if (name.isNotBlank() && name !in playlists.keys) {
                        playlists[name] = emptyList()
                        selectedPlaylist = name
                        savePlaylists()
                    }
                    newPlaylistName = ""
                    showCreatePlaylist = false
                    selectedSection = 3
                }) { Text("إنشاء") }
            },
            dismissButton = { TextButton(onClick = { showCreatePlaylist = false }) { Text("إلغاء") } }
        )
    }

    cropBitmap?.let { source ->
        AlertDialog(
            onDismissRequest = { cropBitmap = null },
            title = { Text("تعديل صورة الغلاف") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = source.asImageBitmap(),
                            contentDescription = "معاينة القص",
                            modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = cropZoom; scaleY = cropZoom },
                            contentScale = ContentScale.Crop
                        )
                    }
                    Text("كبّر الصورة لين تضبط داخل المربع", fontSize = 12.sp)
                    Slider(value = cropZoom, onValueChange = { cropZoom = it }, valueRange = 1f..2.5f)
                }
            },
            confirmButton = {
                TextButton(onClick = { saveCover() }) { Text("حفظ الغلاف") }
            },
            dismissButton = { TextButton(onClick = { cropBitmap = null }) { Text("إلغاء") } }
        )
    }
}

@Composable
private fun TrackArtwork(track: NovaAudioTrack, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bitmap by remember(track.storageKey) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(track.storageKey) {
        bitmap = withContext(Dispatchers.IO) {
            val prefs = context.getSharedPreferences("nova_music_library", Context.MODE_PRIVATE)
            val customPath = prefs.getString("cover_${track.id}", null)
            customPath?.let { BitmapFactory.decodeFile(it) }
                ?: if (!track.isVideo) readEmbeddedArtwork(context, track.uri) else null
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = "غلاف ${track.title}",
            modifier = modifier.clip(RoundedCornerShape(12.dp)),
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = modifier.clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF343B62), Color(0xFF171D32)))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (track.isVideo) Icons.Default.PlayArrow else Icons.Default.MusicNote,
                contentDescription = null,
                tint = Color(0xFFD6D9FF),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AudioTrackRow(
    track: NovaAudioTrack,
    isFavorite: Boolean,
    isCurrent: Boolean,
    onPlay: () -> Unit,
    onCoverLongPress: () -> Unit,
    onFavorite: () -> Unit,
    onAdd: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDragReorder: (String, Float) -> Boolean,
    showReorder: Boolean
) {
    Surface(
        color = if (isCurrent) Color(0xFF222B49) else Color(0xFF151D31),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(track.storageKey, showReorder) {
                if (showReorder) {
                    var dragDistance = 0f
                    detectDragGesturesAfterLongPress(
                        onDragStart = { dragDistance = 0f },
                        onDragEnd = { dragDistance = 0f },
                        onDragCancel = { dragDistance = 0f },
                        onDrag = { change, dragAmount ->
                            dragDistance += dragAmount.y
                            if (onDragReorder(track.storageKey, dragDistance)) dragDistance = 0f
                        }
                    )
                }
            }
            .clickable(onClick = onPlay)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrackArtwork(
                track = track,
                modifier = Modifier.size(54.dp).combinedClickable(
                    onClick = onPlay,
                    onLongClick = { if (track.isMp3) onCoverLongPress() }
                )
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(track.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (track.isVideo) "فيديو من الجهاز" else track.artist.ifBlank { "ملف صوتي" }, color = Color(0xFF9AA6C2), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (showReorder) {
                IconButton(onClick = onMoveUp) { Icon(Icons.Default.ArrowUpward, contentDescription = "للأعلى", tint = Color.White) }
                IconButton(onClick = onMoveDown) { Icon(Icons.Default.ArrowDownward, contentDescription = "للأسفل", tint = Color.White) }
            } else {
                IconButton(onClick = onAdd) { Icon(Icons.Default.PlaylistAdd, contentDescription = "إضافة إلى القائمة", tint = Color.White) }
            }
            IconButton(onClick = onFavorite) {
                Icon(if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = "المفضلة", tint = if (isFavorite) Color(0xFFFF6F91) else Color(0xFFADB7D0))
            }
        }
    }
}

@Composable
private fun Artwork(bitmap: Bitmap?, modifier: Modifier = Modifier) {
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "غلاف الصوت",
            modifier = modifier.clip(RoundedCornerShape(14.dp)),
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFF34384A)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.LibraryMusic, contentDescription = null, tint = Color(0xFFADB7D0), modifier = Modifier.size(58.dp))
        }
    }
}

private fun queryLocalMedia(context: Context, includeVideos: Boolean): List<NovaAudioTrack> {
    val tracks = mutableListOf<NovaAudioTrack>()
    val audioProjection = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.DURATION,
        MediaStore.Audio.Media.MIME_TYPE
    )
    context.contentResolver.query(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        audioProjection,
        null,
        null,
        "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
    )?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
        val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
        val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
        val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
        while (cursor.moveToNext()) {
            val id = cursor.getLong(idCol)
            tracks.add(
                NovaAudioTrack(
                    id = id,
                    uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id),
                    title = cursor.getString(titleCol) ?: "صوت بدون عنوان",
                    artist = cursor.getString(artistCol)?.takeIf { name -> name != "<unknown>" } ?: "",
                    duration = cursor.getLong(durationCol),
                    mimeType = cursor.getString(mimeCol) ?: ""
                )
            )
        }
    }

    if (includeVideos) {
        val videoProjection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DURATION
        )
        context.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            videoProjection,
            null,
            null,
            "${MediaStore.Video.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
        val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
        val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
        while (cursor.moveToNext()) {
            val id = cursor.getLong(idCol)
            tracks.add(
                NovaAudioTrack(
                    id = id,
                    uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id),
                    title = cursor.getString(titleCol) ?: "فيديو بدون عنوان",
                    artist = "فيديو من جهازك",
                    duration = cursor.getLong(durationCol),
                    isVideo = true
                )
            )
        }
    }
    }
    return tracks
}

private fun readEmbeddedArtwork(context: Context, uri: Uri): Bitmap? {
    return runCatching {
        val retriever = MediaMetadataRetriever()
        retriever.setDataSource(context, uri)
        val bytes = retriever.embeddedPicture
        retriever.release()
        bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
    }.getOrNull()
}

private fun formatPlaybackTime(milliseconds: Int): String {
    val seconds = milliseconds.coerceAtLeast(0) / 1000
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}

private fun sampleColor(bitmap: Bitmap?, xRatio: Float, yRatio: Float): Color {
    if (bitmap == null) return Color(0xFF29314B)
    val x = (bitmap.width * xRatio).toInt().coerceIn(0, bitmap.width - 1)
    val y = (bitmap.height * yRatio).toInt().coerceIn(0, bitmap.height - 1)
    val pixel = bitmap.getPixel(x, y)
    return Color(
        red = android.graphics.Color.red(pixel),
        green = android.graphics.Color.green(pixel),
        blue = android.graphics.Color.blue(pixel),
        alpha = 255
    )
}

private fun readPlaylists(raw: String?): MutableMap<String, List<String>> {
    val result = linkedMapOf<String, List<String>>()
    if (!raw.isNullOrBlank()) {
        runCatching {
            val json = JSONObject(raw)
            json.keys().forEach { key ->
                val array = json.optJSONArray(key) ?: JSONArray()
                result[key] = (0 until array.length()).mapNotNull { index -> array.optString(index).takeIf { it.isNotBlank() } }
            }
        }
    }
    if (result.isEmpty()) result["قائمتي"] = emptyList()
    return result
}

private fun writePlaylists(playlists: Map<String, List<String>>): String {
    val json = JSONObject()
    playlists.forEach { (name, ids) ->
        val array = JSONArray()
        ids.forEach { array.put(it) }
        json.put(name, array)
    }
    return json.toString()
}
