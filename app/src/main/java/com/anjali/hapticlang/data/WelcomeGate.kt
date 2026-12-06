package com.anjali.hapticlang.data

/**
 * Records which path the user took on the first-launch Welcome screen.
 */
enum class WelcomeChoice {
    NONE,
    GUEST,
    SIGNED_IN,
    CREATED_ACCOUNT;

    companion object {
        fun fromStorage(raw: String?): WelcomeChoice =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

/**
 * Pure-Kotlin decision logic for showing the first-launch Welcome screen exactly once.
 */
object WelcomeGate {

    fun shouldShowWelcome(
        isLoaded: Boolean,
        hasSeenWelcome: Boolean,
        isSignedIn: Boolean
    ): Boolean {
        if (!isLoaded) return false
        if (isSignedIn) return false
        return !hasSeenWelcome
    }
}
