package com.android.voca.ui.state

import com.android.voca.domain.model.AnalysisStatus
import com.android.voca.domain.model.DspMarker

data class CueCardUi(
    val id: Long,
    val orderIndex: Int,
    val heading: String,
    val bodyText: String
)

data class PresentationUi(
    val id: Long,
    val title: String,
    val description: String,
    val targetDurationSec: Int,
    val cueCards: List<CueCardUi>,
    val updatedAtMs: Long
)

data class PracticeSessionUi(
    val id: Long,
    val presentationId: Long,
    val presentationTitle: String,
    val targetDurationSec: Int,
    val recordedAudioDurationMs: Long,
    val activeSessionDurationMs: Long,
    val wallClockDurationMs: Long,
    val activeSpeakingDurationMs: Long,
    val waveformPeaks: List<Float>,
    val markers: List<DspMarker>,
    val longPauseCount: Int,
    val pauseRatio: Float,
    val wpm: Int?,
    val transcriptText: String?,
    val analysisStatus: AnalysisStatus,
    val selfRating: Int?,
    val generalNotes: String,
    val createdAtMs: Long
) {
    val targetDurationMs: Long
        get() = targetDurationSec * 1000L

    val isOnTime: Boolean
        get() = kotlin.math.abs(activeSessionDurationMs - targetDurationMs) <= 10_000L

    val isOvertime: Boolean
        get() = activeSessionDurationMs > targetDurationMs + 10_000L
}

enum class HistoryStatusFilter {
    ALL,
    ON_TIME,
    OVERTIME
}

data class ProgressSummaryUi(
    val totalSessions: Int,
    val totalDurationMs: Long,
    val onTimeRatePercent: Int
)
