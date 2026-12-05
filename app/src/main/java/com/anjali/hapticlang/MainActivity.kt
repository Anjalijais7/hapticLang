package com.anjali.hapticlang

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.anjali.hapticlang.di.AppContainer
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.ui.HapticLangViewModel
import com.anjali.hapticlang.ui.screens.ComposerScreen
import com.anjali.hapticlang.ui.screens.QuizScreen
import com.anjali.hapticlang.ui.screens.ResultsScreen
import com.anjali.hapticlang.ui.screens.SettingsScreen
import com.anjali.hapticlang.ui.screens.TrainScreen
import com.anjali.hapticlang.ui.theme.HapticLangTheme

private enum class AppTab(val label: String) {
    COMPOSER("Composer"),
    TRAIN("Train"),
    QUIZ("Quiz"),
    RESULTS("Results"),
    SETTINGS("Settings")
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
        bottomBar = {
            NavigationBar {
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = activeTab == tab,
                        onClick = {
                            viewModel.stopPlayback()
                            selectedTab = tab
                        },
                        icon = { TabIcon(tab) },
                        label = { Text(tab.label) }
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
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Text(
                        text = "This device has no vibrator, so HapticLang is running in visual-only mode",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (!uiState.hasSeenVibrationHint) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "If you feel nothing, check your phone's vibration intensity and Battery Saver.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = viewModel::dismissVibrationHint) {
                            Text("Got it")
                        }
                    }
                }
            }

            val tabModifier = Modifier.weight(1f)
            when (activeTab) {
                AppTab.COMPOSER -> ComposerScreen(
                    uiState = uiState,
                    playbackState = playbackState,
                    onSelectEnvironment = viewModel::setEnvironment,
                    onSelectUrgency = viewModel::setUrgency,
                    onSelectDirection = viewModel::setDirection,
                    onSelectDistance = viewModel::setDistance,
                    onSelectConfirm = viewModel::setConfirm,
                    onPlay = viewModel::playCurrent,
                    onStop = viewModel::stopPlayback,
                    modifier = tabModifier
                )
                AppTab.TRAIN -> TrainScreen(
                    uiState = uiState,
                    playbackState = playbackState,
                    onPlayItem = viewModel::playTrainingItem,
                    onStop = viewModel::stopPlayback,
                    modifier = tabModifier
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
                    onFinishSummary = viewModel::resetQuizToSetup,
                    modifier = tabModifier
                )
                AppTab.RESULTS -> ResultsScreen(
                    records = quizRecords,
                    onClearAllQuizData = viewModel::clearAllQuizData,
                    modifier = tabModifier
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
                    onResetParticipantProfile = viewModel::resetActiveParticipantProfile,
                    modifier = tabModifier
                )
            }
        }
    }
}

@Composable
private fun TabIcon(tab: AppTab) {
    val tint = LocalContentColor.current
    Canvas(modifier = Modifier.size(20.dp)) {
        val stroke = 1.8.dp.toPx()
        when (tab) {
            AppTab.COMPOSER -> {
                drawRoundRect(tint, Offset(2f, size.height * 0.35f), Size(4f, size.height * 0.3f), CornerRadius(2f))
                drawRoundRect(tint, Offset(size.width * 0.42f, size.height * 0.15f), Size(4f, size.height * 0.7f), CornerRadius(2f))
                drawRoundRect(tint, Offset(size.width - 6f, size.height * 0.3f), Size(4f, size.height * 0.4f), CornerRadius(2f))
            }
            AppTab.TRAIN -> {
                drawRoundRect(tint, Offset(2f, 3f), Size(size.width - 4f, size.height - 6f), CornerRadius(3f), style = Stroke(stroke))
                drawLine(tint, Offset(size.width / 2f, 3f), Offset(size.width / 2f, size.height - 3f), strokeWidth = stroke)
            }
            AppTab.QUIZ -> {
                drawCircle(tint, radius = size.minDimension * 0.4f, style = Stroke(stroke))
                drawCircle(tint, radius = size.minDimension * 0.14f)
            }
            AppTab.RESULTS -> {
                drawRect(tint, Offset(2f, size.height * 0.55f), Size(4f, size.height * 0.35f))
                drawRect(tint, Offset(size.width * 0.42f, size.height * 0.2f), Size(4f, size.height * 0.7f))
                drawRect(tint, Offset(size.width - 6f, size.height * 0.4f), Size(4f, size.height * 0.5f))
            }
            AppTab.SETTINGS -> {
                drawCircle(tint, radius = size.minDimension * 0.36f, style = Stroke(stroke))
                drawCircle(tint, radius = size.minDimension * 0.13f, style = Stroke(stroke))
            }
        }
    }
}
