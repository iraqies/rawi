package com.iraqies.rawi.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.iraqies.rawi.AppContainer
import com.iraqies.rawi.data.SegmentEntity
import com.iraqies.rawi.data.TranscriptionRepository
import com.iraqies.rawi.data.TranscriptionWithSegments
import com.iraqies.rawi.data.TranslationState
import com.iraqies.rawi.ui.components.LanguageChip
import com.iraqies.rawi.util.buildExportText
import com.iraqies.rawi.util.formatDate
import com.iraqies.rawi.util.formatDuration
import com.iraqies.rawi.util.formatTimestamp
import com.iraqies.rawi.util.languageLabel
import com.iraqies.rawi.util.shareTranscription
import com.iraqies.rawi.work.TranslationWorker
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(container: AppContainer, id: Long, onBack: () -> Unit) {
    val viewModel: DetailViewModel = viewModel(factory = DetailViewModel.factory(container, id))
    val record by viewModel.record.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showDeleteDialog by remember { mutableStateOf(false) }
    var mode by rememberSaveable { mutableIntStateOf(2) } // 0 = original, 1 = translation, 2 = both

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Transcription", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { record?.let { shareTranscription(context, it, includeTranslation = mode != 0) } }, enabled = record != null) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share")
                    }
                    IconButton(
                        onClick = {
                            record?.let {
                                clipboard.setText(AnnotatedString(buildExportText(it, includeTranslation = mode != 0)))
                                scope.launch { snackbar.showSnackbar("Copied to clipboard") }
                            }
                        },
                        enabled = record != null,
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy")
                    }
                    IconButton(onClick = { showDeleteDialog = true }, enabled = record != null) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val current = record
        if (current == null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { DetailHeader(current) }
                item { TranslationBanner(current, onTranslate = { viewModel.enqueueTranslation() }) }
                item {
                    ModeSelector(mode = mode, onChange = { mode = it })
                }
                items(current.segments, key = { it.id }) { segment ->
                    SegmentCard(segment = segment, mode = mode, modifier = Modifier.animateItem())
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete this transcription?") },
            text = { Text("The transcript and its translation will be removed from this phone.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    viewModel.delete()
                    onBack()
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailHeader(record: TranscriptionWithSegments) {
    val transcription = record.transcription
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            transcription.title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LanguageChip(transcription.sourceLanguage, transcription.targetLanguage)
            MetaChip(Icons.Rounded.Schedule, formatDuration(transcription.durationMs))
            MetaChip(Icons.Rounded.Translate, formatDate(transcription.createdAt))
        }
    }
}

@Composable
private fun MetaChip(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(12.dp))
            Text(text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun TranslationBanner(record: TranscriptionWithSegments, onTranslate: () -> Unit) {
    val transcription = record.transcription
    val state = runCatching { TranslationState.valueOf(transcription.translationState) }
        .getOrDefault(TranslationState.NONE)
    val containerColor = when (state) {
        TranslationState.FAILED -> MaterialTheme.colorScheme.errorContainer
        TranslationState.DONE -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when (state) {
        TranslationState.FAILED -> MaterialTheme.colorScheme.onErrorContainer
        TranslationState.DONE -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (state) {
                TranslationState.IN_PROGRESS -> CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = contentColor,
                )
                TranslationState.DONE -> Icon(Icons.Rounded.CheckCircle, null, Modifier.size(18.dp))
                TranslationState.FAILED -> Icon(Icons.Rounded.ErrorOutline, null, Modifier.size(18.dp))
                TranslationState.NONE -> Icon(Icons.Rounded.Translate, null, Modifier.size(18.dp))
            }
            Text(
                text = when (state) {
                    TranslationState.IN_PROGRESS -> "Translating to ${languageLabel(transcription.targetLanguage)}…"
                    TranslationState.DONE -> "Translated to ${languageLabel(transcription.targetLanguage)}"
                    TranslationState.FAILED -> "Translation failed"
                    TranslationState.NONE -> "Translate to ${languageLabel(transcription.targetLanguage)}?"
                },
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (state == TranslationState.NONE || state == TranslationState.FAILED) {
                TextButton(onClick = onTranslate) {
                    Text(if (state == TranslationState.FAILED) "Retry" else "Translate")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModeSelector(mode: Int, onChange: (Int) -> Unit) {
    val labels = listOf("Original", "Translation", "Both")
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        labels.forEachIndexed { index, label ->
            SegmentedButton(
                selected = mode == index,
                onClick = { onChange(index) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = labels.size),
            ) {
                Text(label, maxLines = 1)
            }
        }
    }
}

@Composable
private fun SegmentCard(segment: SegmentEntity, mode: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(
                        formatTimestamp(segment.startMs),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Text(
                    "→ ${formatTimestamp(segment.endMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (mode != 1) {
                Text(segment.text, style = MaterialTheme.typography.bodyLarge)
            }
            if (mode != 0) {
                val translation = segment.translation
                if (!translation.isNullOrBlank()) {
                    Text(
                        translation,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.Medium,
                    )
                } else if (mode == 1) {
                    Text(
                        "Translation pending…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

class DetailViewModel(
    private val repository: TranscriptionRepository,
    private val context: android.content.Context,
    private val id: Long,
) : ViewModel() {

    val record: StateFlow<TranscriptionWithSegments?> = repository.observe(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun delete() {
        viewModelScope.launch { repository.delete(id) }
    }

    fun enqueueTranslation() {
        TranslationWorker.enqueue(context, id)
    }

    companion object {
        fun factory(container: AppContainer, id: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer { DetailViewModel(container.repository, container.context, id) }
        }
    }
}
