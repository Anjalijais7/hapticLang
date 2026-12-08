package com.anjali.hapticlang.ui.screens

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anjali.hapticlang.data.ProfileStore
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.domain.quiz.CaseState
import com.anjali.hapticlang.domain.quiz.ElementWeakness
import com.anjali.hapticlang.domain.quiz.FieldScore
import com.anjali.hapticlang.domain.quiz.HoldingType
import com.anjali.hapticlang.domain.quiz.QuizEngine
import com.anjali.hapticlang.domain.quiz.QuizRecord
import com.anjali.hapticlang.domain.quiz.QuizRoundType
import com.anjali.hapticlang.domain.quiz.WeaknessModel
import com.anjali.hapticlang.ui.HapticUiState
import com.anjali.hapticlang.ui.PlaybackState
import com.anjali.hapticlang.ui.QuizPhase
import com.anjali.hapticlang.ui.components.PillChip
import com.anjali.hapticlang.ui.components.QuizAnswerPill
import com.anjali.hapticlang.ui.components.QuizAnswerVisualState
import com.anjali.hapticlang.ui.components.hapticSwitchColors
import com.anjali.hapticlang.ui.theme.HapticLime
import com.anjali.hapticlang.ui.theme.HapticNestedSurface
import com.anjali.hapticlang.ui.theme.HapticSecondaryText
import com.anjali.hapticlang.ui.theme.HapticWhite

/**
 * Quiz tab: Setup (trial count, round type, feedback toggle, context tags) ->
 * Blind trials with optional post-submit feedback -> Round Summary.
 */
@Composable
fun QuizScreen(
    uiState: HapticUiState,
    quizPhase: QuizPhase,
    records: List<QuizRecord>,
    playbackState: PlaybackState,
    onStartRound: (String, QuizRoundType, Int, Boolean, HoldingType, CaseState, Boolean) -> Unit,
    onPlayTrial: () -> Unit,
    onSelectUrgency: (Urgency) -> Unit,
    onSelectDirection: (Direction) -> Unit,
    onSelectDistance: (Distance) -> Unit,
    onSelectConfirm: (Confirm) -> Unit,
    onSubmitTrial: () -> Unit,
    onAdvanceAfterSubmit: () -> Unit,
    onExitRound: () -> Unit,
    onLeaveTrial: () -> Unit,
    onFinishSummary: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (quizPhase) {
        is QuizPhase.Setup -> QuizSetupContent(
            uiState = uiState,
            records = records,
            onStartRound = onStartRound,
            modifier = modifier
        )
        is QuizPhase.InProgress -> QuizTrialContent(
            phase = quizPhase,
            tier = uiState.detectedTier,
            playbackState = playbackState,
            onPlayTrial = onPlayTrial,
            onSelectUrgency = onSelectUrgency,
            onSelectDirection = onSelectDirection,
            onSelectDistance = onSelectDistance,
            onSelectConfirm = onSelectConfirm,
            onSubmitTrial = onSubmitTrial,
            onAdvanceAfterSubmit = onAdvanceAfterSubmit,
            onExitRound = onExitRound,
            onLeaveTrial = onLeaveTrial,
            modifier = modifier
        )
        is QuizPhase.Summary -> QuizSummaryContent(
            phase = quizPhase,
            onStartAnother = onFinishSummary,
            modifier = modifier
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuizSetupContent(
    uiState: HapticUiState,
    records: List<QuizRecord>,
    onStartRound: (String, QuizRoundType, Int, Boolean, HoldingType, CaseState, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var participant by rememberSaveable { mutableStateOf(uiState.activeParticipant) }
    LaunchedEffect(uiState.activeParticipant) {
        participant = uiState.activeParticipant
    }
    var trialCount by rememberSaveable { mutableIntStateOf(QuizEngine.DEFAULT_TRIAL_COUNT) }
    var roundType by rememberSaveable { mutableStateOf(QuizRoundType.PRE) }
    var showFeedback by rememberSaveable { mutableStateOf(true) }
    var focusWeakSpots by rememberSaveable { mutableStateOf(true) }
    var holding by rememberSaveable { mutableStateOf(HoldingType.HAND) }
    var caseState by rememberSaveable { mutableStateOf(CaseState.ON) }

    val isPre = roundType == QuizRoundType.PRE
    val isPractice = roundType == QuizRoundType.PRACTICE
    val effectiveFeedback = QuizEngine.effectiveFeedbackEnabled(roundType, showFeedback)
    val effectiveFocusWeakSpots = isPractice && focusWeakSpots

    val normalizedParticipant = ProfileStore.normalizeLabel(participant)
    val weaknessModel = remember(records, normalizedParticipant) {
        WeaknessModel.fromRecords(participant = normalizedParticipant, records = records)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text = "Quiz", style = MaterialTheme.typography.headlineSmall)

        OutlinedTextField(
            value = participant,
            onValueChange = { participant = it },
            label = { Text("Participant label") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        ChipGroup(
            label = "Trial count",
            options = QuizEngine.ALLOWED_TRIAL_COUNTS,
            selected = trialCount,
            labelFor = { "$it trials" },
            onSelect = { trialCount = it }
        )

        ChipGroup(
            label = "Round type",
            options = QuizRoundType.entries,
            selected = roundType,
            labelFor = { it.label },
            onSelect = { roundType = it }
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Show feedback after each trial",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Switch(
                        checked = effectiveFeedback,
                        onCheckedChange = { showFeedback = it },
                        enabled = !isPre,
                        colors = hapticSwitchColors()
                    )
                }
                if (isPre) {
                    Text(
                        text = "No feedback in the pre-training round, so the baseline stays fair",
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = HapticSecondaryText
                    )
                }
            }
        }

        if (isPractice) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Focus on my weak spots",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Switch(
                        checked = focusWeakSpots,
                        onCheckedChange = { focusWeakSpots = it },
                        colors = hapticSwitchColors()
                    )
                }
            }
        } else {
            Text(
                text = "PRE and POST rounds stay random so the test is fair.",
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = HapticSecondaryText,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        ChipGroup(
            label = "Phone held",
            options = HoldingType.entries,
            selected = holding,
            labelFor = { it.label },
            onSelect = { holding = it }
        )

        ChipGroup(
            label = "Case",
            options = CaseState.entries,
            selected = caseState,
            labelFor = { it.label },
            onSelect = { caseState = it }
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(text = "Active Settings Recorded", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Environment: ${uiState.environment.name} | Tier: ${uiState.detectedTier.name}" +
                        if (uiState.forceFullStrength) " (full-strength)" else "",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "Model: ${Build.MODEL ?: "Unknown"} | Speed: ${"%.2f".format(uiState.profile.speedScale)}x | Amp: ${"%.2f".format(uiState.profile.amplitudeScale)}x",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        WeakSpotsCard(weaknessModel = weaknessModel)

        val hasVibrator = uiState.detectedTier != CapabilityTier.NONE
        if (!hasVibrator) {
            Text(
                text = "Quiz playback requires a device vibrator.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Button(
            onClick = {
                onStartRound(
                    participant,
                    roundType,
                    trialCount,
                    effectiveFeedback,
                    holding,
                    caseState,
                    effectiveFocusWeakSpots
                )
            },
            enabled = hasVibrator,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Start Quiz ($trialCount trials)")
        }
    }
}

@Composable
private fun WeakSpotsCard(
    weaknessModel: WeaknessModel,
    modifier: Modifier = Modifier
) {
    val pillCardShape = RoundedCornerShape(24.dp)
    val topSpots = weaknessModel.topWeakElements(3)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(pillCardShape)
            .background(HapticNestedSurface, pillCardShape)
            .border(width = 1.dp, color = HapticLime.copy(alpha = 0.55f), shape = pillCardShape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Canvas(modifier = Modifier.size(8.dp)) {
                    drawCircle(color = HapticLime)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Weak spots",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HapticLime
                )
            }
            if (weaknessModel.totalTrials >= QuizEngine.MIN_ADAPTIVE_TRIALS) {
                Text(
                    text = "${weaknessModel.totalTrials} trials",
                    fontSize = 11.sp,
                    color = HapticSecondaryText
                )
            }
        }

        if (weaknessModel.totalTrials < QuizEngine.MIN_ADAPTIVE_TRIALS) {
            Text(
                text = "Complete at least 5 quiz trials to see your weak spots.",
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = HapticWhite
            )
        } else if (topSpots.isEmpty()) {
            Text(
                text = "No weak spots yet — every element answered accurately.",
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = HapticWhite
            )
        } else {
            topSpots.forEach { spot ->
                Text(
                    text = formatWeakSpotLine(spot),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = HapticWhite
                )
            }
        }
    }
}

private fun formatWeakSpotLine(spot: ElementWeakness): String {
    val base = "${spot.element.displayName}: ${spot.wrongCount} of ${spot.totalCount} wrong"
    val confused = spot.mostConfusedWith
    return when {
        confused != null && spot.mostConfusedCount >= 2 ->
            "$base, often mixed up with ${confused.shortLabel}"
        confused != null && spot.mostConfusedCount == 1 ->
            "$base, mixed up with ${confused.shortLabel}"
        else -> base
    }
}

@Composable
private fun QuizTrialContent(
    phase: QuizPhase.InProgress,
    tier: CapabilityTier,
    playbackState: PlaybackState,
    onPlayTrial: () -> Unit,
    onSelectUrgency: (Urgency) -> Unit,
    onSelectDirection: (Direction) -> Unit,
    onSelectDistance: (Distance) -> Unit,
    onSelectConfirm: (Confirm) -> Unit,
    onSubmitTrial: () -> Unit,
    onAdvanceAfterSubmit: () -> Unit,
    onExitRound: () -> Unit,
    onLeaveTrial: () -> Unit,
    modifier: Modifier = Modifier
) {
    DisposableEffect(Unit) {
        onDispose { onLeaveTrial() }
    }

    val hasVibrator = tier != CapabilityTier.NONE
    val isPlaying = playbackState is PlaybackState.Playing
    val replaysRemaining = QuizPhase.InProgress.MAX_REPLAYS - phase.replaysUsed
    val showFeedbackColors = phase.isSubmitted && phase.feedbackEnabled
    val expected = phase.expectedMessage

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Trial ${phase.currentTrialNumber} of ${phase.trials.size}",
                style = MaterialTheme.typography.headlineSmall
            )
            TextButton(onClick = onExitRound) {
                Text("Exit")
            }
        }
        Text(
            text = "${phase.participant} • ${phase.roundType.label} • Replays used: ${phase.replaysUsed} / ${QuizPhase.InProgress.MAX_REPLAYS}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Play button: limited before submit; free review play after submit when feedback is ON.
        val playEnabled = hasVibrator && when {
            isPlaying -> false
            phase.isSubmitted -> phase.feedbackEnabled
            else -> !phase.hasPlayedInitial || phase.canReplay
        }
        Button(
            onClick = onPlayTrial,
            enabled = playEnabled,
            modifier = Modifier.fillMaxWidth()
        ) {
            val buttonLabel = when {
                !hasVibrator -> "No vibrator"
                isPlaying -> "Playing..."
                phase.isSubmitted && phase.feedbackEnabled -> "Play again (review)"
                phase.isSubmitted -> "Submitted"
                !phase.hasPlayedInitial -> "Play"
                phase.canReplay -> "Replay ($replaysRemaining left)"
                else -> "No replays left"
            }
            Text(buttonLabel)
        }

        if (showFeedbackColors) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Text(
                    text = "${phase.correctFieldCount} of 4 correct",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        AnswerChipGroup(
            label = "1. Urgency",
            options = Urgency.entries,
            selected = phase.selectedUrgency,
            expected = if (showFeedbackColors) expected.urgency else null,
            locked = phase.isSubmitted,
            labelFor = { it.name },
            onSelect = onSelectUrgency
        )

        AnswerChipGroup(
            label = "2. Direction",
            options = Direction.entries,
            selected = phase.selectedDirection,
            expected = if (showFeedbackColors) expected.direction else null,
            locked = phase.isSubmitted,
            labelFor = { it.name.replace('_', ' ') },
            onSelect = onSelectDirection
        )

        AnswerChipGroup(
            label = "3. Distance",
            options = Distance.entries,
            selected = phase.selectedDistance,
            expected = if (showFeedbackColors) expected.distance else null,
            locked = phase.isSubmitted,
            labelFor = { it.name },
            onSelect = onSelectDistance
        )

        AnswerChipGroup(
            label = "4. Confirm required?",
            options = Confirm.entries,
            selected = phase.selectedConfirm,
            expected = if (showFeedbackColors) expected.confirm else null,
            locked = phase.isSubmitted,
            labelFor = { if (it == Confirm.ACTION_REQUIRED) "Yes" else "No" },
            onSelect = onSelectConfirm
        )

        if (!phase.isSubmitted) {
            Button(
                onClick = onSubmitTrial,
                enabled = phase.canSubmit,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Submit")
            }
        } else {
            val isLast = phase.currentIndex == phase.trials.lastIndex
            Button(
                onClick = onAdvanceAfterSubmit,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isLast) "Finish" else "Next")
            }
        }
    }
}

@Composable
private fun QuizSummaryContent(
    phase: QuizPhase.Summary,
    onStartAnother: () -> Unit,
    modifier: Modifier = Modifier
) {
    val summary = phase.summary
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text = "Round Summary", style = MaterialTheme.typography.headlineSmall)
        Text(
            text = "${phase.participant} • ${phase.roundType.label} (${summary.trialCount} trials)",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        ScoreRowCard("Urgency", summary.urgency)
        ScoreRowCard("Direction", summary.direction)
        ScoreRowCard("Distance", summary.distance)
        ScoreRowCard("Confirm", summary.confirm)
        ScoreRowCard("Full message", summary.fullMessage)

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer
            )
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "How HapticLang adapted for you",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                if (phase.adaptationReasons.isEmpty()) {
                    Text(
                        text = "No changes needed",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                } else {
                    phase.adaptationReasons.forEach { reason ->
                        Text(
                            text = "• $reason",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                val versionLabel = if (phase.newVersion != phase.previousVersion) {
                    "Profile v${phase.previousVersion} -> v${phase.newVersion}"
                } else {
                    "Profile v${phase.newVersion}"
                }
                Text(
                    text = "$versionLabel • speed ${"%.2f".format(phase.updatedProfile.speedScale)}x, " +
                        "gap +${phase.updatedProfile.fieldGapOffset} ms, " +
                        "tick ${phase.updatedProfile.tickDuration} ms, " +
                        "repeat ${phase.updatedProfile.repeatMessage}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                )
            }
        }

        if (phase.isAdaptivePractice) {
            val nextFocusText = when {
                phase.nextWeakSpots.isNotEmpty() ->
                    "Next time you'll see more of: ${phase.nextWeakSpots.joinToString(", ") { it.element.displayName }}"
                phase.totalParticipantTrials < QuizEngine.MIN_ADAPTIVE_TRIALS ->
                    "Next time you'll see more of: complete ${QuizEngine.MIN_ADAPTIVE_TRIALS - phase.totalParticipantTrials} more trials to focus on weak spots"
                else ->
                    "Next time you'll see more of: balanced mix (no weak spots yet)"
            }
            Text(
                text = nextFocusText,
                style = MaterialTheme.typography.bodyMedium,
                color = HapticLime
            )
        }

        OutlinedButton(
            onClick = onStartAnother,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("New Quiz Round")
        }
    }
}

@Composable
private fun ScoreRowCard(label: String, score: FieldScore) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(text = label, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Chance floor: ${"%.1f".format(score.chanceFloor * 100)}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${"%.0f".format(score.accuracy * 100)}% (${score.correct}/${score.total})",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "Chance-corrected: ${"%.2f".format(score.chanceCorrected)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChipGroup(
    label: String,
    options: List<T>,
    selected: T?,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = HapticWhite
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { option ->
                PillChip(
                    text = labelFor(option),
                    selected = option == selected,
                    onClick = { onSelect(option) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> AnswerChipGroup(
    label: String,
    options: List<T>,
    selected: T?,
    expected: T?,
    locked: Boolean,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = HapticWhite
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val isExpected = expected != null && option == expected
                val visualState = when {
                    expected != null && isSelected && isExpected -> QuizAnswerVisualState.CORRECT
                    expected != null && isSelected && !isExpected -> QuizAnswerVisualState.WRONG
                    expected != null && !isSelected && isExpected -> QuizAnswerVisualState.MISSED_CORRECT
                    isSelected -> QuizAnswerVisualState.SELECTED
                    else -> QuizAnswerVisualState.UNSELECTED
                }

                QuizAnswerPill(
                    text = labelFor(option),
                    visualState = visualState,
                    onClick = { if (!locked) onSelect(option) }
                )
            }
        }
    }
}
