package com.anjali.hapticlang

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.anjali.hapticlang.di.AppContainer
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.ui.HapticLangViewModel
import com.anjali.hapticlang.ui.components.HapticIcons
import com.anjali.hapticlang.ui.screens.ComposerScreen
import com.anjali.hapticlang.ui.screens.QuizScreen
import com.anjali.hapticlang.ui.screens.ResultsScreen
import com.anjali.hapticlang.ui.screens.SettingsScreen
import com.anjali.hapticlang.ui.screens.TrainScreen
import com.anjali.hapticlang.ui.theme.HapticLangTheme

private enum class AppTab(
    val label: String,
    val icon: ImageVector
) {
    COMPOSER("Composer", HapticIcons.Composer),
    TRAIN("Train", HapticIcons.Train),
    QUIZ("Quiz", HapticIcons.Quiz),
    RESULTS("Results", HapticIcons.Results),
    SETTINGS("Settings", HapticIcons.Settings)
}

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: HapticLangViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = AppContainer(applicationContext)
        viewModel = ViewModelProvider(
            this,
            HapticLangViewModel.Factory(container)
        )[HapticLangViewModel::class.java]

        enableEdgeToEdge()
        setContent {
            HapticLangTheme {
                HapticLangAppShell(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HapticLangAppShell(viewModel: HapticLangViewModel) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsState()
    val quizPhase by viewModel.quizPhase.collectAsState()
    val quizRecords by viewModel.quizRecords.collectAsState()
    val playbackState by viewModel.playbackState.collectAsState()
    var selectedTab by rememberSaveable { mutableStateOf<AppTab?>(null) }

    // Cancel vibration and progress animation whenever the app goes to the background.
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                viewModel.stopPlayback()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopPlayback()
        }
    }

    if (!uiState.isLoaded) {
        Box(modifier = Modifier.fillMaxSize())
        return
    }

    // Send first-time users to Calibration (Settings) before Composer.
    val activeTab = selectedTab ?: if (uiState.hasCompletedCalibration) {
        AppTab.COMPOSER
    } else {
        AppTab.SETTINGS
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "HapticLang",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "• ${activeTab.label}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp
            ) {
                AppTab.entries.forEach { tab ->
                    val isSelected = activeTab == tab
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = {
                            viewModel.stopPlayback()
                            selectedTab = tab
                        },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        label = {
                            Text(
                                text = tab.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            if (uiState.detectedTier == CapabilityTier.NONE) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = HapticIcons.Warning,
                            contentDescription = "No vibrator warning",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "This device has no vibrator, so HapticLang is running in visual-only mode",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            if (!uiState.hasSeenVibrationHint) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = HapticIcons.Info,
                            contentDescription = "Vibration tip",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "If you feel nothing, check your phone's vibration intensity and Battery Saver.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = viewModel::dismissVibrationHint,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Got it")
                        }
                    }
                }
            }

            Crossfade(
                targetState = activeTab,
                animationSpec = tween(durationMillis = 200),
                modifier = Modifier.weight(1f),
                label = "tab_crossfade"
            ) { tab ->
                when (tab) {
                    AppTab.COMPOSER -> ComposerScreen(
                        uiState = uiState,
                        playbackState = playbackState,
                        onSelectEnvironment = viewModel::setEnvironment,
                        onSelectUrgency = viewModel::setUrgency,
                        onSelectDirection = viewModel::setDirection,
                        onSelectDistance = viewModel::setDistance,
                        onSelectConfirm = viewModel::setConfirm,
                        onPlay = viewModel::playCurrent,
                        onStop = viewModel::stopPlayback
                    )
                    AppTab.TRAIN -> TrainScreen(
                        uiState = uiState,
                        playbackState = playbackState,
                        onPlayItem = viewModel::playTrainingItem,
                        onStop = viewModel::stopPlayback
                    )
                    AppTab.QUIZ -> QuizScreen(
                        uiState = uiState,
                        quizPhase = quizPhase,
                        playbackState = playbackState,
                        onStartRound = viewModel::startQuizRound,
                        onPlayTrial = viewModel::playQuizTrial,
                        onSelectUrgency = viewModel::selectQuizUrgency,
                        onSelectDirection = viewModel::selectQuizDirection,
                        onSelectDistance = viewModel::selectQuizDistance,
                        onSelectConfirm = viewModel::selectQuizConfirm,
                        onSubmitTrial = viewModel::submitQuizTrial,
                        onAdvanceAfterSubmit = viewModel::advanceAfterSubmit,
                        onExitRound = viewModel::resetQuizToSetup,
                        onLeaveTrial = viewModel::stopPlayback,
                        onFinishSummary = viewModel::resetQuizToSetup
                    )
                    AppTab.RESULTS -> ResultsScreen(
                        records = quizRecords,
                        onClearAllQuizData = viewModel::clearAllQuizData
                    )
                    AppTab.SETTINGS -> SettingsScreen(
                        uiState = uiState,
                        onSelectParticipant = viewModel::selectParticipant,
                        onSelectEnvironment = viewModel::setEnvironment,
                        onSetForceFullStrength = viewModel::setForceFullStrength,
                        onTestCalibration = viewModel::testCalibration,
                        onSaveCalibration = { scale ->
                            val isOnboarding = !uiState.hasCompletedCalibration
                            viewModel.saveCalibration(scale)
                            if (isOnboarding) {
                                selectedTab = AppTab.COMPOSER
                            }
                        },
                        onResetParticipantProfile = viewModel::resetActiveParticipantProfile
                    )
                }
            }
        }
    }
}
