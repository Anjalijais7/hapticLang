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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anjali.hapticlang.data.cloud.SyncState
import com.anjali.hapticlang.domain.encode.HapticTimings
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.profile.ProfileValidator
import com.anjali.hapticlang.ui.AccountUiState
import com.anjali.hapticlang.ui.HapticUiState
import com.anjali.hapticlang.ui.components.AppCard
import com.anjali.hapticlang.ui.components.NestedCard
import com.anjali.hapticlang.ui.components.PillChip
import com.anjali.hapticlang.ui.components.PrimaryLimeButton
import com.anjali.hapticlang.ui.components.SecondaryDarkButton
import com.anjali.hapticlang.ui.components.hapticSwitchColors
import com.anjali.hapticlang.ui.theme.HapticCardBase
import com.anjali.hapticlang.ui.theme.HapticChipUnselectedBorder
import com.anjali.hapticlang.ui.theme.HapticError
import com.anjali.hapticlang.ui.theme.HapticLime
import com.anjali.hapticlang.ui.theme.HapticNestedSurface
import com.anjali.hapticlang.ui.theme.HapticPillDark
import com.anjali.hapticlang.ui.theme.HapticSecondaryText
import com.anjali.hapticlang.ui.theme.HapticWhite
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

private enum class AuthFormMode {
    NONE,
    SIGN_IN,
    CREATE_ACCOUNT
}

/**
 * Settings & onboarding calibration screen: optional account & cloud sync, device calibration,
 * capability tier, environment mode, force-full-strength toggle, active participant profile,
 * adaptation history, reset, and About.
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

    val canControlAmplitude = uiState.detectedTier == CapabilityTier.AMPLITUDE ||
        uiState.detectedTier == CapabilityTier.PRIMITIVES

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
            style = MaterialTheme.typography.headlineSmall
        )

        if (!uiState.hasCompletedCalibration) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Text(
                    text = "First launch: test and save your vibration strength below before using Composer.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        AccountCard(
            accountState = accountState,
            onSignIn = onSignIn,
            onSignUp = onSignUp,
            onSendPasswordReset = onSendPasswordReset,
            onSignOut = onSignOut,
            onSyncNow = onSyncNow,
            onDeleteCloudData = onDeleteCloudData,
            onClearAccountMessages = onClearAccountMessages
        )

        // Shared device calibration section
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Amplitude Calibration (Device-wide)",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Scale: ${"%.2f".format(draftScale)}x (effective amplitude $previewAmplitude / 255)",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = draftScale,
                    onValueChange = {
                        draftScale = it
                        savedFeedback = false
                    },
                    enabled = canControlAmplitude,
                    valueRange = HapticTimings.MIN_AMPLITUDE_SCALE..HapticTimings.MAX_AMPLITUDE_SCALE
                )
                if (!canControlAmplitude) {
                    Text(
                        text = "This phone does not report vibration strength control, so HapticLang runs in on/off mode. Message meaning never depends on strength.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { onTestCalibration(draftScale) },
                        enabled = uiState.detectedTier != CapabilityTier.NONE,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Test")
                    }
                    Button(
                        onClick = {
                            onSaveCalibration(draftScale)
                            savedFeedback = true
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save")
                    }
                }
                if (savedFeedback) {
                    Text(
                        text = "Calibration saved.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Hardware & Environment card
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Detected Capability Tier: ${uiState.detectedTier.name}",
                    style = MaterialTheme.typography.titleMedium
                )

                Text(text = "Environment", style = MaterialTheme.typography.labelLarge)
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Force full-strength mode",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = "Simulates a phone without amplitude control (amplitude 255).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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

        // Active participant profile + Reset
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Participant Profile: ${uiState.activeParticipant} (v${uiState.profileVersion})",
                    style = MaterialTheme.typography.titleMedium
                )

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

                Text("speedScale: ${"%.2f".format(uiState.profile.speedScale)}x")
                Text("fieldGapOffset: +${uiState.profile.fieldGapOffset} ms")
                Text("tickDuration: ${uiState.profile.tickDuration} ms")
                Text("repeatMessage: ${uiState.profile.repeatMessage}")
                Text(
                    text = "amplitudeScale (shared device): ${"%.2f".format(uiState.profile.amplitudeScale)}x",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = onResetParticipantProfile,
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                ) {
                    Text("Reset this participant's profile")
                }
            }
        }

        // Last 10 adaptations for active participant
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Adaptation History (Last 10)",
                    style = MaterialTheme.typography.titleMedium
                )
                if (uiState.adaptationHistory.isEmpty()) {
                    Text(
                        text = "No completed quiz rounds for ${uiState.activeParticipant} yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val recentFirst = uiState.adaptationHistory.asReversed()
                    recentFirst.forEachIndexed { idx, entry ->
                        if (idx > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${entry.roundType.label} -> Profile v${entry.resultingVersion}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Accuracies: Urg ${(entry.urgencyAccuracy * 100).roundToInt()}%, " +
                                    "Dir ${(entry.directionAccuracy * 100).roundToInt()}%, " +
                                    "Dist ${(entry.distanceAccuracy * 100).roundToInt()}%, " +
                                    "Conf ${(entry.confirmAccuracy * 100).roundToInt()}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (entry.reasons.isEmpty()) {
                                Text(
                                    text = "No changes needed",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            } else {
                                entry.reasons.forEach { reason ->
                                    Text(
                                        text = "• $reason",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        AboutCard()
    }
}

@Composable
private fun AccountCard(
    accountState: AccountUiState,
    onSignIn: (email: String, password: String, onSuccess: () -> Unit) -> Unit,
    onSignUp: (email: String, password: String, onSuccess: () -> Unit) -> Unit,
    onSendPasswordReset: (email: String) -> Unit,
    onSignOut: () -> Unit,
    onSyncNow: () -> Unit,
    onDeleteCloudData: () -> Unit,
    onClearAccountMessages: () -> Unit
) {
    var formMode by rememberSaveable { mutableStateOf(AuthFormMode.NONE) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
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
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                NestedCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PillChip(
                                text = "Sign in",
                                selected = formMode == AuthFormMode.SIGN_IN,
                                onClick = {
                                    onClearAccountMessages()
                                    formMode = AuthFormMode.SIGN_IN
                                },
                                modifier = Modifier.weight(1f)
                            )
                            PillChip(
                                text = "Create account",
                                selected = formMode == AuthFormMode.CREATE_ACCOUNT,
                                onClick = {
                                    onClearAccountMessages()
                                    formMode = AuthFormMode.CREATE_ACCOUNT
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        val fieldColors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = HapticLime,
                            unfocusedBorderColor = HapticChipUnselectedBorder,
                            focusedTextColor = HapticWhite,
                            unfocusedTextColor = HapticWhite,
                            focusedLabelColor = HapticLime,
                            unfocusedLabelColor = HapticSecondaryText,
                            cursorColor = HapticLime,
                            focusedContainerColor = HapticCardBase,
                            unfocusedContainerColor = HapticCardBase
                        )

                        OutlinedTextField(
                            value = email,
                            onValueChange = {
                                email = it
                                if (accountState.authError != null || accountState.authNotice != null) {
                                    onClearAccountMessages()
                                }
                            },
                            label = { Text("Email", fontSize = 13.sp) },
                            singleLine = true,
                            enabled = !accountState.isAuthBusy,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(16.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                if (accountState.authError != null || accountState.authNotice != null) {
                                    onClearAccountMessages()
                                }
                            },
                            label = { Text("Password", fontSize = 13.sp) },
                            singleLine = true,
                            enabled = !accountState.isAuthBusy,
                            visualTransformation = if (showPassword) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                TextButton(
                                    onClick = { showPassword = !showPassword },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        text = if (showPassword) "Hide" else "Show",
                                        fontSize = 12.sp,
                                        color = HapticLime
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            shape = RoundedCornerShape(16.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (formMode == AuthFormMode.CREATE_ACCOUNT) {
                            Text(
                                text = "Only your email, quiz results and settings are stored in your private cloud space. Participant labels such as P1 are not real names.",
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = HapticSecondaryText
                            )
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

                        if (accountState.isAuthBusy) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = HapticLime
                                )
                                Text(
                                    text = if (formMode == AuthFormMode.SIGN_IN) {
                                        "Signing in..."
                                    } else {
                                        "Creating account..."
                                    },
                                    fontSize = 13.sp,
                                    color = HapticWhite
                                )
                            }
                        }

                        PrimaryLimeButton(
                            text = if (formMode == AuthFormMode.SIGN_IN) "Sign in" else "Create account",
                            enabled = !accountState.isAuthBusy,
                            onClick = {
                                if (formMode == AuthFormMode.SIGN_IN) {
                                    onSignIn(email, password) {
                                        formMode = AuthFormMode.NONE
                                        password = ""
                                    }
                                } else {
                                    onSignUp(email, password) {
                                        formMode = AuthFormMode.NONE
                                        password = ""
                                    }
                                }
                            }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (formMode == AuthFormMode.SIGN_IN) {
                                TextButton(
                                    onClick = { onSendPasswordReset(email) },
                                    enabled = !accountState.isAuthBusy,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        text = "Forgot password",
                                        fontSize = 13.sp,
                                        color = HapticLime
                                    )
                                }
                            } else {
                                Text(text = "", fontSize = 12.sp)
                            }

                            TextButton(
                                onClick = {
                                    onClearAccountMessages()
                                    formMode = AuthFormMode.NONE
                                    password = ""
                                },
                                enabled = !accountState.isAuthBusy,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = "Cancel",
                                    fontSize = 13.sp,
                                    color = HapticSecondaryText
                                )
                            }
                        }
                    }
                }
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

            val isBusy = accountState.syncState is SyncState.Syncing || accountState.isDeletingCloudData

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
                    text = "Sign out",
                    enabled = !isBusy,
                    onClick = { confirmSignOut = true },
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    onClick = { confirmDeleteCloud = true },
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = CircleShape,
                    color = HapticPillDark,
                    contentColor = HapticError,
                    border = BorderStroke(1.dp, HapticError.copy(alpha = 0.50f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (accountState.isDeletingCloudData) "Deleting..." else "Delete cloud data",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HapticError,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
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
                Text("Your quiz records, profiles, and settings stay safely on this phone.")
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

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "About",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "HapticLang v$versionName",
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = "HapticLang is a machine-readable tactile communication layer for Android that encodes urgency, direction, distance, and confirmation into 72 distinct vibration patterns over a 2-byte wire format, locally calibrated to your phone hardware, environment, and personal learning profile.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "GitHub repository: Anjalijais7/hapticLang",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
