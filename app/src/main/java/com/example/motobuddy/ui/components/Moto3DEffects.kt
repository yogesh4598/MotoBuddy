package com.example.motobuddy.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.abs

/**
 * Tactile 3D press tilt with spring physics and perspective depth.
 */
fun Modifier.moto3DPressTilt(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    maxTiltDeg: Float = 5.5f,
    scaleDown: Float = 0.965f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val active = enabled && isPressed
    val pressProgress by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "moto3d_press"
    )
    this.graphicsLayer {
        cameraDistance = 12f * density
        rotationX = -maxTiltDeg * pressProgress
        rotationY = (maxTiltDeg * 0.45f) * pressProgress
        val s = 1f - (1f - scaleDown) * pressProgress
        scaleX = s
        scaleY = s
    }
}

/**
 * Staggered 3D perspective flip-in entrance for cards and banners.
 */
fun Modifier.moto3DEntrance(
    delayMillis: Int = 0,
    initialRotationX: Float = 12f
): Modifier = composed {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (delayMillis > 0) kotlinx.coroutines.delay(delayMillis.toLong())
        visible = true
    }
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "moto3d_entrance"
    )
    this.graphicsLayer {
        cameraDistance = 14f * density
        rotationX = initialRotationX * (1f - progress)
        translationY = 18f * density * (1f - progress)
        alpha = (0.35f + 0.65f * progress).coerceIn(0f, 1f)
    }
}

/**
 * True 3D coverflow / cube depth transform for HorizontalPager items.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.moto3DCarouselItem(
    pagerState: PagerState,
    page: Int,
    maxRotationY: Float = 18f,
    minScale: Float = 0.90f
): Modifier = this.graphicsLayer {
    val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
        .coerceIn(-1.5f, 1.5f)
    val absOffset = abs(pageOffset).coerceIn(0f, 1f)
    cameraDistance = 14f * density
    rotationY = (-pageOffset * maxRotationY).coerceIn(-35f, 35f)
    val scale = minScale + (1f - minScale) * (1f - absOffset)
    scaleX = scale
    scaleY = scale
    alpha = (0.55f + 0.45f * (1f - absOffset)).coerceIn(0.45f, 1f)
}

/**
 * Smooth continuous 3D gyro float for logos, hero orbs, and badges.
 */
fun Modifier.moto3DFloatSpin(
    maxTiltY: Float = 14f,
    maxTiltX: Float = 6f,
    durationMs: Int = 3400
): Modifier = composed {
    val transition = rememberInfiniteTransition(label = "moto3d_float")
    val ry by transition.animateFloat(
        initialValue = -maxTiltY,
        targetValue = maxTiltY,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "moto3d_ry"
    )
    val rx by transition.animateFloat(
        initialValue = -maxTiltX,
        targetValue = maxTiltX,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (durationMs * 0.72f).toInt(), easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "moto3d_rx"
    )
    val lift by transition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (durationMs * 0.85f).toInt(), easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "moto3d_lift"
    )
    this.graphicsLayer {
        cameraDistance = 12f * density
        rotationY = ry
        rotationX = rx
        translationY = lift * density
    }
}

/**
 * Animated specular sheen sweeping across premium 3D cards and buttons.
 */
fun Modifier.motoShimmerSweep(
    enabled: Boolean = true,
    tint: Color = Color.White,
    durationMs: Int = 2800
): Modifier = composed {
    if (!enabled) return@composed this
    val transition = rememberInfiniteTransition(label = "moto_sheen")
    val shift by transition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "moto_sheen_x"
    )
    this.drawWithContent {
        drawContent()
        val w = size.width
        val h = size.height
        if (w > 0f && h > 0f) {
            val startX = w * shift
            val brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    tint.copy(alpha = 0.14f),
                    Color.Transparent
                ),
                start = Offset(startX - w * 0.25f, 0f),
                end = Offset(startX + w * 0.18f, h)
            )
            drawRect(brush = brush)
        }
    }
}
