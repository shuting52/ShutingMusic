package com.shuting.music.ui.player

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.shuting.music.lyrics.LrcParser
import com.shuting.music.model.LyricLine
import com.shuting.music.model.Song
import com.shuting.music.ui.glass.GlassCard
import com.shuting.music.ui.glass.MusicTheme
import com.shuting.music.ui.glass.textPrimary
import com.shuting.music.ui.glass.textSecondary

fun formatTime(ms: Long): String {
    val s = ms.coerceAtLeast(0L) / 1000L
    return "%02d:%02d".format(s / 60, s % 60)
}

enum class PlayerMode { VINYL, COVER, LYRICS }

@Composable
fun VinylDisc(theme: MusicTheme, cover: Bitmap?, playing: Boolean, modifier: Modifier = Modifier) {
    var angle by remember { mutableFloatStateOf(0f) }
    var speed by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) {
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = (now - last) / 1_000_000_000f
            last = now
            // 平滑启动 / 渐停：转速向目标值趋近
            val target = if (playing) 36f else 0f // 度/秒
            speed += (target - speed) * (dt * 1.6f).coerceIn(0f, 1f)
            if (speed > 0.01f) angle = (angle + speed * dt) % 360f
            if (!playing && speed <= 0.01f) break
        }
    }
    val tonearm by animateFloatAsState(
        targetValue = if (playing) 24f else 0f,
        animationSpec = tween(700, easing = LinearEasing),
        label = "tonearm",
    )
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(272.dp).rotate(angle)) {
            val r = size.minDimension / 2f
            drawCircle(
                brush = Brush.sweepGradient(
                    listOf(
                        Color(0xFF101524), Color(0xFF303D52), Color(0xFF080F1A),
                        Color(0xFF263349), Color(0xFF101524),
                    )
                ),
                radius = r,
            )
            for (i in 1..34) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.07f),
                    radius = r * (0.40f + i * 0.016f),
                    style = Stroke(1.1f),
                )
            }
            drawCircle(color = theme.accent.copy(alpha = 0.5f), radius = r - 1f, style = Stroke(2f))
        }
        // 中心封面 / 标签
        Box(
            Modifier.size(112.dp).rotate(angle).clip(CircleShape)
                .background(Brush.linearGradient(listOf(theme.accent, theme.accent.copy(alpha = 0.45f)))),
            contentAlignment = Alignment.Center,
        ) {
            if (cover != null) {
                Image(
                    bitmap = cover.asImageBitmap(), contentDescription = "专辑封面",
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                )
            }
            Box(Modifier.size(14.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.92f)))
        }
        // 唱针
        Canvas(
            Modifier.size(272.dp).graphicsLayer { rotationZ = tonearm; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.88f, 0.08f) }
        ) {
            val pivot = Offset(size.width * 0.88f, size.height * 0.08f)
            val tip = Offset(size.width * 0.66f, size.height * 0.30f)
            drawLine(Color(0xFFC9D4E6), pivot, tip, strokeWidth = 7f)
            drawCircle(Color(0xFFE8F4FF), radius = 15f, center = pivot)
            drawCircle(theme.accent, radius = 8f, center = tip)
        }
    }
}

@Composable
fun PlayerScreen(
    theme: MusicTheme,
    song: Song,
    cover: Bitmap?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    isFavorite: Boolean,
    repeatMode: Int,
    shuffle: Boolean,
    speed: Float,
    queue: List<Song>,
    currentIndex: Int,
    lyrics: List<LyricLine>,
    sleepMinutes: Int,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleFavorite: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleSpeed: () -> Unit,
    onSelectQueue: (Int) -> Unit,
    onImportLyrics: () -> Unit,
    onSleepTimer: (Int) -> Unit,
    pitchSemitones: Int = 0,
    onCyclePitch: () -> Unit = {},
) {
    var mode by remember { mutableStateOf(PlayerMode.VINYL) }
    var showQueue by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf<Float?>(null) }
    val primary = theme.textPrimary()
    val secondary = theme.textSecondary()

    Column(
        Modifier.fillMaxSize().systemBarsPadding()
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragEnd = { if (total > 140f) onClose(); total = 0f },
                ) { _, dy -> total += dy }
            }
            .padding(horizontal = 22.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.KeyboardArrowDown, "收起播放器", tint = primary)
            }
            Text(
                "正在播放", color = secondary, fontSize = 13.sp,
                modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
            )
            IconButton(onClick = { showQueue = true }) {
                Icon(Icons.Rounded.QueueMusic, "播放队列", tint = primary)
            }
        }

        Spacer(Modifier.height(10.dp))

        when (mode) {
            PlayerMode.VINYL -> VinylDisc(theme, cover, isPlaying, Modifier.height(300.dp))
            PlayerMode.COVER -> Box(
                Modifier.size(280.dp).clip(RoundedCornerShape(32.dp))
                    .background(Brush.linearGradient(listOf(theme.accent.copy(alpha = 0.85f), theme.bgTop))),
                contentAlignment = Alignment.Center,
            ) {
                if (cover != null) {
                    Image(
                        bitmap = cover.asImageBitmap(), contentDescription = "专辑封面",
                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                    )
                } else {
                    Icon(Icons.Rounded.Album, null, tint = Color.White, modifier = Modifier.size(96.dp))
                }
            }
            PlayerMode.LYRICS -> LyricsView(
                theme = theme, lyrics = lyrics, positionMs = positionMs,
                onSeek = onSeek, onImportLyrics = onImportLyrics,
                modifier = Modifier.height(300.dp).fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(16.dp))
        Text(
            song.title, color = primary, fontSize = 23.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
        Text(
            listOf(song.artist, song.album).filter { it.isNotBlank() }.joinToString(" · "),
            color = secondary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(14.dp))

        GlassCard(theme, Modifier.fillMaxWidth(), corner = 30.dp) {
            Slider(
                value = dragging ?: if (durationMs > 0)
                    (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f,
                onValueChange = { dragging = it },
                onValueChangeFinished = {
                    dragging?.let { onSeek((durationMs * it).toLong()) }
                    dragging = null
                },
                enabled = durationMs > 0,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = theme.accent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.18f),
                ),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTime(positionMs), color = secondary, fontSize = 12.sp)
                Text(formatTime(durationMs), color = secondary, fontSize = 12.sp)
            }
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onPrevious) {
                    Icon(Icons.Rounded.SkipPrevious, "上一首", Modifier.size(36.dp), tint = primary)
                }
                FilledIconButton(
                    onClick = onTogglePlay, modifier = Modifier.size(68.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = theme.accent, contentColor = Color(0xFF10243B),
                    ),
                ) {
                    Icon(
                        if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        "播放或暂停", Modifier.size(40.dp),
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(Icons.Rounded.SkipNext, "下一首", Modifier.size(36.dp), tint = primary)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onCycleRepeat) {
                Icon(
                    if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne
                    else Icons.Rounded.Repeat,
                    "循环模式",
                    tint = if (repeatMode == Player.REPEAT_MODE_OFF) secondary else theme.accent,
                )
            }
            IconButton(onClick = onToggleShuffle) {
                Icon(Icons.Rounded.Shuffle, "随机播放", tint = if (shuffle) theme.accent else secondary)
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    "收藏", tint = if (isFavorite) Color(0xFFFF6B9D) else secondary,
                )
            }
            TextButton(onClick = onCycleSpeed) {
                Text("${speed}x", color = secondary, fontSize = 14.sp)
            }
            TextButton(onClick = onCyclePitch) {
                Text(
                    if (pitchSemitones == 0) "音调" else "音调${if (pitchSemitones > 0) "+" else ""}$pitchSemitones",
                    color = secondary, fontSize = 14.sp,
                )
            }
            IconButton(onClick = { showSleep = true }) {
                Icon(
                    Icons.Rounded.Timer, "定时关闭",
                    tint = if (sleepMinutes > 0) theme.accent else secondary,
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                PlayerMode.VINYL to "黑胶", PlayerMode.COVER to "封面", PlayerMode.LYRICS to "歌词",
            ).forEach { (m, label) ->
                Box(
                    Modifier.clip(RoundedCornerShape(18.dp))
                        .background(
                            if (mode == m) theme.accent.copy(alpha = 0.28f)
                            else Color.White.copy(alpha = 0.08f)
                        )
                        .clickable { mode = m }
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                ) {
                    Text(label, color = if (mode == m) primary else secondary, fontSize = 14.sp)
                }
            }
        }
    }

    if (showQueue) {
        AlertDialog(
            onDismissRequest = { showQueue = false },
            title = { Text("播放队列（${queue.size} 首）") },
            text = {
                LazyColumn(Modifier.height(360.dp)) {
                    itemsIndexed(queue) { index, s ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { onSelectQueue(index); showQueue = false }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                s.title,
                                color = if (index == currentIndex) theme.accent else primary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(formatTime(s.durationMs), color = secondary, fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQueue = false }) { Text("关闭") }
            },
        )
    }

    if (showSleep) {
        AlertDialog(
            onDismissRequest = { showSleep = false },
            title = { Text("定时关闭") },
            text = {
                Column {
                    listOf(0 to "关闭定时", 15 to "15 分钟后", 30 to "30 分钟后", 60 to "60 分钟后")
                        .forEach { (min, label) ->
                            TextButton(onClick = { onSleepTimer(min); showSleep = false }) {
                                Text(
                                    if (sleepMinutes == min && min > 0) "$label（已设定）" else label
                                )
                            }
                        }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleep = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun LyricsView(
    theme: MusicTheme,
    lyrics: List<LyricLine>,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    onImportLyrics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (lyrics.isEmpty()) {
        Column(
            modifier, horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Rounded.Lyrics, null, tint = theme.textSecondary(), modifier = Modifier.size(52.dp))
            Spacer(Modifier.height(12.dp))
            Text("这首歌还没有歌词", color = theme.textSecondary(), fontSize = 15.sp)
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onImportLyrics) { Text("导入 LRC 歌词文件", color = theme.accent) }
        }
        return
    }
    val current = LrcParser.currentIndex(lyrics, positionMs)
    val listState = rememberLazyListState()
    LaunchedEffect(current) {
        if (current >= 0) {
            listState.animateScrollToItem((current - 2).coerceAtLeast(0))
        }
    }
    LazyColumn(state = listState, modifier = modifier) {
        itemsIndexed(lyrics) { index, line ->
            val active = index == current
            Text(
                line.text,
                color = if (active) theme.accent else theme.textSecondary(),
                fontSize = if (active) 20.sp else 16.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
                    .clickable { onSeek(line.timeMs) }
                    .padding(vertical = 9.dp, horizontal = 8.dp),
            )
        }
    }
}
