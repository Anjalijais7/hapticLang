package com.anjali.hapticlang.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.HapticField
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.domain.quiz.CaseState
import com.anjali.hapticlang.domain.quiz.FieldScore
import com.anjali.hapticlang.domain.quiz.HoldingType
import com.anjali.hapticlang.domain.quiz.QuizEngine
import com.anjali.hapticlang.domain.quiz.QuizRoundType
import com.anjali.hapticlang.ui.HapticUiState
import com.anjali.hapticlang.ui.PlaybackState
import com.anjali.hapticlang.ui.QuizPhase
import com.anjali.hapticlang.ui.components.AppCard
import com.anjali.hapticlang.ui.components.FieldChip
import com.anjali.hapticlang.ui.components.HapticButton
import com.anjali.hapticlang.ui.components.HapticIcons
import com.anjali.hapticlang.ui.components.HapticOutlinedButton
import com.anjali.hapticlang.ui.components.HapticPlayButton
import com.anjali.hapticlang.ui.components.ScreenHeader
import com.anjali.hapticlang.ui.components.SectionTitle
import com.anjali.hapticlang.ui.components.StatTile
import com.anjali.hapticlang.ui.components.StatusChip
import com.anjali.hapticlang.ui.theme.HapticTheme

/**
 * Quiz tab: Setup -> Blind trials with optional post-submit feedback -> Round Summary.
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
    val hasVibrator = uiState.detectedTier != CapabilityTier.NONE

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenHeader(
            title = "Recognition Quiz",
            subtitle = "Feel blind vibration patterns and decode all four fields."
        )

        AppCard {
            SectionTitle(title = "Participant")
            OutlinedTextField(
                value = participant,
                onValueChange = { participant = it },
                label = { Text("Participant label") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        AppCard {
            SectionTitle(title = "Round type")
            SegmentedGroup(
                options = QuizRoundType.entries,
                selected = roundType,
                labelFor = {
                    when (it) {
                        QuizRoundType.PRE -> "PRE"
                        QuizRoundType.PRACTICE -> "Practice"
                        QuizRoundType.POST -> "POST"
                    }
                },
                onSelect = { roundType = it }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Show feedback after each trial",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                )
                Switch(
                    checked = effectiveFeedback,
                    onCheckedChange = { showFeedback = it },
                    enabled = !isPre
                )
            }
            if (isPre) {
                Text(
                    text = "No feedback in the pre-training round, so the baseline stays fair.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        AppCard {
            SectionTitle(title = "Number of trials")
            SegmentedGroup(
                options = QuizEngine.ALLOWED_TRIAL_COUNTS,
                selected = trialCount,
                labelFor = { "$it trials" },
                onSelect = { trialCount = it }
            )
        }

        AppCard(tonal = true) {
            SectionTitle(title = "Context")

            Text(text = "Phone held", style = MaterialTheme.typography.labelLarge)
            SegmentedGroup(
                options = HoldingType.entries,
                selected = holding,
                labelFor = { it.label },
                onSelect = { holding = it }
            )

            Text(text = "Case", style = MaterialTheme.typography.labelLarge)
            SegmentedGroup(
                options = CaseState.entries,
                selected = caseState,
                labelFor = { it.label },
                onSelect = { caseState = it }
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusChip(
                    text = uiState.environment.name.lowercase().replaceFirstChar { it.uppercase() },
                    label = "Env"
                )
                StatusChip(
                    text = uiState.detectedTier.name + if (uiState.forceFullStrength) " (255)" else "",
                    label = "Tier"
                )
                StatusChip(
                    text = "${"%.2f".format(uiState.profile.speedScale)}x",
                    label = "Speed"
                )
                StatusChip(
                    text = "${"%.2f".format(uiState.profile.amplitudeScale)}x",
                    label = "Amp"
                )
                StatusChip(
                    text = Build.MODEL ?: "Unknown",
                    label = "Model"
                )
            }
        }

        if (!hasVibrator) {
            Text(
                text = "Quiz playback requires a device vibrator.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        HapticPlayButton(
            label = "Start Quiz ($trialCount trials)",
            isPlaying = false,
            enabled = hasVibrator,
            minHeight = 52.dp,
            onClick = {
                onStartRound(participant, roundType, trialCount, effectiveFeedback, holding, caseState)
            },
            icon = HapticIcons.Play,
            iconDescription = "Start quiz",
            modifier = Modifier.fillMaxWidth()
        )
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
    val progressFraction = phase.currentTrialNumber.toFloat() / phase.trials.size.coerceAtLeast(1)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenHeader(
            title = "Trial ${phase.currentTrialNumber} of ${phase.trials.size}",
            subtitle = "${phase.participant} • ${phase.roundType.label}",
            trailing = {
                TextButton(
                    onClick = onExitRound,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Exit")
                }
            }
        )

        LinearProgressIndicator(
            progress = { progressFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
        )

        val playEnabled = hasVibrator && when {
            isPlaying -> false
            phase.isSubmitted -> phase.feedbackEnabled
            else -> !phase.hasPlayedInitial || phase.canReplay
        }
        val buttonLabel = when {
            !hasVibrator -> "No vibrator"
            isPlaying -> "Playing..."
            phase.isSubmitted && phase.feedbackEnabled -> "Play again (review)"
            phase.isSubmitted -> "Submitted"
            !phase.hasPlayedInitial -> "Play Pattern"
            phase.canReplay -> "Replay ($replaysRemaining left)"
            else -> "No replays left"
        }

        // Big centered Play button with replay count below it
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HapticPlayButton(
                label = buttonLabel,
                isPlaying = isPlaying,
                onClick = onPlayTrial,
                enabled = playEnabled,
                minHeight = 56.dp,
                icon = HapticIcons.Play,
                iconDescription = "Play trial pattern",
                modifier = Modifier.widthIn(min = 220.dp)
            )
            Text(
                text = "Replays used: ${phase.replaysUsed} of ${QuizPhase.InProgress.MAX_REPLAYS} ($replaysRemaining remaining)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (showFeedbackColors) {
            val allCorrect = phase.correctFieldCount == 4
            val feedbackAccent = if (allCorrect) {
                HapticTheme.fieldColors.success.accent
            } else {
                MaterialTheme.colorScheme.primary
            }
            AppCard(tonal = true, accentColor = feedbackAccent) {
                Text(
                    text = "${phase.correctFieldCount} of 4 fields correct",
                    style = MaterialTheme.typography.titleMedium,
                    color = feedbackAccent
                )
            }
        }

        AnswerCardGroup(
            title = "1. Urgency",
            field = HapticField.URGENCY,
            options = Urgency.entries,
            selected = phase.selectedUrgency,
            expected = if (showFeedbackColors) expected.urgency else null,
            locked = phase.isSubmitted,
            labelFor = { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
            onSelect = onSelectUrgency
        )

        AnswerCardGroup(
            title = "2. Direction",
            field = HapticField.DIRECTION,
            options = Direction.entries,
            selected = phase.selectedDirection,
            expected = if (showFeedbackColors) expected.direction else null,
            locked = phase.isSubmitted,
            labelFor = {
                it.name.replace('_', ' ').lowercase().replaceFirstChar { c -> c.uppercase() }
            },
            onSelect = onSelectDirection
        )

        AnswerCardGroup(
            title = "3. Distance",
            field = HapticField.DISTANCE,
            options = Distance.entries,
            selected = phase.selectedDistance,
            expected = if (showFeedbackColors) expected.distance else null,
            locked = phase.isSubmitted,
            labelFor = { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
            onSelect = onSelectDistance
        )

        AnswerCardGroup(
            title = "4. Confirm required?",
            field = HapticField.CONFIRM,
            options = Confirm.entries,
            selected = phase.selectedConfirm,
            expected = if (showFeedbackColors) expected.confirm else null,
            locked = phase.isSubmitted,
            labelFor = { if (it == Confirm.ACTION_REQUIRED) "Yes" else "No" },
            onSelect = onSelectConfirm
        )

        if (!phase.isSubmitted) {
            HapticButton(
                onClick = onSubmitTrial,
                enabled = phase.canSubmit,
                minHeight = 52.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Submit Answer")
            }
        } else {
            val isLast = phase.currentIndex == phase.trials.lastIndex
            HapticButton(
                onClick = onAdvanceAfterSubmit,
                minHeight = 52.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isLast) "Finish Round" else "Next Trial")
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
    val avgFieldAcc = (
        summary.urgency.accuracy +
            summary.direction.accuracy +
            summary.distance.accuracy +
            summary.confirm.accuracy
        ) / 4.0

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenHeader(
            title = "Round Summary",
            subtitle = "${phase.participant} • ${phase.roundType.label} (${summary.trialCount} trials)"
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatTile(
                value = "${"%.0f".format(summary.fullMessage.accuracy * 100)}%",
                label = "Full message (${summary.fullMessage.correct}/${summary.fullMessage.total})",
                modifier = Modifier.weight(1f),
                accentColor = MaterialTheme.colorScheme.primary
            )
            StatTile(
                value = "${"%.0f".format(avgFieldAcc * 100)}%",
                label = "Avg field accuracy",
                modifier = Modifier.weight(1f),
                accentColor = MaterialTheme.colorScheme.secondary
            )
        }

        SectionTitle(title = "Field accuracy")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FieldStatTile(
                field = HapticField.URGENCY,
                score = summary.urgency,
                modifier = Modifier.weight(1f)
            )
            FieldStatTile(
                field = HapticField.DIRECTION,
                score = summary.direction,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FieldStatTile(
                field = HapticField.DISTANCE,
                score = summary.distance,
                modifier = Modifier.weight(1f)
            )
            FieldStatTile(
                field = HapticField.CONFIRM,
                score = summary.confirm,
                modifier = Modifier.weight(1f)
            )
        }

        AppCard(title = "How HapticLang adapted for you", tonal = true) {
            if (phase.adaptationReasons.isEmpty()) {
                Text(
                    text = "No changes needed",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            } else {
                phase.adaptationReasons.forEach { reason ->
                    Text(
                        text = "• $reason",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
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
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        HapticOutlinedButton(
            onClick = onStartAnother,
            minHeight = 48.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("New Quiz Round")
        }
    }
}

@Composable
private fun FieldStatTile(
    field: HapticField,
    score: FieldScore,
    modifier: Modifier = Modifier
) {
    val palette = HapticTheme.fieldColors.forField(field)
    val label = when (field) {
        HapticField.URGENCY -> "Urgency"
        HapticField.DIRECTION -> "Direction"
        HapticField.DISTANCE -> "Distance"
        HapticField.CONFIRM -> "Confirm"
    }
    StatTile(
        value = "${"%.0f".format(score.accuracy * 100)}%",
        label = "$label (${score.correct}/${score.total}) • chance ${"%.0f".format(score.chanceFloor * 100)}%",
        delta = "adj ${"%.2f".format(score.chanceCorrected)}",
        deltaIsPositive = if (score.chanceCorrected >= 0.5) true else null,
        accentColor = palette.accent,
        modifier = modifier
    )
}

@Composable
private fun <T> SegmentedGroup(
    options: List<T>,
    selected: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit
) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = labelFor(option),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun <T> AnswerCardGroup(
    title: String,
    field: HapticField,
    options: List<T>,
    selected: T?,
    expected: T?,
    locked: Boolean,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit
) {
    val fieldPalette = HapticTheme.fieldColors.forField(field)
    val successPalette = HapticTheme.fieldColors.success

    AppCard(
        title = title,
        accentColor = fieldPalette.accent,
        trailing = { FieldChip(field = field) }
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        selectedContainerColor = successPalette.container,
                        selectedLabelColor = successPalette.onContainer
                    )
                    isSelectedWrong -> FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                    isMissedCorrect -> FilterChipDefaults.filterChipColors(
                        containerColor = successPalette.container.copy(alpha = 0.55f),
                        labelColor = successPalette.onContainer
                    )
                    else -> FilterChipDefaults.filterChipColors(
                        selectedContainerColor = fieldPalette.container,
                        selectedLabelColor = fieldPalette.onContainer
                    )
                }

                val border: BorderStroke = when {
                    isSelectedCorrect || isMissedCorrect -> BorderStroke(1.5.dp, successPalette.accent)
                    isSelectedWrong -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.error)
                    isSelected -> BorderStroke(1.5.dp, fieldPalette.accent)
                    else -> FilterChipDefaults.filterChipBorder(enabled = true, selected = false)
                }

                FilterChip(
                    selected = isSelected,
                    onClick = { if (!locked) onSelect(option) },
                    colors = colors,
                    border = border,
                    modifier = Modifier.heightIn(min = 48.dp),
                    label = { Text(chipText) }
                )
            }
        }
    }
}
