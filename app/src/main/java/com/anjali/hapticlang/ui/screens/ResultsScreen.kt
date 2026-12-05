package com.anjali.hapticlang.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.HapticField
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.domain.quiz.ConfusionMatrix
import com.anjali.hapticlang.domain.quiz.FieldScore
import com.anjali.hapticlang.domain.quiz.ParticipantRow
import com.anjali.hapticlang.domain.quiz.QuizRecord
import com.anjali.hapticlang.domain.quiz.ResultsAnalyzer
import com.anjali.hapticlang.domain.quiz.Scoring
import com.anjali.hapticlang.domain.quiz.StudyResults
import com.anjali.hapticlang.ui.components.AppCard
import com.anjali.hapticlang.ui.components.EmptyState
import com.anjali.hapticlang.ui.components.FieldChip
import com.anjali.hapticlang.ui.components.HapticIcons
import com.anjali.hapticlang.ui.components.ScreenHeader
import com.anjali.hapticlang.ui.components.StatTile
import com.anjali.hapticlang.ui.theme.HapticTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Redesigned Results tab using HapticTheme, reusable components, and Compose Canvas charts.
 * Reuses Scoring and ResultsAnalyzer directly for all numbers.
 */
@Composable
fun ResultsScreen(
    records: List<QuizRecord>,
    onClearAllQuizData: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedParticipant by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedDeviceModel by rememberSaveable { mutableStateOf<String?>(null) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }

    val baseResults = remember(records) { ResultsAnalyzer.analyze(records) }
    LaunchedEffect(baseResults.participantOptions, baseResults.deviceModelOptions) {
        if (selectedParticipant != null && selectedParticipant !in baseResults.participantOptions) {
            selectedParticipant = null
        }
        if (selectedDeviceModel != null && selectedDeviceModel !in baseResults.deviceModelOptions) {
            selectedDeviceModel = null
        }
    }

    val results = remember(records, selectedParticipant, selectedDeviceModel) {
        ResultsAnalyzer.analyze(records, selectedParticipant, selectedDeviceModel)
    }

    // Animate bars and numeric readouts smoothly whenever Results opens or filters change.
    val animProgress = remember { Animatable(0f) }
    LaunchedEffect(results.totalTrials, selectedParticipant, selectedDeviceModel) {
        animProgress.snapTo(0f)
        if (results.totalTrials > 0) {
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing)
            )
        } else {
            animProgress.snapTo(1f)
        }
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = { Text("Clear all quiz data?") },
            text = { Text("This deletes every saved PRE, PRACTICE, and POST trial record on this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirmDialog = false
                        onClearAllQuizData()
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearConfirmDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenHeader(
            title = "Results",
            subtitle = "Recognition accuracy before and after training."
        )

        // 1. Filter row (participant chips + conditional device model chips)
        if (results.participantOptions.isNotEmpty() || results.deviceModelOptions.size > 1) {
            AppCard(tonal = true) {
                if (results.participantOptions.isNotEmpty()) {
                    Text("Participant", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedParticipant == null,
                            onClick = { selectedParticipant = null },
                            label = { Text("All") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        results.participantOptions.forEach { p ->
                            FilterChip(
                                selected = selectedParticipant == p,
                                onClick = { selectedParticipant = p },
                                label = { Text(p) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                if (results.deviceModelOptions.size > 1) {
                    Text("Device", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedDeviceModel == null,
                            onClick = { selectedDeviceModel = null },
                            label = { Text("All devices") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        results.deviceModelOptions.forEach { model ->
                            FilterChip(
                                selected = selectedDeviceModel == model,
                                onClick = { selectedDeviceModel = model },
                                label = { Text(model) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }
        }

        if (results.totalTrials == 0) {
            // 8. Empty state
            EmptyState(
                icon = HapticIcons.EmptyChart,
                iconContentDescription = "No quiz results yet",
                message = "No PRE or POST data yet",
                hint = "Run a PRE-training round, then train, then a POST round."
            )
        } else {
            val progress = animProgress.value

            // 2. Hero card: Overall recognition
            OverallRecognitionHeroCard(results = results, animProgress = progress)

            // 3. Accuracy by field grouped bar chart (Compose Canvas)
            AccuracyByFieldCard(results = results, animProgress = progress)

            // 4. Beyond chance horizontal progress bars (Compose Canvas)
            BeyondChanceCard(results = results, animProgress = progress)

            // 5. What got mixed up (4 confusion matrices in a horizontal pager + tabs)
            ConfusionPagerCard(results = results)

            // 6. Participants table
            ParticipantsTableCard(rows = results.participantRows)
        }

        // 7. Footer note + feedback footnote + destructive Clear button
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (results.anyPostFeedbackShown) {
                Text(
                    text = "Some post-training rounds showed feedback after each trial.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
            Text(
                text = "Pilot study: ${results.totalParticipants} participants, ${results.totalTrials} trials. Results are indicative, not statistically conclusive.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        OutlinedButton(
            onClick = { showClearConfirmDialog = true },
            enabled = records.isNotEmpty(),
            border = BorderStroke(
                width = 1.dp,
                color = if (records.isNotEmpty()) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            ),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            shape = MaterialTheme.shapes.small
        ) {
            Text("Clear all quiz data")
        }
    }
}

@Composable
private fun OverallRecognitionHeroCard(
    results: StudyResults,
    animProgress: Float
) {
    val preFull = results.preSummary.fullMessage
    val postFull = results.postSummary.fullMessage
    val deltaPts = ResultsAnalyzer.deltaPercentPoints(preFull, postFull)

    val headlineScore = if (postFull.total > 0) postFull else preFull
    val headlinePct = (headlineScore.accuracy * 100.0 * animProgress).roundToInt()
    val headlineLabel = if (postFull.total > 0) "POST full-message" else "PRE full-message"

    val preTileText = if (preFull.total > 0) {
        "${(preFull.accuracy * 100.0 * animProgress).roundToInt()}%"
    } else {
        "—"
    }
    val postTileText = if (postFull.total > 0) {
        "${(postFull.accuracy * 100.0 * animProgress).roundToInt()}%"
    } else {
        "—"
    }
    val deltaTileText = deltaPts?.let { pts ->
        val animatedPts = (pts * animProgress).roundToInt()
        val sign = if (animatedPts >= 0) "+" else ""
        "$sign$animatedPts"
    } ?: "—"

    val verdict = buildVerdict(results)

    AppCard(title = "Overall recognition") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "$headlinePct%",
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 34.sp),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = headlineLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (deltaPts != null) {
                val animatedPts = (deltaPts * animProgress).roundToInt()
                val sign = if (animatedPts >= 0) "+" else ""
                val badgeColors = if (deltaPts >= 0) {
                    HapticTheme.fieldColors.success.container to HapticTheme.fieldColors.success.onContainer
                } else {
                    MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeColors.first
                ) {
                    Text(
                        text = "$sign$animatedPts points",
                        style = MaterialTheme.typography.labelLarge,
                        color = badgeColors.second,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Text(
            text = verdict.text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = if (verdict.isPositive) {
                HapticTheme.fieldColors.success.accent
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatTile(
                value = preTileText,
                label = "PRE",
                modifier = Modifier.weight(1f),
                accentColor = MaterialTheme.colorScheme.secondary
            )
            StatTile(
                value = postTileText,
                label = "POST",
                modifier = Modifier.weight(1f),
                accentColor = MaterialTheme.colorScheme.primary
            )
            StatTile(
                value = deltaTileText,
                label = "Change (pts)",
                modifier = Modifier.weight(1f),
                accentColor = when {
                    deltaPts == null -> MaterialTheme.colorScheme.onSurfaceVariant
                    deltaPts >= 0 -> HapticTheme.fieldColors.success.accent
                    else -> MaterialTheme.colorScheme.error
                }
            )
        }

        Text(
            text = "Chance level: ${"%.1f".format(Scoring.CHANCE_FULL_MESSAGE * 100)}% (1 in 72 messages)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private data class Verdict(val text: String, val isPositive: Boolean)

private fun buildVerdict(results: StudyResults): Verdict {
    val active = if (results.postSummary.trialCount > 0) {
        results.postSummary
    } else {
        results.preSummary
    }
    if (results.postSummary.trialCount == 0) {
        return Verdict(
            text = "PRE-training baseline recorded. Train, then complete a POST round.",
            isPositive = false
        )
    }

    val fields = listOf(
        "Urgency" to active.urgency,
        "Direction" to active.direction,
        "Distance" to active.distance,
        "Confirm" to active.confirm
    )
    val belowChance = fields.filter { (_, s) -> s.total > 0 && s.accuracy <= s.chanceFloor }.map { it.first }
    val belowTarget = fields.filter { (_, s) -> s.total > 0 && !ResultsAnalyzer.reachesTarget(s) }.map { it.first }

    return when {
        belowTarget.isEmpty() -> Verdict("Above 80% target in every field.", true)
        belowChance.isNotEmpty() -> Verdict(
            "At or below chance in ${belowChance.joinToString(", ")}.",
            false
        )
        belowTarget.size == 1 -> Verdict(
            "Above chance in every field • Below target in ${belowTarget.first()}.",
            false
        )
        else -> Verdict(
            "Above chance in every field • Below target in ${belowTarget.joinToString(", ")}.",
            false
        )
    }
}

private data class FieldBarGroup(
    val field: HapticField,
    val label: String,
    val pre: FieldScore,
    val post: FieldScore
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccuracyByFieldCard(
    results: StudyResults,
    animProgress: Float
) {
    val fieldColors = HapticTheme.fieldColors
    val targetColor = fieldColors.success.accent
    val chanceColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()

    val groups = listOf(
        FieldBarGroup(HapticField.URGENCY, "Urgency", results.preSummary.urgency, results.postSummary.urgency),
        FieldBarGroup(HapticField.DIRECTION, "Direction", results.preSummary.direction, results.postSummary.direction),
        FieldBarGroup(HapticField.DISTANCE, "Distance", results.preSummary.distance, results.postSummary.distance),
        FieldBarGroup(HapticField.CONFIRM, "Confirm", results.preSummary.confirm, results.postSummary.confirm)
    )

    AppCard(title = "Accuracy by field") {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("▫ PRE", style = MaterialTheme.typography.labelSmall, color = labelColor)
            Text("■ POST", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
            Text("┄ 80% target", style = MaterialTheme.typography.labelSmall, color = targetColor)
            Text("━ Chance tick", style = MaterialTheme.typography.labelSmall, color = chanceColor)
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
        ) {
            val leftPad = 34.dp.toPx()
            val topPad = 20.dp.toPx()
            val bottomPad = 28.dp.toPx()
            val chartW = size.width - leftPad
            val chartH = size.height - topPad - bottomPad
            val axisStyle = TextStyle(color = labelColor, fontSize = 10.sp)
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)

            listOf(0f, 0.5f, 0.8f, 1.0f).forEach { level ->
                val y = topPad + chartH * (1f - level)
                val isTarget = level == 0.8f
                drawLine(
                    color = if (isTarget) targetColor.copy(alpha = 0.85f) else gridColor,
                    start = Offset(leftPad, y),
                    end = Offset(size.width, y),
                    strokeWidth = if (isTarget) 1.5.dp.toPx() else 1.dp.toPx(),
                    pathEffect = if (isTarget) dashEffect else null
                )
                val measured = textMeasurer.measure("${(level * 100).toInt()}%", axisStyle)
                drawText(measured, topLeft = Offset(0f, y - measured.size.height / 2f))
            }

            val groupW = chartW / groups.size
            val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            groups.forEachIndexed { idx, group ->
                val groupLeft = leftPad + idx * groupW
                val barW = (groupW * 0.30f).coerceAtLeast(10f)
                val gap = (barW * 0.24f).coerceAtLeast(4f)
                val startX = groupLeft + (groupW - (barW * 2 + gap)) / 2f
                val palette = fieldColors.forField(group.field)
                val barColor = palette.accent

                // PRE bar (lighter fill + crisp outline)
                if (group.pre.total > 0) {
                    val value = (group.pre.accuracy.toFloat() * animProgress).coerceIn(0f, 1f)
                    val h = (chartH * value).coerceAtLeast(2f)
                    val topLeft = Offset(startX, topPad + chartH - h)
                    drawRoundRect(
                        color = barColor.copy(alpha = 0.22f),
                        topLeft = topLeft,
                        size = Size(barW, h),
                        cornerRadius = corner
                    )
                    drawRoundRect(
                        color = barColor,
                        topLeft = topLeft,
                        size = Size(barW, h),
                        cornerRadius = corner,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                    val pctText = "${(group.pre.accuracy * 100.0 * animProgress).roundToInt()}%"
                    val valMeasured = textMeasurer.measure(
                        pctText,
                        TextStyle(color = labelColor, fontSize = 9.sp, fontWeight = FontWeight.Medium)
                    )
                    drawText(
                        valMeasured,
                        topLeft = Offset(
                            startX + (barW - valMeasured.size.width) / 2f,
                            (topLeft.y - valMeasured.size.height - 2.dp.toPx()).coerceAtLeast(0f)
                        )
                    )
                }

                // POST bar (solid fill)
                if (group.post.total > 0) {
                    val value = (group.post.accuracy.toFloat() * animProgress).coerceIn(0f, 1f)
                    val h = (chartH * value).coerceAtLeast(2f)
                    val barX = startX + barW + gap
                    val topLeft = Offset(barX, topPad + chartH - h)
                    drawRoundRect(
                        color = barColor,
                        topLeft = topLeft,
                        size = Size(barW, h),
                        cornerRadius = corner
                    )
                    val pctText = "${(group.post.accuracy * 100.0 * animProgress).roundToInt()}%"
                    val valMeasured = textMeasurer.measure(
                        pctText,
                        TextStyle(color = barColor, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    )
                    drawText(
                        valMeasured,
                        topLeft = Offset(
                            barX + (barW - valMeasured.size.width) / 2f,
                            (topLeft.y - valMeasured.size.height - 2.dp.toPx()).coerceAtLeast(0f)
                        )
                    )
                }

                // Small tick on each group marking its chance floor
                val chanceY = topPad + chartH * (1f - group.pre.chanceFloor.toFloat().coerceIn(0f, 1f))
                drawLine(
                    color = chanceColor,
                    start = Offset(startX - 4.dp.toPx(), chanceY),
                    end = Offset(startX + barW * 2 + gap + 4.dp.toPx(), chanceY),
                    strokeWidth = 2.dp.toPx()
                )

                // Field name label underneath
                val labelMeasured = textMeasurer.measure(
                    group.label,
                    TextStyle(color = barColor, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                )
                drawText(
                    labelMeasured,
                    topLeft = Offset(
                        groupLeft + (groupW - labelMeasured.size.width) / 2f,
                        topPad + chartH + 6.dp.toPx()
                    )
                )
            }
        }
    }
}

@Composable
private fun BeyondChanceCard(
    results: StudyResults,
    animProgress: Float
) {
    val active = if (results.postSummary.trialCount > 0) {
        results.postSummary
    } else {
        results.preSummary
    }
    val roundLabel = if (results.postSummary.trialCount > 0) "POST-training" else "PRE-training"
    val fieldColors = HapticTheme.fieldColors
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val errorColor = MaterialTheme.colorScheme.error

    val rows = listOf(
        HapticField.URGENCY to active.urgency,
        HapticField.DIRECTION to active.direction,
        HapticField.DISTANCE to active.distance,
        HapticField.CONFIRM to active.confirm
    )

    AppCard(
        title = "Beyond chance",
        trailing = {
            Text(
                text = roundLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    ) {
        rows.forEach { (field, score) ->
            val palette = fieldColors.forField(field)
            val animatedCcPct = (score.chanceCorrected * 100.0 * animProgress).roundToInt()
            val fillFraction = (score.chanceCorrected.toFloat().coerceIn(0f, 1f)) * animProgress

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FieldChip(field = field)
                    Text(
                        text = if (score.total == 0) "—" else "$animatedCcPct%",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (score.chanceCorrected < 0.0) errorColor else palette.accent
                    )
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                ) {
                    val radius = CornerRadius(size.height / 2f, size.height / 2f)
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = radius
                    )
                    if (score.total > 0 && fillFraction > 0f) {
                        drawRoundRect(
                            color = palette.accent,
                            topLeft = Offset.Zero,
                            size = Size(
                                width = (size.width * fillFraction).coerceAtLeast(size.height),
                                height = size.height
                            ),
                            cornerRadius = radius
                        )
                    }
                }
            }
        }

        Text(
            text = "0% means no better than guessing, 100% means perfect.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private data class MatrixTabSpec(
    val field: HapticField,
    val title: String
)

@Composable
private fun ConfusionPagerCard(results: StudyResults) {
    val combined = results.combinedSummary
    val tabs = listOf(
        MatrixTabSpec(HapticField.URGENCY, "Urgency"),
        MatrixTabSpec(HapticField.DIRECTION, "Direction"),
        MatrixTabSpec(HapticField.DISTANCE, "Distance"),
        MatrixTabSpec(HapticField.CONFIRM, "Confirm")
    )
    val pagerState = rememberPagerState(pageCount = { tabs.size })
    val scope = rememberCoroutineScope()

    AppCard(title = "What got mixed up") {
        SecondaryTabRow(
            selectedTabIndex = pagerState.currentPage,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            tabs.forEachIndexed { index, spec ->
                val accent = HapticTheme.fieldColors.forField(spec.field).accent
                Tab(
                    selected = pagerState.currentPage == index,
                    onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                    modifier = Modifier.heightIn(min = 48.dp),
                    text = {
                        Text(
                            text = spec.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (pagerState.currentPage == index) {
                                accent
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            when (tabs[page].field) {
                HapticField.URGENCY -> ConfusionHeatMap(
                    field = HapticField.URGENCY,
                    matrix = combined.urgencyConfusion
                ) {
                    when (it) {
                        Urgency.LOW -> "Low"
                        Urgency.MEDIUM -> "Med"
                        Urgency.HIGH -> "High"
                    }
                }
                HapticField.DIRECTION -> ConfusionHeatMap(
                    field = HapticField.DIRECTION,
                    matrix = combined.directionConfusion
                ) {
                    when (it) {
                        Direction.LEFT -> "Left"
                        Direction.RIGHT -> "Right"
                        Direction.STRAIGHT -> "Straight"
                        Direction.TURN_AROUND -> "Turn"
                    }
                }
                HapticField.DISTANCE -> ConfusionHeatMap(
                    field = HapticField.DISTANCE,
                    matrix = combined.distanceConfusion
                ) {
                    when (it) {
                        Distance.FAR -> "Far"
                        Distance.MID -> "Mid"
                        Distance.NEAR -> "Near"
                    }
                }
                HapticField.CONFIRM -> ConfusionHeatMap(
                    field = HapticField.CONFIRM,
                    matrix = combined.confirmConfusion
                ) {
                    when (it) {
                        Confirm.NONE -> "No"
                        Confirm.ACTION_REQUIRED -> "Yes"
                    }
                }
            }
        }
    }
}

@Composable
private fun <T : Enum<T>> ConfusionHeatMap(
    field: HapticField,
    matrix: ConfusionMatrix<T>,
    shortLabel: (T) -> String
) {
    val fieldAccent = HapticTheme.fieldColors.forField(field).accent
    val mistakeAccent = MaterialTheme.colorScheme.error
    val baseCellBg = MaterialTheme.colorScheme.surfaceContainerLow
    val maxCount = matrix.counts.flatten().maxOrNull()?.coerceAtLeast(1) ?: 1
    val sentence = ResultsAnalyzer.formatMostConfusedSentence(matrix, shortLabel)
    val topMistake = ResultsAnalyzer.mostConfusedPair(matrix)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Row = played • Col = answered",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FieldChip(field = field)
        }

        // Column headers
        Row(modifier = Modifier.fillMaxWidth()) {
            Text("", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall)
            matrix.labels.forEach { colLabel ->
                Text(
                    text = shortLabel(colLabel),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Heat-map grid rows
        matrix.labels.forEachIndexed { r, rowLabel ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = shortLabel(rowLabel),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                matrix.labels.forEachIndexed { c, _ ->
                    val count = matrix.counts[r][c]
                    val isDiagonal = r == c
                    val intensity = (count.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f)
                    val cellColor = when {
                        count == 0 -> baseCellBg
                        isDiagonal -> lerp(baseCellBg, fieldAccent, 0.14f + 0.36f * intensity)
                        else -> lerp(baseCellBg, mistakeAccent, 0.14f + 0.40f * intensity)
                    }
                    val shape = RoundedCornerShape(8.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(2.dp)
                            .clip(shape)
                            .background(cellColor)
                            .then(
                                if (isDiagonal) {
                                    Modifier.border(1.5.dp, fieldAccent, shape)
                                } else {
                                    Modifier
                                }
                            )
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (isDiagonal || count > 0) FontWeight.Bold else FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Text(
            text = sentence,
            style = MaterialTheme.typography.bodySmall,
            color = if (topMistake != null) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

@Composable
private fun ParticipantsTableCard(rows: List<ParticipantRow>) {
    val successColor = HapticTheme.fieldColors.success.accent
    val errorColor = MaterialTheme.colorScheme.error

    AppCard(title = "Participants") {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text("Label", Modifier.weight(1.1f), style = MaterialTheme.typography.labelSmall)
            Text("PRE", Modifier.weight(0.8f), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End)
            Text("POST", Modifier.weight(0.8f), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End)
            Text("Change", Modifier.weight(1.0f), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End)
            Text("Trials", Modifier.weight(0.65f), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        rows.forEach { row ->
            val prePct = row.preFullAccuracy?.let { "${(it * 100).roundToInt()}%" } ?: "—"
            val postPct = row.postFullAccuracy?.let { "${(it * 100).roundToInt()}%" } ?: "—"
            val diffPts = if (row.preFullAccuracy != null && row.postFullAccuracy != null) {
                ((row.postFullAccuracy - row.preFullAccuracy) * 100.0).roundToInt()
            } else {
                null
            }
            val changeText = when {
                diffPts == null -> "—"
                diffPts > 0 -> "↑ +$diffPts%"
                diffPts < 0 -> "↓ $diffPts%"
                else -> "→ 0%"
            }
            val changeColor = when {
                diffPts == null -> MaterialTheme.colorScheme.onSurfaceVariant
                diffPts > 0 -> successColor
                diffPts < 0 -> errorColor
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = row.participant,
                    modifier = Modifier.weight(1.1f),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = prePct,
                    modifier = Modifier.weight(0.8f),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.End
                )
                Text(
                    text = postPct,
                    modifier = Modifier.weight(0.8f),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.End
                )
                Text(
                    text = changeText,
                    modifier = Modifier.weight(1.0f),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = changeColor,
                    textAlign = TextAlign.End
                )
                Text(
                    text = row.trialCount.toString(),
                    modifier = Modifier.weight(0.65f),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.End
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
    }
}
