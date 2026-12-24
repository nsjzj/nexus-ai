package com.nsjzj.localmusic

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.compose.AsyncImage
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.delay
import java.util.UUID

private val AppBackground = Color(0xFF101010)
private val SurfaceColor = Color(0xFF1B1B1B)
private val MutedText = Color(0xFFAAAAAA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(16, 16, 16)
        window.navigationBarColor = android.graphics.Color.rgb(16, 16, 16)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color.White,
                onPrimary = Color.Black,
                background = AppBackground,
                surface = SurfaceColor,
                onSurface = Color.White,
                onBackground = Color.White
            )) { LocalMusicApp() }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocalMusicApp() {
    val context = LocalContext.current
    var tracks by remember { mutableStateOf(TrackStorage.load(context)) }
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var currentIndex by remember { mutableIntStateOf(-1) }
    var isPlaying by remember { mutableStateOf(false) }
    var currentPosition by remember { mutableFloatStateOf(0f) }
    var duration by remember { mutableFloatStateOf(0f) }
    var activeTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(false) }
    var editingTrack by remember { mutableStateOf<LocalTrack?>(null) }
    var editorAudioUri by remember { mutableStateOf<String?>(null) }
    var editorArtworkUri by remember { mutableStateOf<String?>(null) }
    var editorAudioLabel by remember { mutableStateOf("") }
    var showPlayer by remember { mutableStateOf(false) }

    fun persistUri(uri: android.net.Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Exception) { }
    }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            persistUri(uri)
            editorAudioUri = uri.toString()
            editorAudioLabel = queryDisplayName(context, uri) ?: "تم اختيار ملف صوتي"
        }
    }
    val artworkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            persistUri(uri)
            editorArtworkUri = uri.toString()
        }
    }

    DisposableEffect(context) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            runCatching { future.get() }.onSuccess { mediaController ->
                ContextCompat.getMainExecutor(context).execute { controller = mediaController }
            }
        }, MoreExecutors.directExecutor())
        onDispose { MediaController.releaseFuture(future) }
    }

    DisposableEffect(controller) {
        val listener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                currentIndex = controller?.currentMediaItemIndex ?: -1
            }
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlaybackStateChanged(playbackState: Int) {
                duration = (controller?.duration ?: 0L).coerceAtLeast(0L).toFloat()
            }
        }
        controller?.addListener(listener)
        onDispose { controller?.removeListener(listener) }
    }

    LaunchedEffect(controller) {
        while (true) {
            controller?.let { player ->
                currentIndex = player.currentMediaItemIndex
                isPlaying = player.isPlaying
                currentPosition = player.currentPosition.coerceAtLeast(0L).toFloat()
                duration = player.duration.takeIf { it > 0L }?.toFloat() ?: 0f
            }
            delay(400)
        }
    }

    val currentTrack = tracks.getOrNull(currentIndex)
    val visibleTracks = remember(tracks, activeTab, searchQuery) {
        if (activeTab == 1 && searchQuery.isNotBlank()) tracks.filter {
            it.title.contains(searchQuery, true) || it.artist.contains(searchQuery, true)
        } else tracks
    }

    fun playTrack(index: Int) {
        val player = controller ?: return
        if (index !in tracks.indices) return
        val mediaItems = tracks.map { track ->
            val metadata = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artist)
                .apply { track.artworkUri?.let { setArtworkUri(android.net.Uri.parse(it)) } }
                .build()
            MediaItem.Builder().setMediaId(track.id).setUri(track.audioUri).setMediaMetadata(metadata).build()
        }
        player.setMediaItems(mediaItems, index, 0L)
        player.prepare()
        player.play()
        currentIndex = index
        showPlayer = true
    }

    fun editSong(track: LocalTrack) {
        editingTrack = track
        editorAudioUri = track.audioUri
        editorArtworkUri = track.artworkUri
        editorAudioLabel = "ملف صوتي محفوظ"
        showEditor = true
    }

    Scaffold(
        containerColor = AppBackground,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingTrack = null
                    editorAudioUri = null
                    editorArtworkUri = null
                    editorAudioLabel = ""
                    showEditor = true
                },
                shape = CircleShape,
                containerColor = Color.White,
                contentColor = Color.Black
            ) { Icon(Icons.Filled.Add, contentDescription = "إضافة أغنية", modifier = Modifier.size(28.dp)) }
        },
        floatingActionButtonPosition = FabPosition.Start,
        bottomBar = {
            Column {
                if (currentTrack != null) MiniPlayer(
                    track = currentTrack,
                    playing = isPlaying,
                    onOpen = { showPlayer = true },
                    onToggle = { if (isPlaying) controller?.pause() else controller?.play() }
                )
                NavigationBar(containerColor = Color(0xFF171717), contentColor = Color.White) {
                    NavigationBarItem(
                        selected = activeTab == 0, onClick = { activeTab = 0 },
                        icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                        label = { Text("الرئيسية") }
                    )
                    NavigationBarItem(
                        selected = activeTab == 1, onClick = { activeTab = 1 },
                        icon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        label = { Text("بحث") }
                    )
                    NavigationBarItem(
                        selected = activeTab == 2, onClick = { activeTab = 2 },
                        icon = { Icon(Icons.Filled.LibraryMusic, contentDescription = null) },
                        label = { Text("المكتبة") }
                    )
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(38.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.MusicNote, contentDescription = null, tint = Color.Black)
                }
                Spacer(Modifier.width(10.dp))
                Text("صوتي", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.weight(1f))
                Text(
                    when (activeTab) { 1 -> "اكتشف أغانيك"; 2 -> "مكتبتك"; else -> "استمع بطريقتك" },
                    color = MutedText, fontSize = 12.sp
                )
            }

            when (activeTab) {
                1 -> {
                    OutlinedTextField(
                        value = searchQuery, onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        placeholder = { Text("ابحث عن أغنية أو فنان") },
                        shape = RoundedCornerShape(28.dp)
                    )
                    TrackList(
                        tracks = visibleTracks,
                        onPlay = { playTrack(tracks.indexOf(it)) },
                        onEdit = { editSong(it) },
                        onDelete = { track -> tracks = tracks.filterNot { it.id == track.id }; TrackStorage.save(context, tracks) },
                        modifier = Modifier.weight(1f)
                    )
                }
                2 -> {
                    Text("مجموعتك الموسيقية", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                    Text("${tracks.size} أغنية محفوظة على جهازك", color = MutedText, modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp))
                    TrackList(
                        tracks = tracks,
                        onPlay = { playTrack(tracks.indexOf(it)) },
                        onEdit = { editSong(it) },
                        onDelete = { track -> tracks = tracks.filterNot { it.id == track.id }; TrackStorage.save(context, tracks) },
                        modifier = Modifier.weight(1f)
                    )
                }
                else -> {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                        Text("موسيقاك، كما تحبها", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                        Text("أضف ملفاتك الصوتية وصمّم مكتبتك بنفسك.", color = MutedText, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp))
                        Text("كل الأغاني", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 12.dp))
                    }
                    TrackList(
                        tracks = tracks,
                        onPlay = { playTrack(tracks.indexOf(it)) },
                        onEdit = { editSong(it) },
                        onDelete = { track -> tracks = tracks.filterNot { it.id == track.id }; TrackStorage.save(context, tracks) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showEditor) SongEditorDialog(
        initialTrack = editingTrack,
        audioUri = editorAudioUri,
        artworkUri = editorArtworkUri,
        audioLabel = editorAudioLabel,
        onPickAudio = { audioPicker.launch(arrayOf("audio/*")) },
        onPickArtwork = { artworkPicker.launch(arrayOf("image/*")) },
        onDismiss = { showEditor = false },
        onSave = { updated ->
            tracks = if (editingTrack == null) tracks + updated else tracks.map { if (it.id == updated.id) updated else it }
            TrackStorage.save(context, tracks)
            showEditor = false
        }
    )

    if (showPlayer && currentTrack != null) NowPlayingDialog(
        track = currentTrack,
        playing = isPlaying,
        positionMs = currentPosition,
        durationMs = duration,
        onDismiss = { showPlayer = false },
        onToggle = { if (isPlaying) controller?.pause() else controller?.play() },
        onPrevious = { controller?.seekToPreviousMediaItem() },
        onNext = { controller?.seekToNextMediaItem() },
        onSeek = { controller?.seekTo(it.toLong()) }
    )
}

@Composable
private fun TrackList(
    tracks: List<LocalTrack>,
    onPlay: (LocalTrack) -> Unit,
    onEdit: (LocalTrack) -> Unit,
    onDelete: (LocalTrack) -> Unit,
    modifier: Modifier = Modifier
) {
    if (tracks.isEmpty()) {
        Column(
            modifier = modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 54.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.size(86.dp).clip(CircleShape).background(SurfaceColor), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MutedText, modifier = Modifier.size(38.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text("مكتبتك فاضية حالياً", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text("اضغط زر + لإضافة أول أغنية من جهازك", color = MutedText, fontSize = 13.sp, modifier = Modifier.padding(top = 7.dp))
        }
    } else {
        LazyColumn(modifier = modifier.fillMaxWidth()) {
            items(tracks, key = { it.id }) { track ->
                TrackRow(track, onPlay = { onPlay(track) }, onEdit = { onEdit(track) }, onDelete = { onDelete(track) })
            }
            item { Spacer(Modifier.height(18.dp)) }
        }
    }
}

@Composable
private fun TrackRow(track: LocalTrack, onPlay: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onPlay).padding(start = 20.dp, end = 12.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackArtwork(track.artworkUri, Modifier.size(54.dp))
        Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
            Text(track.title, color = Color.White, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, color = MutedText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        }
        Box {
            IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "خيارات", tint = MutedText) }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(text = { Text("تعديل البيانات") }, onClick = { menuOpen = false; onEdit() })
                DropdownMenuItem(
                    text = { Text("حذف من المكتبة") },
                    leadingIcon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null) },
                    onClick = { menuOpen = false; onDelete() }
                )
            }
        }
    }
}

@Composable
private fun TrackArtwork(uri: String?, modifier: Modifier = Modifier) {
    if (!uri.isNullOrBlank()) {
        AsyncImage(model = uri, contentDescription = "غلاف الأغنية", modifier = modifier.clip(RoundedCornerShape(9.dp)), contentScale = ContentScale.Crop)
    } else {
        Box(modifier.clip(RoundedCornerShape(9.dp)).background(Color(0xFF303030)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.MusicNote, contentDescription = null, tint = Color(0xFFBEBEBE), modifier = Modifier.size(26.dp))
        }
    }
}

@Composable
private fun MiniPlayer(track: LocalTrack, playing: Boolean, onOpen: () -> Unit, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Color(0xFF262626)).clickable(onClick = onOpen).padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackArtwork(track.artworkUri, Modifier.size(42.dp))
        Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
            Text(track.title, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, color = MutedText, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onToggle) {
            Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = "تشغيل أو إيقاف", tint = Color.White)
        }
    }
}

@Composable
private fun SongEditorDialog(
    initialTrack: LocalTrack?,
    audioUri: String?,
    artworkUri: String?,
    audioLabel: String,
    onPickAudio: () -> Unit,
    onPickArtwork: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (LocalTrack) -> Unit
) {
    var title by remember(initialTrack?.id) { mutableStateOf(initialTrack?.title.orEmpty()) }
    var artist by remember(initialTrack?.id) { mutableStateOf(initialTrack?.artist.orEmpty()) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = Color(0xFF202020)) {
            Column(Modifier.padding(21.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (initialTrack == null) "إضافة أغنية" else "تعديل الأغنية", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TrackArtwork(artworkUri, Modifier.size(76.dp))
                    Spacer(Modifier.width(13.dp))
                    Column(Modifier.weight(1f)) {
                        Text("غلاف الأغنية", color = Color.White, fontWeight = FontWeight.Medium)
                        TextButton(onClick = onPickArtwork) { Text(if (artworkUri.isNullOrBlank()) "اختيار صورة" else "تغيير الصورة") }
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("اسم الأغنية") }, shape = RoundedCornerShape(14.dp))
                OutlinedTextField(value = artist, onValueChange = { artist = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("اسم الفنان") }, shape = RoundedCornerShape(14.dp))
                Surface(
                    color = Color(0xFF303030),
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onPickAudio)
                ) {
                    Row(Modifier.padding(horizontal = 13.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.MusicNote, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (audioUri == null) "اختر ملفاً صوتياً" else "الملف الصوتي المحدد", color = Color.White, fontSize = 13.sp)
                            Text(audioLabel.ifBlank { "MP3 وملفات الصوت المدعومة" }, color = MutedText, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Filled.Add, contentDescription = null, tint = MutedText)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("إلغاء") }
                    TextButton(
                        enabled = audioUri != null,
                        onClick = {
                            val audio = audioUri ?: return@TextButton
                            onSave(LocalTrack(
                                id = initialTrack?.id ?: UUID.randomUUID().toString(),
                                title = title.trim().ifBlank { "بدون عنوان" },
                                artist = artist.trim().ifBlank { "فنان غير معروف" },
                                audioUri = audio,
                                artworkUri = artworkUri
                            ))
                        }
                    ) { Text("حفظ") }
                }
            }
        }
    }
}

@Composable
private fun NowPlayingDialog(
    track: LocalTrack,
    playing: Boolean,
    positionMs: Float,
    durationMs: Float,
    onDismiss: () -> Unit,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Float) -> Unit
) {
    var seekValue by remember { mutableFloatStateOf(positionMs) }
    var seeking by remember { mutableStateOf(false) }
    val maxDuration = durationMs.coerceAtLeast(1f)
    val shownPosition = if (seeking) seekValue else positionMs.coerceIn(0f, maxDuration)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = AppBackground) {
            Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White) }
                    Spacer(Modifier.weight(1f))
                    Text("يتم التشغيل الآن", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Spacer(Modifier.size(48.dp))
                }
                Spacer(Modifier.weight(0.45f))
                TrackArtwork(track.artworkUri, Modifier.fillMaxWidth().aspectRatio(1f))
                Spacer(Modifier.weight(0.45f))
                Column(Modifier.fillMaxWidth()) {
                    Text(track.title, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artist, color = MutedText, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
                }
                Spacer(Modifier.height(22.dp))
                Slider(
                    value = shownPosition,
                    onValueChange = { seeking = true; seekValue = it },
                    onValueChangeFinished = { onSeek(seekValue); seeking = false },
                    valueRange = 0f..maxDuration
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatTime(shownPosition.toLong()), color = MutedText, fontSize = 11.sp)
                    Text(formatTime(durationMs.toLong()), color = MutedText, fontSize = 11.sp)
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 15.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPrevious, modifier = Modifier.size(55.dp)) {
                        Icon(Icons.Filled.SkipPrevious, contentDescription = "السابق", tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                    Surface(
                        onClick = onToggle, shape = CircleShape, color = Color.White, contentColor = Color.Black,
                        modifier = Modifier.size(70.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = "تشغيل أو إيقاف", modifier = Modifier.size(38.dp))
                        }
                    }
                    IconButton(onClick = onNext, modifier = Modifier.size(55.dp)) {
                        Icon(Icons.Filled.SkipNext, contentDescription = "التالي", tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}

private fun queryDisplayName(context: android.content.Context, uri: android.net.Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index)?.substringBeforeLast('.') else null
            } else null
        }
    }.getOrNull()
}

private fun formatTime(milliseconds: Long): String {
    val seconds = (milliseconds / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(seconds / 60L, seconds % 60L)
}
