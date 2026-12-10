package id.voca.audio.ui.practice

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.voca.audio.R
import id.voca.audio.core.data.local.ProjectEntity
import id.voca.audio.core.data.local.ReferenceType
import id.voca.audio.di.AppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProjectEditorScreen(
    projectId: Long,
    container: AppContainer,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val presets by container.presetRepository.observeAll().collectAsStateWithLifecycle(initialValue = emptyList())

    var existingProject by remember { mutableStateOf<ProjectEntity?>(null) }
    var selectedPresetId by remember { mutableStateOf<Long?>(null) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var targetMinutesText by remember { mutableStateOf("5") }
    var targetSecondsText by remember { mutableStateOf("0") }
    var scriptText by remember { mutableStateOf("") }
    var referenceType by remember { mutableStateOf(ReferenceType.NONE) }
    var referenceFileName by remember { mutableStateOf<String?>(null) }
    var referenceDisplayName by remember { mutableStateOf<String?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(projectId) {
        if (projectId > 0L) {
            val loaded = withContext(Dispatchers.IO) { container.projectRepository.getById(projectId) }
            if (loaded != null) {
                existingProject = loaded
                selectedPresetId = loaded.presetId
                title = loaded.title
                description = loaded.description
                targetMinutesText = (loaded.targetDurationSec / 60).toString()
                targetSecondsText = (loaded.targetDurationSec % 60).toString()
                scriptText = loaded.scriptText
                referenceType = runCatching { ReferenceType.valueOf(loaded.referenceType) }
                    .getOrDefault(ReferenceType.NONE)
                referenceFileName = loaded.referenceFileName
                referenceDisplayName = loaded.referenceDisplayName
            }
        }
    }

    LaunchedEffect(presets) {
        if (projectId == 0L && selectedPresetId == null && presets.isNotEmpty()) {
            val first = presets.first()
            selectedPresetId = first.id
            targetMinutesText = (first.defaultTargetDurationSec / 60).toString()
            targetSecondsText = (first.defaultTargetDurationSec % 60).toString()
        }
    }

    val referencePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val resolved = resolveReferenceMetadata(context, uri)
                if (resolved == null) {
                    statusNotice = "Tipe file referensi tidak didukung. Gunakan PDF, Gambar, atau Audio."
                    return@launch
                }
                val (type, ext, displayName) = resolved
                runCatching {
                    container.audioFileManager.importReferenceUri(context, uri, ext)
                }.onSuccess { importedFile ->
                    val oldFileName = referenceFileName
                    if (oldFileName != null && oldFileName != existingProject?.referenceFileName) {
                        container.audioFileManager.deleteReferenceFileSafely(oldFileName)
                    }
                    referenceType = type
                    referenceFileName = importedFile.name
                    referenceDisplayName = displayName
                    statusNotice = "Referensi tersimpan lokal: $displayName"
                }.onFailure { err ->
                    statusNotice = "Gagal menyalin referensi: ${err.message}"
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(text = stringResource(R.string.project_delete_title)) },
            text = { Text(text = stringResource(R.string.project_delete_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        scope.launch {
                            container.projectRepository.deleteProjectWithReference(projectId)
                            onNavigateBack()
                        }
                    },
                ) {
                    Text(text = stringResource(R.string.history_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(text = stringResource(R.string.models_dialog_cancel))
                }
            },
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            windowInsets = WindowInsets(0),
            title = {
                Text(
                    text = stringResource(
                        if (projectId > 0L) R.string.project_editor_edit_title else R.string.project_editor_new_title,
                    ),
                )
            },
            navigationIcon = {
                IconButton(onClick = onNavigateBack) {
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
            statusNotice?.let { msg ->
                item {
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.project_preset_label),
                    style = MaterialTheme.typography.titleSmall,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = selectedPresetId == preset.id,
                            onClick = {
                                selectedPresetId = preset.id
                                if (projectId == 0L) {
                                    targetMinutesText = (preset.defaultTargetDurationSec / 60).toString()
                                    targetSecondsText = (preset.defaultTargetDurationSec % 60).toString()
                                }
                            },
                            label = { Text(preset.name) },
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.project_title_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.project_desc_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = targetMinutesText,
                        onValueChange = { targetMinutesText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(stringResource(R.string.project_target_min_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = targetSecondsText,
                        onValueChange = { targetSecondsText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(stringResource(R.string.project_target_sec_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = scriptText,
                    onValueChange = { scriptText = it },
                    label = { Text(stringResource(R.string.project_script_label)) },
                    minLines = 5,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.project_reference_section),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(R.string.project_reference_ppt_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (referenceType != ReferenceType.NONE && referenceFileName != null) {
                            Text(
                                text = "${referenceType.name}: ${referenceDisplayName ?: referenceFileName}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    referencePicker.launch(
                                        arrayOf("application/pdf", "image/*", "audio/*"),
                                    )
                                },
                            ) {
                                Text(text = stringResource(R.string.project_reference_pick))
                            }
                            if (referenceFileName != null) {
                                OutlinedButton(
                                    onClick = {
                                        val fileToRemove = referenceFileName
                                        if (fileToRemove != existingProject?.referenceFileName) {
                                            container.audioFileManager.deleteReferenceFileSafely(fileToRemove)
                                        }
                                        referenceType = ReferenceType.NONE
                                        referenceFileName = null
                                        referenceDisplayName = null
                                    },
                                ) {
                                    Text(text = stringResource(R.string.project_reference_clear))
                                }
                            }
                        }
                    }
                }
            }

            item {
                val mins = targetMinutesText.toIntOrNull() ?: 0
                val secs = (targetSecondsText.toIntOrNull() ?: 0).coerceIn(0, 59)
                val totalDurationSec = (mins * 60 + secs).coerceAtLeast(10)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = title.isNotBlank(),
                        onClick = {
                            scope.launch {
                                val oldRef = existingProject?.referenceFileName
                                if (oldRef != null && oldRef != referenceFileName) {
                                    container.audioFileManager.deleteReferenceFileSafely(oldRef)
                                }
                                val now = System.currentTimeMillis()
                                val entity = ProjectEntity(
                                    id = existingProject?.id ?: 0L,
                                    presetId = selectedPresetId,
                                    title = title.trim(),
                                    description = description.trim(),
                                    scriptText = scriptText,
                                    targetDurationSec = totalDurationSec,
                                    referenceType = referenceType.name,
                                    referenceFileName = referenceFileName,
                                    referenceDisplayName = referenceDisplayName,
                                    createdAt = existingProject?.createdAt ?: now,
                                    updatedAt = now,
                                )
                                container.projectRepository.saveProject(entity)
                                onNavigateBack()
                            }
                        },
                    ) {
                        Text(text = stringResource(R.string.project_save_cta))
                    }

                    if (projectId > 0L && existingProject != null) {
                        OutlinedButton(onClick = { showDeleteDialog = true }) {
                            Text(text = stringResource(R.string.project_delete_cta))
                        }
                    }
                }
            }
        }
    }
}

private fun resolveReferenceMetadata(
    context: Context,
    uri: Uri,
): Triple<ReferenceType, String, String>? {
    val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
    val displayName = queryDisplayName(context, uri) ?: "referensi"
    val fallbackExt = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
        ?: displayName.substringAfterLast('.', missingDelimiterValue = "")

    val type = when {
        mime == "application/pdf" || fallbackExt.equals("pdf", ignoreCase = true) -> ReferenceType.PDF
        mime.startsWith("image/") -> ReferenceType.IMAGE
        mime.startsWith("audio/") -> ReferenceType.AUDIO
        else -> return null
    }
    val safeExt = fallbackExt.ifBlank {
        when (type) {
            ReferenceType.PDF -> "pdf"
            ReferenceType.IMAGE -> "jpg"
            ReferenceType.AUDIO -> "mp3"
            else -> "bin"
        }
    }
    return Triple(type, safeExt, displayName)
}

private fun queryDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
    }.getOrNull()
}
