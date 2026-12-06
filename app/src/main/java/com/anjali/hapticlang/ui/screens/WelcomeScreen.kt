package com.anjali.hapticlang.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anjali.hapticlang.data.WelcomeChoice
import com.anjali.hapticlang.ui.AccountUiState
import com.anjali.hapticlang.ui.components.AccountAuthForm
import com.anjali.hapticlang.ui.components.AppCard
import com.anjali.hapticlang.ui.components.AuthFormMode
import com.anjali.hapticlang.ui.components.HapticLangLogo
import com.anjali.hapticlang.ui.components.PrimaryLimeButton
import com.anjali.hapticlang.ui.components.SecondaryDarkButton
import com.anjali.hapticlang.ui.theme.HapticBackground
import com.anjali.hapticlang.ui.theme.HapticSecondaryText
import com.anjali.hapticlang.ui.theme.HapticWhite

/**
 * First-launch Welcome screen allowing users to sign in, create an account, or continue as guest.
 */
@Composable
fun WelcomeScreen(
    accountState: AccountUiState,
    onSignIn: (email: String, password: String, onSuccess: () -> Unit) -> Unit,
    onSignUp: (email: String, password: String, onSuccess: () -> Unit) -> Unit,
    onSendPasswordReset: (email: String) -> Unit,
    onClearAccountMessages: () -> Unit,
    onContinueAsGuest: () -> Unit,
    onAuthCompleted: (WelcomeChoice) -> Unit,
    modifier: Modifier = Modifier
) {
    var formMode by rememberSaveable { mutableStateOf(AuthFormMode.NONE) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(HapticBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        HapticLangLogo(
            size = 104.dp,
            cornerRadius = 26.dp
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "HapticLang",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = HapticWhite,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Feel the message. A language you can read through touch.",
            fontSize = 15.sp,
            lineHeight = 21.sp,
            color = HapticSecondaryText,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(28.dp))

        AppCard(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!accountState.isConfigured) {
                Text(
                    text = "Cloud sync isn't set up in this build.",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = HapticSecondaryText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                SecondaryDarkButton(
                    text = "Continue as guest",
                    onClick = onContinueAsGuest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                )
                Text(
                    text = "Guest mode works fully offline. You can sign in later from Settings.",
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = HapticSecondaryText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            } else if (formMode == AuthFormMode.NONE) {
                PrimaryLimeButton(
                    text = "Sign in",
                    onClick = {
                        onClearAccountMessages()
                        formMode = AuthFormMode.SIGN_IN
                    }
                )
                SecondaryDarkButton(
                    text = "Create account",
                    onClick = {
                        onClearAccountMessages()
                        formMode = AuthFormMode.CREATE_ACCOUNT
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                )
                SecondaryDarkButton(
                    text = "Continue as guest",
                    onClick = onContinueAsGuest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                )
                Text(
                    text = "Guest mode works fully offline. You can sign in later from Settings.",
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = HapticSecondaryText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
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
                            password = ""
                            onAuthCompleted(WelcomeChoice.SIGNED_IN)
                        }
                    },
                    onSubmitSignUp = {
                        onSignUp(email, password) {
                            password = ""
                            onAuthCompleted(WelcomeChoice.CREATED_ACCOUNT)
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
        }
    }
}
