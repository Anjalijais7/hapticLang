package com.anjali.hapticlang.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.domain.quiz.ConfusionMatrix
import com.anjali.hapticlang.domain.quiz.FieldScore
import com.anjali.hapticlang.domain.quiz.ParticipantRow
import com.anjali.hapticlang.domain.quiz.QuizRecord
import com.anjali.hapticlang.domain.quiz.ResultsAnalyzer
import com.anjali.hapticlang.domain.quiz.StudyResults

private val TargetMetColor = Color(0xFF2E7D32)

/**
 * Pilot study Results tab: PRE vs POST summary, Canvas bar chart with chance floors,
 * confusion matrices, per-participant table, and data clearing. PRACTICE rounds are excluded.
 */
@OptIn(ExperimentalLayoutApi::class)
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
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) {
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
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text = "Results", style = MaterialTheme.typography.headlineSmall)

        // Participant filter
        if (results.participantOptions.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Participant", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = selectedParticipant == null,
                        onClick = { selectedParticipant = null },
                        label = { Text("All participants") }
                    )
                    results.participantOptions.forEach { p ->
                        FilterChip(
                            selected = selectedParticipant == p,
                            onClick = { selectedParticipant = p },
                            label = { Text(p) }
                        )
                    }
                }
            }
        }

        // Device model filter (only shown when >1 model exists)
        if (results.deviceModelOptions.size > 1) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Device model", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = selectedDeviceModel == null,
                        onClick = { selectedDeviceModel = null },
                        label = { Text("All models") }
                    )
                    results.deviceModelOptions.forEach { model ->
                        FilterChip(
                            selected = selectedDeviceModel == model,
                            onClick = { selectedDeviceModel = model },
                            label = { Text(model) }
                        )
                    }
                }
            }
        }

        if (results.totalTrials == 0) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "No PRE-training or POST-training quiz rounds saved yet. Complete a PRE or POST round in the Quiz tab (PRACTICE rounds are excluded from Results).",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            PrePostSummaryCard(results = results)
            PrePostBarChartCard(results = results)
            ConfusionMatricesSection(results = results)
            PerParticipantTableCard(rows = results.participantRows)
        }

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

        OutlinedButton(
            onClick = { showClearConfirmDialog = true },
            enabled = records.isNotEmpty(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Clear all quiz data")
        }
    }
}

@Composable
private fun PrePostSummaryCard(results: StudyResults) {
    val pre = results.preSummary
    val post = results.postSummary

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = "PRE vs POST Summary", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "PRE: ${results.preParticipantCount} participants, ${pre.trialCount} trials  |  POST: ${results.postParticipantCount} participants, ${post.trialCount} trials",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Metric", Modifier.weight(1.2f), style = MaterialTheme.typography.labelSmall)
                Text("PRE", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End)
                Text("POST", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End)
                Text("Change", Modifier.weight(0.9f), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End)
            }
            HorizontalDivider()

            MetricComparisonRow("Urgency", pre.urgency, post.urgency, checkTarget = true)
            MetricComparisonRow("Direction", pre.direction, post.direction, checkTarget = true)
            MetricComparisonRow("Distance", pre.distance, post.distance, checkTarget = true)
            MetricComparisonRow("Confirm", pre.confirm, post.confirm, checkTarget = true)
            MetricComparisonRow("Full msg", pre.fullMessage, post.fullMessage, checkTarget = false)
        }
    }
}

@Composable
private fun MetricComparisonRow(
    label: String,
    pre: FieldScore,
    post: FieldScore,
    checkTarget: Boolean
) {
    val delta = ResultsAnalyzer.deltaPercentPoints(pre, post)
    val postMet = ResultsAnalyzer.reachesTarget(post)

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1.2f)) {
                Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(
                    "Chance ${"%.1f".format(pre.chanceFloor * 100)}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text(formatPct(pre), style = MaterialTheme.typography.bodySmall)
                Text(
                    formatCc(pre),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text(
                    text = formatPct(post),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (checkTarget && post.total > 0 && postMet) TargetMetColor else Color.Unspecified,
                    fontWeight = if (checkTarget && post.total > 0 && postMet) FontWeight.Bold else FontWeight.Normal
                )
                Text(
                    formatCc(post),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(modifier = Modifier.weight(0.9f), horizontalAlignment = Alignment.End) {
                val deltaText = delta?.let {
                    val sign = if (it >= 0) "+" else ""
                    "$sign${"%.0f".format(it)}%"
                } ?: "—"
                Text(deltaText, style = MaterialTheme.typography.bodySmall)
                if (checkTarget && post.total > 0) {
                    Text(
                        text = if (postMet) "✓ ≥80%" else "<80%",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (postMet) TargetMetColor else MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }
}

@Composable
private fun PrePostBarChartCard(results: StudyResults) {
    val preColor = MaterialTheme.colorScheme.secondary
    val postColor = MaterialTheme.colorScheme.primary
    val chanceColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()

    val entries = listOf(
        Triple("Urg", results.preSummary.urgency, results.postSummary.urgency),
        Triple("Dir", results.preSummary.direction, results.postSummary.direction),
        Triple("Dist", results.preSummary.distance, results.postSummary.distance),
        Triple("Conf", results.preSummary.confirm, results.postSummary.confirm),
        Triple("Full", results.preSummary.fullMessage, results.postSummary.fullMessage)
    )

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = "PRE vs POST Accuracy", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("■ PRE", style = MaterialTheme.typography.labelSmall, color = preColor)
                Text("■ POST", style = MaterialTheme.typography.labelSmall, color = postColor)
                Text("— Chance", style = MaterialTheme.typography.labelSmall, color = chanceColor)
                Text("— 80% target", style = MaterialTheme.typography.labelSmall, color = TargetMetColor)
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
            ) {
                val leftPad = 28.dp.toPx()
                val bottomPad = 24.dp.toPx()
                val topPad = 8.dp.toPx()
                val chartW = size.width - leftPad
                val chartH = size.height - bottomPad - topPad
                val axisStyle = TextStyle(color = labelColor, fontSize = 10.sp)

                // Horizontal grid lines (0%, 50%, 80%, 100%)
                listOf(0f, 0.5f, 0.8f, 1.0f).forEach { level ->
                    val y = topPad + chartH * (1f - level)
                    drawLine(
                        color = if (level == 0.8f) TargetMetColor.copy(alpha = 0.55f) else gridColor,
                        start = Offset(leftPad, y),
                        end = Offset(size.width, y),
                        strokeWidth = if (level == 0.8f) 1.5.dp.toPx() else 1.dp.toPx()
                    )
                    if (level == 0f || level == 0.5f || level == 1.0f) {
                        val measured = textMeasurer.measure("${(level * 100).toInt()}%", axisStyle)
                        drawText(measured, topLeft = Offset(0f, y - measured.size.height / 2f))
                    }
                }

                val groupWidth = chartW / entries.size
                entries.forEachIndexed { index, (label, preScore, postScore) ->
                    val groupLeft = leftPad + index * groupWidth
                    val barW = (groupWidth * 0.28f).coerceAtLeast(6f)
                    val gap = barW * 0.25f
                    val centerOffset = (groupWidth - (barW * 2 + gap)) / 2f

                    if (preScore.total > 0) {
                        val h = chartH * preScore.accuracy.toFloat().coerceIn(0f, 1f)
                        drawRect(
                            color = preColor,
                            topLeft = Offset(groupLeft + centerOffset, topPad + chartH - h),
                            size = Size(barW, h)
                        )
                    }
                    if (postScore.total > 0) {
                        val h = chartH * postScore.accuracy.toFloat().coerceIn(0f, 1f)
                        drawRect(
                            color = postColor,
                            topLeft = Offset(groupLeft + centerOffset + barW + gap, topPad + chartH - h),
                            size = Size(barW, h)
                        )
                    }

                    // Thin chance-floor line across this field's bars
                    val chanceY = topPad + chartH * (1f - preScore.chanceFloor.toFloat().coerceIn(0f, 1f))
                    drawLine(
                        color = chanceColor,
                        start = Offset(groupLeft + centerOffset - 2f, chanceY),
                        end = Offset(groupLeft + centerOffset + barW * 2 + gap + 2f, chanceY),
                        strokeWidth = 1.5.dp.toPx()
                    )

                    val measuredLabel = textMeasurer.measure(label, axisStyle)
                    drawText(
                        measuredLabel,
                        topLeft = Offset(
                            groupLeft + (groupWidth - measuredLabel.size.width) / 2f,
                            topPad + chartH + 4.dp.toPx()
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun ConfusionMatricesSection(results: StudyResults) {
    val combined = results.combinedSummary
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(text = "Confusion Matrices (Selected Data)", style = MaterialTheme.typography.titleMedium)

        ConfusionMatrixCard("Urgency", combined.urgencyConfusion) {
            when (it) {
                Urgency.LOW -> "Low"
                Urgency.MEDIUM -> "Med"
                Urgency.HIGH -> "High"
            }
        }
        ConfusionMatrixCard("Direction", combined.directionConfusion) {
            when (it) {
                Direction.LEFT -> "Left"
                Direction.RIGHT -> "Right"
                Direction.STRAIGHT -> "Straight"
                Direction.TURN_AROUND -> "Turn"
            }
        }
        ConfusionMatrixCard("Distance", combined.distanceConfusion) {
            when (it) {
                Distance.FAR -> "Far"
                Distance.MID -> "Mid"
                Distance.NEAR -> "Near"
            }
        }
        ConfusionMatrixCard("Confirm", combined.confirmConfusion) {
            when (it) {
                Confirm.NONE -> "No"
                Confirm.ACTION_REQUIRED -> "Yes"
            }
        }
    }
}

@Composable
private fun <T : Enum<T>> ConfusionMatrixCard(
    title: String,
    matrix: ConfusionMatrix<T>,
    shortLabel: (T) -> String
) {
    val topMistake = ResultsAnalyzer.mostConfusedPair(matrix)
    val sentence = ResultsAnalyzer.formatMostConfusedSentence(matrix, shortLabel)
    val diagColor = TargetMetColor.copy(alpha = 0.14f)
    val mistakeColor = MaterialTheme.colorScheme.errorContainer

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = "Rows = played, Columns = chosen",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Column headers
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall)
                matrix.labels.forEach { colLabel ->
                    Text(
                        text = shortLabel(colLabel),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Matrix rows
            matrix.labels.forEachIndexed { r, rowLabel ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = shortLabel(rowLabel),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium
                    )
                    matrix.labels.forEachIndexed { c, colLabel ->
                        val count = matrix.counts[r][c]
                        val isBestMistake = topMistake != null &&
                            topMistake.expected == rowLabel &&
                            topMistake.actual == colLabel
                        val bg = when {
                            isBestMistake -> mistakeColor
                            r == c && count > 0 -> diagColor
                            else -> Color.Transparent
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(bg)
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isBestMistake || r == c) FontWeight.Bold else FontWeight.Normal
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
}

@Composable
private fun PerParticipantTableCard(rows: List<ParticipantRow>) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(text = "Per-Participant Full-Message Accuracy", style = MaterialTheme.typography.titleMedium)

            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Participant", Modifier.weight(1.2f), style = MaterialTheme.typography.labelSmall)
                Text("PRE Full %", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End)
                Text("POST Full %", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End)
                Text("Trials", Modifier.weight(0.7f), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End)
            }
            HorizontalDivider()

            rows.forEach { row ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(row.participant, Modifier.weight(1.2f), style = MaterialTheme.typography.bodySmall)
                    Text(
                        row.preFullAccuracy?.let { "${"%.0f".format(it * 100)}%" } ?: "—",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.End
                    )
                    Text(
                        row.postFullAccuracy?.let { "${"%.0f".format(it * 100)}%" } ?: "—",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.End
                    )
                    Text(
                        row.trialCount.toString(),
                        Modifier.weight(0.7f),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.End
                    )
                }
            }
        }
    }
}

private fun formatPct(score: FieldScore): String =
    if (score.total == 0) "—" else "${"%.0f".format(score.accuracy * 100)}%"

private fun formatCc(score: FieldScore): String =
    if (score.total == 0) "—" else "cc ${"%.2f".format(score.chanceCorrected)}"
