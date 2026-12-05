package com.anjali.hapticlang.domain.train

import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.HapticField
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.Urgency

data class TrainingItem(
    val id: String,
    val name: String,
    val memoryAid: String,
    val field: HapticField,
    val sampleMessage: HapticMessage
)

data class TrainingSection(
    val field: HapticField,
    val title: String,
    val summary: String,
    val items: List<TrainingItem>
)

/**
 * Pure-Kotlin catalog of the 11 HapticLang elements grouped into 4 sections.
 * Each item demonstrates its element alongside neutral values for the other fields.
 */
object TrainingCatalog {

    val neutralMessage = HapticMessage(
        urgency = Urgency.MEDIUM,
        direction = Direction.STRAIGHT,
        distance = Distance.MID,
        confirm = Confirm.NONE
    )

    val sections: List<TrainingSection> = listOf(
        TrainingSection(
            field = HapticField.URGENCY,
            title = "1. Urgency",
            summary = "The longer the first buzz, the more urgent.",
            items = listOf(
                TrainingItem(
                    id = "urgency_low",
                    name = "Low (100 ms)",
                    memoryAid = "The longer the first buzz, the more urgent.",
                    field = HapticField.URGENCY,
                    sampleMessage = neutralMessage.copy(urgency = Urgency.LOW)
                ),
                TrainingItem(
                    id = "urgency_medium",
                    name = "Medium (250 ms)",
                    memoryAid = "The longer the first buzz, the more urgent.",
                    field = HapticField.URGENCY,
                    sampleMessage = neutralMessage.copy(urgency = Urgency.MEDIUM)
                ),
                TrainingItem(
                    id = "urgency_high",
                    name = "High (500 ms)",
                    memoryAid = "The longer the first buzz, the more urgent.",
                    field = HapticField.URGENCY,
                    sampleMessage = neutralMessage.copy(urgency = Urgency.HIGH)
                )
            )
        ),
        TrainingSection(
            field = HapticField.DIRECTION,
            title = "2. Direction",
            summary = "Pulse count and pulse length tell the four directions apart.",
            items = listOf(
                TrainingItem(
                    id = "dir_right",
                    name = "Right",
                    memoryAid = "Right: one long buzz.",
                    field = HapticField.DIRECTION,
                    sampleMessage = neutralMessage.copy(direction = Direction.RIGHT)
                ),
                TrainingItem(
                    id = "dir_left",
                    name = "Left",
                    memoryAid = "Left: two quick taps.",
                    field = HapticField.DIRECTION,
                    sampleMessage = neutralMessage.copy(direction = Direction.LEFT)
                ),
                TrainingItem(
                    id = "dir_straight",
                    name = "Straight",
                    memoryAid = "Straight: three quick taps.",
                    field = HapticField.DIRECTION,
                    sampleMessage = neutralMessage.copy(direction = Direction.STRAIGHT)
                ),
                TrainingItem(
                    id = "dir_turn_around",
                    name = "Turn around",
                    memoryAid = "Turn around: two long buzzes.",
                    field = HapticField.DIRECTION,
                    sampleMessage = neutralMessage.copy(direction = Direction.TURN_AROUND)
                )
            )
        ),
        TrainingSection(
            field = HapticField.DISTANCE,
            title = "3. Distance",
            summary = "\"Closer = more taps\" (Far 1, Mid 2, Near 3).",
            items = listOf(
                TrainingItem(
                    id = "dist_far",
                    name = "Far (1 tick)",
                    memoryAid = "\"Closer = more taps\" (Far 1, Mid 2, Near 3).",
                    field = HapticField.DISTANCE,
                    sampleMessage = neutralMessage.copy(distance = Distance.FAR)
                ),
                TrainingItem(
                    id = "dist_mid",
                    name = "Mid (2 ticks)",
                    memoryAid = "\"Closer = more taps\" (Far 1, Mid 2, Near 3).",
                    field = HapticField.DISTANCE,
                    sampleMessage = neutralMessage.copy(distance = Distance.MID)
                ),
                TrainingItem(
                    id = "dist_near",
                    name = "Near (3 ticks)",
                    memoryAid = "\"Closer = more taps\" (Far 1, Mid 2, Near 3).",
                    field = HapticField.DISTANCE,
                    sampleMessage = neutralMessage.copy(distance = Distance.NEAR)
                )
            )
        ),
        TrainingSection(
            field = HapticField.CONFIRM,
            title = "4. Confirm",
            summary = "A double buzz at the end means action is required.",
            items = listOf(
                TrainingItem(
                    id = "confirm_action",
                    name = "Action required",
                    memoryAid = "A double buzz at the end means action is required.",
                    field = HapticField.CONFIRM,
                    sampleMessage = neutralMessage.copy(confirm = Confirm.ACTION_REQUIRED)
                )
            )
        )
    )
}
