package com.pixl.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixl.app.data.AnimationStyle
import com.pixl.app.data.AppSettings
import com.pixl.app.data.AppThemeMode
import com.pixl.app.data.LoadingStyle
import kotlin.math.sin

/**
 * Step 2 of Pixel! flow:
 * Brief pixel grid fill / dissolve / wipe animation while picker and engine initialize.
 */
@Composable
fun LoadingScreen(
    settings: AppSettings,
    onReady: () -> Unit
) {
    val bg = if (settings.themeMode == AppThemeMode.BLACK) Color.Black else Color(0xFF141416)
    val accent = settings.accentColor()
    val magenta = Color(0xFFFF5FA2)
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        if (settings.reducedMotion) {
            progress.snapTo(1f)
            kotlinx.coroutines.delay(140)
            onReady()
            return@LaunchedEffect
        }

        val baseMs = if (settings.lightweightMode) 260 else (560 / settings.animationIntensity.coerceAtLeast(0.3f)).toInt()
        val spec: FiniteAnimationSpec<Float> = when (settings.animationStyle) {
            AnimationStyle.FLUID -> tween<Float>(durationMillis = baseMs, easing = FastOutSlowInEasing)
            AnimationStyle.SOFT -> tween<Float>(durationMillis = baseMs + 120, easing = LinearEasing)
            AnimationStyle.SHARP -> tween<Float>(durationMillis = baseMs - 60, easing = FastOutLinearInEasing)
            AnimationStyle.BOUNCE -> spring<Float>(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        }
        progress.animateTo(1f, animationSpec = spec)
        onReady()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(modifier = Modifier.size(168.dp)) {
            val cols = 8
            val rows = 8
            val gap = 4.dp.toPx()
            val cellW = (size.width - gap * (cols - 1)) / cols
            val cellH = (size.height - gap * (rows - 1)) / rows
            val p = progress.value.coerceIn(0f, 1f)

            for (ry in 0 until rows) {
                for (cx in 0 until cols) {
                    val idx = ry * cols + cx
                    val threshold = when (settings.loadingStyle) {
                        LoadingStyle.GRID_FILL -> idx / 64f
                        LoadingStyle.DISSOLVE -> {
                            // Deterministic hash order so blocks pop in pseudo-randomly
                            (((idx * 37 + cx * 13 + ry * 7) % 64) / 64f)
                        }
                        LoadingStyle.WIPE -> ((cx + ry) / 14f)
                    }

                    val visible = p >= threshold * 0.85f
                    if (visible) {
                        val color = if ((cx + ry) % 5 == 0) magenta else accent
                        val alpha = ((p - threshold * 0.85f) / 0.15f).coerceIn(0.25f, 1f)
                        val wave = sin((p + cx * 0.1f) * 3.14f) * 0.06f
                        drawRect(
                            color = color.copy(alpha = (alpha + wave).coerceIn(0f, 1f)),
                            topLeft = Offset(cx * (cellW + gap), ry * (cellH + gap)),
                            size = Size(cellW, cellH)
                        )
                    } else {
                        drawRect(
                            color = Color(0xFF1A1C24),
                            topLeft = Offset(cx * (cellW + gap), ry * (cellH + gap)),
                            size = Size(cellW, cellH)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Preparing pixel engine…",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
