package com.anjali.hapticlang

import com.anjali.hapticlang.data.WelcomeChoice
import com.anjali.hapticlang.data.WelcomeGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-Kotlin unit tests for the first-launch Welcome decision logic.
 */
class WelcomeGateTest {

    @Test
    fun beforeDataStoreLoads_neverShowsWelcomeToAvoidFlicker() {
        assertFalse(
            WelcomeGate.shouldShowWelcome(
                isLoaded = false,
                hasSeenWelcome = false,
                isSignedIn = false
            )
        )
    }

    @Test
    fun firstLaunchSignedOut_showsWelcomeOnce() {
        assertTrue(
            WelcomeGate.shouldShowWelcome(
                isLoaded = true,
                hasSeenWelcome = false,
                isSignedIn = false
            )
        )
        assertFalse(
            WelcomeGate.shouldShowWelcome(
                isLoaded = true,
                hasSeenWelcome = true,
                isSignedIn = false
            )
        )
    }

    @Test
    fun alreadySignedIn_skipsWelcome() {
        assertFalse(
            WelcomeGate.shouldShowWelcome(
                isLoaded = true,
                hasSeenWelcome = false,
                isSignedIn = true
            )
        )
        assertFalse(
            WelcomeGate.shouldShowWelcome(
                isLoaded = true,
                hasSeenWelcome = true,
                isSignedIn = true
            )
        )
    }

    @Test
    fun welcomeChoiceFromStorage_parsesKnownAndFallsBackToNone() {
        assertEquals(WelcomeChoice.GUEST, WelcomeChoice.fromStorage("GUEST"))
        assertEquals(WelcomeChoice.SIGNED_IN, WelcomeChoice.fromStorage("SIGNED_IN"))
        assertEquals(WelcomeChoice.CREATED_ACCOUNT, WelcomeChoice.fromStorage("CREATED_ACCOUNT"))
        assertEquals(WelcomeChoice.NONE, WelcomeChoice.fromStorage(null))
        assertEquals(WelcomeChoice.NONE, WelcomeChoice.fromStorage("UNKNOWN_VALUE"))
    }
}
