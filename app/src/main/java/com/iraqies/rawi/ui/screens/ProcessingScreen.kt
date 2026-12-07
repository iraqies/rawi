package com.iraqies.rawi.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.iraqies.rawi.AppContainer
import com.iraqies.rawi.ui.components.GlowBackground
import com.iraqies.rawi.ui.components.PulsingRings
import com.iraqies.rawi.work.TranscriptionWorker
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.util.UUID

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProcessingScreen(
    container: AppContainer,
    workId: UUID,
    onDone: (Long) -> Unit,
    onCancel: () -> Unit,
) {
    val viewModel: ProcessingViewModel = viewModel(
        factory = ProcessingViewModel.factory(container, workId),
        key = workId.toString(),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.detailId) { state.detailId?.let(onDone) }
    LaunchedEffect(state.cancelled) { if (state.cancelled) onCancel() }

    Box(Modifier.fillMaxSize()) {
        GlowBackground(Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(modifier = Modifier.size(220.dp), contentAlignment = Alignment.Center) {
                PulsingRings(modifier = Modifier.matchParentSize())
                Surface(
                    shape = RoundedCornerShape(40.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(116.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            Spacer(Modifier.height(28.dp))

            AnimatedContent(
                targetState = state.stage,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
                label = "stage",
            ) { stage ->
                Text(
                    stage,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(20.dp))

            if (state.error != null) {
                Text(
                    state.error!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))
                Button(onClick = onCancel) { Text("Go back") }
            } else {
                LinearWavyProgressIndicator(
                    progress = { state.progress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                val animatedPercent by animateIntAsState(state.progress, tween(400), label = "percent")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("$animatedPercent%", style = MaterialTheme.typography.labelLarge)
                    Text(
                        "Keep Rawi open for the best result",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(16.dp))
                AnimatedContent(
                    targetState = state.partial,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(90)) },
                    label = "partial",
                ) { partial ->
                    Text(
                        if (partial.isBlank()) " " else "“$partial”",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(28.dp))
                OutlinedButton(onClick = { viewModel.cancel() }) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Cancel")
                }
            }
        }
    }
}

data class ProcessingUiState(
    val progress: Int = 0,
    val stage: String = "Preparing…",
    val partial: String = "",
    val detailId: Long? = null,
    val error: String? = null,
    val cancelled: Boolean = false,
)

class ProcessingViewModel(
    private val workManager: WorkManager,
    private val workId: UUID,
) : ViewModel() {

    val state: StateFlow<ProcessingUiState> = workManager.getWorkInfoByIdFlow(workId)
        .map { it?.toUiState() ?: ProcessingUiState() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProcessingUiState())

    fun cancel() {
        workManager.cancelWorkById(workId)
    }

    companion object {
        fun factory(container: AppContainer, workId: UUID): ViewModelProvider.Factory = viewModelFactory {
            initializer { ProcessingViewModel(WorkManager.getInstance(container.context), workId) }
        }
    }
}

private fun WorkInfo.toUiState(): ProcessingUiState = when (state) {
    WorkInfo.State.SUCCEEDED -> ProcessingUiState(
        progress = 100,
        stage = "Done",
        detailId = outputData.getLong(TranscriptionWorker.KEY_ID, -1L).takeIf { it > 0 },
    )
    WorkInfo.State.FAILED -> ProcessingUiState(
        error = outputData.getString(TranscriptionWorker.KEY_ERROR) ?: "Transcription failed.",
    )
    WorkInfo.State.CANCELLED -> ProcessingUiState(cancelled = true)
    else -> ProcessingUiState(
        progress = progress.getInt(TranscriptionWorker.KEY_PROGRESS, 0),
        stage = progress.getString(TranscriptionWorker.KEY_STAGE) ?: "Preparing…",
        partial = progress.getString(TranscriptionWorker.KEY_PARTIAL).orEmpty(),
    )
}
