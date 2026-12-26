package com.example.astro

import java.util.Calendar
import java.util.TimeZone

object AstronomicalCatalog {

    val stars: List<StarEntry> = listOf(
        // Cruzeiro do Sul (Crux)
        StarEntry("acrux", "Acrux", "α Cru", "cru", "Cruzeiro do Sul", 12.4433, -63.0991, 0.76, "B0.5IV", 320.0, "Estrela mais brilhante do Cruzeiro do Sul e sistema múltiplo na Via Láctea meridional."),
        StarEntry("mimosa", "Mimosa", "β Cru", "cru", "Cruzeiro do Sul", 12.7953, -59.6888, 1.25, "B0.5III", 280.0, "Gigante azul pulsante que marca o braço leste da cruz austral."),
        StarEntry("gacrux", "Gacrux", "γ Cru", "cru", "Cruzeiro do Sul", 12.5194, -57.1132, 1.63, "M3.5III", 89.0, "Gigante vermelha próxima no topo do Cruzeiro do Sul, contrastando com suas companheiras azuis."),
        StarEntry("imai", "Imai", "δ Cru", "cru", "Cruzeiro do Sul", 12.2525, -58.7489, 2.79, "B2IV", 345.0, "Subgigante azul-esbranquiçada que completa o braço oeste do Cruzeiro do Sul."),

        // Centauro (Centaurus)
        StarEntry("alpha_cen", "Alfa Centauri", "α Cen", "cen", "Centauro", 14.6601, -60.8340, -0.27, "G2V", 4.37, "Sistema estelar mais próximo do Sol, composto por Rigil Kentaurus, Toliman e Próxima Centauri."),
        StarEntry("hadar", "Hadar", "β Cen", "cen", "Centauro", 14.0637, -60.3730, 0.61, "B1III", 390.0, "Uma das pontas de referência que apontam diretamente para o Cruzeiro do Sul."),
        StarEntry("menkent", "Menkent", "θ Cen", "cen", "Centauro", 14.1114, -36.3700, 2.06, "K0III", 59.0, "Gigante alaranjada que marca o ombro do Centauro."),

        // Órion (Orion)
        StarEntry("betelgeuse", "Betelgeuse", "α Ori", "ori", "Órion", 5.9195, 7.4071, 0.50, "M1-2Ia", 548.0, "Supergigante vermelha variável no ombro de Órion, em estágio avançado de evolução estelar."),
        StarEntry("rigel", "Rigel", "β Ori", "ori", "Órion", 5.2423, -8.2016, 0.13, "B8Ia", 863.0, "Supergigante azul extremamente luminosa que forma o pé oeste de Órion."),
        StarEntry("bellatrix", "Bellatrix", "γ Ori", "ori", "Órion", 5.4189, 6.3497, 1.64, "B2III", 250.0, "Estrela guerreira azul-branca no ombro oposto a Betelgeuse."),
        StarEntry("alnitak", "Alnitak", "ζ Ori", "ori", "Órion", 5.6793, -1.9426, 1.77, "O9.5Ib", 1260.0, "Estrela leste das Três Marias, próxima à Nebulosa da Chama e Cabeça de Cavalo."),
        StarEntry("alnilam", "Alnilam", "ε Ori", "ori", "Órion", 5.6036, -1.2019, 1.69, "B0Ia", 2000.0, "Estrela central do cinturão de Órion, uma das supergigantes mais brilhantes da região."),
        StarEntry("mintaka", "Mintaka", "δ Ori", "ori", "Órion", 5.5334, -0.2991, 2.23, "O9.5II", 1200.0, "Estrela oeste do cinturão de Órion, situada quase exatamente sobre o equador celeste."),
        StarEntry("saiph", "Saiph", "κ Ori", "ori", "Órion", 5.7959, -9.6696, 2.09, "B0.5Ia", 650.0, "Supergigante azul que marca o joelho leste de Órion."),

        // Cão Maior (Canis Major)
        StarEntry("sirius", "Sirius", "α CMa", "cma", "Cão Maior", 6.7525, -16.7161, -1.46, "A1V", 8.6, "Estrela mais brilhante do céu noturno terrestre, um sistema binário com a anã branca Sirius B."),
        StarEntry("adhara", "Adhara", "ε CMa", "cma", "Cão Maior", 6.9771, -28.9721, 1.50, "B2II", 430.0, "Segunda estrela mais brilhante do Cão Maior e intensa fonte de radiação ultravioleta."),
        StarEntry("wezen", "Wezen", "δ CMa", "cma", "Cão Maior", 7.1399, -26.3932, 1.83, "F8Ia", 1790.0, "Supergigante amarelo-branca de grande porte no dorso do Cão Maior."),
        StarEntry("mirzam", "Mirzam", "β CMa", "cma", "Cão Maior", 6.3783, -17.9559, 1.98, "B1II", 493.0, "Conhecida como 'a anunciadora', nasce pouco antes de Sirius."),
        StarEntry("aludra", "Aludra", "η CMa", "cma", "Cão Maior", 7.4016, -29.3031, 2.45, "B5Ia", 2000.0, "Supergigante azul luminosa na extremidade da cauda."),

        // Carina / Canopus
        StarEntry("canopus", "Canopus", "α Car", "car", "Carina", 6.3992, -52.6957, -0.74, "A9II", 310.0, "Segunda estrela mais brilhante do céu, amplamente usada em navegação astronômica e espacial."),
        StarEntry("achernar", "Achernar", "α Eri", "eri", "Erídano", 1.6286, -57.2368, 0.46, "B6Vep", 139.0, "Uma das estrelas de rotação mais rápida conhecida, achatada nos polos."),
        StarEntry("fomalhaut", "Fomalhaut", "α PsA", "psa", "Peixe Austral", 22.9608, -29.6222, 1.16, "A3V", 25.0, "Estrela jovem cercada por um proeminente disco de detritos empoeirado."),

        // Escorpião (Scorpius)
        StarEntry("antares", "Antares", "α Sco", "sco", "Escorpião", 16.4901, -26.4320, 0.96, "M1.5Iab", 550.0, "Coração do Escorpião, supergigante vermelha com raio centenas de vezes maior que o Sol."),
        StarEntry("shaula", "Shaula", "λ Sco", "sco", "Escorpião", 17.5601, -37.1038, 1.62, "B2IV", 570.0, "Estrela azul brilhante que marca o ferrão na cauda do Escorpião."),
        StarEntry("sargas", "Sargas", "θ Sco", "sco", "Escorpião", 17.6220, -42.9978, 1.87, "F1II", 300.0, "Gigante branco-amarelada na curva sul do Escorpião."),
        StarEntry("dschubba", "Dschubba", "δ Sco", "sco", "Escorpião", 16.0055, -22.6217, 2.32, "B0.3IV", 440.0, "Estrela Be variável localizada na frente do Escorpião."),
        StarEntry("graffias", "Graffias", "β Sco", "sco", "Escorpião", 16.0906, -19.8055, 2.62, "B1V", 400.0, "Belo sistema estelar duplo observável com pequenos telescópios."),
        StarEntry("larawag", "Larawag", "ε Sco", "sco", "Escorpião", 16.8361, -34.2932, 2.29, "K1III", 64.0, "Gigante alaranjada estável no corpo do Escorpião."),

        // Touro (Taurus)
        StarEntry("aldebaran", "Aldebaran", "α Tau", "tau", "Touro", 4.5987, 16.5093, 0.85, "K5III", 65.0, "Gigante alaranjada que forma o olho do Touro, em primeiro plano diante do aglomerado das Híades."),
        StarEntry("elnath", "Elnath", "β Tau", "tau", "Touro", 5.4382, 28.6075, 1.65, "B7III", 131.0, "Gigante azul brilhante que representa a ponta do chifre norte do Touro."),
        StarEntry("tianguan", "Tianguan", "ζ Tau", "tau", "Touro", 5.6274, 21.1425, 3.00, "B4IIIp", 440.0, "Chifre sul do Touro, próximo à famosa Nebulosa do Caranguejo (M1)."),
        StarEntry("alcyone", "Alcione", "η Tau", "tau", "Touro", 3.7914, 24.1051, 2.87, "B7IIIe", 440.0, "Estrela mais luminosa do aglomerado aberto das Plêiades (M45)."),

        // Gêmeos (Gemini)
        StarEntry("pollux", "Pollux", "β Gem", "gem", "Gêmeos", 7.7553, 28.0262, 1.14, "K0III", 34.0, "Gigante laranja mais brilhante de Gêmeos, abrigando o exoplaneta confirmado Thestias."),
        StarEntry("castor", "Castor", "α Gem", "gem", "Gêmeos", 7.5767, 31.8883, 1.58, "A1V", 51.0, "Fascinante sistema sêxtuplo de estrelas orbitando em três pares."),
        StarEntry("alhena", "Alhena", "γ Gem", "gem", "Gêmeos", 6.6285, 16.3993, 1.93, "A1.5IV", 109.0, "Subgigante branca nos pés dos gêmeos celestes."),

        // Leão (Leo)
        StarEntry("regulus", "Regulus", "α Leo", "leo", "Leão", 10.1395, 11.9672, 1.35, "B8IVn", 79.0, "O coração do Leão, situado muito próximo da eclíptica."),
        StarEntry("denebola", "Denebola", "β Leo", "leo", "Leão", 11.8177, 14.5721, 2.14, "A3V", 36.0, "Marca a cauda do Leão e é circundada por um disco frio de poeira."),
        StarEntry("algieba", "Algieba", "γ Leo", "leo", "Leão", 10.3329, 19.8415, 2.08, "K1III", 130.0, "Estrela dupla dourada espetacular em telescópios amadores."),

        // Cisne (Cygnus)
        StarEntry("deneb", "Deneb", "α Cyg", "cyg", "Cisne", 20.6905, 45.2803, 1.25, "A2Ia", 2615.0, "Uma das estrelas mais intrinsecamente luminosas visíveis a olho nu."),
        StarEntry("sadr", "Sadr", "γ Cyg", "cyg", "Cisne", 20.3705, 40.2567, 2.23, "F8Ib", 1800.0, "Coração da Cruz do Norte, rodeada por densas nebulosas de emissão."),
        StarEntry("albireo", "Albireo", "β Cyg", "cyg", "Cisne", 19.5120, 27.9597, 3.08, "K3II", 430.0, "Celebrada estrela dupla com intenso contraste entre dourado e azul."),
        StarEntry("gienah", "Gienah", "ε Cyg", "cyg", "Cisne", 20.7702, 33.9703, 2.48, "K0III", 73.0, "Asa sul da constelação do Cisne."),
        StarEntry("fawaris", "Fawaris", "δ Cyg", "cyg", "Cisne", 19.7496, 45.1308, 2.87, "B9.5III", 165.0, "Asa norte do Cisne."),

        // Águia (Aquila) e Lira (Lyra)
        StarEntry("altair", "Altair", "α Aql", "aql", "Águia", 19.8464, 8.8683, 0.77, "A7V", 16.7, "Estrela próxima de rotação acelerada, vértice sul do Triângulo de Verão."),
        StarEntry("tarazed", "Tarazed", "γ Aql", "aql", "Águia", 19.7710, 10.6133, 2.72, "K3II", 395.0, "Gigante alaranjada que acompanha Altair no pescoço da Águia."),
        StarEntry("alshain", "Alshain", "β Aql", "aql", "Águia", 19.9219, 6.4068, 3.71, "G8IV", 45.0, "Subgigante amarela próxima a Altair."),
        StarEntry("vega", "Vega", "α Lyr", "lyr", "Lira", 18.6156, 38.7837, 0.03, "A0Va", 25.0, "Referência histórica de magnitude zero e uma das estrelas mais estudadas da astrofísica."),
        StarEntry("sheliak", "Sheliak", "β Lyr", "lyr", "Lira", 18.8347, 33.3627, 3.52, "B8II", 960.0, "Sistema binário eclipsante protótipo com transferência de massa."),
        StarEntry("sulafat", "Sulafat", "γ Lyr", "lyr", "Lira", 18.9822, 32.6896, 3.25, "B9III", 620.0, "Gigante azul na base do paralelogramo da Lira."),

        // Ursa Maior & Cassiopeia & Boötes & Virgo
        StarEntry("dubhe", "Dubhe", "α UMa", "uma", "Ursa Maior", 11.0621, 61.7510, 1.79, "K0III", 123.0, "Estrela guia superior do Grande Carro que aponta para Polaris."),
        StarEntry("merak", "Merak", "β UMa", "uma", "Ursa Maior", 11.0307, 56.3824, 2.37, "A1V", 80.0, "Estrela guia inferior da Ursa Maior."),
        StarEntry("phecda", "Phecda", "γ UMa", "uma", "Ursa Maior", 11.8972, 53.6948, 2.44, "A0Ve", 83.0, "Vértice sudeste da tigela do Grande Carro."),
        StarEntry("megrez", "Megrez", "δ UMa", "uma", "Ursa Maior", 12.2571, 57.0326, 3.31, "A3V", 80.5, "Liga a tigela ao cabo da Ursa Maior."),
        StarEntry("alioth", "Alioth", "ε UMa", "uma", "Ursa Maior", 12.9005, 55.9598, 1.77, "A1IIIp", 83.0, "Estrela mais brilhante da constelação da Ursa Maior."),
        StarEntry("mizar", "Mizar", "ζ UMa", "uma", "Ursa Maior", 13.3988, 54.9254, 2.23, "A2V", 83.0, "Famoso par visual com Alcor no cabo do Grande Carro."),
        StarEntry("alkaid", "Alkaid", "η UMa", "uma", "Ursa Maior", 13.7923, 49.3133, 1.86, "B3V", 104.0, "Extremidade do cabo da Ursa Maior."),
        StarEntry("polaris", "Polaris", "α UMi", "umi", "Ursa Menor", 2.5303, 89.2641, 1.98, "F7Ib", 433.0, "Estrela do Norte, situada a menos de 1° do polo celeste norte."),
        StarEntry("caph", "Caph", "β Cas", "cas", "Cassiopeia", 0.1529, 59.1498, 2.28, "F2III", 55.0, "Estrela na extremidade oeste do icônico 'W' de Cassiopeia."),
        StarEntry("schedar", "Schedar", "α Cas", "cas", "Cassiopeia", 0.6751, 56.5373, 2.24, "K0IIIa", 228.0, "Gigante laranja mais luminosa de Cassiopeia."),
        StarEntry("gamma_cas", "Gamma Cas", "γ Cas", "cas", "Cassiopeia", 0.9451, 60.7167, 2.15, "B0.5IVe", 550.0, "Vértice central do 'W', estrela de rotação veloz."),
        StarEntry("ruchbah", "Ruchbah", "δ Cas", "cas", "Cassiopeia", 1.4303, 60.2353, 2.68, "A5IV", 99.0, "Estrela eclipsante do quadrilátero de Cassiopeia."),
        StarEntry("segin", "Segin", "ε Cas", "cas", "Cassiopeia", 1.9066, 63.6701, 3.38, "B3III", 442.0, "Ponta leste de Cassiopeia."),
        StarEntry("arcturus", "Arcturus", "α Boo", "boo", "Boieiro", 14.2610, 19.1824, -0.05, "K1.5III", 36.7, "Estrela mais brilhante do hemisfério norte celeste, uma gigante alaranjada."),
        StarEntry("spica", "Spica", "α Vir", "vir", "Virgem", 13.4199, -11.1613, 0.97, "B1III", 250.0, "Binária espectroscópica muito próxima que marca a espiga de trigo de Virgem.")
    )

    val starById: Map<String, StarEntry> = stars.associateBy { it.id }

    val constellations: List<ConstellationEntry> = listOf(
        ConstellationEntry(
            id = "cru", name = "Cruzeiro do Sul", latinName = "Crux", abbreviation = "Cru",
            hemisphere = "Sul", centerRaHours = 12.45, centerDecDeg = -60.0, areaDegSq = 68,
            description = "Menor e mais icônica constelação oficial, essencial para localizar o polo sul celeste.",
            segments = listOf("acrux" to "gacrux", "mimosa" to "imai")
        ),
        ConstellationEntry(
            id = "ori", name = "Órion", latinName = "Orion", abbreviation = "Ori",
            hemisphere = "Equatorial", centerRaHours = 5.58, centerDecDeg = 0.0, areaDegSq = 594,
            description = "Uma das constelações mais reconhecíveis do planeta, lar do cinturão das Três Marias.",
            segments = listOf(
                "betelgeuse" to "bellatrix",
                "betelgeuse" to "alnitak",
                "bellatrix" to "mintaka",
                "alnitak" to "alnilam",
                "alnilam" to "mintaka",
                "alnitak" to "saiph",
                "mintaka" to "rigel",
                "saiph" to "rigel"
            )
        ),
        ConstellationEntry(
            id = "sco", name = "Escorpião", latinName = "Scorpius", abbreviation = "Sco",
            hemisphere = "Sul", centerRaHours = 16.88, centerDecDeg = -31.0, areaDegSq = 497,
            description = "Constelação zodiacal marcante que se destaca em noites de inverno no hemisfério sul.",
            segments = listOf(
                "graffias" to "dschubba",
                "dschubba" to "antares",
                "antares" to "larawag",
                "larawag" to "sargas",
                "sargas" to "shaula"
            )
        ),
        ConstellationEntry(
            id = "cma", name = "Cão Maior", latinName = "Canis Major", abbreviation = "CMa",
            hemisphere = "Sul", centerRaHours = 6.9, centerDecDeg = -22.0, areaDegSq = 380,
            description = "Abriga Sirius, a estrela mais brilhante do céu noturno.",
            segments = listOf(
                "mirzam" to "sirius",
                "sirius" to "wezen",
                "wezen" to "adhara",
                "wezen" to "aludra"
            )
        ),
        ConstellationEntry(
            id = "cen", name = "Centauro", latinName = "Centaurus", abbreviation = "Cen",
            hemisphere = "Sul", centerRaHours = 14.2, centerDecDeg = -50.0, areaDegSq = 1060,
            description = "Vasta constelação austral que contém Alfa Centauri e o aglomerado Omega Centauri.",
            segments = listOf("alpha_cen" to "hadar", "hadar" to "menkent")
        ),
        ConstellationEntry(
            id = "tau", name = "Touro", latinName = "Taurus", abbreviation = "Tau",
            hemisphere = "Norte / Eq.", centerRaHours = 4.7, centerDecDeg = 20.0, areaDegSq = 797,
            description = "Contém Aldebaran e dois dos aglomerados estelares mais famosos: Plêiades e Híades.",
            segments = listOf("alcyone" to "aldebaran", "aldebaran" to "elnath", "aldebaran" to "tianguan")
        ),
        ConstellationEntry(
            id = "gem", name = "Gêmeos", latinName = "Gemini", abbreviation = "Gem",
            hemisphere = "Norte", centerRaHours = 7.2, centerDecDeg = 25.0, areaDegSq = 514,
            description = "Destaca-se pelas estrelas gêmeas Castor e Pollux.",
            segments = listOf("castor" to "pollux", "pollux" to "alhena", "castor" to "alhena")
        ),
        ConstellationEntry(
            id = "leo", name = "Leão", latinName = "Leo", abbreviation = "Leo",
            hemisphere = "Equatorial", centerRaHours = 10.7, centerDecDeg = 15.0, areaDegSq = 947,
            description = "Constelação zodiacal com perfil de foice bem definido liderado por Regulus.",
            segments = listOf("regulus" to "algieba", "algieba" to "denebola", "regulus" to "denebola")
        ),
        ConstellationEntry(
            id = "cyg", name = "Cisne", latinName = "Cygnus", abbreviation = "Cyg",
            hemisphere = "Norte", centerRaHours = 20.4, centerDecDeg = 40.0, areaDegSq = 804,
            description = "Cruza diretamente o plano da Via Láctea formando a Cruz do Norte.",
            segments = listOf(
                "deneb" to "sadr",
                "sadr" to "albireo",
                "fawaris" to "sadr",
                "sadr" to "gienah"
            )
        ),
        ConstellationEntry(
            id = "aql", name = "Águia", latinName = "Aquila", abbreviation = "Aql",
            hemisphere = "Equatorial", centerRaHours = 19.8, centerDecDeg = 8.5, areaDegSq = 652,
            description = "Liderada por Altair, facilmente localizada em pleno plano galáctico.",
            segments = listOf("tarazed" to "altair", "altair" to "alshain")
        ),
        ConstellationEntry(
            id = "lyr", name = "Lira", latinName = "Lyra", abbreviation = "Lyr",
            hemisphere = "Norte", centerRaHours = 18.8, centerDecDeg = 35.0, areaDegSq = 286,
            description = "Pequena constelação dominada por Vega e pela Nebulosa do Anel (M57).",
            segments = listOf("vega" to "sheliak", "sheliak" to "sulafat", "sulafat" to "vega")
        ),
        ConstellationEntry(
            id = "uma", name = "Ursa Maior", latinName = "Ursa Major", abbreviation = "UMa",
            hemisphere = "Norte", centerRaHours = 12.2, centerDecDeg = 55.0, areaDegSq = 1280,
            description = "Terceira maior constelação do céu, contendo o famoso asterismo do Grande Carro.",
            segments = listOf(
                "dubhe" to "merak",
                "merak" to "phecda",
                "phecda" to "megrez",
                "megrez" to "dubhe",
                "megrez" to "alioth",
                "alioth" to "mizar",
                "mizar" to "alkaid"
            )
        ),
        ConstellationEntry(
            id = "cas", name = "Cassiopeia", latinName = "Cassiopeia", abbreviation = "Cas",
            hemisphere = "Norte", centerRaHours = 1.0, centerDecDeg = 60.0, areaDegSq = 598,
            description = "Facilmente identificável pelo formato distinto em 'W' ou 'M'.",
            segments = listOf(
                "caph" to "schedar",
                "schedar" to "gamma_cas",
                "gamma_cas" to "ruchbah",
                "ruchbah" to "segin"
            )
        )
    )

    private fun utcMillis(year: Int, month1Based: Int, day: Int, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.set(year, month1Based - 1, day, hour, minute, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    val upcomingEvents: List<AstroEvent> = listOf(
        AstroEvent(
            id = "evt_quadrantids_2027",
            title = "Chuva de Meteoros Quadrântidas",
            dateIso = "2027-01-03T23:00Z",
            epochMillis = utcMillis(2027, 1, 3, 23, 0),
            displayDate = "03 jan 2027",
            category = AstroEventCategory.METEOR_SHOWER,
            visibilityLabel = "Melhor antes do amanhecer",
            peakTimeLabel = "20:00 – 04:30 BRT",
            constellation = "Boieiro",
            summary = "Uma das chuvas mais intensas do ano, podendo atingir picos rápidos de 60 a 120 meteoros por hora em céus escuros.",
            isFeatured = true
        ),
        AstroEvent(
            id = "evt_venus_max_elong_2027",
            title = "Máxima Elongação Oeste de Vênus",
            dateIso = "2027-01-12T06:00Z",
            epochMillis = utcMillis(2027, 1, 12, 6, 0),
            displayDate = "12 jan 2027",
            category = AstroEventCategory.CONJUNCTION,
            visibilityLabel = "Visível a olho nu (Leste)",
            peakTimeLabel = "04:00 – 05:30 BRT",
            constellation = "Escorpião",
            summary = "Vênus atinge sua maior separação angular do Sol na madrugada, destacando-se como 'Estrela d'Alva'."
        ),
        AstroEvent(
            id = "evt_annular_solar_2027",
            title = "Eclipse Solar Anular",
            dateIso = "2027-02-06T16:00Z",
            epochMillis = utcMillis(2027, 2, 6, 16, 0),
            displayDate = "06 fev 2027",
            category = AstroEventCategory.ECLIPSE,
            visibilityLabel = "Parcial na América do Sul",
            peakTimeLabel = "12:15 – 14:40 BRT",
            constellation = "Capricórnio",
            summary = "A Lua cruza o disco solar criando um anel de fogo no cone de anularidade. Use óculos de eclipse certificados."
        ),
        AstroEvent(
            id = "evt_jupiter_opp_2027",
            title = "Oposição de Júpiter",
            dateIso = "2027-02-10T22:00Z",
            epochMillis = utcMillis(2027, 2, 10, 22, 0),
            displayDate = "10 fev 2027",
            category = AstroEventCategory.OPPOSITION,
            visibilityLabel = "Visível a noite toda",
            peakTimeLabel = "23:30 BRT",
            constellation = "Leão",
            summary = "Júpiter fica alinhado diretamente oposto ao Sol, atingindo seu brilho máximo e melhor tamanho aparente no telescópio."
        ),
        AstroEvent(
            id = "evt_equinox_mar_2027",
            title = "Equinócio de Outono (Sul)",
            dateIso = "2027-03-20T20:24Z",
            epochMillis = utcMillis(2027, 3, 20, 20, 24),
            displayDate = "20 mar 2027",
            category = AstroEventCategory.SOLSTICE,
            visibilityLabel = "Evento global",
            peakTimeLabel = "17:24 BRT",
            constellation = "Peixes",
            summary = "Momento em que o Sol cruza o equador celeste, igualando a duração aproximada do dia e da noite."
        ),
        AstroEvent(
            id = "evt_eta_aquariids_2027",
            title = "Chuva de Meteoros Eta Aquáridas",
            dateIso = "2027-05-06T04:00Z",
            epochMillis = utcMillis(2027, 5, 6, 4, 0),
            displayDate = "06 mai 2027",
            category = AstroEventCategory.METEOR_SHOWER,
            visibilityLabel = "Excelente no hemisfério sul",
            peakTimeLabel = "02:00 – 05:00 BRT",
            constellation = "Aquário",
            summary = "Detritos do cometa Halley produzem meteoros rápidos e luminosos com trilhas persistentes."
        ),
        AstroEvent(
            id = "evt_total_solar_2027",
            title = "Grande Eclipse Solar Total",
            dateIso = "2027-08-02T10:07Z",
            epochMillis = utcMillis(2027, 8, 2, 10, 7),
            displayDate = "02 ago 2027",
            category = AstroEventCategory.ECLIPSE,
            visibilityLabel = "Totalidade (Norte África / Oriente)",
            peakTimeLabel = "07:07 BRT",
            constellation = "Câncer",
            summary = "Um dos eclipses totais mais longos do século XXI, com mais de 6 minutos de totalidade máxima."
        ),
        AstroEvent(
            id = "evt_perseids_2027",
            title = "Chuva de Meteoros Perseidas",
            dateIso = "2027-08-12T23:00Z",
            epochMillis = utcMillis(2027, 8, 12, 23, 0),
            displayDate = "12 ago 2027",
            category = AstroEventCategory.METEOR_SHOWER,
            visibilityLabel = "Visível para o Norte",
            peakTimeLabel = "01:00 – 04:30 BRT",
            constellation = "Perseu",
            summary = "Clássica chuva de meteoros originada do cometa Swift-Tuttle, famosa por bólidos brilhantes."
        ),
        AstroEvent(
            id = "evt_geminids_2027",
            title = "Chuva de Meteoros Gemínidas",
            dateIso = "2027-12-14T22:00Z",
            epochMillis = utcMillis(2027, 12, 14, 22, 0),
            displayDate = "14 dez 2027",
            category = AstroEventCategory.METEOR_SHOWER,
            visibilityLabel = "Excelente em ambos hemisférios",
            peakTimeLabel = "23:00 – 04:00 BRT",
            constellation = "Gêmeos",
            summary = "Originada do asteroide 3200 Phaethon, entrega meteoros lentos, densos e altamente fotogênicos."
        )
    )
}
