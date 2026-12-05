package com.anjali.hapticlang.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anjali.hapticlang.domain.model.HapticField
import com.anjali.hapticlang.domain.model.HapticPattern
import com.anjali.hapticlang.domain.model.SegmentType
import com.anjali.hapticlang.ui.PlaybackState

/**
 * Draws the HapticPattern timeline purely from segment durations and field labels,
 * so it animates identically even on CapabilityTier.NONE (visual-only) devices.
 */
@Composable
fun PatternVisualizer(
    pattern: HapticPattern,
    playbackState: PlaybackState,
    modifier: Modifier = Modifier,
    highlightedField: HapticField? = null,
    compact: Boolean = false
) {
    val textMeasurer = rememberTextMeasurer()

    val urgencyColor = MaterialTheme.colorScheme.primary
    val directionColor = MaterialTheme.colorScheme.secondary
    val distanceColor = MaterialTheme.colorScheme.tertiary
    val confirmColor = MaterialTheme.colorScheme.error
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val playheadColor = MaterialTheme.colorScheme.onSurface
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    val totalMs = pattern.segments.sumOf { it.durationMs }.coerceAtLeast(1L)
    val progressMs = when (playbackState) {
        is PlaybackState.Idle -> null
        is PlaybackState.Playing -> playbackState.progressMs.coerceIn(0L, totalMs)
    }

    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(if (compact) 8.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
        ) {
            if (!compact) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Pattern Timeline",
                        style = MaterialTheme.typography.labelLarge
                    )
                    val statusText = if (progressMs != null) {
                        "$progressMs / $totalMs ms"
                    } else {
                        "$totalMs ms"
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = labelColor
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 68.dp else 88.dp)
            ) {
                val barTop = if (compact) 4.dp.toPx() else 8.dp.toPx()
                val barHeight = if (compact) 28.dp.toPx() else 40.dp.toPx()
                val labelY = barTop + barHeight + if (compact) 10.dp.toPx() else 14.dp.toPx()
                val cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())

                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(0f, barTop),
                    size = Size(size.width, barHeight),
                    cornerRadius = cornerRadius
                )

                var cursorMs = 0L
                val firstPlayFieldSpans = linkedMapOf<HapticField, Pair<Long, Long>>()
                var inFirstPlay = true

                for (segment in pattern.segments) {
                    val startMs = cursorMs
                    val endMs = startMs + segment.durationMs

                    if (segment.type == SegmentType.REPEAT_GAP) {
                        inFirstPlay = false
                        val dividerX = (startMs + segment.durationMs / 2f) / totalMs * size.width
                        drawLine(
                            color = labelColor.copy(alpha = 0.35f),
                            start = Offset(dividerX, barTop),
                            end = Offset(dividerX, barTop + barHeight),
                            strokeWidth = 1.dp.toPx()
                        )
                    } else if (segment.type == SegmentType.PULSE) {
                        val field = segment.field
                        if (inFirstPlay && field != null) {
                            val existing = firstPlayFieldSpans[field]
                            firstPlayFieldSpans[field] = if (existing == null) {
                                startMs to endMs
                            } else {
                                existing.first to endMs
                            }
                        }

                        val x = (startMs.toFloat() / totalMs) * size.width
                        val w = ((segment.durationMs.toFloat() / totalMs) * size.width).coerceAtLeast(2f)
                        val baseColor = fieldColor(
                            field = field,
                            urgencyColor = urgencyColor,
                            directionColor = directionColor,
                            distanceColor = distanceColor,
                            confirmColor = confirmColor
                        )
                        val isDimmedByFocus = highlightedField != null && field != highlightedField
                        val alpha = when {
                            isDimmedByFocus -> 0.25f
                            progressMs == null -> 0.9f
                            progressMs >= startMs -> 1f
                            else -> 0.4f
                        }

                        drawRoundRect(
                            color = baseColor.copy(alpha = alpha),
                            topLeft = Offset(x, barTop),
                            size = Size(w, barHeight),
                            cornerRadius = cornerRadius
                        )

                        if (highlightedField != null && field == highlightedField) {
                            drawRoundRect(
                                color = playheadColor.copy(alpha = 0.6f),
                                topLeft = Offset(x, barTop),
                                size = Size(w, barHeight),
                                cornerRadius = cornerRadius,
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                        }
                    }

                    cursorMs = endMs
                }

                // Draw field labels underneath (Urgency, Direction, Distance, Confirm)
                val fields = firstPlayFieldSpans.keys.toList()
                val slotWidth = if (fields.isNotEmpty()) size.width / fields.size else size.width

                fields.forEachIndexed { index, field ->
                    val span = firstPlayFieldSpans.getValue(field)
                    val fieldCenterX = ((span.first + span.second) / 2f / totalMs) * size.width
                    val slotCenterX = (index + 0.5f) * slotWidth
                    val isHighlighted = highlightedField == field
                    val dotColor = fieldColor(
                        field = field,
                        urgencyColor = urgencyColor,
                        directionColor = directionColor,
                        distanceColor = distanceColor,
                        confirmColor = confirmColor
                    )
                    val textColor = when {
                        highlightedField == null -> labelColor
                        isHighlighted -> dotColor
                        else -> labelColor.copy(alpha = 0.45f)
                    }
                    val labelStyle = TextStyle(
                        color = textColor,
                        fontSize = if (compact) 10.sp else 11.sp,
                        fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Normal
                    )
                    val measured = textMeasurer.measure(fieldLabel(field), style = labelStyle)
                    val textX = (slotCenterX - measured.size.width / 2f)
                        .coerceIn(0f, (size.width - measured.size.width).coerceAtLeast(0f))

                    drawLine(
                        color = dotColor.copy(alpha = if (highlightedField == null || isHighlighted) 0.65f else 0.2f),
                        start = Offset(fieldCenterX, barTop + barHeight + 2.dp.toPx()),
                        end = Offset(slotCenterX, labelY - 2.dp.toPx()),
                        strokeWidth = if (isHighlighted) 1.5.dp.toPx() else 1.dp.toPx()
                    )
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(textX, labelY)
                    )
                }

                if (progressMs != null) {
                    val playheadX = ((progressMs.toFloat() / totalMs) * size.width)
                        .coerceIn(0f, size.width)
                    drawLine(
                        color = playheadColor,
                        start = Offset(playheadX, 0f),
                        end = Offset(playheadX, barTop + barHeight + 6.dp.toPx()),
                        strokeWidth = 2.dp.toPx()
                    )
                    drawCircle(
                        color = playheadColor,
                        radius = 4.dp.toPx(),
                        center = Offset(playheadX, 4.dp.toPx())
                    )
                }
            }
        }
    }
}

private fun fieldColor(
    field: HapticField?,
    urgencyColor: Color,
    directionColor: Color,
    distanceColor: Color,
    confirmColor: Color
): Color = when (field) {
    HapticField.URGENCY -> urgencyColor
    HapticField.DIRECTION -> directionColor
    HapticField.DISTANCE -> distanceColor
    HapticField.CONFIRM -> confirmColor
    null -> Color.Gray
}

private fun fieldLabel(field: HapticField): String = when (field) {
    HapticField.URGENCY -> "Urgency"
    HapticField.DIRECTION -> "Direction"
    HapticField.DISTANCE -> "Distance"
    HapticField.CONFIRM -> "Confirm"
}
