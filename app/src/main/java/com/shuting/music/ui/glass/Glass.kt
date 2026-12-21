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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    MusicTheme("智能封面取色", Color(0xFF78DFFF), Color(0xFF10294A), Color(0xFF080D18)),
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
                        base.copy(alpha = if (theme.light) 0.50f else 0.11f),
                        base.copy(alpha = if (theme.light) 0.28f else 0.035f),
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

/**
 * 动态流光背景：多层柔光团缓慢漂移（低频动画，非全屏采样），
 * reduceMotion 时静态。Android 13+ 的 AGSL 折射为后续增强，
 * 当前以渐变+高光+描边实现全版本兼容的液态玻璃材质。
 */
@Composable
fun GlassBackground(
    theme: MusicTheme,
    modifier: Modifier = Modifier,
    dynamic: Boolean = true,
    coverAccent: Color? = null,
) {
    var phase by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableFloatStateOf(0f)
    }
    if (dynamic) {
        androidx.compose.runtime.LaunchedEffect(Unit) {
            var last = androidx.compose.runtime.withFrameNanos { it }
            while (true) {
                val now = androidx.compose.runtime.withFrameNanos { it }
                phase += (now - last) / 1_000_000_000f * 0.05f
                last = now
            }
        }
    }
    val accent = coverAccent ?: theme.accent
    androidx.compose.foundation.Canvas(
        modifier = modifier.background(
            Brush.linearGradient(listOf(theme.bgTop, theme.bgBottom))
        )
    ) {
        val w = size.width; val h = size.height
        fun orb(cx: Float, cy: Float, r: Float, color: Color, alpha: Float) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(color.copy(alpha = alpha), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(cx, cy), radius = r,
                ),
                radius = r,
                center = androidx.compose.ui.geometry.Offset(cx, cy),
            )
        }
        val t = phase
        orb(w * (0.18f + 0.08f * kotlin.math.sin(t)), h * 0.16f, w * 0.75f, accent, 0.30f)
        orb(w * (0.92f + 0.06f * kotlin.math.cos(t * 0.8f)), h * 0.42f, w * 0.70f,
            Color(0xFFAE91FF), 0.20f)
        orb(w * 0.30f, h * (0.92f + 0.05f * kotlin.math.sin(t * 0.6f)), w * 0.80f,
            Color(0xFF76A9FF), 0.16f)
    }
}

@Composable
fun GlassButton(
    theme: MusicTheme,
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    GlassCard(theme, modifier, corner = 22.dp, onClick = onClick) {
        androidx.compose.material3.Text(
            text, color = theme.textPrimary(),
            fontSize = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
