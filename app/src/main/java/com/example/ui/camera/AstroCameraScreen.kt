package com.example.ui.camera

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GridOff
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.camera.AstroCameraController
import com.example.camera.AstroCameraFilter
import com.example.camera.AstroCameraSettings
import com.example.camera.AstroPhotoStorage
import com.example.camera.CameraHardwareCapabilities
import com.example.camera.CapturedAstroPhoto
import com.example.camera.IsoPreset
import com.example.camera.ShutterPreset
import com.example.camera.TimerPreset
import com.example.camera.WbPreset
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

private const val TAG = "AstroCameraScreen"

@Composable
fun AstroCameraScreen(
    onClose: () -> Unit,
    onLogCaptureObservation: (CapturedAstroPhoto) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    BackHandler(onBack = onClose)

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    if (!hasCameraPermission) {
        CameraPermissionGate(
            statusTop = statusTop,
            onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            onClose = onClose
        )
        return
    }

    var settings by remember { mutableStateOf(AstroCameraSettings()) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var showProPanel by remember { mutableStateOf(true) }
    var showZoomSlider by remember { mutableStateOf(false) }
    var activeCamera by remember { mutableStateOf<Camera?>(null) }
    var capabilities by remember { mutableStateOf(CameraHardwareCapabilities()) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    var countdownSeconds by remember { mutableIntStateOf(0) }
    var focusTapOffset by remember { mutableStateOf<Offset?>(null) }
    var lastPhoto by remember { mutableStateOf<CapturedAstroPhoto?>(null) }
    var previewModalPhoto by remember { mutableStateOf<CapturedAstroPhoto?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val flashAlpha = remember { Animatable(0f) }

    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    // Bind CameraX whenever lens direction changes
    DisposableEffect(lifecycleOwner, useFrontCamera) {
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        future.addListener({
            try {
                val p = future.get()
                provider = p
                p.unbindAll()

                val selector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                if (!p.hasCamera(selector)) {
                    cameraError = "Câmera selecionada indisponível neste dispositivo."
                    return@addListener
                }
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .build()

                val cam = p.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                activeCamera = cam
                imageCapture = capture
                cameraError = null

                val caps = AstroCameraController.inspectCapabilities(cam)
                capabilities = caps
                zoomRatio = zoomRatio.coerceIn(caps.minZoom, caps.maxZoom)
                cam.cameraControl.setZoomRatio(zoomRatio)
                AstroCameraController.applySettings(cam, caps, settings)
                AstroCameraController.applyLivePreviewFilter(previewView, settings.filter)
            } catch (e: Exception) {
                Log.e(TAG, "CameraX bind failed", e)
                cameraError = "Não foi possível iniciar a câmera: ${e.localizedMessage ?: "erro desconhecido"}"
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            try {
                provider?.unbindAll()
            } catch (_: Exception) {
            }
        }
    }

    // Apply live camera parameters and GPU preview filter whenever settings change
    LaunchedEffect(activeCamera, settings) {
        val cam = activeCamera ?: return@LaunchedEffect
        AstroCameraController.applySettings(cam, capabilities, settings)
        AstroCameraController.applyLivePreviewFilter(previewView, settings.filter)
    }

    // Hide tap-to-focus reticle after 1.6s
    LaunchedEffect(focusTapOffset) {
        if (focusTapOffset != null) {
            delay(1600L)
            focusTapOffset = null
        }
    }

    fun applyZoom(newRatio: Float) {
        val clamped = newRatio.coerceIn(capabilities.minZoom, capabilities.maxZoom)
        zoomRatio = clamped
        activeCamera?.cameraControl?.setZoomRatio(clamped)
    }

    fun selectFilter(filter: AstroCameraFilter) {
        val evRangeSpan = (capabilities.maxEvIndex - capabilities.minEvIndex).coerceAtLeast(1)
        val recEv = ((filter.recommendedEvFraction * evRangeSpan) * 0.5f).roundToInt()
            .coerceIn(capabilities.minEvIndex, capabilities.maxEvIndex)
        settings = settings.copy(
            filter = filter,
            evIndex = recEv,
            iso = filter.recommendedIso,
            shutter = filter.recommendedShutter,
            manualFocusEnabled = filter == AstroCameraFilter.STARS || filter == AstroCameraFilter.PLANETS || filter == AstroCameraFilter.MOON,
            focusProgress = if (filter == AstroCameraFilter.STARS || filter == AstroCameraFilter.PLANETS || filter == AstroCameraFilter.MOON) 1f else settings.focusProgress
        )
    }

    fun executeCapture() {
        val capture = imageCapture ?: return
        if (isCapturing) return
        isCapturing = true

        val tempFile = File.createTempFile("hadron_raw_", ".jpg", context.cacheDir)
        val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()

        scope.launch {
            flashAlpha.snapTo(0.85f)
            flashAlpha.animateTo(0f, tween(220))
        }

        capture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    val activeFilter = settings.filter
                    val currentZoom = zoomRatio
                    val isoLabel = settings.iso.label
                    val shutterLabel = settings.shutter.label
                    val focusLabel = if (settings.manualFocusEnabled) {
                        if (settings.focusProgress >= 0.96f) "∞" else "${(settings.focusProgress * 100).roundToInt()}%"
                    } else {
                        "AF"
                    }
                    scope.launch {
                        val saved = withContext(Dispatchers.IO) {
                            AstroPhotoStorage.processAndSaveCapture(
                                context = context,
                                sourceFile = tempFile,
                                filter = activeFilter,
                                rotationDegrees = 0,
                                isFrontCamera = useFrontCamera
                            )
                        }
                        isCapturing = false
                        if (saved != null) {
                            val photo = CapturedAstroPhoto(
                                uri = saved.first,
                                previewBitmap = saved.second,
                                filter = activeFilter,
                                zoomRatio = currentZoom,
                                isoLabel = isoLabel,
                                shutterLabel = shutterLabel,
                                focusLabel = focusLabel,
                                timestampMillis = System.currentTimeMillis()
                            )
                            lastPhoto = photo
                            Toast.makeText(context, "Foto salva em Imagens/Hadron", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Falha ao processar captura.", Toast.LENGTH_SHORT).show()
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    tempFile.delete()
                    isCapturing = false
                    Toast.makeText(context, "Erro na captura: ${exception.message}", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    fun triggerShutter() {
        if (isCapturing || countdownSeconds > 0) return
        val delaySec = settings.timer.seconds
        if (delaySec <= 0) {
            executeCapture()
        } else {
            scope.launch {
                for (s in delaySec downTo 1) {
                    countdownSeconds = s
                    delay(1000L)
                }
                countdownSeconds = 0
                executeCapture()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .testTag("astro_camera_screen")
    ) {
        // Live CameraX Preview with pinch-zoom & tap-to-focus
        AndroidView(
            factory = { previewView },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(capabilities.maxZoom) {
                    detectTransformGestures { _, _, gestureZoom, _ ->
                        if (gestureZoom != 1f) {
                            applyZoom(zoomRatio * gestureZoom)
                        }
                    }
                }
                .pointerInput(activeCamera) {
                    detectTapGestures { offset ->
                        focusTapOffset = offset
                        val cam = activeCamera ?: return@detectTapGestures
                        if (settings.manualFocusEnabled) {
                            // Returning to AF on tap-to-focus makes targeting intuitive
                            settings = settings.copy(manualFocusEnabled = false)
                        }
                        val factory = previewView.meteringPointFactory
                        val point = factory.createPoint(offset.x, offset.y)
                        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
                            .setAutoCancelDuration(4, TimeUnit.SECONDS)
                            .build()
                        cam.cameraControl.startFocusAndMetering(action)
                    }
                }
        )

        // Lightweight optical preview tint fallback for API < 31
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && settings.filter.previewScrimColor != Color.Transparent) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(settings.filter.previewScrimColor)
            )
        }

        // Optical composition grid & crosshair overlay
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (settings.showGrid) {
                val gColor = PureWhite.copy(alpha = 0.22f)
                val x1 = size.width / 3f
                val x2 = size.width * 2f / 3f
                val y1 = size.height / 3f
                val y2 = size.height * 2f / 3f
                drawLine(gColor, Offset(x1, 0f), Offset(x1, size.height), 1f)
                drawLine(gColor, Offset(x2, 0f), Offset(x2, size.height), 1f)
                drawLine(gColor, Offset(0f, y1), Offset(size.width, y1), 1f)
                drawLine(gColor, Offset(0f, y2), Offset(size.width, y2), 1f)

                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val cColor = PureWhite.copy(alpha = 0.36f)
                drawLine(cColor, Offset(cx - 16f, cy), Offset(cx - 5f, cy), 1.2f)
                drawLine(cColor, Offset(cx + 5f, cy), Offset(cx + 16f, cy), 1.2f)
                drawLine(cColor, Offset(cx, cy - 16f), Offset(cx, cy - 5f), 1.2f)
                drawLine(cColor, Offset(cx, cy + 5f), Offset(cx, cy + 16f), 1.2f)
            }

            // Animated tap-to-focus reticle
            focusTapOffset?.let { p ->
                val rr = 34.dp.toPx()
                drawCircle(PureWhite, radius = rr, center = p, style = Stroke(1.6f))
                drawCircle(PureWhite.copy(alpha = 0.5f), radius = 3.dp.toPx(), center = p)
            }
        }

        // Camera Error Banner
        cameraError?.let { err ->
            Surface(
                color = ObsidianVoid.copy(alpha = 0.88f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.25f)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PureWhite,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(18.dp)
                )
            }
        }

        // Shutter Countdown Overlay
        if (countdownSeconds > 0) {
            Text(
                text = countdownSeconds.toString(),
                style = MaterialTheme.typography.displayLarge,
                color = PureWhite,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Shutter Flash
        if (flashAlpha.value > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PureWhite.copy(alpha = flashAlpha.value))
            )
        }

        // Top Bar Controls
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(ObsidianVoid.copy(alpha = 0.58f))
                .padding(top = statusTop + 6.dp, bottom = 8.dp, start = 8.dp, end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_astro_camera_button")
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Fechar câmera", tint = PureWhite)
                }

                // Active telemetry pill
                Surface(
                    color = ObsidianVoid.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.22f))
                ) {
                    val focusTag = if (settings.manualFocusEnabled) {
                        if (settings.focusProgress >= 0.96f) "MF ∞" else "MF ${(settings.focusProgress * 100).roundToInt()}%"
                    } else {
                        "AF"
                    }
                    Text(
                        text = "${settings.filter.badge} · ISO ${settings.iso.label} · ${settings.shutter.label} · $focusTag",
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Timer cycle button
                    Surface(
                        color = if (settings.timer != TimerPreset.OFF) PureWhite else Color.Transparent,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable {
                                val next = TimerPreset.entries[(settings.timer.ordinal + 1) % TimerPreset.entries.size]
                                settings = settings.copy(timer = next)
                            }
                            .testTag("camera_timer_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Timer,
                                contentDescription = "Temporizador",
                                tint = if (settings.timer != TimerPreset.OFF) ObsidianVoid else PureWhite,
                                modifier = Modifier.size(18.dp)
                            )
                            if (settings.timer != TimerPreset.OFF) {
                                Text(
                                    text = settings.timer.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ObsidianVoid
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { settings = settings.copy(showGrid = !settings.showGrid) },
                        modifier = Modifier.testTag("camera_grid_button")
                    ) {
                        Icon(
                            imageVector = if (settings.showGrid) Icons.Outlined.GridOn else Icons.Outlined.GridOff,
                            contentDescription = "Grade óptica",
                            tint = PureWhite.copy(alpha = if (settings.showGrid) 1f else 0.55f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { useFrontCamera = !useFrontCamera },
                        modifier = Modifier.testTag("camera_switch_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Cameraswitch,
                            contentDescription = "Trocar câmera",
                            tint = PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Bottom Controls Stack (Zoom, Filters, Pro Focus/Camera Config, Shutter)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(ObsidianVoid.copy(alpha = 0.78f))
                .padding(bottom = navBottom + 14.dp, top = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Optional Precision Zoom Slider
            AnimatedVisibility(visible = showZoomSlider, enter = fadeIn(), exit = fadeOut()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "ZOOM",
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite.copy(alpha = 0.7f)
                    )
                    Slider(
                        value = zoomRatio,
                        onValueChange = { applyZoom(it) },
                        valueRange = capabilities.minZoom..capabilities.maxZoom.coerceAtLeast(capabilities.minZoom + 0.1f),
                        colors = SliderDefaults.colors(
                            thumbColor = PureWhite,
                            activeTrackColor = PureWhite,
                            inactiveTrackColor = PureWhite.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${"%.1f".format(zoomRatio)}×",
                        style = MaterialTheme.typography.labelMedium,
                        color = PureWhite
                    )
                }
            }

            // Quick Zoom Step Pills
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val steps = listOf(1f, 2f, 5f, 10f).filter { it <= capabilities.maxZoom + 0.05f }
                steps.forEach { step ->
                    val isSelected = kotlin.math.abs(zoomRatio - step) < 0.25f
                    Surface(
                        color = if (isSelected) PureWhite else ObsidianVoid.copy(alpha = 0.65f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, if (isSelected) PureWhite else PureWhite.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .clickable {
                                applyZoom(step)
                                showZoomSlider = !showZoomSlider
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${step.toInt()}×",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) ObsidianVoid else PureWhite
                            )
                        }
                    }
                }
                if (steps.none { kotlin.math.abs(zoomRatio - it) < 0.25f }) {
                    Surface(
                        color = PureWhite,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { showZoomSlider = !showZoomSlider }
                    ) {
                        Text(
                            text = "${"%.1f".format(zoomRatio)}×",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianVoid,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Astronomical Filter Selector Strip (Natural, Estrelas, Lua, Planetas, Noturno, P&B Óptico)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AstroCameraFilter.entries.forEach { filter ->
                    val selected = settings.filter == filter
                    Surface(
                        color = if (selected) PureWhite else Color.Transparent,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, if (selected) PureWhite else PureWhite.copy(alpha = 0.30f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(34.dp)
                            .clickable { selectFilter(filter) }
                            .testTag("camera_filter_${filter.name.lowercase()}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 13.dp)
                        ) {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) ObsidianVoid else PureWhite
                            )
                        }
                    }
                }
            }

            // Collapsible Pro Focus & Camera Configuration Panel
            AnimatedVisibility(visible = showProPanel, enter = fadeIn(), exit = fadeOut()) {
                ProCameraConfigPanel(
                    settings = settings,
                    capabilities = capabilities,
                    onUpdateSettings = { settings = it }
                )
            }

            // Shutter Action Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Last Captured Thumbnail
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PureWhite.copy(alpha = 0.12f))
                        .border(1.dp, PureWhite.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .clickable(enabled = lastPhoto != null) {
                            previewModalPhoto = lastPhoto
                        }
                        .testTag("camera_last_photo_thumb")
                ) {
                    val photo = lastPhoto
                    if (photo != null) {
                        Image(
                            bitmap = photo.previewBitmap.asImageBitmap(),
                            contentDescription = "Última astrofotografia capturada",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.CameraAlt,
                            contentDescription = null,
                            tint = PureWhite.copy(alpha = 0.45f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Precision Shutter Button
                Surface(
                    color = Color.Transparent,
                    shape = CircleShape,
                    border = BorderStroke(3.dp, PureWhite),
                    modifier = Modifier
                        .size(74.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !isCapturing && countdownSeconds == 0) { triggerShutter() }
                        .testTag("camera_shutter_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isCapturing) {
                            CircularProgressIndicator(
                                color = PureWhite,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(30.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .background(PureWhite, CircleShape)
                            )
                        }
                    }
                }

                // Pro Controls Toggle
                Surface(
                    color = if (showProPanel) PureWhite else ObsidianVoid.copy(alpha = 0.65f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, if (showProPanel) PureWhite else PureWhite.copy(alpha = 0.32f)),
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .clickable { showProPanel = !showProPanel }
                        .testTag("camera_pro_toggle_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = "Configurações manuais e foco",
                            tint = if (showProPanel) ObsidianVoid else PureWhite,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }

    previewModalPhoto?.let { photo ->
        CapturedPhotoPreviewDialog(
            photo = photo,
            onDismiss = { previewModalPhoto = null },
            onLogObservation = {
                onLogCaptureObservation(photo)
                previewModalPhoto = null
            }
        )
    }
}

@Composable
private fun ProCameraConfigPanel(
    settings: AstroCameraSettings,
    capabilities: CameraHardwareCapabilities,
    onUpdateSettings: (AstroCameraSettings) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Focus Row (AF / MF ∞ + Manual Focus Slider)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = if (settings.manualFocusEnabled) PureWhite else Color.Transparent,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.4f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(30.dp)
                    .clickable {
                        onUpdateSettings(settings.copy(manualFocusEnabled = !settings.manualFocusEnabled))
                    }
                    .testTag("camera_focus_mode_toggle")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 10.dp)
                ) {
                    Text(
                        text = if (settings.manualFocusEnabled) "FOCO MF" else "FOCO AF",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (settings.manualFocusEnabled) ObsidianVoid else PureWhite
                    )
                }
            }

            if (settings.manualFocusEnabled) {
                Text("MACRO", style = MaterialTheme.typography.labelSmall, color = PureWhite.copy(alpha = 0.55f))
                Slider(
                    value = settings.focusProgress,
                    onValueChange = { onUpdateSettings(settings.copy(focusProgress = it)) },
                    colors = SliderDefaults.colors(
                        thumbColor = PureWhite,
                        activeTrackColor = PureWhite,
                        inactiveTrackColor = PureWhite.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.weight(1f)
                )
                Text("∞", style = MaterialTheme.typography.titleSmall, color = PureWhite)
            } else {
                // EV Exposure Compensation Slider when AF is active
                Text("EV", style = MaterialTheme.typography.labelSmall, color = PureWhite.copy(alpha = 0.55f))
                Slider(
                    value = settings.evIndex.toFloat(),
                    onValueChange = { onUpdateSettings(settings.copy(evIndex = it.roundToInt())) },
                    valueRange = capabilities.minEvIndex.toFloat()..capabilities.maxEvIndex.toFloat().coerceAtLeast(capabilities.minEvIndex + 1f),
                    colors = SliderDefaults.colors(
                        thumbColor = PureWhite,
                        activeTrackColor = PureWhite,
                        inactiveTrackColor = PureWhite.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.weight(1f)
                )
                val evVal = settings.evIndex * capabilities.evStep
                Text(
                    text = "${if (evVal >= 0) "+" else ""}${"%.1f".format(evVal)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PureWhite
                )
            }
        }

        // ISO selector row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "ISO",
                style = MaterialTheme.typography.labelSmall,
                color = PureWhite.copy(alpha = 0.55f),
                modifier = Modifier.width(34.dp)
            )
            IsoPreset.entries.forEach { iso ->
                CompactConfigChip(
                    label = iso.label,
                    selected = settings.iso == iso,
                    onClick = { onUpdateSettings(settings.copy(iso = iso)) }
                )
            }
        }

        // Shutter Speed selector row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "VEL.",
                style = MaterialTheme.typography.labelSmall,
                color = PureWhite.copy(alpha = 0.55f),
                modifier = Modifier.width(34.dp)
            )
            ShutterPreset.entries.forEach { shutter ->
                CompactConfigChip(
                    label = shutter.label,
                    selected = settings.shutter == shutter,
                    onClick = { onUpdateSettings(settings.copy(shutter = shutter)) }
                )
            }
        }

        // White Balance row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "WB",
                style = MaterialTheme.typography.labelSmall,
                color = PureWhite.copy(alpha = 0.55f),
                modifier = Modifier.width(34.dp)
            )
            WbPreset.entries.forEach { wb ->
                CompactConfigChip(
                    label = wb.label,
                    selected = settings.wb == wb,
                    onClick = { onUpdateSettings(settings.copy(wb = wb)) }
                )
            }
        }
    }
}

@Composable
private fun CompactConfigChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) PureWhite else Color.Transparent,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, if (selected) PureWhite else PureWhite.copy(alpha = 0.24f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(28.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) ObsidianVoid else PureWhite.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun CameraPermissionGate(
    statusTop: androidx.compose.ui.unit.Dp,
    onRequestPermission: () -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .padding(top = statusTop + 12.dp, start = 24.dp, end = 24.dp, bottom = 32.dp)
    ) {
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopStart)
                .testTag("close_camera_permission_button")
        ) {
            Icon(Icons.Outlined.Close, contentDescription = "Fechar", tint = PureWhite)
        }

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = PureWhite.copy(alpha = 0.1f),
                shape = CircleShape,
                border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.28f)),
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.CameraAlt,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Text(
                text = "Acesso à câmera",
                style = MaterialTheme.typography.headlineMedium,
                color = PureWhite
            )
            Text(
                text = "Para capturar estrelas, a Lua e planetas com zoom, foco manual e filtros astronômicos, permita o uso da câmera.",
                style = MaterialTheme.typography.bodyMedium,
                color = PureWhite.copy(alpha = 0.72f),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onRequestPermission,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PureWhite,
                    contentColor = ObsidianVoid
                ),
                modifier = Modifier.testTag("grant_camera_permission_button")
            ) {
                Text("Permitir câmera", style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@Composable
private fun CapturedPhotoPreviewDialog(
    photo: CapturedAstroPhoto,
    onDismiss: () -> Unit,
    onLogObservation: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianVoid)
                .padding(horizontal = 16.dp, vertical = 32.dp)
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                Icon(Icons.Outlined.Close, contentDescription = "Fechar prévia", tint = PureWhite)
            }

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Image(
                    bitmap = photo.previewBitmap.asImageBitmap(),
                    contentDescription = "Prévia da astrofotografia",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, PureWhite.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                )
                Text(
                    text = "${photo.filter.label.uppercase()} · ZOOM ${"%.1f".format(photo.zoomRatio)}× · ISO ${photo.isoLabel} · ${photo.shutterLabel} · FOCO ${photo.focusLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PureWhite.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Fechar", color = PureWhite, style = MaterialTheme.typography.titleSmall)
                    }
                    Button(
                        onClick = onLogObservation,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PureWhite,
                            contentColor = ObsidianVoid
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Registrar no Diário", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
    }
}
