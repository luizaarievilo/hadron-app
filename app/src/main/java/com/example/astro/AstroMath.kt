package com.example.astro

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object AstroMath {
    private const val DEG_TO_RAD = PI / 180.0
    private const val RAD_TO_DEG = 180.0 / PI

    fun normalizeDeg(deg: Double): Double {
        var result = deg % 360.0
        if (result < 0.0) result += 360.0
        return result
    }

    fun normalizeHours(hours: Double): Double {
        var result = hours % 24.0
        if (result < 0.0) result += 24.0
        return result
    }

    fun julianDateUtc(epochMillis: Long): Double =
        (epochMillis / 86_400_000.0) + 2_440_587.5

    fun gmstDegrees(jd: Double): Double {
        val d = jd - 2_451_545.0
        val t = d / 36_525.0
        val gmst = 280.46061837 +
            360.98564736629 * d +
            0.000387933 * t * t -
            (t * t * t) / 38_710_000.0
        return normalizeDeg(gmst)
    }

    fun localSiderealTimeHours(jd: Double, longitudeDeg: Double): Double {
        val lstDeg = normalizeDeg(gmstDegrees(jd) + longitudeDeg)
        return lstDeg / 15.0
    }

    fun equatorialToHorizontal(
        eq: EquatorialCoords,
        jd: Double,
        observer: ObserverLocation
    ): HorizontalCoords {
        val lstDeg = localSiderealTimeHours(jd, observer.longitudeDeg) * 15.0
        val hourAngleRad = (lstDeg - eq.raHours * 15.0) * DEG_TO_RAD
        val decRad = eq.decDeg * DEG_TO_RAD
        val latRad = observer.latitudeDeg * DEG_TO_RAD

        val sinAlt = (sin(decRad) * sin(latRad) + cos(decRad) * cos(latRad) * cos(hourAngleRad))
            .coerceIn(-1.0, 1.0)
        val altRad = asin(sinAlt)

        val y = -cos(decRad) * sin(hourAngleRad)
        val x = sin(decRad) - sin(altRad) * sin(latRad)
        val azDeg = normalizeDeg(atan2(y, x / cos(latRad).coerceAtLeast(1e-6)) * RAD_TO_DEG)

        return HorizontalCoords(
            altitudeDeg = altRad * RAD_TO_DEG,
            azimuthDeg = azDeg
        )
    }

    /**
     * Angular difference wrapped cleanly into [-180, 180].
     */
    fun deltaAngleDeg(target: Double, center: Double): Double {
        var diff = (target - center) % 360.0
        if (diff > 180.0) diff -= 360.0
        if (diff < -180.0) diff += 360.0
        return diff
    }

    data class ProjectedPoint(val x: Float, val y: Float, val angularDistDeg: Double)

    /**
     * Stereographic projection centered at (centerAzDeg, centerAltDeg).
     * Projects any celestial object into canvas pixels with smooth distortion-free wide FOV.
     */
    fun projectToScreen(
        targetAzDeg: Double,
        targetAltDeg: Double,
        centerAzDeg: Double,
        centerAltDeg: Double,
        width: Float,
        height: Float,
        fovDeg: Double
    ): ProjectedPoint? {
        val tAlt = targetAltDeg * DEG_TO_RAD
        val cAlt = centerAltDeg * DEG_TO_RAD
        val dAz = deltaAngleDeg(targetAzDeg, centerAzDeg) * DEG_TO_RAD

        val cosC = (sin(cAlt) * sin(tAlt) + cos(cAlt) * cos(tAlt) * cos(dAz)).coerceIn(-1.0, 1.0)
        val angularDistDeg = acos(cosC) * RAD_TO_DEG
        if (cosC <= -0.15 || angularDistDeg > 135.0) return null

        val k = 2.0 / (1.0 + cosC).coerceAtLeast(0.15)
        val xUnit = k * cos(tAlt) * sin(dAz)
        val yUnit = k * (cos(cAlt) * sin(tAlt) - sin(cAlt) * cos(tAlt) * cos(dAz))

        val halfFovRad = (fovDeg * 0.5) * DEG_TO_RAD
        val scale = (minOf(width, height) * 0.5) / tan(halfFovRad * 0.5).coerceAtLeast(0.015) * 0.5

        val px = (width * 0.5) + (xUnit * scale)
        val py = (height * 0.5) - (yUnit * scale)
        return ProjectedPoint(px.toFloat(), py.toFloat(), angularDistDeg)
    }

    fun formatRa(raHours: Double): String {
        val norm = normalizeHours(raHours)
        val h = floor(norm).toInt()
        val mTotal = (norm - h) * 60.0
        val m = floor(mTotal).toInt()
        val s = ((mTotal - m) * 60.0).roundToInt().coerceIn(0, 59)
        return "%02dh %02dm %02ds".format(h, m, s)
    }

    fun formatDec(decDeg: Double): String {
        val sign = if (decDeg >= 0) "+" else "−"
        val absDec = abs(decDeg)
        val d = floor(absDec).toInt()
        val mTotal = (absDec - d) * 60.0
        val m = floor(mTotal).toInt()
        val s = ((mTotal - m) * 60.0).roundToInt().coerceIn(0, 59)
        return "%s%02d° %02d′ %02d″".format(sign, d, m, s)
    }

    fun formatLst(lstHours: Double): String {
        val norm = normalizeHours(lstHours)
        val h = floor(norm).toInt()
        val m = floor((norm - h) * 60.0).toInt()
        return "%02d:%02d".format(h, m)
    }

    fun cardinalDirection(azimuthDeg: Double): String {
        val norm = normalizeDeg(azimuthDeg)
        val dirs = listOf("N", "NE", "L", "SE", "S", "SO", "O", "NO")
        val index = ((norm + 22.5) / 45.0).toInt() % 8
        return dirs[index]
    }

    fun formatLatLon(lat: Double, lon: Double): String {
        val latDir = if (lat >= 0) "N" else "S"
        val lonDir = if (lon >= 0) "L" else "O"
        return "%.3f°%s  %.3f°%s".format(abs(lat), latDir, abs(lon), lonDir)
    }

    // Simplified solar-system ephemeris (J2000 low-precision elements, accurate to ~1°)
    private fun solveKepler(meanAnomalyRad: Double, e: Double): Double {
        var eAnom = meanAnomalyRad
        repeat(5) {
            eAnom -= (eAnom - e * sin(eAnom) - meanAnomalyRad) / (1.0 - e * cos(eAnom))
        }
        return eAnom
    }

    private fun eclipticToEquatorial(lonDeg: Double, latDeg: Double, jd: Double): EquatorialCoords {
        val d = jd - 2_451_545.0
        val oblRad = (23.4393 - 3.563e-7 * d) * DEG_TO_RAD
        val lonRad = lonDeg * DEG_TO_RAD
        val latRad = latDeg * DEG_TO_RAD

        val x = cos(lonRad) * cos(latRad)
        val y = sin(lonRad) * cos(latRad)
        val z = sin(latRad)

        val ye = y * cos(oblRad) - z * sin(oblRad)
        val ze = y * sin(oblRad) + z * cos(oblRad)

        val raHours = normalizeHours(atan2(ye, x) * RAD_TO_DEG / 15.0)
        val decDeg = atan2(ze, sqrt(x * x + ye * ye)) * RAD_TO_DEG
        return EquatorialCoords(raHours, decDeg)
    }

    private data class OrbitalElements(
        val id: String,
        val name: String,
        val subtitle: String,
        val n0: Double,
        val i0: Double,
        val w0: Double,
        val a: Double,
        val e: Double,
        val m0: Double,
        val mRate: Double,
        val mag: Double,
        val description: String
    )

    private val planetElements = listOf(
        OrbitalElements(
            "mercury", "Mercúrio", "Planeta Rochoso",
            48.3313, 7.0047, 29.1241, 0.387098, 0.205635, 168.6562, 4.0923344368, -0.4,
            "Menor e mais interno planeta do Sistema Solar, visível próximo ao horizonte no crepúsculo."
        ),
        OrbitalElements(
            "venus", "Vênus", "Planeta Rochoso",
            76.6799, 3.3946, 54.8910, 0.723330, 0.006773, 48.0052, 1.6021302244, -4.1,
            "Objeto natural mais brilhante do céu noturno após a Lua, envolto por nuvens refletivas de ácido sulfúrico."
        ),
        OrbitalElements(
            "mars", "Marte", "Planeta Rochoso",
            49.5574, 1.8497, 286.5016, 1.523688, 0.093405, 18.6021, 0.5240207766, 0.4,
            "Conhecido como o planeta vermelho devido ao óxido de ferro em sua superfície. Abriga o Monte Olimpo."
        ),
        OrbitalElements(
            "jupiter", "Júpiter", "Gigante Gasoso",
            100.4542, 1.3030, 273.8777, 5.20256, 0.048498, 19.8950, 0.0830853001, -2.5,
            "Maior planeta do Sistema Solar. Binóculos já revelam suas quatro luas galileanas alinhadas."
        ),
        OrbitalElements(
            "saturn", "Saturno", "Gigante Gasoso",
            113.6634, 2.4886, 339.3939, 9.55475, 0.055546, 316.9670, 0.0334442282, 0.6,
            "Celebrado pelo complexo sistema de anéis de gelo e poeira, observáveis até com pequenos telescópios."
        ),
        OrbitalElements(
            "uranus", "Urano", "Gigante de Gelo",
            74.0005, 0.7733, 96.6612, 19.18171, 0.047318, 142.5905, 0.011725806, 5.7,
            "Gigante de gelo que orbita de lado com inclinação axial extrema de 97,8°, rico em metano atmosférico."
        ),
        OrbitalElements(
            "neptune", "Netuno", "Gigante de Gelo",
            131.7806, 1.7700, 272.8461, 30.05826, 0.008606, 260.2471, 0.005995147, 7.8,
            "Planeta mais distante do Sol conhecido, marcado pelos ventos supersônicos mais intensos do Sistema Solar."
        )
    )

    private fun earthHeliocentric(d: Double): Triple<Double, Double, Double> {
        val w = 282.9404 + 4.70935e-5 * d
        val e = 0.016709 - 1.151e-9 * d
        val m = normalizeDeg(356.0470 + 0.9856002585 * d)
        val eAnom = solveKepler(m * DEG_TO_RAD, e)
        val xv = cos(eAnom) - e
        val yv = sqrt(1.0 - e * e) * sin(eAnom)
        val v = atan2(yv, xv) * RAD_TO_DEG
        val r = sqrt(xv * xv + yv * yv)
        val sunLonRad = normalizeDeg(v + w) * DEG_TO_RAD
        // Sun geocentric vector (x, y, z)
        return Triple(r * cos(sunLonRad), r * sin(sunLonRad), 0.0)
    }

    fun computeSolarSystemBodies(
        epochMillis: Long,
        observer: ObserverLocation
    ): List<CelestialBodySnapshot> {
        val jd = julianDateUtc(epochMillis)
        val d = jd - 2_451_545.0
        val (sunX, sunY, _) = earthHeliocentric(d)
        val sunLonDeg = normalizeDeg(atan2(sunY, sunX) * RAD_TO_DEG)
        val sunEq = eclipticToEquatorial(sunLonDeg, 0.0, jd)
        val sunHor = equatorialToHorizontal(sunEq, jd, observer)

        val bodies = mutableListOf<CelestialBodySnapshot>()

        // Sol
        bodies += CelestialBodySnapshot(
            id = "sun",
            name = "Sol",
            subtitle = "Estrela Anã Amarela (G2V)",
            kind = CelestialKind.STAR,
            equatorial = sunEq,
            horizontal = sunHor,
            magnitude = -26.7,
            distanceLabel = "1,00 UA",
            spectralOrPhase = "G2V · 5.778 K",
            constellationName = "Eclíptica",
            description = "Estrela central do Sistema Solar. Nunca observe o Sol diretamente sem filtro solar certificado."
        )

        // Lua
        val moonN = normalizeDeg(125.1228 - 0.0529538083 * d) * DEG_TO_RAD
        val moonI = 5.1454 * DEG_TO_RAD
        val moonW = normalizeDeg(318.0634 + 0.1643573223 * d) * DEG_TO_RAD
        val moonA = 60.2666
        val moonE = 0.054900
        val moonM = normalizeDeg(115.3654 + 13.0649929509 * d)
        val moonEAnom = solveKepler(moonM * DEG_TO_RAD, moonE)
        val mXv = moonA * (cos(moonEAnom) - moonE)
        val mYv = moonA * sqrt(1.0 - moonE * moonE) * sin(moonEAnom)
        val mV = atan2(mYv, mXv)
        val mR = sqrt(mXv * mXv + mYv * mYv)

        val mXh = mR * (cos(moonN) * cos(mV + moonW) - sin(moonN) * sin(mV + moonW) * cos(moonI))
        val mYh = mR * (sin(moonN) * cos(mV + moonW) + cos(moonN) * sin(mV + moonW) * cos(moonI))
        val mZh = mR * (sin(mV + moonW) * sin(moonI))
        val moonLonDeg = normalizeDeg(atan2(mYh, mXh) * RAD_TO_DEG)
        val moonLatDeg = atan2(mZh, sqrt(mXh * mXh + mYh * mYh)) * RAD_TO_DEG
        val moonEq = eclipticToEquatorial(moonLonDeg, moonLatDeg, jd)
        val moonHor = equatorialToHorizontal(moonEq, jd, observer)
        val elongation = normalizeDeg(moonLonDeg - sunLonDeg)
        val illum = ((1.0 - cos(elongation * DEG_TO_RAD)) * 50.0).roundToInt().coerceIn(0, 100)
        val phaseLabel = when {
            elongation < 15 || elongation > 345 -> "Lua Nova"
            elongation < 75 -> "Crescente"
            elongation < 105 -> "Quarto Crescente"
            elongation < 165 -> "Gibosa Crescente"
            elongation < 195 -> "Lua Cheia"
            elongation < 255 -> "Gibosa Minguante"
            elongation < 285 -> "Quarto Minguante"
            else -> "Minguante"
        }
        val moonDistKm = (mR * 6378.14).roundToInt()

        bodies += CelestialBodySnapshot(
            id = "moon",
            name = "Lua",
            subtitle = "Satélite Natural",
            kind = CelestialKind.MOON,
            equatorial = moonEq,
            horizontal = moonHor,
            magnitude = -12.6 + (100 - illum) * 0.04,
            distanceLabel = "%,d km".format(moonDistKm),
            spectralOrPhase = "$phaseLabel · $illum%",
            constellationName = "Eclíptica",
            description = "Único satélite natural da Terra, com superfície marcada por crateras e mares basálticos. Ideal para observação na linha do terminador.",
            illuminationPercent = illum
        )

        // Planetas
        for (p in planetElements) {
            val n = p.n0 * DEG_TO_RAD
            val inc = p.i0 * DEG_TO_RAD
            val w = p.w0 * DEG_TO_RAD
            val m = normalizeDeg(p.m0 + p.mRate * d)
            val eAnom = solveKepler(m * DEG_TO_RAD, p.e)
            val xv = p.a * (cos(eAnom) - p.e)
            val yv = p.a * sqrt(1.0 - p.e * p.e) * sin(eAnom)
            val v = atan2(yv, xv)
            val r = sqrt(xv * xv + yv * yv)

            val xh = r * (cos(n) * cos(v + w) - sin(n) * sin(v + w) * cos(inc))
            val yh = r * (sin(n) * cos(v + w) + cos(n) * sin(v + w) * cos(inc))
            val zh = r * (sin(v + w) * sin(inc))

            val xg = xh + sunX
            val yg = yh + sunY
            val zg = zh
            val geoDistAu = sqrt(xg * xg + yg * yg + zg * zg)
            val geoLonDeg = normalizeDeg(atan2(yg, xg) * RAD_TO_DEG)
            val geoLatDeg = atan2(zg, sqrt(xg * xg + yg * yg)) * RAD_TO_DEG
            val eq = eclipticToEquatorial(geoLonDeg, geoLatDeg, jd)
            val hor = equatorialToHorizontal(eq, jd, observer)

            bodies += CelestialBodySnapshot(
                id = p.id,
                name = p.name,
                subtitle = p.subtitle,
                kind = CelestialKind.PLANET,
                equatorial = eq,
                horizontal = hor,
                magnitude = p.mag,
                distanceLabel = "%.2f UA".format(geoDistAu),
                spectralOrPhase = "Elong. %.0f°".format(
                    abs(deltaAngleDeg(geoLonDeg, sunLonDeg))
                ),
                constellationName = "Eclíptica",
                description = p.description
            )
        }

        return bodies
    }
}
