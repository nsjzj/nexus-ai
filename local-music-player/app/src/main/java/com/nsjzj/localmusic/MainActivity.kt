package com.nsjzj.localmusic

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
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
    var shuffleEnabled by remember { mutableStateOf(false) }
    val repeatModeState = remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
    val repeatMode by remember { derivedStateOf { repeatModeState.intValue } }
    var activeTab by remember { mutableIntStateOf(0) }
    var libraryFilter by remember { mutableIntStateOf(0) }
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
    // Android Photo Picker opens the device gallery/photo chooser rather than the file browser.
    val artworkPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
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
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                shuffleEnabled = shuffleModeEnabled
            }
            override fun onRepeatModeChanged(repeatMode: Int) {
                repeatModeState.intValue = repeatMode
            }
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
    fun updateTrack(updated: LocalTrack) {
        tracks = tracks.map { if (it.id == updated.id) updated else it }
        TrackStorage.save(context, tracks)
    }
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
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        TextButton(onClick = { libraryFilter = 0 }) {
                            Text("كل الأغاني", color = if (libraryFilter == 0) Color.White else MutedText)
                        }
                        TextButton(onClick = { libraryFilter = 1 }) {
                            Text("المفضلة", color = if (libraryFilter == 1) Color.White else MutedText)
                        }
                    }
                    TrackList(
                        tracks = if (libraryFilter == 1) tracks.filter { it.saved || it.liked } else tracks,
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
        onPickArtwork = {
            artworkPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onDismiss = { showEditor = false },
        onSave = { updated ->
            tracks = if (editingTrack == null) tracks + updated else tracks.map { if (it.id == updated.id) updated else it }
            TrackStorage.save(context, tracks)
            showEditor = false
        }
    )

    if (showPlayer && currentTrack != null) NowPlayingDialog(
        track = currentTrack,
        tracks = tracks,
        currentIndex = currentIndex,
        playing = isPlaying,
        positionMs = currentPosition,
        durationMs = duration,
        shuffleEnabled = shuffleEnabled,
        repeatMode = repeatMode,
        onDismiss = { showPlayer = false },
        onToggle = { if (isPlaying) controller?.pause() else controller?.play() },
        onPrevious = { controller?.seekToPreviousMediaItem() },
        onNext = { controller?.seekToNextMediaItem() },
        onSeek = { controller?.seekTo(it.toLong()) },
        onToggleShuffle = {
            controller?.let { player ->
                player.shuffleModeEnabled = !player.shuffleModeEnabled
                shuffleEnabled = player.shuffleModeEnabled
            }
        },
        onToggleRepeat = {
            controller?.let { player ->
                val nextMode = when (player.repeatMode) {
                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                    else -> Player.REPEAT_MODE_OFF
                }
                player.repeatMode = nextMode
                repeatModeState.intValue = nextMode
            }
        },
        onToggleLike = { updateTrack(currentTrack.copy(liked = !currentTrack.liked, disliked = false)) },
        onToggleDislike = { updateTrack(currentTrack.copy(disliked = !currentTrack.disliked, liked = false)) },
        onToggleSave = { updateTrack(currentTrack.copy(saved = !currentTrack.saved)) },
        onShare = { shareTrack(context, currentTrack) },
        onEdit = { showPlayer = false; editSong(currentTrack) },
        onPlayTrack = { playTrack(it) }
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
    var lyrics by remember(initialTrack?.id) { mutableStateOf(initialTrack?.lyrics.orEmpty()) }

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
                OutlinedTextField(
                    value = lyrics,
                    onValueChange = { lyrics = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 5,
                    label = { Text("كلمات الأغنية (اختياري)") },
                    shape = RoundedCornerShape(14.dp)
                )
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
                                artworkUri = artworkUri,
                                lyrics = lyrics.trim()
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
    tracks: List<LocalTrack>,
    currentIndex: Int,
    playing: Boolean,
    positionMs: Float,
    durationMs: Float,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    onDismiss: () -> Unit,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
    onToggleSave: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onPlayTrack: (Int) -> Unit
) {
    var seekValue by remember { mutableFloatStateOf(positionMs) }
    var seeking by remember { mutableStateOf(false) }
    var selectedSection by remember { mutableIntStateOf(0) }
    var moreExpanded by remember { mutableStateOf(false) }
    val maxDuration = durationMs.coerceAtLeast(1f)
    val shownPosition = if (seeking) seekValue else positionMs.coerceIn(0f, maxDuration)
    val relatedTracks = tracks.filter { it.id != track.id }
        .sortedByDescending { it.artist.equals(track.artist, ignoreCase = true) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(Modifier.fillMaxSize(), color = AppBackground) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF3B1A32), Color(0xFF241321), Color(0xFF120C13))
                        )
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Player header: audio is selected; local files do not provide a video stream.
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "إغلاق المشغل", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(30.dp))
                            .background(Color(0x3320102A))
                            .padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "فيديو",
                            color = Color(0xFF9A8798),
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                        )
                        Text(
                            "أغنية",
                            color = Color.White,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color(0x553D2940))
                                .padding(horizontal = 15.dp, vertical = 7.dp)
                        )
                    }
                    Box {
                        IconButton(onClick = { moreExpanded = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "المزيد", tint = Color.White)
                        }
                        DropdownMenu(expanded = moreExpanded, onDismissRequest = { moreExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text("تعديل معلومات الأغنية") },
                                onClick = { moreExpanded = false; onEdit() }
                            )
                            DropdownMenuItem(
                                text = { Text("مشاركة الأغنية") },
                                onClick = { moreExpanded = false; onShare() }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
                TrackArtwork(
                    track.artworkUri,
                    Modifier
                        .fillMaxWidth(0.92f)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(18.dp))
                )
                Spacer(Modifier.height(27.dp))

                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                    Text(
                        track.title,
                        color = Color.White,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Normal,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End
                    )
                    Text(
                        track.artist,
                        color = Color(0xFFC3B2C1),
                        fontSize = 16.sp,
                        modifier = Modifier.padding(top = 4.dp),
                        textAlign = TextAlign.End
                    )
                }

                Spacer(Modifier.height(15.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayerAction(
                        icon = Icons.Filled.ThumbUp,
                        label = "إعجاب",
                        tint = if (track.liked) Color(0xFFFFD6EA) else Color.White,
                        onClick = onToggleLike
                    )
                    PlayerAction(
                        icon = Icons.Filled.ThumbDown,
                        label = "ليس إعجابي",
                        tint = if (track.disliked) Color(0xFFFFB5C5) else Color.White,
                        onClick = onToggleDislike
                    )
                    PlayerAction(
                        icon = if (track.saved) Icons.Filled.Bookmark else Icons.Filled.PlaylistAdd,
                        label = if (track.saved) "محفوظة" else "حفظ",
                        tint = if (track.saved) Color(0xFFFFD6EA) else Color.White,
                        onClick = onToggleSave
                    )
                    PlayerAction(
                        icon = Icons.Filled.Share,
                        label = "مشاركة",
                        tint = Color.White,
                        onClick = onShare
                    )
                }

                Spacer(Modifier.height(14.dp))
                Slider(
                    value = shownPosition,
                    onValueChange = { seeking = true; seekValue = it },
                    onValueChangeFinished = { onSeek(seekValue); seeking = false },
                    valueRange = 0f..maxDuration,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatTime(shownPosition.toLong()), color = Color(0xFFC2B5C0), fontSize = 12.sp)
                    Text(formatTime(durationMs.toLong()), color = Color(0xFFC2B5C0), fontSize = 12.sp)
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onToggleRepeat) {
                        Icon(
                            if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                            contentDescription = "التكرار",
                            tint = if (repeatMode == Player.REPEAT_MODE_OFF) Color.White else Color(0xFFFFD6EA),
                            modifier = Modifier.size(25.dp)
                        )
                    }
                    IconButton(onClick = onNext) {
                        Icon(Icons.Filled.SkipNext, contentDescription = "التالي", tint = Color.White, modifier = Modifier.size(31.dp))
                    }
                    Surface(
                        onClick = onToggle,
                        shape = CircleShape,
                        color = Color.White,
                        contentColor = Color.Black,
                        modifier = Modifier.size(72.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (playing) "إيقاف مؤقت" else "تشغيل",
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                    IconButton(onClick = onPrevious) {
                        Icon(Icons.Filled.SkipPrevious, contentDescription = "السابق", tint = Color.White, modifier = Modifier.size(31.dp))
                    }
                    IconButton(onClick = onToggleShuffle) {
                        Icon(
                            Icons.Filled.Shuffle,
                            contentDescription = "تشغيل عشوائي",
                            tint = if (shuffleEnabled) Color(0xFFFFD6EA) else Color.White,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }

                Spacer(Modifier.height(28.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayerSectionTab("التالي", selectedSection == 0) { selectedSection = 0 }
                    PlayerSectionTab("كلمات الأغنية", selectedSection == 1) { selectedSection = 1 }
                    PlayerSectionTab("محتوى مشابه", selectedSection == 2) { selectedSection = 2 }
                }
                Spacer(Modifier.height(12.dp))

                when (selectedSection) {
                    0 -> {
                        val upcoming = tracks.drop((currentIndex + 1).coerceAtLeast(0))
                        if (upcoming.isEmpty()) {
                            Text("ما فيه أغاني أخرى في قائمة التشغيل", color = Color(0xFFC2B5C0), modifier = Modifier.padding(vertical = 18.dp))
                        } else {
                            upcoming.take(8).forEach { nextTrack ->
                                PlayerTrackItem(nextTrack) {
                                    val nextIndex = tracks.indexOfFirst { it.id == nextTrack.id }
                                    if (nextIndex >= 0) onPlayTrack(nextIndex)
                                }
                            }
                        }
                    }
                    1 -> {
                        if (track.lyrics.isBlank()) {
                            Text(
                                "ما أُضيفت كلمات لهذه الأغنية بعد.\nتقدر تضيفها من «تعديل معلومات الأغنية».",
                                color = Color(0xFFC2B5C0),
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp)
                            )
                        } else {
                            Text(
                                track.lyrics,
                                color = Color.White,
                                fontSize = 16.sp,
                                lineHeight = 27.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)
                            )
                        }
                    }
                    else -> {
                        if (relatedTracks.isEmpty()) {
                            Text("أضف أغاني أخرى حتى يظهر المحتوى المشابه هنا.", color = Color(0xFFC2B5C0), modifier = Modifier.padding(vertical = 18.dp))
                        } else {
                            relatedTracks.take(8).forEach { related ->
                                PlayerTrackItem(related) {
                                    val nextIndex = tracks.indexOfFirst { it.id == related.id }
                                    if (nextIndex >= 0) onPlayTrack(nextIndex)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(26.dp))
            }
        }
    }
}

@Composable
private fun PlayerAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onClick) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(23.dp))
        }
        Text(label, color = Color(0xFFD0C2CE), fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun PlayerSectionTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) Color.White else Color(0xFFB5A6B3),
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier.clickable(onClick = onClick).padding(vertical = 10.dp)
    )
}

@Composable
private fun PlayerTrackItem(track: LocalTrack, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackArtwork(track.artworkUri, Modifier.size(46.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(track.title, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, color = Color(0xFFC0B1BE), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Filled.PlayArrow, contentDescription = "تشغيل", tint = Color.White)
    }
}


private fun shareTrack(context: android.content.Context, track: LocalTrack) {
    val uri = android.net.Uri.parse(track.audioUri)
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = context.contentResolver.getType(uri) ?: "audio/*"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, track.title)
        putExtra(Intent.EXTRA_TEXT, "${track.title} — ${track.artist}")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(shareIntent, "مشاركة الأغنية"))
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
