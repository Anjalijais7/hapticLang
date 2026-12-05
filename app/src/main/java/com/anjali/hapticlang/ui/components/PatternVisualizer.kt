package com.anjali.hapticlang.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
import com.anjali.hapticlang.ui.theme.HapticInactiveTrack
import com.anjali.hapticlang.ui.theme.HapticLime
import com.anjali.hapticlang.ui.theme.HapticLimeBright
import com.anjali.hapticlang.ui.theme.HapticLimeDeep
import com.anjali.hapticlang.ui.theme.HapticSecondaryText
import com.anjali.hapticlang.ui.theme.HapticWhite

/**
 * Draws the HapticPattern timeline inside a nested dark card with lime pulse bars
 * and a white playhead, animating identically even on CapabilityTier.NONE devices.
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

    val totalMs = pattern.segments.sumOf { it.durationMs }.coerceAtLeast(1L)
    val progressMs = when (playbackState) {
        is PlaybackState.Idle -> null
        is PlaybackState.Playing -> playbackState.progressMs.coerceIn(0L, totalMs)
    }

    NestedCard(
        modifier = modifier,
        contentPadding = PaddingValues(if (compact) 12.dp else 16.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
        ) {
            if (!compact) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Pattern Timeline",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = HapticWhite
                    )
                    val statusText = if (progressMs != null) {
                        "$progressMs / $totalMs ms"
                    } else {
                        "$totalMs ms"
                    }
                    Text(
                        text = statusText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                        color = HapticSecondaryText
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 68.dp else 86.dp)
            ) {
                val barTop = if (compact) 4.dp.toPx() else 6.dp.toPx()
                val barHeight = if (compact) 26.dp.toPx() else 38.dp.toPx()
                val labelY = barTop + barHeight + if (compact) 12.dp.toPx() else 14.dp.toPx()
                val trackRadius = CornerRadius(barHeight / 2f, barHeight / 2f)
                val pulseRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())

                drawRoundRect(
                    color = HapticInactiveTrack.copy(alpha = 0.45f),
                    topLeft = Offset(0f, barTop),
                    size = Size(size.width, barHeight),
                    cornerRadius = trackRadius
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
                            color = HapticSecondaryText.copy(alpha = 0.45f),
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
                        val w = ((segment.durationMs.toFloat() / totalMs) * size.width)
                            .coerceAtLeast(3.dp.toPx())
                        val isDimmedByFocus = highlightedField != null && field != highlightedField

                        if (isDimmedByFocus) {
                            drawRoundRect(
                                color = HapticInactiveTrack,
                                topLeft = Offset(x, barTop),
                                size = Size(w, barHeight),
                                cornerRadius = pulseRadius
                            )
                        } else {
                            val alpha = when {
                                progressMs == null -> 0.95f
                                progressMs >= startMs -> 1f
                                else -> 0.42f
                            }
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        HapticLimeBright.copy(alpha = alpha),
                                        HapticLime.copy(alpha = alpha),
                                        HapticLimeDeep.copy(alpha = alpha)
                                    ),
                                    startY = barTop,
                                    endY = barTop + barHeight
                                ),
                                topLeft = Offset(x, barTop),
                                size = Size(w, barHeight),
                                cornerRadius = pulseRadius
                            )

                            if (highlightedField != null) {
                                drawRoundRect(
                                    color = HapticWhite.copy(alpha = 0.55f),
                                    topLeft = Offset(x, barTop),
                                    size = Size(w, barHeight),
                                    cornerRadius = pulseRadius,
                                    style = Stroke(width = 1.dp.toPx())
                                )
                            }
                        }
                    }

                    cursorMs = endMs
                }

                // Draw field labels underneath (>= 12.sp)
                val fields = firstPlayFieldSpans.keys.toList()
                val slotWidth = if (fields.isNotEmpty()) size.width / fields.size else size.width

                fields.forEachIndexed { index, field ->
                    val span = firstPlayFieldSpans.getValue(field)
                    val fieldCenterX = ((span.first + span.second) / 2f / totalMs) * size.width
                    val slotCenterX = (index + 0.5f) * slotWidth
                    val isHighlighted = highlightedField == null || highlightedField == field
                    val textColor = when {
                        highlightedField == null -> HapticSecondaryText
                        isHighlighted -> HapticLime
                        else -> HapticSecondaryText.copy(alpha = 0.55f)
                    }
                    val labelStyle = TextStyle(
                        color = textColor,
                        fontSize = 12.sp,
                        fontWeight = if (highlightedField == field) FontWeight.SemiBold else FontWeight.Normal
                    )
                    val measured = textMeasurer.measure(fieldLabel(field), style = labelStyle)
                    val textX = (slotCenterX - measured.size.width / 2f)
                        .coerceIn(0f, (size.width - measured.size.width).coerceAtLeast(0f))

                    drawLine(
                        color = if (highlightedField == field) {
                            HapticLime.copy(alpha = 0.8f)
                        } else {
                            HapticSecondaryText.copy(alpha = if (isHighlighted) 0.45f else 0.2f)
                        },
                        start = Offset(fieldCenterX, barTop + barHeight + 2.dp.toPx()),
                        end = Offset(slotCenterX, labelY - 2.dp.toPx()),
                        strokeWidth = if (highlightedField == field) 1.5.dp.toPx() else 1.dp.toPx()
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
                        color = HapticWhite,
                        start = Offset(playheadX, 0f),
                        end = Offset(playheadX, barTop + barHeight + 6.dp.toPx()),
                        strokeWidth = 2.dp.toPx()
                    )
                    drawCircle(
                        color = HapticWhite,
                        radius = 4.dp.toPx(),
                        center = Offset(playheadX, 4.dp.toPx())
                    )
                }
            }
        }
    }
}

private fun fieldLabel(field: HapticField): String = when (field) {
    HapticField.URGENCY -> "Urgency"
    HapticField.DIRECTION -> "Direction"
    HapticField.DISTANCE -> "Distance"
    HapticField.CONFIRM -> "Confirm"
}
