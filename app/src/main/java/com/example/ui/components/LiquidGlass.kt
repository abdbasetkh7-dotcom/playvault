package com.example.ui.components

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.IridescentMagenta
import com.example.ui.theme.IridescentViolet
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated ambient aurora mesh backdrop that gives Liquid Glass surfaces
 * luminous depth, refraction, and specular contrast.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val infiniteTransition = rememberInfiniteTransition(label = "liquid_aurora")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_phase"
    )

    val baseBg = MaterialTheme.colorScheme.background
    val orbModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                renderEffect = RenderEffect
                    .createBlurEffect(96f, 96f, Shader.TileMode.CLAMP)
                    .asComposeRenderEffect()
            }
    } else {
        Modifier.fillMaxSize()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
    ) {
        Canvas(modifier = orbModifier) {
            val w = size.width
            val h = size.height
            val c1 = Offset(
                x = w * (0.22f + 0.12f * cos(phase)),
                y = h * (0.16f + 0.08f * sin(phase))
            )
            val c2 = Offset(
                x = w * (0.82f + 0.10f * sin(phase * 0.8f)),
                y = h * (0.34f + 0.10f * cos(phase * 0.8f))
            )
            val c3 = Offset(
                x = w * (0.35f + 0.14f * sin(phase * 0.6f + 1.2f)),
                y = h * (0.78f + 0.08f * cos(phase * 0.6f + 1.2f))
            )
            val c4 = Offset(
                x = w * (0.78f + 0.08f * cos(phase * 1.1f)),
                y = h * (0.86f + 0.06f * sin(phase * 1.1f))
            )

            val alphaPrimary = if (isDark) 0.34f else 0.40f
            val alphaSecondary = if (isDark) 0.28f else 0.32f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ElectricCyan.copy(alpha = alphaPrimary), Color.Transparent),
                    center = c1,
                    radius = w * 0.65f
                ),
                radius = w * 0.65f,
                center = c1
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(IridescentViolet.copy(alpha = alphaPrimary), Color.Transparent),
                    center = c2,
                    radius = w * 0.60f
                ),
                radius = w * 0.60f,
                center = c2
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(EmeraldPulse.copy(alpha = alphaSecondary), Color.Transparent),
                    center = c3,
                    radius = w * 0.58f
                ),
                radius = w * 0.58f,
                center = c3
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(IridescentMagenta.copy(alpha = alphaSecondary * 0.8f), Color.Transparent),
                    center = c4,
                    radius = w * 0.50f
                ),
                radius = w * 0.50f,
                center = c4
            )
        }

        content()
    }
}

/**
 * Translucent refractive Liquid Glass card with top-left specular rim highlight,
 * inner top sheen, and subtle depth gradient.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    elevated: Boolean = false,
    tintColor: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val topAlpha = when {
        isDark && elevated -> 0.22f
        isDark -> 0.14f
        elevated -> 0.82f
        else -> 0.68f
    }
    val bottomAlpha = when {
        isDark && elevated -> 0.08f
        isDark -> 0.05f
        elevated -> 0.56f
        else -> 0.42f
    }

    val baseFill = tintColor ?: if (isDark) Color(0xFFFFFFFF) else Color(0xFFFFFFFF)
    val fillBrush = Brush.verticalGradient(
        colors = listOf(
            baseFill.copy(alpha = topAlpha),
            baseFill.copy(alpha = bottomAlpha)
        )
    )

    val borderBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                Color.White.copy(alpha = if (elevated) 0.48f else 0.34f),
                ElectricCyan.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.08f)
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.95f),
                ElectricCyan.copy(alpha = 0.30f),
                Color.White.copy(alpha = 0.45f)
            )
        }
    )

    val cardModifier = modifier
        .clip(shape)
        .background(brush = fillBrush)
        .drawBehind {
            // Glossy top-edge specular sheen
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.12f else 0.45f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = size.height * 0.32f
                )
            )
        }
        .border(BorderStroke(1.dp, borderBrush), shape)
        .let { m ->
            if (onClick != null) m.clickable(onClick = onClick) else m
        }

    Column(
        modifier = cardModifier.padding(contentPadding),
        content = content
    )
}

/**
 * Floating translucent capsule pill used for chips, badges, and status indicators.
 */
@Composable
fun LiquidGlassPill(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val fillBrush = if (selected) {
        Brush.horizontalGradient(
            colors = listOf(
                accentColor.copy(alpha = if (isDark) 0.38f else 0.26f),
                IridescentViolet.copy(alpha = if (isDark) 0.28f else 0.18f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) 0.15f else 0.72f),
                Color.White.copy(alpha = if (isDark) 0.06f else 0.45f)
            )
        )
    }

    val borderBrush = if (selected) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.70f),
                accentColor.copy(alpha = 0.65f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) 0.30f else 0.85f),
                Color.White.copy(alpha = if (isDark) 0.08f else 0.35f)
            )
        )
    }

    val pillModifier = modifier
        .defaultMinSize(minHeight = if (onClick != null) 44.dp else 0.dp)
        .clip(CircleShape)
        .background(fillBrush)
        .border(1.dp, borderBrush, CircleShape)
        .let { m ->
            if (onClick != null) m.clickable(onClick = onClick) else m
        }

    Row(
        modifier = pillModifier.padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/**
 * Floating Liquid Glass Top Bar capsule for Store, Details, and Admin screens.
 */
@Composable
fun LiquidGlassTopBar(
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    title: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val isDark = isSystemInDarkTheme()
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        shape = RoundedCornerShape(26.dp),
        color = Color.Transparent,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.18f else 0.82f),
                            Color.White.copy(alpha = if (isDark) 0.07f else 0.56f)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.45f else 0.95f),
                            ElectricCyan.copy(alpha = 0.25f),
                            Color.White.copy(alpha = 0.10f)
                        )
                    ),
                    shape = RoundedCornerShape(26.dp)
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (navigationIcon != null) {
                navigationIcon()
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp)
            ) {
                title()
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }
    }
}

/**
 * Luminous Liquid Glass CTA button with glossy highlight and specular rim.
 */
@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    secondaryAccent: Color = ElectricCyan,
    height: Dp = 54.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val shape = RoundedCornerShape(20.dp)
    val alphaScale = if (enabled) 1f else 0.45f
    val buttonBrush = Brush.horizontalGradient(
        colors = listOf(
            accentColor.copy(alpha = 0.92f * alphaScale),
            secondaryAccent.copy(alpha = 0.86f * alphaScale)
        )
    )
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) 0.65f else 0.85f),
            Color.White.copy(alpha = 0.18f)
        )
    )

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = height)
            .clip(shape)
            .background(buttonBrush)
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.28f * alphaScale),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.48f
                    )
                )
            }
            .border(1.dp, rimBrush, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        content = content
    )
}
