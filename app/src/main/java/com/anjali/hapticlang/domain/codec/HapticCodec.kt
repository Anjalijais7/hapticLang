package com.anjali.hapticlang.domain.codec

import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.domain.phrase.Phrase
import com.anjali.hapticlang.domain.phrase.PhraseCatalog

/**
 * 2-byte versioned wire format for HapticLang (HAPTIC_SPEC.md Section 10):
 * - byte 0: [ version (4 bits) ][ domain (4 bits) ]
 * - domain 0 (navigation), byte 1: [ direction (2) ][ urgency (2) ][ distance (2) ][ confirm (1) ][ reserved (1) ]
 * - domain 1 (phrases), byte 1: [ phrase id (8 bits) ]
 */
object HapticCodec {

    const val VERSION = 1
    const val DOMAIN_NAVIGATION = 0
    const val DOMAIN_PHRASES = 1

    sealed interface DecodeResult {
        data class Success(val message: HapticMessage) : DecodeResult
        data class PhraseSuccess(val phrase: Phrase) : DecodeResult
        data class Error(val reason: String) : DecodeResult
    }

    fun encode(message: HapticMessage): ByteArray {
        val byte0 = ((VERSION and 0x0F) shl 4) or (DOMAIN_NAVIGATION and 0x0F)

        val dirBits = when (message.direction) {
            Direction.LEFT -> 0
            Direction.RIGHT -> 1
            Direction.STRAIGHT -> 2
            Direction.TURN_AROUND -> 3
        }
        val urgBits = when (message.urgency) {
            Urgency.LOW -> 0
            Urgency.MEDIUM -> 1
            Urgency.HIGH -> 2
        }
        val distBits = when (message.distance) {
            Distance.FAR -> 0
            Distance.MID -> 1
            Distance.NEAR -> 2
        }
        val confirmBit = when (message.confirm) {
            Confirm.NONE -> 0
            Confirm.ACTION_REQUIRED -> 1
        }

        val byte1 = ((dirBits and 0x03) shl 6) or
            ((urgBits and 0x03) shl 4) or
            ((distBits and 0x03) shl 2) or
            ((confirmBit and 0x01) shl 1)

        return byteArrayOf(byte0.toByte(), byte1.toByte())
    }

    fun encode(phrase: Phrase): ByteArray {
        val byte0 = ((VERSION and 0x0F) shl 4) or (DOMAIN_PHRASES and 0x0F)
        val byte1 = phrase.id and 0xFF
        return byteArrayOf(byte0.toByte(), byte1.toByte())
    }

    fun decode(bytes: ByteArray): DecodeResult {
        if (bytes.size != 2) {
            return DecodeResult.Error("Expected 2 bytes, got ${bytes.size}")
        }

        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF

        val version = (b0 ushr 4) and 0x0F
        if (version != VERSION) {
            return DecodeResult.Error("Unsupported HapticCodec version: $version")
        }

        return when (val domain = b0 and 0x0F) {
            DOMAIN_NAVIGATION -> decodeNavigation(b1)
            DOMAIN_PHRASES -> decodePhrase(b1)
            else -> DecodeResult.Error("Unsupported HapticCodec domain: $domain")
        }
    }

    private fun decodeNavigation(b1: Int): DecodeResult {
        val direction = when ((b1 ushr 6) and 0x03) {
            0 -> Direction.LEFT
            1 -> Direction.RIGHT
            2 -> Direction.STRAIGHT
            else -> Direction.TURN_AROUND
        }

        val urgency = when (val u = (b1 ushr 4) and 0x03) {
            0 -> Urgency.LOW
            1 -> Urgency.MEDIUM
            2 -> Urgency.HIGH
            else -> return DecodeResult.Error("Invalid urgency encoding: $u")
        }

        val distance = when (val d = (b1 ushr 2) and 0x03) {
            0 -> Distance.FAR
            1 -> Distance.MID
            2 -> Distance.NEAR
            else -> return DecodeResult.Error("Invalid distance encoding: $d")
        }

        val confirm = if (((b1 ushr 1) and 0x01) == 1) {
            Confirm.ACTION_REQUIRED
        } else {
            Confirm.NONE
        }

        return DecodeResult.Success(
            HapticMessage(
                urgency = urgency,
                direction = direction,
                distance = distance,
                confirm = confirm
            )
        )
    }

    private fun decodePhrase(b1: Int): DecodeResult {
        val phrase = PhraseCatalog.byId(b1)
            ?: return DecodeResult.Error("Unknown phrase id: $b1")
        return DecodeResult.PhraseSuccess(phrase)
    }
}
