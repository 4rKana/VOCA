package com.android.voca.domain.contract

import com.android.voca.domain.model.DspMarker
import com.android.voca.domain.model.RecordingArtifact
import com.android.voca.domain.model.TimelineMarkerType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Implementasi fake untuk pengembangan UI (Jalur C) dan unit testing tanpa ketergantungan AudioRecord.
 */
class FakeAudioRecorder : AudioRecorderContract {
    private val _state = MutableStateFlow(RecordingState.IDLE)
    override val state: StateFlow<RecordingState> = _state.asStateFlow()

    private val _liveMetrics = MutableStateFlow(LiveDspMetrics())
    override val liveMetrics: StateFlow<LiveDspMetrics> = _liveMetrics.asStateFlow()

    private var currentOutputFile: File? = null

    override suspend fun startCalibrationAndRecord(outputFile: File) {
        currentOutputFile = outputFile
        _state.value = RecordingState.CALIBRATING
        _state.value = RecordingState.RECORDING
        _liveMetrics.value = LiveDspMetrics(
            normalizedAmplitude = 0.45f,
            isSilentTooLong = false,
            isVolumeTooLow = false,
            recordedAudioDurationMs = 1_000L,
            activeSessionDurationMs = 1_000L
        )
    }

    override fun pause() {
        if (_state.value == RecordingState.RECORDING) {
            _state.value = RecordingState.PAUSED
        }
    }

    override fun resume() {
        if (_state.value == RecordingState.PAUSED) {
            _state.value = RecordingState.RECORDING
        }
    }

    override suspend fun stopAndFinalize(): RecordingArtifact {
        _state.value = RecordingState.STOPPED
        val metrics = _liveMetrics.value
        val wavFile = currentOutputFile ?: File("fake_session.wav")
        return RecordingArtifact(
            wavFile = wavFile,
            recordedAudioDurationMs = metrics.recordedAudioDurationMs,
            activeSessionDurationMs = metrics.activeSessionDurationMs,
            wallClockDurationMs = metrics.activeSessionDurationMs,
            activeSpeakingDurationMs = (metrics.recordedAudioDurationMs * 0.8).toLong(),
            waveformPeaks = listOf(0.2f, 0.5f, 0.8f, 0.35f, 0.6f),
            dspMarkers = listOf(
                DspMarker(
                    timestampMs = 500L,
                    durationMs = 1_600L,
                    type = TimelineMarkerType.LONG_PAUSE,
                    label = "Jeda panjang (sample)"
                )
            )
        )
    }
}
