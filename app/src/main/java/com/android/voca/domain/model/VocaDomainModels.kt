package com.android.voca.domain.model

import java.io.File

/**
 * Status pemrosesan analisis pascarekam untuk sebuah sesi latihan.
 * Sesi dan playback tetap harus dapat dibuka meski STT gagal atau dilewati.
 */
enum class AnalysisStatus {
    PENDING,
    PROCESSING,
    COMPLETED,
    FAILED
}

/**
 * Jenis marker linimasa yang dirender pada waveform layar Review.
 * Kandidat eksperimental diberi akhiran CANDIDATE agar tidak diklaim sebagai label definitif
 * sebelum lolos validasi precision/recall.
 */
enum class TimelineMarkerType {
    FILLER_ACOUSTIC_CANDIDATE,
    FILLER_LEXICAL_CANDIDATE,
    LONG_PAUSE,
    PROSODY_CANDIDATE,
    TOO_QUIET,
    TOO_FAST,
    TOO_SLOW,
    USER_NOTE
}

/**
 * Marker hasil analisis DSP atau anotasi yang menunjuk posisi relatif terhadap berkas WAV.
 */
data class DspMarker(
    val timestampMs: Long,
    val durationMs: Long,
    val type: TimelineMarkerType,
    val label: String = ""
)

/**
 * Artefak hasil finalisasi perekaman audio (Fase 1).
 * Memisahkan empat jenis durasi agar timeline WAV dan durasi sesi latihan tidak tercampur (D-002).
 */
data class RecordingArtifact(
    val wavFile: File,
    val recordedAudioDurationMs: Long,
    val activeSessionDurationMs: Long,
    val wallClockDurationMs: Long = activeSessionDurationMs,
    val activeSpeakingDurationMs: Long = 0L,
    val sampleRateHz: Int = 16_000,
    val channelCount: Int = 1,
    val waveformPeaks: List<Float> = emptyList(),
    val dspMarkers: List<DspMarker> = emptyList()
)
