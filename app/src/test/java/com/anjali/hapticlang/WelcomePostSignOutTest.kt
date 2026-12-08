package com.anjali.hapticlang

import com.anjali.hapticlang.data.WelcomeGate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-Kotlin unit tests verifying Welcome screen visibility across sign-out and relaunch flows.
 */
class WelcomePostSignOutTest {

    @Test
    fun afterSignOut_resetsWelcomeFlag_soWelcomeShowsImmediatelyAndAfterRelaunch() {
        // While signed in and having previously seen Welcome, Welcome is hidden.
        assertFalse(
            WelcomeGate.shouldShowWelcome(
                isLoaded = true,
                hasSeenWelcome = true,
                isSignedIn = true
            )
        )

        // After sign-out resets hasSeenWelcome = false and user is null, Welcome appears.
        assertTrue(
            WelcomeGate.shouldShowWelcome(
                isLoaded = true,
                hasSeenWelcome = false,
                isSignedIn = false
            )
        )

        // Closing and reopening before DataStore finishes loading still avoids flicker.
        assertFalse(
            WelcomeGate.shouldShowWelcome(
                isLoaded = false,
                hasSeenWelcome = false,
                isSignedIn = false
            )
        )

        // Once DataStore loads after relaunch with no choice made, Welcome appears again.
        assertTrue(
            WelcomeGate.shouldShowWelcome(
                isLoaded = true,
                hasSeenWelcome = false,
                isSignedIn = false
            )
        )

        // Picking Continue as guest sets hasSeenWelcome = true, dismissing Welcome.
        assertFalse(
            WelcomeGate.shouldShowWelcome(
                isLoaded = true,
                hasSeenWelcome = true,
                isSignedIn = false
            )
        )
    }
}
