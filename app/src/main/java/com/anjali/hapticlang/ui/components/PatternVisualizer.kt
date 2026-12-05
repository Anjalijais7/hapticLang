package com.anjali.hapticlang.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.anjali.hapticlang.ui.theme.DarkFieldColors
import com.anjali.hapticlang.ui.theme.HapticFieldColors
import com.anjali.hapticlang.ui.theme.HapticTheme

private val HeroDarkPanelBg = Color(0xFF131C26)
private val HeroDarkTrack = Color(0xFF263340)
private val HeroDarkBorder = Color(0xFF334454)
private val HeroDarkTitle = Color(0xFFEAF0F5)
private val HeroDarkMuted = Color(0xFFB4C2CE)

/**
 * Draws the HapticPattern timeline purely from segment durations and field labels,
 * using consistent per-field theme colors and animating identically on CapabilityTier.NONE.
 */
@Composable
fun PatternVisualizer(
    pattern: HapticPattern,
    playbackState: PlaybackState,
    modifier: Modifier = Modifier,
    highlightedField: HapticField? = null,
    compact: Boolean = false,
    heroDark: Boolean = false
) {
    val textMeasurer = rememberTextMeasurer()
    val fieldColors = if (heroDark) DarkFieldColors else HapticTheme.fieldColors

    val containerColor = if (heroDark) HeroDarkPanelBg else MaterialTheme.colorScheme.surfaceContainerLow
    val borderColor = if (heroDark) HeroDarkBorder else MaterialTheme.colorScheme.outlineVariant
    val trackColor = if (heroDark) HeroDarkTrack else MaterialTheme.colorScheme.surfaceVariant
    val playheadColor = if (heroDark) Color.White else MaterialTheme.colorScheme.onSurface
    val titleColor = if (heroDark) HeroDarkTitle else MaterialTheme.colorScheme.onSurface
    val labelColor = if (heroDark) HeroDarkMuted else MaterialTheme.colorScheme.onSurfaceVariant

    val totalMs = pattern.segments.sumOf { it.durationMs }.coerceAtLeast(1L)
    val progressMs = when (playbackState) {
        is PlaybackState.Idle -> null
        is PlaybackState.Playing -> playbackState.progressMs.coerceIn(0L, totalMs)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = if (heroDark) MaterialTheme.shapes.large else MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(if (compact) 10.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
        ) {
            if (!compact) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Pattern Timeline",
                        style = MaterialTheme.typography.titleSmall,
                        color = titleColor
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
                    .height(if (compact) 70.dp else 96.dp)
            ) {
                val barTop = if (compact) 4.dp.toPx() else 8.dp.toPx()
                val barHeight = if (compact) 28.dp.toPx() else 42.dp.toPx()
                val labelY = barTop + barHeight + if (compact) 11.dp.toPx() else 16.dp.toPx()
                val cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())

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
                            color = labelColor.copy(alpha = 0.45f),
                            start = Offset(dividerX, barTop),
                            end = Offset(dividerX, barTop + barHeight),
                            strokeWidth = 1.5.dp.toPx()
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
                        val w = ((segment.durationMs.toFloat() / totalMs) * size.width).coerceAtLeast(3f)
                        val baseColor = barColor(field, fieldColors)
                        val isDimmedByFocus = highlightedField != null && field != highlightedField
                        val alpha = when {
                            isDimmedByFocus -> 0.25f
                            progressMs == null -> 0.94f
                            progressMs >= startMs -> 1f
                            else -> 0.42f
                        }

                        drawRoundRect(
                            color = baseColor.copy(alpha = alpha),
                            topLeft = Offset(x, barTop),
                            size = Size(w, barHeight),
                            cornerRadius = cornerRadius
                        )

                        if (highlightedField != null && field == highlightedField) {
                            drawRoundRect(
                                color = playheadColor.copy(alpha = 0.7f),
                                topLeft = Offset(x, barTop),
                                size = Size(w, barHeight),
                                cornerRadius = cornerRadius,
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                        }
                    }

                    cursorMs = endMs
                }

                // Draw field labels underneath (always paired with text labels)
                val fields = firstPlayFieldSpans.keys.toList()
                val slotWidth = if (fields.isNotEmpty()) size.width / fields.size else size.width

                fields.forEachIndexed { index, field ->
                    val span = firstPlayFieldSpans.getValue(field)
                    val fieldCenterX = ((span.first + span.second) / 2f / totalMs) * size.width
                    val slotCenterX = (index + 0.5f) * slotWidth
                    val isHighlighted = highlightedField == field
                    val dotColor = fieldColors.forField(field).accent
                    val textColor = when {
                        highlightedField == null -> dotColor
                        isHighlighted -> dotColor
                        else -> labelColor.copy(alpha = 0.5f)
                    }
                    val labelStyle = TextStyle(
                        color = textColor,
                        fontSize = if (compact) 10.sp else 11.sp,
                        fontWeight = if (highlightedField == null || isHighlighted) FontWeight.SemiBold else FontWeight.Normal
                    )
                    val measured = textMeasurer.measure(field.displayName(), style = labelStyle)
                    val textX = (slotCenterX - measured.size.width / 2f)
                        .coerceIn(0f, (size.width - measured.size.width).coerceAtLeast(0f))

                    drawLine(
                        color = dotColor.copy(alpha = if (highlightedField == null || isHighlighted) 0.75f else 0.25f),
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
                        strokeWidth = 2.5.dp.toPx()
                    )
                    drawCircle(
                        color = playheadColor,
                        radius = 4.5.dp.toPx(),
                        center = Offset(playheadX, 4.5.dp.toPx())
                    )
                }
            }
        }
    }
}

private fun barColor(field: HapticField?, fieldColors: HapticFieldColors): Color =
    field?.let { fieldColors.forField(it).accent } ?: Color.Gray
