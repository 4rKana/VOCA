package com.android.voca.ui.script

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.android.voca.R
import com.android.voca.ui.state.CueCardUi
import com.android.voca.ui.state.VocaAppState
import com.android.voca.ui.theme.VocaConfirmDialog
import com.android.voca.ui.theme.VocaOutlinedButton
import com.android.voca.ui.theme.VocaPrimaryButton
import com.android.voca.ui.theme.VocaSectionCard
import com.android.voca.ui.theme.VocaTopBar

@Composable
fun ScriptEditorScreen(
    appState: VocaAppState,
    scriptId: Long?,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val existingProject = remember(scriptId) {
        scriptId?.let { appState.getPresentation(it) }
    }

    var title by remember(existingProject) { mutableStateOf(existingProject?.title ?: "") }
    var description by remember(existingProject) { mutableStateOf(existingProject?.description ?: "") }
    val initialSeconds = existingProject?.targetDurationSec ?: 180
    var minutesInput by remember(existingProject) { mutableStateOf((initialSeconds / 60).toString()) }
    var secondsInput by remember(existingProject) { mutableStateOf((initialSeconds % 60).toString()) }
    var cueCards by remember(existingProject) {
        mutableStateOf(existingProject?.cueCards ?: emptyList())
    }

    var titleError by remember { mutableStateOf(false) }
    var durationError by remember { mutableStateOf(false) }

    var editingCard by remember { mutableStateOf<CueCardUi?>(null) }
    var showCardDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val screenTitle = if (existingProject == null) {
        stringResource(id = R.string.editor_title_new)
    } else {
        stringResource(id = R.string.editor_title_edit)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            VocaTopBar(
                title = screenTitle,
                onNavigateBack = onNavigateBack,
                actions = {
                    if (existingProject != null) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_delete),
                                contentDescription = stringResource(id = R.string.action_delete)
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                VocaSectionCard {
                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it
                            if (titleError && it.isNotBlank()) titleError = false
                        },
                        label = { Text(text = stringResource(id = R.string.editor_field_title)) },
                        placeholder = { Text(text = stringResource(id = R.string.editor_field_title_hint)) },
                        isError = titleError,
                        supportingText = if (titleError) {
                            { Text(text = stringResource(id = R.string.editor_error_title_empty)) }
                        } else {
                            null
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(text = stringResource(id = R.string.editor_field_description)) },
                        placeholder = { Text(text = stringResource(id = R.string.editor_field_description_hint)) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = stringResource(id = R.string.editor_label_target_duration),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = minutesInput,
                            onValueChange = { value ->
                                minutesInput = value.filter { it.isDigit() }.take(3)
                                durationError = false
                            },
                            label = { Text(text = stringResource(id = R.string.editor_field_minutes)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            isError = durationError,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = secondsInput,
                            onValueChange = { value ->
                                val filtered = value.filter { it.isDigit() }.take(2)
                                val numeric = filtered.toIntOrNull()
                                secondsInput = if (numeric != null && numeric > 59) "59" else filtered
                                durationError = false
                            },
                            label = { Text(text = stringResource(id = R.string.editor_field_seconds)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            isError = durationError,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (durationError) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(id = R.string.editor_error_duration_zero),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(id = R.string.editor_section_cue_cards),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    VocaOutlinedButton(
                        text = stringResource(id = R.string.editor_action_add_card),
                        iconRes = R.drawable.ic_add,
                        onClick = {
                            editingCard = null
                            showCardDialog = true
                        }
                    )
                }
            }

            if (cueCards.isEmpty()) {
                item {
                    VocaSectionCard(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = stringResource(id = R.string.editor_cue_cards_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = cueCards,
                    key = { index, card -> "${card.id}_$index" }
                ) { index, card ->
                    CueCardItem(
                        index = index,
                        total = cueCards.size,
                        card = card,
                        onMoveUp = {
                            if (index > 0) {
                                val mutable = cueCards.toMutableList()
                                val item = mutable.removeAt(index)
                                mutable.add(index - 1, item)
                                cueCards = mutable.mapIndexed { i, c -> c.copy(orderIndex = i) }
                            }
                        },
                        onMoveDown = {
                            if (index < cueCards.lastIndex) {
                                val mutable = cueCards.toMutableList()
                                val item = mutable.removeAt(index)
                                mutable.add(index + 1, item)
                                cueCards = mutable.mapIndexed { i, c -> c.copy(orderIndex = i) }
                            }
                        },
                        onEdit = {
                            editingCard = card
                            showCardDialog = true
                        },
                        onDelete = {
                            cueCards = cueCards
                                .filterIndexed { i, _ -> i != index }
                                .mapIndexed { i, c -> c.copy(orderIndex = i) }
                        }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                VocaPrimaryButton(
                    text = stringResource(id = R.string.action_save),
                    onClick = {
                        val minVal = minutesInput.toIntOrNull() ?: 0
                        val secVal = secondsInput.toIntOrNull() ?: 0
                        val totalSec = (minVal * 60) + secVal
                        titleError = title.isBlank()
                        durationError = totalSec <= 0
                        if (!titleError && !durationError) {
                            appState.savePresentation(
                                existingId = existingProject?.id,
                                title = title,
                                description = description,
                                targetDurationSec = totalSec,
                                cueCards = cueCards
                            )
                            onNavigateBack()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showCardDialog) {
        CueCardEditDialog(
            initialCard = editingCard,
            onDismiss = { showCardDialog = false },
            onSave = { heading, body ->
                val target = editingCard
                cueCards = if (target == null) {
                    val tempId = -(System.currentTimeMillis())
                    cueCards + CueCardUi(
                        id = tempId,
                        orderIndex = cueCards.size,
                        heading = heading,
                        bodyText = body
                    )
                } else {
                    cueCards.map {
                        if (it == target) {
                            it.copy(heading = heading, bodyText = body)
                        } else {
                            it
                        }
                    }
                }
                showCardDialog = false
            }
        )
    }

    if (showDeleteConfirm && existingProject != null) {
        val relatedCount = appState.getSessionCountForPresentation(existingProject.id)
        val message = if (relatedCount > 0) {
            stringResource(
                id = R.string.home_delete_message_with_sessions,
                existingProject.title,
                relatedCount
            )
        } else {
            stringResource(id = R.string.home_delete_message_plain, existingProject.title)
        }
        VocaConfirmDialog(
            title = stringResource(id = R.string.home_delete_title),
            message = message,
            confirmLabel = stringResource(id = R.string.action_delete),
            isDestructive = true,
            onConfirm = {
                appState.deletePresentation(existingProject.id)
                showDeleteConfirm = false
                onNavigateBack()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun CueCardItem(
    index: Int,
    total: Int,
    card: CueCardUi,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    VocaSectionCard(onClick = onEdit) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${index + 1}. ${card.heading}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (card.bodyText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = card.bodyText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onMoveUp,
                enabled = index > 0,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_arrow_up),
                    contentDescription = stringResource(id = R.string.editor_card_move_up)
                )
            }
            IconButton(
                onClick = onMoveDown,
                enabled = index < total - 1,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_arrow_down),
                    contentDescription = stringResource(id = R.string.editor_card_move_down)
                )
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_edit),
                    contentDescription = stringResource(id = R.string.action_edit)
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_delete),
                    contentDescription = stringResource(id = R.string.action_delete)
                )
            }
        }
    }
}

@Composable
private fun CueCardEditDialog(
    initialCard: CueCardUi?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var heading by remember(initialCard) { mutableStateOf(initialCard?.heading ?: "") }
    var body by remember(initialCard) { mutableStateOf(initialCard?.bodyText ?: "") }
    var hasError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialCard == null) {
                    stringResource(id = R.string.editor_dialog_new_card)
                } else {
                    stringResource(id = R.string.editor_dialog_edit_card)
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = heading,
                    onValueChange = {
                        heading = it
                        hasError = false
                    },
                    label = { Text(text = stringResource(id = R.string.editor_card_heading)) },
                    placeholder = { Text(text = stringResource(id = R.string.editor_card_heading_hint)) },
                    singleLine = true,
                    isError = hasError,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = {
                        body = it
                        hasError = false
                    },
                    label = { Text(text = stringResource(id = R.string.editor_card_body)) },
                    placeholder = { Text(text = stringResource(id = R.string.editor_card_body_hint)) },
                    minLines = 3,
                    maxLines = 5,
                    isError = hasError,
                    modifier = Modifier.fillMaxWidth()
                )
                if (hasError) {
                    Text(
                        text = stringResource(id = R.string.editor_card_error_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (heading.isBlank() && body.isBlank()) {
                        hasError = true
                    } else {
                        onSave(heading.trim(), body.trim())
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
