package com.anjali.hapticlang.domain.model

// Encoded directions (Field 2)
enum class Direction {
    LEFT,
    RIGHT,
    STRAIGHT,
    TURN_AROUND
}

// Encoded urgencies (Field 1)
enum class Urgency {
    LOW,
    MEDIUM,
    HIGH
}

// Encoded distances (Field 3)
enum class Distance {
    FAR,
    MID,
    NEAR
}

// Optional confirmation flag (Field 4)
enum class Confirm {
    NONE,
    ACTION_REQUIRED
}

/**
 * Semantic payload combining all four HapticLang fields (4 x 3 x 3 x 2 = 72 messages).
 */
data class HapticMessage(
    val urgency: Urgency,
    val direction: Direction,
    val distance: Distance,
    val confirm: Confirm
) {
    companion object {
        // Generates all 72 valid HapticLang messages in deterministic order.
        fun allMessages(): List<HapticMessage> = buildList(72) {
            for (urgency in Urgency.entries) {
                for (direction in Direction.entries) {
                    for (distance in Distance.entries) {
                        for (confirm in Confirm.entries) {
                            add(HapticMessage(urgency, direction, distance, confirm))
                        }
                    }
                }
            }
        }
    }
}
