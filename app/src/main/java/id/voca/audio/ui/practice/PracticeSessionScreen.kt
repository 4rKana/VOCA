package id.voca.audio.ui.practice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.voca.audio.R
import id.voca.audio.core.data.local.BuiltInPresets
import id.voca.audio.core.data.local.MarkerSource
import id.voca.audio.core.data.local.PracticePresetEntity
import id.voca.audio.core.data.local.ProjectEntity
import id.voca.audio.core.data.local.RecordingSessionEntity
import id.voca.audio.core.data.local.ReferenceType
import id.voca.audio.core.data.local.SessionMode
import id.voca.audio.core.data.local.TimelineMarkerEntity
import id.voca.audio.core.data.local.ValidatedMarkerType
import id.voca.audio.di.AppContainer
import id.voca.audio.domain.model.AnalysisStatus
import id.voca.dsp.PracticeAudioAnalyzer
import id.voca.dsp.WavCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PracticeSessionScreen(
    projectId: Long,
    container: AppContainer,
    onNavigateBack: () -> Unit,
    onSessionCompleted: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val captureState by container.recordingController.state.collectAsStateWithLifecycle()

    var project by remember { mutableStateOf<ProjectEntity?>(null) }
    var preset by remember { mutableStateOf<PracticePresetEntity?>(null) }
    var scriptFontSizeSp by remember { mutableIntStateOf(16) }
    var isTimerOnlyRunning by remember { mutableStateOf(false) }
    var timerOnlyElapsedMs by remember { mutableLongStateOf(0L) }
    var sessionStartMs by remember { mutableLongStateOf(0L) }
    var isSavingAnalysis by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var showBackConfirm by remember { mutableStateOf(false) }
    val pendingSectionMarkers = remember { mutableStateListOf<Long>() }

    val shortRecordingNotice = stringResource(R.string.studio_short_recording_discarded)

    var hasRecordPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED,
        )
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    val recordPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasRecordPermission = granted
        if (granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val notifGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!notifGranted) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(projectId) {
        withContext(Dispatchers.IO) {
            val loadedProject = container.projectRepository.getById(projectId)
            project = loadedProject
            preset = loadedProject?.presetId?.let { container.presetRepository.getById(it) }
                ?: BuiltInPresets.createDefaults(System.currentTimeMillis()).first()
        }
    }

    LaunchedEffect(isTimerOnlyRunning) {
        if (isTimerOnlyRunning) {
            while (isTimerOnlyRunning) {
                delay(500L)
                timerOnlyElapsedMs += 500L
            }
        }
    }

    val activeProject = project
    val activePreset = preset
    val recordEnabled = activePreset?.enableRecordWhilePractice ?: true

    BackHandler(enabled = captureState.isRecording) {
        showBackConfirm = true
    }

    if (showBackConfirm) {
        AlertDialog(
            onDismissRequest = { showBackConfirm = false },
            title = { Text(text = stringResource(R.string.session_back_confirm_title)) },
            text = { Text(text = stringResource(R.string.session_back_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showBackConfirm = false
                        scope.launch {
                            container.recordingController.cancelAndDelete()
                            onNavigateBack()
                        }
                    },
                ) {
                    Text(text = stringResource(R.string.studio_back_confirm_discard))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackConfirm = false }) {
                    Text(text = stringResource(R.string.studio_back_confirm_keep))
                }
            },
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            windowInsets = WindowInsets(0),
            title = { Text(text = activeProject?.title ?: stringResource(R.string.practice_title)) },
            navigationIcon = {
                IconButton(
                    onClick = {
                        if (captureState.isRecording) {
                            showBackConfirm = true
                        } else {
                            onNavigateBack()
                        }
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = stringResource(R.string.studio_back_desc),
                    )
                }
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            statusNotice?.let { notice ->
                item {
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            // Timer Card (colored by progress vs target)
            if (activePreset?.enableTimer == true && activeProject != null) {
                item {
                    val elapsedMs = if (recordEnabled) captureState.elapsedMs else timerOnlyElapsedMs
                    val targetMs = activeProject.targetDurationSec.toLong() * 1_000L
                    val ratio = if (targetMs > 0L) elapsedMs.toFloat() / targetMs.toFloat() else 0f

                    val (containerColor, contentColor) = when {
                        ratio > 1.0f -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                        ratio >= 0.85f -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                        else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                    }

                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = containerColor,
                            contentColor = contentColor,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.session_timer_label),
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Text(
                                text = "${formatDurationMs(elapsedMs)} / ${formatDurationMs(targetMs)}",
                                style = MaterialTheme.typography.headlineMedium,
                            )
                        }
                    }
                }
            }

            // Recording or Timer-only Controls
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (recordEnabled) {
                            if (!hasRecordPermission) {
                                Text(
                                    text = stringResource(R.string.studio_permission_rationale),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        },
                                    ) {
                                        Text(text = stringResource(R.string.studio_permission_grant))
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val intent = Intent(
                                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.fromParts("package", context.packageName, null),
                                            )
                                            context.startActivity(intent)
                                        },
                                    ) {
                                        Text(text = stringResource(R.string.studio_permission_settings))
                                    }
                                }
                            } else {
                                LinearProgressIndicator(
                                    progress = { if (captureState.isRecording) captureState.levelNormalized else 0f },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (!captureState.isRecording) {
                                        Button(
                                            enabled = !isSavingAnalysis && activeProject != null,
                                            onClick = {
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                    val notifGranted = ContextCompat.checkSelfPermission(
                                                        context,
                                                        Manifest.permission.POST_NOTIFICATIONS,
                                                    ) == PackageManager.PERMISSION_GRANTED
                                                    if (!notifGranted) {
                                                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                    }
                                                }
                                                pendingSectionMarkers.clear()
                                                statusNotice = null
                                                sessionStartMs = System.currentTimeMillis()
                                                val rawName = container.audioFileManager.createNewRawRecordingFileName()
                                                val targetFile = container.audioFileManager.resolveRecordingFile(rawName)
                                                container.recordingController.start(targetFile)
                                            },
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_mic),
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = stringResource(R.string.studio_action_record),
                                                modifier = Modifier.padding(start = 6.dp),
                                            )
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = {
                                                if (captureState.isPaused) {
                                                    container.recordingController.resume()
                                                } else {
                                                    container.recordingController.pause()
                                                }
                                            },
                                        ) {
                                            Text(
                                                text = stringResource(
                                                    if (captureState.isPaused) {
                                                        R.string.studio_action_resume
                                                    } else {
                                                        R.string.studio_action_pause
                                                    },
                                                ),
                                            )
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                pendingSectionMarkers.add(captureState.elapsedMs)
                                            },
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_bookmark),
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = stringResource(R.string.session_mark_section),
                                                modifier = Modifier.padding(start = 6.dp),
                                            )
                                        }

                                        Button(
                                            enabled = !isSavingAnalysis,
                                            onClick = {
                                                val proj = activeProject ?: return@Button
                                                scope.launch {
                                                    isSavingAnalysis = true
                                                    val result = container.recordingController.stop()
                                                    if (result == null || result.durationMs < 1_000L) {
                                                        result?.file?.delete()
                                                        statusNotice = shortRecordingNotice
                                                        isSavingAnalysis = false
                                                        return@launch
                                                    }

                                                    val analysis = withContext(Dispatchers.Default) {
                                                        runCatching {
                                                            val wav = WavCodec.readMono16Bit(result.file)
                                                            PracticeAudioAnalyzer.analyze(wav.samples, wav.sampleRate)
                                                        }.getOrNull()
                                                    }

                                                    val endedAt = System.currentTimeMillis()
                                                    val stamp = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
                                                        .format(Date(endedAt))

                                                    val sessionEntity = RecordingSessionEntity(
                                                        projectId = proj.id,
                                                        mode = SessionMode.PRACTICE.name,
                                                        title = "${proj.title} ($stamp)",
                                                        rawAudioFileName = result.file.name,
                                                        studioAudioFileName = null,
                                                        sampleRateHz = result.sampleRateHz,
                                                        channelCount = 1,
                                                        recordedAudioDurationMs = result.durationMs,
                                                        activeSpeakingDurationMs = analysis?.activeSpeakingDurationMs,
                                                        pauseRatio = analysis?.pauseRatio,
                                                        targetDurationSecSnapshot = proj.targetDurationSec,
                                                        waveformPeaksCsv = analysis?.let {
                                                            PracticeAudioAnalyzer.peaksToCsv(it.waveformPeaks)
                                                        },
                                                        analysisStatus = if (analysis != null) {
                                                            AnalysisStatus.COMPLETED.name
                                                        } else {
                                                            AnalysisStatus.FAILED.name
                                                        },
                                                        startedAt = sessionStartMs.takeIf { it > 0L }
                                                            ?: (endedAt - result.durationMs),
                                                        endedAt = endedAt,
                                                    )

                                                    val savedSessionId = withContext(Dispatchers.IO) {
                                                        val id = container.sessionRepository.insertSession(sessionEntity)
                                                        val systemPauseMarkers = analysis?.longPauses.orEmpty().map { pause ->
                                                            TimelineMarkerEntity(
                                                                sessionId = id,
                                                                timestampMs = pause.timestampMs,
                                                                durationMs = pause.durationMs,
                                                                type = ValidatedMarkerType.LONG_PAUSE.name,
                                                                source = MarkerSource.SYSTEM.name,
                                                                label = String.format(
                                                                    Locale.US,
                                                                    "Jeda panjang (%.1f dtk)",
                                                                    pause.durationMs / 1000.0,
                                                                ),
                                                            )
                                                        }
                                                        val sectionMarkers = pendingSectionMarkers.mapIndexed { idx, ts ->
                                                            TimelineMarkerEntity(
                                                                sessionId = id,
                                                                timestampMs = ts,
                                                                durationMs = 0L,
                                                                type = ValidatedMarkerType.SECTION_MARKER.name,
                                                                source = MarkerSource.USER.name,
                                                                label = "Bagian ${idx + 1}",
                                                            )
                                                        }
                                                        container.sessionRepository.replaceSystemMarkers(id, systemPauseMarkers)
                                                        for (marker in sectionMarkers) {
                                                            container.sessionRepository.addMarker(marker)
                                                        }
                                                        id
                                                    }

                                                    isSavingAnalysis = false
                                                    onSessionCompleted(savedSessionId)
                                                }
                                            },
                                        ) {
                                            Text(text = stringResource(R.string.session_finish_analyze))
                                        }
                                    }
                                }

                                if (pendingSectionMarkers.isNotEmpty()) {
                                    Text(
                                        text = "Bagian ditandai: ${pendingSectionMarkers.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { isTimerOnlyRunning = !isTimerOnlyRunning },
                                ) {
                                    Text(
                                        text = if (isTimerOnlyRunning) {
                                            stringResource(R.string.studio_action_pause)
                                        } else {
                                            stringResource(R.string.studio_action_resume)
                                        },
                                    )
                                }
                                OutlinedButton(onClick = onNavigateBack) {
                                    Text(text = stringResource(R.string.session_finish_no_audio))
                                }
                            }
                        }

                        if (isSavingAnalysis) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            // Reference Module
            if (activePreset?.enableReference == true && activeProject != null) {
                val refType = runCatching { ReferenceType.valueOf(activeProject.referenceType) }
                    .getOrDefault(ReferenceType.NONE)
                val refFile: File? = activeProject.referenceFileName?.let {
                    runCatching { container.audioFileManager.resolveReferenceFile(it) }.getOrNull()
                }
                if (refType != ReferenceType.NONE && refFile != null && refFile.exists()) {
                    item {
                        ReferenceViewer(
                            referenceType = refType,
                            file = refFile,
                            displayName = activeProject.referenceDisplayName,
                        )
                    }
                }
            }

            // Text / Script / Lyrics Module
            if (activePreset?.enableText == true && activeProject != null && activeProject.scriptText.isNotBlank()) {
                item {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.project_script_label),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { scriptFontSizeSp = (scriptFontSizeSp - 2).coerceAtLeast(14) },
                                    ) {
                                        Text(text = stringResource(R.string.session_text_smaller))
                                    }
                                    OutlinedButton(
                                        onClick = { scriptFontSizeSp = (scriptFontSizeSp + 2).coerceAtMost(26) },
                                    ) {
                                        Text(text = stringResource(R.string.session_text_larger))
                                    }
                                }
                            }
                            Text(
                                text = activeProject.scriptText,
                                fontSize = scriptFontSizeSp.sp,
                                lineHeight = (scriptFontSizeSp + 8).sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1_000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%02d:%02d", totalSec / 60L, totalSec % 60L)
}
