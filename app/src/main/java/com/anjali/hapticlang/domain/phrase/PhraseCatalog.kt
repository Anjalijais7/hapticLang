package com.anjali.hapticlang.domain.phrase

import com.anjali.hapticlang.domain.encode.HapticTimings

enum class PhrasePulse(val baseMs: Int) {
    TAP(HapticTimings.TAP),
    LONG(HapticTimings.LONG)
}

enum class PhraseGap {
    TICK,
    DIR,
    FIELD
}

data class Phrase(
    val id: Int,
    val label: String,
    val groups: List<List<PhrasePulse>>,
    val intraGroupGap: PhraseGap = PhraseGap.DIR,
    val interGroupGap: PhraseGap = PhraseGap.DIR
)

/**
 * Pure-Kotlin catalog of 8 fixed communicative phrases (ids 0..7)
 * built from existing HapticTimings constants.
 */
object PhraseCatalog {

    val phrases: List<Phrase> = listOf(
        Phrase(
            id = 0,
            label = "Yes",
            groups = listOf(listOf(PhrasePulse.LONG))
        ),
        Phrase(
            id = 1,
            label = "No",
            groups = listOf(listOf(PhrasePulse.TAP, PhrasePulse.TAP))
        ),
        Phrase(
            id = 2,
            label = "Thank you",
            groups = listOf(listOf(PhrasePulse.TAP, PhrasePulse.TAP, PhrasePulse.TAP))
        ),
        Phrase(
            id = 3,
            label = "Slow down",
            groups = listOf(listOf(PhrasePulse.LONG, PhrasePulse.LONG))
        ),
        Phrase(
            id = 4,
            label = "Need water",
            groups = listOf(listOf(PhrasePulse.TAP, PhrasePulse.LONG, PhrasePulse.TAP))
        ),
        Phrase(
            id = 5,
            label = "Come here",
            groups = listOf(listOf(PhrasePulse.LONG, PhrasePulse.TAP, PhrasePulse.TAP))
        ),
        Phrase(
            id = 6,
            label = "Stop",
            groups = listOf(listOf(PhrasePulse.LONG, PhrasePulse.TAP))
        ),
        Phrase(
            id = 7,
            label = "I need help",
            groups = listOf(
                listOf(PhrasePulse.TAP, PhrasePulse.TAP, PhrasePulse.TAP),
                listOf(PhrasePulse.LONG, PhrasePulse.LONG, PhrasePulse.LONG),
                listOf(PhrasePulse.TAP, PhrasePulse.TAP, PhrasePulse.TAP)
            ),
            intraGroupGap = PhraseGap.TICK,
            interGroupGap = PhraseGap.DIR
        )
    )

    private val phrasesById: Map<Int, Phrase> = phrases.associateBy { it.id }

    fun byId(id: Int): Phrase? = phrasesById[id]
}
