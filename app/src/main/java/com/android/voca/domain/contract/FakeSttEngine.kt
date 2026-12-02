package com.android.voca.domain.contract

import java.io.File

/**
 * Implementasi fake untuk pengembangan paralel UI/Evaluator sebelum PoC STT (VOCA-07) selesai.
 */
class FakeSttEngine(
    private val modelReady: Boolean = true,
    private val shouldFail: Boolean = false
) : SttEngineContract {

    override fun isModelReady(): Boolean = modelReady

    override suspend fun transcribe(wavFile: File, onProgress: (Float) -> Unit): Result<SttResult> {
        onProgress(0.25f)
        if (!modelReady || shouldFail) {
            return Result.failure(IllegalStateException("STT model belum siap atau gagal diproses."))
        }
        onProgress(1.0f)
        val segments = listOf(
            SttSegment(
                startMs = 0L,
                endMs = 3_000L,
                text = "Selamat pagi semuanya, hari ini saya akan mempresentasikan VOCA."
            )
        )
        return Result.success(
            SttResult(
                fullTranscript = segments.joinToString(separator = " ") { it.text },
                segments = segments,
                processingTimeMs = 120L
            )
        )
    }
}
