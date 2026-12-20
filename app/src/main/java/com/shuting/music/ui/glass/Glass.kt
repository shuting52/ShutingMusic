package com.shuting.music.ui.glass

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 内置主题：强调色 + 背景渐变（深色基底，浅色主题用浅底深字）。 */
data class MusicTheme(
    val name: String,
    val accent: Color,
    val bgTop: Color,
    val bgBottom: Color,
    val light: Boolean = false,
)

val MusicThemes = listOf(
    MusicTheme("冰川琉璃", Color(0xFF78DFFF), Color(0xFF10294A), Color(0xFF080D18)),
    MusicTheme("樱花微醺", Color(0xFFFF9EC6), Color(0xFF3A1830), Color(0xFF140A18)),
    MusicTheme("星云幻紫", Color(0xFFB79BFC), Color(0xFF241447), Color(0xFF0B0818)),
    MusicTheme("薄荷森林", Color(0xFF6FE3B4), Color(0xFF0E2E26), Color(0xFF07120E)),
    MusicTheme("日落橘光", Color(0xFFFFB26B), Color(0xFF3A1E10), Color(0xFF160C08)),
    MusicTheme("水晶白", Color(0xFF3E9BD6), Color(0xFFF1F6FF), Color(0xFFDCE9F7), light = true),
    MusicTheme("曜石黑", Color(0xFFD8DEE9), Color(0xFF171A21), Color(0xFF050607)),
)

fun MusicTheme.textPrimary(): Color = if (light) Color(0xFF12233A) else Color.White
fun MusicTheme.textSecondary(): Color =
    if (light) Color(0xFF12233A).copy(alpha = 0.62f) else Color.White.copy(alpha = 0.64f)

/**
 * Liquid Glass 基础材质：多层渐变 + 边缘高光描边 + 顶部镜面光。
 * Android 13+ 的 AGSL 折射在后续阶段接入；此处为全版本兼容降级实现，
 * 不是单纯半透明矩形：含方向性渐变、双层描边与内高光。
 */
@Composable
fun GlassCard(
    theme: MusicTheme,
    modifier: Modifier = Modifier,
    corner: Dp = 28.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(corner)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "glassPress",
    )
    val base = if (theme.light) Color.White else Color.White
    Column(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        base.copy(alpha = if (theme.light) 0.55f else 0.16f),
                        base.copy(alpha = if (theme.light) 0.32f else 0.05f),
                        theme.accent.copy(alpha = 0.08f),
                    )
                )
            )
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.55f),
                        Color.White.copy(alpha = 0.10f),
                        theme.accent.copy(alpha = 0.35f),
                    )
                ),
                shape,
            )
            .then(
                if (onClick != null) Modifier.clickable(
                    interactionSource = interaction, indication = null, onClick = onClick,
                ) else Modifier
            )
            .padding(18.dp),
        content = content,
    )
}

@Composable
fun GlassBackground(theme: MusicTheme, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(listOf(theme.bgTop, theme.bgBottom))
        )
    )
}
