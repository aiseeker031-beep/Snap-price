package com.example

import android.content.Context
import com.example.database.LocalCropStorage
import com.example.database.SnapPriceDatabase
import com.example.detection.MlKitObjectDetector
import com.example.detection.ObjectTracker
import com.example.history.ScanHistoryRepository
import com.example.network.NetworkModule
import com.example.pricing.PriceDiscoveryEngine
import com.example.recognition.GeminiVisionRecognizer
import com.example.settings.SettingsRepository
import com.example.ui.scanner.ScannerViewModel

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: SnapPriceDatabase by lazy { SnapPriceDatabase.getInstance(appContext) }
    val cropStorage: LocalCropStorage by lazy { LocalCropStorage(appContext) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(appContext) }
    val historyRepository: ScanHistoryRepository by lazy {
        ScanHistoryRepository(
            dao = database.scanHistoryDao(),
            cropStorage = cropStorage
        )
    }

    val geminiRecognizer: GeminiVisionRecognizer by lazy { GeminiVisionRecognizer() }
    val priceDiscoveryEngine: PriceDiscoveryEngine by lazy {
        PriceDiscoveryEngine(
            priceCacheDao = database.priceCacheDao(),
            shoppingApiService = NetworkModule.shoppingApiService,
            geminiRecognizer = geminiRecognizer
        )
    }

    fun scannerViewModelFactory(): ScannerViewModel.Factory = ScannerViewModel.Factory(
        mlKitDetector = MlKitObjectDetector(),
        objectTracker = ObjectTracker(),
        geminiRecognizer = geminiRecognizer,
        priceEngine = priceDiscoveryEngine,
        historyRepository = historyRepository,
        settingsRepository = settingsRepository
    )
}
