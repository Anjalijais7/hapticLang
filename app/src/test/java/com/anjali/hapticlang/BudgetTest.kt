package com.anjali.hapticlang

import com.anjali.hapticlang.domain.encode.HapticEncoder
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.RenderContext
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.domain.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Spec Section 7, 8 & 11.4 (v0.3): timing budgets (default profile) and reference durations.
 */
class BudgetTest {

    @Test
    fun baselineReferenceDurations_matchSpecSection7() {
        val ctx = RenderContext()

        val workedExample = HapticMessage(
            urgency = Urgency.HIGH,
            direction = Direction.LEFT,
            distance = Distance.NEAR,
            confirm = Confirm.ACTION_REQUIRED
        )
        assertEquals(2830L, HapticEncoder.render(workedExample, ctx).totalDurationMs)

        val longest = HapticMessage(
            urgency = Urgency.HIGH,
            direction = Direction.TURN_AROUND,
            distance = Distance.NEAR,
            confirm = Confirm.ACTION_REQUIRED
        )
        assertEquals(3530L, HapticEncoder.render(longest, ctx).totalDurationMs)

        val shortest = HapticMessage(
            urgency = Urgency.LOW,
            direction = Direction.LEFT,
            distance = Distance.FAR,
            confirm = Confirm.NONE
        )
        assertEquals(1320L, HapticEncoder.render(shortest, ctx).totalDurationMs)
    }

    @Test
    fun quietMode_defaultProfile_withinSpecBudget() {
        val allMessages = HapticMessage.allMessages()
        val limits = listOf(1.0f to 3600L, 1.2f to 4300L)

        for ((speed, limitMs) in limits) {
            val ctx = RenderContext(
                profile = UserProfile(speedScale = speed),
                environment = Environment.QUIET
            )
            for (message in allMessages) {
                val totalMs = HapticEncoder.render(message, ctx).totalDurationMs
                assertTrue(
                    "Quiet exceeded $limitMs ms ($totalMs ms) for $message at speed=$speed",
                    totalMs <= limitMs
                )
            }
        }
    }

    @Test
    fun walkingAndPocketSinglePlay_defaultProfile_withinSpecBudget() {
        val allMessages = HapticMessage.allMessages()
        val limits = listOf(1.0f to 4000L, 1.2f to 4800L)

        for (env in listOf(Environment.WALKING, Environment.POCKET)) {
            for ((speed, limitMs) in limits) {
                val ctx = RenderContext(
                    profile = UserProfile(speedScale = speed),
                    environment = env
                )
                for (message in allMessages) {
                    val singlePlayMs = HapticEncoder.renderSinglePlay(message, ctx).totalDurationMs
                    assertTrue(
                        "$env single play exceeded $limitMs ms ($singlePlayMs ms) for $message at speed=$speed",
                        singlePlayMs <= limitMs
                    )
                }
            }
        }
    }
}
