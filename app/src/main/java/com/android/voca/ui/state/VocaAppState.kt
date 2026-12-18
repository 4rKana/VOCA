package com.android.voca.ui.state

import com.android.voca.domain.contract.AudioRecorderContract
import com.android.voca.domain.contract.FakeAudioRecorder
import com.android.voca.domain.contract.FakeSttEngine
import com.android.voca.domain.contract.LiveDspMetrics
import com.android.voca.domain.contract.RecordingState
import com.android.voca.domain.contract.SttEngineContract
import com.android.voca.domain.model.AnalysisStatus
import com.android.voca.domain.model.DspMarker
import com.android.voca.domain.model.RecordingArtifact
import com.android.voca.domain.model.TimelineMarkerType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.sin

class VocaAppState(
    private val audioRecorder: AudioRecorderContract = FakeAudioRecorder(),
    private val sttEngine: SttEngineContract = FakeSttEngine(modelReady = true),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
) {
    private val _presentations = MutableStateFlow(createInitialPresentations())
    val presentations: StateFlow<List<PresentationUi>> = _presentations.asStateFlow()

    private val _sessions = MutableStateFlow(createInitialSessions())
    val sessions: StateFlow<List<PracticeSessionUi>> = _sessions.asStateFlow()

    private val _practiceRecordingState = MutableStateFlow(RecordingState.IDLE)
    val practiceRecordingState: StateFlow<RecordingState> = _practiceRecordingState.asStateFlow()

    private val _practiceLiveMetrics = MutableStateFlow(LiveDspMetrics())
    val practiceLiveMetrics: StateFlow<LiveDspMetrics> = _practiceLiveMetrics.asStateFlow()

    private val _analysisProgress = MutableStateFlow(0f)
    val analysisProgress: StateFlow<Float> = _analysisProgress.asStateFlow()

    private var nextProjectId = 4L
    private var nextCueCardId = 10L
    private var nextSessionId = 4L

    private var practiceTimerJob: Job? = null
    private var activePracticePresentationId: Long? = null
    private var elapsedActiveMs: Long = 0L

    fun getPresentation(id: Long): PresentationUi? =
        _presentations.value.firstOrNull { it.id == id }

    fun getSession(id: Long): PracticeSessionUi? =
        _sessions.value.firstOrNull { it.id == id }

    fun getSessionCountForPresentation(presentationId: Long): Int =
        _sessions.value.count { it.presentationId == presentationId }

    fun savePresentation(
        existingId: Long?,
        title: String,
        description: String,
        targetDurationSec: Int,
        cueCards: List<CueCardUi>
    ): Long {
        val now = System.currentTimeMillis()
        val normalizedCards = cueCards.mapIndexed { index, card ->
            val cardId = if (card.id > 0L) card.id else nextCueCardId++
            card.copy(id = cardId, orderIndex = index)
        }
        return if (existingId == null || existingId <= 0L) {
            val createdId = nextProjectId++
            val newPresentation = PresentationUi(
                id = createdId,
                title = title.trim(),
                description = description.trim(),
                targetDurationSec = targetDurationSec,
                cueCards = normalizedCards,
                updatedAtMs = now
            )
            _presentations.update { listOf(newPresentation) + it }
            createdId
        } else {
            _presentations.update { list ->
                list.map { item ->
                    if (item.id == existingId) {
                        item.copy(
                            title = title.trim(),
                            description = description.trim(),
                            targetDurationSec = targetDurationSec,
                            cueCards = normalizedCards,
                            updatedAtMs = now
                        )
                    } else {
                        item
                    }
                }
            }
            _sessions.update { list ->
                list.map { session ->
                    if (session.presentationId == existingId) {
                        session.copy(
                            presentationTitle = title.trim(),
                            targetDurationSec = targetDurationSec
                        )
                    } else {
                        session
                    }
                }
            }
            existingId
        }
    }

    fun deletePresentation(presentationId: Long) {
        _presentations.update { list -> list.filterNot { it.id == presentationId } }
        _sessions.update { list -> list.filterNot { it.presentationId == presentationId } }
    }

    fun deleteSession(sessionId: Long) {
        _sessions.update { list -> list.filterNot { it.id == sessionId } }
    }

    fun startPractice(presentationId: Long) {
        practiceTimerJob?.cancel()
        activePracticePresentationId = presentationId
        elapsedActiveMs = 0L
        _practiceRecordingState.value = RecordingState.CALIBRATING
        _practiceLiveMetrics.value = LiveDspMetrics()

        practiceTimerJob = scope.launch {
            audioRecorder.startCalibrationAndRecord(File("voca_practice_$presentationId.wav"))
            delay(2_000L)
            _practiceRecordingState.value = RecordingState.RECORDING
            var tick = 0
            while (true) {
                delay(100L)
                if (_practiceRecordingState.value == RecordingState.RECORDING) {
                    elapsedActiveMs += 100L
                    tick++
                    val wave = kotlin.math.abs(sin(tick * 0.35f)).toFloat()
                    val amplitude = (0.18f + wave * 0.65f).coerceIn(0.05f, 0.95f)
                    val isQuietPhase = (tick in 70..95)
                    val isSilencePhase = (tick in 120..145)
                    _practiceLiveMetrics.value = LiveDspMetrics(
                        normalizedAmplitude = if (isSilencePhase) 0.04f else if (isQuietPhase) 0.12f else amplitude,
                        isSilentTooLong = isSilencePhase,
                        isVolumeTooLow = isQuietPhase,
                        recordedAudioDurationMs = elapsedActiveMs,
                        activeSessionDurationMs = elapsedActiveMs
                    )
                }
            }
        }
    }

    fun pausePractice() {
        if (_practiceRecordingState.value == RecordingState.RECORDING) {
            audioRecorder.pause()
            _practiceRecordingState.value = RecordingState.PAUSED
        }
    }

    fun resumePractice() {
        if (_practiceRecordingState.value == RecordingState.PAUSED) {
            audioRecorder.resume()
            _practiceRecordingState.value = RecordingState.RECORDING
        }
    }

    fun cancelPractice() {
        practiceTimerJob?.cancel()
        practiceTimerJob = null
        activePracticePresentationId = null
        elapsedActiveMs = 0L
        _practiceRecordingState.value = RecordingState.IDLE
        _practiceLiveMetrics.value = LiveDspMetrics()
    }

    fun finishPracticeAndAnalyze(onSessionReady: (Long) -> Unit) {
        val presentationId = activePracticePresentationId ?: return
        val presentation = getPresentation(presentationId) ?: return
        val finalDurationMs = elapsedActiveMs.coerceAtLeast(1_000L)
        practiceTimerJob?.cancel()
        practiceTimerJob = null
        _practiceRecordingState.value = RecordingState.STOPPED
        _analysisProgress.value = 0.1f

        scope.launch {
            val baseArtifact = audioRecorder.stopAndFinalize()
            val peaks = buildSamplePeaks(count = 64, seed = finalDurationMs)
            val generatedMarkers = buildList {
                addAll(
                    baseArtifact.dspMarkers.filter {
                        it.timestampMs < finalDurationMs
                    }
                )
                if (finalDurationMs >= 8_000L) {
                    add(
                        DspMarker(
                            timestampMs = (finalDurationMs * 0.35f).toLong(),
                            durationMs = 1_800L,
                            type = TimelineMarkerType.LONG_PAUSE,
                            label = "Jeda hening 1,8 detik"
                        )
                    )
                }
                if (finalDurationMs >= 15_000L) {
                    add(
                        DspMarker(
                            timestampMs = (finalDurationMs * 0.65f).toLong(),
                            durationMs = 600L,
                            type = TimelineMarkerType.FILLER_ACOUSTIC_CANDIDATE,
                            label = "Kandidat segmen vokal panjang"
                        )
                    )
                }
            }

            val artifact = RecordingArtifact(
                wavFile = baseArtifact.wavFile,
                recordedAudioDurationMs = finalDurationMs,
                activeSessionDurationMs = finalDurationMs,
                wallClockDurationMs = finalDurationMs,
                activeSpeakingDurationMs = (finalDurationMs * 0.82f).toLong(),
                waveformPeaks = peaks,
                dspMarkers = generatedMarkers
            )

            var transcript: String? = null
            var wpm: Int? = null
            var status = AnalysisStatus.COMPLETED

            val sttResult = sttEngine.transcribe(artifact.wavFile) { progress ->
                _analysisProgress.value = 0.25f + (progress * 0.7f)
            }
            if (sttResult.isSuccess) {
                val result = sttResult.getOrThrow()
                transcript = result.fullTranscript
                val wordCount = result.fullTranscript
                    .trim()
                    .split(Regex("\\s+"))
                    .count { it.isNotBlank() }
                val durationMinutes = (finalDurationMs / 60_000f).coerceAtLeast(0.1f)
                wpm = (wordCount / durationMinutes).toInt().coerceIn(85, 190)
            } else {
                status = AnalysisStatus.FAILED
            }

            _analysisProgress.value = 1f
            delay(350L)

            val newSessionId = nextSessionId++
            val longPauseCount = artifact.dspMarkers.count { it.type == TimelineMarkerType.LONG_PAUSE }
            val session = PracticeSessionUi(
                id = newSessionId,
                presentationId = presentation.id,
                presentationTitle = presentation.title,
                targetDurationSec = presentation.targetDurationSec,
                recordedAudioDurationMs = artifact.recordedAudioDurationMs,
                activeSessionDurationMs = artifact.activeSessionDurationMs,
                wallClockDurationMs = artifact.wallClockDurationMs,
                activeSpeakingDurationMs = artifact.activeSpeakingDurationMs,
                waveformPeaks = artifact.waveformPeaks,
                markers = artifact.dspMarkers.sortedBy { it.timestampMs },
                longPauseCount = longPauseCount,
                pauseRatio = ((artifact.activeSessionDurationMs - artifact.activeSpeakingDurationMs)
                    .coerceAtLeast(0L).toFloat() / artifact.activeSessionDurationMs.coerceAtLeast(1L)),
                wpm = wpm,
                transcriptText = transcript,
                analysisStatus = status,
                selfRating = null,
                generalNotes = "",
                createdAtMs = System.currentTimeMillis()
            )

            _sessions.update { listOf(session) + it }
            _practiceRecordingState.value = RecordingState.IDLE
            _practiceLiveMetrics.value = LiveDspMetrics()
            activePracticePresentationId = null
            elapsedActiveMs = 0L
            onSessionReady(newSessionId)
        }
    }

    fun addTimestampNote(sessionId: Long, timestampMs: Long, noteText: String) {
        val clean = noteText.trim()
        if (clean.isEmpty()) return
        val newMarker = DspMarker(
            timestampMs = timestampMs,
            durationMs = 0L,
            type = TimelineMarkerType.USER_NOTE,
            label = clean
        )
        _sessions.update { list ->
            list.map { session ->
                if (session.id == sessionId) {
                    session.copy(
                        markers = (session.markers + newMarker).sortedBy { it.timestampMs }
                    )
                } else {
                    session
                }
            }
        }
    }

    fun removeMarker(sessionId: Long, marker: DspMarker) {
        if (marker.type != TimelineMarkerType.USER_NOTE) return
        _sessions.update { list ->
            list.map { session ->
                if (session.id == sessionId) {
                    session.copy(markers = session.markers.filterNot { it == marker })
                } else {
                    session
                }
            }
        }
    }

    fun updateEvaluation(sessionId: Long, rating: Int, generalNotes: String) {
        _sessions.update { list ->
            list.map { session ->
                if (session.id == sessionId) {
                    session.copy(
                        selfRating = rating.coerceIn(1, 5),
                        generalNotes = generalNotes.trim()
                    )
                } else {
                    session
                }
            }
        }
    }

    fun computeProgressSummary(sessionList: List<PracticeSessionUi>): ProgressSummaryUi {
        if (sessionList.isEmpty()) {
            return ProgressSummaryUi(0, 0L, 0)
        }
        val totalDuration = sessionList.sumOf { it.activeSessionDurationMs }
        val onTimeCount = sessionList.count { it.isOnTime }
        val rate = ((onTimeCount.toFloat() / sessionList.size) * 100f).toInt()
        return ProgressSummaryUi(
            totalSessions = sessionList.size,
            totalDurationMs = totalDuration,
            onTimeRatePercent = rate
        )
    }

    private fun buildSamplePeaks(count: Int, seed: Long): List<Float> {
        return List(count) { index ->
            val phase = (index + (seed % 11)).toFloat() * 0.42f
            val raw = kotlin.math.abs(sin(phase)) * 0.72f + 0.16f
            raw.coerceIn(0.1f, 0.95f)
        }
    }

    private fun createInitialPresentations(): List<PresentationUi> {
        val now = System.currentTimeMillis()
        return listOf(
            PresentationUi(
                id = 1L,
                title = "Sidang Proposal Skripsi",
                description = "Presentasi latar belakang, rumusan masalah, dan metode penelitian.",
                targetDurationSec = 300,
                cueCards = listOf(
                    CueCardUi(
                        id = 1L,
                        orderIndex = 0,
                        heading = "Pembukaan & Latar Belakang",
                        bodyText = "Sampaikan konteks permasalahan latihan presentasi mandiri dan batasan alat perekam biasa."
                    ),
                    CueCardUi(
                        id = 2L,
                        orderIndex = 1,
                        heading = "Rumusan Masalah & Tujuan",
                        bodyText = "Jelaskan tiga metrik utama yang dibutuhkan pembicara: tempo, jeda hening, dan kejelasan suara."
                    ),
                    CueCardUi(
                        id = 3L,
                        orderIndex = 2,
                        heading = "Arsitektur Lokal",
                        bodyText = "Tekankan pemrosesan sinyal audio langsung di perangkat tanpa mengunggah rekaman ke server."
                    ),
                    CueCardUi(
                        id = 4L,
                        orderIndex = 3,
                        heading = "Penutup & Rencana Uji",
                        bodyText = "Ringkas target pengujian perangkat fisik serta metrik keberhasilan evaluasi."
                    )
                ),
                updatedAtMs = now - 3_600_000L
            ),
            PresentationUi(
                id = 2L,
                title = "Demo Proyek Aplikasi Mobile",
                description = "Paparan alur fitur utama aplikasi dan standar rilis Play Store.",
                targetDurationSec = 180,
                cueCards = listOf(
                    CueCardUi(
                        id = 5L,
                        orderIndex = 0,
                        heading = "Masalah Pengguna",
                        bodyText = "Kesulitan mengevaluasi kecepatan bicara dan jeda canggung sebelum presentasi nyata."
                    ),
                    CueCardUi(
                        id = 6L,
                        orderIndex = 1,
                        heading = "Alur Fitur Inti",
                        bodyText = "Buat materi, jalankan mode latihan dengan timer, lalu tinjau waveform di layar review."
                    ),
                    CueCardUi(
                        id = 7L,
                        orderIndex = 2,
                        heading = "Kepatuhan Platform",
                        bodyText = "Target SDK 36, Edge-to-Edge, Foreground Service mikrofon, dan penyimpanan privat."
                    )
                ),
                updatedAtMs = now - 86_400_000L
            ),
            PresentationUi(
                id = 3L,
                title = "Perkenalan Diri Wawancara",
                description = "Ringkasan pengalaman proyek, keahlian teknis, dan kontribusi tim.",
                targetDurationSec = 90,
                cueCards = listOf(
                    CueCardUi(
                        id = 8L,
                        orderIndex = 0,
                        heading = "Profil Singkat",
                        bodyText = "Perkenalkan latar belakang studi dan fokus pengembangan aplikasi Android."
                    ),
                    CueCardUi(
                        id = 9L,
                        orderIndex = 1,
                        heading = "Studi Kasus Proyek",
                        bodyText = "Ceritakan tantangan antarmuka real-time dan cara mengatasinya dengan state flow."
                    )
                ),
                updatedAtMs = now - 172_800_000L
            )
        )
    }

    private fun createInitialSessions(): List<PracticeSessionUi> {
        val now = System.currentTimeMillis()
        return listOf(
            PracticeSessionUi(
                id = 1L,
                presentationId = 1L,
                presentationTitle = "Sidang Proposal Skripsi",
                targetDurationSec = 300,
                recordedAudioDurationMs = 294_000L,
                activeSessionDurationMs = 294_000L,
                wallClockDurationMs = 305_000L,
                activeSpeakingDurationMs = 252_000L,
                waveformPeaks = buildSamplePeaks(64, 1L),
                markers = listOf(
                    DspMarker(
                        timestampMs = 42_000L,
                        durationMs = 1_900L,
                        type = TimelineMarkerType.LONG_PAUSE,
                        label = "Jeda hening 1,9 detik"
                    ),
                    DspMarker(
                        timestampMs = 84_000L,
                        durationMs = 0L,
                        type = TimelineMarkerType.USER_NOTE,
                        label = "Perjelas transisi menuju bagian metode penelitian"
                    ),
                    DspMarker(
                        timestampMs = 165_000L,
                        durationMs = 700L,
                        type = TimelineMarkerType.FILLER_ACOUSTIC_CANDIDATE,
                        label = "Kandidat segmen vokal panjang"
                    )
                ),
                longPauseCount = 1,
                pauseRatio = 0.14f,
                wpm = 124,
                transcriptText = "Selamat pagi Bapak dan Ibu dosen penguji. Hari ini saya memaparkan rancangan sistem latihan presentasi lokal berbasis pemrosesan audio di perangkat.",
                analysisStatus = AnalysisStatus.COMPLETED,
                selfRating = 4,
                generalNotes = "Intonasi pembukaan cukup stabil, bagian arsitektur perlu diperlambat sedikit.",
                createdAtMs = now - 7_200_000L
            ),
            PracticeSessionUi(
                id = 2L,
                presentationId = 2L,
                presentationTitle = "Demo Proyek Aplikasi Mobile",
                targetDurationSec = 180,
                recordedAudioDurationMs = 201_000L,
                activeSessionDurationMs = 201_000L,
                wallClockDurationMs = 201_000L,
                activeSpeakingDurationMs = 171_000L,
                waveformPeaks = buildSamplePeaks(64, 2L),
                markers = listOf(
                    DspMarker(
                        timestampMs = 58_000L,
                        durationMs = 2_200L,
                        type = TimelineMarkerType.LONG_PAUSE,
                        label = "Jeda hening 2,2 detik"
                    ),
                    DspMarker(
                        timestampMs = 132_000L,
                        durationMs = 0L,
                        type = TimelineMarkerType.USER_NOTE,
                        label = "Bagian demo terlalu panjang, ringkas penjelasan izin mikrofon"
                    )
                ),
                longPauseCount = 1,
                pauseRatio = 0.15f,
                wpm = 138,
                transcriptText = null,
                analysisStatus = AnalysisStatus.COMPLETED,
                selfRating = 3,
                generalNotes = "Melewati target 21 detik saat menjelaskan alur review.",
                createdAtMs = now - 90_000_000L
            ),
            PracticeSessionUi(
                id = 3L,
                presentationId = 3L,
                presentationTitle = "Perkenalan Diri Wawancara",
                targetDurationSec = 90,
                recordedAudioDurationMs = 88_000L,
                activeSessionDurationMs = 88_000L,
                wallClockDurationMs = 88_000L,
                activeSpeakingDurationMs = 77_000L,
                waveformPeaks = buildSamplePeaks(64, 3L),
                markers = listOf(
                    DspMarker(
                        timestampMs = 45_000L,
                        durationMs = 0L,
                        type = TimelineMarkerType.USER_NOTE,
                        label = "Tempo sudah pas, pertahankan artikulasi di penutup"
                    )
                ),
                longPauseCount = 0,
                pauseRatio = 0.12f,
                wpm = 118,
                transcriptText = "Perkenalkan nama saya Damar. Pada proyek terakhir saya berfokus pada perancangan antarmuka Compose dan pengalaman pengguna.",
                analysisStatus = AnalysisStatus.COMPLETED,
                selfRating = 5,
                generalNotes = "Durasi pas di bawah 90 detik dengan jeda teratur.",
                createdAtMs = now - 180_000_000L
            )
        )
    }
}
