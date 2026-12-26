package com.example.astro

import androidx.compose.ui.graphics.Color
import com.example.R

data class AstroFactItem(
    val label: String,
    val value: String
)

object AstroFactsCatalog {

    fun bundled3DDrawableRes(body: CelestialBodySnapshot): Int? = when {
        body.id == "moon" -> R.drawable.img_hadron_auth_cosmos_1798305255983
        body.id == "saturn" -> R.drawable.img_astro_3d_saturn_color_1798309694299
        body.id == "sun" -> R.drawable.img_astro_3d_sun_color_1798309695500
        body.kind == CelestialKind.PLANET -> R.drawable.img_astro_3d_jupiter_color_1798309694855
        body.kind == CelestialKind.STAR -> R.drawable.img_astro_3d_sun_color_1798309695500
        else -> null
    }

    /**
     * Returns true when the pre-bundled studio 3D render is an exact visual & color match
     * for the celestial body (Moon, Saturn, Jupiter, Sun).
     * Other bodies display a base immediately and auto-upgrade via AI true-color 3D rendering.
     */
    fun hasExactBundledRender(body: CelestialBodySnapshot): Boolean =
        body.id == "moon" || body.id == "saturn" || body.id == "jupiter" || body.id == "sun"

    /**
     * Scientifically authentic astronomical color for live sky map rendering, halos,
     * spectral tints, and constellation stars.
     */
    fun realBodyColor(body: CelestialBodySnapshot): Color = when (body.id) {
        "sun" -> Color(0xFFFFD27D)
        "moon" -> Color(0xFFDCDDE1)
        "mercury" -> Color(0xFFADA8A1)
        "venus" -> Color(0xFFF3E2B8)
        "mars" -> Color(0xFFD96B43)
        "jupiter" -> Color(0xFFD8A979)
        "saturn" -> Color(0xFFE6C98F)
        "uranus" -> Color(0xFF8FD8E0)
        "neptune" -> Color(0xFF4B7BEC)
        else -> when (body.kind) {
            CelestialKind.STAR -> spectralColor(body.spectralOrPhase)
            else -> Color(0xFFF2F4F8)
        }
    }

    fun spectralColor(spectral: String): Color = when (spectral.firstOrNull()?.uppercaseChar()) {
        'O' -> Color(0xFF9BB2FF) // Blue supergiant
        'B' -> Color(0xFFB5CDFF) // Blue-white
        'A' -> Color(0xFFE8EEFF) // Crisp white-blue (Sirius, Vega)
        'F' -> Color(0xFFFFF4DC) // Soft yellow-white
        'G' -> Color(0xFFFFE59E) // Solar yellow (Alpha Centauri)
        'K' -> Color(0xFFFFBC76) // Warm orange (Arcturus, Aldebaran)
        'M' -> Color(0xFFFF7F50) // Red-orange (Betelgeuse, Antares)
        else -> Color(0xFFF0F2F7)
    }

    fun realColorLabel(body: CelestialBodySnapshot): String = when (body.id) {
        "sun" -> "Branco-dourado (G2V)"
        "moon" -> "Cinza-prateado basáltico"
        "mercury" -> "Cinza-grafite craterizado"
        "venus" -> "Marfim-âmbar nublado"
        "mars" -> "Ocre-ferruginoso (óxido de ferro)"
        "jupiter" -> "Creme, ocre e terracota"
        "saturn" -> "Dourado-pálido e anéis de gelo"
        "uranus" -> "Azul-ciano pálido (metano)"
        "neptune" -> "Azul-cobalto profundo (metano)"
        else -> when (body.kind) {
            CelestialKind.STAR -> describeSpectralClass(body.spectralOrPhase)
            else -> "Luz estelar natural"
        }
    }

    fun build3DRenderPrompt(body: CelestialBodySnapshot): String = when (body.id) {
        "mercury" ->
            "Photorealistic true-color 3D space probe render of planet Mercury centered on a pure solid pitch-black #000000 background. Authentic NASA MESSENGER natural colors: muted slate-grey, warm taupe, and dusty charcoal heavily cratered silicate crust, sharp Caloris impact basin relief, crisp side terminator line, zero atmosphere. Ultra-sharp scientific photography, zero text, zero watermark."
        "venus" ->
            "Photorealistic true-color 3D space probe render of planet Venus centered on a pure solid pitch-black #000000 background. Authentic natural colors: luminous pale butter-cream, soft champagne yellow, and warm ivory swirling sulfuric acid clouds with delicate golden atmospheric limb glow and crescent terminator shadow. Ultra-sharp scientific imagery, zero text, zero watermark."
        "mars" ->
            "Photorealistic true-color 3D space probe render of planet Mars centered on a pure solid pitch-black #000000 background. Authentic NASA natural colors: rich rusty terracotta red, burnt ochre, dusty sienna basalt plains, deep Valles Marineris canyon shadows, crisp white polar ice cap gleaming softly, razor-thin dusty orange-blue atmospheric edge glow and sharp terminator line. Zero text, zero watermark."
        "jupiter" ->
            "Photorealistic true-color 3D space probe render of planet Jupiter centered on a pure solid pitch-black #000000 background. Authentic NASA Juno natural colors: turbulent swirling ivory cream, warm ochre, terracotta rust, burnt amber, and pale slate-blue cloud belts, vivid brick red-orange Great Red Spot storm oval, dramatic side terminator shadow fading into deep black. Zero text, zero watermark."
        "saturn" ->
            "Photorealistic true-color 3D space probe render of planet Saturn centered on a pure solid pitch-black #000000 background. Authentic NASA Cassini natural colors: warm pale golden-beige and soft butterscotch banded atmosphere, delicate cream, amber, and cool icy grey-white multi-band rings with sharp Cassini Division, realistic crisp shadow cast across rear rings. Zero text, zero watermark."
        "uranus" ->
            "Photorealistic true-color 3D space telescope render of ice giant planet Uranus centered on a pure solid pitch-black #000000 background. Authentic natural Voyager colors: serene pale aquamarine-cyan methane haze sphere tilted 98 degrees on its side with soft polar brightening and delicate razor-thin vertical icy rings. Ultra-sharp scientific photography, zero text, zero watermark."
        "neptune" ->
            "Photorealistic true-color 3D space telescope render of ice giant planet Neptune centered on a pure solid pitch-black #000000 background. Authentic natural Voyager colors: vivid deep azure and cobalt blue stormy methane atmosphere, bright crisp white high-altitude cirrus cloud streaks, Great Dark Spot deep navy storm oval, thin luminous sapphire atmospheric rim glow. Zero text, zero watermark."
        "moon" ->
            "Photorealistic true-color 3D Apollo orbital render of Earth's Moon centered on a pure solid pitch-black #000000 background. Authentic natural colors: pale ivory-silver highlands, dark basaltic slate-grey maria plains, ultra-sharp crater relief along the dramatic terminator line. Zero text, zero watermark."
        "sun" ->
            "Photorealistic true-color 3D solar observatory render of the Sun centered on a pure solid pitch-black #000000 background. Authentic SDO natural solar tones: luminous golden-white photosphere granulation cells, warm amber and fiery orange convective plasma filaments, subtle dark sunspot umbrae, radiant golden coronal loops arching along the limb. Zero text, zero watermark."
        else -> when (body.kind) {
            CelestialKind.STAR -> {
                val colorDesc = when (body.spectralOrPhase.firstOrNull()?.uppercaseChar()) {
                    'O' -> "intense electric blue-white supergiant"
                    'B' -> "luminous sapphire-blue and pure white giant"
                    'A' -> "brilliant crisp ice-white with subtle pale blue corona"
                    'F' -> "soft warm cream-white luminous"
                    'G' -> "radiant golden-white solar"
                    'K' -> "rich warm amber-orange giant"
                    'M' -> "deep dramatic crimson-orange and fiery amber red supergiant"
                    else -> "natural radiant white-gold"
                }
                "Photorealistic true-color 3D close-up space telescope render of the $colorDesc star ${body.name} (spectral class ${body.spectralOrPhase}) centered on a pure solid pitch-black #000000 background. Extreme optical detail showing convective plasma granulation surface, dark magnetic regions, and a luminous naturally colored corona halo fading smoothly into deep black space. Zero text, zero watermark."
            }
            CelestialKind.CONSTELLATION ->
                "Photorealistic true-color fine-art deep-sky observatory plate representing the constellation ${body.name} (${body.subtitle}) on a pure solid pitch-black #000000 background. Ultra-sharp pinpoint stars in their authentic natural blue, white, gold, and amber spectral colors, faint delicate cosmic dust lanes and subtle true-color emission nebula wisps. No lines, no text, no watermark."
            else ->
                "Photorealistic true-color 3D space telescope render of celestial object ${body.name} centered on a pure solid pitch-black #000000 background. Authentic scientific natural colors, crisp optical detail, zero text, zero watermark."
        }
    }

    fun factsFor(body: CelestialBodySnapshot): List<AstroFactItem> = when (body.id) {
        "sun" -> listOf(
            AstroFactItem("DIÂMETRO", "1.392.700 km"),
            AstroFactItem("MASSA", "1,99 × 10³⁰ kg"),
            AstroFactItem("TEMP. SUPERFÍCIE", "5.505 °C"),
            AstroFactItem("GRAVIDADE", "274,0 m/s²"),
            AstroFactItem("ROTAÇÃO EQUATORIAL", "25,4 dias"),
            AstroFactItem("COR REAL", realColorLabel(body))
        )
        "moon" -> listOf(
            AstroFactItem("DIÂMETRO", "3.474 km"),
            AstroFactItem("GRAVIDADE", "1,62 m/s²"),
            AstroFactItem("PERÍODO ORBITAL", "27,3 dias"),
            AstroFactItem("CICLO SINÓDICO", "29,5 dias"),
            AstroFactItem("TEMP. MÉDIA", "−173° a 127 °C"),
            AstroFactItem("COR REAL", realColorLabel(body))
        )
        "mercury" -> listOf(
            AstroFactItem("DIÂMETRO", "4.879 km"),
            AstroFactItem("GRAVIDADE", "3,70 m/s²"),
            AstroFactItem("ANO ORBITAL", "88 dias"),
            AstroFactItem("DIA SIDERAL", "58,6 dias"),
            AstroFactItem("TEMPERATURA", "−180° a 430 °C"),
            AstroFactItem("COR REAL", realColorLabel(body))
        )
        "venus" -> listOf(
            AstroFactItem("DIÂMETRO", "12.104 km"),
            AstroFactItem("GRAVIDADE", "8,87 m/s²"),
            AstroFactItem("ANO ORBITAL", "224,7 dias"),
            AstroFactItem("ROTAÇÃO", "243 dias (retróg.)"),
            AstroFactItem("TEMP. SUPERFÍCIE", "465 °C"),
            AstroFactItem("COR REAL", realColorLabel(body))
        )
        "mars" -> listOf(
            AstroFactItem("DIÂMETRO", "6.779 km"),
            AstroFactItem("GRAVIDADE", "3,72 m/s²"),
            AstroFactItem("ANO ORBITAL", "687 dias"),
            AstroFactItem("DURAÇÃO DO DIA", "24h 37m"),
            AstroFactItem("TEMP. MÉDIA", "−63 °C"),
            AstroFactItem("SATÉLITES", "2 (Fobos e Deimos)")
        )
        "jupiter" -> listOf(
            AstroFactItem("DIÂMETRO", "139.820 km"),
            AstroFactItem("GRAVIDADE", "24,79 m/s²"),
            AstroFactItem("ANO ORBITAL", "11,86 anos"),
            AstroFactItem("DURAÇÃO DO DIA", "9h 55m"),
            AstroFactItem("TEMP. NUVENS", "−110 °C"),
            AstroFactItem("SATÉLITES", "95 conhecidas")
        )
        "saturn" -> listOf(
            AstroFactItem("DIÂMETRO", "116.460 km"),
            AstroFactItem("GRAVIDADE", "10,44 m/s²"),
            AstroFactItem("ANO ORBITAL", "29,45 anos"),
            AstroFactItem("DURAÇÃO DO DIA", "10h 33m"),
            AstroFactItem("TEMP. NUVENS", "−140 °C"),
            AstroFactItem("SATÉLITES", "146 conhecidas")
        )
        "uranus" -> listOf(
            AstroFactItem("DIÂMETRO", "50.724 km"),
            AstroFactItem("GRAVIDADE", "8,69 m/s²"),
            AstroFactItem("ANO ORBITAL", "84 anos"),
            AstroFactItem("INCLINAÇÃO AXIAL", "97,8°"),
            AstroFactItem("TEMP. NUVENS", "−195 °C"),
            AstroFactItem("SATÉLITES", "28 conhecidas")
        )
        "neptune" -> listOf(
            AstroFactItem("DIÂMETRO", "49.244 km"),
            AstroFactItem("GRAVIDADE", "11,15 m/s²"),
            AstroFactItem("ANO ORBITAL", "164,8 anos"),
            AstroFactItem("DURAÇÃO DO DIA", "16h 06m"),
            AstroFactItem("TEMP. NUVENS", "−200 °C"),
            AstroFactItem("SATÉLITES", "16 conhecidas")
        )
        else -> when (body.kind) {
            CelestialKind.STAR -> {
                val star = AstronomicalCatalog.starById[body.id]
                val approxTemp = estimateStarTemperature(star?.spectralType ?: body.spectralOrPhase)
                val starColorClass = describeSpectralClass(star?.spectralType ?: body.spectralOrPhase)
                listOf(
                    AstroFactItem("DESIGNAÇÃO", star?.designation ?: "Catálogo J2000"),
                    AstroFactItem("CLASSE ESPECTRAL", star?.spectralType ?: body.spectralOrPhase),
                    AstroFactItem("TEMPERATURA EST.", approxTemp),
                    AstroFactItem("COR ESPECTRAL", starColorClass),
                    AstroFactItem("DISTÂNCIA", body.distanceLabel),
                    AstroFactItem("MAGNITUDE AP.", "%.2f".format(body.magnitude))
                )
            }
            CelestialKind.CONSTELLATION -> {
                val c = AstronomicalCatalog.constellations.firstOrNull { "const_${it.id}" == body.id }
                listOf(
                    AstroFactItem("NOME LATINO", c?.latinName ?: body.subtitle),
                    AstroFactItem("ABREVIAÇÃO IAU", c?.abbreviation ?: "—"),
                    AstroFactItem("HEMISFÉRIO", c?.hemisphere ?: "—"),
                    AstroFactItem("ÁREA CELESTE", if (c != null) "${c.areaDegSq} graus²" else body.distanceLabel),
                    AstroFactItem("AR CENTRAL", AstroMath.formatRa(body.equatorial.raHours)),
                    AstroFactItem("SEGMENTOS", "${c?.segments?.size ?: 0} ligações")
                )
            }
            else -> emptyList()
        }
    }

    private fun estimateStarTemperature(spectral: String): String = when (spectral.firstOrNull()?.uppercaseChar()) {
        'O' -> "30.000+ K"
        'B' -> "10.000 – 30.000 K"
        'A' -> "7.500 – 10.000 K"
        'F' -> "6.000 – 7.500 K"
        'G' -> "5.200 – 6.000 K"
        'K' -> "3.700 – 5.200 K"
        'M' -> "2.400 – 3.700 K"
        else -> "Estelar"
    }

    private fun describeSpectralClass(spectral: String): String = when (spectral.firstOrNull()?.uppercaseChar()) {
        'O' -> "Azul intenso"
        'B' -> "Azul-branca"
        'A' -> "Branco-azulada"
        'F' -> "Branco-creme"
        'G' -> "Amarelo solar"
        'K' -> "Alaranjada"
        'M' -> "Vermelho-âmbar"
        else -> "Estelar natural"
    }
}
