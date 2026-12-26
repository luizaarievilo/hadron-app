package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.astro.AstroFactsCatalog
import com.example.astro.AstroGlobeEngine
import com.example.astro.AstronomicalCatalog
import com.example.astro.CelestialBodySnapshot
import com.example.astro.CelestialKind
import com.example.ui.theme.PureWhite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Displays a continuously rotating, physically shaded, true-color 3D simulation of any
 * planet, Moon, Sun, star, or constellation.
 */
@Composable
fun RotatingAstro3DGlobe(
    body: CelestialBodySnapshot,
    isAutoRotating: Boolean,
    dragYawOffsetRad: Float,
    dragPitchOffsetRad: Float,
    zoom: Float,
    modifier: Modifier = Modifier
) {
    if (body.kind == CelestialKind.CONSTELLATION) {
        RotatingConstellation3DCanvas(
            body = body,
            isAutoRotating = isAutoRotating,
            dragYawOffsetRad = dragYawOffsetRad,
            dragPitchOffsetRad = dragPitchOffsetRad,
            zoom = zoom,
            modifier = modifier
        )
        return
    }

    val spec = remember(body.id, body.spectralOrPhase) { AstroGlobeEngine.specFor(body) }
    val globeSize = 232
    val pixelBuffer = remember(body.id) { IntArray(globeSize * globeSize) }
    val frontBitmap = remember(body.id) { Bitmap.createBitmap(globeSize, globeSize, Bitmap.Config.ARGB_8888) }
    val backBitmap = remember(body.id) { Bitmap.createBitmap(globeSize, globeSize, Bitmap.Config.ARGB_8888) }

    var texture by remember(body.id) { mutableStateOf<IntArray?>(null) }
    var activeBitmap by remember(body.id) { mutableStateOf<Bitmap?>(null) }
    var useFront by remember(body.id) { mutableStateOf(true) }
    var spinYawRad by remember(body.id) { mutableFloatStateOf(0.5f) }
    var shimmerPhase by remember(body.id) { mutableFloatStateOf(0f) }

    // Authentic Moon phase illumination direction
    val lightAngleRad = remember(body.id, body.illuminationPercent) {
        if (body.id == "moon") {
            val frac = ((body.illuminationPercent ?: 62) / 100f).coerceIn(0.08f, 1f)
            ((1f - frac) * PI.toFloat() * 0.92f).coerceIn(0.08f, 2.5f)
        } else {
            0.58f
        }
    }

    // Build equirectangular texture off the main thread once per body
    LaunchedEffect(body.id) {
        val generated = withContext(Dispatchers.Default) {
            AstroGlobeEngine.getOrCreateTexture(body)
        }
        texture = generated
    }

    // Smooth real-time 3D rotation loop using double-buffered Bitmaps
    LaunchedEffect(texture, isAutoRotating, dragYawOffsetRad, dragPitchOffsetRad, lightAngleRad) {
        val tex = texture ?: return@LaunchedEffect
        var lastNanos = 0L
        var lastRenderNanos = 0L
        var currentYaw = spinYawRad
        var currentShimmer = shimmerPhase

        // Render initial frame immediately
        val initialTarget = if (useFront) backBitmap else frontBitmap
        withContext(Dispatchers.Default) {
            AstroGlobeEngine.renderFrame(
                texture = tex,
                spec = spec,
                outPixels = pixelBuffer,
                outBitmap = initialTarget,
                size = globeSize,
                spinYawRad = currentYaw + dragYawOffsetRad,
                userPitchRad = (dragPitchOffsetRad + if (spec.hasRings) 0.34f else 0.10f).coerceIn(-0.95f, 0.95f),
                lightAngleRad = lightAngleRad,
                isUranusRings = body.id == "uranus"
            )
        }
        useFront = !useFront
        activeBitmap = initialTarget

        while (isAutoRotating) {
            val frameNanos = withFrameNanos { it }
            if (lastNanos == 0L) {
                lastNanos = frameNanos
                lastRenderNanos = frameNanos
                continue
            }
            val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.08f)
            lastNanos = frameNanos

            currentYaw += spec.spinSpeedRadPerSec * dt
            spinYawRad = currentYaw
            currentShimmer += dt * 1.4f
            shimmerPhase = currentShimmer

            // Cap software ray-cast at ~28fps for silky motion and zero thermal throttling
            if (frameNanos - lastRenderNanos >= 34_000_000L) {
                lastRenderNanos = frameNanos
                val target = if (useFront) backBitmap else frontBitmap
                val yawSnapshot = currentYaw + dragYawOffsetRad
                val pitchSnapshot = (dragPitchOffsetRad + if (spec.hasRings) 0.34f else 0.10f).coerceIn(-0.95f, 0.95f)
                withContext(Dispatchers.Default) {
                    AstroGlobeEngine.renderFrame(
                        texture = tex,
                        spec = spec,
                        outPixels = pixelBuffer,
                        outBitmap = target,
                        size = globeSize,
                        spinYawRad = yawSnapshot,
                        userPitchRad = pitchSnapshot,
                        lightAngleRad = lightAngleRad,
                        isUranusRings = body.id == "uranus"
                    )
                }
                useFront = !useFront
                activeBitmap = target
            }
        }
    }

    val coronaColor = remember(body.id, body.spectralOrPhase) {
        AstroFactsCatalog.realBodyColor(body)
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val drawSide = (min(size.width, size.height) * 0.94f * zoom)

            // Animated coronal plasma rays for Sun and stars
            if (spec.isSelfLuminous) {
                val baseR = drawSide * 0.42f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            coronaColor.copy(alpha = 0.45f),
                            coronaColor.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = baseR * 1.38f
                    ),
                    radius = baseR * 1.38f,
                    center = Offset(cx, cy)
                )
                val rayCount = 12
                for (i in 0 until rayCount) {
                    val angle = (i * (2.0 * PI / rayCount)) + shimmerPhase * 0.14
                    val pulse = 1.0f + sin(shimmerPhase * 1.7f + i * 1.3f) * 0.08f
                    val len = baseR * 1.24f * pulse
                    val start = Offset(
                        cx + (cos(angle) * baseR * 0.88f).toFloat(),
                        cy + (sin(angle) * baseR * 0.88f).toFloat()
                    )
                    val end = Offset(
                        cx + (cos(angle) * len).toFloat(),
                        cy + (sin(angle) * len).toFloat()
                    )
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(coronaColor.copy(alpha = 0.24f), Color.Transparent),
                            start = start,
                            end = end
                        ),
                        start = start,
                        end = end,
                        strokeWidth = 6f * zoom
                    )
                }
            }

            val bmp = activeBitmap ?: return@Canvas
            val img = bmp.asImageBitmap()
            val dstSize = drawSide.roundToInt().coerceAtLeast(1)
            val left = ((size.width - drawSide) * 0.5f).roundToInt()
            val top = ((size.height - drawSide) * 0.5f).roundToInt()
            drawImage(
                image = img,
                dstOffset = IntOffset(left, top),
                dstSize = IntSize(dstSize, dstSize)
            )
        }
    }
}

@Composable
private fun RotatingConstellation3DCanvas(
    body: CelestialBodySnapshot,
    isAutoRotating: Boolean,
    dragYawOffsetRad: Float,
    dragPitchOffsetRad: Float,
    zoom: Float,
    modifier: Modifier = Modifier
) {
    val constellation = remember(body.id) {
        AstronomicalCatalog.constellations.firstOrNull { "const_${it.id}" == body.id }
    } ?: return

    val starIds = remember(constellation) {
        constellation.segments.flatMap { listOf(it.first, it.second) }.toSet()
    }
    val stars = remember(starIds) {
        starIds.mapNotNull { AstronomicalCatalog.starById[it] }
    }
    if (stars.isEmpty()) return

    var autoYaw by remember(body.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(isAutoRotating, body.id) {
        var lastNanos = 0L
        while (isAutoRotating) {
            val now = withFrameNanos { it }
            if (lastNanos != 0L) {
                val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.08f)
                autoYaw += dt * 0.32f
            }
            lastNanos = now
        }
    }

    val normalizedCoords = remember(stars) {
        val ras = stars.map { it.raHours }
        val decs = stars.map { it.decDeg }
        val midRa = ((ras.minOrNull() ?: 0.0) + (ras.maxOrNull() ?: 1.0)) * 0.5
        val midDec = ((decs.minOrNull() ?: -1.0) + (decs.maxOrNull() ?: 1.0)) * 0.5
        val spanRa = ((ras.maxOrNull() ?: 1.0) - (ras.minOrNull() ?: 0.0)).coerceAtLeast(0.2)
        val spanDec = ((decs.maxOrNull() ?: 1.0) - (decs.minOrNull() ?: -1.0)).coerceAtLeast(2.0)
        val distVals = stars.map { it.distanceLy }
        val minDist = distVals.minOrNull() ?: 10.0
        val maxDist = (distVals.maxOrNull() ?: 100.0).coerceAtLeast(minDist + 1.0)

        stars.associate { s ->
            val x = -(((s.raHours - midRa) / spanRa) * 1.45).toFloat()
            val y = -(((s.decDeg - midDec) / spanDec) * 1.35).toFloat()
            val z = ((((s.distanceLy - minDist) / (maxDist - minDist)) - 0.5) * 1.15).toFloat()
            s.id to Triple(x, y, z)
        }
    }

    val starMap = remember(stars) { stars.associateBy { it.id } }

    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val scale = min(size.width, size.height) * 0.32f * zoom
        val yaw = autoYaw + dragYawOffsetRad
        val pitch = dragPitchOffsetRad.coerceIn(-0.9f, 0.9f)
        val cosY = cos(yaw)
        val sinY = sin(yaw)
        val cosP = cos(pitch)
        val sinP = sin(pitch)

        fun project(p: Triple<Float, Float, Float>): Triple<Float, Float, Float> {
            val rx = p.first * cosY + p.third * sinY
            val rz1 = -p.first * sinY + p.third * cosY
            val ry = p.second * cosP - rz1 * sinP
            val rz = p.second * sinP + rz1 * cosP
            val persp = 3.2f / (3.2f + rz).coerceAtLeast(1.2f)
            return Triple(cx + rx * scale * persp, cy + ry * scale * persp, rz)
        }

        val projected = normalizedCoords.mapValues { project(it.value) }

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(PureWhite.copy(alpha = 0.08f), Color.Transparent),
                center = Offset(cx, cy),
                radius = scale * 1.6f
            )
        )

        // Perspective lines with depth dimming
        for ((a, b) in constellation.segments) {
            val pa = projected[a] ?: continue
            val pb = projected[b] ?: continue
            val avgZ = (pa.third + pb.third) * 0.5f
            val alpha = (0.48f - avgZ * 0.22f).coerceIn(0.14f, 0.70f)
            drawLine(
                color = PureWhite.copy(alpha = alpha),
                start = Offset(pa.first, pa.second),
                end = Offset(pb.first, pb.second),
                strokeWidth = 2.0f
            )
        }

        // Depth-sorted stars in authentic spectral colors
        val sortedStars = stars.sortedByDescending { projected[it.id]?.third ?: 0f }
        for (star in sortedStars) {
            val pt = projected[star.id] ?: continue
            val depthScale = (1.1f - pt.third * 0.35f).coerceIn(0.65f, 1.45f)
            val color = AstroFactsCatalog.spectralColor(star.spectralType)
            val baseR = (4.5 - star.magnitude.coerceIn(-1.5, 4.0) * 0.65).coerceIn(2.6, 7.5).toFloat()
            val r = baseR * 1.35f * depthScale * zoom
            val alpha = (0.95f - pt.third * 0.25f).coerceIn(0.45f, 1f)
            drawCircle(color.copy(alpha = 0.28f * alpha), radius = r * 3.0f, center = Offset(pt.first, pt.second))
            drawCircle(color.copy(alpha = alpha), radius = r, center = Offset(pt.first, pt.second))
            drawCircle(PureWhite.copy(alpha = 0.85f * alpha), radius = r * 0.42f, center = Offset(pt.first, pt.second))
        }
    }
}
