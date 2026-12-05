package com.anjali.hapticlang

import com.anjali.hapticlang.domain.encode.HapticDecoder
import com.anjali.hapticlang.domain.encode.HapticEncoder
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.HapticField
import com.anjali.hapticlang.domain.model.RenderContext
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.domain.train.TrainingCatalog
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pure-Kotlin tests verifying the 11 training items and their neutral-context sample messages.
 */
class TrainingCatalogTest {

    @Test
    fun catalog_hasFourSectionsAndElevenElements() {
        assertEquals(4, TrainingCatalog.sections.size)
        val allItems = TrainingCatalog.sections.flatMap { it.items }
        assertEquals(11, allItems.size)
        assertEquals(11, allItems.map { it.id }.toSet().size)
        assertEquals(11, allItems.map { it.field to it.sampleMessage }.toSet().size)
    }

    @Test
    fun eachTrainingItem_usesNeutralValuesForOtherFieldsAndDecodesCleanly() {
        val ctx = RenderContext()
        val allItems = TrainingCatalog.sections.flatMap { it.items }

        for (item in allItems) {
            val m = item.sampleMessage
            if (item.field != HapticField.URGENCY) assertEquals(Urgency.MEDIUM, m.urgency)
            if (item.field != HapticField.DIRECTION) assertEquals(Direction.STRAIGHT, m.direction)
            if (item.field != HapticField.DISTANCE) assertEquals(Distance.MID, m.distance)
            if (item.field != HapticField.CONFIRM) assertEquals(Confirm.NONE, m.confirm)

            val pattern = HapticEncoder.render(m, ctx)
            assertEquals(m, HapticDecoder.decode(pattern, ctx))
        }
    }
}
