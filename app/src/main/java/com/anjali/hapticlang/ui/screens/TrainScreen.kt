package com.anjali.hapticlang.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anjali.hapticlang.domain.encode.HapticEncoder
import com.anjali.hapticlang.domain.model.HapticField
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.train.TrainingCatalog
import com.anjali.hapticlang.domain.train.TrainingSection
import com.anjali.hapticlang.ui.HapticUiState
import com.anjali.hapticlang.ui.PlaybackState
import com.anjali.hapticlang.ui.components.AppCard
import com.anjali.hapticlang.ui.components.PatternVisualizer
import com.anjali.hapticlang.ui.components.PillChip
import com.anjali.hapticlang.ui.components.PrimaryLimeButton
import com.anjali.hapticlang.ui.components.SecondaryDarkButton
import com.anjali.hapticlang.ui.theme.HapticBorder
import com.anjali.hapticlang.ui.theme.HapticLime
import com.anjali.hapticlang.ui.theme.HapticNearBlack
import com.anjali.hapticlang.ui.theme.HapticPillDark
import com.anjali.hapticlang.ui.theme.HapticSecondaryText
import com.anjali.hapticlang.ui.theme.HapticWhite
import kotlinx.coroutines.launch

/**
 * Guided training screen with four field pill tabs and a swipeable HorizontalPager.
 * Each page fits on screen without scrolling and lets the user preview every element.
 */
@Composable
fun TrainScreen(
    uiState: HapticUiState,
    playbackState: PlaybackState,
    onPlayItem: (String, HapticMessage) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sections = TrainingCatalog.sections
    val pagerState = rememberPagerState(pageCount = { sections.size })
    val coroutineScope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            sections.forEachIndexed { index, section ->
                val isSelected = pagerState.currentPage == index
                TrainFieldTab(
                    label = tabLabel(section.field),
                    selected = isSelected,
                    onClick = {
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(index)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            pageSpacing = 12.dp,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { pageIndex ->
            TrainingSectionPage(
                section = sections[pageIndex],
                uiState = uiState,
                playbackState = playbackState,
                onPlayItem = onPlayItem,
                onStop = onStop
            )
        }
    }
}

@Composable
private fun TrainFieldTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = CircleShape,
        color = if (selected) HapticLime else HapticPillDark,
        contentColor = if (selected) HapticNearBlack else HapticWhite,
        border = if (selected) null else BorderStroke(1.dp, HapticBorder)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) HapticNearBlack else HapticWhite,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrainingSectionPage(
    section: TrainingSection,
    uiState: HapticUiState,
    playbackState: PlaybackState,
    onPlayItem: (String, HapticMessage) -> Unit,
    onStop: () -> Unit
) {
    var selectedIndex by rememberSaveable(section.field.name) { mutableIntStateOf(0) }
    val safeIndex = selectedIndex.coerceIn(0, section.items.lastIndex.coerceAtLeast(0))
    val selectedItem = section.items[safeIndex]

    val renderedPattern = remember(selectedItem.sampleMessage, uiState.renderContext) {
        HapticEncoder.render(selectedItem.sampleMessage, uiState.renderContext)
    }
    val isPlayingThis = uiState.activeTrainingItemId == selectedItem.id &&
        playbackState is PlaybackState.Playing
    val cardPlaybackState = if (isPlayingThis) playbackState else PlaybackState.Idle

    AppCard(
        modifier = Modifier.fillMaxSize(),
        title = section.title,
        headerAction = {
            PillChip(
                text = "${uiState.activeParticipant} v${uiState.profileVersion}",
                showDot = true
            )
        },
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (section.summary != selectedItem.memoryAid) {
                Text(
                    text = section.summary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = HapticSecondaryText
                )
            }
            Text(
                text = selectedItem.memoryAid,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
                color = HapticWhite
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            section.items.forEachIndexed { index, item ->
                PillChip(
                    text = item.name,
                    selected = index == safeIndex,
                    onClick = { selectedIndex = index }
                )
            }
        }

        PatternVisualizer(
            pattern = renderedPattern,
            playbackState = cardPlaybackState,
            highlightedField = section.field,
            compact = true
        )

        Spacer(modifier = Modifier.weight(1f))

        if (isPlayingThis) {
            SecondaryDarkButton(
                text = "Stop",
                onClick = onStop,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
            )
        } else {
            PrimaryLimeButton(
                text = "Play",
                onClick = { onPlayItem(selectedItem.id, selectedItem.sampleMessage) }
            )
        }
    }
}

private fun tabLabel(field: HapticField): String = when (field) {
    HapticField.URGENCY -> "Urgency"
    HapticField.DIRECTION -> "Direction"
    HapticField.DISTANCE -> "Distance"
    HapticField.CONFIRM -> "Confirm"
}
