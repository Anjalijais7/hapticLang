package com.anjali.hapticlang.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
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
import androidx.compose.ui.window.Dialog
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
import com.anjali.hapticlang.ui.components.AppCard
import com.anjali.hapticlang.ui.components.AreaLineChart
import com.anjali.hapticlang.ui.components.ChartInfoButton
import com.anjali.hapticlang.ui.components.DropdownPill
import com.anjali.hapticlang.ui.components.ListRow
import com.anjali.hapticlang.ui.components.NestedCard
import com.anjali.hapticlang.ui.components.PillChip
import com.anjali.hapticlang.ui.components.PrimaryLimeButton
import com.anjali.hapticlang.ui.components.RingGauge
import com.anjali.hapticlang.ui.results.ChartInsights
import com.anjali.hapticlang.ui.theme.HapticBorder
import com.anjali.hapticlang.ui.theme.HapticCardBase
import com.anjali.hapticlang.ui.theme.HapticCardGradientBottom
import com.anjali.hapticlang.ui.theme.HapticCardGradientTop
import com.anjali.hapticlang.ui.theme.HapticError
import com.anjali.hapticlang.ui.theme.HapticInactiveTrack
import com.anjali.hapticlang.ui.theme.HapticLime
import com.anjali.hapticlang.ui.theme.HapticLimeBright
import com.anjali.hapticlang.ui.theme.HapticLimeDeep
import com.anjali.hapticlang.ui.theme.HapticNearBlack
import com.anjali.hapticlang.ui.theme.HapticNestedSurface
import com.anjali.hapticlang.ui.theme.HapticSecondaryText
import com.anjali.hapticlang.ui.theme.HapticWhite
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class FieldBarEntry(
    val name: String,
    val pre: FieldScore,
    val post: FieldScore
)

private data class RankedConfusionPair(
    val fieldIndex: Int,
    val fieldName: String,
    val expectedLabel: String,
    val actualLabel: String,
    val count: Int
)

private data class ChartExplanation(
    val title: String,
    val whatItShows: String,
    val howToReadIt: String,
    val whatYourDataSays: String
)

/**
 * Pilot study Results tab: filters, hero overall-recognition card, interactive pill-bar chart,
 * 2x2 RingGauges, PRE/POST participant trend chart, confusion heat-map pager, ranked lists, and clear action.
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

    val openProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        openProgress.snapTo(0f)
        openProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing)
        )
    }
    val animProgress = openProgress.value

    val confusionPagerState = rememberPagerState(pageCount = { 4 })
    val scope = rememberCoroutineScope()
    var activeChartInfo by remember { mutableStateOf<ChartExplanation?>(null) }

    activeChartInfo?.let { info ->
        ChartInfoDialog(
            info = info,
            onDismiss = { activeChartInfo = null }
        )
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            containerColor = HapticCardGradientTop,
            titleContentColor = HapticWhite,
            textContentColor = HapticSecondaryText,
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
                    Text("Delete", color = HapticError, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearConfirmDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = HapticWhite)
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
        // 1. Filters
        ResultsFiltersRow(
            participantOptions = results.participantOptions,
            selectedParticipant = selectedParticipant,
            onSelectParticipant = { selectedParticipant = it },
            deviceModelOptions = results.deviceModelOptions,
            selectedDeviceModel = selectedDeviceModel,
            onSelectDeviceModel = { selectedDeviceModel = it }
        )

        if (results.totalTrials == 0) {
            AppCard(title = "No study results yet") {
                Text(
                    text = "Complete a PRE-training or POST-training round in the Quiz tab to see overall recognition, field accuracy, and confusion heat maps.",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = HapticWhite
                )
                Text(
                    text = "PRACTICE rounds are excluded from Results.",
                    fontSize = 12.sp,
                    color = HapticSecondaryText
                )
            }
        } else {
            // 2. Hero card
            OverallRecognitionHeroCard(
                results = results,
                animProgress = animProgress,
                onShowInfo = {
                    activeChartInfo = ChartExplanation(
                        title = "Overall recognition",
                        whatItShows = "Your full-message accuracy after training compared with before training, along with the 1.4% random chance baseline across all 72 messages.",
                        howToReadIt = "The large number shows POST-training full-message accuracy, and the top badge shows the point change from PRE to POST. A trend line appears on the right once at least two participants have POST rounds.",
                        whatYourDataSays = ChartInsights.overallRecognition(results)
                    )
                }
            )

            // 3. Accuracy by field card
            AccuracyByFieldCard(
                results = results,
                animProgress = animProgress,
                onShowInfo = {
                    activeChartInfo = ChartExplanation(
                        title = "Accuracy by field",
                        whatItShows = "Before-and-after recognition accuracy for each of the four message fields: Urgency, Direction, Distance, and Confirm.",
                        howToReadIt = "Grey bars show PRE scores, lime bars show POST scores, the dashed line marks the 80% target, and each hollow diamond marks random chance. Tap any column to inspect its exact PRE and POST percentages.",
                        whatYourDataSays = ChartInsights.accuracyByField(results)
                    )
                }
            )

            // 4. Per-field accuracy 2x2 RingGauges
            PerFieldAccuracyCard(
                results = results,
                animProgress = animProgress,
                onShowInfo = {
                    activeChartInfo = ChartExplanation(
                        title = "Per-field accuracy",
                        whatItShows = "POST-training accuracy for each individual field—Urgency, Direction, Distance, and Confirm.",
                        howToReadIt = "Each ring fills clockwise toward 100% with the exact percentage inside and correct/total trials below. A lime dot means the field reached the 80% target; a grey dot means it is still below 80%.",
                        whatYourDataSays = ChartInsights.perFieldAccuracy(results)
                    )
                }
            )

            // 5. By participant card
            ByParticipantCard(
                rows = results.participantRows,
                animProgress = animProgress,
                onShowInfo = {
                    activeChartInfo = ChartExplanation(
                        title = "By participant",
                        whatItShows = "Each participant's full-message accuracy before training (PRE) and after training (POST).",
                        howToReadIt = "With two or more participants, grey and lime curves compare PRE vs POST across people. With one participant, paired bars compare that person's PRE and POST full-message scores.",
                        whatYourDataSays = ChartInsights.byParticipant(results.participantRows)
                    )
                }
            )

            // 6. What got mixed up card (heat-map pager)
            WhatGotMixedUpCard(
                results = results,
                pagerState = confusionPagerState,
                onShowInfo = {
                    activeChartInfo = ChartExplanation(
                        title = "What got mixed up",
                        whatItShows = "A confusion matrix for each message field showing how often each played value was recognized correctly or mistaken for another choice.",
                        howToReadIt = "Rows show what was played and columns show what the person chose. Bright outlined cells along the diagonal are correct answers; highlighted off-diagonal cells show mix-ups.",
                        whatYourDataSays = ChartInsights.whatGotMixedUp(
                            results = results,
                            fieldIndex = confusionPagerState.currentPage
                        )
                    )
                }
            )

            // 7. Most confused pairs & Participants lists
            MostConfusedPairsCard(
                results = results,
                onSelectFieldPage = { fieldIndex ->
                    scope.launch { confusionPagerState.animateScrollToPage(fieldIndex) }
                },
                onShowInfo = {
                    activeChartInfo = ChartExplanation(
                        title = "Most confused pairs",
                        whatItShows = "The top off-diagonal mix-ups ranked across all four message fields.",
                        howToReadIt = "Each row reads as Played → Chosen, along with the field and mistake count. Tap any row to jump straight to that field's confusion matrix above.",
                        whatYourDataSays = ChartInsights.mostConfusedPairs(results)
                    )
                }
            )

            ParticipantsListCard(
                rows = results.participantRows,
                selectedParticipant = selectedParticipant,
                onToggleParticipant = { participant ->
                    selectedParticipant = if (selectedParticipant == participant) null else participant
                },
                onShowInfo = {
                    activeChartInfo = ChartExplanation(
                        title = "Participants",
                        whatItShows = "A summary list of every participant in the current view with their PRE and POST full-message scores and total study trials.",
                        howToReadIt = "Each row shows PRE to POST full-message accuracy and trial count, with the point change on the right. Tap a participant to filter all charts to that person, or tap again to clear.",
                        whatYourDataSays = ChartInsights.participantsList(
                            rows = results.participantRows,
                            selectedParticipant = selectedParticipant
                        )
                    )
                }
            )
        }

        // 8. Footer
        if (results.anyPostFeedbackShown) {
            Text(
                text = "Some post-training rounds showed feedback after each trial.",
                fontSize = 12.sp,
                color = HapticLime
            )
        }

        if (results.extraRoundsIgnoredCount > 0) {
            val roundWord = if (results.extraRoundsIgnoredCount == 1) "round was" else "rounds were"
            Text(
                text = "${results.extraRoundsIgnoredCount} extra $roundWord not counted (only each participant's first PRE and latest POST round are used).",
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = HapticSecondaryText
            )
        }

        val totalPeopleWord = if (results.totalParticipants == 1) "participant" else "participants"
        val pairedPeopleWord = if (results.pairedParticipantCount == 1) "participant" else "participants"
        Text(
            text = "Pilot study: ${results.totalParticipants} $totalPeopleWord, ${results.totalTrials} trials (${results.pairedParticipantCount} $pairedPeopleWord with both PRE and POST). Results are indicative, not statistically conclusive.",
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = HapticSecondaryText
        )

        OutlinedButton(
            onClick = { showClearConfirmDialog = true },
            enabled = records.isNotEmpty(),
            shape = CircleShape,
            border = BorderStroke(
                width = 1.dp,
                color = if (records.isNotEmpty()) HapticError else HapticInactiveTrack
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text(
                text = "Clear all quiz data",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (records.isNotEmpty()) HapticError else HapticSecondaryText
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultsFiltersRow(
    participantOptions: List<String>,
    selectedParticipant: String?,
    onSelectParticipant: (String?) -> Unit,
    deviceModelOptions: List<String>,
    selectedDeviceModel: String?,
    onSelectDeviceModel: (String?) -> Unit
) {
    var participantExpanded by remember { mutableStateOf(false) }
    var deviceExpanded by remember { mutableStateOf(false) }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box {
            DropdownPill(
                text = selectedParticipant ?: "All participants",
                selected = selectedParticipant != null,
                onClick = { participantExpanded = true }
            )
            DropdownMenu(
                expanded = participantExpanded,
                onDismissRequest = { participantExpanded = false },
                containerColor = HapticNestedSurface
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "All participants",
                            fontSize = 14.sp,
                            color = if (selectedParticipant == null) HapticLime else HapticWhite
                        )
                    },
                    onClick = {
                        onSelectParticipant(null)
                        participantExpanded = false
                    }
                )
                participantOptions.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option,
                                fontSize = 14.sp,
                                color = if (selectedParticipant == option) HapticLime else HapticWhite
                            )
                        },
                        onClick = {
                            onSelectParticipant(option)
                            participantExpanded = false
                        }
                    )
                }
            }
        }

        if (deviceModelOptions.size > 1) {
            Box {
                DropdownPill(
                    text = selectedDeviceModel ?: "All devices",
                    selected = selectedDeviceModel != null,
                    onClick = { deviceExpanded = true }
                )
                DropdownMenu(
                    expanded = deviceExpanded,
                    onDismissRequest = { deviceExpanded = false },
                    containerColor = HapticNestedSurface
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "All devices",
                                fontSize = 14.sp,
                                color = if (selectedDeviceModel == null) HapticLime else HapticWhite
                            )
                        },
                        onClick = {
                            onSelectDeviceModel(null)
                            deviceExpanded = false
                        }
                    )
                    deviceModelOptions.forEach { model ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = model,
                                    fontSize = 14.sp,
                                    color = if (selectedDeviceModel == model) HapticLime else HapticWhite
                                )
                            },
                            onClick = {
                                onSelectDeviceModel(model)
                                deviceExpanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverallRecognitionHeroCard(
    results: StudyResults,
    animProgress: Float,
    onShowInfo: () -> Unit
) {
    val pre = if (results.pairedParticipantCount > 0) {
        results.pairedPreSummary.fullMessage
    } else {
        results.preSummary.fullMessage
    }
    val post = results.pairedPostSummary.fullMessage
    val deltaPts = ResultsAnalyzer.deltaPercentPoints(pre, post)

    val chipText = when {
        deltaPts != null -> {
            val rounded = deltaPts.roundToInt()
            val sign = if (rounded >= 0) "+" else ""
            "$sign$rounded pts"
        }
        post.total > 0 -> "POST ${post.correct}/${post.total}"
        else -> "PRE ${pre.correct}/${pre.total}"
    }
    val chipDotColor = if (deltaPts != null && deltaPts < 0) HapticError else HapticLime

    val postPoints = results.participantRows
        .filter { it.preFullAccuracy != null && it.postFullAccuracy != null }
        .mapNotNull { it.postFullAccuracy?.toFloat() }
    val showSparkline = postPoints.size >= 2

    AppCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PillChip(
                text = chipText,
                showDot = true,
                dotColor = chipDotColor
            )
            ChartInfoButton(onClick = onShowInfo)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = if (showSparkline) 12.dp else 0.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Overall recognition",
                    fontSize = 13.sp,
                    color = HapticSecondaryText
                )
                val displayNumber = if (post.total > 0) {
                    "${(post.accuracy * 100 * animProgress).roundToInt()}%"
                } else {
                    "—"
                }
                Text(
                    text = displayNumber,
                    fontSize = 40.sp,
                    lineHeight = 44.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HapticWhite
                )
                Text(
                    text = "Chance ${"%.1f".format(post.chanceFloor * 100)}% • PRE ${formatPct(pre)}",
                    fontSize = 12.sp,
                    color = HapticSecondaryText
                )
            }

            if (showSparkline) {
                Column(
                    modifier = Modifier.width(120.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AreaLineChart(
                        points = postPoints,
                        height = 56.dp,
                        progress = animProgress
                    )
                    Text(
                        text = "POST trend",
                        fontSize = 12.sp,
                        color = HapticSecondaryText
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccuracyByFieldCard(
    results: StudyResults,
    animProgress: Float,
    onShowInfo: () -> Unit
) {
    val preSrc = if (results.pairedParticipantCount > 0) results.pairedPreSummary else results.preSummary
    val postSrc = results.pairedPostSummary
    val entries = remember(results) {
        listOf(
            FieldBarEntry("Urgency", preSrc.urgency, postSrc.urgency),
            FieldBarEntry("Direction", preSrc.direction, postSrc.direction),
            FieldBarEntry("Distance", preSrc.distance, postSrc.distance),
            FieldBarEntry("Confirm", preSrc.confirm, postSrc.confirm)
        )
    }

    val bestPostIndex = remember(entries) {
        entries.indices
            .filter { entries[it].post.total > 0 }
            .maxByOrNull { entries[it].post.accuracy }
            ?: 0
    }
    var selectedIndex by remember(bestPostIndex) { mutableIntStateOf(bestPostIndex) }
    val safeSelected = selectedIndex.coerceIn(0, entries.lastIndex)

    val textMeasurer = rememberTextMeasurer()
    val axisStyle = TextStyle(color = HapticSecondaryText, fontSize = 12.sp)
    val fieldStyle = TextStyle(color = HapticSecondaryText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    val selectedFieldStyle = TextStyle(color = HapticWhite, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    val valueStyle = TextStyle(color = HapticWhite, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    val tooltipStyle = TextStyle(color = HapticNearBlack, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)

    AppCard(
        title = "Accuracy by field",
        headerAction = { ChartInfoButton(onClick = onShowInfo) }
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LegendItem(label = "PRE") {
                Box(
                    modifier = Modifier
                        .size(width = 10.dp, height = 10.dp)
                        .clip(CircleShape)
                        .background(HapticInactiveTrack)
                )
            }
            LegendItem(label = "POST") {
                Box(
                    modifier = Modifier
                        .size(width = 10.dp, height = 10.dp)
                        .clip(CircleShape)
                        .background(HapticLime)
                )
            }
            LegendItem(label = "80% target") {
                Canvas(modifier = Modifier.size(width = 16.dp, height = 10.dp)) {
                    drawLine(
                        color = HapticWhite,
                        start = Offset(0f, size.height / 2f),
                        end = Offset(size.width, size.height / 2f),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
                    )
                }
            }
            LegendItem(label = "Chance") {
                Canvas(modifier = Modifier.size(10.dp)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = 4.dp.toPx()
                    val diamond = Path().apply {
                        moveTo(cx, cy - r)
                        lineTo(cx + r, cy)
                        lineTo(cx, cy + r)
                        lineTo(cx - r, cy)
                        close()
                    }
                    drawPath(diamond, color = HapticWhite, style = Stroke(width = 1.5.dp.toPx()))
                }
            }
        }

        val chartHeight = 210.dp
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val leftPad = 38.dp.toPx()
                val topPad = 36.dp.toPx()
                val bottomPad = 42.dp.toPx()
                val chartW = (size.width - leftPad).coerceAtLeast(1f)
                val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                // Horizontal axis guides & 0/50/100 labels
                listOf(0f, 0.5f, 1.0f).forEach { level ->
                    val y = topPad + chartH * (1f - level)
                    drawLine(
                        color = HapticBorder,
                        start = Offset(leftPad, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                    val measured = textMeasurer.measure("${(level * 100).toInt()}%", axisStyle)
                    drawText(measured, topLeft = Offset(0f, y - measured.size.height / 2f))
                }

                // Dashed white 80% target line
                val targetY = topPad + chartH * (1f - 0.8f)
                drawLine(
                    color = HapticWhite.copy(alpha = 0.78f),
                    start = Offset(leftPad, targetY),
                    end = Offset(size.width, targetY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
                )

                val colW = chartW / entries.size
                val barW = (colW * 0.34f).coerceIn(14.dp.toPx(), 24.dp.toPx())
                val barRadius = CornerRadius(barW / 2f, barW / 2f)
                val overlapShift = barW * 0.24f

                entries.forEachIndexed { index, entry ->
                    val colCenter = leftPad + (index + 0.5f) * colW
                    val isSelected = index == safeSelected

                    // Subtle tall background capsule
                    drawRoundRect(
                        color = HapticInactiveTrack.copy(alpha = 0.25f),
                        topLeft = Offset(colCenter - barW * 0.7f, topPad),
                        size = Size(barW * 1.4f, chartH),
                        cornerRadius = CornerRadius(barW * 0.7f, barW * 0.7f)
                    )

                    // PRE pill bar behind (gray)
                    if (entry.pre.total > 0) {
                        val h = (chartH * entry.pre.accuracy.toFloat().coerceIn(0f, 1f) * animProgress)
                            .coerceAtLeast(barW * 0.6f)
                        val barTop = topPad + chartH - h
                        drawRoundRect(
                            color = Color(0xFF4A4A4A).copy(alpha = 0.85f),
                            topLeft = Offset(colCenter - barW / 2f - overlapShift, barTop),
                            size = Size(barW, h),
                            cornerRadius = barRadius
                        )
                    }

                    // POST pill bar in front (lime)
                    if (entry.post.total > 0) {
                        val h = (chartH * entry.post.accuracy.toFloat().coerceIn(0f, 1f) * animProgress)
                            .coerceAtLeast(barW * 0.6f)
                        val barTop = topPad + chartH - h
                        val alpha = if (isSelected) 1f else 0.82f
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    HapticLimeBright.copy(alpha = alpha),
                                    HapticLime.copy(alpha = alpha),
                                    HapticLimeDeep.copy(alpha = alpha)
                                ),
                                startY = barTop,
                                endY = barTop + h
                            ),
                            topLeft = Offset(colCenter - barW / 2f + overlapShift, barTop),
                            size = Size(barW, h),
                            cornerRadius = barRadius
                        )
                        if (isSelected) {
                            drawRoundRect(
                                color = HapticWhite.copy(alpha = 0.55f),
                                topLeft = Offset(colCenter - barW / 2f + overlapShift, barTop),
                                size = Size(barW, h),
                                cornerRadius = barRadius,
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                    }

                    // Hollow diamond at chance level
                    val chanceY = topPad + chartH * (1f - entry.pre.chanceFloor.toFloat().coerceIn(0f, 1f))
                    val dR = 4.5.dp.toPx()
                    val diamond = Path().apply {
                        moveTo(colCenter, chanceY - dR)
                        lineTo(colCenter + dR, chanceY)
                        lineTo(colCenter, chanceY + dR)
                        lineTo(colCenter - dR, chanceY)
                        close()
                    }
                    drawPath(diamond, color = HapticCardBase)
                    drawPath(diamond, color = HapticWhite, style = Stroke(width = 1.6.dp.toPx()))

                    // Field name & value label under the bars
                    val measuredField = textMeasurer.measure(
                        entry.name,
                        if (isSelected) selectedFieldStyle else fieldStyle
                    )
                    drawText(
                        measuredField,
                        topLeft = Offset(
                            x = (colCenter - measuredField.size.width / 2f)
                                .coerceIn(leftPad, (size.width - measuredField.size.width).coerceAtLeast(leftPad)),
                            y = topPad + chartH + 6.dp.toPx()
                        )
                    )

                    val postValText = if (entry.post.total > 0) formatPct(entry.post) else formatPct(entry.pre)
                    val measuredVal = textMeasurer.measure(postValText, valueStyle)
                    drawText(
                        measuredVal,
                        topLeft = Offset(
                            x = (colCenter - measuredVal.size.width / 2f)
                                .coerceIn(leftPad, (size.width - measuredVal.size.width).coerceAtLeast(leftPad)),
                            y = topPad + chartH + 22.dp.toPx()
                        )
                    )
                }

                // Tooltip bubble above selected field
                val selectedEntry = entries[safeSelected]
                val selColCenter = leftPad + (safeSelected + 0.5f) * colW
                val highestBarRatio = maxOf(
                    if (selectedEntry.pre.total > 0) selectedEntry.pre.accuracy.toFloat() else 0f,
                    if (selectedEntry.post.total > 0) selectedEntry.post.accuracy.toFloat() else 0f
                ).coerceIn(0f, 1f) * animProgress
                val barPeakY = topPad + chartH * (1f - highestBarRatio)
                val tooltipText = if (selectedEntry.post.total > 0) {
                    "PRE ${formatPct(selectedEntry.pre)} to POST ${formatPct(selectedEntry.post)}"
                } else {
                    "PRE ${formatPct(selectedEntry.pre)} (POST not done yet)"
                }
                val measuredTip = textMeasurer.measure(tooltipText, tooltipStyle)
                val tipPadH = 10.dp.toPx()
                val tipPadV = 4.dp.toPx()
                val tipW = measuredTip.size.width + tipPadH * 2
                val tipH = measuredTip.size.height + tipPadV * 2
                val tipX = (selColCenter - tipW / 2f)
                    .coerceIn(leftPad, (size.width - tipW).coerceAtLeast(leftPad))
                val tipY = (barPeakY - tipH - 8.dp.toPx()).coerceAtLeast(0f)

                drawRoundRect(
                    color = HapticWhite,
                    topLeft = Offset(tipX, tipY),
                    size = Size(tipW, tipH),
                    cornerRadius = CornerRadius(tipH / 2f, tipH / 2f)
                )
                val pointerX = selColCenter.coerceIn(tipX + 8.dp.toPx(), tipX + tipW - 8.dp.toPx())
                val pointer = Path().apply {
                    moveTo(pointerX - 4.dp.toPx(), tipY + tipH - 1f)
                    lineTo(pointerX + 4.dp.toPx(), tipY + tipH - 1f)
                    lineTo(pointerX, tipY + tipH + 5.dp.toPx())
                    close()
                }
                drawPath(pointer, color = HapticWhite)
                drawText(
                    measuredTip,
                    topLeft = Offset(tipX + tipPadH, tipY + tipPadV)
                )
            }

            // Invisible 4-column tap overlay (>= 48dp hit area per column)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 38.dp)
            ) {
                entries.forEachIndexed { index, _ ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { selectedIndex = index }
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendItem(
    label: String,
    indicator: @Composable () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        indicator()
        Text(
            text = label,
            fontSize = 12.sp,
            color = HapticSecondaryText
        )
    }
}

@Composable
private fun PerFieldAccuracyCard(
    results: StudyResults,
    animProgress: Float,
    onShowInfo: () -> Unit
) {
    val post = results.pairedPostSummary
    val items = listOf(
        "Urgency" to post.urgency,
        "Direction" to post.direction,
        "Distance" to post.distance,
        "Confirm" to post.confirm
    )

    AppCard(
        title = "Per-field accuracy",
        headerAction = { ChartInfoButton(onClick = onShowInfo) }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items.take(2).forEach { (name, score) ->
                    RingGauge(
                        progress = if (score.total > 0) score.accuracy.toFloat() * animProgress else 0f,
                        centerText = if (score.total > 0) {
                            "${(score.accuracy * 100 * animProgress).roundToInt()}%"
                        } else {
                            "—"
                        },
                        label = "$name (${score.correct}/${score.total})",
                        dotColor = if (score.total > 0 && !ResultsAnalyzer.reachesTarget(score)) {
                            HapticSecondaryText
                        } else {
                            HapticLime
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items.drop(2).forEach { (name, score) ->
                    RingGauge(
                        progress = if (score.total > 0) score.accuracy.toFloat() * animProgress else 0f,
                        centerText = if (score.total > 0) {
                            "${(score.accuracy * 100 * animProgress).roundToInt()}%"
                        } else {
                            "—"
                        },
                        label = "$name (${score.correct}/${score.total})",
                        dotColor = if (score.total > 0 && !ResultsAnalyzer.reachesTarget(score)) {
                            HapticSecondaryText
                        } else {
                            HapticLime
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ByParticipantCard(
    rows: List<ParticipantRow>,
    animProgress: Float,
    onShowInfo: () -> Unit
) {
    val textMeasurer = rememberTextMeasurer()
    val axisStyle = TextStyle(color = HapticSecondaryText, fontSize = 12.sp)
    val preValueStyle = TextStyle(color = HapticSecondaryText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    val postValueStyle = TextStyle(color = HapticWhite, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)

    AppCard(
        title = "By participant",
        headerAction = { ChartInfoButton(onClick = onShowInfo) }
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LegendItem(label = "PRE full-msg") {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(HapticSecondaryText)
                )
            }
            LegendItem(label = "POST full-msg") {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(HapticLime)
                )
            }
        }

        if (rows.size >= 2) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp)
            ) {
                val leftPad = 38.dp.toPx()
                val rightPad = 14.dp.toPx()
                val topPad = 20.dp.toPx()
                val bottomPad = 28.dp.toPx()
                val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                listOf(0f, 0.5f, 1.0f).forEach { level ->
                    val y = topPad + chartH * (1f - level)
                    drawLine(
                        color = HapticBorder,
                        start = Offset(leftPad, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                    val measured = textMeasurer.measure("${(level * 100).toInt()}%", axisStyle)
                    drawText(measured, topLeft = Offset(0f, y - measured.size.height / 2f))
                }

                val stepX = chartW / (rows.size - 1)
                val preCoords = mutableListOf<Pair<Offset, Double>>()
                val postCoords = mutableListOf<Pair<Offset, Double>>()

                rows.forEachIndexed { idx, row ->
                    val x = leftPad + idx * stepX
                    row.preFullAccuracy?.let { acc ->
                        val y = topPad + chartH * (1f - acc.toFloat().coerceIn(0f, 1f) * animProgress)
                        preCoords.add(Offset(x, y) to acc)
                    }
                    if (row.preFullAccuracy != null && row.postFullAccuracy != null) {
                        val acc = row.postFullAccuracy
                        val y = topPad + chartH * (1f - acc.toFloat().coerceIn(0f, 1f) * animProgress)
                        postCoords.add(Offset(x, y) to acc)
                    }

                    val measuredName = textMeasurer.measure(row.participant, axisStyle)
                    drawText(
                        measuredName,
                        topLeft = Offset(
                            x = (x - measuredName.size.width / 2f)
                                .coerceIn(leftPad, (size.width - measuredName.size.width).coerceAtLeast(leftPad)),
                            y = topPad + chartH + 8.dp.toPx()
                        )
                    )
                }

                // Draw PRE gray smooth line
                if (preCoords.size >= 2) {
                    val prePath = smoothPath(preCoords.map { it.first })
                    drawPath(
                        path = prePath,
                        color = HapticSecondaryText,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                // Draw POST lime smooth line with gradient fill
                if (postCoords.size >= 2) {
                    val postPoints = postCoords.map { it.first }
                    val postPath = smoothPath(postPoints)
                    val fillPath = Path().apply {
                        addPath(postPath)
                        lineTo(postPoints.last().x, topPad + chartH)
                        lineTo(postPoints.first().x, topPad + chartH)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(HapticLime.copy(alpha = 0.32f), Color.Transparent),
                            startY = topPad,
                            endY = topPad + chartH
                        )
                    )
                    drawPath(
                        path = postPath,
                        color = HapticLime,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                // Markers & value labels
                preCoords.forEach { (pt, acc) ->
                    drawCircle(color = HapticCardBase, radius = 4.5.dp.toPx(), center = pt)
                    drawCircle(color = HapticSecondaryText, radius = 3.5.dp.toPx(), center = pt)
                    val measuredVal = textMeasurer.measure("${(acc * 100).roundToInt()}%", preValueStyle)
                    drawText(
                        measuredVal,
                        topLeft = Offset(
                            x = (pt.x - measuredVal.size.width / 2f)
                                .coerceIn(leftPad, (size.width - measuredVal.size.width).coerceAtLeast(leftPad)),
                            y = (pt.y + 6.dp.toPx()).coerceAtMost(topPad + chartH - measuredVal.size.height)
                        )
                    )
                }
                postCoords.forEach { (pt, acc) ->
                    drawCircle(color = HapticLime, radius = 5.dp.toPx(), center = pt)
                    drawCircle(color = HapticWhite, radius = 2.5.dp.toPx(), center = pt)
                    val measuredVal = textMeasurer.measure("${(acc * 100).roundToInt()}%", postValueStyle)
                    drawText(
                        measuredVal,
                        topLeft = Offset(
                            x = (pt.x - measuredVal.size.width / 2f)
                                .coerceIn(leftPad, (size.width - measuredVal.size.width).coerceAtLeast(leftPad)),
                            y = (pt.y - measuredVal.size.height - 5.dp.toPx()).coerceAtLeast(0f)
                        )
                    )
                }
            }
        } else {
            // Fewer than 2 participants: show PRE bar, and POST bar only when both PRE and POST exist
            val single = rows.firstOrNull()
            if (single != null) {
                val showPostBar = single.preFullAccuracy != null && single.postFullAccuracy != null
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                ) {
                    val leftPad = 38.dp.toPx()
                    val topPad = 24.dp.toPx()
                    val bottomPad = 32.dp.toPx()
                    val chartW = (size.width - leftPad).coerceAtLeast(1f)
                    val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                    listOf(0f, 0.5f, 1.0f).forEach { level ->
                        val y = topPad + chartH * (1f - level)
                        drawLine(
                            color = HapticBorder,
                            start = Offset(leftPad, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx()
                        )
                        val measured = textMeasurer.measure("${(level * 100).toInt()}%", axisStyle)
                        drawText(measured, topLeft = Offset(0f, y - measured.size.height / 2f))
                    }

                    val barW = 28.dp.toPx()
                    val radius = CornerRadius(barW / 2f, barW / 2f)
                    val pairGap = 24.dp.toPx()
                    val centerX = leftPad + chartW / 2f
                    val preLeft = if (showPostBar) centerX - barW - pairGap / 2f else centerX - barW / 2f
                    val postLeft = centerX + pairGap / 2f

                    // Background capsule tracks
                    drawRoundRect(
                        color = HapticInactiveTrack.copy(alpha = 0.25f),
                        topLeft = Offset(preLeft, topPad),
                        size = Size(barW, chartH),
                        cornerRadius = radius
                    )
                    if (showPostBar) {
                        drawRoundRect(
                            color = HapticInactiveTrack.copy(alpha = 0.25f),
                            topLeft = Offset(postLeft, topPad),
                            size = Size(barW, chartH),
                            cornerRadius = radius
                        )
                    }

                    single.preFullAccuracy?.let { acc ->
                        val h = (chartH * acc.toFloat().coerceIn(0f, 1f) * animProgress).coerceAtLeast(barW * 0.6f)
                        val barTop = topPad + chartH - h
                        drawRoundRect(
                            color = Color(0xFF4A4A4A).copy(alpha = 0.85f),
                            topLeft = Offset(preLeft, barTop),
                            size = Size(barW, h),
                            cornerRadius = radius
                        )
                        val txt = textMeasurer.measure("${(acc * 100).roundToInt()}%", preValueStyle)
                        drawText(
                            txt,
                            topLeft = Offset(
                                preLeft + (barW - txt.size.width) / 2f,
                                (barTop - txt.size.height - 4.dp.toPx()).coerceAtLeast(0f)
                            )
                        )
                    }

                    if (showPostBar) {
                        val acc = single.postFullAccuracy
                        val h = (chartH * acc.toFloat().coerceIn(0f, 1f) * animProgress).coerceAtLeast(barW * 0.6f)
                        val barTop = topPad + chartH - h
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(HapticLimeBright, HapticLime, HapticLimeDeep),
                                startY = barTop,
                                endY = barTop + h
                            ),
                            topLeft = Offset(postLeft, barTop),
                            size = Size(barW, h),
                            cornerRadius = radius
                        )
                        val txt = textMeasurer.measure("${(acc * 100).roundToInt()}%", postValueStyle)
                        drawText(
                            txt,
                            topLeft = Offset(
                                postLeft + (barW - txt.size.width) / 2f,
                                (barTop - txt.size.height - 4.dp.toPx()).coerceAtLeast(0f)
                            )
                        )
                    }

                    val preLabel = textMeasurer.measure("PRE", axisStyle)
                    drawText(
                        preLabel,
                        topLeft = Offset(preLeft + (barW - preLabel.size.width) / 2f, topPad + chartH + 8.dp.toPx())
                    )
                    if (showPostBar) {
                        val postLabel = textMeasurer.measure("POST", axisStyle)
                        drawText(
                            postLabel,
                            topLeft = Offset(postLeft + (barW - postLabel.size.width) / 2f, topPad + chartH + 8.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}

private fun smoothPath(points: List<Offset>): Path = Path().apply {
    moveTo(points.first().x, points.first().y)
    for (i in 0 until points.lastIndex) {
        val p0 = points[i]
        val p1 = points[i + 1]
        val midX = (p0.x + p1.x) / 2f
        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
    }
}

@Composable
private fun WhatGotMixedUpCard(
    results: StudyResults,
    pagerState: PagerState,
    onShowInfo: () -> Unit
) {
    val combined = results.combinedSummary
    val fieldNames = listOf("Urgency", "Direction", "Distance", "Confirm")
    val scope = rememberCoroutineScope()

    AppCard(
        title = "What got mixed up",
        headerAction = { ChartInfoButton(onClick = onShowInfo) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            fieldNames.forEachIndexed { index, name ->
                PillChip(
                    text = name,
                    selected = pagerState.currentPage == index,
                    onClick = { scope.launch { pagerState.animateScrollToPage(index) } }
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            when (page) {
                0 -> ConfusionHeatmapPage(
                    matrix = combined.urgencyConfusion,
                    shortLabel = ::urgencyShortLabel
                )
                1 -> ConfusionHeatmapPage(
                    matrix = combined.directionConfusion,
                    shortLabel = ::directionShortLabel
                )
                2 -> ConfusionHeatmapPage(
                    matrix = combined.distanceConfusion,
                    shortLabel = ::distanceShortLabel
                )
                else -> ConfusionHeatmapPage(
                    matrix = combined.confirmConfusion,
                    shortLabel = ::confirmShortLabel
                )
            }
        }
    }
}

@Composable
private fun <T : Enum<T>> ConfusionHeatmapPage(
    matrix: ConfusionMatrix<T>,
    shortLabel: (T) -> String
) {
    val maxCount = matrix.counts.flatten().maxOrNull()?.coerceAtLeast(1) ?: 1
    val insight = ResultsAnalyzer.formatMostConfusedSentence(matrix, shortLabel)
    val cellShape = RoundedCornerShape(10.dp)

    NestedCard(contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Rows = played • Columns = chosen",
                fontSize = 12.sp,
                color = HapticSecondaryText
            )

            // Column headers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Spacer(modifier = Modifier.weight(1f))
                matrix.labels.forEach { colLabel ->
                    Text(
                        text = shortLabel(colLabel),
                        modifier = Modifier.weight(1f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = HapticSecondaryText,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Matrix rows
            matrix.labels.forEachIndexed { r, rowLabel ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = shortLabel(rowLabel),
                        modifier = Modifier.weight(1f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = HapticWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    matrix.labels.forEachIndexed { c, _ ->
                        val count = matrix.counts[r][c]
                        val ratio = (count.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f)
                        val cellBg = if (count == 0) {
                            HapticNestedSurface
                        } else {
                            lerp(HapticNestedSurface, HapticLime, 0.22f + ratio * 0.78f)
                        }
                        val textColor = if (count > 0 && ratio > 0.35f) HapticNearBlack else HapticWhite
                        val isDiagonal = r == c

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(cellShape)
                                .background(cellBg, cellShape)
                                .then(
                                    if (isDiagonal) {
                                        Modifier.border(
                                            width = 1.5.dp,
                                            color = if (count > 0) HapticWhite else HapticWhite.copy(alpha = 0.55f),
                                            shape = cellShape
                                        )
                                    } else {
                                        Modifier.border(1.dp, HapticBorder, cellShape)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = count.toString(),
                                fontSize = 13.sp,
                                fontWeight = if (isDiagonal || count > 0) FontWeight.Bold else FontWeight.Normal,
                                color = textColor
                            )
                        }
                    }
                }
            }

            Text(
                text = insight,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = if (ResultsAnalyzer.mostConfusedPair(matrix) != null) HapticWhite else HapticSecondaryText
            )
        }
    }
}

@Composable
private fun MostConfusedPairsCard(
    results: StudyResults,
    onSelectFieldPage: (Int) -> Unit,
    onShowInfo: () -> Unit
) {
    val topPairs = remember(results) {
        buildList {
            addAll(collectConfusedPairs(0, "Urgency", results.combinedSummary.urgencyConfusion, ::urgencyShortLabel))
            addAll(collectConfusedPairs(1, "Direction", results.combinedSummary.directionConfusion, ::directionShortLabel))
            addAll(collectConfusedPairs(2, "Distance", results.combinedSummary.distanceConfusion, ::distanceShortLabel))
            addAll(collectConfusedPairs(3, "Confirm", results.combinedSummary.confirmConfusion, ::confirmShortLabel))
        }
            .sortedByDescending { it.count }
            .take(5)
    }

    AppCard(
        title = "Most confused pairs",
        headerAction = { ChartInfoButton(onClick = onShowInfo) }
    ) {
        if (topPairs.isEmpty()) {
            ListRow(
                title = "No mistakes recorded",
                subtitle = "Every field matched what was played"
            )
        } else {
            topPairs.forEach { pair ->
                val unit = if (pair.count == 1) "time" else "times"
                ListRow(
                    title = "${pair.expectedLabel} → ${pair.actualLabel}",
                    subtitle = "${pair.fieldName} • Mistaken ${pair.count} $unit",
                    trailingText = "${pair.count}x",
                    onClick = { onSelectFieldPage(pair.fieldIndex) }
                )
            }
        }
    }
}

@Composable
private fun ParticipantsListCard(
    rows: List<ParticipantRow>,
    selectedParticipant: String?,
    onToggleParticipant: (String) -> Unit,
    onShowInfo: () -> Unit
) {
    AppCard(
        title = "Participants",
        headerAction = { ChartInfoButton(onClick = onShowInfo) }
    ) {
        rows.forEach { row ->
            val prePct = row.preFullAccuracy?.let { "${(it * 100).roundToInt()}%" } ?: "—"
            val postPct = row.postFullAccuracy?.let { "${(it * 100).roundToInt()}%" } ?: "—"
            val delta = if (row.preFullAccuracy != null && row.postFullAccuracy != null) {
                val diff = ((row.postFullAccuracy - row.preFullAccuracy) * 100.0).roundToInt()
                val sign = if (diff >= 0) "+" else ""
                "$sign$diff pts"
            } else {
                null
            }
            val titleSuffix = if (selectedParticipant == row.participant) " (filtered)" else ""
            val subtitle = when {
                row.preFullAccuracy != null && row.postFullAccuracy == null ->
                    "PRE $prePct • POST not done yet • ${row.trialCount} trials"
                row.preFullAccuracy == null && row.postFullAccuracy != null ->
                    "PRE — • POST $postPct • ${row.trialCount} trials"
                else ->
                    "PRE $prePct to POST $postPct • ${row.trialCount} trials"
            }
            val trailing = when {
                delta != null -> delta
                row.preFullAccuracy != null -> prePct
                else -> postPct
            }
            ListRow(
                title = "${row.participant}$titleSuffix",
                subtitle = subtitle,
                trailingText = trailing,
                onClick = { onToggleParticipant(row.participant) }
            )
        }
    }
}

@Composable
private fun ChartInfoDialog(
    info: ChartExplanation,
    onDismiss: () -> Unit
) {
    val dialogShape = RoundedCornerShape(28.dp)
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, HapticBorder, dialogShape),
            shape = dialogShape,
            color = HapticCardGradientTop
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(HapticCardGradientTop, HapticCardGradientBottom)
                        )
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = info.title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HapticWhite
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "WHAT IT SHOWS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = HapticLime
                    )
                    Text(
                        text = info.whatItShows,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = HapticWhite
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "HOW TO READ IT",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = HapticLime
                    )
                    Text(
                        text = info.howToReadIt,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = HapticSecondaryText
                    )
                }

                NestedCard(contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "WHAT YOUR DATA SAYS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = HapticLime
                        )
                        Text(
                            text = info.whatYourDataSays,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.Medium,
                            color = HapticWhite
                        )
                    }
                }

                PrimaryLimeButton(
                    text = "Close",
                    onClick = onDismiss
                )
            }
        }
    }
}

private fun <T : Enum<T>> collectConfusedPairs(
    fieldIndex: Int,
    fieldName: String,
    matrix: ConfusionMatrix<T>,
    shortLabel: (T) -> String
): List<RankedConfusionPair> {
    val result = mutableListOf<RankedConfusionPair>()
    for (r in matrix.labels.indices) {
        for (c in matrix.labels.indices) {
            if (r == c) continue
            val count = matrix.counts[r][c]
            if (count > 0) {
                result.add(
                    RankedConfusionPair(
                        fieldIndex = fieldIndex,
                        fieldName = fieldName,
                        expectedLabel = shortLabel(matrix.labels[r]),
                        actualLabel = shortLabel(matrix.labels[c]),
                        count = count
                    )
                )
            }
        }
    }
    return result
}

private fun urgencyShortLabel(u: Urgency): String = when (u) {
    Urgency.LOW -> "Low"
    Urgency.MEDIUM -> "Med"
    Urgency.HIGH -> "High"
}

private fun directionShortLabel(d: Direction): String = when (d) {
    Direction.LEFT -> "Left"
    Direction.RIGHT -> "Right"
    Direction.STRAIGHT -> "Straight"
    Direction.TURN_AROUND -> "Turn"
}

private fun distanceShortLabel(d: Distance): String = when (d) {
    Distance.FAR -> "Far"
    Distance.MID -> "Mid"
    Distance.NEAR -> "Near"
}

private fun confirmShortLabel(c: Confirm): String = when (c) {
    Confirm.NONE -> "No"
    Confirm.ACTION_REQUIRED -> "Yes"
}

private fun formatPct(score: FieldScore): String =
    if (score.total == 0) "—" else "${(score.accuracy * 100).roundToInt()}%"
