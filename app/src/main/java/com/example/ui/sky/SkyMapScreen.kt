package com.example.ui.sky

import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.SensorsOff
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.astro.AstroFactsCatalog
import com.example.astro.AstroMath
import com.example.astro.AstronomicalCatalog
import com.example.astro.CelestialBodySnapshot
import com.example.astro.CelestialKind
import com.example.astro.EquatorialCoords
import com.example.astro.ObserverLocation
import com.example.astro.SkyOrientationTracker
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhite
import com.example.viewmodel.SkyFilters
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

private const val DEFAULT_FOV_DEG = 92.0
private const val MIN_FOV_DEG = 6.0
private const val MAX_FOV_DEG = 140.0

private data class BackgroundStar(
    val az: Double,
    val alt: Double,
    val alpha: Float,
    val radiusPx: Float,
    val revealZoom: Float
)

@Composable
fun SkyMapScreen(
    observer: ObserverLocation,
    epochMillis: Long,
    bodies: List<CelestialBodySnapshot>,
    selectedBody: CelestialBodySnapshot?,
    filters: SkyFilters,
    isFullscreen: Boolean,
    onToggleFullscreen: (Boolean) -> Unit,
    focusRequest: Pair<Double, Double>?,
    onFocusConsumed: () -> Unit,
    onSelectBody: (CelestialBodySnapshot?) -> Unit,
    onUpdateFilters: ((SkyFilters) -> SkyFilters) -> Unit,
    onRequestLocation: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenSettings: () -> Unit,
    bottomOverlayInsetDp: Int = 80
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    BackHandler(enabled = isFullscreen) {
        onToggleFullscreen(false)
    }

    var centerAz by remember { mutableDoubleStateOf(180.0) }
    var centerAlt by remember { mutableDoubleStateOf(22.0) }
    val fovAnim = remember { Animatable(DEFAULT_FOV_DEG.toFloat()) }
    val fovDeg = fovAnim.value.toDouble()
    val magnification by remember {
        derivedStateOf { (DEFAULT_FOV_DEG / fovDeg).coerceIn(0.65, 16.0) }
    }
    var canvasWidth by remember { mutableFloatStateOf(1f) }
    var canvasHeight by remember { mutableFloatStateOf(1f) }

    fun animateZoomTo(targetFov: Double) {
        val clamped = targetFov.coerceIn(MIN_FOV_DEG, MAX_FOV_DEG).toFloat()
        scope.launch {
            fovAnim.animateTo(
                targetValue = clamped,
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
            )
        }
    }

    val sensorTracker = remember(context) {
        SkyOrientationTracker(context) { az, alt ->
            centerAz = az
            centerAlt = alt
        }
    }
    val sensorAvailable = remember(sensorTracker) { sensorTracker.isAvailable }

    DisposableEffect(filters.sensorMode, sensorAvailable) {
        if (filters.sensorMode && sensorAvailable) {
            sensorTracker.start()
        } else {
            sensorTracker.stop()
        }
        onDispose { sensorTracker.stop() }
    }

    LaunchedEffect(focusRequest) {
        if (focusRequest != null) {
            centerAz = AstroMath.normalizeDeg(focusRequest.first)
            centerAlt = focusRequest.second.coerceIn(-45.0, 82.0)
            if (fovDeg > 48.0) {
                fovAnim.animateTo(38f, tween(340, easing = FastOutSlowInEasing))
            }
            onUpdateFilters { it.copy(sensorMode = false) }
            onFocusConsumed()
        }
    }

    // 600 seeded stars: 240 always visible, 360 deep-field stars reveal progressively as you zoom in
    val ambientStars = remember {
        val rng = Random(4219)
        List(600) { idx ->
            BackgroundStar(
                az = rng.nextDouble(0.0, 360.0),
                alt = rng.nextDouble(-20.0, 88.5),
                alpha = if (idx < 240) rng.nextFloat() * 0.48f + 0.14f else rng.nextFloat() * 0.40f + 0.10f,
                radiusPx = if (idx < 240) rng.nextFloat() * 1.5f + 0.6f else rng.nextFloat() * 1.1f + 0.45f,
                revealZoom = if (idx < 240) 0f else 1.25f + (idx - 240) / 360f * 4.5f
            )
        }
    }

    val jd = remember(epochMillis) { AstroMath.julianDateUtc(epochMillis) }
    val lst = remember(jd, observer.longitudeDeg) {
        AstroMath.localSiderealTimeHours(jd, observer.longitudeDeg)
    }
    val bodyById = remember(bodies) { bodies.associateBy { it.id } }

    // Find closest visible celestial body to the center optical crosshair when zoomed in
    val crosshairTarget by remember(bodies, centerAz, centerAlt, fovDeg, filters) {
        derivedStateOf {
            if (fovDeg > 72.0) return@derivedStateOf null
            var best: CelestialBodySnapshot? = null
            var bestAng = fovDeg * 0.22
            for (body in bodies) {
                if (body.kind == CelestialKind.EVENT) continue
                val allowed = when (body.kind) {
                    CelestialKind.STAR -> filters.showStars
                    CelestialKind.PLANET, CelestialKind.MOON -> filters.showPlanets
                    CelestialKind.CONSTELLATION -> filters.showConstellations
                    CelestialKind.EVENT -> false
                }
                if (!allowed) continue
                val dAz = AstroMath.deltaAngleDeg(body.horizontal.azimuthDeg, centerAz)
                val dAlt = body.horizontal.altitudeDeg - centerAlt
                val ang = hypot(dAz * kotlin.math.cos(Math.toRadians(centerAlt)), dAlt)
                if (ang < bestAng) {
                    bestAng = ang
                    best = body
                }
            }
            best
        }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // Full-bleed edge-to-edge optical sky dome with deep pinch zoom & double-tap inspect
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("sky_map_canvas")
                .pointerInput(filters.sensorMode) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (abs(zoom - 1f) > 0.002f) {
                            val next = (fovAnim.value / zoom).coerceIn(MIN_FOV_DEG.toFloat(), MAX_FOV_DEG.toFloat())
                            scope.launch { fovAnim.snapTo(next) }
                        }
                        if (!filters.sensorMode && (abs(pan.x) > 0.1f || abs(pan.y) > 0.1f)) {
                            val degPerPx = fovAnim.value / minOf(canvasWidth, canvasHeight).coerceAtLeast(1f)
                            centerAz = AstroMath.normalizeDeg(centerAz - pan.x * degPerPx * 0.72)
                            centerAlt = (centerAlt + pan.y * degPerPx * 0.72).coerceIn(-45.0, 86.0)
                        }
                    }
                }
                .pointerInput(bodies, centerAz, centerAlt, fovDeg, filters) {
                    detectTapGestures(
                        onTap = { offset ->
                            var closest: CelestialBodySnapshot? = null
                            var bestDist = 78f
                            for (body in bodies) {
                                val visibleByFilter = when (body.kind) {
                                    CelestialKind.STAR -> filters.showStars
                                    CelestialKind.PLANET, CelestialKind.MOON -> filters.showPlanets
                                    CelestialKind.CONSTELLATION -> filters.showConstellations
                                    CelestialKind.EVENT -> false
                                }
                                if (!visibleByFilter) continue
                                val pt = AstroMath.projectToScreen(
                                    body.horizontal.azimuthDeg,
                                    body.horizontal.altitudeDeg,
                                    centerAz,
                                    centerAlt,
                                    size.width.toFloat(),
                                    size.height.toFloat(),
                                    fovDeg
                                ) ?: continue
                                val d = hypot(pt.x - offset.x, pt.y - offset.y)
                                if (d < bestDist) {
                                    bestDist = d
                                    closest = body
                                }
                            }
                            onSelectBody(closest)
                        },
                        onDoubleTap = { offset ->
                            if (fovDeg <= 15.0) {
                                animateZoomTo(DEFAULT_FOV_DEG)
                            } else {
                                if (!filters.sensorMode) {
                                    val degPerPx = fovDeg / minOf(size.width, size.height).coerceAtLeast(1)
                                    val dx = offset.x - size.width * 0.5f
                                    val dy = offset.y - size.height * 0.5f
                                    centerAz = AstroMath.normalizeDeg(centerAz + dx * degPerPx * 0.65)
                                    centerAlt = (centerAlt - dy * degPerPx * 0.65).coerceIn(-45.0, 86.0)
                                }
                                animateZoomTo(fovDeg * 0.50)
                            }
                        }
                    )
                }
        ) {
            canvasWidth = size.width
            canvasHeight = size.height

            val zoomFactor = (DEFAULT_FOV_DEG / fovDeg).toFloat().coerceIn(0.65f, 16f)
            val discScale = (1f + (zoomFactor - 1f) * 0.12f).coerceIn(0.9f, 2.35f)

            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF141414), ObsidianVoid),
                    center = Offset(size.width * 0.5f, size.height * 0.42f),
                    radius = size.maxDimension * 0.85f
                )
            )

            val labelPaint = Paint().apply {
                isAntiAlias = true
                color = android.graphics.Color.argb(228, 255, 255, 255)
                textSize = 25f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            }
            val subLabelPaint = Paint().apply {
                isAntiAlias = true
                color = android.graphics.Color.argb(150, 255, 255, 255)
                textSize = 19f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            }
            val constellationPaint = Paint().apply {
                isAntiAlias = true
                color = android.graphics.Color.argb(128, 255, 255, 255)
                textSize = 22f
                letterSpacing = 0.14f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            val cardinalPaint = Paint().apply {
                isAntiAlias = true
                color = android.graphics.Color.argb(235, 255, 255, 255)
                textSize = 27f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }

            // 1. Alt/Az Precision Grid (refines dynamically as you zoom in)
            if (filters.showGrid) {
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 11f), 0f)
                val altRings = when {
                    fovDeg < 22.0 -> (5..85 step 5).map { it.toDouble() }
                    fovDeg < 55.0 -> (10..80 step 10).map { it.toDouble() }
                    else -> listOf(15.0, 30.0, 45.0, 60.0, 75.0)
                }
                val azStepDeg = when {
                    fovDeg < 22.0 -> 5
                    fovDeg < 55.0 -> 15
                    else -> 45
                }
                for (altRing in altRings) {
                    var prev: Offset? = null
                    for (azStep in 0..360 step 4) {
                        val pt = AstroMath.projectToScreen(
                            azStep.toDouble(), altRing, centerAz, centerAlt,
                            size.width, size.height, fovDeg
                        )
                        if (pt != null) {
                            val curr = Offset(pt.x, pt.y)
                            val p = prev
                            if (p != null && hypot(curr.x - p.x, curr.y - p.y) < size.width * 0.45f) {
                                drawLine(
                                    color = PureWhite.copy(alpha = if (altRing % 15.0 == 0.0) 0.09f else 0.05f),
                                    start = p,
                                    end = curr,
                                    strokeWidth = 1f,
                                    pathEffect = dashEffect
                                )
                            }
                            prev = curr
                        } else {
                            prev = null
                        }
                    }
                }

                for (azLine in 0 until 360 step azStepDeg) {
                    var prev: Offset? = null
                    for (altStep in 0..85 step 4) {
                        val pt = AstroMath.projectToScreen(
                            azLine.toDouble(), altStep.toDouble(), centerAz, centerAlt,
                            size.width, size.height, fovDeg
                        )
                        if (pt != null) {
                            val curr = Offset(pt.x, pt.y)
                            val p = prev
                            if (p != null && hypot(curr.x - p.x, curr.y - p.y) < size.height * 0.45f) {
                                drawLine(
                                    color = PureWhite.copy(alpha = if (azLine % 45 == 0) 0.08f else 0.045f),
                                    start = p,
                                    end = curr,
                                    strokeWidth = 1f
                                )
                            }
                            prev = curr
                        } else {
                            prev = null
                        }
                    }
                }
            }

            // 2. Crisp Horizon & Cardinal Points
            run {
                var prev: Offset? = null
                for (azStep in 0..360 step 3) {
                    val pt = AstroMath.projectToScreen(
                        azStep.toDouble(), 0.0, centerAz, centerAlt,
                        size.width, size.height, fovDeg
                    )
                    if (pt != null) {
                        val curr = Offset(pt.x, pt.y)
                        val p = prev
                        if (p != null && hypot(curr.x - p.x, curr.y - p.y) < size.width * 0.4f) {
                            drawLine(
                                color = PureWhite.copy(alpha = 0.44f),
                                start = p,
                                end = curr,
                                strokeWidth = 1.6f
                            )
                        }
                        prev = curr
                    } else {
                        prev = null
                    }
                }

                val cardinals = listOf(
                    0.0 to "N", 45.0 to "NE", 90.0 to "L", 135.0 to "SE",
                    180.0 to "S", 225.0 to "SO", 270.0 to "O", 315.0 to "NO"
                )
                for ((az, label) in cardinals) {
                    val pt = AstroMath.projectToScreen(
                        az, 0.0, centerAz, centerAlt, size.width, size.height, fovDeg
                    ) ?: continue
                    if (pt.x in 24f..(size.width - 24f) && pt.y in 60f..(size.height - 60f)) {
                        drawCircle(PureWhite.copy(alpha = 0.58f), radius = 3.5f, center = Offset(pt.x, pt.y))
                        drawContext.canvas.nativeCanvas.drawText(label, pt.x, pt.y + 32f, cardinalPaint)
                    }
                }
            }

            // 3. Ambient & Deep-Field Background Stars (more stars fade in as zoom increases)
            if (filters.showStars) {
                for (star in ambientStars) {
                    if (zoomFactor < star.revealZoom) continue
                    val pt = AstroMath.projectToScreen(
                        star.az, star.alt, centerAz, centerAlt,
                        size.width, size.height, fovDeg
                    ) ?: continue
                    val belowFactor = if (star.alt < 0) 0.30f else 1f
                    val revealFade = if (star.revealZoom <= 0f) 1f else ((zoomFactor - star.revealZoom) / 0.8f).coerceIn(0f, 1f)
                    drawCircle(
                        color = PureWhite.copy(alpha = star.alpha * belowFactor * revealFade),
                        radius = star.radiusPx * (1f + (discScale - 1f) * 0.25f),
                        center = Offset(pt.x, pt.y)
                    )
                }
            }

            // 4. Constellation Lines
            if (filters.showConstellations) {
                for (constellation in AstronomicalCatalog.constellations) {
                    for ((fromId, toId) in constellation.segments) {
                        val fromBody = bodyById[fromId] ?: continue
                        val toBody = bodyById[toId] ?: continue
                        val p1 = AstroMath.projectToScreen(
                            fromBody.horizontal.azimuthDeg, fromBody.horizontal.altitudeDeg,
                            centerAz, centerAlt, size.width, size.height, fovDeg
                        ) ?: continue
                        val p2 = AstroMath.projectToScreen(
                            toBody.horizontal.azimuthDeg, toBody.horizontal.altitudeDeg,
                            centerAz, centerAlt, size.width, size.height, fovDeg
                        ) ?: continue
                        val isSelectedConst = selectedBody?.id == "const_${constellation.id}"
                        drawLine(
                            color = PureWhite.copy(alpha = if (isSelectedConst) 0.85f else 0.30f),
                            start = Offset(p1.x, p1.y),
                            end = Offset(p2.x, p2.y),
                            strokeWidth = if (isSelectedConst) 2.2f else 1.25f
                        )
                    }
                    if (filters.showLabels) {
                        val cEq = EquatorialCoords(constellation.centerRaHours, constellation.centerDecDeg)
                        val cHor = AstroMath.equatorialToHorizontal(cEq, jd, observer)
                        val pt = AstroMath.projectToScreen(
                            cHor.azimuthDeg, cHor.altitudeDeg,
                            centerAz, centerAlt, size.width, size.height, fovDeg
                        )
                        if (pt != null && pt.x in 40f..(size.width - 40f) && pt.y in 60f..(size.height - 60f)) {
                            drawContext.canvas.nativeCanvas.drawText(
                                constellation.name.uppercase(),
                                pt.x,
                                pt.y,
                                constellationPaint
                            )
                        }
                    }
                }
            }

            // 5. Catalog Stars (spectral colors + progressive labels/details on zoom)
            if (filters.showStars) {
                val labelMagCutoff = when {
                    fovDeg < 30.0 -> 4.2
                    fovDeg < 58.0 -> 2.4
                    else -> 1.35
                }
                val showStarDetails = fovDeg < 38.0
                for (star in bodies) {
                    if (star.kind != CelestialKind.STAR || star.id == "sun") continue
                    val pt = AstroMath.projectToScreen(
                        star.horizontal.azimuthDeg, star.horizontal.altitudeDeg,
                        centerAz, centerAlt, size.width, size.height, fovDeg
                    ) ?: continue
                    val starColor = AstroFactsCatalog.realBodyColor(star)
                    val magScale = (2.8 - star.magnitude.coerceIn(-1.5, 4.0) * 0.45).coerceIn(1.1, 4.3)
                    val radius = (magScale * 1.95 * (1f + (discScale - 1f) * 0.32f)).toFloat()
                    val alpha = if (star.horizontal.altitudeDeg < 0) 0.35f else 1f
                    drawCircle(
                        color = starColor.copy(alpha = 0.28f * alpha),
                        radius = radius * 2.9f,
                        center = Offset(pt.x, pt.y)
                    )
                    drawCircle(
                        color = starColor.copy(alpha = alpha),
                        radius = radius,
                        center = Offset(pt.x, pt.y)
                    )
                    drawCircle(
                        color = PureWhite.copy(alpha = 0.72f * alpha),
                        radius = radius * 0.42f,
                        center = Offset(pt.x, pt.y)
                    )
                    if (filters.showLabels && star.magnitude <= labelMagCutoff && pt.x in 18f..(size.width - 80f) && pt.y in 40f..(size.height - 40f)) {
                        labelPaint.alpha = (224 * alpha).toInt()
                        drawContext.canvas.nativeCanvas.drawText(star.name, pt.x + radius + 8f, pt.y + 5f, labelPaint)
                        if (showStarDetails) {
                            subLabelPaint.alpha = (172 * alpha).toInt()
                            val detailText = "${star.spectralOrPhase} · Mag ${"%.1f".format(star.magnitude)}"
                            drawContext.canvas.nativeCanvas.drawText(detailText, pt.x + radius + 8f, pt.y + 26f, subLabelPaint)
                        }
                    }
                }
            }

            // 6. Solar System Bodies (Sun, Moon with phase, Saturn with rings, Planets)
            if (filters.showPlanets) {
                for (body in bodies) {
                    if (body.kind != CelestialKind.PLANET && body.kind != CelestialKind.MOON && body.id != "sun") continue
                    val pt = AstroMath.projectToScreen(
                        body.horizontal.azimuthDeg, body.horizontal.altitudeDeg,
                        centerAz, centerAlt, size.width, size.height, fovDeg
                    ) ?: continue
                    val alpha = if (body.horizontal.altitudeDeg < 0) 0.42f else 1f
                    val center = Offset(pt.x, pt.y)

                    val bodyColor = AstroFactsCatalog.realBodyColor(body)
                    when (body.id) {
                        "sun" -> {
                            drawCircle(Color(0xFFFFB74D).copy(alpha = 0.24f * alpha), radius = 32f * discScale, center = center)
                            drawCircle(Color(0xFFFFE082).copy(alpha = 0.42f * alpha), radius = 19f * discScale, center = center)
                            drawCircle(bodyColor.copy(alpha = alpha), radius = 12f * discScale, center = center)
                            drawCircle(Color(0xFFFFF8E1).copy(alpha = 0.9f * alpha), radius = 8.5f * discScale, center = center)
                        }
                        "moon" -> {
                            val r = 14f * discScale
                            drawCircle(bodyColor.copy(alpha = 0.18f * alpha), radius = r * 1.95f, center = center)
                            drawCircle(Color(0xFF1A1A1F).copy(alpha = alpha), radius = r, center = center)
                            val illumFrac = ((body.illuminationPercent ?: 50) / 100f).coerceIn(0f, 1f)
                            if (illumFrac > 0.03f) {
                                drawArc(
                                    color = Color(0xFFE7E8EC).copy(alpha = alpha),
                                    startAngle = -90f,
                                    sweepAngle = 180f,
                                    useCenter = true,
                                    topLeft = Offset(center.x - r, center.y - r),
                                    size = Size(r * 2f, r * 2f)
                                )
                                val k = abs(illumFrac - 0.5f) * 2f
                                val rx = r * k
                                val ovalColor = if (illumFrac >= 0.5f) Color(0xFFE7E8EC).copy(alpha = alpha) else Color(0xFF1A1A1F).copy(alpha = alpha)
                                if (rx > 0.5f) {
                                    drawOval(
                                        color = ovalColor,
                                        topLeft = Offset(center.x - rx, center.y - r),
                                        size = Size(rx * 2f, r * 2f)
                                    )
                                }
                            }
                            drawCircle(Color(0xFFECEEF2).copy(alpha = 0.85f * alpha), radius = r, center = center, style = Stroke(1.3f))
                        }
                        "saturn" -> {
                            val r = 7.0f * discScale
                            drawCircle(bodyColor.copy(alpha = 0.20f * alpha), radius = 17f * discScale, center = center)
                            drawCircle(bodyColor.copy(alpha = alpha), radius = r, center = center)
                            drawOval(
                                color = Color(0xFFDCC9A3).copy(alpha = 0.90f * alpha),
                                topLeft = Offset(center.x - 15.5f * discScale, center.y - 3.9f * discScale),
                                size = Size(31f * discScale, 7.8f * discScale),
                                style = Stroke(1.7f)
                            )
                        }
                        "uranus" -> {
                            val r = 6.2f * discScale
                            drawCircle(bodyColor.copy(alpha = 0.22f * alpha), radius = 15f * discScale, center = center)
                            drawCircle(bodyColor.copy(alpha = alpha), radius = r, center = center)
                            drawOval(
                                color = bodyColor.copy(alpha = 0.45f * alpha),
                                topLeft = Offset(center.x - 3.2f * discScale, center.y - 12f * discScale),
                                size = Size(6.4f * discScale, 24f * discScale),
                                style = Stroke(1.0f)
                            )
                        }
                        else -> {
                            drawCircle(bodyColor.copy(alpha = 0.24f * alpha), radius = 16.5f * discScale, center = center)
                            drawCircle(bodyColor.copy(alpha = alpha), radius = 6.4f * discScale, center = center)
                            drawCircle(bodyColor.copy(alpha = 0.55f * alpha), radius = 10.5f * discScale, center = center, style = Stroke(1f))
                        }
                    }

                    if (filters.showLabels && pt.x in 16f..(size.width - 80f) && pt.y in 40f..(size.height - 40f)) {
                        val labelOffset = 14f * discScale + 8f
                        labelPaint.alpha = (245 * alpha).toInt()
                        drawContext.canvas.nativeCanvas.drawText(
                            body.name.uppercase(),
                            pt.x + labelOffset,
                            pt.y + 5f,
                            labelPaint
                        )
                        if (fovDeg < 46.0) {
                            subLabelPaint.alpha = (185 * alpha).toInt()
                            drawContext.canvas.nativeCanvas.drawText(
                                "${body.distanceLabel} · Mag ${"%.1f".format(body.magnitude)}",
                                pt.x + labelOffset,
                                pt.y + 26f,
                                subLabelPaint
                            )
                        }
                    }
                }
            }

            // 7. Selected Target Locking Reticle
            if (selectedBody != null) {
                val selPt = AstroMath.projectToScreen(
                    selectedBody.horizontal.azimuthDeg, selectedBody.horizontal.altitudeDeg,
                    centerAz, centerAlt, size.width, size.height, fovDeg
                )
                if (selPt != null) {
                    val c = Offset(selPt.x, selPt.y)
                    val rr = 24f * (1f + (discScale - 1f) * 0.45f)
                    drawCircle(PureWhite, radius = rr, center = c, style = Stroke(1.6f))
                    drawLine(PureWhite, Offset(c.x - rr - 9f, c.y), Offset(c.x - rr + 5f, c.y), 1.6f)
                    drawLine(PureWhite, Offset(c.x + rr - 5f, c.y), Offset(c.x + rr + 9f, c.y), 1.6f)
                    drawLine(PureWhite, Offset(c.x, c.y - rr - 9f), Offset(c.x, c.y - rr + 5f), 1.6f)
                    drawLine(PureWhite, Offset(c.x, c.y + rr - 5f), Offset(c.x, c.y + rr + 9f), 1.6f)
                }
            }

            // 8. Center Precision Crosshair (adds subtle optical scope ring when magnified)
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            if (fovDeg < 55.0) {
                drawCircle(
                    color = PureWhite.copy(alpha = 0.14f),
                    radius = 28f,
                    center = Offset(cx, cy),
                    style = Stroke(1f)
                )
            }
            drawLine(PureWhite.copy(alpha = 0.30f), Offset(cx - 12f, cy), Offset(cx - 4f, cy), 1f)
            drawLine(PureWhite.copy(alpha = 0.30f), Offset(cx + 4f, cy), Offset(cx + 12f, cy), 1f)
            drawLine(PureWhite.copy(alpha = 0.30f), Offset(cx, cy - 12f), Offset(cx, cy - 4f), 1f)
            drawLine(PureWhite.copy(alpha = 0.30f), Offset(cx, cy + 4f), Offset(cx, cy + 12f), 1f)
        }

        // Subtle top & bottom gradient scrims for crisp legibility over stars
        AnimatedVisibility(
            visible = !isFullscreen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(statusBarTop + 120.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to ObsidianVoid.copy(alpha = 0.78f),
                            1f to Color.Transparent
                        )
                    )
            )
        }

        AnimatedVisibility(
            visible = !isFullscreen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(navBarBottom + bottomOverlayInsetDp.dp + 76.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to ObsidianVoid.copy(alpha = 0.85f)
                        )
                    )
            )
        }

        // Floating HUD Top Overlay (Hidden in pure fullscreen mode)
        AnimatedVisibility(
            visible = !isFullscreen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = statusBarTop + 8.dp, start = 16.dp, end = 12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_hadron_logo)
                    } else {
                        null
                    }
                    AsyncImage(
                        model = R.drawable.img_hadron_logo,
                        contentDescription = stringResource(R.string.app_name),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.tint(PureWhite),
                        modifier = Modifier
                            .size(width = 96.dp, height = 22.dp)
                            .testTag("hadron_sky_logo")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FloatingSkyIconButton(
                            onClick = onOpenCamera,
                            contentDescription = stringResource(R.string.cd_open_camera),
                            icon = Icons.Outlined.CameraAlt,
                            testTag = "open_astro_camera_button"
                        )
                        FloatingSkyIconButton(
                            onClick = onRequestLocation,
                            contentDescription = stringResource(R.string.cd_refresh_location),
                            icon = Icons.Outlined.MyLocation,
                            testTag = "refresh_location_button"
                        )
                        FloatingSkyIconButton(
                            onClick = { onToggleFullscreen(true) },
                            contentDescription = "Tela cheia",
                            icon = Icons.Outlined.Fullscreen,
                            testTag = "enter_fullscreen_button"
                        )
                        FloatingSkyIconButton(
                            onClick = onOpenSettings,
                            contentDescription = stringResource(R.string.cd_app_profile),
                            icon = Icons.Outlined.Tune,
                            testTag = "sky_settings_button"
                        )
                    }
                }

                // Compact live coordinates pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = ObsidianVoid.copy(alpha = 0.62f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.22f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Explore,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "AZ ${"%.0f".format(centerAz)}° ${AstroMath.cardinalDirection(centerAz)}  ·  ALT ${"%.0f".format(centerAlt)}°  ·  FOV ${"%.0f".format(fovDeg)}°",
                                style = MaterialTheme.typography.labelSmall,
                                color = PureWhite
                            )
                        }
                    }

                    Text(
                        text = observer.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite.copy(alpha = 0.66f),
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }

                // Tappable optical crosshair target badge when zoomed into a sky region
                AnimatedVisibility(
                    visible = crosshairTarget != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    crosshairTarget?.let { target ->
                        Surface(
                            color = ObsidianVoid.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onSelectBody(target) }
                                .testTag("crosshair_target_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(AstroFactsCatalog.realBodyColor(target), CircleShape)
                                )
                                Text(
                                    text = "${target.name.uppercase()}  ·  MAG ${"%.1f".format(target.magnitude)}  ·  VER 3D",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PureWhite
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating Right-Side Optical Zoom & Orientation Controls
        AnimatedVisibility(
            visible = !isFullscreen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FloatingSkyIconButton(
                    onClick = { animateZoomTo(fovDeg * 0.68) },
                    contentDescription = "Ampliar mapa estelar",
                    icon = Icons.Outlined.Add,
                    testTag = "zoom_in_sky_button"
                )
                Surface(
                    color = ObsidianVoid.copy(alpha = 0.68f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.24f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { animateZoomTo(DEFAULT_FOV_DEG) }
                        .testTag("zoom_level_badge")
                ) {
                    Text(
                        text = "${"%.1f".format(magnification)}×",
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
                FloatingSkyIconButton(
                    onClick = { animateZoomTo(fovDeg / 0.68) },
                    contentDescription = "Reduzir ampliação do mapa",
                    icon = Icons.Outlined.Remove,
                    testTag = "zoom_out_sky_button"
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (sensorAvailable) {
                    FloatingSkyIconButton(
                        onClick = { onUpdateFilters { it.copy(sensorMode = !it.sensorMode) } },
                        contentDescription = stringResource(R.string.cd_toggle_sensor),
                        icon = if (filters.sensorMode) Icons.Outlined.Sensors else Icons.Outlined.SensorsOff,
                        inverted = filters.sensorMode,
                        testTag = "toggle_sensor_button"
                    )
                }
                FloatingSkyIconButton(
                    onClick = {
                        onUpdateFilters { it.copy(sensorMode = false) }
                        centerAz = 180.0
                        centerAlt = 22.0
                        animateZoomTo(DEFAULT_FOV_DEG)
                    },
                    contentDescription = stringResource(R.string.cd_recenter_sky),
                    icon = Icons.Outlined.CenterFocusWeak,
                    testTag = "recenter_sky_button"
                )
            }
        }

        // Pure Fullscreen Exit Button (only visible when HUD is hidden)
        AnimatedVisibility(
            visible = isFullscreen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = statusBarTop + 10.dp, end = 12.dp)
        ) {
            FloatingSkyIconButton(
                onClick = { onToggleFullscreen(false) },
                contentDescription = "Sair da tela cheia",
                icon = Icons.Outlined.FullscreenExit,
                testTag = "exit_fullscreen_button"
            )
        }

        // Floating Bottom Filter Pills above bottom navigation bar
        AnimatedVisibility(
            visible = !isFullscreen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = navBarBottom + bottomOverlayInsetDp.dp + 10.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FloatingSkyFilterPill("Estrelas", filters.showStars) {
                        onUpdateFilters { it.copy(showStars = !it.showStars) }
                    }
                    FloatingSkyFilterPill("Constelações", filters.showConstellations) {
                        onUpdateFilters { it.copy(showConstellations = !it.showConstellations) }
                    }
                    FloatingSkyFilterPill("Planetas", filters.showPlanets) {
                        onUpdateFilters { it.copy(showPlanets = !it.showPlanets) }
                    }
                    FloatingSkyFilterPill("Grade", filters.showGrid) {
                        onUpdateFilters { it.copy(showGrid = !it.showGrid) }
                    }
                    FloatingSkyFilterPill("Nomes", filters.showLabels) {
                        onUpdateFilters { it.copy(showLabels = !it.showLabels) }
                    }
                }
                Spacer(modifier = Modifier.height(0.dp))
            }
        }
    }
}

@Composable
private fun FloatingSkyIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    inverted: Boolean = false,
    testTag: String
) {
    Surface(
        color = if (inverted) PureWhite else ObsidianVoid.copy(alpha = 0.56f),
        shape = CircleShape,
        border = BorderStroke(1.dp, if (inverted) PureWhite else PureWhite.copy(alpha = 0.24f))
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (inverted) ObsidianVoid else PureWhite,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun FloatingSkyFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) PureWhite else ObsidianVoid.copy(alpha = 0.60f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, if (selected) PureWhite else PureWhite.copy(alpha = 0.26f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) ObsidianVoid else PureWhite
            )
        }
    }
}
