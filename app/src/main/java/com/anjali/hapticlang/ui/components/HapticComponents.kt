package com.anjali.hapticlang.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anjali.hapticlang.R
import com.anjali.hapticlang.ui.theme.HapticBorder
import com.anjali.hapticlang.ui.theme.HapticCardGradientBottom
import com.anjali.hapticlang.ui.theme.HapticCardGradientTop
import com.anjali.hapticlang.ui.theme.HapticChipUnselectedBg
import com.anjali.hapticlang.ui.theme.HapticChipUnselectedBorder
import com.anjali.hapticlang.ui.theme.HapticChipUnselectedText
import com.anjali.hapticlang.ui.theme.HapticError
import com.anjali.hapticlang.ui.theme.HapticInactiveTrack
import com.anjali.hapticlang.ui.theme.HapticLime
import com.anjali.hapticlang.ui.theme.HapticLimeBright
import com.anjali.hapticlang.ui.theme.HapticLimeDeep
import com.anjali.hapticlang.ui.theme.HapticNearBlack
import com.anjali.hapticlang.ui.theme.HapticNestedSurface
import com.anjali.hapticlang.ui.theme.HapticPillDark
import com.anjali.hapticlang.ui.theme.HapticSecondaryText
import com.anjali.hapticlang.ui.theme.HapticSwitchUncheckedThumb
import com.anjali.hapticlang.ui.theme.HapticSwitchUncheckedTrack
import com.anjali.hapticlang.ui.theme.HapticWhite
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val CardShape = RoundedCornerShape(28.dp)
private val NestedShape = RoundedCornerShape(20.dp)

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    headerAction: (@Composable () -> Unit)? = null,
    showMoreIcon: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(12.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val cardBrush = Brush.linearGradient(
        colors = listOf(HapticCardGradientTop, HapticCardGradientBottom),
        start = Offset.Zero,
        end = Offset(900f, 900f)
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(brush = cardBrush, shape = CardShape)
            .border(width = 1.dp, color = HapticBorder, shape = CardShape)
            .padding(contentPadding),
        verticalArrangement = verticalArrangement
    ) {
        if (title != null || headerAction != null || showMoreIcon) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (title != null) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = HapticWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                if (headerAction != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    headerAction()
                } else if (showMoreIcon) {
                    ThreeDotsIcon()
                }
            }
        }
        content()
    }
}

@Composable
fun NestedCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(NestedShape)
            .background(HapticNestedSurface, NestedShape)
            .border(width = 1.dp, color = HapticBorder, shape = NestedShape)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun PrimaryLimeButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val buttonBrush = if (enabled) {
        Brush.verticalGradient(
            colors = listOf(HapticLimeBright, HapticLime, HapticLimeDeep)
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(HapticInactiveTrack, HapticInactiveTrack)
        )
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                if (enabled) {
                    val glowWidth = size.width * 0.92f
                    val glowHeight = size.height * 0.95f
                    val left = (size.width - glowWidth) / 2f
                    val top = size.height * 0.34f
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                HapticLime.copy(alpha = 0.28f),
                                HapticLime.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = Offset(size.width / 2f, size.height * 0.72f),
                            radius = size.width * 0.56f
                        ),
                        topLeft = Offset(left, top),
                        size = Size(glowWidth, glowHeight),
                        cornerRadius = CornerRadius(glowHeight / 2f, glowHeight / 2f)
                    )
                }
            }
            .heightIn(min = 52.dp)
            .clip(CircleShape)
            .background(brush = buttonBrush, shape = CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) HapticNearBlack else HapticSecondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SecondaryDarkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = CircleShape,
        color = if (enabled) HapticPillDark else HapticInactiveTrack,
        contentColor = if (enabled) HapticWhite else HapticSecondaryText,
        border = BorderStroke(1.dp, HapticBorder)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) HapticWhite else HapticSecondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

enum class QuizAnswerVisualState {
    UNSELECTED,
    SELECTED,
    CORRECT,
    WRONG,
    MISSED_CORRECT
}

@Composable
fun hapticSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = HapticNearBlack,
    checkedTrackColor = HapticLime,
    checkedBorderColor = HapticLime,
    uncheckedThumbColor = HapticSwitchUncheckedThumb,
    uncheckedTrackColor = HapticSwitchUncheckedTrack,
    uncheckedBorderColor = HapticChipUnselectedBorder,
    disabledCheckedThumbColor = HapticNearBlack.copy(alpha = 0.45f),
    disabledCheckedTrackColor = HapticLime.copy(alpha = 0.35f),
    disabledCheckedBorderColor = Color.Transparent,
    disabledUncheckedThumbColor = HapticSwitchUncheckedThumb.copy(alpha = 0.38f),
    disabledUncheckedTrackColor = HapticSwitchUncheckedTrack.copy(alpha = 0.38f),
    disabledUncheckedBorderColor = Color.White.copy(alpha = 0.06f)
)

/**
 * Shared fully rounded pill chip used across all tabs, filters, and field tabs.
 * Selected: lime #CBF43A fill, near-black bold text, 180 ms color transition.
 * Unselected: #1E1E1E fill, 1 dp white border at 12% alpha, 80% white text.
 * Interactive chips enforce a >= 48 dp touch target.
 */
@Composable
fun PillChip(
    text: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    showDot: Boolean = false,
    dotColor: Color = HapticLime,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    if (onClick != null) {
        val bg by animateColorAsState(
            targetValue = if (selected) HapticLime else HapticChipUnselectedBg,
            animationSpec = tween(durationMillis = 180),
            label = "pillBg"
        )
        val fg by animateColorAsState(
            targetValue = if (selected) HapticNearBlack else HapticChipUnselectedText,
            animationSpec = tween(durationMillis = 180),
            label = "pillFg"
        )
        val borderColor by animateColorAsState(
            targetValue = if (selected) HapticLime else HapticChipUnselectedBorder,
            animationSpec = tween(durationMillis = 180),
            label = "pillBorder"
        )
        Surface(
            onClick = onClick,
            modifier = modifier.heightIn(min = 48.dp),
            shape = CircleShape,
            color = bg,
            contentColor = fg,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Row(
                modifier = Modifier.padding(
                    horizontal = if (compact) 6.dp else 16.dp,
                    vertical = 12.dp
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (showDot) {
                    Canvas(modifier = Modifier.size(6.dp)) {
                        drawCircle(color = if (selected) HapticNearBlack else dotColor)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    fontSize = if (compact) 12.sp else 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = fg,
                    maxLines = 1,
                    softWrap = !compact,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    } else {
        Row(
            modifier = modifier
                .clip(CircleShape)
                .background(HapticPillDark, CircleShape)
                .border(1.dp, HapticChipUnselectedBorder, CircleShape)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showDot) {
                Canvas(modifier = Modifier.size(6.dp)) {
                    drawCircle(color = dotColor)
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = HapticWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun QuizAnswerPill(
    text: String,
    visualState: QuizAnswerVisualState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val targetBg = when (visualState) {
        QuizAnswerVisualState.UNSELECTED -> HapticChipUnselectedBg
        QuizAnswerVisualState.SELECTED -> HapticLime
        QuizAnswerVisualState.CORRECT -> HapticLime
        QuizAnswerVisualState.WRONG -> HapticError
        QuizAnswerVisualState.MISSED_CORRECT -> HapticChipUnselectedBg
    }
    val targetFg = when (visualState) {
        QuizAnswerVisualState.UNSELECTED -> HapticChipUnselectedText
        QuizAnswerVisualState.SELECTED -> HapticNearBlack
        QuizAnswerVisualState.CORRECT -> HapticNearBlack
        QuizAnswerVisualState.WRONG -> HapticWhite
        QuizAnswerVisualState.MISSED_CORRECT -> HapticLime
    }
    val targetBorder = when (visualState) {
        QuizAnswerVisualState.UNSELECTED -> HapticChipUnselectedBorder
        QuizAnswerVisualState.SELECTED -> HapticLime
        QuizAnswerVisualState.CORRECT -> HapticLime
        QuizAnswerVisualState.WRONG -> HapticError
        QuizAnswerVisualState.MISSED_CORRECT -> HapticLime
    }

    val bg by animateColorAsState(targetBg, tween(180), label = "answerBg")
    val fg by animateColorAsState(targetFg, tween(180), label = "answerFg")
    val borderColor by animateColorAsState(targetBorder, tween(180), label = "answerBorder")
    val borderWidth = if (visualState == QuizAnswerVisualState.MISSED_CORRECT) 2.dp else 1.dp
    val isEmphasized = visualState != QuizAnswerVisualState.UNSELECTED

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = CircleShape,
        color = bg,
        contentColor = fg,
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (visualState == QuizAnswerVisualState.CORRECT ||
                visualState == QuizAnswerVisualState.MISSED_CORRECT
            ) {
                CheckMarkIcon(color = fg)
            } else if (visualState == QuizAnswerVisualState.WRONG) {
                CrossMarkIcon(color = fg)
            }
            Text(
                text = text,
                fontSize = 13.sp,
                fontWeight = if (isEmphasized) FontWeight.Bold else FontWeight.Medium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CheckMarkIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(14.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.16f, size.height * 0.52f)
            lineTo(size.width * 0.40f, size.height * 0.76f)
            lineTo(size.width * 0.84f, size.height * 0.26f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun CrossMarkIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(14.dp)) {
        val stroke = 2.dp.toPx()
        drawLine(
            color = color,
            start = Offset(size.width * 0.22f, size.height * 0.22f),
            end = Offset(size.width * 0.78f, size.height * 0.78f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.78f, size.height * 0.22f),
            end = Offset(size.width * 0.22f, size.height * 0.78f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun DropdownPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false
) {
    val bg by animateColorAsState(
        targetValue = if (selected) HapticLime else HapticChipUnselectedBg,
        animationSpec = tween(durationMillis = 180),
        label = "dropdownBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) HapticNearBlack else HapticChipUnselectedText,
        animationSpec = tween(durationMillis = 180),
        label = "dropdownFg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) HapticLime else HapticChipUnselectedBorder,
        animationSpec = tween(durationMillis = 180),
        label = "dropdownBorder"
    )

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(bg, CircleShape)
                .border(1.dp, borderColor, CircleShape)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = text,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            ChevronDownIcon(color = if (selected) HapticNearBlack else HapticSecondaryText)
        }
    }
}

@Composable
fun BigStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    labelAbove: Boolean = true
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (labelAbove) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal,
                color = HapticSecondaryText
            )
        }
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = value,
                fontSize = 40.sp,
                lineHeight = 44.sp,
                fontWeight = FontWeight.SemiBold,
                color = HapticWhite
            )
            if (unit != null) {
                Text(
                    text = unit,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    color = HapticSecondaryText,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
        }
        if (!labelAbove) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal,
                color = HapticSecondaryText
            )
        }
    }
}

@Composable
fun RingGauge(
    progress: Float,
    centerText: String,
    label: String,
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
    strokeWidth: Dp = 12.dp,
    dotColor: Color = HapticLime
) {
    val clamped = progress.coerceIn(0f, 1f)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(size)) {
                val strokePx = strokeWidth.toPx()
                val arcDiameter = this.size.minDimension - strokePx
                val topLeft = Offset(strokePx / 2f, strokePx / 2f)
                val arcSize = Size(arcDiameter, arcDiameter)

                // Inactive dark gray track
                drawArc(
                    color = HapticInactiveTrack,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                val sweep = clamped * 360f
                if (sweep > 0.5f) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(HapticLimeDeep, HapticLime, HapticLimeBright, HapticLime)
                        ),
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    // Small white dot at the end of the active arc
                    val endAngleRad = (-90f + sweep) * (PI / 180.0)
                    val radius = arcDiameter / 2f
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    val dotCenter = Offset(
                        x = center.x + (radius * cos(endAngleRad)).toFloat(),
                        y = center.y + (radius * sin(endAngleRad)).toFloat()
                    )
                    drawCircle(
                        color = HapticWhite,
                        radius = strokePx * 0.22f,
                        center = dotCenter
                    )
                }
            }
            Text(
                text = centerText,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = HapticWhite
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Canvas(modifier = Modifier.size(6.dp)) {
                drawCircle(color = dotColor)
            }
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                color = HapticSecondaryText
            )
        }
    }
}

data class PillBarItem(
    val label: String,
    val value: Float,
    val isHighlighted: Boolean = false,
    val badgeText: String? = null
)

@Composable
fun PillBarChart(
    items: List<PillBarItem>,
    modifier: Modifier = Modifier,
    height: Dp = 156.dp
) {
    val textMeasurer = rememberTextMeasurer()
    val axisStyle = TextStyle(
        color = HapticSecondaryText,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium
    )
    val badgeStyle = TextStyle(
        color = HapticNearBlack,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        if (items.isEmpty()) return@Canvas
        val topPad = 24.dp.toPx()
        val bottomPad = 24.dp.toPx()
        val chartH = (size.height - topPad - bottomPad).coerceAtLeast(16f)
        val slotW = size.width / items.size
        val pillW = (slotW * 0.56f).coerceIn(14.dp.toPx(), 34.dp.toPx())
        val radius = CornerRadius(pillW / 2f, pillW / 2f)

        items.forEachIndexed { index, item ->
            val left = index * slotW + (slotW - pillW) / 2f

            // Full-height capsule background track
            drawRoundRect(
                color = HapticInactiveTrack.copy(alpha = 0.35f),
                topLeft = Offset(left, topPad),
                size = Size(pillW, chartH),
                cornerRadius = radius
            )

            // Foreground overlapping pill bar
            val clampedVal = item.value.coerceIn(0f, 1f)
            val barH = (chartH * clampedVal).coerceAtLeast(pillW)
            val barTop = topPad + chartH - barH

            if (item.isHighlighted) {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(HapticLimeBright, HapticLime, HapticLimeDeep),
                        startY = barTop,
                        endY = barTop + barH
                    ),
                    topLeft = Offset(left, barTop),
                    size = Size(pillW, barH),
                    cornerRadius = radius
                )
            } else {
                drawRoundRect(
                    color = HapticInactiveTrack,
                    topLeft = Offset(left, barTop),
                    size = Size(pillW, barH),
                    cornerRadius = radius
                )
            }

            if (item.badgeText != null) {
                val measuredBadge = textMeasurer.measure(item.badgeText, badgeStyle)
                val badgeW = measuredBadge.size.width + 12.dp.toPx()
                val badgeH = measuredBadge.size.height + 6.dp.toPx()
                val badgeX = (left + pillW / 2f - badgeW / 2f)
                    .coerceIn(0f, (size.width - badgeW).coerceAtLeast(0f))
                val badgeY = (barTop - badgeH - 4.dp.toPx()).coerceAtLeast(0f)
                drawRoundRect(
                    color = HapticWhite,
                    topLeft = Offset(badgeX, badgeY),
                    size = Size(badgeW, badgeH),
                    cornerRadius = CornerRadius(badgeH / 2f, badgeH / 2f)
                )
                drawText(
                    measuredBadge,
                    topLeft = Offset(badgeX + 6.dp.toPx(), badgeY + 3.dp.toPx())
                )
            }

            val measuredLabel = textMeasurer.measure(item.label, axisStyle)
            drawText(
                measuredLabel,
                topLeft = Offset(
                    x = (left + pillW / 2f - measuredLabel.size.width / 2f)
                        .coerceIn(0f, (size.width - measuredLabel.size.width).coerceAtLeast(0f)),
                    y = topPad + chartH + 6.dp.toPx()
                )
            )
        }
    }
}

@Composable
fun AreaLineChart(
    points: List<Float>,
    modifier: Modifier = Modifier,
    height: Dp = 128.dp,
    caption: String? = null,
    progress: Float = 1f
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            if (points.size < 2) return@Canvas
            val minVal = points.minOrNull() ?: 0f
            val maxVal = points.maxOrNull() ?: 1f
            val isFlat = (maxVal - minVal) <= 0.0001f
            val range = if (isFlat) 1f else (maxVal - minVal)

            val topPad = 12.dp.toPx()
            val bottomPad = 8.dp.toPx()
            val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
            val stepX = size.width / (points.size - 1)
            val anim = progress.coerceIn(0f, 1f)

            val coords = points.mapIndexed { idx, v ->
                val baseNorm = if (isFlat) {
                    v.coerceIn(0.15f, 0.85f)
                } else {
                    ((v - minVal) / range).coerceIn(0f, 1f)
                }
                val norm = baseNorm * anim
                Offset(
                    x = idx * stepX,
                    y = topPad + usableH * (1f - norm)
                )
            }

            val linePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 0 until coords.lastIndex) {
                    val p0 = coords[i]
                    val p1 = coords[i + 1]
                    val midX = (p0.x + p1.x) / 2f
                    cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                }
            }

            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, size.height)
                lineTo(coords.first().x, size.height)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(HapticLime.copy(alpha = 0.34f), Color.Transparent),
                    startY = topPad,
                    endY = size.height
                )
            )
            drawPath(
                path = linePath,
                color = HapticLime,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            val last = coords.last()
            drawCircle(
                color = HapticLime.copy(alpha = 0.25f),
                radius = 7.dp.toPx(),
                center = last
            )
            drawCircle(
                color = HapticWhite,
                radius = 3.dp.toPx(),
                center = last
            )
        }

        if (caption != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Canvas(modifier = Modifier.size(6.dp)) {
                    drawCircle(color = HapticLime)
                }
                Text(
                    text = caption,
                    fontSize = 12.sp,
                    color = HapticWhite
                )
            }
        }
    }
}

@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailingText: String? = null,
    leading: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val rowModifier = modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .clip(NestedShape)
        .background(HapticNestedSurface, NestedShape)
        .border(1.dp, HapticBorder, NestedShape)
        .then(
            if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
        )
        .padding(horizontal = 16.dp, vertical = 12.dp)

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (leading != null) {
            leading()
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = HapticWhite
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                    color = HapticSecondaryText
                )
            }
        }
        if (trailingText != null) {
            Text(
                text = trailingText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = HapticWhite
            )
        }
        ChevronRightIcon(color = HapticSecondaryText)
    }
}

@Composable
fun ChartInfoButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .semantics { contentDescription = "About this chart" }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(HapticPillDark, CircleShape)
                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "i",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = HapticWhite.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
fun ThreeDotsIcon(
    modifier: Modifier = Modifier,
    color: Color = HapticSecondaryText
) {
    Canvas(modifier = modifier.size(16.dp)) {
        val r = 1.5.dp.toPx()
        val cx = size.width / 2f
        drawCircle(color = color, radius = r, center = Offset(cx, size.height * 0.22f))
        drawCircle(color = color, radius = r, center = Offset(cx, size.height * 0.50f))
        drawCircle(color = color, radius = r, center = Offset(cx, size.height * 0.78f))
    }
}

@Composable
fun ChevronRightIcon(
    modifier: Modifier = Modifier,
    color: Color = HapticSecondaryText
) {
    Canvas(modifier = modifier.size(14.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.35f, size.height * 0.22f)
            lineTo(size.width * 0.68f, size.height * 0.50f)
            lineTo(size.width * 0.35f, size.height * 0.78f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun ChevronDownIcon(
    modifier: Modifier = Modifier,
    color: Color = HapticSecondaryText
) {
    Canvas(modifier = modifier.size(12.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.22f, size.height * 0.35f)
            lineTo(size.width * 0.50f, size.height * 0.68f)
            lineTo(size.width * 0.78f, size.height * 0.35f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Vector logo badge rendering the adaptive foreground artwork inside a rounded dark charcoal gradient square.
 */
@Composable
fun HapticLangLogo(
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    cornerRadius: Dp = 24.dp
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF2B2E34), Color(0xFF16181C))
                ),
                shape = shape
            )
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_launcher_foreground),
            contentDescription = "HapticLang logo",
            modifier = Modifier.requiredSize(size * 1.44f)
        )
    }
}
