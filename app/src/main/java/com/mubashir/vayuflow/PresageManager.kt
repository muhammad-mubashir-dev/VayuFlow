package com.mubashir.vayuflow

import android.content.Context
import androidx.camera.view.PreviewView
import androidx.lifecycle.Observer
import com.presagetech.smartspectra.CameraSelection
import com.presagetech.smartspectra.ProcessingStatus
import com.presagetech.smartspectra.SmartSpectraConfig
import com.presagetech.smartspectra.SmartSpectraError
import com.presagetech.smartspectra.SmartSpectraSdk
import com.presagetech.smartspectra.ValidationStatus
import com.presagetech.smartspectra.proto.MetricsProto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class VitalsUiState(
    val status: String = "Idle",
    val validationHint: String = "Position face and upper chest in frame",
    val validationCodeName: String = "OK",
    val pulseBpm: Float? = null,
    val breathingRate: Float? = null,
    val hrvRmssd: Float? = null,
    val latestChestWave: Float = 0f,
    val isBlinkDetected: Boolean = false,
    val blinkCount: Int = 0,
    val errorMessage: String? = null,
)

class PresageManager {
    private val sdk = SmartSpectraSdk.shared

    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var metricsCollectorJob: Job? = null

    private val _uiState = MutableStateFlow(VitalsUiState())
    val uiState: StateFlow<VitalsUiState> = _uiState.asStateFlow()

    private var lastCardioTimestamp = 0L
    private var lastBreathingTimestamp = 0L
    private var lastBlinkTimestamp = 0L

    private val processingStatusObserver = Observer<ProcessingStatus> { status ->
        _uiState.value = _uiState.value.copy(status = status.name)
    }

    private val validationStatusObserver = Observer<ValidationStatus?> { validation ->
        _uiState.value = _uiState.value.copy(
            validationHint = validation?.hint ?: "Position face and upper chest in frame",
            validationCodeName = validation?.code?.name ?: "OK",
        )
    }

    private val errorObserver = Observer<SmartSpectraError?> { err ->
        err?.let {
            _uiState.value = _uiState.value.copy(errorMessage = it.message)
        }
    }

    init {
        sdk.config.enableTelemetry = false
    }

    fun start(context: Context, previewView: PreviewView?) {
        SmartSpectraSdk.initialize(context)

        sdk.config.apiKey = BuildConfig.PRESAGE_API_KEY
        sdk.config.imageOutputEnabled = false
        sdk.config.requestedMetrics =
            SmartSpectraConfig.breathingMetrics +
                    SmartSpectraConfig.cardioMetrics +
                    SmartSpectraConfig.faceMetrics
        sdk.useCamera(CameraSelection.Front)
        previewView?.let {
            sdk.config.previewSurfaceProvider = it.surfaceProvider
        }

        sdk.processingStatus.observeForever(processingStatusObserver)
        sdk.validationStatus.observeForever(validationStatusObserver)
        sdk.error.observeForever(errorObserver)

        metricsCollectorJob?.cancel()
        metricsCollectorJob = scope.launch {
            sdk.metricsFlow.collect { metrics ->
                processMetrics(metrics)
            }
        }

        scope.launch {
            sdk.start()
        }
    }

    private fun processMetrics(metrics: MetricsProto.Metrics) {
        if (metrics.hasCardio()) {
            val cardio = metrics.cardio
            val latestPulse = cardio.pulseRateList.lastOrNull()
            val latestHrv = cardio.hrvList.lastOrNull()

            if (latestPulse != null && latestPulse.timestamp > lastCardioTimestamp) {
                lastCardioTimestamp = latestPulse.timestamp
                _uiState.value = _uiState.value.copy(
                    pulseBpm = latestPulse.value,
                    hrvRmssd = latestHrv?.rmssd?.toFloat(),
                )
            }
        }

        if (metrics.hasBreathing()) {
            val breathing = metrics.breathing
            val latestBreath = breathing.rateList.lastOrNull()
            val latestWave = breathing.upperTraceList.lastOrNull()

            if (latestBreath != null && latestBreath.timestamp > lastBreathingTimestamp) {
                lastBreathingTimestamp = latestBreath.timestamp
                _uiState.value = _uiState.value.copy(
                    breathingRate = latestBreath.value,
                    latestChestWave = latestWave?.value ?: 0f,
                )
            }
        }

        if (metrics.hasFace()) {
            val face = metrics.face
            val latestBlink = face.blinkingList.lastOrNull()
            if (latestBlink != null && latestBlink.detected && latestBlink.timestamp > lastBlinkTimestamp) {
                lastBlinkTimestamp = latestBlink.timestamp
                _uiState.value = _uiState.value.copy(
                    isBlinkDetected = true,
                    blinkCount = _uiState.value.blinkCount + 1,
                )
            }
        }
    }

    fun stop() {
        sdk.processingStatus.removeObserver(processingStatusObserver)
        sdk.validationStatus.removeObserver(validationStatusObserver)
        sdk.error.removeObserver(errorObserver)
        metricsCollectorJob?.cancel()

        scope.launch {
            sdk.stop()
            _uiState.value = _uiState.value.copy(status = "Stopped")
        }
    }
}
