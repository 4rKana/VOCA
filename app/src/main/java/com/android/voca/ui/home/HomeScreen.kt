package com.android.voca.ui.home

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.voca.R
import com.android.voca.ui.state.PresentationUi
import com.android.voca.ui.state.VocaAppState
import com.android.voca.ui.theme.VocaConfirmDialog
import com.android.voca.ui.theme.VocaEmptyState
import com.android.voca.ui.theme.VocaOutlinedButton
import com.android.voca.ui.theme.VocaPrimaryButton
import com.android.voca.ui.theme.VocaSectionCard
import com.android.voca.ui.theme.VocaStatusBadge
import com.android.voca.ui.theme.VocaTopBar
import com.android.voca.ui.theme.formatDurationMillis
import com.android.voca.ui.theme.formatDurationSeconds

@Composable
fun HomeScreen(
    appState: VocaAppState,
    onCreateProject: () -> Unit,
    onEditProject: (Long) -> Unit,
    onStartPractice: (Long) -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val presentations by appState.presentations.collectAsStateWithLifecycle()
    val sessions by appState.sessions.collectAsStateWithLifecycle()
    var pendingDeleteProject by remember { mutableStateOf<PresentationUi?>(null) }

    val totalDurationMs = remember(sessions) {
        sessions.sumOf { it.activeSessionDurationMs }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            VocaTopBar(
                title = stringResource(id = R.string.home_title),
                subtitle = stringResource(id = R.string.home_subtitle),
                actions = {
                    IconButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_history),
                            contentDescription = stringResource(id = R.string.home_action_history)
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateProject,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_add),
                    contentDescription = stringResource(id = R.string.home_action_new_project)
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                HomeSummaryStrip(
                    projectCount = presentations.size,
                    sessionCount = sessions.size,
                    totalDurationMs = totalDurationMs
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(id = R.string.home_section_projects),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = presentations.size.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (presentations.isEmpty()) {
                item {
                    VocaEmptyState(
                        iconRes = R.drawable.ic_mic,
                        title = stringResource(id = R.string.home_empty_title),
                        description = stringResource(id = R.string.home_empty_description),
                        actionLabel = stringResource(id = R.string.home_action_new_project),
                        onActionClick = onCreateProject
                    )
                }
            } else {
                items(
                    items = presentations,
                    key = { it.id }
                ) { project ->
                    val projectSessionCount = sessions.count { it.presentationId == project.id }
                    PresentationCard(
                        project = project,
                        sessionCount = projectSessionCount,
                        onPractice = { onStartPractice(project.id) },
                        onEdit = { onEditProject(project.id) },
                        onDelete = { pendingDeleteProject = project }
                    )
                }
            }
        }
    }

    pendingDeleteProject?.let { project ->
        val relatedCount = appState.getSessionCountForPresentation(project.id)
        val message = if (relatedCount > 0) {
            stringResource(
                id = R.string.home_delete_message_with_sessions,
                project.title,
                relatedCount
            )
        } else {
            stringResource(id = R.string.home_delete_message_plain, project.title)
        }
        VocaConfirmDialog(
            title = stringResource(id = R.string.home_delete_title),
            message = message,
            confirmLabel = stringResource(id = R.string.action_delete),
            isDestructive = true,
            onConfirm = {
                appState.deletePresentation(project.id)
                pendingDeleteProject = null
            },
            onDismiss = { pendingDeleteProject = null }
        )
    }
}

@Composable
private fun HomeSummaryStrip(
    projectCount: Int,
    sessionCount: Int,
    totalDurationMs: Long
) {
    VocaSectionCard(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SummaryMetricColumn(
                label = stringResource(id = R.string.home_summary_projects),
                value = projectCount.toString(),
                modifier = Modifier.weight(1f)
            )
            SummaryMetricColumn(
                label = stringResource(id = R.string.home_summary_sessions),
                value = sessionCount.toString(),
                modifier = Modifier.weight(1f)
            )
            SummaryMetricColumn(
                label = stringResource(id = R.string.home_summary_total_duration),
                value = formatDurationMillis(totalDurationMs),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SummaryMetricColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.Start
    ) {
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
private fun PresentationCard(
    project: PresentationUi,
    sessionCount: Int,
    onPractice: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    VocaSectionCard(onClick = onEdit) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (project.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = project.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            VocaStatusBadge(
                text = stringResource(
                    id = R.string.home_project_target,
                    formatDurationSeconds(project.targetDurationSec)
                ),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(id = R.string.home_project_cue_count, project.cueCards.size),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(id = R.string.home_project_session_count, sessionCount),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VocaPrimaryButton(
                text = stringResource(id = R.string.home_action_practice),
                iconRes = R.drawable.ic_mic,
                onClick = onPractice,
                modifier = Modifier.weight(1f)
            )
            VocaOutlinedButton(
                text = stringResource(id = R.string.action_edit),
                iconRes = R.drawable.ic_edit,
                onClick = onEdit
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
