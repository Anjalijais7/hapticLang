package com.anjali.hapticlang.data.cloud

/**
 * Pure-Kotlin plain-language error mapping for Firebase Authentication error codes and network failures.
 */
object AuthErrorMapper {

    fun mapAuthError(
        errorCode: String?,
        isNetworkError: Boolean = false,
        fallbackMessage: String? = null
    ): String {
        if (isNetworkError) {
            return "No internet connection. Check your connection and try again."
        }
        return when (errorCode) {
            "ERROR_INVALID_EMAIL" -> "Please enter a valid email address."
            "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" ->
                "Incorrect email or password. Please check and try again."
            "ERROR_USER_NOT_FOUND" ->
                "No account found with that email address."
            "ERROR_EMAIL_ALREADY_IN_USE" ->
                "An account with this email already exists. Try signing in instead."
            "ERROR_WEAK_PASSWORD" ->
                "Password is too weak. Use at least 6 characters."
            "ERROR_USER_DISABLED" ->
                "This account has been disabled."
            "ERROR_TOO_MANY_REQUESTS" ->
                "Too many attempts right now. Please wait a moment and try again."
            "ERROR_OPERATION_NOT_ALLOWED" ->
                "Email and password sign-in is not enabled for this Firebase project yet."
            "ERROR_NETWORK_REQUEST_FAILED" ->
                "No internet connection. Check your connection and try again."
            else -> fallbackMessage?.takeIf { it.isNotBlank() }
                ?: "Something went wrong with your account request. Please try again."
        }
    }
}
