package com.anjali.hapticlang.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.anjali.hapticlang.data.cloud.SyncState
import com.anjali.hapticlang.domain.encode.HapticTimings
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.profile.ProfileValidator
import com.anjali.hapticlang.ui.AccountUiState
import com.anjali.hapticlang.ui.HapticUiState
import com.anjali.hapticlang.ui.components.AccountAuthForm
import com.anjali.hapticlang.ui.components.AppCard
import com.anjali.hapticlang.ui.components.AuthFormMode
import com.anjali.hapticlang.ui.components.HapticLangLogo
import com.anjali.hapticlang.ui.components.NestedCard
import com.anjali.hapticlang.ui.components.PillChip
import com.anjali.hapticlang.ui.components.PrimaryLimeButton
import com.anjali.hapticlang.ui.components.SecondaryDarkButton
import com.anjali.hapticlang.ui.components.hapticSwitchColors
import com.anjali.hapticlang.ui.theme.HapticBorder
import com.anjali.hapticlang.ui.theme.HapticError
import com.anjali.hapticlang.ui.theme.HapticInactiveTrack
import com.anjali.hapticlang.ui.theme.HapticLime
import com.anjali.hapticlang.ui.theme.HapticNestedSurface
import com.anjali.hapticlang.ui.theme.HapticPillDark
import com.anjali.hapticlang.ui.theme.HapticSecondaryText
import com.anjali.hapticlang.ui.theme.HapticWhite
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

/**
 * Settings & onboarding calibration screen: first-launch banner (AMPLITUDE tier only),
 * Device, Environment, Calibration, Profile, Adaptation History, About, and Account (last).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: HapticUiState,
    accountState: AccountUiState,
    onSignIn: (email: String, password: String, onSuccess: () -> Unit) -> Unit,
    onSignUp: (email: String, password: String, onSuccess: () -> Unit) -> Unit,
    onSendPasswordReset: (email: String) -> Unit,
    onSignOut: () -> Unit,
    onConfirmForceSignOut: () -> Unit,
    onDismissSignOutUnsyncedConfirm: () -> Unit,
    onSyncNow: () -> Unit,
    onDeleteCloudData: () -> Unit,
    onClearAccountMessages: () -> Unit,
    onSelectParticipant: (String) -> Unit,
    onSelectEnvironment: (Environment) -> Unit,
    onSetForceFullStrength: (Boolean) -> Unit,
    onTestCalibration: (Float) -> Unit,
    onSaveCalibration: (Float) -> Unit,
    onResetParticipantProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    var draftScale by remember { mutableFloatStateOf(uiState.profile.amplitudeScale) }
    var savedFeedback by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.profile.amplitudeScale) {
        draftScale = uiState.profile.amplitudeScale
    }

    val canControlAmplitude = (
        uiState.detectedTier == CapabilityTier.AMPLITUDE ||
            uiState.detectedTier == CapabilityTier.PRIMITIVES
        )

    val previewAmplitude = ProfileValidator.effectiveAmplitude(
        amplitudeScale = draftScale,
        environment = uiState.environment,
        tier = uiState.detectedTier,
        forceFullStrength = uiState.forceFullStrength
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Settings & Calibration",
            style = MaterialTheme.typography.headlineSmall,
            color = HapticWhite
        )

        if (uiState.detectedTier == CapabilityTier.AMPLITUDE && !uiState.hasCompletedCalibration) {
            AppCard(title = "First launch") {
                NestedCard {
                    Text(
                        text = "First launch: test and save your vibration strength below before using Composer.",
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = HapticWhite
                    )
                }
            }
        }

        // 1. Device
        AppCard(title = "Device") {
            NestedCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Detected capability tier",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = HapticWhite,
                        modifier = Modifier.weight(1f).padding(end = 12.dp)
                    )
                    PillChip(
                        text = uiState.detectedTier.name,
                        showDot = true,
                        dotColor = if (uiState.detectedTier == CapabilityTier.NONE) {
                            HapticSecondaryText
                        } else {
                            HapticLime
                        }
                    )
                }
            }

            NestedCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Force full-strength mode",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = HapticWhite
                        )
                        Text(
                            text = "Simulates a phone without amplitude control (amplitude 255).",
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = HapticSecondaryText
                        )
                    }
                    Switch(
                        checked = uiState.forceFullStrength,
                        onCheckedChange = onSetForceFullStrength,
                        colors = hapticSwitchColors()
                    )
                }
            }
        }

        // 2. Environment
        AppCard(title = "Environment") {
            Text(
                text = "Listening context",
                fontSize = 13.sp,
                color = HapticSecondaryText
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Environment.entries.forEach { env ->
                    PillChip(
                        text = env.name,
                        selected = env == uiState.environment,
                        onClick = { onSelectEnvironment(env) }
                    )
                }
            }
        }

        // 3. Calibration
        AppCard(title = "Calibration") {
            NestedCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Amplitude calibration (device-wide)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = HapticWhite
                    )
                    Text(
                        text = "Scale: ${"%.2f".format(draftScale)}x (effective amplitude $previewAmplitude / 255)",
                        fontSize = 13.sp,
                        color = HapticSecondaryText
                    )
                    Slider(
                        value = draftScale,
                        onValueChange = {
                            draftScale = it
                            savedFeedback = false
                        },
                        enabled = canControlAmplitude,
                        valueRange = HapticTimings.MIN_AMPLITUDE_SCALE..HapticTimings.MAX_AMPLITUDE_SCALE,
                        colors = SliderDefaults.colors(
                            thumbColor = HapticLime,
                            activeTrackColor = HapticLime,
                            inactiveTrackColor = HapticInactiveTrack,
                            disabledThumbColor = HapticSecondaryText,
                            disabledActiveTrackColor = HapticInactiveTrack,
                            disabledInactiveTrackColor = HapticInactiveTrack.copy(alpha = 0.5f)
                        )
                    )
                    if (!canControlAmplitude) {
                        Text(
                            text = "This phone does not report vibration strength control, so HapticLang runs in on/off mode. Message meaning never depends on strength.",
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = HapticSecondaryText
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SecondaryDarkButton(
                    text = "Test",
                    onClick = { onTestCalibration(draftScale) },
                    enabled = uiState.detectedTier != CapabilityTier.NONE,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                )
                PrimaryLimeButton(
                    text = "Save",
                    onClick = {
                        onSaveCalibration(draftScale)
                        savedFeedback = true
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            if (savedFeedback) {
                Text(
                    text = "Calibration saved.",
                    fontSize = 13.sp,
                    color = HapticLime
                )
            }
        }

        // 4. Profile
        AppCard(title = "Profile") {
            NestedCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = uiState.activeParticipant,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HapticWhite
                    )
                    PillChip(
                        text = "v${uiState.profileVersion}",
                        showDot = true,
                        dotColor = HapticLime
                    )
                }
            }

            if (uiState.knownParticipants.size > 1) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.knownParticipants.forEach { label ->
                        PillChip(
                            text = label,
                            selected = label == uiState.activeParticipant,
                            onClick = { onSelectParticipant(label) }
                        )
                    }
                }
            }

            NestedCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProfileParamRow(
                        label = "speedScale",
                        value = "${"%.2f".format(uiState.profile.speedScale)}x"
                    )
                    ProfileParamRow(
                        label = "fieldGapOffset",
                        value = "+${uiState.profile.fieldGapOffset} ms"
                    )
                    ProfileParamRow(
                        label = "tickDuration",
                        value = "${uiState.profile.tickDuration} ms"
                    )
                    ProfileParamRow(
                        label = "repeatMessage",
                        value = "${uiState.profile.repeatMessage}"
                    )
                    ProfileParamRow(
                        label = "amplitudeScale (shared device)",
                        value = "${"%.2f".format(uiState.profile.amplitudeScale)}x"
                    )
                }
            }

            DestructiveOutlineButton(
                text = "Reset this participant's profile",
                onClick = onResetParticipantProfile,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // 5. Adaptation History
        AppCard(title = "Adaptation History (Last 10)") {
            if (uiState.adaptationHistory.isEmpty()) {
                NestedCard {
                    Text(
                        text = "No completed quiz rounds for ${uiState.activeParticipant} yet.",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = HapticSecondaryText
                    )
                }
            } else {
                val recentFirst = uiState.adaptationHistory.asReversed()
                recentFirst.forEach { entry ->
                    NestedCard {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "${entry.roundType.label} -> Profile v${entry.resultingVersion}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HapticWhite
                            )
                            Text(
                                text = "Accuracies: Urg ${(entry.urgencyAccuracy * 100).roundToInt()}%, " +
                                    "Dir ${(entry.directionAccuracy * 100).roundToInt()}%, " +
                                    "Dist ${(entry.distanceAccuracy * 100).roundToInt()}%, " +
                                    "Conf ${(entry.confirmAccuracy * 100).roundToInt()}%",
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = HapticSecondaryText
                            )
                            if (entry.reasons.isEmpty()) {
                                Text(
                                    text = "No changes needed",
                                    fontSize = 12.sp,
                                    color = HapticWhite
                                )
                            } else {
                                entry.reasons.forEach { reason ->
                                    Text(
                                        text = "• $reason",
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp,
                                        color = HapticWhite
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. About
        AboutCard()

        // 7. Account (last)
        AccountCard(
            accountState = accountState,
            onSignIn = onSignIn,
            onSignUp = onSignUp,
            onSendPasswordReset = onSendPasswordReset,
            onSignOut = onSignOut,
            onConfirmForceSignOut = onConfirmForceSignOut,
            onDismissSignOutUnsyncedConfirm = onDismissSignOutUnsyncedConfirm,
            onSyncNow = onSyncNow,
            onDeleteCloudData = onDeleteCloudData,
            onClearAccountMessages = onClearAccountMessages
        )
    }
}

@Composable
private fun ProfileParamRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = HapticSecondaryText
        )
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = HapticWhite
        )
    }
}

@Composable
private fun DestructiveOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = CircleShape,
        color = HapticPillDark,
        contentColor = HapticError,
        border = BorderStroke(1.dp, HapticError.copy(alpha = 0.50f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = text,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = HapticError,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AccountCard(
    accountState: AccountUiState,
    onSignIn: (email: String, password: String, onSuccess: () -> Unit) -> Unit,
    onSignUp: (email: String, password: String, onSuccess: () -> Unit) -> Unit,
    onSendPasswordReset: (email: String) -> Unit,
    onSignOut: () -> Unit,
    onConfirmForceSignOut: () -> Unit,
    onDismissSignOutUnsyncedConfirm: () -> Unit,
    onSyncNow: () -> Unit,
    onDeleteCloudData: () -> Unit,
    onClearAccountMessages: () -> Unit
) {
    var formMode by rememberSaveable { mutableStateOf(AuthFormMode.NONE) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    var confirmDeleteCloud by rememberSaveable { mutableStateOf(false) }

    val user = accountState.user
    LaunchedEffect(user) {
        if (user != null) {
            formMode = AuthFormMode.NONE
            password = ""
        }
    }

    AppCard(title = "Account") {
        if (!accountState.isConfigured) {
            Text(
                text = "Cloud sync isn't set up in this build",
                fontSize = 14.sp,
                color = HapticSecondaryText
            )
            return@AppCard
        }

        if (user == null) {
            Text(
                text = "You're using HapticLang as a guest. Data stays on this phone.",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = HapticWhite
            )

            if (formMode == AuthFormMode.NONE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PrimaryLimeButton(
                        text = "Sign in",
                        onClick = {
                            onClearAccountMessages()
                            formMode = AuthFormMode.SIGN_IN
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryDarkButton(
                        text = "Create account",
                        onClick = {
                            onClearAccountMessages()
                            formMode = AuthFormMode.CREATE_ACCOUNT
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                    )
                }
            } else {
                AccountAuthForm(
                    mode = formMode,
                    email = email,
                    password = password,
                    accountState = accountState,
                    onEmailChange = { email = it },
                    onPasswordChange = { password = it },
                    onModeChange = { formMode = it },
                    onSubmitSignIn = {
                        onSignIn(email, password) {
                            formMode = AuthFormMode.NONE
                            password = ""
                        }
                    },
                    onSubmitSignUp = {
                        onSignUp(email, password) {
                            formMode = AuthFormMode.NONE
                            password = ""
                        }
                    },
                    onSendPasswordReset = { onSendPasswordReset(email) },
                    onCancel = {
                        formMode = AuthFormMode.NONE
                        password = ""
                    },
                    onClearMessages = onClearAccountMessages
                )
            }
        } else {
            val (statusLabel, dotColor) = when (accountState.syncState) {
                SyncState.Idle -> "Ready to sync" to HapticSecondaryText
                SyncState.Syncing -> "Syncing..." to HapticLime
                is SyncState.Synced -> "Synced" to HapticLime
                SyncState.Offline -> "Offline — saved locally" to HapticSecondaryText
                is SyncState.Error -> "Sync paused" to HapticError
            }

            NestedCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Signed in as",
                        fontSize = 12.sp,
                        color = HapticSecondaryText
                    )
                    Text(
                        text = user.email.ifBlank { user.uid },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HapticWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PillChip(
                            text = statusLabel,
                            showDot = true,
                            dotColor = dotColor
                        )
                        val lastSyncText = (accountState.syncState as? SyncState.Synced)?.let { synced ->
                            val formatted = remember(synced.lastSyncedAtMs) {
                                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                                    .format(Date(synced.lastSyncedAtMs))
                            }
                            "Last synced $formatted"
                        } ?: "Not synced yet"
                        Text(
                            text = lastSyncText,
                            fontSize = 12.sp,
                            color = HapticSecondaryText
                        )
                    }
                    val syncError = (accountState.syncState as? SyncState.Error)?.message
                    if (syncError != null) {
                        Text(
                            text = syncError,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = HapticError
                        )
                    }
                }
            }

            if (accountState.authError != null) {
                Text(
                    text = accountState.authError,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = HapticError
                )
            }
            if (accountState.authNotice != null) {
                Text(
                    text = accountState.authNotice,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = HapticLime
                )
            }

            val isBusy = accountState.syncState is SyncState.Syncing ||
                accountState.isDeletingCloudData ||
                accountState.isSigningOut

            PrimaryLimeButton(
                text = if (accountState.syncState is SyncState.Syncing) "Syncing..." else "Sync now",
                enabled = !isBusy,
                onClick = onSyncNow
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SecondaryDarkButton(
                    text = if (accountState.isSigningOut) "Signing out..." else "Sign out",
                    enabled = !isBusy,
                    onClick = { confirmSignOut = true },
                    modifier = Modifier.weight(1f)
                )
                DestructiveOutlineButton(
                    text = if (accountState.isDeletingCloudData) "Deleting..." else "Delete cloud data",
                    enabled = !isBusy,
                    onClick = { confirmDeleteCloud = true },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            containerColor = HapticNestedSurface,
            titleContentColor = HapticWhite,
            textContentColor = HapticSecondaryText,
            title = { Text("Sign out?") },
            text = {
                Text(
                    "Your data is saved in your account. Signing out removes it from this phone, and you can get it back by signing in."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmSignOut = false
                        onSignOut()
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Sign out", color = HapticLime, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmSignOut = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = HapticSecondaryText)
                }
            }
        )
    }

    if (accountState.showSignOutUnsyncedConfirm) {
        Dialog(onDismissRequest = onDismissSignOutUnsyncedConfirm) {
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
                        text = "Unsynced data",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HapticWhite
                    )
                    Text(
                        text = "Some data hasn't been uploaded and will be lost if you sign out. Sign out anyway?",
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = HapticSecondaryText
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            onClick = onConfirmForceSignOut,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp),
                            shape = CircleShape,
                            color = HapticError,
                            contentColor = HapticWhite
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "Sign out anyway",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = HapticWhite
                                )
                            }
                        }
                        SecondaryDarkButton(
                            text = "Cancel",
                            onClick = onDismissSignOutUnsyncedConfirm,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    if (confirmDeleteCloud) {
        AlertDialog(
            onDismissRequest = { confirmDeleteCloud = false },
            containerColor = HapticNestedSurface,
            titleContentColor = HapticWhite,
            textContentColor = HapticSecondaryText,
            title = { Text("Delete my cloud data?") },
            text = {
                Text("This permanently deletes your quiz records, device calibration, and participant profiles from your cloud space. Your local data on this phone will stay.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteCloud = false
                        onDeleteCloudData()
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Delete cloud data", color = HapticError, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmDeleteCloud = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = HapticSecondaryText)
                }
            }
        )
    }
}

@Composable
private fun AboutCard() {
    val context = LocalContext.current
    val versionName = remember(context) {
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty().ifEmpty { "1.0" }
    }

    AppCard(title = "About") {
        NestedCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HapticLangLogo(
                        size = 44.dp,
                        cornerRadius = 11.dp
                    )
                    Text(
                        text = "HapticLang v$versionName",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HapticWhite
                    )
                }
                Text(
                    text = "HapticLang is a machine-readable tactile communication layer for Android that encodes urgency, direction, distance, and confirmation into 72 distinct vibration patterns over a 2-byte wire format, locally calibrated to your phone hardware, environment, and personal learning profile.",
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = HapticSecondaryText
                )
                Text(
                    text = "GitHub repository: Anjalijais7/hapticLang",
                    fontSize = 12.sp,
                    color = HapticWhite
                )
            }
        }
    }
}
