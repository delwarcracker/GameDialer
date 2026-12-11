package com.gamedialer.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gamedialer.app.gamemode.AppThemeStyle

object OneColors {
    var Background by mutableStateOf(Color(0xFF000000))
    var GlassFillTop by mutableStateOf(Color(0xFF222227))
    var GlassFillBottom by mutableStateOf(Color(0xFF141417))
    var ButtonFillTop by mutableStateOf(Color(0xFF28282E))
    var ButtonFillBottom by mutableStateOf(Color(0xFF19191D))
    var Green by mutableStateOf(Color(0xFF00D65B))
    var GreenDark by mutableStateOf(Color(0xFF00B84D))
    val Red = Color(0xFFEF4444)
    var Blue by mutableStateOf(Color(0xFF3B82F6))
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF9CA3AF)
    val AvatarPalette = listOf(
        Color(0xFF6EE7B7),
        Color(0xFF93C5FD),
        Color(0xFFF9A8D4),
        Color(0xFFC4B5FD),
        Color(0xFFFCD34D),
        Color(0xFF5EEAD4)
    )

    fun applyTheme(style: AppThemeStyle) {
        when (style) {
            AppThemeStyle.OBSIDIAN -> {
                Background = Color(0xFF000000)
                GlassFillTop = Color(0xFF222227)
                GlassFillBottom = Color(0xFF141417)
                ButtonFillTop = Color(0xFF28282E)
                ButtonFillBottom = Color(0xFF19191D)
                Green = Color(0xFF00D65B)
                GreenDark = Color(0xFF00B84D)
                Blue = Color(0xFF3B82F6)
            }
            AppThemeStyle.EMERALD -> {
                Background = Color(0xFF030B08)
                GlassFillTop = Color(0xFF162820)
                GlassFillBottom = Color(0xFF0C1713)
                ButtonFillTop = Color(0xFF1C3228)
                ButtonFillBottom = Color(0xFF102019)
                Green = Color(0xFF10B981)
                GreenDark = Color(0xFF059669)
                Blue = Color(0xFF34D399)
            }
            AppThemeStyle.OCEAN -> {
                Background = Color(0xFF030812)
                GlassFillTop = Color(0xFF17253B)
                GlassFillBottom = Color(0xFF0E1726)
                ButtonFillTop = Color(0xFF1E304C)
                ButtonFillBottom = Color(0xFF121E33)
                Green = Color(0xFF0EA5E9)
                GreenDark = Color(0xFF0284C7)
                Blue = Color(0xFF38BDF8)
            }
            AppThemeStyle.VIOLET -> {
                Background = Color(0xFF080512)
                GlassFillTop = Color(0xFF261D3B)
                GlassFillBottom = Color(0xFF151024)
                ButtonFillTop = Color(0xFF31264A)
                ButtonFillBottom = Color(0xFF1B142C)
                Green = Color(0xFFA855F7)
                GreenDark = Color(0xFF7E22CE)
                Blue = Color(0xFFC084FC)
            }
            AppThemeStyle.CRIMSON -> {
                Background = Color(0xFF0B0406)
                GlassFillTop = Color(0xFF2B181E)
                GlassFillBottom = Color(0xFF170D11)
                ButtonFillTop = Color(0xFF381E27)
                ButtonFillBottom = Color(0xFF201116)
                Green = Color(0xFFF43F5E)
                GreenDark = Color(0xFFE11D48)
                Blue = Color(0xFFFB7185)
            }
        }
    }
}

@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OneColors.Background),
        content = content
    )
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    tintAlpha: Float = 0.85f,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.24f),
            Color.White.copy(alpha = 0.06f),
            Color.White.copy(alpha = 0.14f)
        )
    )
    val fillBrush = Brush.verticalGradient(
        colors = listOf(
            OneColors.GlassFillTop.copy(alpha = tintAlpha),
            OneColors.GlassFillBottom.copy(alpha = tintAlpha)
        )
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillBrush)
            .border(width = 1.dp, brush = rimBrush, shape = shape),
        content = content
    )
}

@Composable
fun LiquidGlassPill(
    modifier: Modifier = Modifier,
    tintColor: Color = OneColors.GlassFillTop,
    tintAlpha: Float = 0.92f,
    borderAlpha: Float = 0.22f,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(percent = 50)
    Surface(
        modifier = modifier,
        shape = shape,
        color = tintColor.copy(alpha = tintAlpha),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = borderAlpha),
                    Color.White.copy(alpha = borderAlpha * 0.25f),
                    Color.White.copy(alpha = borderAlpha * 0.65f)
                )
            )
        )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            content = content
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiquidGlassActionButton(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(50),
    containerBrush: Brush = Brush.verticalGradient(
        colors = listOf(
            OneColors.ButtonFillTop.copy(alpha = 0.95f),
            OneColors.ButtonFillBottom.copy(alpha = 0.95f)
        )
    ),
    borderBrush: Brush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.28f),
            Color.White.copy(alpha = 0.07f),
            Color.White.copy(alpha = 0.16f)
        )
    ),
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 550f),
        label = "glassButtonScale"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(containerBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
                onLongClick = onLongClick
            ),
        content = content
    )
}
