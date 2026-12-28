package com.example.ui.scanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.detection.MlKitObjectDetector
import com.example.detection.ObjectTracker
import com.example.history.ScanHistoryRepository
import com.example.models.AnalysisPhase
import com.example.models.AppSettings
import com.example.models.CurrencyOption
import com.example.models.DetectedObjectUiModel
import com.example.models.NormalizedRect
import com.example.models.ScanMode
import com.example.models.ScannerBannerState
import com.example.pricing.PriceDiscoveryEngine
import com.example.recognition.GeminiVisionRecognizer
import com.example.settings.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

private const val TAG = "ScannerViewModel"
private const val AUTO_AI_COOLDOWN_MS = 2_800L

data class ScannerUiState(
    val detectedObjects: List<DetectedObjectUiModel> = emptyList(),
    val selectedObject: DetectedObjectUiModel? = null,
    val bannerState: ScannerBannerState = ScannerBannerState.Idle,
    val isPaused: Boolean = false,
    val isDeepScanning: Boolean = false,
    val torchEnabled: Boolean = false,
    val torchAvailable: Boolean = true,
    val showScanModeBar: Boolean = false,
    val frozenFrameBitmap: Bitmap? = null,
    val errorBanner: String? = null,
    val manualSearchLoading: Boolean = false,
    val manualSearchError: String? = null
)

class ScannerViewModel(
    private val mlKitDetector: MlKitObjectDetector,
    private val objectTracker: ObjectTracker,
    private val geminiRecognizer: GeminiVisionRecognizer,
    private val priceEngine: PriceDiscoveryEngine,
    private val historyRepository: ScanHistoryRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings()
    )

    private val _uiState = MutableStateFlow(ScannerUiState())
    val uiState: StateFlow<ScannerUiState> = _uiState.asStateFlow()

    private val latestFrameRef = AtomicReference<Bitmap?>(null)
    private val localDetectionRunning = AtomicBoolean(false)
    private val autoAiRunning = AtomicBoolean(false)
    private val lastAutoAiFinishedMs = AtomicLong(0L)
    private var deepScanJob: Job? = null

    fun onLiveCameraFrame(uprightBitmap: Bitmap) {
        val currentState = _uiState.value
        if (currentState.isPaused || currentState.frozenFrameBitmap != null) return

        // Keep latest frame safely for central Scan Frame button
        latestFrameRef.set(uprightBitmap)

        if (!localDetectionRunning.compareAndSet(false, true)) return

        viewModelScope.launch(Dispatchers.Default) {
            try {
                val rawDetections = mlKitDetector.detectInStreamFrame(uprightBitmap)
                val updated = objectTracker.updateFromLocalDetections(rawDetections, uprightBitmap)
                val filtered = filterByScanMode(updated, settings.value.scanMode)

                _uiState.update { state ->
                    val refreshedSelected = state.selectedObject?.let { sel ->
                        filtered.firstOrNull { it.id == sel.id } ?: sel
                    }
                    state.copy(
                        detectedObjects = filtered,
                        selectedObject = refreshedSelected,
                        bannerState = when {
                            state.isPaused -> ScannerBannerState.Paused
                            state.isDeepScanning -> ScannerBannerState.AnalyzingAi
                            filtered.isNotEmpty() -> ScannerBannerState.Scanning(filtered.size)
                            else -> ScannerBannerState.Idle
                        }
                    )
                }

                // Trigger throttled auto-AI identification for newly stabilized objects
                if (settings.value.autoAiIdentification && !currentState.isDeepScanning) {
                    maybeRunAutoAiForNextObject()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Stream ML Kit detection error", e)
            } finally {
                localDetectionRunning.set(false)
            }
        }
    }

    private fun maybeRunAutoAiForNextObject() {
        val now = System.currentTimeMillis()
        if ((now - lastAutoAiFinishedMs.get()) < AUTO_AI_COOLDOWN_MS) return
        if (!autoAiRunning.compareAndSet(false, true)) return

        val candidate = objectTracker.pickNextCandidateForAi(now)
        if (candidate == null) {
            autoAiRunning.set(false)
            return
        }

        val crop = candidate.cropBitmap
        if (crop == null) {
            autoAiRunning.set(false)
            return
        }

        viewModelScope.launch {
            try {
                _uiState.update { it.copy(detectedObjects = filterByScanMode(objectTracker.currentObjects(), settings.value.scanMode)) }
                analyzeSingleObjectCrop(candidate, crop)
            } finally {
                lastAutoAiFinishedMs.set(System.currentTimeMillis())
                autoAiRunning.set(false)
            }
        }
    }

    private suspend fun analyzeSingleObjectCrop(
        target: DetectedObjectUiModel,
        crop: Bitmap,
        forcePriceRefresh: Boolean = false
    ) {
        val activeSettings = settings.value
        try {
            val valuation = geminiRecognizer.identifyCroppedObject(
                cropBitmap = crop,
                localHintLabel = target.identification.name,
                scanMode = activeSettings.scanMode,
                currency = activeSettings.currency
            )
            val priceResult = priceEngine.discoverPrice(
                valuation = valuation,
                currency = activeSettings.currency,
                customProxyUrl = activeSettings.shoppingProxyUrl,
                forceRefresh = forcePriceRefresh
            )
            val (historyId, cropPath) = historyRepository.recordScan(
                identification = valuation.identification,
                priceResult = priceResult,
                cropBitmap = crop,
                existingCropPath = target.cropImagePath,
                isSaved = target.isSaved
            )
            val updatedList = objectTracker.applyAiResult(
                trackingId = target.trackingId,
                identification = valuation.identification,
                priceResult = priceResult,
                cropImagePath = cropPath,
                historyId = historyId
            )
            val filtered = filterByScanMode(updatedList, activeSettings.scanMode)
            _uiState.update { state ->
                val updatedSelected = if (state.selectedObject?.id == target.id) {
                    updatedList.firstOrNull { it.id == target.id } ?: state.selectedObject.copy(
                        identification = valuation.identification,
                        priceResult = priceResult,
                        phase = AnalysisPhase.PRICED,
                        cropImagePath = cropPath,
                        historyId = historyId,
                        errorMessage = null
                    )
                } else {
                    state.selectedObject
                }
                state.copy(
                    detectedObjects = filtered,
                    selectedObject = updatedSelected,
                    errorBanner = null
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Object identification timed out", e)
            handleSingleObjectError(target, "AI analysis timed out. Tap to retry.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Object identification failed", e)
            handleSingleObjectError(target, e.localizedMessage ?: "Unable to identify object.")
        }
    }

    private fun handleSingleObjectError(target: DetectedObjectUiModel, message: String) {
        val updated = objectTracker.applyError(target.trackingId, message)
        _uiState.update { state ->
            val updatedSelected = if (state.selectedObject?.id == target.id) {
                state.selectedObject.copy(phase = AnalysisPhase.ERROR, errorMessage = message)
            } else {
                state.selectedObject
            }
            state.copy(
                detectedObjects = updated,
                selectedObject = updatedSelected,
                errorBanner = message
            )
        }
    }

    /**
     * Captures the latest live camera frame and runs full-scene multi-object Gemini Vision + Price Discovery.
     */
    fun triggerDeepFrameScan() {
        val frame = _uiState.value.frozenFrameBitmap ?: latestFrameRef.get()
        if (frame == null) {
            _uiState.update { it.copy(errorBanner = "Waiting for camera frame… point at any object and tap scan.") }
            return
        }
        runFullFrameMultiObjectScan(frame, freezeFrame = false)
    }

    /**
     * Loads an image picked from the Android Photo Picker and runs full-scene multi-object analysis.
     */
    fun scanPhotoFromGallery(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDeepScanning = true,
                    bannerState = ScannerBannerState.AnalyzingAi,
                    errorBanner = null
                )
            }
            val bitmap = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to decode gallery image", e)
                    null
                }
            }
            if (bitmap == null) {
                _uiState.update {
                    it.copy(
                        isDeepScanning = false,
                        bannerState = ScannerBannerState.Error("Could not load selected photo"),
                        errorBanner = "Could not load selected photo."
                    )
                }
                return@launch
            }
            runFullFrameMultiObjectScan(bitmap, freezeFrame = true)
        }
    }

    private fun runFullFrameMultiObjectScan(frameBitmap: Bitmap, freezeFrame: Boolean) {
        deepScanJob?.cancel()
        deepScanJob = viewModelScope.launch {
            val activeSettings = settings.value
            _uiState.update {
                it.copy(
                    isDeepScanning = true,
                    frozenFrameBitmap = if (freezeFrame) frameBitmap else it.frozenFrameBitmap,
                    bannerState = ScannerBannerState.AnalyzingAi,
                    errorBanner = null
                )
            }
            try {
                val valuations = geminiRecognizer.analyzeFullFrameMultiObject(
                    frameBitmap = frameBitmap,
                    scanMode = activeSettings.scanMode,
                    currency = activeSettings.currency
                )

                if (valuations.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isDeepScanning = false,
                            bannerState = ScannerBannerState.Idle,
                            errorBanner = "No distinct objects recognized in frame. Try getting closer or adjusting lighting."
                        )
                    }
                    return@launch
                }

                val builtItems = valuations.mapIndexed { idx, valuation ->
                    val box = valuation.boundingBox ?: NormalizedRect(
                        left = (0.1f + (idx % 3) * 0.25f).coerceAtMost(0.65f),
                        top = (0.18f + (idx / 3) * 0.25f).coerceAtMost(0.65f),
                        right = (0.38f + (idx % 3) * 0.25f).coerceAtMost(0.92f),
                        bottom = (0.45f + (idx / 3) * 0.25f).coerceAtMost(0.88f)
                    )
                    val crop = ObjectTracker.cropSafe(frameBitmap, box)
                    val priceResult = priceEngine.discoverPrice(
                        valuation = valuation,
                        currency = activeSettings.currency,
                        customProxyUrl = activeSettings.shoppingProxyUrl,
                        forceRefresh = false
                    )
                    val (historyId, cropPath) = historyRepository.recordScan(
                        identification = valuation.identification,
                        priceResult = priceResult,
                        cropBitmap = crop,
                        isSaved = false
                    )
                    DetectedObjectUiModel(
                        trackingId = 90_000 + idx,
                        boundingBox = box,
                        identification = valuation.identification,
                        priceResult = priceResult,
                        phase = AnalysisPhase.PRICED,
                        cropBitmap = crop,
                        cropImagePath = cropPath,
                        isSaved = false,
                        historyId = historyId
                    )
                }

                val tracked = objectTracker.replaceWithFullFrameResults(builtItems)
                _uiState.update {
                    it.copy(
                        detectedObjects = tracked,
                        isDeepScanning = false,
                        bannerState = ScannerBannerState.Scanning(tracked.size),
                        errorBanner = null
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Full-frame Gemini scan timed out", e)
                _uiState.update {
                    it.copy(
                        isDeepScanning = false,
                        bannerState = ScannerBannerState.Error("Scan timed out"),
                        errorBanner = "AI scan timed out. Check connection and try again."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Full-frame Gemini scan failed", e)
                val msg = e.localizedMessage ?: "AI recognition failed."
                _uiState.update {
                    it.copy(
                        isDeepScanning = false,
                        bannerState = ScannerBannerState.Error(msg),
                        errorBanner = msg
                    )
                }
            }
        }
    }

    fun returnToLiveCamera() {
        objectTracker.clear()
        _uiState.update {
            it.copy(
                frozenFrameBitmap = null,
                detectedObjects = emptyList(),
                selectedObject = null,
                isPaused = false,
                bannerState = ScannerBannerState.Idle,
                errorBanner = null
            )
        }
    }

    fun onObjectTapped(item: DetectedObjectUiModel) {
        _uiState.update { it.copy(selectedObject = item) }
        if ((item.phase == AnalysisPhase.DETECTED_LOCAL || item.phase == AnalysisPhase.ERROR) &&
            item.cropBitmap != null
        ) {
            val marked = objectTracker.markAnalyzing(item.trackingId)
            _uiState.update {
                it.copy(
                    detectedObjects = marked,
                    selectedObject = item.copy(phase = AnalysisPhase.ANALYZING_AI, errorMessage = null)
                )
            }
            viewModelScope.launch {
                analyzeSingleObjectCrop(item, item.cropBitmap, forcePriceRefresh = false)
            }
        }
    }

    fun dismissSelectedObject() {
        _uiState.update { it.copy(selectedObject = null) }
    }

    fun refreshSelectedObjectPrice() {
        val current = _uiState.value.selectedObject ?: return
        val crop = current.cropBitmap
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedObject = current.copy(phase = AnalysisPhase.ANALYZING_AI, errorMessage = null)
                )
            }
            if (crop != null) {
                analyzeSingleObjectCrop(current, crop, forcePriceRefresh = true)
            } else {
                // Re-query by object name/brand/model
                val query = priceEngine.buildQueryKey(current.identification)
                try {
                    val activeSettings = settings.value
                    val (updatedId, updatedPrice) = priceEngine.searchManualProduct(
                        query = query,
                        currency = activeSettings.currency,
                        customProxyUrl = activeSettings.shoppingProxyUrl
                    )
                    _uiState.update { state ->
                        state.copy(
                            selectedObject = current.copy(
                                identification = updatedId,
                                priceResult = updatedPrice,
                                phase = AnalysisPhase.PRICED,
                                errorMessage = null
                            )
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Price refresh failed", e)
                    _uiState.update { state ->
                        state.copy(
                            selectedObject = current.copy(
                                phase = AnalysisPhase.PRICED,
                                errorMessage = e.localizedMessage ?: "Could not refresh price."
                            )
                        )
                    }
                }
            }
        }
    }

    fun toggleSaveSelectedObject() {
        val current = _uiState.value.selectedObject ?: return
        val newSaved = !current.isSaved
        viewModelScope.launch {
            val historyId = current.historyId
            if (historyId != null) {
                historyRepository.setSaved(historyId, newSaved)
            } else if (current.priceResult != null) {
                val (newId, path) = historyRepository.recordScan(
                    identification = current.identification,
                    priceResult = current.priceResult,
                    cropBitmap = current.cropBitmap,
                    existingCropPath = current.cropImagePath,
                    isSaved = newSaved
                )
                val updated = current.copy(isSaved = newSaved, historyId = newId, cropImagePath = path)
                _uiState.update { it.copy(selectedObject = updated) }
                return@launch
            }
            val updatedList = objectTracker.updateSavedFlag(current.id, newSaved)
            _uiState.update {
                it.copy(
                    detectedObjects = updatedList,
                    selectedObject = current.copy(isSaved = newSaved)
                )
            }
        }
    }

    fun runManualSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(manualSearchLoading = true, manualSearchError = null) }
            try {
                val activeSettings = settings.value
                val (identification, priceResult) = priceEngine.searchManualProduct(
                    query = trimmed,
                    currency = activeSettings.currency,
                    customProxyUrl = activeSettings.shoppingProxyUrl
                )
                val (historyId, _) = historyRepository.recordScan(
                    identification = identification,
                    priceResult = priceResult,
                    cropBitmap = null,
                    isSaved = false
                )
                val model = DetectedObjectUiModel(
                    trackingId = historyId.toInt(),
                    boundingBox = NormalizedRect(0.1f, 0.1f, 0.9f, 0.9f),
                    identification = identification,
                    priceResult = priceResult,
                    phase = AnalysisPhase.PRICED,
                    isSaved = false,
                    historyId = historyId
                )
                _uiState.update {
                    it.copy(
                        manualSearchLoading = false,
                        manualSearchError = null,
                        selectedObject = model
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Manual search timed out", e)
                _uiState.update {
                    it.copy(
                        manualSearchLoading = false,
                        manualSearchError = "Search timed out. Please try again."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Manual search failed", e)
                _uiState.update {
                    it.copy(
                        manualSearchLoading = false,
                        manualSearchError = e.localizedMessage ?: "Search failed. Check your connection."
                    )
                }
            }
        }
    }

    fun clearManualSearchError() {
        _uiState.update { it.copy(manualSearchError = null) }
    }

    fun togglePauseResume() {
        _uiState.update { state ->
            val nextPaused = !state.isPaused
            state.copy(
                isPaused = nextPaused,
                bannerState = if (nextPaused) {
                    ScannerBannerState.Paused
                } else if (state.detectedObjects.isNotEmpty()) {
                    ScannerBannerState.Scanning(state.detectedObjects.size)
                } else {
                    ScannerBannerState.Idle
                }
            )
        }
    }

    fun toggleTorch() {
        _uiState.update { it.copy(torchEnabled = !it.torchEnabled) }
    }

    fun onTorchAvailabilityChanged(available: Boolean) {
        _uiState.update { it.copy(torchAvailable = available) }
    }

    fun toggleScanModeBar() {
        _uiState.update { it.copy(showScanModeBar = !it.showScanModeBar) }
    }

    fun selectScanMode(mode: ScanMode) {
        viewModelScope.launch {
            settingsRepository.setScanMode(mode)
        }
        _uiState.update {
            it.copy(
                detectedObjects = filterByScanMode(objectTracker.currentObjects(), mode),
                showScanModeBar = false
            )
        }
    }

    fun selectCurrency(currency: CurrencyOption) {
        viewModelScope.launch {
            settingsRepository.setCurrency(currency)
        }
    }

    fun onCameraError(message: String) {
        _uiState.update {
            it.copy(
                errorBanner = message,
                bannerState = ScannerBannerState.Error(message)
            )
        }
    }

    fun dismissErrorBanner() {
        _uiState.update { it.copy(errorBanner = null) }
    }

    private fun filterByScanMode(
        items: List<DetectedObjectUiModel>,
        mode: ScanMode
    ): List<DetectedObjectUiModel> {
        if (mode == ScanMode.EVERYTHING || mode == ScanMode.SHOPPING) return items
        return items.filter { item ->
            item.phase == AnalysisPhase.DETECTED_LOCAL ||
                item.phase == AnalysisPhase.ANALYZING_AI ||
                item.identification.category in mode.allowedCategories
        }
    }

    override fun onCleared() {
        super.onCleared()
        mlKitDetector.close()
    }

    class Factory(
        private val mlKitDetector: MlKitObjectDetector,
        private val objectTracker: ObjectTracker,
        private val geminiRecognizer: GeminiVisionRecognizer,
        private val priceEngine: PriceDiscoveryEngine,
        private val historyRepository: ScanHistoryRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ScannerViewModel(
                mlKitDetector = mlKitDetector,
                objectTracker = objectTracker,
                geminiRecognizer = geminiRecognizer,
                priceEngine = priceEngine,
                historyRepository = historyRepository,
                settingsRepository = settingsRepository
            ) as T
        }
    }
}
