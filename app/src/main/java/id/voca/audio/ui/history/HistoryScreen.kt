package id.voca.audio.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.voca.audio.R
import id.voca.audio.core.data.local.RecordingSessionEntity
import id.voca.audio.core.data.local.SessionMode
import id.voca.audio.core.data.repository.RecordingSessionRepository
import id.voca.audio.core.data.storage.AudioFileManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private enum class HistoryFilter {
    ALL,
    PRACTICE,
    RECORD,
}

@Composable
fun HistoryScreen(
    sessionRepository: RecordingSessionRepository,
    audioFileManager: AudioFileManager,
    modifier: Modifier = Modifier,
) {
    var selectedFilter by rememberSaveable { mutableStateOf(HistoryFilter.ALL) }
    val sessions by sessionRepository.observeAll().collectAsStateWithLifecycle(initialValue = emptyList())

    val storageBytes by produceState(initialValue = 0L, key1 = sessions.size) {
        value = withContext(Dispatchers.IO) {
            audioFileManager.computeRecordingsStorageBytes()
        }
    }

    val filtered = when (selectedFilter) {
        HistoryFilter.ALL -> sessions
        HistoryFilter.PRACTICE -> sessions.filter { it.mode == SessionMode.PRACTICE.name }
        HistoryFilter.RECORD -> sessions.filter { it.mode == SessionMode.STUDIO_RECORD.name }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.history_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = stringResource(R.string.history_storage_fmt, formatBytes(storageBytes)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedFilter == HistoryFilter.ALL,
                    onClick = { selectedFilter = HistoryFilter.ALL },
                    label = { Text(stringResource(R.string.history_filter_all)) },
                )
                FilterChip(
                    selected = selectedFilter == HistoryFilter.PRACTICE,
                    onClick = { selectedFilter = HistoryFilter.PRACTICE },
                    label = { Text(stringResource(R.string.history_filter_practice)) },
                )
                FilterChip(
                    selected = selectedFilter == HistoryFilter.RECORD,
                    onClick = { selectedFilter = HistoryFilter.RECORD },
                    label = { Text(stringResource(R.string.history_filter_record)) },
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.history_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { session ->
                SessionHistoryCard(session = session)
            }
        }
    }
}

@Composable
private fun SessionHistoryCard(session: RecordingSessionEntity) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = session.title,
                style = MaterialTheme.typography.titleMedium,
            )
            val modeLabel = if (session.mode == SessionMode.PRACTICE.name) "Mode Latihan" else "Mode Record"
            val durationSec = session.recordedAudioDurationMs / 1000L
            Text(
                text = "$modeLabel · ${formatDurationSec(durationSec)} · ${session.sampleRateHz} Hz",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (session.appliedDenoiserModelId != null) {
                Text(
                    text = "Denoiser: ${session.appliedDenoiserModelId}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

private fun formatDurationSec(totalSec: Long): String {
    val minutes = totalSec / 60L
    val seconds = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.1f MB", mb)
}
