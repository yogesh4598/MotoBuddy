package com.example.motobuddy.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.motobuddy.ui.theme.DarkGraphite
import com.example.motobuddy.ui.theme.ElectricCyan
import com.example.motobuddy.ui.theme.ErrorRed
import com.example.motobuddy.ui.theme.MidnightNavy
import com.example.motobuddy.ui.theme.OrangeLight
import com.example.motobuddy.ui.theme.SuccessGreen
import com.example.motobuddy.ui.theme.VibrantOrange
import com.example.motobuddy.ui.theme.WarningYellow

enum class RobotMood {
    IDLE,
    THINKING,
    WARNING,
    SOLVED
}

/**
 * Lightweight pure-Canvas 3D-shaded Mechanic Robot mascot matching the Robo Workshop visual style.
 * Expressions, eye scan/blink motion, LED pulse, and wrench speed react to real chat state.
 */
@Composable
fun MotoMechanicRobot(
    mood: RobotMood,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp
) {
    val transition = rememberInfiniteTransition(label = "roboMascot")

    val bobPhase by transition.animateFloat(
        initialValue = -2.2f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (mood == RobotMood.THINKING) 900 else 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "roboBob"
    )

    val eyeScan by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (mood == RobotMood.THINKING) 700 else 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "roboScan"
    )

    val wrenchTilt by transition.animateFloat(
        initialValue = -14f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (mood == RobotMood.THINKING) 650 else 1700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "roboWrench"
    )

    val blinkValue by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200),
            repeatMode = RepeatMode.Restart
        ),
        label = "roboBlink"
    )

    val accentColor = when (mood) {
        RobotMood.IDLE -> ElectricCyan
        RobotMood.THINKING -> VibrantOrange
        RobotMood.WARNING -> ErrorRed
        RobotMood.SOLVED -> SuccessGreen
    }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val yBob = bobPhase * (h / 56f)

        // Soft ambient glow beneath hovering robot
        drawOval(
            color = accentColor.copy(alpha = 0.22f),
            topLeft = Offset(w * 0.16f, h * 0.87f),
            size = Size(w * 0.68f, h * 0.10f)
        )

        // Antenna stem + glowing orb
        val headTop = h * 0.17f + yBob
        drawLine(
            color = OrangeLight,
            start = Offset(w * 0.50f, headTop),
            end = Offset(w * 0.50f, h * 0.05f + yBob),
            strokeWidth = w * 0.055f,
            cap = StrokeCap.Round
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, accentColor, accentColor.copy(alpha = 0.35f)),
                center = Offset(w * 0.48f, h * 0.045f + yBob),
                radius = w * 0.09f
            ),
            radius = w * 0.068f,
            center = Offset(w * 0.50f, h * 0.05f + yBob)
        )

        // Cute 3D-shaded robotic earbolts
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(OrangeLight, VibrantOrange)),
            topLeft = Offset(w * 0.08f, headTop + h * 0.18f),
            size = Size(w * 0.10f, h * 0.18f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(OrangeLight, VibrantOrange)),
            topLeft = Offset(w * 0.82f, headTop + h * 0.18f),
            size = Size(w * 0.10f, h * 0.18f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )

        // Main 3D glossy helmet dome
        val headWidth = w * 0.68f
        val headHeight = h * 0.50f
        val headLeft = (w - headWidth) / 2f
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF424B5F), DarkGraphite, Color(0xFF141821)),
                center = Offset(headLeft + headWidth * 0.3f, headTop + headHeight * 0.25f),
                radius = headWidth * 0.9f
            ),
            topLeft = Offset(headLeft, headTop),
            size = Size(headWidth, headHeight),
            cornerRadius = CornerRadius(w * 0.19f, w * 0.19f)
        )
        drawRoundRect(
            color = accentColor.copy(alpha = 0.65f),
            topLeft = Offset(headLeft, headTop),
            size = Size(headWidth, headHeight),
            cornerRadius = CornerRadius(w * 0.19f, w * 0.19f),
            style = Stroke(width = w * 0.025f)
        )

        // Recessed visor screen
        val visorLeft = headLeft + headWidth * 0.11f
        val visorTop = headTop + headHeight * 0.22f
        val visorW = headWidth * 0.78f
        val visorH = headHeight * 0.56f
        drawRoundRect(
            color = MidnightNavy,
            topLeft = Offset(visorLeft, visorTop),
            size = Size(visorW, visorH),
            cornerRadius = CornerRadius(w * 0.11f, w * 0.11f)
        )

        // Animated expressive eyes
        val eyeOffset = if (mood == RobotMood.THINKING) eyeScan * (visorW * 0.10f) else eyeScan * (visorW * 0.025f)
        val leftEyeX = visorLeft + visorW * 0.30f + eyeOffset
        val rightEyeX = visorLeft + visorW * 0.70f + eyeOffset
        val eyeY = visorTop + visorH * 0.50f
        val eyeR = w * 0.068f * blinkValue

        when (mood) {
            RobotMood.SOLVED -> {
                // Happy cheerful arc eyes
                val arcSize = Size(w * 0.13f, h * 0.09f)
                drawArc(
                    color = SuccessGreen,
                    startAngle = 190f,
                    sweepAngle = 160f,
                    useCenter = false,
                    topLeft = Offset(leftEyeX - arcSize.width / 2f, eyeY - arcSize.height * 0.35f),
                    size = arcSize,
                    style = Stroke(width = w * 0.045f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = SuccessGreen,
                    startAngle = 190f,
                    sweepAngle = 160f,
                    useCenter = false,
                    topLeft = Offset(rightEyeX - arcSize.width / 2f, eyeY - arcSize.height * 0.35f),
                    size = arcSize,
                    style = Stroke(width = w * 0.045f, cap = StrokeCap.Round)
                )
            }
            RobotMood.WARNING -> {
                // Alert diamond/slanted visor eyes
                drawCircle(color = ErrorRed, radius = eyeR, center = Offset(leftEyeX, eyeY))
                drawCircle(color = ErrorRed, radius = eyeR, center = Offset(rightEyeX, eyeY))
                drawLine(
                    color = WarningYellow,
                    start = Offset(leftEyeX - eyeR, eyeY - eyeR * 0.9f),
                    end = Offset(leftEyeX + eyeR, eyeY - eyeR * 0.3f),
                    strokeWidth = w * 0.032f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = WarningYellow,
                    start = Offset(rightEyeX + eyeR, eyeY - eyeR * 0.9f),
                    end = Offset(rightEyeX - eyeR, eyeY - eyeR * 0.3f),
                    strokeWidth = w * 0.032f,
                    cap = StrokeCap.Round
                )
            }
            else -> {
                // Friendly/Thinking glowing LED eyes with specular catchlight
                drawCircle(color = accentColor.copy(alpha = 0.28f), radius = eyeR * 1.45f, center = Offset(leftEyeX, eyeY))
                drawCircle(color = accentColor.copy(alpha = 0.28f), radius = eyeR * 1.45f, center = Offset(rightEyeX, eyeY))
                drawCircle(color = accentColor, radius = eyeR, center = Offset(leftEyeX, eyeY))
                drawCircle(color = accentColor, radius = eyeR, center = Offset(rightEyeX, eyeY))
                drawCircle(color = Color.White, radius = eyeR * 0.32f, center = Offset(leftEyeX - eyeR * 0.28f, eyeY - eyeR * 0.28f))
                drawCircle(color = Color.White, radius = eyeR * 0.32f, center = Offset(rightEyeX - eyeR * 0.28f, eyeY - eyeR * 0.28f))
            }
        }

        // Compact 3D chassis torso
        val bodyTop = headTop + headHeight + h * 0.03f
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(OrangeLight, VibrantOrange)),
            topLeft = Offset(w * 0.28f, bodyTop),
            size = Size(w * 0.44f, h * 0.16f),
            cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
        )

        // Animated 3D Wrench Tool held on right side
        val wrenchPivot = Offset(w * 0.87f, bodyTop + h * 0.06f)
        rotate(degrees = wrenchTilt, pivot = wrenchPivot) {
            drawLine(
                color = Color(0xFFD0D7E5),
                start = wrenchPivot,
                end = Offset(wrenchPivot.x, wrenchPivot.y - h * 0.18f),
                strokeWidth = w * 0.055f,
                cap = StrokeCap.Round
            )
            drawArc(
                color = Color(0xFFE6ECF7),
                startAngle = -55f,
                sweepAngle = 290f,
                useCenter = false,
                topLeft = Offset(wrenchPivot.x - w * 0.065f, wrenchPivot.y - h * 0.26f),
                size = Size(w * 0.13f, w * 0.12f),
                style = Stroke(width = w * 0.035f, cap = StrokeCap.Round)
            )
        }
    }
}
