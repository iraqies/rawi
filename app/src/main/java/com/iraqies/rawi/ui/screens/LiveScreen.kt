package com.iraqies.rawi.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.iraqies.rawi.AppContainer
import com.iraqies.rawi.audio.LiveEvent
import com.iraqies.rawi.audio.LiveTranscriber
import com.iraqies.rawi.audio.Segment
import com.iraqies.rawi.audio.SegmentMerger
import com.iraqies.rawi.audio.Utterance
import com.iraqies.rawi.audio.VoskEngine
import com.iraqies.rawi.data.SettingsRepository
import com.iraqies.rawi.data.TranscriptionRepository
import com.iraqies.rawi.ui.components.GlowBackground
import com.iraqies.rawi.ui.components.LiveWaveform
import com.iraqies.rawi.util.formatDate
import com.iraqies.rawi.util.formatTimestamp
import com.iraqies.rawi.work.TranslationWorker
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Composable
fun LiveScreen(
    container: AppContainer,
    onSaved: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val viewModel: LiveViewModel = viewModel(factory = LiveViewModel.factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.start() else viewModel.onPermissionDenied()
    }

    fun startWithPermission() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) viewModel.start() else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    LaunchedEffect(state.savedId) { state.savedId?.let(onSaved) }

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    Box(Modifier.fillMaxSize()) {
        GlowBackground(Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 20.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
                Spacer(Modifier.weight(1f))
                if (state.phase == LivePhase.RECORDING) RecordingBadge()
                Spacer(Modifier.weight(1f))
                Text(
                    formatTimestamp(state.elapsedMs),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                LiveWaveform(
                    level = if (state.phase == LivePhase.RECORDING) state.amplitude else 0f,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.height(16.dp))

            LiveTranscript(
                finalized = state.finalized,
                partial = state.partial,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )

            val error = state.error
            if (error != null) {
                Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (state.phase) {
                    LivePhase.IDLE -> {
                        Text(
                            if (state.finalized.isEmpty()) "Tap to start listening" else "Tap to listen again",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        RecordButton(recording = false, onClick = { startWithPermission() })
                    }
                    LivePhase.RECORDING -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(36.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RoundAction(Icons.Rounded.DeleteOutline, "Discard") { viewModel.stop(save = false) }
                            RecordButton(recording = true, onClick = { viewModel.stop(save = true) })
                            RoundAction(Icons.Rounded.Check, "Save") { viewModel.stop(save = true) }
                        }
                    }
                    LivePhase.SAVING -> {
                        CircularProgressIndicator()
                        Text("Saving…", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordingBadge() {
    val transition = rememberInfiniteTransition(label = "rec")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "recAlpha",
    )
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .graphicsLayer { this.alpha = alpha }
                    .background(MaterialTheme.colorScheme.error, CircleShape)
            )
            Text("REC", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun RoundAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
        ) {
            Icon(icon, contentDescription = label)
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RecordButton(recording: Boolean, onClick: () -> Unit) {
    val innerSize by animateDpAsState(
        targetValue = if (recording) 26.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "innerSize",
    )
    val innerCorner by animateDpAsState(
        targetValue = if (recording) 8.dp else 24.dp,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "innerCorner",
    )
    val transition = rememberInfiniteTransition(label = "recPulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Restart),
        label = "pulse",
    )

    Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
        if (recording) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(
                    color = Color(0xFFBA1A1A).copy(alpha = (1f - pulse) * 0.30f),
                    radius = size.minDimension / 2f * (0.55f + 0.45f * pulse),
                )
            }
        }
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(if (recording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(targetState = recording, animationSpec = tween(200), label = "recordInner") { isRecording ->
                if (isRecording) {
                    Box(
                        Modifier
                            .size(innerSize)
                            .clip(RoundedCornerShape(innerCorner))
                            .background(Color.White),
                    )
                } else {
                    Icon(
                        Icons.Rounded.Mic,
                        contentDescription = "Start recording",
                        modifier = Modifier.size(34.dp),
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveTranscript(
    finalized: List<Utterance>,
    partial: String,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val itemCount = finalized.size + if (partial.isNotBlank()) 1 else 0
    LaunchedEffect(itemCount, partial.length) {
        if (itemCount > 0) listState.animateScrollToItem(itemCount - 1)
    }
    LazyColumn(
        state = listState,
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(finalized) { _, utterance ->
            Text(
                utterance.text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (partial.isNotBlank()) {
            item(key = "partial") { StreamingWords(partial) }
        }
        if (finalized.isEmpty() && partial.isBlank()) {
            item {
                Text(
                    "Speak into your microphone - French is recognized live, and the Arabic translation is prepared when you save.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StreamingWords(text: String) {
    val words = text.split(' ').filter { it.isNotBlank() }
    val caret = rememberInfiniteTransition(label = "caret")
    val caretAlpha by caret.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(480), RepeatMode.Reverse),
        label = "caretAlpha",
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        words.forEachIndexed { index, word ->
            key(index) {
                var shown by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { shown = true }
                val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(200), label = "wordAlpha")
                val offset by animateFloatAsState(
                    if (shown) 0f else 10f,
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "wordOffset",
                )
                Text(
                    word,
                    modifier = Modifier.graphicsLayer {
                        this.alpha = alpha
                        translationY = offset
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Box(
            Modifier
                .padding(top = 6.dp)
                .size(width = 3.dp, height = 18.dp)
                .graphicsLayer { alpha = caretAlpha }
                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
        )
    }
}

enum class LivePhase { IDLE, RECORDING, SAVING }

data class LiveUiState(
    val phase: LivePhase = LivePhase.IDLE,
    val partial: String = "",
    val finalized: List<Utterance> = emptyList(),
    val amplitude: Float = 0f,
    val elapsedMs: Long = 0,
    val error: String? = null,
    val savedId: Long? = null,
)

class LiveViewModel(
    private val vosk: VoskEngine,
    private val repository: TranscriptionRepository,
    settings: SettingsRepository,
    private val context: Context,
) : ViewModel() {

    private val _state = MutableStateFlow(LiveUiState())
    val state: StateFlow<LiveUiState> = _state.asStateFlow()

    private val utterances = mutableListOf<Utterance>()
    private var transcriber: LiveTranscriber? = null
    private var collectJob: Job? = null
    private var timerJob: Job? = null
    private var saveRequested = true

    private val targetLanguage: StateFlow<String> = settings.settings
        .map { it.targetLanguage }
        .stateIn(viewModelScope, SharingStarted.Eagerly, "ar")

    fun start() {
        if (collectJob?.isActive == true) return
        val engine = LiveTranscriber(vosk)
        transcriber = engine
        utterances.clear()
        saveRequested = true
        _state.value = LiveUiState(phase = LivePhase.RECORDING)

        collectJob = viewModelScope.launch {
            engine.events().collect { event ->
                when (event) {
                    is LiveEvent.Started -> Unit
                    is LiveEvent.Partial -> _state.update { it.copy(partial = event.text) }
                    is LiveEvent.Final -> {
                        utterances += event.utterance
                        _state.update { it.copy(finalized = utterances.toList(), partial = "") }
                    }
                    is LiveEvent.Amplitude -> _state.update { it.copy(amplitude = event.level) }
                    is LiveEvent.Failure -> _state.update { it.copy(error = event.message, phase = LivePhase.IDLE) }
                }
            }
            if (saveRequested) save() else _state.update { it.copy(phase = LivePhase.IDLE) }
        }

        timerJob = viewModelScope.launch {
            val started = SystemClock.elapsedRealtime()
            while (true) {
                _state.update { it.copy(elapsedMs = SystemClock.elapsedRealtime() - started) }
                delay(97)
            }
        }
    }

    fun stop(save: Boolean) {
        if (_state.value.phase != LivePhase.RECORDING) return
        saveRequested = save
        timerJob?.cancel()
        transcriber?.requestStop()
    }

    fun onPermissionDenied() {
        _state.update { it.copy(error = "Microphone permission is required to record live.") }
    }

    private suspend fun save() {
        _state.update { it.copy(phase = LivePhase.SAVING) }
        val merger = SegmentMerger()
        val segments = mutableListOf<Segment>()
        utterances.toList().forEach { merger.add(it)?.let(segments::add) }
        merger.flush()?.let(segments::add)

        if (segments.isEmpty()) {
            _state.update { it.copy(phase = LivePhase.IDLE, error = "Nothing was captured - try again.") }
            return
        }

        val id = repository.saveTranscription(
            title = "Live · ${formatDate(System.currentTimeMillis())}",
            sourceUri = null,
            sourceName = null,
            durationMs = utterances.lastOrNull()?.endMs ?: _state.value.elapsedMs,
            targetLanguage = targetLanguage.value,
            segments = segments,
        )
        TranslationWorker.enqueue(context, id)
        _state.update { it.copy(phase = LivePhase.IDLE, savedId = id) }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                LiveViewModel(container.vosk, container.repository, container.settings, container.context)
            }
        }
    }
}
