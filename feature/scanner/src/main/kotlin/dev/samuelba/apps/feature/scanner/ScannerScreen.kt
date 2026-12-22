package dev.samuelba.apps.feature.scanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.samuelba.apps.core.designsystem.component.AppLogo
import dev.samuelba.apps.core.designsystem.component.AppWordmark
import dev.samuelba.apps.core.designsystem.component.PrimaryActionButton
import dev.samuelba.apps.core.designsystem.component.copyToClipboard
import dev.samuelba.apps.core.designsystem.component.launchSafely
import dev.samuelba.apps.core.designsystem.theme.AppBrand
import dev.samuelba.apps.core.model.DetectedCode

@Composable
internal fun ScannerEntry(
    onOpenResult: (DetectedCode, Long?) -> Unit,
    viewModel: ScannerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current
    val snackbar = remember { SnackbarHostState() }
    val noCodeMessage = stringResource(R.string.scanner_no_code_in_image)
    val unreadableMessage = stringResource(R.string.scanner_image_unreadable)

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ScannerEffect.Feedback -> {
                    if (effect.vibrate) view.confirmHaptic()
                    if (effect.beep) playBeep()
                    effect.copyText?.let { context.copyToClipboard(it, effect.copySensitive) }
                }
                is ScannerEffect.OpenResult -> onOpenResult(effect.code, effect.historyId)
                ScannerEffect.NoCodeInImage -> snackbar.showSnackbar(noCodeMessage)
                ScannerEffect.ImageUnreadable -> snackbar.showSnackbar(unreadableMessage)
            }
        }
    }

    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(ScannerEvent.Resumed)
        onPauseOrDispose { }
    }

    ScannerScreen(state = state, snackbar = snackbar, onEvent = viewModel::onEvent)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScannerScreen(
    state: ScannerUiState,
    snackbar: SnackbarHostState,
    onEvent: (ScannerEvent) -> Unit,
) {
    val context = LocalContext.current
    var hasCamera by remember { mutableStateOf(context.hasCameraPermission()) }
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    val cameraLive = hasCamera && !state.cameraUnavailable

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasCamera = it
        askedOnce = true
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { onEvent(ScannerEvent.ImagePicked(it.toString())) }
    }
    val pickImage = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    LifecycleResumeEffect(Unit) {
        hasCamera = context.hasCameraPermission()
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) {
        if (!hasCamera && !askedOnce) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0920)),
    ) {
        if (hasCamera) {
            CameraPreview(
                useBackCamera = state.useBackCamera,
                torchOn = state.torchOn,
                zoom = state.zoom,
                session = state.cameraSession,
                onCodes = { codes, time -> onEvent(ScannerEvent.CodesDetected(codes, time)) },
                onLensesFound = { back, front -> onEvent(ScannerEvent.LensesFound(back, front)) },
                onCameraReady = { onEvent(ScannerEvent.CameraReady(it)) },
                onCameraUnavailable = { onEvent(ScannerEvent.CameraFailed) },
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (cameraLive) {
            ViewfinderLayer(active = !state.isPaused)
        } else {
            CameraAccessPane(
                cameraFailed = hasCamera,
                onRetry = { onEvent(ScannerEvent.CameraRetried) },
                onAllow = {
                    val activity = context.findActivity()
                    val canAsk = activity == null || !askedOnce ||
                        activity.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)
                    if (canAsk) {
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    } else {
                        context.launchSafely(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()),
                        )
                    }
                },
                onPickImage = pickImage,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0B0920)),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppWordmark(color = Color.White)
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SnackbarHost(snackbar)
            if (cameraLive) {
                ZoomBar(zoom = state.zoom, onZoom = { onEvent(ScannerEvent.ZoomChanged(it)) })
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    LabeledControl(stringResource(R.string.scanner_light)) {
                        GlassButton(
                            icon = if (state.torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                            contentDescription = stringResource(R.string.scanner_light),
                            onClick = { onEvent(ScannerEvent.TorchToggled) },
                            selected = state.torchOn,
                            enabled = state.hasFlash,
                        )
                    }
                    LabeledControl(stringResource(R.string.scanner_scan_image)) {
                        GradientButton(
                            icon = Icons.Rounded.PhotoLibrary,
                            contentDescription = stringResource(R.string.scanner_scan_image),
                            onClick = pickImage,
                        )
                    }
                    if (state.canFlipCamera) {
                        LabeledControl(stringResource(R.string.scanner_flip_short)) {
                            GlassButton(
                                icon = Icons.Rounded.Cameraswitch,
                                contentDescription = stringResource(R.string.scanner_flip_camera),
                                onClick = { onEvent(ScannerEvent.CameraFlipped) },
                            )
                        }
                    }
                }
            }
        }

        if (state.isReadingImage) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = Color.White)
            }
        }
    }

    if (state.choices.isNotEmpty()) {
        ModalBottomSheet(onDismissRequest = { onEvent(ScannerEvent.ChoicesDismissed) }) {
            CodeChoices(codes = state.choices, onSelect = { onEvent(ScannerEvent.ChoiceSelected(it)) })
        }
    }
}

@Composable
private fun ViewfinderLayer(active: Boolean) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val frame = scanFrame(maxWidth, maxHeight)
        ScanOverlay(frame = frame, active = active, modifier = Modifier.fillMaxSize())
        Text(
            text = stringResource(R.string.scanner_hint),
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = frame.top + frame.side + 20.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun ZoomBar(zoom: Float, onZoom: (Float) -> Unit) {
    Row(
        modifier = Modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ZoomStep(Icons.Rounded.Remove, stringResource(R.string.scanner_zoom_out)) { onZoom(zoom - 0.1f) }
        val zoomLabel = stringResource(R.string.scanner_zoom)
        Slider(
            value = zoom,
            onValueChange = onZoom,
            modifier = Modifier.weight(1f).semantics { contentDescription = zoomLabel },
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = AppBrand.Cyan,
                inactiveTrackColor = Color.White.copy(alpha = 0.25f),
            ),
        )
        ZoomStep(Icons.Rounded.Add, stringResource(R.string.scanner_zoom_in)) { onZoom(zoom + 0.1f) }
    }
}

@Composable
private fun ZoomStep(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = Color.White)
    }
}

@Composable
private fun LabeledControl(label: String, content: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        content()
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
    }
}

@Composable
private fun GlassButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    selected: Boolean = false,
    enabled: Boolean = true,
    size: Dp = 56.dp,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (selected) Color.White else Color.White.copy(alpha = 0.14f),
        contentColor = if (selected) AppBrand.Ink else Color.White,
        modifier = Modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.38f),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription)
        }
    }
}

@Composable
private fun GradientButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(AppBrand.gradient)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = Color.White, modifier = Modifier.size(30.dp))
    }
}

@Composable
private fun CameraAccessPane(
    cameraFailed: Boolean,
    onAllow: () -> Unit,
    onRetry: () -> Unit,
    onPickImage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .padding(32.dp)
                .widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AppLogo(size = 88.dp)
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(if (cameraFailed) R.string.scanner_camera_unavailable_title else R.string.scanner_permission_title),
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(if (cameraFailed) R.string.scanner_camera_unavailable_body else R.string.scanner_permission_body),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.75f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            if (cameraFailed) {
                PrimaryActionButton(
                    text = stringResource(R.string.scanner_camera_retry),
                    icon = Icons.Rounded.Refresh,
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                PrimaryActionButton(
                    text = stringResource(R.string.scanner_permission_allow),
                    icon = Icons.Rounded.CameraAlt,
                    onClick = onAllow,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Surface(
                onClick = onPickImage,
                shape = RoundedCornerShape(18.dp),
                color = Color.White.copy(alpha = 0.12f),
                contentColor = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) {
                Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.scanner_scan_image_instead), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun CodeChoices(codes: List<DetectedCode>, onSelect: (DetectedCode) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.scanner_choose_code), style = MaterialTheme.typography.titleLarge)
        Text(
            stringResource(R.string.scanner_choose_code_body, codes.size),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        codes.forEach { code ->
            Surface(
                onClick = { onSelect(code) },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        code.format.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        code.rawValue,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun android.content.Context.hasCameraPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private fun android.content.Context.findActivity(): android.app.Activity? {
    var current: android.content.Context? = this
    while (current is android.content.ContextWrapper) {
        if (current is android.app.Activity) return current
        current = current.baseContext
    }
    return null
}

private fun View.confirmHaptic() {
    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        HapticFeedbackConstants.CONFIRM
    } else {
        HapticFeedbackConstants.LONG_PRESS
    }
    performHapticFeedback(constant)
}

private fun playBeep() {
    runCatching {
        val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
        tone.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
        Handler(Looper.getMainLooper()).postDelayed({ tone.release() }, 300)
    }
}
