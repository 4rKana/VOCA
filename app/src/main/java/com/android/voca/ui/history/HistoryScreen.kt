package com.android.voca.ui.history

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.voca.R
import com.android.voca.ui.state.HistoryStatusFilter
import com.android.voca.ui.state.PracticeSessionUi
import com.android.voca.ui.state.ProgressSummaryUi
import com.android.voca.ui.state.VocaAppState
import com.android.voca.ui.theme.VocaConfirmDialog
import com.android.voca.ui.theme.VocaEmptyState
import com.android.voca.ui.theme.VocaSectionCard
import com.android.voca.ui.theme.VocaSemanticColors
import com.android.voca.ui.theme.VocaStatusBadge
import com.android.voca.ui.theme.VocaTopBar
import com.android.voca.ui.theme.formatDurationMillis
import com.android.voca.ui.theme.formatDurationSeconds
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class HistoryGroupMode {
    BY_DATE,
    BY_PRESENTATION
}

@Composable
fun HistoryScreen(
    appState: VocaAppState,
    onNavigateBack: () -> Unit,
    onOpenSession: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val sessions by appState.sessions.collectAsStateWithLifecycle()
    val presentations by appState.presentations.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(HistoryStatusFilter.ALL) }
    var selectedProjectId by remember { mutableStateOf<Long?>(null) }
    var groupMode by remember { mutableStateOf(HistoryGroupMode.BY_DATE) }
    var pendingDeleteSession by remember { mutableStateOf<PracticeSessionUi?>(null) }

    val dateHeaderFormatter = remember { SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()) }

    val filteredSessions = remember(sessions, searchQuery, statusFilter, selectedProjectId) {
        val query = searchQuery.trim().lowercase(Locale.getDefault())
        sessions
            .sortedByDescending { it.createdAtMs }
            .filter { session ->
                val matchesProject = selectedProjectId == null || session.presentationId == selectedProjectId
                val matchesStatus = when (statusFilter) {
                    HistoryStatusFilter.ALL -> true
                    HistoryStatusFilter.ON_TIME -> session.isOnTime
                    HistoryStatusFilter.OVERTIME -> session.isOvertime
                }
                val matchesQuery = if (query.isEmpty()) {
                    true
                } else {
                    session.presentationTitle.lowercase(Locale.getDefault()).contains(query) ||
                        session.generalNotes.lowercase(Locale.getDefault()).contains(query) ||
                        (session.transcriptText?.lowercase(Locale.getDefault())?.contains(query) == true) ||
                        session.markers.any { it.label.lowercase(Locale.getDefault()).contains(query) }
                }
                matchesProject && matchesStatus && matchesQuery
            }
    }

    val groupedSessions = remember(filteredSessions, groupMode) {
        when (groupMode) {
            HistoryGroupMode.BY_DATE -> filteredSessions.groupBy { session ->
                dateHeaderFormatter.format(Date(session.createdAtMs))
            }
            HistoryGroupMode.BY_PRESENTATION -> filteredSessions.groupBy { session ->
                session.presentationTitle
            }
        }
    }

    val summary = remember(sessions) {
        appState.computeProgressSummary(sessions)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            VocaTopBar(
                title = stringResource(id = R.string.history_title),
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ProgressSummaryCard(
                    summary = summary,
                    recentSessions = sessions.sortedByDescending { it.createdAtMs }.take(6).reversed()
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(text = stringResource(id = R.string.history_search_hint)) },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_search),
                            contentDescription = null
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = statusFilter == HistoryStatusFilter.ALL,
                            onClick = { statusFilter = HistoryStatusFilter.ALL },
                            label = { Text(text = stringResource(id = R.string.history_filter_all)) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                        FilterChip(
                            selected = statusFilter == HistoryStatusFilter.ON_TIME,
                            onClick = { statusFilter = HistoryStatusFilter.ON_TIME },
                            label = { Text(text = stringResource(id = R.string.history_filter_on_time)) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                        FilterChip(
                            selected = statusFilter == HistoryStatusFilter.OVERTIME,
                            onClick = { statusFilter = HistoryStatusFilter.OVERTIME },
                            label = { Text(text = stringResource(id = R.string.history_filter_overtime)) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }

                    if (presentations.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedProjectId == null,
                                onClick = { selectedProjectId = null },
                                label = { Text(text = stringResource(id = R.string.history_filter_all)) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            )
                            presentations.forEach { project ->
                                FilterChip(
                                    selected = selectedProjectId == project.id,
                                    onClick = {
                                        selectedProjectId = if (selectedProjectId == project.id) null else project.id
                                    },
                                    label = {
                                        Text(
                                            text = project.title,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = groupMode == HistoryGroupMode.BY_DATE,
                            onClick = { groupMode = HistoryGroupMode.BY_DATE },
                            label = { Text(text = stringResource(id = R.string.history_group_by_date)) },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        )
                        FilterChip(
                            selected = groupMode == HistoryGroupMode.BY_PRESENTATION,
                            onClick = { groupMode = HistoryGroupMode.BY_PRESENTATION },
                            label = { Text(text = stringResource(id = R.string.history_group_by_project)) },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }
            }

            if (sessions.isEmpty()) {
                item {
                    VocaEmptyState(
                        iconRes = R.drawable.ic_history,
                        title = stringResource(id = R.string.history_empty_title),
                        description = stringResource(id = R.string.history_empty_desc)
                    )
                }
            } else if (filteredSessions.isEmpty()) {
                item {
                    VocaEmptyState(
                        iconRes = R.drawable.ic_search,
                        title = stringResource(id = R.string.history_search_empty_title),
                        description = stringResource(id = R.string.history_search_empty_desc)
                    )
                }
            } else {
                groupedSessions.forEach { (groupHeader, groupItems) ->
                    item(key = "header_${groupMode.name}_$groupHeader") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = groupHeader,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = stringResource(
                                    id = R.string.home_project_session_count,
                                    groupItems.size
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    items(
                        items = groupItems,
                        key = { it.id }
                    ) { session ->
                        SessionHistoryItem(
                            session = session,
                            onOpen = { onOpenSession(session.id) },
                            onDelete = { pendingDeleteSession = session }
                        )
                    }
                }
            }
        }
    }

    pendingDeleteSession?.let { session ->
        VocaConfirmDialog(
            title = stringResource(id = R.string.history_delete_session_title),
            message = stringResource(id = R.string.history_delete_session_message),
            confirmLabel = stringResource(id = R.string.action_delete),
            isDestructive = true,
            onConfirm = {
                appState.deleteSession(session.id)
                pendingDeleteSession = null
            },
            onDismiss = { pendingDeleteSession = null }
        )
    }
}

@Composable
private fun ProgressSummaryCard(
    summary: ProgressSummaryUi,
    recentSessions: List<PracticeSessionUi>
) {
    VocaSectionCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
        Text(
            text = stringResource(id = R.string.history_summary_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SummaryStatItem(
                value = summary.totalSessions.toString(),
                label = stringResource(id = R.string.history_summary_sessions),
                modifier = Modifier.weight(1f)
            )
            SummaryStatItem(
                value = formatDurationMillis(summary.totalDurationMs),
                label = stringResource(id = R.string.history_summary_total_time),
                modifier = Modifier.weight(1f)
            )
            SummaryStatItem(
                value = "${summary.onTimeRatePercent}%",
                label = stringResource(id = R.string.history_summary_on_time),
                modifier = Modifier.weight(1f)
            )
        }

        if (recentSessions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = stringResource(id = R.string.history_chart_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            DurationTrendBars(
                sessions = recentSessions,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            )
        }
    }
}

@Composable
private fun SummaryStatItem(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DurationTrendBars(
    sessions: List<PracticeSessionUi>,
    modifier: Modifier = Modifier
) {
    val barColor = MaterialTheme.colorScheme.primary
    val overtimeColor = MaterialTheme.colorScheme.error
    val trackColor = MaterialTheme.colorScheme.surface

    Canvas(modifier = modifier) {
        val count = sessions.size.coerceAtLeast(1)
        val maxVal = sessions.maxOf { maxOf(it.activeSessionDurationMs, it.targetDurationMs) }
            .coerceAtLeast(1_000L)
        val slotWidth = size.width / count
        val barWidth = (slotWidth * 0.48f).coerceIn(10f, 36f)

        sessions.forEachIndexed { index, session ->
            val left = index * slotWidth + (slotWidth - barWidth) / 2f
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(left, 0f),
                size = Size(barWidth, size.height),
                cornerRadius = CornerRadius(6f, 6f)
            )
            val ratio = (session.activeSessionDurationMs.toFloat() / maxVal).coerceIn(0.12f, 1f)
            val barHeight = size.height * ratio
            drawRoundRect(
                color = if (session.isOvertime) overtimeColor else barColor,
                topLeft = Offset(left, size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(6f, 6f)
            )
        }
    }
}

@Composable
private fun SessionHistoryItem(
    session: PracticeSessionUi,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }
    val diffMs = session.activeSessionDurationMs - session.targetDurationMs

    val statusLabel = when {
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

    VocaSectionCard(onClick = onOpen) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.presentationTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = dateFormatter.format(Date(session.createdAtMs)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            VocaStatusBadge(
                text = statusLabel,
                containerColor = badgeContainer,
                contentColor = badgeContent
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${formatDurationMillis(session.activeSessionDurationMs)} / ${
                    formatDurationSeconds(session.targetDurationSec)
                }",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            IconButton(
                onClick = onDelete,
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
