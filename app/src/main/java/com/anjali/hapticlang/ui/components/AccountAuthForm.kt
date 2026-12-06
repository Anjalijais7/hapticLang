package com.anjali.hapticlang.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anjali.hapticlang.ui.AccountUiState
import com.anjali.hapticlang.ui.theme.HapticCardBase
import com.anjali.hapticlang.ui.theme.HapticChipUnselectedBorder
import com.anjali.hapticlang.ui.theme.HapticError
import com.anjali.hapticlang.ui.theme.HapticLime
import com.anjali.hapticlang.ui.theme.HapticSecondaryText
import com.anjali.hapticlang.ui.theme.HapticWhite

enum class AuthFormMode {
    NONE,
    SIGN_IN,
    CREATE_ACCOUNT
}

/**
 * Reusable email/password authentication form shared between the Settings Account card
 * and the first-launch Welcome screen.
 */
@Composable
fun AccountAuthForm(
    mode: AuthFormMode,
    email: String,
    password: String,
    accountState: AccountUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onModeChange: (AuthFormMode) -> Unit,
    onSubmitSignIn: () -> Unit,
    onSubmitSignUp: () -> Unit,
    onSendPasswordReset: () -> Unit,
    onCancel: () -> Unit,
    onClearMessages: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showPassword by rememberSaveable { mutableStateOf(false) }

    NestedCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PillChip(
                    text = "Sign in",
                    selected = mode == AuthFormMode.SIGN_IN,
                    onClick = {
                        onClearMessages()
                        onModeChange(AuthFormMode.SIGN_IN)
                    },
                    modifier = Modifier.weight(1f)
                )
                PillChip(
                    text = "Create account",
                    selected = mode == AuthFormMode.CREATE_ACCOUNT,
                    onClick = {
                        onClearMessages()
                        onModeChange(AuthFormMode.CREATE_ACCOUNT)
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
                    onEmailChange(it)
                    if (accountState.authError != null || accountState.authNotice != null) {
                        onClearMessages()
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
                    onPasswordChange(it)
                    if (accountState.authError != null || accountState.authNotice != null) {
                        onClearMessages()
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

            if (mode == AuthFormMode.CREATE_ACCOUNT) {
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
                        text = if (mode == AuthFormMode.SIGN_IN) {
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
                text = if (mode == AuthFormMode.SIGN_IN) "Sign in" else "Create account",
                enabled = !accountState.isAuthBusy,
                onClick = {
                    if (mode == AuthFormMode.SIGN_IN) {
                        onSubmitSignIn()
                    } else {
                        onSubmitSignUp()
                    }
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (mode == AuthFormMode.SIGN_IN) {
                    TextButton(
                        onClick = onSendPasswordReset,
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
                        onClearMessages()
                        onCancel()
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
