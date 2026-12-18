package com.android.voca.ui.practice

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.voca.R
import com.android.voca.domain.contract.RecordingState
import com.android.voca.ui.state.VocaAppState
import com.android.voca.ui.theme.VocaConfirmDialog
import com.android.voca.ui.theme.VocaOutlinedButton
import com.android.voca.ui.theme.VocaPrimaryButton
import com.android.voca.ui.theme.VocaSectionCard
import com.android.voca.ui.theme.VocaSemanticColors
import com.android.voca.ui.theme.VocaStatusBadge
import com.android.voca.ui.theme.VocaTopBar
import com.android.voca.ui.theme.formatDurationMillis
import com.android.voca.ui.theme.formatDurationSeconds
import kotlinx.coroutines.launch

@Composable
fun PracticeScreen(
    appState: VocaAppState,
    scriptId: Long,
    onNavigateBack: () -> Unit,
    onFinishPractice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val presentations by appState.presentations.collectAsStateWithLifecycle()
    val project = remember(presentations, scriptId) {
        presentations.firstOrNull { it.id == scriptId }
    }
    val recordingState by appState.practiceRecordingState.collectAsStateWithLifecycle()
    val liveMetrics by appState.practiceLiveMetrics.collectAsStateWithLifecycle()

    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    var showExitConfirm by remember { mutableStateOf(false) }

    val amplitudeHistory = remember {
        mutableStateListOf<Float>().apply {
            repeat(32) { add(0.08f) }
        }
    }

    LaunchedEffect(liveMetrics.normalizedAmplitude, recordingState) {
        if (recordingState == RecordingState.RECORDING) {
            if (amplitudeHistory.size >= 32) {
                amplitudeHistory.removeAt(0)
            }
            amplitudeHistory.add(liveMetrics.normalizedAmplitude.coerceIn(0.06f, 1f))
        }
    }

    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val isSessionActive = recordingState == RecordingState.CALIBRATING ||
        recordingState == RecordingState.RECORDING ||
        recordingState == RecordingState.PAUSED

    BackHandler(enabled = isSessionActive) {
        showExitConfirm = true
    }

    val targetMs = (project?.targetDurationSec ?: 180) * 1000L
    val elapsedMs = liveMetrics.activeSessionDurationMs
    val progressRatio = (elapsedMs.toFloat() / targetMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
    val isDark = isSystemInDarkTheme()

    val isOvertime = elapsedMs > targetMs
    val isApproachingLimit = !isOvertime && elapsedMs >= (targetMs * 0.85f).toLong()

    val timerColor = when {
        isOvertime -> MaterialTheme.colorScheme.error
        isApproachingLimit -> if (isDark) VocaSemanticColors.WarningDark else VocaSemanticColors.WarningLight
        else -> MaterialTheme.colorScheme.primary
    }

    val statusText = when (recordingState) {
        RecordingState.IDLE -> stringResource(id = R.string.practice_status_idle)
        RecordingState.CALIBRATING -> stringResource(id = R.string.practice_status_calibrating)
        RecordingState.RECORDING -> stringResource(id = R.string.practice_status_recording)
        RecordingState.PAUSED -> stringResource(id = R.string.practice_status_paused)
        RecordingState.STOPPED -> stringResource(id = R.string.practice_status_stopped)
    }

    val timeStatusLabel = when {
        isOvertime -> stringResource(
            id = R.string.practice_time_overtime,
            formatDurationMillis(elapsedMs - targetMs)
        )
        isApproachingLimit -> stringResource(id = R.string.practice_time_warning)
        else -> stringResource(id = R.string.practice_time_normal)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            VocaTopBar(
                title = project?.title ?: stringResource(id = R.string.practice_title),
                subtitle = statusText,
                onNavigateBack = {
                    if (isSessionActive) {
                        showExitConfirm = true
                    } else {
                        appState.cancelPractice()
                        onNavigateBack()
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            VocaSectionCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatDurationMillis(elapsedMs),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = timerColor
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stringResource(
                                id = R.string.practice_timer_target,
                                formatDurationSeconds(project?.targetDurationSec ?: 0)
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = timeStatusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = timerColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LinearProgressIndicator(
                    progress = { progressRatio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = timerColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (recordingState == RecordingState.CALIBRATING) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(id = R.string.practice_calibrating_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = stringResource(id = R.string.practice_calibrating_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                } else {
                    LiveAmplitudeBarChart(
                        amplitudes = amplitudeHistory,
                        barColor = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    )
                }

                if (recordingState == RecordingState.RECORDING &&
                    (liveMetrics.isVolumeTooLow || liveMetrics.isSilentTooLong)
                ) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (liveMetrics.isVolumeTooLow) {
                            VocaStatusBadge(
                                text = stringResource(id = R.string.practice_warning_quiet),
                                containerColor = if (isDark) {
                                    VocaSemanticColors.WarningContainerDark
                                } else {
                                    VocaSemanticColors.WarningContainerLight
                                },
                                contentColor = if (isDark) {
                                    VocaSemanticColors.WarningDark
                                } else {
                                    VocaSemanticColors.WarningLight
                                }
                            )
                        }
                        if (liveMetrics.isSilentTooLong) {
                            VocaStatusBadge(
                                text = stringResource(id = R.string.practice_warning_silence),
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            val cueCards = project?.cueCards.orEmpty()
            Box(modifier = Modifier.weight(1f)) {
                if (cueCards.isEmpty()) {
                    VocaSectionCard(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(id = R.string.practice_cue_free_mode_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(id = R.string.practice_cue_free_mode_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    val pagerState = rememberPagerState(pageCount = { cueCards.size })
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.weight(1f),
                            pageSpacing = 12.dp
                        ) { page ->
                            val card = cueCards[page]
                            VocaSectionCard(modifier = Modifier.fillMaxSize()) {
                                Text(
                                    text = stringResource(
                                        id = R.string.practice_cue_header,
                                        page + 1,
                                        cueCards.size
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = card.heading,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = card.bodyText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            VocaOutlinedButton(
                                text = stringResource(id = R.string.practice_action_prev_card),
                                iconRes = R.drawable.ic_chevron_left,
                                enabled = pagerState.currentPage > 0,
                                onClick = {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            VocaOutlinedButton(
                                text = stringResource(id = R.string.practice_action_next_card),
                                iconRes = R.drawable.ic_chevron_right,
                                enabled = pagerState.currentPage < cueCards.lastIndex,
                                onClick = {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(
                                            (pagerState.currentPage + 1).coerceAtMost(cueCards.lastIndex)
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (recordingState) {
                    RecordingState.IDLE, RecordingState.STOPPED -> {
                        VocaPrimaryButton(
                            text = stringResource(id = R.string.practice_action_start),
                            iconRes = R.drawable.ic_mic,
                            enabled = project != null,
                            onClick = { appState.startPractice(scriptId) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    RecordingState.CALIBRATING -> {
                        VocaOutlinedButton(
                            text = stringResource(id = R.string.practice_status_calibrating),
                            enabled = false,
                            onClick = {},
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    RecordingState.RECORDING -> {
                        VocaOutlinedButton(
                            text = stringResource(id = R.string.practice_action_pause),
                            iconRes = R.drawable.ic_pause,
                            onClick = { appState.pausePractice() },
                            modifier = Modifier.weight(1f)
                        )
                        VocaPrimaryButton(
                            text = stringResource(id = R.string.practice_action_stop),
                            iconRes = R.drawable.ic_stop,
                            onClick = onFinishPractice,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    RecordingState.PAUSED -> {
                        VocaOutlinedButton(
                            text = stringResource(id = R.string.practice_action_resume),
                            iconRes = R.drawable.ic_play,
                            onClick = { appState.resumePractice() },
                            modifier = Modifier.weight(1f)
                        )
                        VocaPrimaryButton(
                            text = stringResource(id = R.string.practice_action_stop),
                            iconRes = R.drawable.ic_stop,
                            onClick = onFinishPractice,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (showExitConfirm) {
        VocaConfirmDialog(
            title = stringResource(id = R.string.practice_exit_title),
            message = stringResource(id = R.string.practice_exit_message),
            confirmLabel = stringResource(id = R.string.practice_exit_confirm),
            isDestructive = true,
            onConfirm = {
                showExitConfirm = false
                appState.cancelPractice()
                onNavigateBack()
            },
            onDismiss = { showExitConfirm = false }
        )
    }
}

@Composable
private fun LiveAmplitudeBarChart(
    amplitudes: List<Float>,
    barColor: androidx.compose.ui.graphics.Color,
    trackColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val count = amplitudes.size.coerceAtLeast(1)
        val slotWidth = size.width / count
        val barWidth = (slotWidth * 0.56f).coerceAtLeast(3f)
        val centerY = size.height / 2f

        amplitudes.forEachIndexed { index, amp ->
            val left = index * slotWidth + (slotWidth - barWidth) / 2f
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(left, 0f),
                size = Size(barWidth, size.height),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
            val barHeight = (size.height * amp.coerceIn(0.08f, 1f)).coerceAtLeast(6f)
            drawRoundRect(
                color = barColor,
                topLeft = Offset(left, centerY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
