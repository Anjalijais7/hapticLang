package com.anjali.hapticlang.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anjali.hapticlang.domain.encode.HapticEncoder
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.train.TrainingCatalog
import com.anjali.hapticlang.domain.train.TrainingItem
import com.anjali.hapticlang.ui.HapticUiState
import com.anjali.hapticlang.ui.PlaybackState
import com.anjali.hapticlang.ui.components.PatternVisualizer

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
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Train",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Learn the four parts of a HapticLang message, then take the quiz.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Active profile: ${uiState.activeParticipant} (v${uiState.profileVersion}) • ${"%.2f".format(uiState.profile.speedScale)}x speed, +${uiState.profile.fieldGapOffset} ms gap",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        TrainingCatalog.sections.forEach { section ->
            item(key = "header_${section.field.name}") {
                Column(
                    modifier = Modifier.padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = section.title,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = section.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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
    val renderedPattern = remember(item.sampleMessage, uiState.renderContext) {
        HapticEncoder.render(item.sampleMessage, uiState.renderContext)
    }
    val isPlayingThis = uiState.activeTrainingItemId == item.id &&
        playbackState is PlaybackState.Playing
    val cardPlaybackState = if (isPlayingThis) playbackState else PlaybackState.Idle

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = item.memoryAid,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (isPlayingThis) {
                    OutlinedButton(onClick = onStop) {
                        Text("Stop")
                    }
                } else {
                    Button(onClick = onPlay) {
                        Text("Play")
                    }
                }
            }

            PatternVisualizer(
                pattern = renderedPattern,
                playbackState = cardPlaybackState,
                highlightedField = item.field,
                compact = true
            )
        }
    }
}
