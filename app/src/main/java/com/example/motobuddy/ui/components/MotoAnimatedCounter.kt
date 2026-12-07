package com.example.motobuddy.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * Lightweight count-up animation for real numeric telemetry values.
 * Animates strictly from 0 toward [targetValue] whenever [targetValue] > 0;
 * renders [zeroFallback] verbatim when no data exists yet so dummy metrics are never shown.
 */
@Composable
fun AnimatedMetricText(
    targetValue: Float,
    modifier: Modifier = Modifier,
    decimals: Int = 0,
    suffix: String = "",
    prefix: String = "",
    zeroFallback: String? = null,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = 16.sp,
    fontWeight: FontWeight = FontWeight.Bold
) {
    val animatable = remember { Animatable(0f) }

    LaunchedEffect(targetValue) {
        if (targetValue > 0f) {
            animatable.animateTo(
                targetValue = targetValue,
                animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
            )
        } else {
            animatable.snapTo(0f)
        }
    }

    val displayText = if (targetValue <= 0f && zeroFallback != null) {
        zeroFallback
    } else {
        val current = animatable.value.coerceAtLeast(0f)
        val formatted = if (decimals <= 0) {
            current.roundToInt().toString()
        } else {
            "%.${decimals}f".format(current)
        }
        "$prefix$formatted$suffix"
    }

    Text(
        text = displayText,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        maxLines = 1
    )
}
