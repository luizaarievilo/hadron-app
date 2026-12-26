package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.astro.AstroFactsCatalog
import com.example.astro.CelestialBodySnapshot
import com.example.astro.ObserverLocation
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "HadronAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class SkyBriefing(
    val headline: String,
    val bestWindow: String,
    val highlights: List<String>,
    val observationTip: String
)

enum class HadronImageAspect(val label: String, val sdkRatio: AspectRatio) {
    SQUARE_1_1("1:1", AspectRatio.SQUARE_1x1),
    PORTRAIT_2_3("2:3", AspectRatio.PORTRAIT_2x3),
    LANDSCAPE_3_2("3:2", AspectRatio.LANDSCAPE_3x2),
    PORTRAIT_3_4("3:4", AspectRatio.PORTRAIT_3x4),
    LANDSCAPE_4_3("4:3", AspectRatio.LANDSCAPE_4x3),
    PORTRAIT_9_16("9:16", AspectRatio.PORTRAIT_9x16),
    LANDSCAPE_16_9("16:9", AspectRatio.LANDSCAPE_16x9)
}

enum class HadronImageSize(val label: String, val sdkSize: ImageSize) {
    SIZE_1K("1K", ImageSize.SIZE_1K),
    SIZE_2K("2K", ImageSize.SIZE_2K),
    SIZE_4K("4K", ImageSize.SIZE_4K)
}

class HadronAiService {

    private fun createTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryTextModel by lazy {
        createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackTextModel by lazy {
        createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val briefingSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string("Resumo direto das condições do céu hoje em português"),
            "bestWindow" to Schema.string("Melhor janela de horário para observação"),
            "highlights" to Schema.array(
                items = Schema.string(),
                description = "Lista curta de 3 destaques astronômicos visíveis"
            ),
            "observationTip" to Schema.string("Uma dica prática e objetiva para o observador")
        )
    )

    private fun createBriefingModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = briefingSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryBriefingModel by lazy {
        createBriefingModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackBriefingModel by lazy {
        createBriefingModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun streamAstroInsight(
        body: CelestialBodySnapshot,
        observer: ObserverLocation
    ): Flow<String> = flow {
        val prompt = """
            Você é um astrônomo do observatório Hadron. Responda em português do Brasil, de forma concisa, precisa e elegante (máximo 130 palavras, sem markdown pesado).
            Astro selecionado: ${body.name} (${body.subtitle}, ${body.kind.labelPt})
            Constelação: ${body.constellationName}
            Magnitude aparente: ${"%.2f".format(body.magnitude)}
            Distância: ${body.distanceLabel}
            Coordenadas atuais para ${observer.label} (lat ${"%.2f".format(observer.latitudeDeg)}, lon ${"%.2f".format(observer.longitudeDeg)}):
            Altitude: ${"%.1f".format(body.horizontal.altitudeDeg)}°, Azimute: ${"%.1f".format(body.horizontal.azimuthDeg)}°.
            Explique brevemente uma curiosidade astrofísica e dê uma orientação prática de observação agora (se está acima ou abaixo do horizonte e qual instrumento recomenda).
        """.trimIndent()

        var emittedAny = false
        val fullText = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val acc = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    emittedAny = true
                    acc.append(delta)
                    emit(acc.toString())
                }
            }
            acc.toString()
        }
        if (!emittedAny && fullText.isBlank()) {
            throw IllegalStateException("A IA retornou uma resposta vazia.")
        }
    }

    suspend fun generateSkyBriefing(
        observer: ObserverLocation,
        visibleTargets: List<String>,
        moonPhaseLabel: String
    ): SkyBriefing {
        val targetsText = visibleTargets.take(8).joinToString(", ").ifBlank { "Sirius, Vênus, Júpiter" }
        val prompt = """
            Crie um boletim astronômico conciso em português do Brasil para hoje em ${observer.label} (lat ${"%.2f".format(observer.latitudeDeg)}, lon ${"%.2f".format(observer.longitudeDeg)}).
            Fase lunar atual: $moonPhaseLabel.
            Principais astros acima do horizonte agora: $targetsText.
            Retorne no formato JSON solicitado com 3 destaques curtos e objetivos.
        """.trimIndent()

        val jsonStr = runWithFallback(primaryBriefingModel, fallbackBriefingModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonStr.isBlank()) {
            throw IllegalStateException("A IA retornou um boletim vazio.")
        }
        val json = JSONObject(jsonStr)
        val arr = json.optJSONArray("highlights")
        val highlights = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i)
                    if (value.isNotBlank()) add(value)
                }
            }
        }
        return SkyBriefing(
            headline = json.optString("headline", "Panorama celeste atualizado"),
            bestWindow = json.optString("bestWindow", "Após o crepúsculo náutico"),
            highlights = highlights,
            observationTip = json.optString("observationTip", "Aguarde 20 minutos para adaptação dos olhos ao escuro.")
        )
    }

    suspend fun generateAstroImage(
        prompt: String,
        aspect: HadronImageAspect,
        size: HadronImageSize
    ): Bitmap {
        val cleanPrompt = prompt.trim()
        require(cleanPrompt.isNotEmpty()) { "Descreva a cena astronômica desejada." }

        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            imageConfig = ImageConfig.builder()
                .setAspectRatio(aspect.sdkRatio)
                .setImageSize(size.sdkSize)
                .build()
        }

        val model = Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = config
        )

        val enrichedPrompt =
            "Minimalist high-contrast fine-art black and white astrophotography: $cleanPrompt. Pure monochrome obsidian black and silver-white tones, sharp observatory telescope optics aesthetic, no text, no watermark."

        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = model.generateContent(enrichedPrompt)
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image ?: throw IllegalStateException("Nenhuma imagem foi retornada pelo modelo.")
        }
    }

    suspend fun generateRealisticBodyRender(body: CelestialBodySnapshot): Bitmap {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            imageConfig = ImageConfig.builder()
                .setAspectRatio(AspectRatio.SQUARE_1x1)
                .setImageSize(ImageSize.SIZE_1K)
                .build()
        }

        val model = Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = config
        )

        val prompt = AstroFactsCatalog.build3DRenderPrompt(body)

        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = model.generateContent(prompt)
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image ?: throw IllegalStateException("Nenhuma renderização 3D foi retornada.")
        }
    }
}
