package com.anjali.hapticlang

import com.anjali.hapticlang.domain.codec.HapticCodec
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.Urgency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Spec Section 10 & 11.6: 2-byte HapticCodec round trip for all 72 messages
 * and safe error rejection for unknown versions, domains, and malformed payloads.
 */
class CodecTest {

    @Test
    fun all72Messages_encodeDecodeRoundTrip() {
        val allMessages = HapticMessage.allMessages()
        assertEquals(72, allMessages.size)

        val uniqueWirePayloads = mutableSetOf<Pair<Byte, Byte>>()
        for (message in allMessages) {
            val bytes = HapticCodec.encode(message)
            assertEquals(2, bytes.size)
            uniqueWirePayloads.add(bytes[0] to bytes[1])

            val decoded = HapticCodec.decode(bytes)
            assertEquals(HapticCodec.DecodeResult.Success(message), decoded)
        }
        assertEquals(72, uniqueWirePayloads.size)
    }

    @Test
    fun workedExample_matchesSpecBitLayout() {
        // Left (0), High (2), Near (2), Action required (1)
        // byte0: version=1 (0x1), domain=0 (0x0) -> 0x10
        // byte1: 00_10_10_1_0 -> 0x2A
        val message = HapticMessage(
            urgency = Urgency.HIGH,
            direction = Direction.LEFT,
            distance = Distance.NEAR,
            confirm = Confirm.ACTION_REQUIRED
        )
        val encoded = HapticCodec.encode(message)
        assertEquals(0x10.toByte(), encoded[0])
        assertEquals(0x2A.toByte(), encoded[1])
    }

    @Test
    fun unknownVersion_returnsError() {
        val valid = HapticCodec.encode(
            HapticMessage(Urgency.LOW, Direction.RIGHT, Distance.FAR, Confirm.NONE)
        )
        // Set version nibble to 2 (0x20) and 0 (0x00)
        val version2 = byteArrayOf(0x20, valid[1])
        val version0 = byteArrayOf(0x00, valid[1])

        assertTrue(HapticCodec.decode(version2) is HapticCodec.DecodeResult.Error)
        assertTrue(HapticCodec.decode(version0) is HapticCodec.DecodeResult.Error)
    }

    @Test
    fun unknownDomainAndInvalidLengths_returnError() {
        val unknownDomain = byteArrayOf(0x12, 0x00)
        val empty = byteArrayOf()
        val threeBytes = byteArrayOf(0x10, 0x00, 0x00)
        val invalidUrgency = byteArrayOf(0x10, 0x30) // urgency bits = 3
        val invalidDistance = byteArrayOf(0x10, 0x0C) // distance bits = 3

        assertTrue(HapticCodec.decode(unknownDomain) is HapticCodec.DecodeResult.Error)
        assertTrue(HapticCodec.decode(empty) is HapticCodec.DecodeResult.Error)
        assertTrue(HapticCodec.decode(threeBytes) is HapticCodec.DecodeResult.Error)
        assertTrue(HapticCodec.decode(invalidUrgency) is HapticCodec.DecodeResult.Error)
        assertTrue(HapticCodec.decode(invalidDistance) is HapticCodec.DecodeResult.Error)
    }
}
