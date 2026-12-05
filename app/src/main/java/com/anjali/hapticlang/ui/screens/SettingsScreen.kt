package com.anjali.hapticlang.ui.screens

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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.anjali.hapticlang.domain.encode.HapticTimings
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.profile.ProfileValidator
import com.anjali.hapticlang.ui.HapticUiState
import com.anjali.hapticlang.ui.components.PillChip
import com.anjali.hapticlang.ui.components.hapticSwitchColors
import kotlin.math.roundToInt

/**
 * Settings & onboarding calibration screen: device calibration, capability tier, environment mode,
 * force-full-strength toggle, active participant profile, adaptation history, reset, and About.
 */
@OptIn(ExperimentalLayoutApi::class)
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
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Settings & Calibration",
            style = MaterialTheme.typography.headlineSmall
        )

        if (!uiState.hasCompletedCalibration) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Text(
                    text = "First launch: test and save your vibration strength below before using Composer.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // Shared device calibration section
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Amplitude Calibration (Device-wide)",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Scale: ${"%.2f".format(draftScale)}x (effective amplitude $previewAmplitude / 255)",
                    style = MaterialTheme.typography.bodyMedium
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
                    OutlinedButton(
                        onClick = { onTestCalibration(draftScale) },
                        enabled = uiState.detectedTier != CapabilityTier.NONE,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Test")
                    }
                    Button(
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
        }

        // Hardware & Environment card
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Detected Capability Tier: ${uiState.detectedTier.name}",
                    style = MaterialTheme.typography.titleMedium
                )

                Text(text = "Environment", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Environment.entries.forEach { env ->
                        PillChip(
                            text = env.name,
                            selected = env == uiState.environment,
                            onClick = { onSelectEnvironment(env) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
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
                        onCheckedChange = onSetForceFullStrength,
                        colors = hapticSwitchColors()
                    )
                }
            }
        }

        // Active participant profile + Reset
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Participant Profile: ${uiState.activeParticipant} (v${uiState.profileVersion})",
                    style = MaterialTheme.typography.titleMedium
                )

                if (uiState.knownParticipants.size > 1) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.knownParticipants.forEach { label ->
                            PillChip(
                                text = label,
                                selected = label == uiState.activeParticipant,
                                onClick = { onSelectParticipant(label) }
                            )
                        }
                    }
                }

                Text("speedScale: ${"%.2f".format(uiState.profile.speedScale)}x")
                Text("fieldGapOffset: +${uiState.profile.fieldGapOffset} ms")
                Text("tickDuration: ${uiState.profile.tickDuration} ms")
                Text("repeatMessage: ${uiState.profile.repeatMessage}")
                Text(
                    text = "amplitudeScale (shared device): ${"%.2f".format(uiState.profile.amplitudeScale)}x",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = onResetParticipantProfile,
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                ) {
                    Text("Reset this participant's profile")
                }
            }
        }

        // Last 10 adaptations for active participant
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Adaptation History (Last 10)",
                    style = MaterialTheme.typography.titleMedium
                )
                if (uiState.adaptationHistory.isEmpty()) {
                    Text(
                        text = "No completed quiz rounds for ${uiState.activeParticipant} yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val recentFirst = uiState.adaptationHistory.asReversed()
                    recentFirst.forEachIndexed { idx, entry ->
                        if (idx > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
        }

        AboutCard()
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

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "About",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "HapticLang v$versionName",
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = "HapticLang is a machine-readable tactile communication layer for Android that encodes urgency, direction, distance, and confirmation into 72 distinct vibration patterns over a 2-byte wire format, locally calibrated to your phone hardware, environment, and personal learning profile.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "GitHub repository: Anjalijais7/hapticLang",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
