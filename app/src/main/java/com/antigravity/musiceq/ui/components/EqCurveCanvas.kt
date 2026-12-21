package com.antigravity.musiceq.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.antigravity.musiceq.model.EqBand
import com.antigravity.musiceq.ui.theme.ElectricCyan
import com.antigravity.musiceq.ui.theme.ElectricViolet
import com.antigravity.musiceq.ui.theme.StudioOutline
import kotlin.math.roundToInt

@Composable
fun EqCurveCanvas(
    bands: List<EqBand>,
    minLevelMb: Int,
    maxLevelMb: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val activeColor = if (enabled) ElectricCyan else Color(0xFF475569)
    val secondaryColor = if (enabled) ElectricViolet else Color(0xFF334155)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(128.dp)
    ) {
        val padH = 18.dp.toPx()
        val padV = 16.dp.toPx()
        val chartW = (size.width - padH * 2).coerceAtLeast(1f)
        val chartH = (size.height - padV * 2).coerceAtLeast(1f)
        val centerY = padV + chartH / 2f

        // Guide lines (+max, 0 dB, -max)
        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
        drawLine(
            color = StudioOutline.copy(alpha = 0.55f),
            start = Offset(padH, padV),
            end = Offset(size.width - padH, padV),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = StudioOutline.copy(alpha = 0.9f),
            start = Offset(padH, centerY),
            end = Offset(size.width - padH, centerY),
            strokeWidth = 1.2.dp.toPx(),
            pathEffect = dash
        )
        drawLine(
            color = StudioOutline.copy(alpha = 0.55f),
            start = Offset(padH, padV + chartH),
            end = Offset(size.width - padH, padV + chartH),
            strokeWidth = 1.dp.toPx()
        )

        if (bands.isEmpty()) return@Canvas

        val range = (maxLevelMb - minLevelMb).coerceAtLeast(1).toFloat()
        val points = bands.mapIndexed { index, band ->
            val x = if (bands.size == 1) {
                padH + chartW / 2f
            } else {
                padH + chartW * (index.toFloat() / (bands.size - 1).toFloat())
            }
            val norm = ((band.levelMb - minLevelMb) / range).coerceIn(0f, 1f)
            val y = padV + chartH * (1f - norm)
            Offset(x, y)
        }

        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.size - 1) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val controlX = (p0.x + p1.x) / 2f
                cubicTo(controlX, p0.y, controlX, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(points.last().x, centerY)
            lineTo(points.first().x, centerY)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    activeColor.copy(alpha = if (enabled) 0.28f else 0.10f),
                    secondaryColor.copy(alpha = 0.04f)
                ),
                startY = padV,
                endY = padV + chartH
            )
        )

        drawPath(
            path = linePath,
            brush = Brush.horizontalGradient(listOf(activeColor, secondaryColor)),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )

        points.forEach { pt ->
            drawCircle(
                color = activeColor.copy(alpha = 0.25f),
                radius = 8.dp.toPx(),
                center = pt
            )
            drawCircle(
                color = activeColor,
                radius = 4.dp.toPx(),
                center = pt
            )
        }
    }
}

@Composable
fun VerticalEqSlider(
    valueMb: Int,
    minMb: Int,
    maxMb: Int,
    enabled: Boolean,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestEnabled by rememberUpdatedState(enabled)
    val range = (maxMb - minMb).coerceAtLeast(1).toFloat()
    val fraction = ((valueMb - minMb) / range).coerceIn(0f, 1f)
    val zeroFraction = ((0 - minMb) / range).coerceIn(0f, 1f)

    fun updateFromY(y: Float, height: Float) {
        if (!latestEnabled || height <= 0f) return
        val pad = height * 0.08f
        val usable = (height - pad * 2f).coerceAtLeast(1f)
        val clampedY = (y - pad).coerceIn(0f, usable)
        val norm = 1f - (clampedY / usable)
        val newMb = (minMb + norm * range).roundToInt().coerceIn(minMb, maxMb)
        latestOnChange(newMb)
    }

    Canvas(
        modifier = modifier
            .width(44.dp)
            .height(176.dp)
            .pointerInput(minMb, maxMb) {
                detectTapGestures { offset ->
                    updateFromY(offset.y, size.height.toFloat())
                }
            }
            .pointerInput(minMb, maxMb) {
                detectVerticalDragGestures { change, _ ->
                    change.consume()
                    updateFromY(change.position.y, size.height.toFloat())
                }
            }
    ) {
        val padY = size.height * 0.08f
        val trackHeight = size.height - padY * 2f
        val trackWidth = 6.dp.toPx()
        val centerX = size.width / 2f

        // Background track
        drawRoundRect(
            color = StudioOutline,
            topLeft = Offset(centerX - trackWidth / 2f, padY),
            size = Size(trackWidth, trackHeight),
            cornerRadius = CornerRadius(trackWidth / 2f, trackWidth / 2f)
        )

        val thumbY = padY + trackHeight * (1f - fraction)
        val zeroY = padY + trackHeight * (1f - zeroFraction)

        // Active fill from 0 dB centerline to thumb
        val fillTop = minOf(thumbY, zeroY)
        val fillBottom = maxOf(thumbY, zeroY)
        val activeColor = if (enabled) ElectricCyan else Color(0xFF475569)

        drawRoundRect(
            brush = Brush.verticalGradient(listOf(ElectricCyan, ElectricViolet)),
            alpha = if (enabled) 1f else 0.35f,
            topLeft = Offset(centerX - trackWidth / 2f, fillTop),
            size = Size(trackWidth, (fillBottom - fillTop).coerceAtLeast(2f)),
            cornerRadius = CornerRadius(trackWidth / 2f, trackWidth / 2f)
        )

        // 0 dB tick mark
        drawLine(
            color = Color.White.copy(alpha = 0.25f),
            start = Offset(centerX - 10.dp.toPx(), zeroY),
            end = Offset(centerX + 10.dp.toPx(), zeroY),
            strokeWidth = 1.dp.toPx()
        )

        // Thumb halo and knob
        drawCircle(
            color = activeColor.copy(alpha = if (enabled) 0.25f else 0.10f),
            radius = 13.dp.toPx(),
            center = Offset(centerX, thumbY)
        )
        drawCircle(
            color = if (enabled) Color.White else Color(0xFF94A3B8),
            radius = 8.dp.toPx(),
            center = Offset(centerX, thumbY)
        )
        drawCircle(
            color = activeColor,
            radius = 4.dp.toPx(),
            center = Offset(centerX, thumbY)
        )
    }
}
