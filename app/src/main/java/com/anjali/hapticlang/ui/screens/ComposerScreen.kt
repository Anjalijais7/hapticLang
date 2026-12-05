package com.anjali.hapticlang.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.HapticField
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.ui.HapticUiState
import com.anjali.hapticlang.ui.PlaybackState
import com.anjali.hapticlang.ui.components.AppCard
import com.anjali.hapticlang.ui.components.FieldChip
import com.anjali.hapticlang.ui.components.HapticIcons
import com.anjali.hapticlang.ui.components.HapticOutlinedButton
import com.anjali.hapticlang.ui.components.HapticPlayButton
import com.anjali.hapticlang.ui.components.PatternVisualizer
import com.anjali.hapticlang.ui.components.ScreenHeader
import com.anjali.hapticlang.ui.components.SectionTitle
import com.anjali.hapticlang.ui.components.StatusChip
import com.anjali.hapticlang.ui.theme.HapticTheme

/**
 * Interactive semantic-to-haptic composer with dark hero timeline visualiser and 2-byte wire preview.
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
    val isPlaying = playbackState is PlaybackState.Playing
    val tierText = buildString {
        append(uiState.detectedTier.name)
        when {
            uiState.detectedTier == CapabilityTier.NONE -> append(" (visual)")
            uiState.forceFullStrength -> append(" (255)")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenHeader(
            title = "Compose Message",
            subtitle = "Choose the four semantic fields to preview and play their tactile pattern."
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusChip(
                text = uiState.hexPayload,
                label = "Payload",
                monospace = true,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
            StatusChip(
                text = uiState.environment.displayLabel(),
                label = "Env"
            )
            StatusChip(
                text = tierText,
                label = "Tier"
            )
        }

        // Hero area: dark high-contrast timeline panel + large primary Play button
        AppCard(tonal = true) {
            PatternVisualizer(
                pattern = uiState.pattern,
                playbackState = playbackState,
                heroDark = true
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HapticPlayButton(
                    label = if (isPlaying) "Replay" else "Play Pattern",
                    isPlaying = isPlaying,
                    onClick = onPlay,
                    minHeight = 54.dp,
                    icon = HapticIcons.Play,
                    iconDescription = if (isPlaying) "Replay haptic pattern" else "Play haptic pattern",
                    modifier = Modifier.weight(1f)
                )
                HapticOutlinedButton(
                    onClick = onStop,
                    enabled = isPlaying,
                    minHeight = 54.dp
                ) {
                    Icon(
                        imageVector = HapticIcons.Stop,
                        contentDescription = "Stop playback",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        AppCard(title = "Environment") {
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
                            text = env.displayLabel(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        AppCard {
            SegmentedFieldSelector(
                title = "1. Urgency",
                field = HapticField.URGENCY,
                options = Urgency.entries,
                selected = uiState.selectedMessage.urgency,
                labelFor = { it.displayLabel() },
                onSelect = onSelectUrgency
            )

            DirectionFieldSelector(
                selected = uiState.selectedMessage.direction,
                onSelect = onSelectDirection
            )

            SegmentedFieldSelector(
                title = "3. Distance",
                field = HapticField.DISTANCE,
                options = Distance.entries,
                selected = uiState.selectedMessage.distance,
                labelFor = { it.displayLabel() },
                onSelect = onSelectDistance
            )

            SegmentedFieldSelector(
                title = "4. Confirm",
                field = HapticField.CONFIRM,
                options = Confirm.entries,
                selected = uiState.selectedMessage.confirm,
                labelFor = { if (it == Confirm.ACTION_REQUIRED) "Action required" else "None" },
                onSelect = onSelectConfirm
            )
        }
    }
}

@Composable
private fun <T> SegmentedFieldSelector(
    title: String,
    field: HapticField,
    options: List<T>,
    selected: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit
) {
    val palette = HapticTheme.fieldColors.forField(field)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(
            title = title,
            trailing = { FieldChip(field = field) }
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = palette.container,
                        activeContentColor = palette.onContainer,
                        activeBorderColor = palette.accent
                    ),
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
}

@Composable
private fun DirectionFieldSelector(
    selected: Direction,
    onSelect: (Direction) -> Unit
) {
    val palette = HapticTheme.fieldColors.forField(HapticField.DIRECTION)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(
            title = "2. Direction",
            trailing = { FieldChip(field = HapticField.DIRECTION) }
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Direction.entries.forEach { option ->
                val isSelected = option == selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelect(option) },
                    label = { Text(option.displayLabel()) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.container,
                        selectedLabelColor = palette.onContainer
                    ),
                    border = if (isSelected) {
                        BorderStroke(1.5.dp, palette.accent)
                    } else {
                        FilterChipDefaults.filterChipBorder(enabled = true, selected = false)
                    }
                )
            }
        }
    }
}

private fun Environment.displayLabel(): String =
    name.lowercase().replaceFirstChar { it.uppercase() }

private fun Enum<*>.displayLabel(): String =
    name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
