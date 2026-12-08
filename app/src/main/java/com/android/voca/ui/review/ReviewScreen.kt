package com.android.voca.ui.review

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.voca.R
import com.android.voca.domain.model.DspMarker
import com.android.voca.domain.model.TimelineMarkerType
import com.android.voca.ui.state.PracticeSessionUi
import com.android.voca.ui.state.VocaAppState
import com.android.voca.ui.theme.VocaEmptyState
import com.android.voca.ui.theme.VocaMarkerColors
import com.android.voca.ui.theme.VocaOutlinedButton
import com.android.voca.ui.theme.VocaPrimaryButton
import com.android.voca.ui.theme.VocaSectionCard
import com.android.voca.ui.theme.VocaSemanticColors
import com.android.voca.ui.theme.VocaStatusBadge
import com.android.voca.ui.theme.VocaTopBar
import com.android.voca.ui.theme.formatDurationMillis
import com.android.voca.ui.theme.formatDurationSeconds
import kotlinx.coroutines.delay

@Composable
fun ReviewScreen(
    appState: VocaAppState,
    sessionId: Long,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sessions by appState.sessions.collectAsStateWithLifecycle()
    val session = remember(sessions, sessionId) {
        sessions.firstOrNull { it.id == sessionId }
    }

    var isPlaying by remember(sessionId) { mutableStateOf(false) }
    var currentPositionMs by remember(sessionId) { mutableLongStateOf(0L) }
    var playbackSpeed by remember(sessionId) { mutableFloatStateOf(1.0f) }
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var showNoteDialog by remember { mutableStateOf(false) }

    val totalDurationMs = (session?.recordedAudioDurationMs ?: 1_000L).coerceAtLeast(1_000L)

    LaunchedEffect(isPlaying, playbackSpeed, totalDurationMs) {
        while (isPlaying) {
            delay(100L)
            val step = (100f * playbackSpeed).toLong().coerceAtLeast(50L)
            val next = currentPositionMs + step
            if (next >= totalDurationMs) {
                currentPositionMs = totalDurationMs
                isPlaying = false
            } else {
                currentPositionMs = next
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            VocaTopBar(
                title = stringResource(id = R.string.review_title),
                subtitle = session?.presentationTitle,
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        if (session == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                VocaEmptyState(
                    iconRes = R.drawable.ic_history,
                    title = stringResource(id = R.string.review_session_not_found),
                    description = stringResource(id = R.string.history_empty_desc)
                )
            }
            return@Scaffold
        }

        var ratingInput by remember(session.id, session.selfRating) {
            mutableIntStateOf(session.selfRating ?: 0)
        }
        var generalNotesInput by remember(session.id, session.generalNotes) {
            mutableStateOf(session.generalNotes)
        }
        var showEvalSaved by remember { mutableStateOf(false) }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                DurationAndMetricsCard(session = session)
            }

            item {
                WaveformAndPlayerCard(
                    session = session,
                    currentPositionMs = currentPositionMs,
                    totalDurationMs = totalDurationMs,
                    isPlaying = isPlaying,
                    playbackSpeed = playbackSpeed,
                    onSeekTo = { position ->
                        currentPositionMs = position.coerceIn(0L, totalDurationMs)
                    },
                    onTogglePlay = {
                        if (currentPositionMs >= totalDurationMs) {
                            currentPositionMs = 0L
                        }
                        isPlaying = !isPlaying
                    },
                    onReplay5s = {
                        currentPositionMs = (currentPositionMs - 5_000L).coerceAtLeast(0L)
                    },
                    onForward5s = {
                        currentPositionMs = (currentPositionMs + 5_000L).coerceAtMost(totalDurationMs)
                    },
                    onSpeedChange = { speed -> playbackSpeed = speed }
                )
            }

            item {
                PrimaryTabRow(
                    selectedTabIndex = selectedTabIndex,
                    containerColor = MaterialTheme.colorScheme.background
                ) {
                    Tab(
                        selected = selectedTabIndex == 0,
                        onClick = { selectedTabIndex = 0 },
                        text = { Text(text = stringResource(id = R.string.review_tab_notes)) }
                    )
                    Tab(
                        selected = selectedTabIndex == 1,
                        onClick = { selectedTabIndex = 1 },
                        text = { Text(text = stringResource(id = R.string.review_tab_transcript)) }
                    )
                    Tab(
                        selected = selectedTabIndex == 2,
                        onClick = { selectedTabIndex = 2 },
                        text = { Text(text = stringResource(id = R.string.review_tab_evaluation)) }
                    )
                }
            }

            when (selectedTabIndex) {
                0 -> {
                    item {
                        VocaOutlinedButton(
                            text = stringResource(
                                id = R.string.review_action_mark_now,
                                formatDurationMillis(currentPositionMs)
                            ),
                            iconRes = R.drawable.ic_bookmark,
                            onClick = {
                                isPlaying = false
                                showNoteDialog = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (session.markers.isEmpty()) {
                        item {
                            VocaSectionCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                                Text(
                                    text = stringResource(id = R.string.review_markers_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(
                            items = session.markers,
                            key = { "${it.type.name}_${it.timestampMs}_${it.label}" }
                        ) { marker ->
                            MarkerRowItem(
                                marker = marker,
                                onClick = {
                                    currentPositionMs = marker.timestampMs.coerceIn(0L, totalDurationMs)
                                },
                                onDeleteUserNote = if (marker.type == TimelineMarkerType.USER_NOTE) {
                                    { appState.removeMarker(session.id, marker) }
                                } else {
                                    null
                                }
                            )
                        }
                    }
                }

                1 -> {
                    item {
                        if (session.transcriptText.isNullOrBlank()) {
                            VocaEmptyState(
                                iconRes = R.drawable.ic_mic,
                                title = stringResource(id = R.string.review_transcript_unavailable_title),
                                description = stringResource(id = R.string.review_transcript_unavailable_desc)
                            )
                        } else {
                            VocaSectionCard {
                                Text(
                                    text = session.transcriptText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                else -> {
                    item {
                        VocaSectionCard {
                            Text(
                                text = stringResource(id = R.string.review_eval_rating_label),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                (1..5).forEach { score ->
                                    val selected = ratingInput == score
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            ratingInput = score
                                            showEvalSaved = false
                                        },
                                        label = { Text(text = score.toString()) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            OutlinedTextField(
                                value = generalNotesInput,
                                onValueChange = {
                                    generalNotesInput = it
                                    showEvalSaved = false
                                },
                                label = { Text(text = stringResource(id = R.string.review_eval_notes_label)) },
                                placeholder = { Text(text = stringResource(id = R.string.review_eval_notes_hint)) },
                                minLines = 3,
                                maxLines = 5,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            VocaPrimaryButton(
                                text = stringResource(id = R.string.action_save),
                                onClick = {
                                    appState.updateEvaluation(
                                        sessionId = session.id,
                                        rating = ratingInput.coerceAtLeast(1),
                                        generalNotes = generalNotesInput
                                    )
                                    showEvalSaved = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (showEvalSaved) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = stringResource(id = R.string.review_eval_saved),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNoteDialog && session != null) {
        AddTimestampNoteDialog(
            timestampLabel = formatDurationMillis(currentPositionMs),
            onDismiss = { showNoteDialog = false },
            onConfirm = { noteText ->
                appState.addTimestampNote(session.id, currentPositionMs, noteText)
                showNoteDialog = false
            }
        )
    }
}

@Composable
private fun DurationAndMetricsCard(session: PracticeSessionUi) {
    val isDark = isSystemInDarkTheme()
    val diffMs = session.activeSessionDurationMs - session.targetDurationMs

    val statusText = when {
        session.isOnTime -> stringResource(id = R.string.review_status_on_time)
        diffMs > 0 -> stringResource(id = R.string.review_status_over, formatDurationMillis(diffMs))
        else -> stringResource(id = R.string.review_status_under, formatDurationMillis(-diffMs))
    }

    val badgeContainer = when {
        session.isOnTime -> if (isDark) VocaSemanticColors.SuccessContainerDark else VocaSemanticColors.SuccessContainerLight
        session.isOvertime -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeContent = when {
        session.isOnTime -> if (isDark) VocaSemanticColors.SuccessDark else VocaSemanticColors.SuccessLight
        session.isOvertime -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    VocaSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = stringResource(id = R.string.review_duration_actual),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatDurationMillis(session.activeSessionDurationMs),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                VocaStatusBadge(
                    text = statusText,
                    containerColor = badgeContainer,
                    contentColor = badgeContent
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${stringResource(id = R.string.review_duration_target)} ${
                        formatDurationSeconds(session.targetDurationSec)
                    }",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MetricItem(
                label = stringResource(id = R.string.review_metric_pauses),
                value = session.longPauseCount.toString(),
                modifier = Modifier.weight(1f)
            )
            MetricItem(
                label = stringResource(id = R.string.review_metric_pause_ratio),
                value = "${(session.pauseRatio * 100f).toInt()}%",
                modifier = Modifier.weight(1f)
            )
            MetricItem(
                label = stringResource(id = R.string.review_metric_wpm),
                value = session.wpm?.let {
                    stringResource(id = R.string.review_metric_wpm_value, it)
                } ?: stringResource(id = R.string.review_metric_wpm_unavailable),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetricItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun WaveformAndPlayerCard(
    session: PracticeSessionUi,
    currentPositionMs: Long,
    totalDurationMs: Long,
    isPlaying: Boolean,
    playbackSpeed: Float,
    onSeekTo: (Long) -> Unit,
    onTogglePlay: () -> Unit,
    onReplay5s: () -> Unit,
    onForward5s: () -> Unit,
    onSpeedChange: (Float) -> Unit
) {
    val speedOptions = listOf(0.75f, 1.0f, 1.25f, 1.5f)
    val progress = (currentPositionMs.toFloat() / totalDurationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)

    VocaSectionCard {
        Text(
            text = stringResource(id = R.string.review_waveform_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = stringResource(id = R.string.review_waveform_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        WaveformTimelineCanvas(
            peaks = session.waveformPeaks,
            markers = session.markers,
            totalDurationMs = totalDurationMs,
            progress = progress,
            onSeekRatio = { ratio ->
                onSeekTo((ratio * totalDurationMs).toLong())
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        Slider(
            value = progress,
            onValueChange = { ratio -> onSeekTo((ratio * totalDurationMs).toLong()) },
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDurationMillis(currentPositionMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatDurationMillis(totalDurationMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onReplay5s,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_replay_5),
                    contentDescription = stringResource(id = R.string.review_playback_replay)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            VocaPrimaryButton(
                text = if (isPlaying) {
                    stringResource(id = R.string.review_playback_pause)
                } else {
                    stringResource(id = R.string.review_playback_play)
                },
                iconRes = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                onClick = onTogglePlay
            )
            Spacer(modifier = Modifier.width(12.dp))
            IconButton(
                onClick = onForward5s,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_forward_5),
                    contentDescription = stringResource(id = R.string.review_playback_forward)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            speedOptions.forEach { speed ->
                FilterChip(
                    selected = playbackSpeed == speed,
                    onClick = { onSpeedChange(speed) },
                    label = { Text(text = "${speed}x") },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }
        }
    }
}

@Composable
private fun WaveformTimelineCanvas(
    peaks: List<Float>,
    markers: List<DspMarker>,
    totalDurationMs: Long,
    progress: Float,
    onSeekRatio: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.outline
    val cursorColor = MaterialTheme.colorScheme.onSurface

    Canvas(
        modifier = modifier.pointerInput(totalDurationMs) {
            detectTapGestures { offset ->
                val ratio = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                onSeekRatio(ratio)
            }
        }
    ) {
        val barList = if (peaks.isEmpty()) List(48) { 0.3f } else peaks
        val slotWidth = size.width / barList.size
        val barWidth = (slotWidth * 0.58f).coerceAtLeast(2f)
        val waveformHeight = size.height - 18.dp.toPx()
        val centerY = waveformHeight / 2f

        barList.forEachIndexed { index, amp ->
            val ratio = index.toFloat() / barList.size
            val barColor = if (ratio <= progress) activeColor else inactiveColor
            val left = index * slotWidth + (slotWidth - barWidth) / 2f
            val h = (waveformHeight * amp.coerceIn(0.1f, 1f)).coerceAtLeast(6f)
            drawRoundRect(
                color = barColor,
                topLeft = Offset(left, centerY - h / 2f),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }

        val markerY = size.height - 7.dp.toPx()
        markers.forEach { marker ->
            val markerRatio = (marker.timestampMs.toFloat() / totalDurationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
            val x = markerRatio * size.width
            drawCircle(
                color = markerColorFor(marker.type),
                radius = 4.5.dp.toPx(),
                center = Offset(x, markerY)
            )
        }

        val cursorX = progress.coerceIn(0f, 1f) * size.width
        drawLine(
            color = cursorColor,
            start = Offset(cursorX, 0f),
            end = Offset(cursorX, waveformHeight),
            strokeWidth = 2.dp.toPx()
        )
    }
}

@Composable
private fun MarkerRowItem(
    marker: DspMarker,
    onClick: () -> Unit,
    onDeleteUserNote: (() -> Unit)?
) {
    val dotColor = markerColorFor(marker.type)
    val typeLabel = markerTypeLabel(marker.type)

    VocaSectionCard(
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(color = dotColor, shape = CircleShape)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatDurationMillis(marker.timestampMs),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = typeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (marker.label.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = marker.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            if (onDeleteUserNote != null) {
                IconButton(
                    onClick = onDeleteUserNote,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_delete),
                        contentDescription = stringResource(id = R.string.action_delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AddTimestampNoteDialog(
    timestampLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var noteText by remember { mutableStateOf("") }
    var hasError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(id = R.string.review_note_dialog_title, timestampLabel))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = {
                        noteText = it
                        hasError = false
                    },
                    placeholder = { Text(text = stringResource(id = R.string.review_note_dialog_hint)) },
                    minLines = 2,
                    maxLines = 4,
                    isError = hasError,
                    modifier = Modifier.fillMaxWidth()
                )
                if (hasError) {
                    Text(
                        text = stringResource(id = R.string.review_note_error_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (noteText.isBlank()) {
                        hasError = true
                    } else {
                        onConfirm(noteText)
                    }
                }
            ) {
                Text(text = stringResource(id = R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(id = R.string.action_cancel))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface
    )
}

private fun markerColorFor(type: TimelineMarkerType): Color {
    return when (type) {
        TimelineMarkerType.FILLER_ACOUSTIC_CANDIDATE -> VocaMarkerColors.FillerAcousticCandidate
        TimelineMarkerType.FILLER_LEXICAL_CANDIDATE -> VocaMarkerColors.FillerLexicalCandidate
        TimelineMarkerType.LONG_PAUSE -> VocaMarkerColors.LongPause
        TimelineMarkerType.PROSODY_CANDIDATE -> VocaMarkerColors.ProsodyCandidate
        TimelineMarkerType.TOO_QUIET,
        TimelineMarkerType.TOO_FAST,
        TimelineMarkerType.TOO_SLOW -> VocaMarkerColors.PaceWarning
        TimelineMarkerType.USER_NOTE -> VocaMarkerColors.UserNote
    }
}

@Composable
private fun markerTypeLabel(type: TimelineMarkerType): String {
    val base = when (type) {
        TimelineMarkerType.LONG_PAUSE -> stringResource(id = R.string.marker_long_pause)
        TimelineMarkerType.FILLER_ACOUSTIC_CANDIDATE -> stringResource(id = R.string.marker_filler_acoustic)
        TimelineMarkerType.FILLER_LEXICAL_CANDIDATE -> stringResource(id = R.string.marker_filler_lexical)
        TimelineMarkerType.PROSODY_CANDIDATE -> stringResource(id = R.string.marker_prosody)
        TimelineMarkerType.TOO_QUIET -> stringResource(id = R.string.marker_too_quiet)
        TimelineMarkerType.TOO_FAST -> stringResource(id = R.string.marker_too_fast)
        TimelineMarkerType.TOO_SLOW -> stringResource(id = R.string.marker_too_slow)
        TimelineMarkerType.USER_NOTE -> stringResource(id = R.string.marker_user_note)
    }
    val isCandidate = type == TimelineMarkerType.FILLER_ACOUSTIC_CANDIDATE ||
        type == TimelineMarkerType.FILLER_LEXICAL_CANDIDATE ||
        type == TimelineMarkerType.PROSODY_CANDIDATE
    return if (isCandidate) {
        "$base ${stringResource(id = R.string.review_marker_candidate_suffix)}"
    } else {
        base
    }
}
