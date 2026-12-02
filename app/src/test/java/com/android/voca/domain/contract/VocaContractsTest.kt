package com.android.voca.domain.contract

import com.android.voca.domain.model.TimelineMarkerType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class VocaContractsTest {

    @Test
    fun fakeAudioRecorder_transitionsThroughLifecycleAndFinalizesArtifact() = runTest {
        val recorder = FakeAudioRecorder()
        val outputFile = File("test_session.wav")

        assertEquals(RecordingState.IDLE, recorder.state.value)

        recorder.startCalibrationAndRecord(outputFile)
        assertEquals(RecordingState.RECORDING, recorder.state.value)

        recorder.pause()
        assertEquals(RecordingState.PAUSED, recorder.state.value)

        recorder.resume()
        assertEquals(RecordingState.RECORDING, recorder.state.value)

        val artifact = recorder.stopAndFinalize()
        assertEquals(RecordingState.STOPPED, recorder.state.value)
        assertEquals(outputFile, artifact.wavFile)
        assertEquals(16_000, artifact.sampleRateHz)
        assertEquals(1, artifact.channelCount)
        assertTrue(artifact.dspMarkers.any { it.type == TimelineMarkerType.LONG_PAUSE })
    }

    @Test
    fun fakeSttEngine_returnsSuccessWhenModelReady() = runTest {
        val engine = FakeSttEngine(modelReady = true)
        val progressValues = mutableListOf<Float>()

        assertTrue(engine.isModelReady())
        val result = engine.transcribe(File("sample.wav")) { progressValues.add(it) }

        assertTrue(result.isSuccess)
        assertTrue(result.getOrThrow().fullTranscript.isNotBlank())
        assertEquals(listOf(0.25f, 1.0f), progressValues)
    }

    @Test
    fun fakeSttEngine_returnsFailureWhenModelNotReady() = runTest {
        val engine = FakeSttEngine(modelReady = false)

        assertFalse(engine.isModelReady())
        val result = engine.transcribe(File("sample.wav")) {}

        assertTrue(result.isFailure)
    }
}
