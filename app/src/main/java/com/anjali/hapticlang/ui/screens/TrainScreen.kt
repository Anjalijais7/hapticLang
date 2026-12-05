package com.anjali.hapticlang.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.anjali.hapticlang.domain.encode.HapticEncoder
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.train.TrainingCatalog
import com.anjali.hapticlang.domain.train.TrainingItem
import com.anjali.hapticlang.ui.HapticUiState
import com.anjali.hapticlang.ui.PlaybackState
import com.anjali.hapticlang.ui.components.AppCard
import com.anjali.hapticlang.ui.components.FieldChip
import com.anjali.hapticlang.ui.components.HapticPlayButton
import com.anjali.hapticlang.ui.components.PatternVisualizer
import com.anjali.hapticlang.ui.components.ScreenHeader
import com.anjali.hapticlang.ui.components.SectionTitle
import com.anjali.hapticlang.ui.components.StatusChip
import com.anjali.hapticlang.ui.theme.HapticTheme

/**
 * Guided training screen teaching all 11 HapticLang elements across 4 sections.
 */
@Composable
fun TrainScreen(
    uiState: HapticUiState,
    playbackState: PlaybackState,
    onPlayItem: (String, HapticMessage) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ScreenHeader(
                    title = "Guided Training",
                    subtitle = "Learn all 11 building blocks before taking the quiz."
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusChip(
                        text = "${uiState.activeParticipant} (v${uiState.profileVersion})",
                        label = "Profile",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    StatusChip(
                        text = "${"%.2f".format(uiState.profile.speedScale)}x",
                        label = "Speed"
                    )
                    StatusChip(
                        text = "+${uiState.profile.fieldGapOffset} ms",
                        label = "Gap"
                    )
                }
            }
        }

        TrainingCatalog.sections.forEach { section ->
            item(key = "header_${section.field.name}") {
                SectionTitle(
                    title = section.title,
                    subtitle = section.summary,
                    trailing = { FieldChip(field = section.field) },
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            items(
                items = section.items,
                key = { it.id }
            ) { item ->
                TrainingElementCard(
                    item = item,
                    uiState = uiState,
                    playbackState = playbackState,
                    onPlay = { onPlayItem(item.id, item.sampleMessage) },
                    onStop = onStop
                )
            }
        }
    }
}

@Composable
private fun TrainingElementCard(
    item: TrainingItem,
    uiState: HapticUiState,
    playbackState: PlaybackState,
    onPlay: () -> Unit,
    onStop: () -> Unit
) {
    val palette = HapticTheme.fieldColors.forField(item.field)
    val renderedPattern = remember(item.sampleMessage, uiState.renderContext) {
        HapticEncoder.render(item.sampleMessage, uiState.renderContext)
    }
    val isPlayingThis = uiState.activeTrainingItemId == item.id &&
        playbackState is PlaybackState.Playing
    val cardPlaybackState = if (isPlayingThis) playbackState else PlaybackState.Idle

    AppCard(accentColor = palette.accent) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            )

            HapticPlayButton(
                label = if (isPlayingThis) "Stop" else "Play",
                isPlaying = isPlayingThis,
                outlined = isPlayingThis,
                onClick = if (isPlayingThis) onStop else onPlay,
                iconDescription = if (isPlayingThis) "Stop ${item.name}" else "Play ${item.name}"
            )
        }

        // Highlighted memory aid line
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            color = palette.container,
            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f))
        ) {
            Text(
                text = item.memoryAid,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = palette.onContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        PatternVisualizer(
            pattern = renderedPattern,
            playbackState = cardPlaybackState,
            highlightedField = item.field,
            compact = true
        )
    }
}
