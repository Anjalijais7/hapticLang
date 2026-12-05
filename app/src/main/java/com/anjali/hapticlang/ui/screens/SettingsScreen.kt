package com.anjali.hapticlang.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anjali.hapticlang.domain.encode.HapticTimings
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.profile.ProfileValidator
import com.anjali.hapticlang.ui.HapticUiState
import com.anjali.hapticlang.ui.components.AppCard
import com.anjali.hapticlang.ui.components.EmptyState
import com.anjali.hapticlang.ui.components.HapticButton
import com.anjali.hapticlang.ui.components.HapticIcons
import com.anjali.hapticlang.ui.components.HapticOutlinedButton
import com.anjali.hapticlang.ui.components.HapticPlayButton
import com.anjali.hapticlang.ui.components.ScreenHeader
import com.anjali.hapticlang.ui.components.SectionTitle
import com.anjali.hapticlang.ui.components.StatusChip
import kotlin.math.roundToInt

/**
 * Settings & onboarding calibration screen grouped into:
 * Device, Environment, Calibration, Profile, Adaptation history, and About.
 */
@Composable
fun SettingsScreen(
    uiState: HapticUiState,
    onSelectParticipant: (String) -> Unit,
    onSelectEnvironment: (Environment) -> Unit,
    onSetForceFullStrength: (Boolean) -> Unit,
    onTestCalibration: (Float) -> Unit,
    onSaveCalibration: (Float) -> Unit,
    onResetParticipantProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    var draftScale by remember { mutableFloatStateOf(uiState.profile.amplitudeScale) }
    var savedFeedback by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.profile.amplitudeScale) {
        draftScale = uiState.profile.amplitudeScale
    }

    val canControlAmplitude = uiState.detectedTier == CapabilityTier.AMPLITUDE ||
        uiState.detectedTier == CapabilityTier.PRIMITIVES

    val previewAmplitude = ProfileValidator.effectiveAmplitude(
        amplitudeScale = draftScale,
        environment = uiState.environment,
        tier = uiState.detectedTier,
        forceFullStrength = uiState.forceFullStrength
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenHeader(
            title = "Settings & Calibration",
            subtitle = "Tune vibration strength, environment preset, and adaptive participant profiles."
        )

        if (!uiState.hasCompletedCalibration) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = HapticIcons.Info,
                        contentDescription = "Onboarding calibration required",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "First launch: test and save your vibration strength below before using Composer.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        // 1. Device
        SectionTitle(title = "Device")
        AppCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Detected capability tier",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                StatusChip(
                    text = uiState.detectedTier.name,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(
                text = tierExplanation(uiState.detectedTier),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Text(
                        text = "Force full-strength mode",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = "Simulates a phone without amplitude control (amplitude 255).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = uiState.forceFullStrength,
                    onCheckedChange = onSetForceFullStrength
                )
            }
        }

        // 2. Environment
        SectionTitle(title = "Environment")
        AppCard {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val envs = Environment.entries
                envs.forEachIndexed { index, env ->
                    SegmentedButton(
                        selected = env == uiState.environment,
                        onClick = { onSelectEnvironment(env) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = envs.size),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = env.name.lowercase().replaceFirstChar { it.uppercase() },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Text(
                text = environmentExplanation(uiState.environment),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 3. Calibration
        SectionTitle(
            title = "Calibration",
            subtitle = "Shared device-wide amplitude scale"
        )
        AppCard {
            Text(
                text = "Scale: ${"%.2f".format(draftScale)}x (effective amplitude $previewAmplitude / 255)",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Slider(
                value = draftScale,
                onValueChange = {
                    draftScale = it
                    savedFeedback = false
                },
                enabled = canControlAmplitude,
                valueRange = HapticTimings.MIN_AMPLITUDE_SCALE..HapticTimings.MAX_AMPLITUDE_SCALE
            )
            if (!canControlAmplitude) {
                Text(
                    text = "This phone does not report vibration strength control, so HapticLang runs in on/off mode. Message meaning never depends on strength.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HapticPlayButton(
                    label = "Test",
                    isPlaying = false,
                    outlined = true,
                    enabled = uiState.detectedTier != CapabilityTier.NONE,
                    onClick = { onTestCalibration(draftScale) },
                    icon = HapticIcons.Play,
                    iconDescription = "Test vibration strength",
                    modifier = Modifier.weight(1f)
                )
                HapticButton(
                    onClick = {
                        onSaveCalibration(draftScale)
                        savedFeedback = true
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save")
                }
            }
            if (savedFeedback) {
                Text(
                    text = "Calibration saved.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // 4. Profile
        SectionTitle(title = "Profile")
        AppCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusChip(
                    text = uiState.activeParticipant,
                    label = "Participant",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                StatusChip(text = "v${uiState.profileVersion}", label = "Version")
            }

            if (uiState.knownParticipants.size > 1) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.knownParticipants.forEach { label ->
                        FilterChip(
                            selected = label == uiState.activeParticipant,
                            onClick = { onSelectParticipant(label) },
                            label = { Text(label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            ProfileParamRow("speedScale", "${"%.2f".format(uiState.profile.speedScale)}x")
            ProfileParamRow("fieldGapOffset", "+${uiState.profile.fieldGapOffset} ms")
            ProfileParamRow("tickDuration", "${uiState.profile.tickDuration} ms")
            ProfileParamRow("repeatMessage", "${uiState.profile.repeatMessage}")
            ProfileParamRow(
                "amplitudeScale (shared)",
                "${"%.2f".format(uiState.profile.amplitudeScale)}x"
            )

            HapticOutlinedButton(
                onClick = onResetParticipantProfile,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            ) {
                Text("Reset this participant's profile")
            }
        }

        // 5. Adaptation history
        SectionTitle(title = "Adaptation history")
        if (uiState.adaptationHistory.isEmpty()) {
            EmptyState(
                icon = HapticIcons.History,
                iconContentDescription = "No adaptation history",
                message = "No adaptation history for ${uiState.activeParticipant}",
                hint = "Complete a quiz round to see how HapticLang tunes speed, gaps, ticks, and repetition."
            )
        } else {
            AppCard(
                title = "Last 10 adaptations",
                trailing = {
                    Icon(
                        imageVector = HapticIcons.History,
                        contentDescription = "Adaptation history",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            ) {
                val recentFirst = uiState.adaptationHistory.asReversed()
                recentFirst.forEachIndexed { idx, entry ->
                    if (idx > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "${entry.roundType.label} -> Profile v${entry.resultingVersion}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Accuracies: Urg ${(entry.urgencyAccuracy * 100).roundToInt()}%, " +
                                "Dir ${(entry.directionAccuracy * 100).roundToInt()}%, " +
                                "Dist ${(entry.distanceAccuracy * 100).roundToInt()}%, " +
                                "Conf ${(entry.confirmAccuracy * 100).roundToInt()}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (entry.reasons.isEmpty()) {
                            Text(
                                text = "No changes needed",
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            entry.reasons.forEach { reason ->
                                Text(
                                    text = "• $reason",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. About
        SectionTitle(title = "About")
        AboutCard()
    }
}

private fun tierExplanation(tier: CapabilityTier): String = when (tier) {
    CapabilityTier.NONE ->
        "No vibrator was detected. HapticLang runs in visual-only mode using the pattern timeline."
    CapabilityTier.ON_OFF ->
        "On/off motor only. HapticLang encodes all meaning through timing, rhythm, and field gaps."
    CapabilityTier.AMPLITUDE ->
        "Amplitude control supported. Vibration intensity can be tuned without altering message meaning."
    CapabilityTier.PRIMITIVES ->
        "Hardware supports amplitude control and tactile primitives for crisp pulses."
}

private fun environmentExplanation(env: Environment): String = when (env) {
    Environment.QUIET ->
        "Quiet: balanced default speed and gentle pulse strength for desk or hand use."
    Environment.WALKING ->
        "Walking: slightly boosts strength and spacing so patterns cut through movement."
    Environment.POCKET ->
        "Pocket: maximizes clarity with stronger pulses and wider gaps through fabric."
}

@Composable
private fun ProfileParamRow(name: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun AboutCard() {
    val context = LocalContext.current
    val versionName = remember(context) {
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty().ifEmpty { "1.0" }
    }

    AppCard(tonal = true) {
        Text(
            text = "HapticLang v$versionName",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "HapticLang is a machine-readable tactile communication layer for Android that encodes urgency, direction, distance, and confirmation into 72 distinct vibration patterns over a 2-byte wire format, locally calibrated to your phone hardware, environment, and personal learning profile.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "GitHub repository: Anjalijais7/hapticLang",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
