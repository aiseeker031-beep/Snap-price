package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.history.HistoryScreen
import com.example.models.AppSettings
import com.example.recognition.configureAppCheck
import com.example.settings.SettingsScreen
import com.example.ui.scanner.ScannerScreen
import com.example.ui.scanner.ScannerViewModel
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SnapPriceTheme

private const val ROUTE_SCANNER = "scanner"
private const val ROUTE_HISTORY = "history"
private const val ROUTE_SETTINGS = "settings"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before Compose UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val container = AppContainer(applicationContext)

        setContent {
            SnapPriceTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = ObsidianBlack
                ) {
                    SnapPriceNavGraph(container = container)
                }
            }
        }
    }
}

@Composable
private fun SnapPriceNavGraph(container: AppContainer) {
    val navController = rememberNavController()
    val scannerFactory = remember(container) { container.scannerViewModelFactory() }
    val scannerViewModel: ScannerViewModel = viewModel(factory = scannerFactory)
    val settings by container.settingsRepository.settingsFlow.collectAsStateWithLifecycle(
        initialValue = AppSettings()
    )

    NavHost(
        navController = navController,
        startDestination = ROUTE_SCANNER
    ) {
        composable(ROUTE_SCANNER) {
            ScannerScreen(
                viewModel = scannerViewModel,
                onOpenHistory = { navController.navigate(ROUTE_HISTORY) },
                onOpenSettings = { navController.navigate(ROUTE_SETTINGS) }
            )
        }

        composable(ROUTE_HISTORY) {
            HistoryScreen(
                historyRepository = container.historyRepository,
                currency = settings.currency,
                onNavigateBack = { navController.popBackStack() },
                onSearchSimilar = { query ->
                    navController.popBackStack()
                    scannerViewModel.runManualSearch(query)
                }
            )
        }

        composable(ROUTE_SETTINGS) {
            SettingsScreen(
                settingsRepository = container.settingsRepository,
                priceCacheDao = container.database.priceCacheDao(),
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
