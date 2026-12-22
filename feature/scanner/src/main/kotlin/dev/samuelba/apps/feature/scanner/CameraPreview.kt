package dev.samuelba.apps.feature.scanner

import android.util.Size
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.samuelba.apps.core.barcode.BarcodeAnalyzer
import dev.samuelba.apps.core.model.DetectedCode
import java.util.concurrent.Executors
import kotlin.coroutines.cancellation.CancellationException

@Composable
internal fun CameraPreview(
    useBackCamera: Boolean,
    torchOn: Boolean,
    zoom: Float,
    session: Int,
    onCodes: (codes: List<DetectedCode>, frameTimeMillis: Long) -> Unit,
    onLensesFound: (hasBack: Boolean, hasFront: Boolean) -> Unit,
    onCameraReady: (hasFlash: Boolean) -> Unit,
    onCameraUnavailable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
    }
    val latestOnCodes by rememberUpdatedState(onCodes)
    val latestOnLenses by rememberUpdatedState(onLensesFound)
    val latestOnReady by rememberUpdatedState(onCameraReady)
    val latestOnUnavailable by rememberUpdatedState(onCameraUnavailable)
    val analyzer = remember { BarcodeAnalyzer { codes, time -> latestOnCodes(codes, time) } }
    val executor = remember { Executors.newSingleThreadExecutor() }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var provider by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            provider?.unbindAll()
            analyzer.close()
            executor.shutdown()
        }
    }

    LaunchedEffect(useBackCamera, session, lifecycleOwner) {
        val cameraProvider = try {
            ProcessCameraProvider.awaitInstance(context).also { provider = it }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            latestOnUnavailable()
            return@LaunchedEffect
        }
        val hasBack = cameraProvider.hasLens(CameraSelector.DEFAULT_BACK_CAMERA)
        val hasFront = cameraProvider.hasLens(CameraSelector.DEFAULT_FRONT_CAMERA)
        latestOnLenses(hasBack, hasFront)
        cameraProvider.unbindAll()
        camera = null
        val lensAvailable = if (useBackCamera) hasBack else hasFront
        if (!lensAvailable) return@LaunchedEffect

        val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(1280, 720),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                        ),
                    )
                    .build(),
            )
            .build()
            .also { it.setAnalyzer(executor, analyzer) }
        val selector = if (useBackCamera) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
        camera = runCatching { cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, analysis) }
            .onFailure { latestOnUnavailable() }
            .getOrNull()
    }

    DisposableEffect(camera, session) {
        val bound = camera ?: return@DisposableEffect onDispose { }
        val observer = Observer<CameraState> { state ->
            when {
                state.error != null && state.type != CameraState.Type.OPENING -> latestOnUnavailable()
                state.type == CameraState.Type.OPEN -> latestOnReady(bound.cameraInfo.hasFlashUnit())
            }
        }
        bound.cameraInfo.cameraState.observe(lifecycleOwner, observer)
        onDispose { bound.cameraInfo.cameraState.removeObserver(observer) }
    }

    LaunchedEffect(camera, session, torchOn) {
        camera?.takeIf { it.cameraInfo.hasFlashUnit() }?.cameraControl?.enableTorch(torchOn)
    }

    LaunchedEffect(camera, session, zoom) {
        camera?.cameraControl?.setLinearZoom(zoom)
    }

    AndroidView(factory = { previewView }, modifier = modifier)
}

private fun ProcessCameraProvider.hasLens(selector: CameraSelector): Boolean =
    runCatching { hasCamera(selector) }.getOrDefault(false)
