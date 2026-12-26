package com.example.astro

enum class CelestialKind(val labelPt: String, val firestoreValue: String) {
    PLANET("Planeta", "PLANET"),
    STAR("Estrela", "STAR"),
    CONSTELLATION("Constelação", "CONSTELLATION"),
    MOON("Lua", "MOON"),
    EVENT("Evento", "EVENT");

    companion object {
        fun fromFirestore(raw: String?): CelestialKind =
            entries.firstOrNull { it.firestoreValue == raw } ?: STAR
    }
}

data class EquatorialCoords(
    val raHours: Double,
    val decDeg: Double
)

data class HorizontalCoords(
    val altitudeDeg: Double,
    val azimuthDeg: Double
)

data class ObserverLocation(
    val latitudeDeg: Double = -23.5505,
    val longitudeDeg: Double = -46.6333,
    val label: String = "São Paulo, BR",
    val isGps: Boolean = false
)

data class StarEntry(
    val id: String,
    val name: String,
    val designation: String,
    val constellationId: String,
    val constellationName: String,
    val raHours: Double,
    val decDeg: Double,
    val magnitude: Double,
    val spectralType: String,
    val distanceLy: Double,
    val description: String
)

data class ConstellationEntry(
    val id: String,
    val name: String,
    val latinName: String,
    val abbreviation: String,
    val hemisphere: String,
    val centerRaHours: Double,
    val centerDecDeg: Double,
    val areaDegSq: Int,
    val description: String,
    val segments: List<Pair<String, String>>
)

data class CelestialBodySnapshot(
    val id: String,
    val name: String,
    val subtitle: String,
    val kind: CelestialKind,
    val equatorial: EquatorialCoords,
    val horizontal: HorizontalCoords,
    val magnitude: Double,
    val distanceLabel: String,
    val spectralOrPhase: String,
    val constellationName: String,
    val description: String,
    val illuminationPercent: Int? = null
) {
    val isVisibleAboveHorizon: Boolean
        get() = horizontal.altitudeDeg >= 0.0
}

enum class AstroEventCategory(val labelPt: String) {
    ECLIPSE("Eclipse"),
    METEOR_SHOWER("Chuva de Meteoros"),
    CONJUNCTION("Conjunção"),
    SOLSTICE("Solstício / Equinócio"),
    MOON_PHASE("Fase Lunar"),
    OPPOSITION("Oposição")
}

data class AstroEvent(
    val id: String,
    val title: String,
    val dateIso: String,
    val epochMillis: Long,
    val displayDate: String,
    val category: AstroEventCategory,
    val visibilityLabel: String,
    val peakTimeLabel: String,
    val constellation: String,
    val summary: String,
    val isFeatured: Boolean = false
)
