package com.android.voca.domain.contract

import com.android.voca.domain.model.RecordingArtifact
import kotlinx.coroutines.flow.StateFlow
import java.io.File

enum class RecordingState {
    IDLE,
    CALIBRATING,
    RECORDING,
    PAUSED,
    STOPPED
}

data class LiveDspMetrics(
    val normalizedAmplitude: Float = 0f,
    val isSilentTooLong: Boolean = false,
    val isVolumeTooLow: Boolean = false,
    val recordedAudioDurationMs: Long = 0L,
    val activeSessionDurationMs: Long = 0L
)

/**
 * Kontrak paralel anti-bottleneck antara Jalur A (Audio/DSP Engine) dan Jalur C (Compose UI).
 */
interface AudioRecorderContract {
    val state: StateFlow<RecordingState>
    val liveMetrics: StateFlow<LiveDspMetrics>

    suspend fun startCalibrationAndRecord(outputFile: File)
    fun pause()
    fun resume()
    suspend fun stopAndFinalize(): RecordingArtifact
}
