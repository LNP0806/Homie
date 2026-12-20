package com.homie.app.feature.matching.autopilot.ui

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import com.homie.app.feature.matching.autopilot.RobotMood
import androidx.compose.ui.graphics.toArgb

/** True when the system animation scale is 0: the robot is then drawn still. */
@Composable
private fun rememberAnimationsOff(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/**
 * The Homie robot: house-shaped head with a roof, antenna with a light, two eyes, a smile and one arm, drawn on a
 * 100 x 100 grid in theme colours with a soft shadow under its own shape and no frame behind it.
 */
@Composable
fun HomieRobot(mood: RobotMood, size: Dp, modifier: Modifier = Modifier) {
    val off = rememberAnimationsOff()
    val body = MaterialTheme.colorScheme.primary
    val roof = lerp(body, Color.Black, 0.22f)
    val face = MaterialTheme.colorScheme.onPrimary
    val light = MaterialTheme.colorScheme.tertiary
    val arm = MaterialTheme.colorScheme.secondary

    var bob = 0f
    var blink = 1f
    var scan = 0f
    var pulse = 1f
    if (!off) {
        val infinite = rememberInfiniteTransition(label = "robot")
        bob = infinite.animateFloat(
            0f, 1f,
            infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob"
        ).value
        blink = infinite.animateFloat(
            1f, 1f,
            infiniteRepeatable(keyframes { durationMillis = 4000; 1f at 3800; 0.1f at 3900; 1f at 4000 }), label = "blink"
        ).value
        if (mood == RobotMood.WORKING) {
            scan = infinite.animateFloat(
                -1f, 1f,
                infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse), label = "scan"
            ).value
            pulse = infinite.animateFloat(
                0.4f, 1f,
                infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "pulse"
            ).value
        }
    }
    val errorPaint = remember(arm) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            color = arm.toArgb()
            isFakeBoldText = true
        }
    }
    val bounce = remember { Animatable(0f) }
    val tilt = remember { Animatable(0f) }
    val wave = remember { Animatable(0f) }
    LaunchedEffect(mood, off) {
        if (off) return@LaunchedEffect
        when (mood) {
            RobotMood.DONE -> {
                bounce.animateTo(-10f, tween(180))
                bounce.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
            }
            RobotMood.ERROR -> {
                tilt.animateTo(-9f, tween(200)); tilt.animateTo(9f, tween(300)); tilt.animateTo(-6f, tween(300))
                tilt.animateTo(0f, tween(200))
            }
            RobotMood.WAVE -> repeat(2) {
                wave.animateTo(-40f, tween(220)); wave.animateTo(10f, tween(220))
            }.also { wave.animateTo(0f, tween(150)) }
            else -> Unit
        }
    }

    Canvas(modifier.size(size)) {
        val unit = this.size.minDimension / 100f
        val lift = if (mood == RobotMood.WORKING) 0f else -2.5f * bob
        translate(top = (lift + (if (off) 0f else bounce.value)) * unit) {
            rotate(if (off) 0f else tilt.value, pivot = Offset(50f * unit, 85f * unit)) {
                drawRobot(unit, mood, body, roof, face, light, arm, blink, scan, pulse, wave.value, errorPaint)
            }
        }
    }
}

private fun housePath(u: Float): Path = Path().apply {
    moveTo(50f * u, 14f * u)
    lineTo(90f * u, 42f * u)
    lineTo(82f * u, 42f * u)
    lineTo(82f * u, 82f * u)
    lineTo(18f * u, 82f * u)
    lineTo(18f * u, 42f * u)
    lineTo(10f * u, 42f * u)
    close()
}

private fun DrawScope.drawRobot(
    u: Float, mood: RobotMood, body: Color, roof: Color, face: Color, light: Color, arm: Color,
    blink: Float, scan: Float, pulse: Float, waveDeg: Float, errorPaint: android.graphics.Paint
) {
    val house = housePath(u)
    // soft shadow on the robot's own shape: three growing, fading copies pushed down
    listOf(1.2f to 0.10f, 2.4f to 0.07f, 3.6f to 0.05f).forEach { (dy, alpha) ->
        translate(top = (4f + dy) * u) { drawPath(house, Color.Black.copy(alpha = alpha)) }
    }
    // antenna
    drawLine(roof, Offset(50f * u, 14f * u), Offset(50f * u, 5f * u), strokeWidth = 2.4f * u, cap = StrokeCap.Round)
    val lightAlpha = if (mood == RobotMood.WORKING) pulse else 1f
    drawCircle(light.copy(alpha = lightAlpha), radius = 4.2f * u, center = Offset(50f * u, 4.5f * u))
    // head and body
    drawPath(house, body)
    val roofPath = Path().apply {
        moveTo(50f * u, 14f * u); lineTo(90f * u, 42f * u); lineTo(10f * u, 42f * u); close()
    }
    drawPath(roofPath, roof)
    // face plate
    drawRoundRect(face, Offset(27f * u, 50f * u), Size(46f * u, 25f * u), androidx.compose.ui.geometry.CornerRadius(8f * u))
    val eyeDx = if (mood == RobotMood.WORKING) 4f * scan else 0f
    val happy = mood == RobotMood.DONE
    listOf(40f, 60f).forEach { cx ->
        val x = (cx + eyeDx) * u
        if (happy) {
            drawArc(
                body, startAngle = 200f, sweepAngle = 140f, useCenter = false,
                topLeft = Offset(x - 4.5f * u, 56f * u), size = Size(9f * u, 9f * u),
                style = Stroke(2.4f * u, cap = StrokeCap.Round)
            )
        } else {
            drawOval(body, Offset(x - 3.8f * u, 59f * u - 3.8f * u * blink), Size(7.6f * u, 7.6f * u * blink))
        }
    }
    // smile
    drawArc(
        body, startAngle = 20f, sweepAngle = 140f, useCenter = false,
        topLeft = Offset(43f * u, 62f * u), size = Size(14f * u, 9f * u),
        style = Stroke(2.2f * u, cap = StrokeCap.Round)
    )
    // arm, raised around the shoulder when waving
    rotate(waveDeg, pivot = Offset(82f * u, 62f * u)) {
        drawLine(arm, Offset(79f * u, 62f * u), Offset(95f * u, 72f * u), strokeWidth = 5f * u, cap = StrokeCap.Round)
    }
    if (mood == RobotMood.ERROR) {
        errorPaint.textSize = 22f * u
        drawContext.canvas.nativeCanvas.drawText("?", 76f * u, 18f * u, errorPaint)
    }
}
