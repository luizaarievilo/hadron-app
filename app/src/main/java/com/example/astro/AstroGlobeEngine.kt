package com.example.astro

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class GlobePhysicsSpec(
    val axialTiltDeg: Float,
    val spinSpeedRadPerSec: Float, // negative = retrograde (e.g., Venus)
    val rimColorRgb: Triple<Float, Float, Float>,
    val rimIntensity: Float,
    val isSelfLuminous: Boolean = false,
    val hasRings: Boolean = false,
    val ringInnerRadius: Float = 1.28f,
    val ringOuterRadius: Float = 2.22f,
    val terminatorSoftness: Float = 0.22f,
    val ambientLight: Float = 0.08f
)

/**
 * Pure-Kotlin real-time 3D celestial globe engine.
 * Generates high-detail procedural equirectangular textures in authentic astronomical colors
 * and renders a smoothly rotating, axially tilted, shadowed 3D sphere (with depth-sorted rings
 * for Saturn and Uranus) using zero per-frame allocations.
 */
object AstroGlobeEngine {

    private const val TEX_W = 512
    private const val TEX_H = 256
    private const val TWO_PI = (PI * 2.0).toFloat()

    private val textureCache = mutableMapOf<String, IntArray>()

    fun specFor(body: CelestialBodySnapshot): GlobePhysicsSpec = when (body.id) {
        "sun" -> GlobePhysicsSpec(
            axialTiltDeg = 7.25f,
            spinSpeedRadPerSec = 0.26f,
            rimColorRgb = Triple(1.0f, 0.72f, 0.24f),
            rimIntensity = 0.95f,
            isSelfLuminous = true
        )
        "moon" -> GlobePhysicsSpec(
            axialTiltDeg = 6.68f,
            spinSpeedRadPerSec = 0.28f,
            rimColorRgb = Triple(0.84f, 0.86f, 0.92f),
            rimIntensity = 0.14f,
            terminatorSoftness = 0.05f,
            ambientLight = 0.04f
        )
        "mercury" -> GlobePhysicsSpec(
            axialTiltDeg = 0.03f,
            spinSpeedRadPerSec = 0.24f,
            rimColorRgb = Triple(0.76f, 0.73f, 0.70f),
            rimIntensity = 0.12f,
            terminatorSoftness = 0.05f,
            ambientLight = 0.05f
        )
        "venus" -> GlobePhysicsSpec(
            axialTiltDeg = 177.4f,
            spinSpeedRadPerSec = -0.20f, // Retrograde rotation
            rimColorRgb = Triple(0.98f, 0.88f, 0.66f),
            rimIntensity = 0.56f,
            terminatorSoftness = 0.34f,
            ambientLight = 0.10f
        )
        "mars" -> GlobePhysicsSpec(
            axialTiltDeg = 25.19f,
            spinSpeedRadPerSec = 0.42f,
            rimColorRgb = Triple(0.94f, 0.58f, 0.38f),
            rimIntensity = 0.34f,
            terminatorSoftness = 0.14f,
            ambientLight = 0.06f
        )
        "jupiter" -> GlobePhysicsSpec(
            axialTiltDeg = 3.13f,
            spinSpeedRadPerSec = 0.62f, // Fastest spin in Solar System
            rimColorRgb = Triple(0.78f, 0.84f, 0.94f),
            rimIntensity = 0.28f,
            terminatorSoftness = 0.22f,
            ambientLight = 0.09f
        )
        "saturn" -> GlobePhysicsSpec(
            axialTiltDeg = 26.73f,
            spinSpeedRadPerSec = 0.54f,
            rimColorRgb = Triple(0.94f, 0.86f, 0.66f),
            rimIntensity = 0.28f,
            hasRings = true,
            ringInnerRadius = 1.28f,
            ringOuterRadius = 2.26f,
            terminatorSoftness = 0.22f,
            ambientLight = 0.09f
        )
        "uranus" -> GlobePhysicsSpec(
            axialTiltDeg = 97.77f, // Rolls sideways
            spinSpeedRadPerSec = -0.40f,
            rimColorRgb = Triple(0.62f, 0.92f, 0.95f),
            rimIntensity = 0.44f,
            hasRings = true,
            ringInnerRadius = 1.48f,
            ringOuterRadius = 1.92f,
            terminatorSoftness = 0.26f,
            ambientLight = 0.10f
        )
        "neptune" -> GlobePhysicsSpec(
            axialTiltDeg = 28.32f,
            spinSpeedRadPerSec = 0.46f,
            rimColorRgb = Triple(0.38f, 0.64f, 1.0f),
            rimIntensity = 0.52f,
            terminatorSoftness = 0.24f,
            ambientLight = 0.09f
        )
        else -> {
            val c = AstroFactsCatalog.realBodyColor(body)
            GlobePhysicsSpec(
                axialTiltDeg = 12f,
                spinSpeedRadPerSec = 0.30f,
                rimColorRgb = Triple(c.red, c.green, c.blue),
                rimIntensity = 0.92f,
                isSelfLuminous = true
            )
        }
    }

    fun getOrCreateTexture(body: CelestialBodySnapshot): IntArray {
        val key = if (body.kind == CelestialKind.STAR && body.id != "sun") {
            "star_${body.spectralOrPhase.firstOrNull()?.uppercaseChar() ?: 'G'}_${body.id}"
        } else {
            body.id
        }
        synchronized(textureCache) {
            textureCache[key]?.let { return it }
        }
        val tex = buildEquirectangularTexture(body)
        synchronized(textureCache) {
            if (textureCache.size > 24) textureCache.clear()
            textureCache[key] = tex
        }
        return tex
    }

    fun renderFrame(
        texture: IntArray,
        spec: GlobePhysicsSpec,
        outPixels: IntArray,
        outBitmap: Bitmap,
        size: Int,
        spinYawRad: Float,
        userPitchRad: Float,
        lightAngleRad: Float = 0.62f,
        isUranusRings: Boolean = false
    ) {
        val sphereRadiusPx = if (spec.hasRings) size * 0.24f else size * 0.415f
        val invR = 1f / sphereRadiusPx
        val cx = size * 0.5f
        val cy = size * 0.5f

        val tiltRad = Math.toRadians(spec.axialTiltDeg.toDouble()).toFloat()
        val cosTilt = cos(tiltRad)
        val sinTilt = sin(tiltRad)
        val cosPitch = cos(userPitchRad)
        val sinPitch = sin(userPitchRad)

        // Sunlight direction in view space (normalized)
        val lxRaw = sin(lightAngleRad) * 0.94f
        val lyRaw = -0.22f
        val lzRaw = cos(lightAngleRad)
        val lLen = sqrt(lxRaw * lxRaw + lyRaw * lyRaw + lzRaw * lzRaw)
        val lx = lxRaw / lLen
        val ly = lyRaw / lLen
        val lz = lzRaw / lLen

        val rIn = spec.ringInnerRadius
        val rOut = spec.ringOuterRadius
        val rInSq = rIn * rIn
        val rOutSq = rOut * rOut

        // Ring plane normal in view space is local Y axis transformed by tilt and pitch
        // Local (0,1,0) -> tilt around Z: (-sinTilt, cosTilt, 0) -> pitch around X: (-sinTilt, cosTilt*cosPitch, cosTilt*sinPitch)
        val rnx = -sinTilt
        val rny = cosTilt * cosPitch
        val rnz = cosTilt * sinPitch

        // Transform light direction to planet local space for accurate ring shadow test
        val llY1 = ly * cosPitch + lz * sinPitch
        val llZ = -ly * sinPitch + lz * cosPitch
        val llX = lx
        val sunLocX = llX * cosTilt + llY1 * sinTilt
        val sunLocY = -llX * sinTilt + llY1 * cosTilt
        val sunLocZ = llZ

        val edgeFeather = 1.6f * invR

        for (py in 0 until size) {
            val vy = (py - cy) * invR
            val rowOff = py * size
            for (px in 0 until size) {
                val vx = (px - cx) * invR
                val distSq = vx * vx + vy * vy
                val hitSphere = distSq <= (1f + edgeFeather) * (1f + edgeFeather)

                // Intersect orthographic ray (vx, vy, t) with ring plane passing through origin
                var ringFrontR = 0f
                var ringFrontG = 0f
                var ringFrontB = 0f
                var ringFrontA = 0f
                var ringBackR = 0f
                var ringBackG = 0f
                var ringBackB = 0f
                var ringBackA = 0f

                if (spec.hasRings && abs(rnz) > 0.03f) {
                    val tz = -(rnx * vx + rny * vy) / rnz
                    val r2 = vx * vx + vy * vy + tz * tz
                    if (r2 in rInSq..rOutSq) {
                        val ringRad = sqrt(r2)
                        val tNorm = ((ringRad - rIn) / (rOut - rIn)).coerceIn(0f, 1f)
                        val (rr, rg, bb, alpha) = sampleRingColor(tNorm, isUranusRings)
                        if (alpha > 0.01f) {
                            // Exact planet shadow cast onto the ring plane
                            val rpY1 = vy * cosPitch + tz * sinPitch
                            val rpZ = -vy * sinPitch + tz * cosPitch
                            val rpX = vx
                            val pLocX = rpX * cosTilt + rpY1 * sinTilt
                            val pLocY = -rpX * sinTilt + rpY1 * cosTilt
                            val pLocZ = rpZ

                            // Check ray from ring point toward sun against unit sphere
                            val b = 2f * (pLocX * sunLocX + pLocY * sunLocY + pLocZ * sunLocZ)
                            val c = (pLocX * pLocX + pLocY * pLocY + pLocZ * pLocZ) - 0.99f
                            val disc = b * b - 4f * c
                            val inShadow = disc > 0f && b < 0f
                            val shade = if (inShadow) 0.14f else 0.96f

                            if (tz >= 0f) {
                                ringFrontR = rr * shade
                                ringFrontG = rg * shade
                                ringFrontB = bb * shade
                                ringFrontA = alpha
                            } else {
                                ringBackR = rr * shade
                                ringBackG = rg * shade
                                ringBackB = bb * shade
                                ringBackA = alpha
                            }
                        }
                    }
                }

                if (!hitSphere) {
                    val ra = if (ringFrontA > 0f) ringFrontA else ringBackA
                    if (ra > 0f) {
                        val rr = if (ringFrontA > 0f) ringFrontR else ringBackR
                        val rg = if (ringFrontA > 0f) ringFrontG else ringBackG
                        val rb = if (ringFrontA > 0f) ringFrontB else ringBackB
                        outPixels[rowOff + px] = packArgb(ra, rr, rg, rb)
                    } else {
                        outPixels[rowOff + px] = 0
                    }
                    continue
                }

                val clampedDistSq = distSq.coerceAtMost(1f)
                val nz = sqrt((1f - clampedDistSq).coerceAtLeast(0f))
                val rDist = sqrt(distSq)
                val sphereAlpha = ((1f + edgeFeather - rDist) / edgeFeather).coerceIn(0f, 1f)

                // Apply user pitch around X, then planet axial tilt around Z
                val py1 = vy * cosPitch + nz * sinPitch
                val pz1 = -vy * sinPitch + nz * cosPitch
                val px1 = vx

                val lxLoc = px1 * cosTilt + py1 * sinTilt
                val lyLoc = -px1 * sinTilt + py1 * cosTilt
                val lzLoc = pz1

                // Spherical UV + continuous spin yaw
                val lat = asin(lyLoc.coerceIn(-1f, 1f))
                val lon = atan2(lxLoc, lzLoc) + spinYawRad
                var u = (lon / TWO_PI) % 1f
                if (u < 0f) u += 1f
                val v = ((0.5f + lat / PI.toFloat())).coerceIn(0f, 0.999f)

                val tx = ((u * (TEX_W - 1)).toInt()).coerceIn(0, TEX_W - 1)
                val ty = ((v * (TEX_H - 1)).toInt()).coerceIn(0, TEX_H - 1)
                val texCol = texture[ty * TEX_W + tx]

                var pr = ((texCol ushr 16) and 0xFF) / 255f
                var pg = ((texCol ushr 8) and 0xFF) / 255f
                var pb = (texCol and 0xFF) / 255f

                if (spec.isSelfLuminous) {
                    // Authentic solar/stellar limb darkening + warm coronal rim
                    val mu = nz.coerceIn(0f, 1f)
                    val limbDark = 0.42f + 0.58f * mu.pow(0.45f)
                    val hotEdge = (1f - mu).pow(2.8f) * 0.42f
                    pr = (pr * limbDark + spec.rimColorRgb.first * hotEdge).coerceIn(0f, 1f)
                    pg = (pg * limbDark + spec.rimColorRgb.second * hotEdge).coerceIn(0f, 1f)
                    pb = (pb * limbDark + spec.rimColorRgb.third * hotEdge).coerceIn(0f, 1f)
                } else {
                    // Lambertian diffuse + soft atmospheric terminator wrap + Fresnel rim
                    val ndotl = vx * lx + vy * ly + nz * lz
                    val wrap = spec.terminatorSoftness
                    val diffuse = ((ndotl + wrap) / (1f + wrap)).coerceIn(0f, 1f)
                    val light = spec.ambientLight + (1f - spec.ambientLight) * diffuse.pow(0.88f)
                    val fresnel = (1f - nz).pow(3.2f) * spec.rimIntensity * (0.28f + 0.72f * diffuse)
                    pr = (pr * light + spec.rimColorRgb.first * fresnel).coerceIn(0f, 1f)
                    pg = (pg * light + spec.rimColorRgb.second * fresnel).coerceIn(0f, 1f)
                    pb = (pb * light + spec.rimColorRgb.third * fresnel).coerceIn(0f, 1f)

                    // Subtle ring shadow band falling onto Saturn's cloud tops
                    if (spec.hasRings && !isUranusRings && abs(sunLocY) > 0.01f) {
                        val tToPlane = -lyLoc / sunLocY
                        if (tToPlane > 0f) {
                            val hx = lxLoc + tToPlane * sunLocX
                            val hz = lzLoc + tToPlane * sunLocZ
                            val hr = sqrt(hx * hx + hz * hz)
                            if (hr in rIn..rOut) {
                                val rt = (hr - rIn) / (rOut - rIn)
                                val (_, _, _, ra) = sampleRingColor(rt, false)
                                val shadowMul = 1f - ra * 0.58f
                                pr *= shadowMul
                                pg *= shadowMul
                                pb *= shadowMul
                            }
                        }
                    }
                }

                // Composite: back ring -> sphere -> front ring
                var outR = pr
                var outG = pg
                var outB = pb
                var outA = sphereAlpha

                if (ringBackA > 0f && sphereAlpha < 1f) {
                    val invS = 1f - sphereAlpha
                    outR = pr * sphereAlpha + ringBackR * ringBackA * invS
                    outG = pg * sphereAlpha + ringBackG * ringBackA * invS
                    outB = pb * sphereAlpha + ringBackB * ringBackA * invS
                    outA = (sphereAlpha + ringBackA * invS).coerceIn(0f, 1f)
                }

                if (ringFrontA > 0f) {
                    val invF = 1f - ringFrontA
                    outR = ringFrontR * ringFrontA + outR * outA * invF
                    outG = ringFrontG * ringFrontA + outG * outA * invF
                    outB = ringFrontB * ringFrontA + outB * outA * invF
                    outA = (ringFrontA + outA * invF).coerceIn(0f, 1f)
                }

                outPixels[rowOff + px] = packArgb(outA, outR, outG, outB)
            }
        }

        outBitmap.setPixels(outPixels, 0, size, 0, 0, size, size)
    }

    private data class RingSample(val r: Float, val g: Float, val b: Float, val a: Float)

    private fun sampleRingColor(t: Float, isUranus: Boolean): RingSample {
        if (isUranus) {
            val band = sin(t * 28f) * 0.5f + 0.5f
            val alpha = when {
                t < 0.08f || t > 0.94f -> 0f
                t in 0.34f..0.42f -> 0.08f
                t in 0.72f..0.80f -> 0.48f
                else -> 0.16f + band * 0.16f
            }
            return RingSample(0.72f, 0.92f, 0.96f, alpha)
        }
        // Saturn multi-band rings with authentic Cassini Division & Encke Gap
        val fine = sin(t * 145f) * 0.08f + sin(t * 53f) * 0.10f
        return when {
            t < 0.03f || t > 0.98f -> RingSample(0f, 0f, 0f, 0f)
            t < 0.18f -> RingSample(0.62f, 0.56f, 0.48f, (0.30f + fine * 0.5f).coerceIn(0.10f, 0.55f)) // C Ring
            t in 0.58f..0.64f -> RingSample(0.28f, 0.25f, 0.22f, 0.06f) // Cassini Division
            t in 0.87f..0.895f -> RingSample(0.32f, 0.29f, 0.25f, 0.12f) // Encke Gap
            t < 0.58f -> {
                val warmth = 0.84f + fine * 0.35f
                RingSample(
                    (0.92f * warmth).coerceIn(0f, 1f),
                    (0.83f * warmth).coerceIn(0f, 1f),
                    (0.67f * warmth).coerceIn(0f, 1f),
                    (0.90f + fine * 0.18f).coerceIn(0.65f, 0.96f)
                )
            }
            else -> {
                val coolness = 0.80f + fine * 0.30f
                RingSample(
                    (0.82f * coolness).coerceIn(0f, 1f),
                    (0.78f * coolness).coerceIn(0f, 1f),
                    (0.72f * coolness).coerceIn(0f, 1f),
                    (0.70f + fine * 0.22f).coerceIn(0.45f, 0.85f)
                )
            }
        }
    }

    private fun buildEquirectangularTexture(body: CelestialBodySnapshot): IntArray {
        val pixels = IntArray(TEX_W * TEX_H)
        val seed = body.id.hashCode() * 31 + 17

        when (body.id) {
            "jupiter" -> fillJupiter(pixels, seed)
            "saturn" -> fillSaturn(pixels, seed)
            "mars" -> fillMars(pixels, seed)
            "moon" -> fillMoon(pixels, seed)
            "mercury" -> fillMercury(pixels, seed)
            "venus" -> fillVenus(pixels, seed)
            "uranus" -> fillUranus(pixels, seed)
            "neptune" -> fillNeptune(pixels, seed)
            "sun" -> fillStar(pixels, seed, 1.0f, 0.80f, 0.34f, 0.94f, 0.42f, 0.08f, darkSpots = true)
            else -> {
                val c = AstroFactsCatalog.realBodyColor(body)
                val hotR = (c.red * 0.55f + 0.45f).coerceIn(0f, 1f)
                val hotG = (c.green * 0.55f + 0.45f).coerceIn(0f, 1f)
                val hotB = (c.blue * 0.55f + 0.45f).coerceIn(0f, 1f)
                fillStar(
                    pixels, seed,
                    hotR, hotG, hotB,
                    c.red * 0.85f, c.green * 0.72f, c.blue * 0.68f,
                    darkSpots = false
                )
            }
        }
        return pixels
    }

    private fun fillJupiter(out: IntArray, seed: Int) {
        val cream = floatArrayOf(0.92f, 0.88f, 0.79f)
        val ochre = floatArrayOf(0.79f, 0.61f, 0.42f)
        val rust = floatArrayOf(0.66f, 0.35f, 0.21f)
        val slate = floatArrayOf(0.55f, 0.59f, 0.64f)

        for (y in 0 until TEX_H) {
            val v = y.toFloat() / TEX_H
            val lat = (v - 0.5f) * 2f
            val row = y * TEX_W
            for (x in 0 until TEX_W) {
                val u = x.toFloat() / TEX_W
                val warp = fbmSeamless(u * 4f, v * 8f, seed, 4, 4f) * 0.055f
                val bLat = (v + warp) * 14f
                val band = sin(bLat * PI.toFloat()) * 0.5f + 0.5f
                val fine = fbmSeamless(u * 8f, (v + warp) * 20f, seed + 13, 3, 8f)
                var r: Float
                var g: Float
                var b: Float
                if (band > 0.62f) {
                    val t = ((band - 0.62f) / 0.38f).coerceIn(0f, 1f)
                    r = lerp(ochre[0], cream[0], t)
                    g = lerp(ochre[1], cream[1], t)
                    b = lerp(ochre[2], cream[2], t)
                } else if (band > 0.30f) {
                    val t = ((band - 0.30f) / 0.32f).coerceIn(0f, 1f)
                    r = lerp(rust[0], ochre[0], t)
                    g = lerp(rust[1], ochre[1], t)
                    b = lerp(rust[2], ochre[2], t)
                } else {
                    val t = (band / 0.30f).coerceIn(0f, 1f)
                    r = lerp(slate[0], rust[0], t)
                    g = lerp(slate[1], rust[1], t)
                    b = lerp(slate[2], rust[2], t)
                }
                // Polar darkening toward slate-brown
                val pole = (abs(lat) - 0.66f).coerceAtLeast(0f) / 0.34f
                if (pole > 0f) {
                    r = lerp(r, 0.48f, pole * 0.62f)
                    g = lerp(g, 0.47f, pole * 0.62f)
                    b = lerp(b, 0.45f, pole * 0.62f)
                }
                // Great Red Spot
                val dx = wrapDelta(u, 0.35f) / 0.068f
                val dy = (v - 0.62f) / 0.045f
                val grsDist = sqrt(dx * dx + dy * dy)
                if (grsDist < 1.25f) {
                    val swirl = (1f - (grsDist / 1.25f)).coerceIn(0f, 1f)
                    val eye = sin(grsDist * 14f + atan2(dy, dx) * 2f) * 0.08f
                    r = lerp(r, (0.78f + eye).coerceIn(0f, 1f), swirl.pow(0.75f))
                    g = lerp(g, (0.31f + eye * 0.6f).coerceIn(0f, 1f), swirl.pow(0.75f))
                    b = lerp(b, (0.17f + eye * 0.4f).coerceIn(0f, 1f), swirl.pow(0.75f))
                }
                val shade = 0.88f + fine * 0.22f
                out[row + x] = packRgb(r * shade, g * shade, b * shade)
            }
        }
    }

    private fun fillSaturn(out: IntArray, seed: Int) {
        for (y in 0 until TEX_H) {
            val v = y.toFloat() / TEX_H
            val lat = (v - 0.5f) * 2f
            val row = y * TEX_W
            for (x in 0 until TEX_W) {
                val u = x.toFloat() / TEX_W
                val warp = fbmSeamless(u * 3f, v * 5f, seed, 3, 3f) * 0.015f
                val b1 = sin((v + warp) * 34f) * 0.5f + 0.5f
                val b2 = sin((v + warp) * 14f + 1.2f) * 0.5f + 0.5f
                val mix = b1 * 0.55f + b2 * 0.45f
                var r = lerp(0.76f, 0.93f, mix)
                var g = lerp(0.66f, 0.84f, mix)
                var b = lerp(0.47f, 0.65f, mix)
                val pole = (abs(lat) - 0.72f).coerceAtLeast(0f) / 0.28f
                if (pole > 0f) {
                    r = lerp(r, 0.56f, pole * 0.55f)
                    g = lerp(g, 0.55f, pole * 0.55f)
                    b = lerp(b, 0.48f, pole * 0.55f)
                }
                out[row + x] = packRgb(r, g, b)
            }
        }
    }

    private fun fillMars(out: IntArray, seed: Int) {
        for (y in 0 until TEX_H) {
            val v = y.toFloat() / TEX_H
            val lat = (v - 0.5f) * 2f
            val row = y * TEX_W
            for (x in 0 until TEX_W) {
                val u = x.toFloat() / TEX_W
                val n = fbmSeamless(u * 5f, v * 5f, seed, 4, 5f)
                val n2 = fbmSeamless(u * 12f, v * 12f, seed + 29, 3, 12f)
                val basalt = (n - 0.48f).coerceIn(-0.4f, 0.4f)
                var r = (0.76f + basalt * 0.58f + (n2 - 0.5f) * 0.14f).coerceIn(0.32f, 0.92f)
                var g = (0.37f + basalt * 0.34f + (n2 - 0.5f) * 0.09f).coerceIn(0.16f, 0.62f)
                var b = (0.21f + basalt * 0.20f + (n2 - 0.5f) * 0.06f).coerceIn(0.09f, 0.42f)

                // Dark canyon rift suggestive of Valles Marineris
                val cdx = wrapDelta(u, 0.52f)
                val cdy = v - 0.54f - sin(cdx * 16f) * 0.012f
                if (abs(cdx) < 0.14f && abs(cdy) < 0.020f) {
                    val depth = (1f - abs(cdy) / 0.020f) * (1f - abs(cdx) / 0.14f)
                    r *= 1f - depth * 0.45f
                    g *= 1f - depth * 0.48f
                    b *= 1f - depth * 0.42f
                }

                // Bright white polar ice caps
                val polar = abs(lat) + (n2 - 0.5f) * 0.06f
                if (polar > 0.855f) {
                    val ice = ((polar - 0.855f) / 0.06f).coerceIn(0f, 1f)
                    r = lerp(r, 0.95f, ice)
                    g = lerp(g, 0.94f, ice)
                    b = lerp(b, 0.92f, ice)
                }
                out[row + x] = packRgb(r, g, b)
            }
        }
    }

    private fun fillMoon(out: IntArray, seed: Int) {
        val craters = generateCraters(seed, 42)
        for (y in 0 until TEX_H) {
            val v = y.toFloat() / TEX_H
            val row = y * TEX_W
            for (x in 0 until TEX_W) {
                val u = x.toFloat() / TEX_W
                val maria = fbmSeamless(u * 4f, v * 4f, seed, 4, 4f)
                val micro = fbmSeamless(u * 16f, v * 16f, seed + 51, 3, 16f)
                var lum = if (maria < 0.46f) {
                    lerp(0.32f, 0.48f, (maria / 0.46f).coerceIn(0f, 1f))
                } else {
                    lerp(0.64f, 0.86f, ((maria - 0.46f) / 0.54f).coerceIn(0f, 1f))
                }
                lum += (micro - 0.5f) * 0.14f
                for (c in craters) {
                    val dx = wrapDelta(u, c.u)
                    val dy = (v - c.v) * 0.5f
                    val d = sqrt(dx * dx + dy * dy) / c.r
                    if (d < 1.18f) {
                        if (d < 0.82f) {
                            lum -= (1f - d / 0.82f) * 0.16f
                        } else {
                            lum += (1f - abs(d - 0.98f) / 0.20f).coerceAtLeast(0f) * 0.18f
                        }
                    }
                }
                lum = lum.coerceIn(0.18f, 0.94f)
                out[row + x] = packRgb(lum * 1.00f, lum * 0.99f, lum * 0.97f)
            }
        }
    }

    private fun fillMercury(out: IntArray, seed: Int) {
        val craters = generateCraters(seed + 7, 56)
        for (y in 0 until TEX_H) {
            val v = y.toFloat() / TEX_H
            val row = y * TEX_W
            for (x in 0 until TEX_W) {
                val u = x.toFloat() / TEX_W
                val base = fbmSeamless(u * 6f, v * 6f, seed, 4, 6f)
                var lum = 0.44f + base * 0.30f
                for (c in craters) {
                    val dx = wrapDelta(u, c.u)
                    val dy = (v - c.v) * 0.5f
                    val d = sqrt(dx * dx + dy * dy) / c.r
                    if (d < 1.15f) {
                        if (d < 0.82f) lum -= (1f - d / 0.82f) * 0.15f
                        else lum += (1f - abs(d - 0.98f) / 0.17f).coerceAtLeast(0f) * 0.16f
                    }
                }
                lum = lum.coerceIn(0.20f, 0.88f)
                out[row + x] = packRgb(lum * 1.02f, lum * 0.98f, lum * 0.93f)
            }
        }
    }

    private fun fillVenus(out: IntArray, seed: Int) {
        for (y in 0 until TEX_H) {
            val v = y.toFloat() / TEX_H
            val lat = (v - 0.5f) * 2f
            val row = y * TEX_W
            for (x in 0 until TEX_W) {
                val u = x.toFloat() / TEX_W
                // Iconic V-shaped retrograde sulfuric acid cloud chevrons
                val chevron = u + abs(lat) * 0.22f
                val n = fbmSeamless(chevron * 4f, v * 7f, seed, 4, 4f)
                val swirl = sin((v * 9f + n * 1.8f) * PI.toFloat()) * 0.5f + 0.5f
                val mix = (n * 0.65f + swirl * 0.35f).coerceIn(0f, 1f)
                val r = lerp(0.84f, 0.98f, mix)
                val g = lerp(0.71f, 0.90f, mix)
                val b = lerp(0.47f, 0.72f, mix)
                out[row + x] = packRgb(r, g, b)
            }
        }
    }

    private fun fillUranus(out: IntArray, seed: Int) {
        for (y in 0 until TEX_H) {
            val v = y.toFloat() / TEX_H
            val lat = (v - 0.5f) * 2f
            val row = y * TEX_W
            for (x in 0 until TEX_W) {
                val u = x.toFloat() / TEX_W
                val haze = fbmSeamless(u * 2f, v * 4f, seed, 2, 2f) * 0.08f
                val pole = (abs(lat) - 0.35f).coerceAtLeast(0f) / 0.65f
                val r = (0.52f + pole * 0.14f + haze).coerceIn(0f, 1f)
                val g = (0.83f + pole * 0.08f + haze).coerceIn(0f, 1f)
                val b = (0.87f + pole * 0.06f + haze).coerceIn(0f, 1f)
                out[row + x] = packRgb(r, g, b)
            }
        }
    }

    private fun fillNeptune(out: IntArray, seed: Int) {
        for (y in 0 until TEX_H) {
            val v = y.toFloat() / TEX_H
            val row = y * TEX_W
            for (x in 0 until TEX_W) {
                val u = x.toFloat() / TEX_W
                val warp = fbmSeamless(u * 4f, v * 6f, seed, 3, 4f) * 0.05f
                val band = sin((v + warp) * 18f) * 0.5f + 0.5f
                var r = lerp(0.14f, 0.28f, band)
                var g = lerp(0.30f, 0.50f, band)
                var b = lerp(0.76f, 0.94f, band)

                // Great Dark Spot
                val dx = wrapDelta(u, 0.62f) / 0.06f
                val dy = (v - 0.58f) / 0.036f
                val gds = sqrt(dx * dx + dy * dy)
                if (gds < 1.0f) {
                    val f = (1f - gds).pow(0.8f)
                    r = lerp(r, 0.09f, f)
                    g = lerp(g, 0.18f, f)
                    b = lerp(b, 0.52f, f)
                }

                // Bright white methane cirrus streaks
                val streak = fbmSeamless(u * 10f, v * 22f, seed + 88, 2, 10f)
                if (streak > 0.72f) {
                    val s = ((streak - 0.72f) / 0.22f).coerceIn(0f, 1f)
                    r = lerp(r, 0.90f, s * 0.75f)
                    g = lerp(g, 0.95f, s * 0.75f)
                    b = lerp(b, 1.0f, s * 0.75f)
                }
                out[row + x] = packRgb(r, g, b)
            }
        }
    }

    private fun fillStar(
        out: IntArray,
        seed: Int,
        hotR: Float,
        hotG: Float,
        hotB: Float,
        coolR: Float,
        coolG: Float,
        coolB: Float,
        darkSpots: Boolean
    ) {
        for (y in 0 until TEX_H) {
            val v = y.toFloat() / TEX_H
            val row = y * TEX_W
            for (x in 0 until TEX_W) {
                val u = x.toFloat() / TEX_W
                val gran = fbmSeamless(u * 12f, v * 12f, seed, 4, 12f)
                val flare = fbmSeamless(u * 5f, v * 5f, seed + 37, 3, 5f)
                var intensity = (gran * 0.65f + flare * 0.35f).coerceIn(0f, 1f)
                if (darkSpots && flare < 0.27f && abs(v - 0.5f) < 0.28f) {
                    intensity *= (flare / 0.27f).pow(1.6f) * 0.55f + 0.15f
                }
                val r = lerp(coolR, hotR, intensity)
                val g = lerp(coolG, hotG, intensity)
                val b = lerp(coolB, hotB, intensity)
                out[row + x] = packRgb(r, g, b)
            }
        }
    }

    private data class Crater(val u: Float, val v: Float, val r: Float)

    private fun generateCraters(seed: Int, count: Int): List<Crater> {
        val rng = kotlin.random.Random(seed)
        return List(count) {
            Crater(
                u = rng.nextFloat(),
                v = 0.14f + rng.nextFloat() * 0.72f,
                r = 0.015f + rng.nextFloat() * 0.055f
            )
        }
    }

    private fun wrapDelta(u: Float, center: Float): Float {
        var d = u - center
        if (d > 0.5f) d -= 1f
        if (d < -0.5f) d += 1f
        return d
    }

    private fun fbmSeamless(
        x: Float,
        y: Float,
        seed: Int,
        octaves: Int,
        periodX: Float
    ): Float {
        var sum = 0f
        var amp = 0.5f
        var freq = 1f
        var norm = 0f
        for (i in 0 until octaves) {
            sum += amp * valueNoise(x * freq, y * freq, seed + i * 101, (periodX * freq).toInt().coerceAtLeast(1))
            norm += amp
            amp *= 0.5f
            freq *= 2f
        }
        return if (norm > 0f) sum / norm else 0.5f
    }

    private fun valueNoise(x: Float, y: Float, seed: Int, periodX: Int): Float {
        val ix = floor(x).toInt()
        val iy = floor(y).toInt()
        val fx = x - ix
        val fy = y - iy
        val sx = fx * fx * (3f - 2f * fx)
        val sy = fy * fy * (3f - 2f * fy)

        val x0 = ((ix % periodX) + periodX) % periodX
        val x1 = (x0 + 1) % periodX
        val n00 = hash2d(x0, iy, seed)
        val n10 = hash2d(x1, iy, seed)
        val n01 = hash2d(x0, iy + 1, seed)
        val n11 = hash2d(x1, iy + 1, seed)
        val nx0 = n00 + (n10 - n00) * sx
        val nx1 = n01 + (n11 - n01) * sx
        return nx0 + (nx1 - nx0) * sy
    }

    private fun hash2d(x: Int, y: Int, seed: Int): Float {
        var h = x * 374761393 + y * 668265263 + seed * 1442695041
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFF) / 65535f
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun packRgb(r: Float, g: Float, b: Float): Int =
        Color.rgb(
            (r.coerceIn(0f, 1f) * 255f).toInt(),
            (g.coerceIn(0f, 1f) * 255f).toInt(),
            (b.coerceIn(0f, 1f) * 255f).toInt()
        )

    private fun packArgb(a: Float, r: Float, g: Float, b: Float): Int =
        Color.argb(
            (a.coerceIn(0f, 1f) * 255f).toInt(),
            (r.coerceIn(0f, 1f) * 255f).toInt(),
            (g.coerceIn(0f, 1f) * 255f).toInt(),
            (b.coerceIn(0f, 1f) * 255f).toInt()
        )
}
