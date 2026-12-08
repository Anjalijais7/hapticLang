package com.anjali.hapticlang

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.anjali.hapticlang.data.WelcomeChoice
import com.anjali.hapticlang.data.WelcomeGate
import com.anjali.hapticlang.di.AppContainer
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.ui.HapticLangViewModel
import com.anjali.hapticlang.ui.components.NestedCard
import com.anjali.hapticlang.ui.components.PrimaryLimeButton
import com.anjali.hapticlang.ui.components.SecondaryDarkButton
import com.anjali.hapticlang.ui.screens.ComposerScreen
import com.anjali.hapticlang.ui.screens.QuizScreen
import com.anjali.hapticlang.ui.screens.ResultsScreen
import com.anjali.hapticlang.ui.screens.SettingsScreen
import com.anjali.hapticlang.ui.screens.TrainScreen
import com.anjali.hapticlang.ui.screens.WelcomeScreen
import com.anjali.hapticlang.ui.theme.HapticBackground
import com.anjali.hapticlang.ui.theme.HapticBorder
import com.anjali.hapticlang.ui.theme.HapticError
import com.anjali.hapticlang.ui.theme.HapticLangTheme
import com.anjali.hapticlang.ui.theme.HapticLime
import com.anjali.hapticlang.ui.theme.HapticNavBackground
import com.anjali.hapticlang.ui.theme.HapticNestedSurface
import com.anjali.hapticlang.ui.theme.HapticSecondaryText
import com.anjali.hapticlang.ui.theme.HapticWhite

private enum class AppTab(val label: String) {
    COMPOSER("Composer"),
    TRAIN("Train"),
    QUIZ("Quiz"),
    RESULTS("Results"),
    SETTINGS("Settings")
}

private val NavBarShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: HapticLangViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = AppContainer(applicationContext)
        viewModel = ViewModelProvider(
            this,
            HapticLangViewModel.Factory(container)
        )[HapticLangViewModel::class.java]

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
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
    val accountState by viewModel.accountState.collectAsState()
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(HapticBackground)
        )
        return
    }

    if (WelcomeGate.shouldShowWelcome(
            isLoaded = uiState.isLoaded,
            hasSeenWelcome = uiState.hasSeenWelcome,
            isSignedIn = accountState.user != null
        )
    ) {
        WelcomeScreen(
            accountState = accountState,
            onSignIn = viewModel::signIn,
            onSignUp = viewModel::signUp,
            onSendPasswordReset = viewModel::sendPasswordReset,
            onClearAccountMessages = viewModel::clearAccountMessages,
            onContinueAsGuest = {
                selectedTab = AppTab.COMPOSER
                viewModel.completeWelcome(WelcomeChoice.GUEST)
            },
            onAuthCompleted = { choice ->
                selectedTab = AppTab.COMPOSER
                viewModel.completeWelcome(choice)
            }
        )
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
        containerColor = HapticBackground,
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "HapticLang",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HapticWhite
                )
            }
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(NavBarShape)
                    .background(HapticNavBackground, NavBarShape)
                    .border(width = 1.dp, color = HapticBorder, shape = NavBarShape)
            ) {
                NavigationBar(
                    containerColor = Color.Transparent,
                    tonalElevation = 0.dp
                ) {
                    AppTab.entries.forEach { tab ->
                        val isSelected = activeTab == tab
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = {
                                viewModel.stopPlayback()
                                selectedTab = tab
                            },
                            icon = { TabIcon(tab) },
                            label = {
                                Text(
                                    text = tab.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = HapticLime,
                                selectedTextColor = HapticLime,
                                indicatorColor = HapticNestedSurface,
                                unselectedIconColor = HapticSecondaryText,
                                unselectedTextColor = HapticSecondaryText
                            )
                        )
                    }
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
                val bannerShape = RoundedCornerShape(20.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(bannerShape)
                        .background(HapticError.copy(alpha = 0.16f), bannerShape)
                        .border(1.dp, HapticError.copy(alpha = 0.45f), bannerShape)
                        .padding(14.dp)
                ) {
                    Text(
                        text = "This device has no vibrator, so HapticLang is running in visual-only mode",
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = HapticWhite
                    )
                }
            }

            if (!uiState.hasSeenVibrationHint) {
                NestedCard(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    contentPadding = PaddingValues(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "If you feel nothing, check your phone's vibration intensity and Battery Saver.",
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = HapticWhite,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        TextButton(
                            onClick = viewModel::dismissVibrationHint,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = "Got it",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HapticLime
                            )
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
                    onPlayPhrase = viewModel::playPhrase,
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
                    records = quizRecords,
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
                    accountState = accountState,
                    onSignIn = viewModel::signIn,
                    onSignUp = viewModel::signUp,
                    onSendPasswordReset = viewModel::sendPasswordReset,
                    onSignOut = viewModel::signOut,
                    onConfirmForceSignOut = viewModel::confirmForceSignOut,
                    onDismissSignOutUnsyncedConfirm = viewModel::dismissSignOutUnsyncedConfirm,
                    onSyncNow = viewModel::syncNow,
                    onDeleteCloudData = viewModel::deleteCloudData,
                    onClearAccountMessages = viewModel::clearAccountMessages,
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

    if (accountState.pendingAdoptPromptForUid != null) {
        AdoptOrDiscardGuestDataDialog(
            onAdopt = { viewModel.resolveGuestDataAdoption(adopt = true) },
            onStartFresh = { viewModel.resolveGuestDataAdoption(adopt = false) }
        )
    }
}

@Composable
private fun AdoptOrDiscardGuestDataDialog(
    onAdopt: () -> Unit,
    onStartFresh: () -> Unit
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = HapticNestedSurface,
            border = BorderStroke(1.dp, HapticBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Existing quiz data found",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HapticWhite
                )
                Text(
                    text = "This phone has quiz data that isn't linked to an account. Add it to this account, or start fresh?",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = HapticSecondaryText
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryLimeButton(
                        text = "Add to my account",
                        onClick = onAdopt
                    )
                    SecondaryDarkButton(
                        text = "Start fresh",
                        onClick = onStartFresh,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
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
                drawRoundRect(tint, Offset(2f, size.height * 0.35f), Size(4.5f, size.height * 0.3f), CornerRadius(2.5f))
                drawRoundRect(tint, Offset(size.width * 0.40f, size.height * 0.14f), Size(4.5f, size.height * 0.72f), CornerRadius(2.5f))
                drawRoundRect(tint, Offset(size.width - 6.5f, size.height * 0.28f), Size(4.5f, size.height * 0.44f), CornerRadius(2.5f))
            }
            AppTab.TRAIN -> {
                drawRoundRect(tint, Offset(2f, 3f), Size(size.width - 4f, size.height - 6f), CornerRadius(4f), style = Stroke(stroke))
                drawLine(tint, Offset(size.width / 2f, 3f), Offset(size.width / 2f, size.height - 3f), strokeWidth = stroke, cap = StrokeCap.Round)
            }
            AppTab.QUIZ -> {
                drawCircle(tint, radius = size.minDimension * 0.4f, style = Stroke(stroke))
                drawCircle(tint, radius = size.minDimension * 0.14f)
            }
            AppTab.RESULTS -> {
                drawRoundRect(tint, Offset(2f, size.height * 0.55f), Size(4.5f, size.height * 0.35f), CornerRadius(2.5f))
                drawRoundRect(tint, Offset(size.width * 0.40f, size.height * 0.20f), Size(4.5f, size.height * 0.70f), CornerRadius(2.5f))
                drawRoundRect(tint, Offset(size.width - 6.5f, size.height * 0.40f), Size(4.5f, size.height * 0.50f), CornerRadius(2.5f))
            }
            AppTab.SETTINGS -> {
                drawCircle(tint, radius = size.minDimension * 0.36f, style = Stroke(stroke))
                drawCircle(tint, radius = size.minDimension * 0.13f, style = Stroke(stroke))
            }
        }
    }
}
