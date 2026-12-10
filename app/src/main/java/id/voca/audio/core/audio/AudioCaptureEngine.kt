package id.voca.audio.core.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import id.voca.dsp.WavHeader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.sqrt

data class CaptureState(
    val isRecording: Boolean = false,
    val elapsedMs: Long = 0L,
    val levelNormalized: Float = 0f,
    val audioSourceLabel: String = "",
    val lastRecordedFile: File? = null,
    val lastRecordedBytes: Long = 0L,
    val errorMessage: String? = null,
)

/**
 * Captures 48 kHz mono PCM 16-bit audio via AudioRecord and streams directly to a private WAV file.
 */
class AudioCaptureEngine(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(CaptureState())
    val state: StateFlow<CaptureState> = _state.asStateFlow()

    private var recordJob: Job? = null

    @SuppressLint("MissingPermission")
    fun startRecording() {
        if (_state.value.isRecording) return

        val (audioRecord, sourceLabel) = createAudioRecord() ?: run {
            _state.update { it.copy(errorMessage = "Gagal inisialisasi AudioRecord 48 kHz mono.") }
            return
        }

        val recordingsDir = File(context.filesDir, "recordings").apply { mkdirs() }
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val targetFile = File(recordingsDir, "rec_${timestamp}_raw.wav")

        _state.update {
            it.copy(
                isRecording = true,
                elapsedMs = 0L,
                levelNormalized = 0f,
                audioSourceLabel = sourceLabel,
                errorMessage = null,
            )
        }

        recordJob = scope.launch(Dispatchers.IO) {
            var dataBytesWritten = 0L
            val minBufBytes = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)
            val buffer = ShortArray(minBufBytes / 2)
            val byteBuffer = ByteArray(buffer.size * 2)
            val startTimeMs = System.currentTimeMillis()

            try {
                BufferedOutputStream(FileOutputStream(targetFile)).use { out ->
                    WavHeader.writePlaceholder(out, sampleRate = SAMPLE_RATE, channels = 1)
                    audioRecord.startRecording()

                    while (isActive && _state.value.isRecording) {
                        val readSamples = audioRecord.read(buffer, 0, buffer.size)
                        if (readSamples > 0) {
                            var sumSq = 0.0
                            var byteIdx = 0
                            for (i in 0 until readSamples) {
                                val s = buffer[i].toInt()
                                byteBuffer[byteIdx++] = (s and 0xFF).toByte()
                                byteBuffer[byteIdx++] = ((s ushr 8) and 0xFF).toByte()
                                val norm = s / 32768.0
                                sumSq += norm * norm
                            }
                            out.write(byteBuffer, 0, readSamples * 2)
                            dataBytesWritten += readSamples * 2L

                            val rms = sqrt(sumSq / readSamples).coerceAtLeast(1e-6)
                            val db = 20.0 * log10(rms)
                            val meter = ((db + 60.0) / 60.0).toFloat().coerceIn(0f, 1f)
                            val elapsed = System.currentTimeMillis() - startTimeMs

                            _state.update {
                                it.copy(
                                    elapsedMs = elapsed,
                                    levelNormalized = meter,
                                )
                            }
                        } else if (readSamples < 0) {
                            throw IllegalStateException("AudioRecord.read error code: $readSamples")
                        }
                    }
                    out.flush()
                }
            } catch (t: Throwable) {
                _state.update { it.copy(errorMessage = "Rekam gagal: ${t.message}") }
            } finally {
                runCatching {
                    if (audioRecord.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        audioRecord.stop()
                    }
                }
                audioRecord.release()

                if (dataBytesWritten > 0L) {
                    WavHeader.patchSizes(targetFile, dataBytesWritten)
                    _state.update {
                        it.copy(
                            isRecording = false,
                            levelNormalized = 0f,
                            lastRecordedFile = targetFile,
                            lastRecordedBytes = targetFile.length(),
                        )
                    }
                } else {
                    targetFile.delete()
                    _state.update { it.copy(isRecording = false, levelNormalized = 0f) }
                }
            }
        }
    }

    suspend fun stopRecording(): File? {
        if (!_state.value.isRecording) return _state.value.lastRecordedFile
        _state.update { it.copy(isRecording = false) }
        withContext(Dispatchers.IO) {
            recordJob?.join()
        }
        recordJob = null
        return _state.value.lastRecordedFile
    }

    /**
     * Captures a short 48 kHz mono buffer in memory (without creating a WAV file)
     * for optional 1-2 second room noise floor calibration.
     */
    @SuppressLint("MissingPermission")
    suspend fun captureRoomSample(durationMs: Long = 2000L): FloatArray = withContext(Dispatchers.IO) {
        require(!_state.value.isRecording) { "Hentikan rekaman sebelum mengukur noise ruangan." }
        val (audioRecord, _) = createAudioRecord()
            ?: error("Gagal inisialisasi AudioRecord untuk kalibrasi ruangan.")

        val warmupSamples = (SAMPLE_RATE * 300) / 1000
        val targetSamples = ((SAMPLE_RATE * durationMs) / 1000L).toInt().coerceAtLeast(SAMPLE_RATE / 2)
        val out = FloatArray(targetSamples)
        val chunk = ShortArray(2048)
        var discarded = 0
        var filled = 0

        try {
            audioRecord.startRecording()
            while (isActive && discarded < warmupSamples) {
                val toDiscard = minOf(chunk.size, warmupSamples - discarded)
                val read = audioRecord.read(chunk, 0, toDiscard)
                if (read > 0) {
                    discarded += read
                } else if (read < 0) {
                    throw IllegalStateException("AudioRecord.read error code: $read")
                }
            }
            while (isActive && filled < targetSamples) {
                val toRead = minOf(chunk.size, targetSamples - filled)
                val read = audioRecord.read(chunk, 0, toRead)
                if (read > 0) {
                    for (i in 0 until read) {
                        out[filled++] = chunk[i] / 32768.0f
                    }
                } else if (read < 0) {
                    throw IllegalStateException("AudioRecord.read error code: $read")
                }
            }
        } finally {
            runCatching {
                if (audioRecord.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    audioRecord.stop()
                }
            }
            audioRecord.release()
        }

        if (filled == targetSamples) out else out.copyOf(filled)
    }

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(): Pair<AudioRecord, String>? {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val supportsUnprocessed =
            audioManager.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"

        val candidates = buildList {
            if (supportsUnprocessed) {
                add(MediaRecorder.AudioSource.UNPROCESSED to "UNPROCESSED (48 kHz)")
            }
            add(MediaRecorder.AudioSource.VOICE_RECOGNITION to "VOICE_RECOGNITION (48 kHz)")
            add(MediaRecorder.AudioSource.MIC to "MIC (48 kHz)")
        }

        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuffer <= 0) return null
        val bufferSize = (minBuffer * 4).coerceAtLeast(SAMPLE_RATE / 5 * 2)

        for ((source, label) in candidates) {
            val recorder = runCatching {
                AudioRecord(
                    source,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize,
                )
            }.getOrNull()

            if (recorder != null && recorder.state == AudioRecord.STATE_INITIALIZED) {
                return recorder to label
            }
            recorder?.release()
        }
        return null
    }

    companion object {
        const val SAMPLE_RATE = 48_000
    }
}
