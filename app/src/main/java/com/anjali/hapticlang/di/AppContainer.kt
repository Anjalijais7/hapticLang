package com.anjali.hapticlang.di

import android.content.Context
import com.anjali.hapticlang.data.ProfileStore
import com.anjali.hapticlang.data.QuizStore
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.platform.DeviceCapabilities
import com.anjali.hapticlang.platform.HapticPlayer

/**
 * Manual dependency container shared across the app (no DI framework needed).
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val detectedTier: CapabilityTier = DeviceCapabilities.detectTier(appContext)
    val hapticPlayer: HapticPlayer = HapticPlayer(appContext)
    val profileStore: ProfileStore = ProfileStore(appContext)
    val quizStore: QuizStore = QuizStore(appContext)
}
