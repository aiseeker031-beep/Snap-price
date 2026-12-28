package com.example.ui.scanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.camera.CameraPreviewView
import com.example.models.ScannerBannerState
import com.example.ui.detail.ObjectDetailSheet
import com.example.ui.search.ManualSearchSheet
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassOverlayDark
import com.example.ui.theme.MistGray
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SpaceGroteskFamily

@Composable
fun ScannerScreen(
    viewModel: ScannerViewModel,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequestedOnce by rememberSaveable { mutableStateOf(false) }
    var showManualSearch by rememberSaveable { mutableStateOf(false) }

    // Re-check camera permission when returning from Android App Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasCameraPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionRequestedOnce = true
        hasCameraPermission = granted
    }

    // Zero-permission Android Photo Picker per Google Play policy
    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.scanPhotoFromGallery(context, uri)
        }
    }

    val launchGalleryPicker: () -> Unit = {
        galleryPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    // Close manual search sheet automatically when a search result opens ObjectDetailSheet
    LaunchedEffect(uiState.selectedObject?.id) {
        if (uiState.selectedObject != null && showManualSearch) {
            showManualSearch = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        if (!hasCameraPermission && uiState.frozenFrameBitmap == null) {
            CameraPermissionGate(
                wasDeniedPermanently = permissionRequestedOnce,
                onRequestPermission = {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                },
                onOpenAppSettings = {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    )
                    context.startActivity(intent)
                },
                onPickFromGallery = launchGalleryPicker
            )
        } else {
            // 1. Live Rear Camera Preview OR Frozen Gallery Photo under AR Overlay
            val frozenBitmap = uiState.frozenFrameBitmap
            if (frozenBitmap != null) {
                val imageBitmap = remember(frozenBitmap) { frozenBitmap.asImageBitmap() }
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "Scanned photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                CameraPreviewView(
                    isScanningActive = !uiState.isPaused && !uiState.isDeepScanning,
                    torchEnabled = uiState.torchEnabled,
                    onFrameAvailable = viewModel::onLiveCameraFrame,
                    onCameraError = viewModel::onCameraError,
                    onTorchAvailabilityChanged = viewModel::onTorchAvailabilityChanged,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // 2. AR Bounding Boxes + Floating Emerald Price Labels
            ArOverlayCanvas(
                detectedObjects = uiState.detectedObjects,
                selectedObjectId = uiState.selectedObject?.id,
                onObjectTap = viewModel::onObjectTapped,
                modifier = Modifier.fillMaxSize()
            )

            // 3. Top AR HUD (Brand, Live Status Pill, Search/History/Settings)
            TopScannerHud(
                bannerState = uiState.bannerState,
                currencyCode = settings.currency.code,
                isFrozenPhoto = frozenBitmap != null,
                onReturnToLiveCamera = viewModel::returnToLiveCamera,
                onOpenSearch = {
                    viewModel.clearManualSearchError()
                    showManualSearch = true
                },
                onOpenHistory = onOpenHistory,
                onOpenSettings = onOpenSettings,
                modifier = Modifier.align(Alignment.TopCenter)
            )

            // 4. Transparent Error Banner when AI / Network / Camera reports an issue
            AnimatedVisibility(
                visible = !uiState.errorBanner.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 114.dp, start = 16.dp, end = 16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CoralContainer.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, CoralError.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = uiState.errorBanner.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = viewModel::dismissErrorBanner) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss error",
                                tint = PureWhite,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // 5. Bottom Glass Controls & Detected Items Carousel
            BottomScannerControls(
                detectedObjects = uiState.detectedObjects,
                selectedObjectId = uiState.selectedObject?.id,
                activeScanMode = settings.scanMode,
                showScanModeBar = uiState.showScanModeBar,
                isPaused = uiState.isPaused,
                isDeepScanning = uiState.isDeepScanning,
                torchEnabled = uiState.torchEnabled,
                torchAvailable = uiState.torchAvailable && frozenBitmap == null,
                onObjectSelected = viewModel::onObjectTapped,
                onGalleryClick = launchGalleryPicker,
                onTorchToggle = viewModel::toggleTorch,
                onCentralScanClick = viewModel::triggerDeepFrameScan,
                onPauseResumeToggle = viewModel::togglePauseResume,
                onToggleScanModeBar = viewModel::toggleScanModeBar,
                onSelectScanMode = viewModel::selectScanMode,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    // Object Detail Modal Bottom Sheet
    uiState.selectedObject?.let { selected ->
        ObjectDetailSheet(
            item = selected,
            currency = settings.currency,
            onDismiss = viewModel::dismissSelectedObject,
            onToggleSave = viewModel::toggleSaveSelectedObject,
            onRefreshPrice = viewModel::refreshSelectedObjectPrice,
            onSearchSimilar = { similarQuery ->
                viewModel.dismissSelectedObject()
                viewModel.runManualSearch(similarQuery)
            }
        )
    }

    // Manual Search Modal Bottom Sheet
    if (showManualSearch) {
        ManualSearchSheet(
            currency = settings.currency,
            isLoading = uiState.manualSearchLoading,
            errorMessage = uiState.manualSearchError,
            onSearch = viewModel::runManualSearch,
            onDismiss = { showManualSearch = false }
        )
    }
}

@Composable
private fun TopScannerHud(
    bannerState: ScannerBannerState,
    currencyCode: String,
    isFrozenPhoto: Boolean,
    onReturnToLiveCamera: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulse = rememberInfiniteTransition(label = "hud_pulse")
    val reticleAlpha by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "reticle_alpha"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ObsidianBlack.copy(alpha = 0.85f),
                        ObsidianBlack.copy(alpha = 0.42f),
                        Color.Transparent
                    )
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Top-Left SnapPrice Brand Badge
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = GlassOverlayDark,
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(EmeraldContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CenterFocusStrong,
                            contentDescription = "SnapPrice Logo",
                            tint = EmeraldNeon,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = PureWhite, fontWeight = FontWeight.Bold)) {
                                    append("Snap")
                                }
                                withStyle(SpanStyle(color = EmeraldNeon, fontWeight = FontWeight.Bold)) {
                                    append("Price")
                                }
                            },
                            fontFamily = SpaceGroteskFamily,
                            fontSize = 15.sp,
                            lineHeight = 16.sp
                        )
                        Text(
                            text = currencyCode,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = MistGray
                        )
                    }
                }
            }

            // Top-Right Circular Glass Buttons: Manual Search, History, Settings
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TopHudIconButton(
                    icon = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.action_manual_search),
                    onClick = onOpenSearch,
                    testTagName = "top_search_button"
                )
                TopHudIconButton(
                    icon = Icons.Rounded.History,
                    contentDescription = stringResource(R.string.action_history),
                    onClick = onOpenHistory,
                    testTagName = "top_history_button"
                )
                TopHudIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.action_settings),
                    onClick = onOpenSettings,
                    testTagName = "top_settings_button"
                )
            }
        }

        // Centered Live Scanning Status Pill (or Return to Live Camera button for Gallery Photo)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = GlassOverlayDark,
                border = BorderStroke(
                    1.dp,
                    if (bannerState is ScannerBannerState.AnalyzingAi) EmeraldNeon else GlassBorder
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (bannerState is ScannerBannerState.AnalyzingAi) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            color = EmeraldNeon,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CenterFocusStrong,
                            contentDescription = null,
                            tint = if (bannerState is ScannerBannerState.Paused) MistGray else EmeraldNeon,
                            modifier = Modifier
                                .size(15.dp)
                                .alpha(if (bannerState is ScannerBannerState.Paused) 0.5f else reticleAlpha)
                        )
                    }

                    val statusText = when (bannerState) {
                        ScannerBannerState.Idle -> stringResource(R.string.status_scanning_none)
                        is ScannerBannerState.Scanning -> if (bannerState.count == 1) {
                            stringResource(R.string.status_scanning_single)
                        } else {
                            stringResource(R.string.status_scanning_count, bannerState.count)
                        }
                        ScannerBannerState.AnalyzingAi -> stringResource(R.string.status_analyzing_ai)
                        ScannerBannerState.Paused -> stringResource(R.string.status_paused)
                        is ScannerBannerState.Error -> bannerState.message
                    }

                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isFrozenPhoto) {
                Surface(
                    shape = CircleShape,
                    color = EmeraldContainer,
                    border = BorderStroke(1.dp, EmeraldBorder),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onReturnToLiveCamera)
                        .testTag("return_to_live_camera_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = "Return to live camera",
                            tint = EmeraldGlow,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Live",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldGlow
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopHudIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTagName: String
) {
    Surface(
        shape = CircleShape,
        color = GlassOverlayDark,
        border = BorderStroke(1.dp, GlassBorder)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(testTagName)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = PureWhite,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}
