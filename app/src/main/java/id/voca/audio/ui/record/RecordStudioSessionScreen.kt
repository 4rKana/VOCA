package id.voca.audio.ui.record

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
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.voca.audio.R
import id.voca.audio.core.audio.AbSource
import id.voca.audio.core.audio.DenoiseOptions
import id.voca.audio.core.audio.DenoiserBackend
import id.voca.audio.core.audio.DenoiserModel
import id.voca.audio.core.audio.ProcessingReport
import id.voca.audio.core.audio.SyncedAbAudioPlayer
import id.voca.audio.core.data.local.ModelDownloadStatus
import id.voca.audio.core.data.local.RecordingSessionEntity
import id.voca.audio.core.data.local.SessionMode
import id.voca.audio.di.AppContainer
import id.voca.audio.domain.model.AnalysisStatus
import id.voca.dsp.PracticeAudioAnalyzer
import id.voca.dsp.StudioPreset
import id.voca.dsp.WavCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecordStudioSessionScreen(
    sessionId: Long,
    container: AppContainer,
    onNavigateBack: () -> Unit,
    onOpenModelManager: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val captureState by container.recordingController.state.collectAsStateWithLifecycle()
    val modelStates by container.modelManager.observeModels().collectAsStateWithLifecycle(initialValue = emptyList())
    val readyModels = remember(modelStates) {
        modelStates.filter { it.status == ModelDownloadStatus.READY }.map { it.spec.model }
    }

    val abPlayer = remember(scope) { SyncedAbAudioPlayer(scope) }
    val abState by abPlayer.state.collectAsStateWithLifecycle()
    DisposableEffect(Unit) {
        onDispose { abPlayer.release() }
    }

    var activeSession by remember { mutableStateOf<RecordingSessionEntity?>(null) }
    var rawFile by remember { mutableStateOf<File?>(null) }
    var studioFile by remember { mutableStateOf<File?>(null) }
    var selectedModel by remember { mutableStateOf<DenoiserModel?>(null) }
    var attenuationLimitDb by remember { mutableFloatStateOf(30f) }
    var wetMix by remember { mutableFloatStateOf(1.0f) }
    var selectedPreset by remember { mutableStateOf(StudioPreset.NATURAL_CLEAN) }
    var autoPostAiExpander by remember { mutableStateOf(true) }

    var isProcessing by remember { mutableStateOf(false) }
    var processingReport by remember { mutableStateOf<ProcessingReport?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var showBackConfirmDialog by remember { mutableStateOf(false) }
    var recordingStartMs by remember { mutableStateOf(0L) }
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
    ) { _ ->
        // Penolakan izin notifikasi tidak menghalangi perekaman lokal.
    }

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

    val exportWavLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/wav"),
    ) { uri ->
        val source = studioFile ?: rawFile
        if (uri != null && source != null && source.exists()) {
            scope.launch {
                runCatching { container.audioExporter.exportWav(source, uri) }
                    .onSuccess { statusNotice = "Export WAV berhasil disimpan." }
                    .onFailure { statusNotice = "Gagal export WAV: ${it.message}" }
            }
        }
    }

    val exportM4aLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/mp4"),
    ) { uri ->
        val source = studioFile ?: rawFile
        if (uri != null && source != null && source.exists()) {
            scope.launch {
                statusNotice = "Mengonversi ke M4A…"
                runCatching { container.audioExporter.exportM4a(source, uri) }
                    .onSuccess { statusNotice = "Export M4A berhasil disimpan." }
                    .onFailure { statusNotice = "Gagal export M4A: ${it.message}" }
            }
        }
    }

    LaunchedEffect(sessionId) {
        if (sessionId > 0L) {
            val loaded = withContext(Dispatchers.IO) { container.sessionRepository.getById(sessionId) }
            if (loaded != null) {
                activeSession = loaded
                val loadedRaw = container.audioFileManager.resolveRecordingFile(loaded.rawAudioFileName)
                rawFile = loadedRaw.takeIf { it.exists() }
                val loadedStudio = loaded.studioAudioFileName?.let {
                    container.audioFileManager.resolveRecordingFile(it)
                }?.takeIf { it.exists() }
                studioFile = loadedStudio

                loaded.appliedDenoiserModelId?.let { id ->
                    selectedModel = runCatching { DenoiserModel.valueOf(id) }.getOrNull()
                }
                loaded.appliedDspPreset?.let { presetName ->
                    selectedPreset = runCatching { StudioPreset.valueOf(presetName) }
                        .getOrDefault(StudioPreset.NATURAL_CLEAN)
                }

                if (loadedRaw.exists() && loadedStudio != null) {
                    withContext(Dispatchers.IO) {
                        runCatching { abPlayer.load(loadedRaw, loadedStudio) }
                    }
                }
            }
        }
    }

    LaunchedEffect(readyModels) {
        if (selectedModel == null && readyModels.isNotEmpty() && activeSession?.appliedDenoiserModelId == null) {
            selectedModel = when {
                DenoiserModel.DPDFNET2_48K in readyModels -> DenoiserModel.DPDFNET2_48K
                else -> readyModels.first()
            }
        } else if (selectedModel != null && selectedModel !in readyModels) {
            selectedModel = null
        }
    }

    BackHandler(enabled = captureState.isRecording) {
        showBackConfirmDialog = true
    }

    if (showBackConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showBackConfirmDialog = false },
            title = { Text(text = stringResource(R.string.studio_back_confirm_title)) },
            text = { Text(text = stringResource(R.string.studio_back_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showBackConfirmDialog = false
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
                TextButton(onClick = { showBackConfirmDialog = false }) {
                    Text(text = stringResource(R.string.studio_back_confirm_keep))
                }
            },
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            windowInsets = WindowInsets(0),
            title = {
                Text(
                    text = activeSession?.title ?: stringResource(R.string.studio_title),
                )
            },
            navigationIcon = {
                IconButton(
                    onClick = {
                        if (captureState.isRecording) {
                            showBackConfirmDialog = true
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
            if (!hasRecordPermission) {
                item {
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.studio_permission_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = stringResource(R.string.studio_permission_rationale),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        }
                    }
                }
            }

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

            // Section 1: Capture 48 kHz
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.studio_step_record),
                            style = MaterialTheme.typography.titleMedium,
                        )

                        val displayedMs = when {
                            captureState.isRecording -> captureState.elapsedMs
                            activeSession != null -> activeSession!!.recordedAudioDurationMs
                            else -> 0L
                        }
                        Text(
                            text = formatDurationMs(displayedMs),
                            style = MaterialTheme.typography.headlineMedium,
                        )

                        if (captureState.audioSourceLabel.isNotBlank()) {
                            Text(
                                text = captureState.audioSourceLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        LinearProgressIndicator(
                            progress = { if (captureState.isRecording) captureState.levelNormalized else 0f },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        captureState.errorMessage?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!captureState.isRecording) {
                                Button(
                                    enabled = hasRecordPermission && !isProcessing,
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
                                        abPlayer.stop()
                                        studioFile = null
                                        processingReport = null
                                        statusNotice = null
                                        recordingStartMs = System.currentTimeMillis()
                                        val fileName = container.audioFileManager.createNewRawRecordingFileName()
                                        val target = container.audioFileManager.resolveRecordingFile(fileName)
                                        container.recordingController.start(target)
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
                                    Icon(
                                        painter = painterResource(
                                            if (captureState.isPaused) R.drawable.ic_play else R.drawable.ic_pause,
                                        ),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = stringResource(
                                            if (captureState.isPaused) {
                                                R.string.studio_action_resume
                                            } else {
                                                R.string.studio_action_pause
                                            },
                                        ),
                                        modifier = Modifier.padding(start = 6.dp),
                                    )
                                }

                                Button(
                                    onClick = {
                                        scope.launch {
                                            val result = container.recordingController.stop()
                                            if (result == null || result.durationMs < 1_000L) {
                                                result?.file?.delete()
                                                statusNotice = shortRecordingNotice
                                                return@launch
                                            }

                                            val endedAt = System.currentTimeMillis()
                                            val stamp = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
                                                .format(Date(endedAt))

                                            val analysis = withContext(Dispatchers.Default) {
                                                runCatching {
                                                    val wav = WavCodec.readMono16Bit(result.file)
                                                    PracticeAudioAnalyzer.analyze(wav.samples, wav.sampleRate)
                                                }.getOrNull()
                                            }

                                            val entity = RecordingSessionEntity(
                                                projectId = null,
                                                mode = SessionMode.STUDIO_RECORD.name,
                                                title = "Rekaman Studio $stamp",
                                                rawAudioFileName = result.file.name,
                                                studioAudioFileName = null,
                                                sampleRateHz = result.sampleRateHz,
                                                channelCount = 1,
                                                recordedAudioDurationMs = result.durationMs,
                                                activeSpeakingDurationMs = analysis?.activeSpeakingDurationMs,
                                                pauseRatio = analysis?.pauseRatio,
                                                waveformPeaksCsv = analysis?.let {
                                                    PracticeAudioAnalyzer.peaksToCsv(it.waveformPeaks)
                                                },
                                                analysisStatus = if (analysis != null) {
                                                    AnalysisStatus.COMPLETED.name
                                                } else {
                                                    AnalysisStatus.FAILED.name
                                                },
                                                startedAt = recordingStartMs.takeIf { it > 0L } ?: (endedAt - result.durationMs),
                                                endedAt = endedAt,
                                            )
                                            val insertedId = container.sessionRepository.insertSession(entity)
                                            activeSession = entity.copy(id = insertedId)
                                            rawFile = result.file
                                            studioFile = null
                                            statusNotice = "Rekaman 48 kHz disimpan. Pilih AI Denoiser & proses Studio."
                                        }
                                    },
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_stop),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.studio_action_stop_save),
                                        modifier = Modifier.padding(start = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section 2: AI Denoiser Picker (Only downloaded models)
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.studio_step_denoiser),
                            style = MaterialTheme.typography.titleMedium,
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FilterChip(
                                selected = selectedModel == null,
                                onClick = { selectedModel = null },
                                label = { Text(stringResource(R.string.studio_denoiser_none)) },
                            )
                            readyModels.forEach { model ->
                                FilterChip(
                                    selected = selectedModel == model,
                                    onClick = { selectedModel = model },
                                    label = { Text(model.displayName) },
                                )
                            }
                        }

                        selectedModel?.let { activeModel ->
                            if (activeModel.backend == DenoiserBackend.SHERPA_DPDFNET) {
                                Text(
                                    text = stringResource(
                                        R.string.studio_atten_limit_fmt,
                                        attenuationLimitDb.roundToInt(),
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                Slider(
                                    value = attenuationLimitDb,
                                    onValueChange = { attenuationLimitDb = it },
                                    valueRange = 0f..40f,
                                )
                            }

                            Text(
                                text = stringResource(
                                    R.string.studio_wet_mix_fmt,
                                    (wetMix * 100f).roundToInt(),
                                ),
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Slider(
                                value = wetMix,
                                onValueChange = { wetMix = it },
                                valueRange = 0f..1f,
                            )
                        }

                        OutlinedButton(onClick = onOpenModelManager) {
                            Text(text = stringResource(R.string.studio_denoiser_manage_cta))
                        }
                    }
                }
            }

            // Section 3: Studio DSP Chain & Process Button
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.studio_step_dsp),
                            style = MaterialTheme.typography.titleMedium,
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            StudioPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = selectedPreset == preset,
                                    onClick = { selectedPreset = preset },
                                    label = { Text(preset.displayName) },
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.studio_auto_expander),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Switch(
                                checked = autoPostAiExpander,
                                onCheckedChange = { autoPostAiExpander = it },
                            )
                        }

                        val currentRaw = rawFile
                        Button(
                            enabled = currentRaw != null && currentRaw.exists() && !captureState.isRecording && !isProcessing,
                            onClick = {
                                val targetRaw = rawFile ?: return@Button
                                scope.launch {
                                    isProcessing = true
                                    statusNotice = null
                                    abPlayer.stop()
                                    runCatching {
                                        val denoiseOpts = selectedModel?.let {
                                            DenoiseOptions(
                                                model = it,
                                                attenuationLimitDb = attenuationLimitDb,
                                                wetMix = wetMix,
                                            )
                                        }
                                        val report = container.studioPipeline.processRecording(
                                            rawWavFile = targetRaw,
                                            preset = selectedPreset,
                                            dspConfig = selectedPreset.toDspConfig(),
                                            denoiseOptions = denoiseOpts,
                                            autoPostAiExpander = autoPostAiExpander,
                                        )
                                        withContext(Dispatchers.IO) {
                                            abPlayer.load(targetRaw, report.studioFile)
                                        }
                                        activeSession?.let { current ->
                                            val updated = current.copy(
                                                studioAudioFileName = report.studioFile.name,
                                                appliedDenoiserModelId = if (report.aiDenoiserUsed) {
                                                    selectedModel?.name
                                                } else {
                                                    null
                                                },
                                                appliedDspPreset = selectedPreset.name,
                                                outputLufs = report.outputLufs,
                                                peakAfterLimitDb = report.peakAfterLimitDb,
                                            )
                                            container.sessionRepository.updateSession(updated)
                                            activeSession = updated
                                        }
                                        report
                                    }.onSuccess { report ->
                                        studioFile = report.studioFile
                                        processingReport = report
                                    }.onFailure { err ->
                                        statusNotice = "Gagal memproses studio: ${err.message}"
                                    }
                                    isProcessing = false
                                }
                            },
                        ) {
                            Text(
                                text = stringResource(
                                    if (isProcessing) R.string.studio_processing else R.string.studio_process_cta,
                                ),
                            )
                        }

                        if (isProcessing) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }

                        processingReport?.let { report ->
                            HorizontalDivider()
                            Text(
                                text = report.aiStatusMessage,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "Noise Floor: %.1f -> %.1f dBFS · Output: %.1f LUFS · Peak: %.2f dBFS · Total: %d ms",
                                    report.rawNoiseFloorDb,
                                    report.postAiNoiseFloorDb,
                                    report.outputLufs,
                                    report.peakAfterLimitDb,
                                    report.totalMs,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Section 4: Synced A/B Player & SAF Export
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.studio_step_ab_export),
                            style = MaterialTheme.typography.titleMedium,
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = abState.activeSource == AbSource.ORIGINAL,
                                enabled = abState.isLoaded,
                                onClick = { abPlayer.selectSource(AbSource.ORIGINAL) },
                                label = { Text(stringResource(R.string.studio_ab_original)) },
                            )
                            FilterChip(
                                selected = abState.activeSource == AbSource.STUDIO,
                                enabled = abState.isLoaded,
                                onClick = { abPlayer.selectSource(AbSource.STUDIO) },
                                label = { Text(stringResource(R.string.studio_ab_studio)) },
                            )
                        }

                        Slider(
                            value = abState.positionMs.toFloat(),
                            enabled = abState.isLoaded && abState.durationMs > 0L,
                            onValueChange = { abPlayer.seekToMs(it.toLong()) },
                            valueRange = 0f..(abState.durationMs.coerceAtLeast(1L)).toFloat(),
                        )

                        Text(
                            text = "${formatDurationMs(abState.positionMs)} / ${formatDurationMs(abState.durationMs)}",
                            style = MaterialTheme.typography.labelMedium,
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                enabled = abState.isLoaded,
                                onClick = {
                                    if (abState.isPlaying) abPlayer.pause() else abPlayer.play()
                                },
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (abState.isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                                    ),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = if (abState.isPlaying) "Pause" else "Play A/B",
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                            }
                            OutlinedButton(
                                enabled = abState.isLoaded,
                                onClick = { abPlayer.stop() },
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_stop),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Stop",
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                            }
                        }

                        HorizontalDivider()

                        val canExport = (studioFile?.exists() == true) || (rawFile?.exists() == true)
                        val baseName = (activeSession?.title ?: "voca_studio")
                            .lowercase(Locale.US)
                            .replace(Regex("[^a-z0-9]+"), "_")
                            .trim('_')
                            .ifBlank { "voca_studio" }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                enabled = canExport && !isProcessing,
                                onClick = { exportWavLauncher.launch("$baseName.wav") },
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_export),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.studio_export_wav),
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                            }
                            Button(
                                enabled = canExport && !isProcessing,
                                onClick = { exportM4aLauncher.launch("$baseName.m4a") },
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_export),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.studio_export_m4a),
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1_000L).coerceAtLeast(0L)
    val minutes = totalSec / 60L
    val seconds = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
