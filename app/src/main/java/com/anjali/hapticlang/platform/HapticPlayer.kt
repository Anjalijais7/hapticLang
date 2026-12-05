package com.anjali.hapticlang.platform

import android.content.Context
import android.os.VibrationEffect
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.HapticPattern

/**
 * Thin Android wrapper that plays a rendered HapticPattern on the device vibrator.
 * Always uses repeat = -1 so waveforms never loop indefinitely.
 */
class HapticPlayer(context: Context) {

    private val vibrator = DeviceCapabilities.getVibrator(context.applicationContext)

    fun play(pattern: HapticPattern, tier: CapabilityTier) {
        if (tier == CapabilityTier.NONE) return
        val activeVibrator = vibrator ?: return
        if (!activeVibrator.hasVibrator()) return

        activeVibrator.cancel()

        val effect = if (tier == CapabilityTier.ON_OFF) {
            VibrationEffect.createWaveform(pattern.timings, -1)
        } else {
            VibrationEffect.createWaveform(pattern.timings, pattern.amplitudes, -1)
        }
        activeVibrator.vibrate(effect)
    }

    fun cancel() {
        vibrator?.cancel()
    }
}
