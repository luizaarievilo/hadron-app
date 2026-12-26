package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.astro.AstroFactsCatalog
import com.example.astro.CelestialBodySnapshot
import com.example.astro.CelestialKind
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhite
import com.example.viewmodel.BodyRenderState
import kotlin.random.Random

private enum class AstroViewMode {
    LIVE_3D,
    PHOTO
}

@Composable
fun Celestial3DHeroView(
    body: CelestialBodySnapshot,
    renderState: BodyRenderState,
    onEnsurePhotoRender: () -> Unit,
    onRegenerate: () -> Unit,
    onExpandFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
    isFullscreenModal: Boolean = false,
    onCloseFullscreen: () -> Unit = {}
) {
    val density = LocalDensity.current.density
    var viewMode by remember(body.id) { mutableStateOf(AstroViewMode.LIVE_3D) }
    var isAutoRotating by remember(body.id) { mutableStateOf(true) }
    var dragYawRad by remember(body.id) { mutableFloatStateOf(0f) }
    var dragPitchRad by remember(body.id) { mutableFloatStateOf(0f) }
    var targetTiltX by remember(body.id) { mutableFloatStateOf(0f) }
    var targetTiltY by remember(body.id) { mutableFloatStateOf(0f) }
    var targetZoom by remember(body.id) { mutableFloatStateOf(1f) }

    val tiltX by animateFloatAsState(
        targetValue = targetTiltX,
        animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.78f),
        label = "astro_tilt_x"
    )
    val tiltY by animateFloatAsState(
        targetValue = targetTiltY,
        animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.78f),
        label = "astro_tilt_y"
    )
    val zoom by animateFloatAsState(
        targetValue = targetZoom,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.8f),
        label = "astro_zoom"
    )

    val parallaxStars = remember {
        val rng = Random(9187)
        List(82) {
            Triple(
                rng.nextFloat(),
                rng.nextFloat(),
                rng.nextFloat() * 1.4f + 0.5f
            )
        }
    }

    val bodyAccentColor = remember(body.id, body.spectralOrPhase) {
        AstroFactsCatalog.realBodyColor(body)
    }

    val shape = if (isFullscreenModal) RoundedCornerShape(0.dp) else RoundedCornerShape(18.dp)
    val frameModifier = if (isFullscreenModal) {
        modifier.fillMaxSize()
    } else {
        modifier
            .fillMaxWidth()
            .aspectRatio(1.06f)
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Surface(
        color = ObsidianVoid,
        shape = shape,
        border = if (isFullscreenModal) null else BorderStroke(1.dp, PureWhite.copy(alpha = 0.16f)),
        modifier = frameModifier
            .clip(shape)
            .testTag(if (isFullscreenModal) "astro_3d_fullscreen_view" else "astro_3d_hero_view")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianVoid)
                .pointerInput(body.id, viewMode) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (targetZoom > 1.25f) {
                                targetZoom = 1f
                                targetTiltX = 0f
                                targetTiltY = 0f
                                dragYawRad = 0f
                                dragPitchRad = 0f
                            } else {
                                targetZoom = 1.65f
                            }
                        }
                    )
                }
                .pointerInput(body.id, viewMode) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        targetZoom = (targetZoom * gestureZoom).coerceIn(0.85f, 2.4f)
                        if (viewMode == AstroViewMode.LIVE_3D) {
                            dragYawRad -= pan.x * 0.0085f
                            dragPitchRad = (dragPitchRad + pan.y * 0.0065f).coerceIn(-0.95f, 0.95f)
                        } else {
                            targetTiltY = (targetTiltY + pan.x * 0.16f).coerceIn(-34f, 34f)
                            targetTiltX = (targetTiltX - pan.y * 0.16f).coerceIn(-28f, 28f)
                        }
                    }
                }
        ) {
            // Deep parallax starfield background for spatial depth
            Canvas(modifier = Modifier.fillMaxSize()) {
                val shiftX = if (viewMode == AstroViewMode.LIVE_3D) dragYawRad * 42f else -tiltY * 1.45f
                val shiftY = if (viewMode == AstroViewMode.LIVE_3D) dragPitchRad * 42f else tiltX * 1.45f
                if (body.kind != CelestialKind.CONSTELLATION) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                bodyAccentColor.copy(alpha = 0.16f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.5f),
                            radius = size.minDimension * 0.48f
                        )
                    )
                }
                for ((fx, fy, r) in parallaxStars) {
                    val x = (((fx * size.width) + shiftX) % size.width + size.width) % size.width
                    val y = (((fy * size.height) + shiftY) % size.height + size.height) % size.height
                    drawCircle(
                        color = PureWhite.copy(alpha = 0.14f + (r * 0.18f).coerceAtMost(0.42f)),
                        radius = r,
                        center = Offset(x, y)
                    )
                }
            }

            Crossfade(
                targetState = viewMode,
                label = "astro_mode_crossfade",
                modifier = Modifier.fillMaxSize()
            ) { mode ->
                when (mode) {
                    AstroViewMode.LIVE_3D -> {
                        RotatingAstro3DGlobe(
                            body = body,
                            isAutoRotating = isAutoRotating,
                            dragYawOffsetRad = dragYawRad,
                            dragPitchOffsetRad = dragPitchRad,
                            zoom = zoom,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(if (isFullscreenModal) 8.dp else 4.dp)
                        )
                    }
                    AstroViewMode.PHOTO -> {
                        val customBitmap = (renderState as? BodyRenderState.Success)?.bitmap
                        val bundledRes = AstroFactsCatalog.bundled3DDrawableRes(body)
                        val useBaseTint = customBitmap == null && !AstroFactsCatalog.hasExactBundledRender(body)

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    rotationX = tiltX
                                    rotationY = tiltY
                                    scaleX = zoom
                                    scaleY = zoom
                                    cameraDistance = 14f * density
                                }
                        ) {
                            if (customBitmap != null) {
                                Image(
                                    bitmap = customBitmap.asImageBitmap(),
                                    contentDescription = "Foto realista de ${body.name}",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(if (isFullscreenModal) 12.dp else 10.dp)
                                )
                            } else if (bundledRes != null) {
                                val previewPainter = if (LocalInspectionMode.current) {
                                    painterResource(bundledRes)
                                } else {
                                    null
                                }
                                AsyncImage(
                                    model = bundledRes,
                                    contentDescription = "Visualização realista de ${body.name}",
                                    placeholder = previewPainter,
                                    error = previewPainter,
                                    colorFilter = if (useBaseTint) {
                                        ColorFilter.tint(
                                            color = bodyAccentColor.copy(alpha = 0.34f),
                                            blendMode = BlendMode.SrcAtop
                                        )
                                    } else {
                                        null
                                    },
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(if (isFullscreenModal) 12.dp else 6.dp)
                                )
                            } else {
                                Text(
                                    text = if (renderState is BodyRenderState.Loading) {
                                        "Gerando placa astronômica…"
                                    } else {
                                        "Toque em atualizar para gerar imagem"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PureWhite.copy(alpha = 0.68f)
                                )
                            }
                        }
                    }
                }
            }

            // Optical viewfinder corner reticle ticks
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pad = 16.dp.toPx()
                val len = 14.dp.toPx()
                val stroke = 1.dp.toPx()
                val tickColor = PureWhite.copy(alpha = 0.22f)
                drawLine(tickColor, Offset(pad, pad), Offset(pad + len, pad), stroke)
                drawLine(tickColor, Offset(pad, pad), Offset(pad, pad + len), stroke)
                drawLine(tickColor, Offset(size.width - pad, pad), Offset(size.width - pad - len, pad), stroke)
                drawLine(tickColor, Offset(size.width - pad, pad), Offset(size.width - pad, pad + len), stroke)
                drawLine(tickColor, Offset(pad, size.height - pad), Offset(pad + len, size.height - pad), stroke)
                drawLine(tickColor, Offset(pad, size.height - pad), Offset(pad, size.height - pad - len), stroke)
                drawLine(tickColor, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - len, size.height - pad), stroke)
                drawLine(tickColor, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - len), stroke)
            }

            // Top floating HUD bar
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(
                        top = if (isFullscreenModal) statusTop + 12.dp else 10.dp,
                        start = 12.dp,
                        end = 6.dp
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Mode switch pill: 3D VIVO | FOTO
                Surface(
                    color = ObsidianVoid.copy(alpha = 0.70f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.22f))
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ModeChip(
                            label = "3D VIVO",
                            selected = viewMode == AstroViewMode.LIVE_3D,
                            onClick = { viewMode = AstroViewMode.LIVE_3D },
                            testTag = "mode_live_3d_button"
                        )
                        ModeChip(
                            label = if (viewMode == AstroViewMode.PHOTO && renderState is BodyRenderState.Loading) "…" else "FOTO",
                            selected = viewMode == AstroViewMode.PHOTO,
                            onClick = {
                                viewMode = AstroViewMode.PHOTO
                                onEnsurePhotoRender()
                            },
                            testTag = "mode_photo_button"
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (viewMode == AstroViewMode.LIVE_3D) {
                        IconButton(
                            onClick = { isAutoRotating = !isAutoRotating },
                            modifier = Modifier.testTag("toggle_rotation_button")
                        ) {
                            Icon(
                                imageVector = if (isAutoRotating) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                contentDescription = if (isAutoRotating) "Pausar rotação" else "Retomar rotação",
                                tint = PureWhite.copy(alpha = 0.92f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        if (renderState is BodyRenderState.Loading) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(48.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = PureWhite,
                                    strokeWidth = 1.6.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = onRegenerate,
                                modifier = Modifier.testTag("regenerate_3d_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Gerar nova imagem realista",
                                    tint = PureWhite.copy(alpha = 0.92f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    if (isFullscreenModal) {
                        IconButton(
                            onClick = onCloseFullscreen,
                            modifier = Modifier.testTag("close_fullscreen_3d_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Fechar tela cheia 3D",
                                tint = PureWhite,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    } else {
                        IconButton(
                            onClick = onExpandFullscreen,
                            modifier = Modifier.testTag("expand_fullscreen_3d_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Fullscreen,
                                contentDescription = "Expandir simulação 3D",
                                tint = PureWhite.copy(alpha = 0.92f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Bottom hint & telemetry overlay
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(
                        bottom = if (isFullscreenModal) navBottom + 18.dp else 10.dp,
                        start = 16.dp,
                        end = 16.dp
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (isFullscreenModal) {
                    Text(
                        text = body.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = PureWhite
                    )
                    Text(
                        text = "${body.subtitle} · ${body.distanceLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = PureWhite.copy(alpha = 0.68f)
                    )
                }
                Text(
                    text = when {
                        viewMode == AstroViewMode.PHOTO && renderState is BodyRenderState.Loading ->
                            "RENDERIZANDO FOTOGRAFIA REALISTA…"
                        viewMode == AstroViewMode.PHOTO && renderState is BodyRenderState.Error ->
                            "VISTA PADRÃO EXIBIDA · TOQUE EM ATUALIZAR PARA TENTAR IA"
                        viewMode == AstroViewMode.LIVE_3D && !isAutoRotating ->
                            "ROTAÇÃO PAUSADA · ARRASTE PARA EXPLORAR"
                        else ->
                            "ARRASTE PARA GIRAR 3D · TOQUE DUPLO P/ ZOOM"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = PureWhite.copy(alpha = 0.50f)
                )
            }
        }
    }
}

@Composable
private fun ModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = if (selected) PureWhite else Color.Transparent,
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(28.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 11.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) ObsidianVoid else PureWhite.copy(alpha = 0.78f)
            )
        }
    }
}

@Composable
fun Celestial3DFullscreenDialog(
    body: CelestialBodySnapshot,
    renderState: BodyRenderState,
    onEnsurePhotoRender: () -> Unit,
    onRegenerate: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(onBack = onDismiss)
        Celestial3DHeroView(
            body = body,
            renderState = renderState,
            onEnsurePhotoRender = onEnsurePhotoRender,
            onRegenerate = onRegenerate,
            onExpandFullscreen = {},
            isFullscreenModal = true,
            onCloseFullscreen = onDismiss,
            modifier = Modifier.fillMaxSize()
        )
    }
}
