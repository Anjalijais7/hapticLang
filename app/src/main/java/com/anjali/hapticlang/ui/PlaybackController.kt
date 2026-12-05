package com.anjali.hapticlang.ui

import android.os.SystemClock
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.HapticPattern
import com.anjali.hapticlang.platform.HapticPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface PlaybackState {
    data object Idle : PlaybackState
    data class Playing(val progressMs: Long, val totalMs: Long) : PlaybackState
}

/**
 * Drives vibration and the visualiser from one SystemClock.elapsedRealtime() timeline.
 */
class PlaybackController(
    private val scope: CoroutineScope,
    private val player: HapticPlayer,
    val latencyOffsetMs: Long = DEFAULT_LATENCY_OFFSET_MS
) {
    private val _state = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private var progressJob: Job? = null

    fun play(pattern: HapticPattern, tier: CapabilityTier) {
        progressJob?.cancel()
        val totalMs = pattern.totalDurationMs
        if (totalMs <= 0L) {
            player.cancel()
            _state.value = PlaybackState.Idle
            return
        }

        val startMs = SystemClock.elapsedRealtime()
        player.play(pattern, tier)
        _state.value = PlaybackState.Playing(progressMs = 0L, totalMs = totalMs)

        progressJob = scope.launch {
            while (true) {
                val elapsed = SystemClock.elapsedRealtime() - startMs
                val visualProgress = (elapsed - latencyOffsetMs).coerceIn(0L, totalMs)
                _state.value = PlaybackState.Playing(
                    progressMs = visualProgress,
                    totalMs = totalMs
                )
                if (elapsed >= totalMs + latencyOffsetMs) {
                    break
                }
                delay(FRAME_DELAY_MS)
            }
            _state.value = PlaybackState.Idle
        }
    }

    fun cancel() {
        progressJob?.cancel()
        progressJob = null
        player.cancel()
        _state.value = PlaybackState.Idle
    }

    companion object {
        const val DEFAULT_LATENCY_OFFSET_MS = 0L
        private const val FRAME_DELAY_MS = 16L
    }
}
