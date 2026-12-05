package com.anjali.hapticlang.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.ui.HapticUiState
import com.anjali.hapticlang.ui.PlaybackState
import com.anjali.hapticlang.ui.components.AppCard
import com.anjali.hapticlang.ui.components.PatternVisualizer
import com.anjali.hapticlang.ui.components.PillChip
import com.anjali.hapticlang.ui.components.PrimaryLimeButton
import com.anjali.hapticlang.ui.components.SecondaryDarkButton
import com.anjali.hapticlang.ui.theme.HapticSecondaryText

/**
 * Interactive semantic-to-haptic composer with live timeline visualiser and 2-byte wire preview.
 */
@OptIn(ExperimentalLayoutApi::class)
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
    val tierNote = when {
        uiState.detectedTier == CapabilityTier.NONE -> " (visual-only)"
        uiState.forceFullStrength -> " (full-strength)"
        else -> ""
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AppCard(
            title = "Composer",
            showMoreIcon = true
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PillChip(
                    text = "Payload: ${uiState.hexPayload}",
                    showDot = true
                )
                PillChip(
                    text = "Tier: ${uiState.detectedTier.name}$tierNote"
                )
                PillChip(
                    text = "Env: ${uiState.environment.name}"
                )
            }

            PatternVisualizer(
                pattern = uiState.pattern,
                playbackState = playbackState
            )

            PrimaryLimeButton(
                text = if (playbackState is PlaybackState.Playing) "Replay" else "Play",
                onClick = onPlay
            )

            SecondaryDarkButton(
                text = "Stop",
                onClick = onStop,
                enabled = playbackState is PlaybackState.Playing,
                modifier = Modifier.fillMaxWidth()
            )
        }

        AppCard(
            title = "Message Fields",
            showMoreIcon = true
        ) {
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

        AppCard(
            title = "Environment",
            showMoreIcon = true
        ) {
            EnumSelector(
                label = "Listening context",
                options = Environment.entries,
                selected = uiState.environment,
                onSelect = onSelectEnvironment
            )
        }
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = HapticSecondaryText
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { option ->
                PillChip(
                    text = option.name.replace('_', ' '),
                    selected = option == selected,
                    onClick = { onSelect(option) }
                )
            }
        }
    }
}
