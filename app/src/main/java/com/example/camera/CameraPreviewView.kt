package com.example.camera

import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import android.view.MotionEvent
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.EmeraldNeon
import kotlinx.coroutines.delay
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "CameraPreviewView"
private const val FRAME_ANALYZE_INTERVAL_MS = 280L

@Composable
fun CameraPreviewView(
    isScanningActive: Boolean,
    torchEnabled: Boolean,
    onFrameAvailable: (Bitmap) -> Unit,
    onCameraError: (String) -> Unit,
    onTorchAvailabilityChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var focusTapPoint by remember { mutableStateOf<Offset?>(null) }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val lastProcessedTime = remember { AtomicLong(0L) }
    val isBusy = remember { AtomicBoolean(false) }
    val scanningActiveRef = remember { AtomicBoolean(isScanningActive) }

    LaunchedEffect(isScanningActive) {
        scanningActiveRef.set(isScanningActive)
    }

    LaunchedEffect(torchEnabled, boundCamera) {
        val cam = boundCamera ?: return@LaunchedEffect
        if (cam.cameraInfo.hasFlashUnit()) {
            cam.cameraControl.enableTorch(torchEnabled)
        }
    }

    LaunchedEffect(focusTapPoint) {
        if (focusTapPoint != null) {
            delay(850L)
            focusTapPoint = null
        }
    }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            try {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }

                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { analysis ->
                        analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                            val now = System.currentTimeMillis()
                            if (!scanningActiveRef.get() ||
                                isBusy.get() ||
                                (now - lastProcessedTime.get()) < FRAME_ANALYZE_INTERVAL_MS
                            ) {
                                imageProxy.close()
                                return@setAnalyzer
                            }

                            isBusy.set(true)
                            lastProcessedTime.set(now)
                            try {
                                val upright = imageProxy.toUprightBitmap()
                                if (upright != null) {
                                    onFrameAvailable(upright)
                                }
                            } catch (e: Exception) {
                                Log.w(TAG, "Frame conversion error", e)
                            } finally {
                                imageProxy.close()
                                isBusy.set(false)
                            }
                        }
                    }

                val cameraSelector = if (cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                    CameraSelector.DEFAULT_BACK_CAMERA
                } else {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                }

                cameraProvider.unbindAll()
                val camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    imageAnalysis
                )
                boundCamera = camera
                onTorchAvailabilityChanged(camera.cameraInfo.hasFlashUnit())
            } catch (e: Exception) {
                Log.e(TAG, "Failed to bind CameraX use cases", e)
                onCameraError(e.localizedMessage ?: "Unable to start rear camera.")
            }
        }

        cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))

        onDispose {
            runCatching {
                cameraProviderFuture.get().unbindAll()
            }
            analysisExecutor.shutdown()
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = {
                previewView.setOnTouchListener { view, event ->
                    if (event.action == MotionEvent.ACTION_UP) {
                        val cam = boundCamera
                        if (cam != null) {
                            val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
                            val action = FocusMeteringAction.Builder(point)
                                .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                .build()
                            cam.cameraControl.startFocusAndMetering(action)
                            focusTapPoint = Offset(event.x, event.y)
                        }
                        view.performClick()
                        true
                    } else {
                        event.action == MotionEvent.ACTION_DOWN
                    }
                }
                previewView
            },
            modifier = Modifier.fillMaxSize()
        )

        focusTapPoint?.let { tap ->
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = EmeraldNeon.copy(alpha = 0.85f),
                    radius = 30.dp.toPx(),
                    center = tap,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    color = EmeraldNeon.copy(alpha = 0.25f),
                    radius = 8.dp.toPx(),
                    center = tap
                )
            }
        }
    }
}

private fun ImageProxy.toUprightBitmap(): Bitmap? {
    val rawBitmap = try {
        toBitmap()
    } catch (e: Exception) {
        Log.w(TAG, "ImageProxy.toBitmap failed", e)
        return null
    }
    val rotation = imageInfo.rotationDegrees
    if (rotation == 0) return rawBitmap

    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
    return try {
        val rotated = Bitmap.createBitmap(
            rawBitmap,
            0,
            0,
            rawBitmap.width,
            rawBitmap.height,
            matrix,
            true
        )
        if (rotated != rawBitmap) rawBitmap.recycle()
        rotated
    } catch (e: Exception) {
        Log.w(TAG, "Bitmap rotation failed", e)
        rawBitmap
    }
}
