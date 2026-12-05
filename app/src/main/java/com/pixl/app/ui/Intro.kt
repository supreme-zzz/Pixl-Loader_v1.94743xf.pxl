package com.pixl.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixl.app.data.AnimationStyle
import com.pixl.app.data.AppSettings
import com.pixl.app.data.AppThemeMode
import kotlinx.coroutines.delay

/**
 * Shared chunky pixel star emblem used in Intro and Main UI.
 */
@Composable
fun PixelStarLogo(
    size: Dp,
    progress: Float = 1f,
    accentColor: Color = Color(0xFF4CF0E8)
) {
    val magenta = Color(0xFFFF5FA2)
    val coreWhite = Color(0xFFE8FFFB)

    // 7x7 chunky block coordinates forming the Pixl star
    val blocks = remember {
        listOf(
            Triple(3, 0, 0), Triple(3, 1, 0),
            Triple(3, 5, 0), Triple(3, 6, 0),
            Triple(0, 3, 0), Triple(1, 3, 0),
            Triple(5, 3, 0), Triple(6, 3, 0),
            Triple(2, 2, 1), Triple(4, 2, 1),
            Triple(2, 4, 1), Triple(4, 4, 1),
            Triple(3, 2, 0), Triple(3, 4, 0),
            Triple(2, 3, 0), Triple(4, 3, 0),
            Triple(3, 3, 2)
        )
    }

    Canvas(modifier = Modifier.size(size)) {
        val cell = this.size.minDimension / 7f
        val clamped = progress.coerceIn(0f, 1f)
        blocks.forEachIndexed { index, (gx, gy, kind) ->
            val threshold = index.toFloat() / blocks.size.toFloat()
            val localP = ((clamped - threshold * 0.55f) / 0.45f).coerceIn(0f, 1f)
            if (localP > 0.01f) {
                val scatter = (1f - localP) * cell * 2.4f
                val dirX = (gx - 3).toFloat()
                val dirY = (gy - 3).toFloat()
                val color = when (kind) {
                    1 -> magenta
                    2 -> coreWhite
                    else -> accentColor
                }
                drawRect(
                    color = color.copy(alpha = localP),
                    topLeft = Offset(
                        x = gx * cell + dirX * scatter,
                        y = gy * cell + dirY * scatter
                    ),
                    size = Size(cell * 0.92f, cell * 0.92f)
                )
            }
        }
    }
}

@Composable
fun SpectrumLine(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp)
            .clip(RoundedCornerShape(1.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFFFF3B5C), // Red
                        Color(0xFFFFD954), // Yellow
                        Color(0xFF3BF084), // Green
                        Color(0xFF4CF0E8), // Cyan
                        Color(0xFFA855F7)  // Violet
                    )
                )
            )
    )
}

@Composable
fun IntroScreen(
    settings: AppSettings,
    onFinished: () -> Unit
) {
    val bg = if (settings.themeMode == AppThemeMode.BLACK) Color.Black else Color(0xFF141416)
    val assemble = remember { Animatable(if (settings.reducedMotion) 1f else 0f) }
    val barProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        if (!settings.reducedMotion) {
            val spec: FiniteAnimationSpec<Float> = when (settings.animationStyle) {
                AnimationStyle.BOUNCE -> spring<Float>(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
                else -> tween<Float>(durationMillis = if (settings.lightweightMode) 450 else 850, easing = FastOutSlowInEasing)
            }
            assemble.animateTo(1f, animationSpec = spec)
        }
        barProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = if (settings.lightweightMode || settings.reducedMotion) 320 else 680)
        )
        delay(180)
        onFinished()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PixelStarLogo(
            size = 96.dp,
            progress = assemble.value,
            accentColor = settings.accentColor()
        )

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = "Welcome to Pixl",
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "On-device pixel studio",
            color = Color(0xFFB4B8C5),
            fontSize = 15.sp
        )

        Spacer(modifier = Modifier.height(28.dp))

        // Chunky pixel loading strip
        Canvas(
            modifier = Modifier
                .width(180.dp)
                .height(10.dp)
        ) {
            val segments = 12
            val gap = 4.dp.toPx()
            val segW = (size.width - gap * (segments - 1)) / segments
            val activeSegments = (barProgress.value * segments).toInt()
            for (i in 0 until segments) {
                val active = i < activeSegments
                drawRect(
                    color = if (active) settings.accentColor() else Color(0xFF23252E),
                    topLeft = Offset(i * (segW + gap), 0f),
                    size = Size(segW, size.height)
                )
            }
        }
    }
}
