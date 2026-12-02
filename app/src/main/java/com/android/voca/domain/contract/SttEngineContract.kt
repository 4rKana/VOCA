package com.android.voca.domain.contract

import java.io.File

data class SttSegment(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

data class SttResult(
    val fullTranscript: String,
    val segments: List<SttSegment>,
    val processingTimeMs: Long
)

/**
 * Kontrak paralel anti-bottleneck untuk On-Device STT (Jalur B).
 * Implementasi aktual (sherpa-onnx + Whisper INT8) bersifat bersyarat PoC (VOCA-07).
 */
interface SttEngineContract {
    fun isModelReady(): Boolean
    suspend fun transcribe(wavFile: File, onProgress: (Float) -> Unit): Result<SttResult>
}
