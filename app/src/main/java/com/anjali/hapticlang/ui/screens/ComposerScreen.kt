package com.anjali.hapticlang.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.domain.phrase.Phrase
import com.anjali.hapticlang.domain.phrase.PhraseCatalog
import com.anjali.hapticlang.ui.HapticUiState
import com.anjali.hapticlang.ui.PlaybackState
import com.anjali.hapticlang.ui.components.AppCard
import com.anjali.hapticlang.ui.components.PatternVisualizer
import com.anjali.hapticlang.ui.components.PillChip
import com.anjali.hapticlang.ui.components.PrimaryLimeButton
import com.anjali.hapticlang.ui.components.SecondaryDarkButton
import com.anjali.hapticlang.ui.theme.HapticBorder
import com.anjali.hapticlang.ui.theme.HapticCardBase
import com.anjali.hapticlang.ui.theme.HapticChipUnselectedText
import com.anjali.hapticlang.ui.theme.HapticLime
import com.anjali.hapticlang.ui.theme.HapticNearBlack
import com.anjali.hapticlang.ui.theme.HapticNestedSurface
import com.anjali.hapticlang.ui.theme.HapticSecondaryText
import com.anjali.hapticlang.ui.theme.HapticWhite

private enum class ComposerSection(val label: String) {
    MESSAGE("Message"),
    PHRASES("Phrases")
}

/**
 * Interactive semantic-to-haptic composer with a top segmented toggle between
 * the custom Message composer and the quick-tap Phrase Board.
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
    onPlayPhrase: (Phrase) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSection by rememberSaveable { mutableStateOf(ComposerSection.MESSAGE) }

    DisposableEffect(Unit) {
        onDispose { onStop() }
    }

    Column(modifier = modifier.fillMaxSize()) {
        ComposerSegmentedControl(
            selected = activeSection,
            onSelect = { next ->
                if (next != activeSection) {
                    onStop()
                    activeSection = next
                }
            },
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)
        )

        when (activeSection) {
            ComposerSection.MESSAGE -> MessageComposerContent(
                uiState = uiState,
                playbackState = playbackState,
                onSelectEnvironment = onSelectEnvironment,
                onSelectUrgency = onSelectUrgency,
                onSelectDirection = onSelectDirection,
                onSelectDistance = onSelectDistance,
                onSelectConfirm = onSelectConfirm,
                onPlay = onPlay,
                onStop = onStop,
                modifier = Modifier.weight(1f)
            )
            ComposerSection.PHRASES -> PhraseBoardContent(
                uiState = uiState,
                playbackState = playbackState,
                onPlayPhrase = onPlayPhrase,
                onStop = onStop,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ComposerSegmentedControl(
    selected: ComposerSection,
    onSelect: (ComposerSection) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(HapticNestedSurface, CircleShape)
            .border(1.dp, HapticBorder, CircleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ComposerSection.entries.forEach { section ->
            val isSelected = section == selected
            val bg by animateColorAsState(
                targetValue = if (isSelected) HapticLime else Color.Transparent,
                animationSpec = tween(durationMillis = 180),
                label = "segmentBg"
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) HapticNearBlack else HapticChipUnselectedText,
                animationSpec = tween(durationMillis = 180),
                label = "segmentFg"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(bg, CircleShape)
                    .clickable(role = Role.Tab) { onSelect(section) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = section.label,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MessageComposerContent(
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
        AppCard(title = "Composer") {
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
                playbackState = playbackState,
                message = uiState.selectedMessage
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

        AppCard(title = "Message Fields") {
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

        AppCard(title = "Environment") {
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
private fun PhraseBoardContent(
    uiState: HapticUiState,
    playbackState: PlaybackState,
    onPlayPhrase: (Phrase) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    DisposableEffect(Unit) {
        onDispose { onStop() }
    }

    val selectedPhrase = uiState.selectedPhrase
    val phrasePattern = uiState.selectedPhrasePattern
    val phrasePayload = uiState.selectedPhraseHexPayload
    val isPlaying = playbackState is PlaybackState.Playing

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (selectedPhrase != null && phrasePattern != null && phrasePayload != null) {
            AppCard {
                Text(
                    text = selectedPhrase.label,
                    fontSize = 26.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HapticWhite
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PillChip(
                        text = "Payload: $phrasePayload",
                        showDot = true
                    )
                    PillChip(
                        text = "Env: ${uiState.environment.name}"
                    )
                }

                PatternVisualizer(
                    pattern = phrasePattern,
                    playbackState = playbackState,
                    patternLabel = selectedPhrase.label
                )

                SecondaryDarkButton(
                    text = "Stop",
                    onClick = onStop,
                    enabled = isPlaying,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PhraseCatalog.phrases.chunked(2).forEach { rowPhrases ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowPhrases.forEach { phrase ->
                        val isSelected = selectedPhrase?.id == phrase.id
                        PhrasePillCard(
                            phrase = phrase,
                            isSelected = isSelected,
                            isPlaying = isSelected && isPlaying,
                            onClick = { onPlayPhrase(phrase) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowPhrases.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Text(
            text = "Companion and assistive use are proposed applications and have not been validated with those users.",
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = HapticSecondaryText,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun PhrasePillCard(
    phrase: Phrase,
    isSelected: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (isPlaying) HapticLime else HapticCardBase,
        animationSpec = tween(durationMillis = 180),
        label = "phraseCardBg"
    )
    val fg by animateColorAsState(
        targetValue = if (isPlaying) HapticNearBlack else HapticLime,
        animationSpec = tween(durationMillis = 180),
        label = "phraseCardFg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) HapticLime else HapticLime.copy(alpha = 0.35f),
        animationSpec = tween(durationMillis = 180),
        label = "phraseCardBorder"
    )
    val borderWidth = if (isSelected) 2.dp else 1.dp

    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 64.dp),
        shape = CircleShape,
        color = bg,
        contentColor = fg,
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Canvas(modifier = Modifier.size(7.dp)) {
                drawCircle(color = fg)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = phrase.label,
                fontSize = 15.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                color = fg,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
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
