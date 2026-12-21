package com.shuting.music.ui

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shuting.music.data.LibraryStore
import com.shuting.music.data.Metadata
import com.shuting.music.lyrics.LrcParser
import com.shuting.music.model.Song
import com.shuting.music.playback.PlayerController
import com.shuting.music.update.UpdateInfo
import com.shuting.music.update.Updater
import com.shuting.music.ui.glass.GlassBackground
import com.shuting.music.ui.glass.GlassCard
import com.shuting.music.ui.glass.MusicTheme
import com.shuting.music.ui.glass.MusicThemes
import com.shuting.music.ui.glass.textPrimary
import com.shuting.music.ui.glass.textSecondary
import com.shuting.music.ui.player.PlayerScreen
import com.shuting.music.ui.player.formatTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Tab(val label: String, val icon: ImageVector) {
    HOME("首页", Icons.Rounded.Home),
    DISCOVER("发现", Icons.Rounded.Search),
    LIBRARY("音乐库", Icons.Rounded.LibraryMusic),
    MINE("我的", Icons.Rounded.Person),
}

@Composable
fun ShutingMusicApp() {
    val context = LocalContext.current
    val store = remember { LibraryStore(context) }
    val player = remember { PlayerController(context) }
    val scope = rememberCoroutineScope()

    var themeIndex by remember { mutableIntStateOf(store.themeIndex.coerceIn(0, MusicThemes.lastIndex)) }
    val theme = MusicThemes[themeIndex]

    val songs = remember { mutableStateListOf<Song>().apply { addAll(store.loadSongs()) } }
    var favorites by remember { mutableStateOf(store.loadFavorites()) }
    var history by remember { mutableStateOf(store.loadHistory()) }
    val covers = remember { mutableStateMapOf<String, Bitmap>() }
    var tab by remember { mutableStateOf(Tab.HOME) }
    var showPlayer by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var sleepMinutes by remember { mutableIntStateOf(0) }
    var playlists by remember { mutableStateOf(store.loadPlaylists()) }
    var playCounts by remember { mutableStateOf(store.loadPlayCounts()) }
    var listenSeconds by remember { mutableStateOf(store.listenSeconds) }
    var searchHistory by remember { mutableStateOf(store.loadSearchHistory()) }
    var reduceMotion by remember { mutableStateOf(store.reduceMotion) }
    var dynamicBg by remember { mutableStateOf(store.dynamicBackground) }
    var eqPreset by remember { mutableIntStateOf(store.eqPreset) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateProgress by remember { mutableStateOf<Float?>(null) }
    var updateMessage by remember { mutableStateOf("") }
    val currentVersionCode = remember {
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionCode
        }.getOrDefault(0)
    }
    fun checkUpdate(manual: Boolean) {
        scope.launch {
            val info = Updater.check(currentVersionCode)
            if (info != null) {
                updateInfo = info
            } else if (manual) {
                updateMessage = "已是最新版本"
            }
        }
    }
    LaunchedEffect(Unit) { checkUpdate(manual = false) }

    fun recordHistory(index: Int) {
        val song = songs.getOrNull(index) ?: return
        history = (listOf(song.uri) + history.filter { it != song.uri }).take(50)
        store.saveHistory(history)
        store.lastUri = song.uri
        playCounts = playCounts + (song.uri to ((playCounts[song.uri] ?: 0) + 1))
        store.savePlayCounts(playCounts)
    }

    // 连接播放服务并恢复队列（断点续播，不自动播放）
    LaunchedEffect(Unit) {
        player.onTrackChanged = { recordHistory(it) }
        player.connect {
            val start = songs.indexOfFirst { it.uri == store.lastUri }.coerceAtLeast(0)
            if (songs.isNotEmpty()) {
                player.restoreQueue(songs.toList(), start, store.lastPositionMs)
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            store.lastPositionMs = player.positionMs
            player.release()
        }
    }

    // 进度轮询 + 封面懒加载
    LaunchedEffect(Unit) {
        var tick = 0
        while (true) {
            player.refreshProgress()
            if (player.isPlaying && ++tick % 2 == 0) {
                listenSeconds += 1
                if (listenSeconds % 10L == 0L) store.listenSeconds = listenSeconds
            }
            delay(500)
        }
    }
    val currentSong = songs.getOrNull(player.currentIndex)
    LaunchedEffect(currentSong?.uri) {
        val uri = currentSong?.uri ?: return@LaunchedEffect
        if (!covers.containsKey(uri)) {
            withContext(Dispatchers.IO) {
                Metadata.readCover(context, Uri.parse(uri))
            }?.let { covers[uri] = it }
        }
    }

    fun importSongs(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            val added = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    runCatching {
                        context.contentResolver.takePersistableUriPermission(
                            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    }
                    val song = Metadata.readSong(context, uri)
                    if (songs.none { it.uri == song.uri }) song else null
                }
            }
            if (added.isNotEmpty()) {
                val wasEmpty = songs.isEmpty()
                songs.addAll(added)
                store.saveSongs(songs.toList())
                if (wasEmpty) {
                    player.playQueue(songs.toList(), 0)
                } else {
                    added.forEach { player.appendToQueue(it) }
                }
            }
        }
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> importSongs(uris) }

    val lyricsPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val song = currentSong ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)
                        ?.bufferedReader()?.readText()
                }.getOrNull()
            }
            if (!text.isNullOrBlank()) store.saveLyrics(song.uri, text)
        }
    }

    fun playSong(song: Song) {
        val index = songs.indexOfFirst { it.uri == song.uri }
        if (index >= 0) player.playQueue(songs.toList(), index)
    }

    fun deleteSong(song: Song) {
        val index = songs.indexOfFirst { it.uri == song.uri }
        if (index < 0) return
        songs.removeAt(index)
        store.saveSongs(songs.toList())
        player.removeFromQueue(index)
        favorites = favorites - song.uri
        store.saveFavorites(favorites)
    }

    MaterialTheme(
        colorScheme = if (theme.light) lightColorScheme(primary = theme.accent)
        else darkColorScheme(primary = theme.accent)
    ) {
        Box(Modifier.fillMaxSize()) {
            val coverAccent = remember(covers[currentSong?.uri], themeIndex) {
                val bmp = covers[currentSong?.uri]
                if (bmp != null && themeIndex == MusicThemes.lastIndex) {
                    runCatching {
                        val small = Bitmap.createScaledBitmap(bmp, 8, 8, true)
                        var r = 0L; var g = 0L; var b = 0L
                        for (x in 0 until 8) for (y in 0 until 8) {
                            val px = small.getPixel(x, y)
                            r += android.graphics.Color.red(px)
                            g += android.graphics.Color.green(px)
                            b += android.graphics.Color.blue(px)
                        }
                        Color((r / 64).toInt(), (g / 64).toInt(), (b / 64).toInt())
                    }.getOrNull()
                } else null
            }
            GlassBackground(
                theme, Modifier.fillMaxSize(),
                dynamic = dynamicBg && !reduceMotion, coverAccent = coverAccent,
            )
            // 氛围光晕
            Box(
                Modifier.fillMaxSize().background(
                    Brush.radialGradient(
                        listOf(theme.accent.copy(alpha = 0.20f), Color.Transparent),
                    )
                )
            )

            if (showPlayer && currentSong != null) {
                val lyricsText = remember(currentSong.uri, showPlayer) {
                    store.loadLyrics(currentSong.uri)
                }
                PlayerScreen(
                    theme = theme,
                    song = currentSong,
                    cover = covers[currentSong.uri],
                    isPlaying = player.isPlaying,
                    positionMs = player.positionMs,
                    durationMs = if (player.durationMs > 0) player.durationMs
                    else currentSong.durationMs,
                    isFavorite = currentSong.uri in favorites,
                    repeatMode = player.repeatMode,
                    shuffle = player.shuffle,
                    speed = player.speed,
                    queue = songs.toList(),
                    currentIndex = player.currentIndex,
                    lyrics = remember(lyricsText) {
                        lyricsText?.let { LrcParser.parse(it) } ?: emptyList()
                    },
                    sleepMinutes = sleepMinutes,
                    onClose = { showPlayer = false },
                    onTogglePlay = { player.togglePlay() },
                    onNext = { player.next() },
                    onPrevious = { player.previous() },
                    onSeek = { player.seekTo(it) },
                    onToggleFavorite = {
                        favorites = if (currentSong.uri in favorites)
                            favorites - currentSong.uri else favorites + currentSong.uri
                        store.saveFavorites(favorites)
                    },
                    onCycleRepeat = { player.cycleRepeatMode() },
                    onToggleShuffle = { player.toggleShuffle() },
                    onCycleSpeed = { player.cycleSpeed() },
                    onSelectQueue = { player.seekToIndex(it) },
                    onImportLyrics = {
                        lyricsPicker.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
                    },
                    pitchSemitones = player.pitchSemitones,
                    onCyclePitch = { player.cyclePitch() },
                    onSleepTimer = { minutes ->
                        sleepMinutes = minutes
                        if (minutes > 0) {
                            scope.launch {
                                delay(minutes * 60_000L)
                                if (sleepMinutes == minutes) {
                                    player.pause()
                                    sleepMinutes = 0
                                }
                            }
                        }
                    },
                )
            } else {
                Column(Modifier.fillMaxSize().systemBarsPadding()) {
                    Box(Modifier.weight(1f)) {
                        when (tab) {
                            Tab.HOME -> HomePage(
                                theme = theme, songs = songs.toList(),
                                favorites = favorites, history = history,
                                currentUri = currentSong?.uri,
                                onImport = { picker.launch(arrayOf("audio/*")) },
                                onPlay = { playSong(it) },
                                onSearch = { tab = Tab.DISCOVER },
                                onOpenLibrary = { tab = Tab.LIBRARY },
                                playCounts = playCounts,
                            )
                            Tab.DISCOVER -> SearchPage(
                                searchHistory = searchHistory,
                                onSaveSearch = { q ->
                                    if (q.isNotBlank()) {
                                        searchHistory = (listOf(q) +
                                            searchHistory.filter { it != q }).take(10)
                                        store.saveSearchHistory(searchHistory)
                                    }
                                },
                                onClearHistory = {
                                    searchHistory = emptyList()
                                    store.saveSearchHistory(emptyList())
                                },
                                theme = theme, query = query,
                                onQueryChange = { query = it },
                                songs = songs.filter {
                                    query.isBlank() ||
                                        it.title.contains(query, true) ||
                                        it.artist.contains(query, true) ||
                                        it.album.contains(query, true)
                                },
                                currentUri = currentSong?.uri,
                                onPlay = { playSong(it) },
                                onImport = { picker.launch(arrayOf("audio/*")) },
                            )
                            Tab.LIBRARY -> LibraryPage(
                                playlists = playlists,
                                onCreatePlaylist = { name ->
                                    playlists = playlists + LibraryStore.Playlist(
                                        id = System.currentTimeMillis().toString(),
                                        name = name, songUris = emptyList(),
                                    )
                                    store.savePlaylists(playlists)
                                },
                                onDeletePlaylist = { pl ->
                                    playlists = playlists.filter { it.id != pl.id }
                                    store.savePlaylists(playlists)
                                },
                                onAddToPlaylist = { pl, song ->
                                    playlists = playlists.map {
                                        if (it.id == pl.id && song.uri !in it.songUris)
                                            it.copy(songUris = it.songUris + song.uri)
                                        else it
                                    }
                                    store.savePlaylists(playlists)
                                },
                                theme = theme, songs = songs.toList(),
                                favorites = favorites, currentUri = currentSong?.uri,
                                onImport = { picker.launch(arrayOf("audio/*")) },
                                onPlay = { playSong(it) },
                                onDelete = { deleteSong(it) },
                            )
                            Tab.MINE -> MinePage(
                                theme = theme, themeIndex = themeIndex,
                                songCount = songs.size, favoriteCount = favorites.size,
                                historyCount = history.size,
                                onThemeChange = {
                                    themeIndex = it
                                    store.themeIndex = it
                                },
                                onCheckUpdate = { checkUpdate(manual = true) },
                                updateMessage = updateMessage,
                                listenSeconds = listenSeconds,
                                totalPlays = playCounts.values.sum(),
                                eqPreset = eqPreset,
                                onEqChange = {
                                    eqPreset = it; store.eqPreset = it
                                    player.sendEqPreset(it)
                                },
                                reduceMotion = reduceMotion,
                                onReduceMotion = {
                                    reduceMotion = it; store.reduceMotion = it
                                },
                                dynamicBg = dynamicBg,
                                onDynamicBg = {
                                    dynamicBg = it; store.dynamicBackground = it
                                },
                            )
                        }
                    }

                    if (player.errorMessage.isNotEmpty()) {
                        Text(
                            player.errorMessage, color = Color(0xFFFFABAB),
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                        )
                    }

                    if (currentSong != null) {
                        MiniPlayer(
                            theme = theme, song = currentSong,
                            cover = covers[currentSong.uri],
                            isPlaying = player.isPlaying,
                            onToggle = { player.togglePlay() },
                            onNext = { player.next() },
                            onOpen = { showPlayer = true },
                        )
                    }
                    BottomNav(theme, tab) { tab = it }
                }
            }

            updateInfo?.let { info ->
                AlertDialog(
                    onDismissRequest = { if (updateProgress == null) updateInfo = null },
                    title = { Text("发现新版本 ${info.versionName}") },
                    text = {
                        Column {
                            if (info.changelog.isNotBlank()) {
                                Text(info.changelog)
                                Spacer(Modifier.height(12.dp))
                            }
                            val progress = updateProgress
                            if (progress != null) {
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    if (progress >= 1f) "下载完成，正在打开安装…"
                                    else "正在下载 ${(progress * 100).toInt()}%",
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            enabled = updateProgress == null,
                            onClick = {
                                updateProgress = 0f
                                scope.launch {
                                    val apk = Updater.download(context, info) {
                                        updateProgress = it
                                    }
                                    if (apk != null) {
                                        Updater.install(context, apk)
                                    } else {
                                        updateMessage = "下载失败，请检查网络后重试"
                                    }
                                    updateProgress = null
                                    updateInfo = null
                                }
                            },
                        ) { Text("立即更新") }
                    },
                    dismissButton = {
                        TextButton(
                            enabled = updateProgress == null,
                            onClick = { updateInfo = null },
                        ) { Text("稍后再说") }
                    },
                )
            }
        }
    }
}

@Composable
private fun BottomNav(theme: MusicTheme, current: Tab, onSelect: (Tab) -> Unit) {
    GlassCard(
        theme,
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
        corner = 36.dp,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Tab.entries.forEach { t ->
                val selected = t == current
                Column(
                    Modifier.clip(RoundedCornerShape(24.dp))
                        .background(
                            if (selected) theme.accent.copy(alpha = 0.25f)
                            else Color.Transparent
                        )
                        .clickable { onSelect(t) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        t.icon, t.label,
                        tint = if (selected) theme.accent else theme.textSecondary(),
                    )
                    Text(
                        t.label, fontSize = 12.sp,
                        color = if (selected) theme.textPrimary() else theme.textSecondary(),
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniPlayer(
    theme: MusicTheme, song: Song, cover: Bitmap?, isPlaying: Boolean,
    onToggle: () -> Unit, onNext: () -> Unit, onOpen: () -> Unit,
) {
    GlassCard(
        theme,
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
        corner = 28.dp, onClick = onOpen,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(theme.accent, theme.bgTop))),
                contentAlignment = Alignment.Center,
            ) {
                if (cover != null) {
                    Image(
                        cover.asImageBitmap(), null,
                        Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                    )
                } else {
                    Icon(Icons.Rounded.MusicNote, null, tint = Color.White)
                }
            }
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    song.title, color = theme.textPrimary(), fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    song.artist, color = theme.textSecondary(), fontSize = 12.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onToggle) {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    "播放或暂停", tint = theme.accent, modifier = Modifier.size(32.dp),
                )
            }
            IconButton(onClick = onNext) {
                Icon(Icons.Rounded.SkipNext, "下一首", tint = theme.textPrimary())
            }
        }
    }
}

@Composable
private fun SongRow(
    theme: MusicTheme, song: Song, isCurrent: Boolean, isFavorite: Boolean,
    onPlay: () -> Unit, onDelete: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(
                if (isCurrent) theme.accent.copy(alpha = 0.14f) else Color.Transparent
            )
            .clickable { onPlay() }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Rounded.MusicNote, null,
            tint = if (isCurrent) theme.accent else theme.textSecondary(),
        )
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.title,
                color = if (isCurrent) theme.accent else theme.textPrimary(),
                fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                song.artist, color = theme.textSecondary(), fontSize = 12.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (isFavorite) {
            Icon(
                Icons.Rounded.Favorite, "已收藏",
                tint = Color(0xFFFF6B9D), modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.size(8.dp))
        }
        Text(formatTime(song.durationMs), color = theme.textSecondary(), fontSize = 12.sp)
        if (onDelete != null) {
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, "从音乐库移除", tint = theme.textSecondary())
            }
        }
    }
}

@Composable
private fun EmptyState(theme: MusicTheme, text: String, actionLabel: String, onAction: () -> Unit) {
    GlassCard(theme, Modifier.fillMaxWidth(), corner = 28.dp) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Album, null, tint = theme.accent, modifier = Modifier.size(54.dp))
            Spacer(Modifier.height(12.dp))
            Text(text, color = theme.textSecondary(), fontSize = 15.sp)
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onAction) { Text(actionLabel, color = theme.accent, fontSize = 16.sp) }
        }
    }
}

@Composable
private fun HomePage(
    theme: MusicTheme, songs: List<Song>, favorites: Set<String>, history: List<String>,
    currentUri: String?, onImport: () -> Unit, onPlay: (Song) -> Unit,
    onSearch: () -> Unit, onOpenLibrary: () -> Unit,
    playCounts: Map<String, Int> = emptyMap(),
) {
    val recent = history.mapNotNull { uri -> songs.firstOrNull { it.uri == uri } }
    val liked = songs.filter { it.uri in favorites }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Spacer(Modifier.height(14.dp))
            Text("淑婷播放器", color = theme.textPrimary(), fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("SHUTING MUSIC", color = theme.accent, fontSize = 11.sp, letterSpacing = 3.sp)
        }
        item {
            GlassCard(theme, Modifier.fillMaxWidth(), corner = 24.dp, onClick = onSearch) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Search, null, tint = theme.textSecondary())
                    Spacer(Modifier.size(10.dp))
                    Text("搜索本地歌曲、歌手、专辑", color = theme.textSecondary(), fontSize = 15.sp)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassCard(theme, Modifier.weight(1f), corner = 24.dp, onClick = onImport) {
                    Icon(Icons.Rounded.Add, null, tint = theme.accent)
                    Spacer(Modifier.height(8.dp))
                    Text("导入本地音乐", color = theme.textPrimary(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("共 ${songs.size} 首", color = theme.textSecondary(), fontSize = 12.sp)
                }
                GlassCard(theme, Modifier.weight(1f), corner = 24.dp, onClick = onOpenLibrary) {
                    Icon(Icons.Rounded.Favorite, null, tint = Color(0xFFFF6B9D))
                    Spacer(Modifier.height(8.dp))
                    Text("我喜欢的音乐", color = theme.textPrimary(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("已收藏 ${liked.size} 首", color = theme.textSecondary(), fontSize = 12.sp)
                }
            }
        }
        if (songs.isEmpty()) {
            item {
                EmptyState(theme, "音乐库还是空的，导入你手机里的歌开始听", "导入本地音乐", onImport)
            }
        }
        if (songs.isNotEmpty()) {
            item {
                val daySeed = java.time.LocalDate.now().toEpochDay()
                val daily = songs.shuffled(kotlin.random.Random(daySeed)).take(5)
                Column {
                    Text("本地每日推荐", color = theme.textPrimary(), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    daily.forEach { song ->
                        SongRow(theme, song, song.uri == currentUri, song.uri in favorites, { onPlay(song) })
                    }
                    TextButton(onClick = { onPlay(songs.random()) }) {
                        Text("随机漫游一首", color = theme.accent, fontSize = 15.sp)
                    }
                }
            }
        }
        val frequent = songs.filter { (playCounts[it.uri] ?: 0) > 0 }
            .sortedByDescending { playCounts[it.uri] ?: 0 }.take(5)
        if (frequent.isNotEmpty()) {
            item {
                Text("常听歌曲", color = theme.textPrimary(), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            items(frequent) { song ->
                SongRow(theme, song, song.uri == currentUri, song.uri in favorites, { onPlay(song) })
            }
        }
        if (recent.isNotEmpty()) {
            item {
                Text("最近播放", color = theme.textPrimary(), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            items(recent.take(10)) { song ->
                SongRow(theme, song, song.uri == currentUri, song.uri in favorites, { onPlay(song) })
            }
        }
        if (liked.isNotEmpty()) {
            item {
                Text("我喜欢的音乐", color = theme.textPrimary(), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            items(liked.take(10)) { song ->
                SongRow(theme, song, song.uri == currentUri, true, { onPlay(song) })
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun SearchPage(
    searchHistory: List<String> = emptyList(),
    onSaveSearch: (String) -> Unit = {},
    onClearHistory: () -> Unit = {},
    theme: MusicTheme, query: String, onQueryChange: (String) -> Unit,
    songs: List<Song>, currentUri: String?, onPlay: (Song) -> Unit, onImport: () -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(14.dp))
        Text("发现", color = theme.textPrimary(), fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "本地搜索可用。在线音源（网易云/QQ/酷狗/酷我/汽水/B站/WebDAV）尚未配置，不会伪造搜索结果。",
            color = theme.textSecondary(), fontSize = 13.sp,
        )
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = query, onValueChange = onQueryChange,
            placeholder = { Text("歌曲 / 歌手 / 专辑") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = theme.textPrimary(),
                unfocusedTextColor = theme.textPrimary(),
                focusedBorderColor = theme.accent,
                unfocusedBorderColor = theme.textSecondary().copy(alpha = 0.4f),
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        if (searchHistory.isNotEmpty() && query.isBlank()) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("搜索历史", color = theme.textSecondary(), fontSize = 13.sp,
                    modifier = Modifier.weight(1f))
                TextButton(onClick = onClearHistory) { Text("清空", fontSize = 13.sp) }
            }
            searchHistory.forEach { h ->
                Text(
                    h, color = theme.textPrimary(), fontSize = 15.sp,
                    modifier = Modifier.fillMaxWidth()
                        .clickable { onQueryChange(h) }
                        .padding(vertical = 8.dp),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        if (songs.isEmpty()) {
            EmptyState(
                theme,
                if (query.isBlank()) "音乐库还没有歌曲" else "没有找到「$query」",
                "导入本地音乐", onImport,
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(songs) { song ->
                    SongRow(theme, song, song.uri == currentUri, false, {
                        onSaveSearch(query); onPlay(song)
                    })
                }
            }
        }
    }
}

@Composable
private fun LibraryPage(
    playlists: List<LibraryStore.Playlist> = emptyList(),
    onCreatePlaylist: (String) -> Unit = {},
    onDeletePlaylist: (LibraryStore.Playlist) -> Unit = {},
    onAddToPlaylist: (LibraryStore.Playlist, Song) -> Unit = { _, _ -> },
    theme: MusicTheme, songs: List<Song>, favorites: Set<String>, currentUri: String?,
    onImport: () -> Unit, onPlay: (Song) -> Unit, onDelete: (Song) -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("音乐库", color = theme.textPrimary(), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text("本地歌曲 ${songs.size} 首", color = theme.textSecondary(), fontSize = 13.sp)
            }
            IconButton(onClick = onImport) {
                Icon(Icons.Rounded.Add, "导入本地音乐", tint = theme.accent, modifier = Modifier.size(30.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        var showCreate by remember { mutableStateOf(false) }
        var newName by remember { mutableStateOf("") }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("自建歌单", color = theme.textPrimary(), fontSize = 17.sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { showCreate = true }) {
                Text("新建歌单", color = theme.accent)
            }
        }
        if (playlists.isEmpty()) {
            Text("还没有歌单，点「新建歌单」创建", color = theme.textSecondary(), fontSize = 13.sp)
        }
        playlists.forEach { pl ->
            val plSongs = pl.songUris.mapNotNull { uri -> songs.firstOrNull { it.uri == uri } }
            GlassCard(theme, Modifier.fillMaxWidth().padding(vertical = 4.dp), corner = 22.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(pl.name, color = theme.textPrimary(), fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold)
                        Text("${plSongs.size} 首", color = theme.textSecondary(), fontSize = 12.sp)
                    }
                    if (plSongs.isNotEmpty()) {
                        TextButton(onClick = { onPlay(plSongs.first()) }) {
                            Text("播放全部", color = theme.accent)
                        }
                    }
                    TextButton(onClick = { onDeletePlaylist(pl) }) {
                        Text("删除", color = theme.textSecondary())
                    }
                }
                plSongs.take(5).forEach { song ->
                    SongRow(theme, song, song.uri == currentUri, song.uri in favorites,
                        { onPlay(song) })
                }
            }
        }
        if (showCreate) {
            AlertDialog(
                onDismissRequest = { showCreate = false },
                title = { Text("新建歌单") },
                text = {
                    OutlinedTextField(
                        value = newName, onValueChange = { newName = it },
                        placeholder = { Text("歌单名称") }, singleLine = true,
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (newName.isNotBlank()) onCreatePlaylist(newName.trim())
                        newName = ""; showCreate = false
                    }) { Text("创建") }
                },
                dismissButton = {
                    TextButton(onClick = { showCreate = false }) { Text("取消") }
                },
            )
        }
        Spacer(Modifier.height(12.dp))
        Text("全部歌曲", color = theme.textPrimary(), fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        if (songs.isEmpty()) {
            EmptyState(theme, "还没有本地歌曲，点右上角 + 批量导入", "导入本地音乐", onImport)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(songs) { song ->
                    SongRow(
                        theme, song, song.uri == currentUri, song.uri in favorites,
                        { onPlay(song) }, { onDelete(song) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MinePage(
    theme: MusicTheme, themeIndex: Int, songCount: Int, favoriteCount: Int,
    historyCount: Int, onThemeChange: (Int) -> Unit,
    onCheckUpdate: () -> Unit = {}, updateMessage: String = "",
    listenSeconds: Long = 0, totalPlays: Int = 0,
    eqPreset: Int = 0, onEqChange: (Int) -> Unit = {},
    reduceMotion: Boolean = false, onReduceMotion: (Boolean) -> Unit = {},
    dynamicBg: Boolean = true, onDynamicBg: (Boolean) -> Unit = {},
) {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Spacer(Modifier.height(14.dp))
            Text("我的", color = theme.textPrimary(), fontSize = 26.sp, fontWeight = FontWeight.Bold)
        }
        item {
            GlassCard(theme, Modifier.fillMaxWidth(), corner = 28.dp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Stat(theme, "$songCount", "本地歌曲")
                    Stat(theme, "$favoriteCount", "收藏")
                    Stat(theme, "$historyCount", "最近播放")
                }
            }
        }
        item {
            GlassCard(theme, Modifier.fillMaxWidth(), corner = 28.dp) {
                Text("听歌统计", color = theme.textPrimary(), fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "累计播放 $totalPlays 次 · 累计听歌 ${listenSeconds / 3600} 小时 " +
                        "${(listenSeconds % 3600) / 60} 分钟",
                    color = theme.textSecondary(), fontSize = 14.sp,
                )
            }
        }
        item {
            GlassCard(theme, Modifier.fillMaxWidth(), corner = 28.dp) {
                Text("均衡器", color = theme.textPrimary(), fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                val presets = listOf("标准", "流行", "摇滚", "古典", "爵士", "电子", "人声", "重低音")
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.chunked(4).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { name ->
                                val idx = presets.indexOf(name)
                                Box(
                                    Modifier.clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (idx == eqPreset) theme.accent.copy(alpha = 0.30f)
                                            else Color.White.copy(alpha = 0.08f)
                                        )
                                        .clickable { onEqChange(idx) }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                ) {
                                    Text(name, color = theme.textPrimary(), fontSize = 14.sp)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("真实作用于播放器音频会话，设备不支持时自动降级。",
                    color = theme.textSecondary(), fontSize = 12.sp)
            }
        }
        item {
            GlassCard(theme, Modifier.fillMaxWidth(), corner = 28.dp) {
                Text("显示与动画", color = theme.textPrimary(), fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("动态流光背景", color = theme.textPrimary(),
                        modifier = Modifier.weight(1f))
                    androidx.compose.material3.Switch(
                        checked = dynamicBg, onCheckedChange = onDynamicBg,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("减少动态效果", color = theme.textPrimary(),
                        modifier = Modifier.weight(1f))
                    androidx.compose.material3.Switch(
                        checked = reduceMotion, onCheckedChange = onReduceMotion,
                    )
                }
            }
        }
        item {
            Text("主题", color = theme.textPrimary(), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MusicThemes.chunked(2).forEach { rowThemes ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        rowThemes.forEach { t ->
                            val index = MusicThemes.indexOf(t)
                            GlassCard(
                                theme, Modifier.weight(1f), corner = 24.dp,
                                onClick = { onThemeChange(index) },
                            ) {
                                Box(
                                    Modifier.size(34.dp).clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(listOf(t.accent, t.bgTop))
                                        )
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    t.name + if (index == themeIndex) "（使用中）" else "",
                                    color = theme.textPrimary(), fontSize = 15.sp,
                                )
                            }
                        }
                        if (rowThemes.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            GlassCard(theme, Modifier.fillMaxWidth(), corner = 28.dp) {
                Text("关于淑婷播放器", color = theme.textPrimary(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "版本 1.1.0\n无广告 · 不强制登录 · 无行为追踪\n" +
                        "歌曲、收藏、历史与歌词只保存在本机。\n" +
                        "在线音源、AI 识曲、均衡器等功能在后续阶段接入，未配置时不会伪造效果。",
                    color = theme.textSecondary(), fontSize = 14.sp, lineHeight = 21.sp,
                )
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = onCheckUpdate) {
                    Text("检查更新", color = theme.accent, fontSize = 16.sp)
                }
                if (updateMessage.isNotEmpty()) {
                    Text(updateMessage, color = theme.textSecondary(), fontSize = 13.sp)
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun Stat(theme: MusicTheme, value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = theme.accent, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(label, color = theme.textSecondary(), fontSize = 12.sp)
    }
}
