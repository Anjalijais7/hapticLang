package com.anjali.hapticlang.platform

import android.content.Context
import android.os.Build
import android.os.Vibrator
import android.os.VibratorManager
import com.anjali.hapticlang.domain.model.CapabilityTier

/**
 * Inspects the device vibrator hardware and maps it to a HapticLang CapabilityTier.
 */
object DeviceCapabilities {

    fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun detectTier(context: Context): CapabilityTier {
        val vibrator = getVibrator(context)
        if (vibrator == null || !vibrator.hasVibrator()) {
            return CapabilityTier.NONE
        }
        return if (vibrator.hasAmplitudeControl()) {
            CapabilityTier.AMPLITUDE
        } else {
            CapabilityTier.ON_OFF
        }
    }
}
