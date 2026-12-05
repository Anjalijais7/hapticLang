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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.ui.HapticUiState
import com.anjali.hapticlang.ui.PlaybackState
import com.anjali.hapticlang.ui.components.PatternVisualizer

/**
 * Interactive semantic-to-haptic composer with live timeline visualiser and 2-byte wire preview.
 */
@Composable
fun ComposerScreen(
    uiState: HapticUiState,
    playbackState: PlaybackState,
    onSelectEnvironment: (Environment) -> Unit,
    onSelectUrgency: (Urgency) -> Unit,
    onSelectDirection: (Direction) -> Unit,
    onSelectDistance: (Distance) -> Unit,
    onSelectConfirm: (Confirm) -> Unit,
    onPlay: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "HapticLang Composer",
            style = MaterialTheme.typography.headlineSmall
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val tierNote = when {
                    uiState.detectedTier == CapabilityTier.NONE -> " (visual-only)"
                    uiState.forceFullStrength -> " (full-strength override)"
                    else -> ""
                }
                Text(
                    text = "Tier: ${uiState.detectedTier.name}$tierNote",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "2-byte Payload: ${uiState.hexPayload}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        PatternVisualizer(
            pattern = uiState.pattern,
            playbackState = playbackState
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onPlay,
                modifier = Modifier.weight(1f)
            ) {
                Text(if (playbackState is PlaybackState.Playing) "Replay" else "Play")
            }
            OutlinedButton(
                onClick = onStop,
                enabled = playbackState is PlaybackState.Playing
            ) {
                Text("Stop")
            }
        }

        EnumSelector(
            label = "Environment",
            options = Environment.entries,
            selected = uiState.environment,
            onSelect = onSelectEnvironment
        )

        EnumSelector(
            label = "Urgency",
            options = Urgency.entries,
            selected = uiState.selectedMessage.urgency,
            onSelect = onSelectUrgency
        )

        EnumSelector(
            label = "Direction",
            options = Direction.entries,
            selected = uiState.selectedMessage.direction,
            onSelect = onSelectDirection
        )

        EnumSelector(
            label = "Distance",
            options = Distance.entries,
            selected = uiState.selectedMessage.distance,
            onSelect = onSelectDistance
        )

        EnumSelector(
            label = "Confirm",
            options = Confirm.entries,
            selected = uiState.selectedMessage.confirm,
            onSelect = onSelectConfirm
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T : Enum<T>> EnumSelector(
    label: String,
    options: List<T>,
    selected: T,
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
                    label = { Text(option.name.replace('_', ' ')) }
                )
            }
        }
    }
}
