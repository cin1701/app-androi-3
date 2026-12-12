package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R

const val VOICE_WAVEFORM_BAR_COUNT = 32

@Stable
class VoiceInputController internal constructor(
    isListeningState: Boolean = false,
    rmsLevelState: Float = 0f,
    waveformSamplesState: List<Float> = List(VOICE_WAVEFORM_BAR_COUNT) { 0.12f },
    errorMessageState: String? = null,
    private val onToggle: () -> Unit,
    private val onStop: () -> Unit,
    private val onClearError: () -> Unit
) {
    var isListening by mutableStateOf(isListeningState)
        internal set
    var rmsLevel by mutableFloatStateOf(rmsLevelState)
        internal set
    var waveformSamples by mutableStateOf(waveformSamplesState)
        internal set
    var errorMessage by mutableStateOf(errorMessageState)
        internal set

    fun toggleListening() = onToggle()
    fun stopListening() = onStop()
    fun clearError() = onClearError()
}

@Composable
fun rememberVoiceInputController(
    onPartialTranscript: (String) -> Unit,
    onFinalTranscript: (String) -> Unit
): VoiceInputController {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnPartial by rememberUpdatedState(onPartialTranscript)
    val currentOnFinal by rememberUpdatedState(onFinalTranscript)

    var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var userCancelled by remember { mutableStateOf(false) }

    lateinit var controller: VoiceInputController

    fun buildSpeechIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "vi-VN")
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        putExtra(RecognizerIntent.EXTRA_PROMPT, context.getString(R.string.voice_input_prompt))
    }

    fun startInAppRecognizer() {
        userCancelled = false
        controller.errorMessage = null
        controller.rmsLevel = 0f
        controller.waveformSamples = List(VOICE_WAVEFORM_BAR_COUNT) { 0.12f }

        val recognizer = speechRecognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also { created ->
            created.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    controller.isListening = true
                    controller.errorMessage = null
                    controller.waveformSamples = List(VOICE_WAVEFORM_BAR_COUNT) { 0.14f }
                }

                override fun onBeginningOfSpeech() {
                    controller.isListening = true
                }

                override fun onRmsChanged(rmsdB: Float) {
                    // Typical rmsdB range is roughly -2f..10f
                    val normalized = ((rmsdB + 2f) / 11f).coerceIn(0.08f, 1f)
                    controller.rmsLevel = normalized
                    controller.waveformSamples = (controller.waveformSamples.drop(1) + normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    controller.rmsLevel = 0f
                }

                override fun onError(error: Int) {
                    controller.isListening = false
                    controller.rmsLevel = 0f
                    if (userCancelled && error == SpeechRecognizer.ERROR_CLIENT) {
                        userCancelled = false
                        return
                    }
                    userCancelled = false
                    controller.errorMessage = mapSpeechError(context, error)
                }

                override fun onResults(results: Bundle?) {
                    controller.isListening = false
                    controller.rmsLevel = 0f
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    if (best.isNotEmpty()) {
                        currentOnFinal(best)
                    } else {
                        controller.errorMessage = "Không nghe rõ giọng nói. Vui lòng thử lại."
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotEmpty()) {
                        currentOnPartial(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            speechRecognizer = created
        }

        try {
            controller.isListening = true
            recognizer.startListening(buildSpeechIntent())
        } catch (_: SecurityException) {
            controller.isListening = false
            controller.errorMessage = context.getString(R.string.voice_input_permission_denied)
        } catch (_: Exception) {
            controller.isListening = false
            controller.errorMessage = context.getString(R.string.voice_input_unavailable)
        }
    }

    val fallbackSpeechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        controller.isListening = false
        if (result.resultCode == Activity.RESULT_OK) {
            val best = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (best.isNotEmpty()) {
                currentOnFinal(best)
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startInAppRecognizer()
        } else {
            controller.isListening = false
            controller.errorMessage = context.getString(R.string.voice_input_permission_denied)
        }
    }

    controller = remember {
        VoiceInputController(
            onToggle = {
                if (controller.isListening) {
                    userCancelled = false
                    controller.isListening = false
                    controller.rmsLevel = 0f
                    runCatching { speechRecognizer?.stopListening() }
                } else {
                    controller.errorMessage = null
                    if (SpeechRecognizer.isRecognitionAvailable(context)) {
                        val hasAudioPermission = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasAudioPermission) {
                            startInAppRecognizer()
                        } else {
                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    } else {
                        try {
                            fallbackSpeechLauncher.launch(buildSpeechIntent())
                        } catch (_: ActivityNotFoundException) {
                            controller.errorMessage = context.getString(R.string.voice_input_unavailable)
                        }
                    }
                }
            },
            onStop = {
                if (controller.isListening) {
                    userCancelled = true
                    controller.isListening = false
                    controller.rmsLevel = 0f
                    runCatching { speechRecognizer?.cancel() }
                }
            },
            onClearError = {
                controller.errorMessage = null
            }
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && controller.isListening) {
                controller.stopListening()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
        }
    }

    return controller
}

private fun mapSpeechError(context: android.content.Context, error: Int): String = when (error) {
    SpeechRecognizer.ERROR_AUDIO -> "Không thể thu âm từ Micro."
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> context.getString(R.string.voice_input_permission_denied)
    SpeechRecognizer.ERROR_NETWORK,
    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Cần kết nối mạng để nhận diện giọng nói."
    SpeechRecognizer.ERROR_NO_MATCH,
    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Không nghe rõ giọng nói. Vui lòng thử nói lại."
    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Micro đang bận, vui lòng thử lại sau giây lát."
    SpeechRecognizer.ERROR_SERVER -> "Dịch vụ nhận diện giọng nói tạm thời gián đoạn."
    else -> "Không thể nhận diện giọng nói lúc này."
}
