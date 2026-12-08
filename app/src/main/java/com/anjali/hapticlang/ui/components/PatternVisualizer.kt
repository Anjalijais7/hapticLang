package com.anjali.hapticlang.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.HapticField
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.HapticPattern
import com.anjali.hapticlang.domain.model.Segment
import com.anjali.hapticlang.domain.model.SegmentType
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.ui.PlaybackState
import com.anjali.hapticlang.ui.theme.HapticInactiveTrack
import com.anjali.hapticlang.ui.theme.HapticLime
import com.anjali.hapticlang.ui.theme.HapticLimeBright
import com.anjali.hapticlang.ui.theme.HapticLimeDeep
import com.anjali.hapticlang.ui.theme.HapticNestedSurface
import com.anjali.hapticlang.ui.theme.HapticPillDark
import com.anjali.hapticlang.ui.theme.HapticSecondaryText
import com.anjali.hapticlang.ui.theme.HapticWhite
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private data class FieldBand(
    val field: HapticField,
    val startMs: Long,
    val endMs: Long,
    val bandIndex: Int,
)

private class FieldBandBuilder(
    val field: HapticField,
    val startMs: Long,
    var endMs: Long
)

private data class PulseBar(
    val startMs: Long,
    val endMs: Long,
    val field: HapticField?
)

private data class PlaySlice(
    val playIndex: Int,
    val bands: List<FieldBand>,
    val pulses: List<PulseBar>
)

private data class RepeatDivider(
    val midMs: Float
)

private data class TimelineModel(
    val totalMs: Long,
    val plays: List<PlaySlice>,
    val repeatDividers: List<RepeatDivider>
) {
    val firstPlayBands: List<FieldBand>
        get() = plays.firstOrNull()?.bands.orEmpty()

    val hasFieldLabels: Boolean
        get() = firstPlayBands.isNotEmpty()

    val hasConfirmField: Boolean
        get() = firstPlayBands.any { band -> band.field == HapticField.CONFIRM }
}

private data class MeasuredLabelItem(
    val band: FieldBand,
    val bandStartX: Float,
    val bandEndX: Float,
    val bandCenterX: Float,
    val nameLayout: TextLayoutResult,
    val valueLayout: TextLayoutResult,
    val blockWidth: Float,
    val blockHeight: Float,
    val blockLeftX: Float,
    var row: Int = 0
)

private data class LabelLayoutPlan(
    val items: List<MeasuredLabelItem>,
    val rowTopOffsets: List<Float>,
    val totalHeightPx: Float
)

/**
 * Draws the HapticPattern timeline inside a nested dark card with shaded field bands,
 * lime pulse bars, field brackets/labels, repeat dividers, and a white playhead,
 * animating identically even on CapabilityTier.NONE devices.
 */
@Composable
fun PatternVisualizer(
    pattern: HapticPattern,
    playbackState: PlaybackState,
    modifier: Modifier = Modifier,
    highlightedField: HapticField? = null,
    compact: Boolean = false,
    message: HapticMessage? = null,
    patternLabel: String? = null
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val timeline = remember(pattern) { buildTimelineModel(pattern) }
    val totalMs = timeline.totalMs
    val progressMs = when (playbackState) {
        is PlaybackState.Idle -> null
        is PlaybackState.Playing -> playbackState.progressMs.coerceIn(0L, totalMs)
    }

    var tappedField by remember { mutableStateOf<HapticField?>(null) }
    LaunchedEffect(pattern) {
        tappedField = null
    }
    LaunchedEffect(tappedField) {
        if (tappedField != null) {
            delay(1800)
            tappedField = null
        }
    }

    val fieldValues = remember(pattern, message) {
        resolveFieldValues(pattern, message)
    }

    NestedCard(
        modifier = modifier,
        contentPadding = PaddingValues(if (compact) 12.dp else 16.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
        ) {
            if (!compact) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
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

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val canvasWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)

                val topPillSpacePx = with(density) { if (compact) 18.dp.toPx() else 20.dp.toPx() }
                val bandTopPx = topPillSpacePx + with(density) { 2.dp.toPx() }
                val barVerticalPaddingPx = with(density) { if (compact) 4.dp.toPx() else 5.dp.toPx() }
                val barHeightPx = with(density) { if (compact) 22.dp.toPx() else 30.dp.toPx() }
                val bandHeightPx = barHeightPx + (barVerticalPaddingPx * 2f)
                val bandBottomPx = bandTopPx + bandHeightPx
                val barTopPx = bandTopPx + barVerticalPaddingPx

                val bracketTopPx = bandBottomPx + with(density) { 3.dp.toPx() }
                val bracketDepthPx = with(density) { 4.dp.toPx() }
                val bracketBottomPx = bracketTopPx + bracketDepthPx
                val labelsTopPx = (if (timeline.hasFieldLabels) bracketBottomPx else bandBottomPx) +
                    with(density) { 4.dp.toPx() }

                val labelPlan = if (timeline.hasFieldLabels) {
                    computeFieldLabelPlan(
                        bands = timeline.firstPlayBands,
                        totalMs = totalMs,
                        canvasWidthPx = canvasWidthPx,
                        compact = compact,
                        highlightedField = highlightedField,
                        tappedField = tappedField,
                        fieldValues = fieldValues,
                        textMeasurer = textMeasurer,
                        density = density
                    )
                } else {
                    null
                }

                val phraseLayout = if (!timeline.hasFieldLabels) {
                    measurePhraseLabel(
                        label = patternLabel?.takeIf { it.isNotBlank() } ?: "Pattern",
                        maxWidthPx = canvasWidthPx,
                        compact = compact,
                        textMeasurer = textMeasurer
                    )
                } else {
                    null
                }

                val labelsHeightPx = when {
                    labelPlan != null -> labelPlan.totalHeightPx
                    phraseLayout != null -> phraseLayout.size.height.toFloat()
                    else -> 0f
                }

                val canvasHeightDp = with(density) {
                    (labelsTopPx + labelsHeightPx + 2.dp.toPx()).toDp()
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(canvasHeightDp)
                        .pointerInput(timeline, canvasWidthPx, bandTopPx, bracketBottomPx) {
                            if (!timeline.hasFieldLabels) return@pointerInput
                            detectTapGestures { offset ->
                                val tapMs = ((offset.x / canvasWidthPx) * totalMs).toLong()
                                val hitBand = timeline.plays.asSequence()
                                    .flatMap { it.bands.asSequence() }
                                    .firstOrNull { tapMs in it.startMs..it.endMs }
                                tappedField = if (hitBand != null && offset.y in 0f..(bracketBottomPx + labelsHeightPx)) {
                                    if (tappedField == hitBand.field) null else hitBand.field
                                } else {
                                    null
                                }
                            }
                        }
                ) {
                    val pulseRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    val bandCornerRadiusPx = 8.dp.toPx()
                    val insetPx = 0.75.dp.toPx()

                    if (!timeline.hasFieldLabels) {
                        // Phrase / unlabelled pattern: keep clean dark track without field bands
                        drawRoundRect(
                            color = HapticInactiveTrack.copy(alpha = 0.45f),
                            topLeft = Offset(0f, barTopPx),
                            size = Size(size.width, barHeightPx),
                            cornerRadius = CornerRadius(barHeightPx / 2f, barHeightPx / 2f)
                        )
                    }

                    // 1. Shaded field bands behind bars (for all plays; repeated play at 55% opacity)
                    for (play in timeline.plays) {
                        val playAlpha = if (play.playIndex == 0) 1f else 0.55f

                        for (band in play.bands) {
                            val rawStartX = (band.startMs.toFloat() / totalMs) * size.width
                            val rawEndX = (band.endMs.toFloat() / totalMs) * size.width
                            val rawW = (rawEndX - rawStartX).coerceAtLeast(1f)
                            val appliedInset = if (rawW > 4.dp.toPx()) insetPx else 0f
                            val drawStartX = rawStartX + appliedInset
                            val drawW = (rawW - appliedInset * 2f).coerceAtLeast(1f)
                            val cornerR = min(bandCornerRadiusPx, drawW / 2f)

                            val isEven = band.bandIndex % 2 == 0
                            val isTapped = tappedField == band.field
                            val isFocused = highlightedField == band.field
                            val isDimmedByFocus = highlightedField != null && !isFocused && !isTapped

                            val fillColor = when {
                                isTapped -> HapticLime.copy(alpha = 0.22f * playAlpha)
                                isFocused -> HapticLime.copy(alpha = 0.16f * playAlpha)
                                isDimmedByFocus -> {
                                    if (isEven) HapticLime.copy(alpha = 0.04f * playAlpha)
                                    else HapticWhite.copy(alpha = 0.025f * playAlpha)
                                }
                                isEven -> HapticLime.copy(alpha = 0.10f * playAlpha)
                                else -> HapticWhite.copy(alpha = 0.06f * playAlpha)
                            }

                            drawRoundRect(
                                color = fillColor,
                                topLeft = Offset(drawStartX, bandTopPx),
                                size = Size(drawW, bandHeightPx),
                                cornerRadius = CornerRadius(cornerR, cornerR)
                            )

                            val borderColor = when {
                                isTapped -> HapticLime.copy(alpha = 0.80f * playAlpha)
                                isFocused -> HapticLime.copy(alpha = 0.35f * playAlpha)
                                isDimmedByFocus -> Color.Transparent
                                isEven -> HapticLime.copy(alpha = 0.14f * playAlpha)
                                else -> HapticWhite.copy(alpha = 0.09f * playAlpha)
                            }
                            if (borderColor.alpha > 0f) {
                                drawRoundRect(
                                    color = borderColor,
                                    topLeft = Offset(drawStartX, bandTopPx),
                                    size = Size(drawW, bandHeightPx),
                                    cornerRadius = CornerRadius(cornerR, cornerR),
                                    style = Stroke(width = if (isTapped) 1.25.dp.toPx() else 0.75.dp.toPx())
                                )
                            }
                        }
                    }

                    // 2. Pulse bars on top of bands
                    for (play in timeline.plays) {
                        val playAlpha = if (play.playIndex == 0) 1f else 0.55f

                        for (pulse in play.pulses) {
                            val x = (pulse.startMs.toFloat() / totalMs) * size.width
                            val w = ((pulse.endMs - pulse.startMs).toFloat() / totalMs * size.width)
                                .coerceAtLeast(3.dp.toPx())
                            val isDimmedByFocus = highlightedField != null &&
                                pulse.field != highlightedField &&
                                tappedField != pulse.field

                            if (isDimmedByFocus) {
                                drawRoundRect(
                                    color = HapticInactiveTrack.copy(alpha = 0.6f * playAlpha),
                                    topLeft = Offset(x, barTopPx),
                                    size = Size(w, barHeightPx),
                                    cornerRadius = pulseRadius
                                )
                            } else {
                                val playbackAlpha = when {
                                    progressMs == null -> 0.95f
                                    progressMs >= pulse.startMs -> 1f
                                    else -> 0.42f
                                }
                                val barAlpha = playbackAlpha * playAlpha
                                drawRoundRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            HapticLimeBright.copy(alpha = barAlpha),
                                            HapticLime.copy(alpha = barAlpha),
                                            HapticLimeDeep.copy(alpha = barAlpha)
                                        ),
                                        startY = barTopPx,
                                        endY = barTopPx + barHeightPx
                                    ),
                                    topLeft = Offset(x, barTopPx),
                                    size = Size(w, barHeightPx),
                                    cornerRadius = pulseRadius
                                )

                                if (highlightedField != null || tappedField == pulse.field) {
                                    drawRoundRect(
                                        color = HapticWhite.copy(alpha = 0.55f * playAlpha),
                                        topLeft = Offset(x, barTopPx),
                                        size = Size(w, barHeightPx),
                                        cornerRadius = pulseRadius,
                                        style = Stroke(width = 1.dp.toPx())
                                    )
                                }
                            }
                        }
                    }

                    // 3. Optional tapped band duration pill & repeat dividers in top strip
                    val tappedBand = if (tappedField != null) {
                        timeline.firstPlayBands.firstOrNull { it.field == tappedField }
                    } else {
                        null
                    }
                    var tappedPillRange: ClosedFloatingPointRange<Float>? = null

                    if (tappedBand != null) {
                        val durationMs = tappedBand.endMs - tappedBand.startMs
                        val label = "${fieldLabel(tappedBand.field)} · $durationMs ms"
                        val pillLayout = textMeasurer.measure(
                            label,
                            style = TextStyle(
                                color = HapticLime,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        val padH = 7.dp.toPx()
                        val padV = 2.dp.toPx()
                        val pillW = pillLayout.size.width + padH * 2f
                        val pillH = pillLayout.size.height + padV * 2f
                        val centerX = ((tappedBand.startMs + tappedBand.endMs) / 2f / totalMs) * size.width
                        val pillX = (centerX - pillW / 2f)
                            .coerceIn(0f, (size.width - pillW).coerceAtLeast(0f))
                        val pillY = (bandTopPx - pillH - 4.dp.toPx()).coerceAtLeast(0f)
                        tappedPillRange = pillX..(pillX + pillW)

                        drawRoundRect(
                            color = HapticNestedSurface,
                            topLeft = Offset(pillX, pillY),
                            size = Size(pillW, pillH),
                            cornerRadius = CornerRadius(pillH / 2f, pillH / 2f)
                        )
                        drawRoundRect(
                            color = HapticLime.copy(alpha = 0.75f),
                            topLeft = Offset(pillX, pillY),
                            size = Size(pillW, pillH),
                            cornerRadius = CornerRadius(pillH / 2f, pillH / 2f),
                            style = Stroke(width = 1.dp.toPx())
                        )
                        drawText(
                            textLayoutResult = pillLayout,
                            topLeft = Offset(pillX + padH, pillY + padV)
                        )
                    }

                    // Repeat dividers & "Repeat" pill above divider
                    val dashEffect = PathEffect.dashPathEffect(
                        floatArrayOf(4.dp.toPx(), 3.dp.toPx()),
                        0f
                    )
                    val repeatPillStyle = TextStyle(
                        color = HapticWhite.copy(alpha = 0.82f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                    for (divider in timeline.repeatDividers) {
                        val dividerX = (divider.midMs / totalMs) * size.width
                        val pillTextLayout = textMeasurer.measure("Repeat", style = repeatPillStyle)
                        val pillPadH = 7.dp.toPx()
                        val pillPadV = 2.dp.toPx()
                        val pillW = pillTextLayout.size.width + pillPadH * 2f
                        val pillH = pillTextLayout.size.height + pillPadV * 2f
                        val pillX = (dividerX - pillW / 2f)
                            .coerceIn(0f, (size.width - pillW).coerceAtLeast(0f))
                        val pillY = (bandTopPx - pillH - 4.dp.toPx()).coerceAtLeast(0f)

                        val overlapsTappedPill = tappedPillRange != null &&
                            pillX < tappedPillRange.endInclusive + 4.dp.toPx() &&
                            pillX + pillW + 4.dp.toPx() > tappedPillRange.start

                        drawLine(
                            color = HapticSecondaryText.copy(alpha = 0.6f),
                            start = Offset(
                                dividerX,
                                if (overlapsTappedPill) bandTopPx else pillY + pillH + 1.dp.toPx()
                            ),
                            end = Offset(dividerX, bandBottomPx),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dashEffect
                        )

                        if (!overlapsTappedPill) {
                            drawRoundRect(
                                color = HapticPillDark,
                                topLeft = Offset(pillX, pillY),
                                size = Size(pillW, pillH),
                                cornerRadius = CornerRadius(pillH / 2f, pillH / 2f)
                            )
                            drawRoundRect(
                                color = HapticSecondaryText.copy(alpha = 0.35f),
                                topLeft = Offset(pillX, pillY),
                                size = Size(pillW, pillH),
                                cornerRadius = CornerRadius(pillH / 2f, pillH / 2f),
                                style = Stroke(width = 0.75.dp.toPx())
                            )
                            drawText(
                                textLayoutResult = pillTextLayout,
                                topLeft = Offset(pillX + pillPadH, pillY + pillPadV)
                            )
                        }
                    }

                    // 5. Brackets & labels directly under first play's bands (or centered phrase label)
                    if (labelPlan != null) {
                        for (item in labelPlan.items) {
                            val rawW = item.bandEndX - item.bandStartX
                            val appliedInset = if (rawW > 4.dp.toPx()) insetPx else 0f
                            val x0 = item.bandStartX + appliedInset
                            val x1 = item.bandEndX - appliedInset
                            val w = (x1 - x0).coerceAtLeast(0f)
                            val isEven = item.band.bandIndex % 2 == 0
                            val isFocused = highlightedField == item.band.field || tappedField == item.band.field
                            val isDimmed = highlightedField != null && !isFocused

                            val bracketColor = when {
                                isFocused -> HapticLime.copy(alpha = 0.9f)
                                isDimmed -> HapticSecondaryText.copy(alpha = 0.25f)
                                isEven -> HapticLime.copy(alpha = 0.50f)
                                else -> HapticWhite.copy(alpha = 0.35f)
                            }
                            val bracketStroke = if (isFocused) 1.4.dp.toPx() else 1.1.dp.toPx()

                            if (w >= 4.dp.toPx()) {
                                val r = min(3.dp.toPx(), min(w / 2f, bracketDepthPx))
                                val bracketPath = Path().apply {
                                    moveTo(x0, bracketTopPx)
                                    lineTo(x0, bracketBottomPx - r)
                                    quadraticTo(x0, bracketBottomPx, x0 + r, bracketBottomPx)
                                    lineTo(x1 - r, bracketBottomPx)
                                    quadraticTo(x1, bracketBottomPx, x1, bracketBottomPx - r)
                                    lineTo(x1, bracketTopPx)
                                }
                                drawPath(
                                    path = bracketPath,
                                    color = bracketColor,
                                    style = Stroke(
                                        width = bracketStroke,
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            } else {
                                drawLine(
                                    color = bracketColor,
                                    start = Offset(item.bandCenterX, bracketTopPx),
                                    end = Offset(item.bandCenterX, bracketBottomPx),
                                    strokeWidth = bracketStroke,
                                    cap = StrokeCap.Round
                                )
                            }

                            val labelTopY = labelsTopPx + labelPlan.rowTopOffsets[item.row]

                            // Straight vertical hairline only for staggered rows, if clear of upper-row labels
                            if (item.row > 0) {
                                val dropX = item.bandCenterX.coerceIn(
                                    item.blockLeftX + 2.dp.toPx(),
                                    (item.blockLeftX + item.blockWidth - 2.dp.toPx())
                                        .coerceAtLeast(item.blockLeftX)
                                )
                                val blockedByUpperRow = labelPlan.items.any { other ->
                                    other.row < item.row &&
                                        dropX in (other.blockLeftX - 2.dp.toPx())..(other.blockLeftX + other.blockWidth + 2.dp.toPx())
                                }
                                if (!blockedByUpperRow) {
                                    drawLine(
                                        color = bracketColor.copy(alpha = bracketColor.alpha * 0.65f),
                                        start = Offset(dropX, bracketBottomPx + 1.dp.toPx()),
                                        end = Offset(dropX, labelTopY - 2.dp.toPx()),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                }
                            }

                            val nameX = item.blockLeftX + (item.blockWidth - item.nameLayout.size.width) / 2f
                            val valueX = item.blockLeftX + (item.blockWidth - item.valueLayout.size.width) / 2f
                            val valueY = labelTopY + item.nameLayout.size.height + 1.dp.toPx()

                            drawText(
                                textLayoutResult = item.nameLayout,
                                topLeft = Offset(nameX, labelTopY)
                            )
                            drawText(
                                textLayoutResult = item.valueLayout,
                                topLeft = Offset(valueX, valueY)
                            )
                        }
                    } else if (phraseLayout != null) {
                        val textX = ((size.width - phraseLayout.size.width) / 2f)
                            .coerceIn(0f, (size.width - phraseLayout.size.width).coerceAtLeast(0f))
                        drawText(
                            textLayoutResult = phraseLayout,
                            topLeft = Offset(textX, labelsTopPx)
                        )
                    }

                    // 6. Moving playhead drawn last, above bands and bars
                    if (progressMs != null) {
                        val playheadX = ((progressMs.toFloat() / totalMs) * size.width)
                            .coerceIn(0f, size.width)
                        val playheadTop = (bandTopPx - 6.dp.toPx()).coerceAtLeast(0f)
                        drawLine(
                            color = HapticWhite,
                            start = Offset(playheadX, playheadTop),
                            end = Offset(playheadX, bandBottomPx + 4.dp.toPx()),
                            strokeWidth = 2.dp.toPx()
                        )
                        drawCircle(
                            color = HapticWhite,
                            radius = 4.dp.toPx(),
                            center = Offset(playheadX, playheadTop + 2.dp.toPx())
                        )
                    }
                }
            }

            if (timeline.hasFieldLabels && !timeline.hasConfirmField) {
                val isConfirmDimmed = highlightedField != null &&
                    highlightedField != HapticField.CONFIRM
                val confirmColor = if (isConfirmDimmed) {
                    HapticSecondaryText.copy(alpha = 0.45f)
                } else {
                    HapticSecondaryText
                }
                val noneColor = if (isConfirmDimmed) {
                    HapticLime.copy(alpha = 0.45f)
                } else {
                    HapticLime.copy(alpha = 0.90f)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = confirmColor, fontWeight = FontWeight.Medium)) {
                                append("Confirm: ")
                            }
                            withStyle(SpanStyle(color = noneColor, fontWeight = FontWeight.Medium)) {
                                append("None")
                            }
                        },
                        fontSize = 10.sp,
                        lineHeight = 12.sp
                    )
                }
            }
        }
    }
}

private fun buildTimelineModel(pattern: HapticPattern): TimelineModel {
    val totalMs = pattern.segments.sumOf { it.durationMs }.coerceAtLeast(1L)
    var cursorMs = 0L
    var currentPlayIndex = 0
    var currentBands = mutableListOf<FieldBandBuilder>()
    var currentPulses = mutableListOf<PulseBar>()
    val plays = mutableListOf<PlaySlice>()
    val repeatDividers = mutableListOf<RepeatDivider>()

    fun flushPlay() {
        if (currentBands.isNotEmpty() || currentPulses.isNotEmpty()) {
            plays.add(
                PlaySlice(
                    playIndex = currentPlayIndex,
                    bands = currentBands.mapIndexed { idx, builder ->
                        FieldBand(
                            field = builder.field,
                            startMs = builder.startMs,
                            endMs = builder.endMs,
                            bandIndex = idx
                        )
                    },
                    pulses = currentPulses.toList()
                )
            )
        }
        currentBands = mutableListOf()
        currentPulses = mutableListOf()
    }

    for (segment in pattern.segments) {
        val startMs = cursorMs
        val endMs = startMs + segment.durationMs

        when (segment.type) {
            SegmentType.REPEAT_GAP -> {
                flushPlay()
                currentPlayIndex++
                repeatDividers.add(
                    RepeatDivider(midMs = startMs + segment.durationMs / 2f)
                )
            }
            SegmentType.FIELD_GAP -> {
                currentBands.lastOrNull()?.endMs = endMs
            }
            SegmentType.PULSE, SegmentType.GAP -> {
                val field = segment.field
                if (field != null) {
                    val lastBand = currentBands.lastOrNull()
                    if (lastBand != null && lastBand.field == field) {
                        lastBand.endMs = endMs
                    } else {
                        currentBands.add(FieldBandBuilder(field, startMs, endMs))
                    }
                }
                if (segment.type == SegmentType.PULSE) {
                    currentPulses.add(PulseBar(startMs = startMs, endMs = endMs, field = field))
                }
            }
        }

        cursorMs = endMs
    }
    flushPlay()

    return TimelineModel(
        totalMs = totalMs,
        plays = plays,
        repeatDividers = repeatDividers
    )
}

private fun computeFieldLabelPlan(
    bands: List<FieldBand>,
    totalMs: Long,
    canvasWidthPx: Float,
    compact: Boolean,
    highlightedField: HapticField?,
    tappedField: HapticField?,
    fieldValues: Map<HapticField, String>,
    textMeasurer: TextMeasurer,
    density: Density
): LabelLayoutPlan {
    val nameBaseSp = if (compact) 11f else 12f
    val valueBaseSp = if (compact) 10f else 10.5f
    val minHorizontalGap = with(density) { 6.dp.toPx() }
    val innerLineGap = with(density) { 1.dp.toPx() }
    val rowGap = with(density) { 6.dp.toPx() }
    val fitMargin = with(density) { 2.dp.toPx() }

    val measuredItems = bands.map { band ->
        val bandStartX = (band.startMs.toFloat() / totalMs) * canvasWidthPx
        val bandEndX = (band.endMs.toFloat() / totalMs) * canvasWidthPx
        val bandWidth = (bandEndX - bandStartX).coerceAtLeast(0f)
        val bandCenterX = (bandStartX + bandEndX) / 2f

        val isFocused = highlightedField == band.field || tappedField == band.field
        val isDimmed = highlightedField != null && !isFocused

        val nameColor = when {
            isFocused -> HapticLime
            isDimmed -> HapticSecondaryText.copy(alpha = 0.55f)
            else -> HapticWhite.copy(alpha = 0.90f)
        }
        val valueColor = if (isDimmed) HapticLime.copy(alpha = 0.45f) else HapticLime
        val nameWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Medium

        val fullName = fieldLabel(band.field)
        val shortName = fieldShortLabel(band.field)
        val rawValue = fieldValues[band.field].orEmpty()
        val twoLineValue = rawValue.toTwoLineLabelOrNull()

        val fitLimit = (bandWidth - fitMargin).coerceAtLeast(0f)

        data class Candidate(
            val name: String,
            val nameSp: Float,
            val value: String,
            val valueSp: Float
        )

        val candidates = buildList {
            add(Candidate(fullName, nameBaseSp, rawValue, valueBaseSp))
            if (nameBaseSp > 11f) {
                add(Candidate(fullName, 11f, rawValue, 10f))
            }
            add(Candidate(fullName, 10f, rawValue, 10f))
            if (twoLineValue != null) {
                add(Candidate(fullName, 10f, twoLineValue, 10f))
            }
            add(Candidate(shortName, min(nameBaseSp, 11f), rawValue, 10f))
            add(Candidate(shortName, 10f, rawValue, 10f))
            if (twoLineValue != null) {
                add(Candidate(shortName, 10f, twoLineValue, 10f))
            }
        }

        val maxConstraintWidth = canvasWidthPx.roundToInt().coerceAtLeast(1)
        var chosenNameLayout: TextLayoutResult? = null
        var chosenValueLayout: TextLayoutResult? = null

        for (candidate in candidates) {
            val nLayout = textMeasurer.measure(
                text = candidate.name,
                style = TextStyle(
                    color = nameColor,
                    fontSize = candidate.nameSp.sp,
                    fontWeight = nameWeight,
                    textAlign = TextAlign.Center
                ),
                maxLines = 1,
                constraints = Constraints(maxWidth = maxConstraintWidth)
            )
            val vLayout = if (candidate.value.isNotEmpty()) {
                textMeasurer.measure(
                    text = candidate.value,
                    style = TextStyle(
                        color = valueColor,
                        fontSize = candidate.valueSp.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        lineHeight = (candidate.valueSp + 1.5f).sp
                    ),
                    maxLines = 2,
                    constraints = Constraints(maxWidth = maxConstraintWidth)
                )
            } else {
                textMeasurer.measure(
                    text = "",
                    style = TextStyle(fontSize = 10.sp)
                )
            }

            val neededW = max(nLayout.size.width, vLayout.size.width).toFloat()
            chosenNameLayout = nLayout
            chosenValueLayout = vLayout
            if (neededW <= fitLimit) {
                break
            }
        }

        val finalName = chosenNameLayout!!
        val finalValue = chosenValueLayout!!
        val blockWidth = max(finalName.size.width, finalValue.size.width).toFloat()
        val blockHeight = finalName.size.height +
            (if (rawValue.isNotEmpty()) innerLineGap + finalValue.size.height else 0f)
        val blockLeftX = (bandCenterX - blockWidth / 2f)
            .coerceIn(0f, (canvasWidthPx - blockWidth).coerceAtLeast(0f))

        MeasuredLabelItem(
            band = band,
            bandStartX = bandStartX,
            bandEndX = bandEndX,
            bandCenterX = bandCenterX,
            nameLayout = finalName,
            valueLayout = finalValue,
            blockWidth = blockWidth,
            blockHeight = blockHeight,
            blockLeftX = blockLeftX
        )
    }

    val rowIntervals = mutableListOf<MutableList<Pair<Float, Float>>>()
    for (item in measuredItems) {
        val left = item.blockLeftX
        val right = left + item.blockWidth
        var rowIdx = 0
        while (true) {
            if (rowIdx >= rowIntervals.size) {
                rowIntervals.add(mutableListOf())
            }
            val intervals = rowIntervals[rowIdx]
            val overlaps = intervals.any { (rLeft, rRight) ->
                left < rRight + minHorizontalGap && right + minHorizontalGap > rLeft
            }
            if (!overlaps) {
                intervals.add(left to right)
                item.row = rowIdx
                break
            }
            rowIdx++
        }
    }

    val rowCount = (measuredItems.maxOfOrNull { it.row } ?: -1) + 1
    val rowHeights = FloatArray(rowCount)
    for (item in measuredItems) {
        rowHeights[item.row] = max(rowHeights[item.row], item.blockHeight)
    }

    val rowTopOffsets = ArrayList<Float>(rowCount)
    var yCursor = 0f
    for (r in 0 until rowCount) {
        rowTopOffsets.add(yCursor)
        yCursor += rowHeights[r]
        if (r < rowCount - 1) {
            yCursor += rowGap
        }
    }

    return LabelLayoutPlan(
        items = measuredItems,
        rowTopOffsets = rowTopOffsets,
        totalHeightPx = yCursor
    )
}

private fun measurePhraseLabel(
    label: String,
    maxWidthPx: Float,
    compact: Boolean,
    textMeasurer: TextMeasurer
): TextLayoutResult {
    val maxWidthInt = maxWidthPx.roundToInt().coerceAtLeast(1)
    val startSp = if (compact) 11f else 12f
    val sizes = if (startSp > 11f) listOf(12f, 11f, 10f) else listOf(11f, 10f)

    for (spSize in sizes) {
        val singleLine = textMeasurer.measure(
            text = label,
            style = TextStyle(
                color = HapticSecondaryText,
                fontSize = spSize.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            ),
            maxLines = 1
        )
        if (singleLine.size.width <= maxWidthPx) {
            return singleLine
        }
    }

    return textMeasurer.measure(
        text = label,
        style = TextStyle(
            color = HapticSecondaryText,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            lineHeight = 12.sp
        ),
        maxLines = 2,
        constraints = Constraints(maxWidth = maxWidthInt)
    )
}

private fun resolveFieldValues(
    pattern: HapticPattern,
    message: HapticMessage?
): Map<HapticField, String> {
    if (message != null) {
        return mapOf(
            HapticField.URGENCY to when (message.urgency) {
                Urgency.LOW -> "Low"
                Urgency.MEDIUM -> "Medium"
                Urgency.HIGH -> "High"
            },
            HapticField.DIRECTION to when (message.direction) {
                Direction.LEFT -> "Left"
                Direction.RIGHT -> "Right"
                Direction.STRAIGHT -> "Straight"
                Direction.TURN_AROUND -> "Turn around"
            },
            HapticField.DISTANCE to when (message.distance) {
                Distance.FAR -> "Far"
                Distance.MID -> "Mid"
                Distance.NEAR -> "Near"
            },
            HapticField.CONFIRM to when (message.confirm) {
                Confirm.NONE -> "None"
                Confirm.ACTION_REQUIRED -> "Action required"
            }
        )
    }

    val firstPlaySegments = ArrayList<Segment>()
    for (seg in pattern.segments) {
        if (seg.type == SegmentType.REPEAT_GAP) break
        if (seg.type == SegmentType.PULSE && seg.field != null) {
            firstPlaySegments.add(seg)
        }
    }
    val byField = firstPlaySegments.groupBy { it.field!! }
    val result = linkedMapOf<HapticField, String>()

    byField[HapticField.URGENCY]?.let { pulses ->
        val d = pulses.first().durationMs
        result[HapticField.URGENCY] = when {
            d < 160L -> "Low"
            d < 350L -> "Medium"
            else -> "High"
        }
    }
    byField[HapticField.DIRECTION]?.let { pulses ->
        result[HapticField.DIRECTION] = when (pulses.size) {
            1 -> "Right"
            3 -> "Straight"
            2 -> if (pulses.asSequence().map { it.durationMs }.average() < 240.0) "Left" else "Turn around"
            else -> ""
        }
    }
    byField[HapticField.DISTANCE]?.let { pulses ->
        result[HapticField.DISTANCE] = when (pulses.size) {
            1 -> "Far"
            2 -> "Mid"
            3 -> "Near"
            else -> ""
        }
    }
    result[HapticField.CONFIRM] = if (byField.containsKey(HapticField.CONFIRM)) {
        "Action required"
    } else {
        "None"
    }
    return result
}

private fun String.toTwoLineLabelOrNull(): String? {
    val spaceIdx = indexOf(' ')
    if (spaceIdx !in 1 until lastIndex) return null
    return substring(0, spaceIdx) + "\n" + substring(spaceIdx + 1)
}

private fun fieldLabel(field: HapticField): String = when (field) {
    HapticField.URGENCY -> "Urgency"
    HapticField.DIRECTION -> "Direction"
    HapticField.DISTANCE -> "Distance"
    HapticField.CONFIRM -> "Confirm"
}

private fun fieldShortLabel(field: HapticField): String = when (field) {
    HapticField.URGENCY -> "Urg"
    HapticField.DIRECTION -> "Dir"
    HapticField.DISTANCE -> "Dist"
    HapticField.CONFIRM -> "Conf"
}
