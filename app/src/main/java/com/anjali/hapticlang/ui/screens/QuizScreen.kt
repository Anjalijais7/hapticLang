package com.anjali.hapticlang.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.domain.quiz.CaseState
import com.anjali.hapticlang.domain.quiz.FieldScore
import com.anjali.hapticlang.domain.quiz.HoldingType
import com.anjali.hapticlang.domain.quiz.QuizEngine
import com.anjali.hapticlang.domain.quiz.QuizRoundType
import com.anjali.hapticlang.ui.HapticUiState
import com.anjali.hapticlang.ui.PlaybackState
import com.anjali.hapticlang.ui.QuizPhase

private val CorrectGreen = Color(0xFF2E7D32)
private val WrongRed = Color(0xFFC62828)

/**
 * Quiz tab: Setup (trial count, round type, feedback toggle, context tags) ->
 * Blind trials with optional post-submit feedback -> Round Summary.
 */
@Composable
fun QuizScreen(
    uiState: HapticUiState,
    quizPhase: QuizPhase,
    playbackState: PlaybackState,
    onStartRound: (String, QuizRoundType, Int, Boolean, HoldingType, CaseState) -> Unit,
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
    onStartRound: (String, QuizRoundType, Int, Boolean, HoldingType, CaseState) -> Unit,
    modifier: Modifier = Modifier
) {
    var participant by rememberSaveable { mutableStateOf(uiState.activeParticipant) }
    var trialCount by rememberSaveable { mutableIntStateOf(QuizEngine.DEFAULT_TRIAL_COUNT) }
    var roundType by rememberSaveable { mutableStateOf(QuizRoundType.PRE) }
    var showFeedback by rememberSaveable { mutableStateOf(true) }
    var holding by rememberSaveable { mutableStateOf(HoldingType.HAND) }
    var caseState by rememberSaveable { mutableStateOf(CaseState.ON) }

    val isPre = roundType == QuizRoundType.PRE
    val effectiveFeedback = QuizEngine.effectiveFeedbackEnabled(roundType, showFeedback)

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
                        enabled = !isPre
                    )
                }
                if (isPre) {
                    Text(
                        text = "No feedback in the pre-training round, so the baseline stays fair",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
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
                onStartRound(participant, roundType, trialCount, effectiveFeedback, holding, caseState)
            },
            enabled = hasVibrator,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Start Quiz ($trialCount trials)")
        }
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
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { option ->
                FilterChip(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    label = { Text(labelFor(option)) }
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
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val isExpected = expected != null && option == expected
                val isSelectedCorrect = expected != null && isSelected && isExpected
                val isSelectedWrong = expected != null && isSelected && !isExpected
                val isMissedCorrect = expected != null && !isSelected && isExpected

                val chipText = when {
                    isSelectedCorrect -> "✓ ${labelFor(option)}"
                    isSelectedWrong -> "✕ ${labelFor(option)}"
                    isMissedCorrect -> "✓ ${labelFor(option)}"
                    else -> labelFor(option)
                }

                val colors = when {
                    isSelectedCorrect -> FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CorrectGreen,
                        selectedLabelColor = Color.White
                    )
                    isSelectedWrong -> FilterChipDefaults.filterChipColors(
                        selectedContainerColor = WrongRed,
                        selectedLabelColor = Color.White
                    )
                    else -> FilterChipDefaults.filterChipColors()
                }

                val border: BorderStroke? = when {
                    isSelectedCorrect -> BorderStroke(2.dp, CorrectGreen)
                    isSelectedWrong -> BorderStroke(2.dp, WrongRed)
                    isMissedCorrect -> BorderStroke(2.dp, CorrectGreen)
                    else -> FilterChipDefaults.filterChipBorder(enabled = true, selected = isSelected)
                }

                FilterChip(
                    selected = isSelected,
                    onClick = { if (!locked) onSelect(option) },
                    colors = colors,
                    border = border,
                    label = { Text(chipText) }
                )
            }
        }
    }
}
