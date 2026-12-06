package com.anjali.hapticlang

import com.anjali.hapticlang.data.cloud.AuthErrorMapper
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthErrorMapperTest {

    @Test
    fun mapsCommonFirebaseAuthErrorCodesToPlainLanguage() {
        assertTrue(
            AuthErrorMapper.mapAuthError("ERROR_WRONG_PASSWORD")
                .contains("Incorrect email or password", ignoreCase = true)
        )
        assertTrue(
            AuthErrorMapper.mapAuthError("ERROR_INVALID_CREDENTIAL")
                .contains("Incorrect email or password", ignoreCase = true)
        )
        assertTrue(
            AuthErrorMapper.mapAuthError("ERROR_EMAIL_ALREADY_IN_USE")
                .contains("already exists", ignoreCase = true)
        )
        assertTrue(
            AuthErrorMapper.mapAuthError("ERROR_WEAK_PASSWORD")
                .contains("6 characters", ignoreCase = true)
        )
        assertTrue(
            AuthErrorMapper.mapAuthError("ERROR_USER_NOT_FOUND")
                .contains("No account found", ignoreCase = true)
        )
        assertTrue(
            AuthErrorMapper.mapAuthError(null, isNetworkError = true)
                .contains("No internet", ignoreCase = true)
        )
    }
}
