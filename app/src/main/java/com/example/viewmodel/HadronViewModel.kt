package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.HadronAiService
import com.example.ai.HadronImageAspect
import com.example.ai.HadronImageSize
import com.example.ai.SkyBriefing
import com.example.astro.AstroEvent
import com.example.astro.AstroFactsCatalog
import com.example.astro.AstroMath
import com.example.astro.AstronomicalCatalog
import com.example.astro.CelestialBodySnapshot
import com.example.astro.CelestialKind
import com.example.astro.EquatorialCoords
import com.example.astro.ObserverLocation
import com.example.data.EventAlertPreference
import com.example.data.HadronRepository
import com.example.data.ObservationInstrument
import com.example.data.ObservationRecord
import com.example.data.SkyCondition
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiTextState {
    data object Idle : AiTextState
    data object Loading : AiTextState
    data class Streaming(val text: String) : AiTextState
    data class Success(val text: String) : AiTextState
    data class Error(val message: String) : AiTextState
}

sealed interface BriefingState {
    data object Idle : BriefingState
    data object Loading : BriefingState
    data class Success(val briefing: SkyBriefing) : BriefingState
    data class Error(val message: String) : BriefingState
}

sealed interface ImageGenState {
    data object Idle : ImageGenState
    data object Loading : ImageGenState
    data class Success(val bitmap: Bitmap) : ImageGenState
    data class Error(val message: String) : ImageGenState
}

sealed interface BodyRenderState {
    data object Idle : BodyRenderState
    data object Loading : BodyRenderState
    data class Success(val bitmap: Bitmap) : BodyRenderState
    data class Error(val message: String) : BodyRenderState
}

data class SkyFilters(
    val showStars: Boolean = true,
    val showConstellations: Boolean = true,
    val showPlanets: Boolean = true,
    val showGrid: Boolean = true,
    val showLabels: Boolean = true,
    val sensorMode: Boolean = false
)

class HadronViewModel(
    private val repository: HadronRepository,
    private val aiService: HadronAiService
) : ViewModel() {

    private val _observerLocation = MutableStateFlow(ObserverLocation())
    val observerLocation: StateFlow<ObserverLocation> = _observerLocation.asStateFlow()

    private val _epochMillis = MutableStateFlow(System.currentTimeMillis())
    val epochMillis: StateFlow<Long> = _epochMillis.asStateFlow()

    private val _filters = MutableStateFlow(SkyFilters())
    val filters: StateFlow<SkyFilters> = _filters.asStateFlow()

    private val _selectedBody = MutableStateFlow<CelestialBodySnapshot?>(null)
    val selectedBody: StateFlow<CelestialBodySnapshot?> = _selectedBody.asStateFlow()

    private val _focusRequest = MutableStateFlow<Pair<Double, Double>?>(null)
    val focusRequest: StateFlow<Pair<Double, Double>?> = _focusRequest.asStateFlow()

    private val _insightState = MutableStateFlow<AiTextState>(AiTextState.Idle)
    val insightState: StateFlow<AiTextState> = _insightState.asStateFlow()

    private val _briefingState = MutableStateFlow<BriefingState>(BriefingState.Idle)
    val briefingState: StateFlow<BriefingState> = _briefingState.asStateFlow()

    private val _imageGenState = MutableStateFlow<ImageGenState>(ImageGenState.Idle)
    val imageGenState: StateFlow<ImageGenState> = _imageGenState.asStateFlow()

    private val _bodyRenderState = MutableStateFlow<BodyRenderState>(BodyRenderState.Idle)
    val bodyRenderState: StateFlow<BodyRenderState> = _bodyRenderState.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val bodyRenderCache = mutableMapOf<String, Bitmap>()
    private var insightJob: Job? = null
    private var bodyRenderJob: Job? = null

    val observationsState: StateFlow<UiState<List<ObservationRecord>>> =
        repository.observeObservations()
            .map<List<ObservationRecord>, UiState<List<ObservationRecord>>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing observations", error)
                emit(UiState.Error(error.message ?: "Não foi possível carregar o histórico."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val eventAlertsState: StateFlow<UiState<List<EventAlertPreference>>> =
        repository.observeEventAlerts()
            .map<List<EventAlertPreference>, UiState<List<EventAlertPreference>>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing event alerts", error)
                emit(UiState.Error(error.message ?: "Não foi possível carregar os alertas."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val liveBodies: StateFlow<List<CelestialBodySnapshot>> =
        combine(_epochMillis, _observerLocation) { millis, loc ->
            val jd = AstroMath.julianDateUtc(millis)
            val solar = AstroMath.computeSolarSystemBodies(millis, loc)
            val stars = AstronomicalCatalog.stars.map { s ->
                val eq = EquatorialCoords(s.raHours, s.decDeg)
                val hor = AstroMath.equatorialToHorizontal(eq, jd, loc)
                CelestialBodySnapshot(
                    id = s.id,
                    name = s.name,
                    subtitle = "${s.designation} · ${s.constellationName}",
                    kind = CelestialKind.STAR,
                    equatorial = eq,
                    horizontal = hor,
                    magnitude = s.magnitude,
                    distanceLabel = "%.1f anos-luz".format(s.distanceLy),
                    spectralOrPhase = s.spectralType,
                    constellationName = s.constellationName,
                    description = s.description
                )
            }
            val constellations = AstronomicalCatalog.constellations.map { c ->
                val eq = EquatorialCoords(c.centerRaHours, c.centerDecDeg)
                val hor = AstroMath.equatorialToHorizontal(eq, jd, loc)
                CelestialBodySnapshot(
                    id = "const_${c.id}",
                    name = c.name,
                    subtitle = "${c.latinName} (${c.abbreviation})",
                    kind = CelestialKind.CONSTELLATION,
                    equatorial = eq,
                    horizontal = hor,
                    magnitude = 1.5,
                    distanceLabel = "${c.areaDegSq} graus²",
                    spectralOrPhase = "Hemisfério ${c.hemisphere}",
                    constellationName = c.name,
                    description = c.description
                )
            }
            solar + stars + constellations
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    init {
        viewModelScope.launch {
            while (isActive) {
                delay(15_000L)
                _epochMillis.value = System.currentTimeMillis()
            }
        }
    }

    fun updateObserverLocation(location: ObserverLocation) {
        _observerLocation.value = location
    }

    fun refreshTime() {
        _epochMillis.value = System.currentTimeMillis()
    }

    fun updateFilters(transform: (SkyFilters) -> SkyFilters) {
        _filters.value = transform(_filters.value)
    }

    fun selectBody(body: CelestialBodySnapshot?) {
        _selectedBody.value = body
        insightJob?.cancel()
        bodyRenderJob?.cancel()
        _insightState.value = AiTextState.Idle
        if (body == null) {
            _bodyRenderState.value = BodyRenderState.Idle
            return
        }
        val cached = bodyRenderCache[body.id]
        if (cached != null) {
            _bodyRenderState.value = BodyRenderState.Success(cached)
        } else {
            _bodyRenderState.value = BodyRenderState.Idle
        }
    }

    fun ensureBodyPhotoRender(body: CelestialBodySnapshot) {
        val cached = bodyRenderCache[body.id]
        if (cached != null) {
            _bodyRenderState.value = BodyRenderState.Success(cached)
            return
        }
        if (!AstroFactsCatalog.hasExactBundledRender(body) && _bodyRenderState.value !is BodyRenderState.Loading) {
            requestBody3DRender(body, forceRefresh = false)
        }
    }

    fun requestBody3DRender(body: CelestialBodySnapshot, forceRefresh: Boolean = true) {
        if (!forceRefresh) {
            bodyRenderCache[body.id]?.let {
                _bodyRenderState.value = BodyRenderState.Success(it)
                return
            }
        }
        bodyRenderJob?.cancel()
        bodyRenderJob = viewModelScope.launch {
            _bodyRenderState.value = BodyRenderState.Loading
            try {
                val bitmap = aiService.generateRealisticBodyRender(body)
                bodyRenderCache[body.id] = bitmap
                if (_selectedBody.value?.id == body.id) {
                    _bodyRenderState.value = BodyRenderState.Success(bitmap)
                }
            } catch (e: TimeoutCancellationException) {
                if (_selectedBody.value?.id == body.id) {
                    _bodyRenderState.value = BodyRenderState.Error("Tempo esgotado na renderização 3D.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "3D body render failed for ${body.id}", e)
                if (_selectedBody.value?.id == body.id) {
                    _bodyRenderState.value = BodyRenderState.Error("Renderização indisponível no momento.")
                }
            }
        }
    }

    fun requestFocusOnBody(body: CelestialBodySnapshot) {
        _focusRequest.value = body.horizontal.azimuthDeg to body.horizontal.altitudeDeg.coerceIn(-45.0, 80.0)
        _selectedBody.value = body
    }

    fun consumeFocusRequest() {
        _focusRequest.value = null
    }

    fun requestAiInsight(body: CelestialBodySnapshot) {
        insightJob?.cancel()
        insightJob = viewModelScope.launch {
            _insightState.value = AiTextState.Loading
            try {
                var gotText = false
                aiService.streamAstroInsight(body, _observerLocation.value).collect { accumulated ->
                    gotText = true
                    _insightState.value = AiTextState.Streaming(accumulated)
                }
                val current = _insightState.value
                if (current is AiTextState.Streaming && gotText) {
                    _insightState.value = AiTextState.Success(current.text)
                } else {
                    _insightState.value = AiTextState.Error("Não foi possível gerar a análise agora.")
                }
            } catch (e: TimeoutCancellationException) {
                _insightState.value = AiTextState.Error("Tempo esgotado. Tente novamente.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI insight failed", e)
                _insightState.value = AiTextState.Error(e.localizedMessage ?: "Erro na análise astronômica.")
            }
        }
    }

    fun refreshSkyBriefing() {
        viewModelScope.launch {
            _briefingState.value = BriefingState.Loading
            try {
                val bodies = liveBodies.value
                val visible = bodies
                    .filter { it.isVisibleAboveHorizon && it.kind != CelestialKind.CONSTELLATION }
                    .sortedBy { it.magnitude }
                    .map { it.name }
                val moonPhase = bodies.firstOrNull { it.id == "moon" }?.spectralOrPhase ?: "Lua"
                val briefing = aiService.generateSkyBriefing(_observerLocation.value, visible, moonPhase)
                _briefingState.value = BriefingState.Success(briefing)
            } catch (e: TimeoutCancellationException) {
                _briefingState.value = BriefingState.Error("Tempo esgotado ao gerar o boletim do céu.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Sky briefing failed", e)
                _briefingState.value = BriefingState.Error(e.localizedMessage ?: "Falha ao atualizar boletim.")
            }
        }
    }

    fun generateCosmicImage(prompt: String, aspect: HadronImageAspect, size: HadronImageSize) {
        viewModelScope.launch {
            _imageGenState.value = ImageGenState.Loading
            try {
                val bitmap = aiService.generateAstroImage(prompt, aspect, size)
                _imageGenState.value = ImageGenState.Success(bitmap)
            } catch (e: TimeoutCancellationException) {
                _imageGenState.value = ImageGenState.Error("A geração excedeu 60 segundos. Tente novamente.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _imageGenState.value = ImageGenState.Error(e.localizedMessage ?: "Erro ao gerar imagem.")
            }
        }
    }

    fun resetImageGenState() {
        _imageGenState.value = ImageGenState.Idle
    }

    fun addObservation(
        targetId: String,
        targetName: String,
        targetType: String,
        ra: String,
        dec: String,
        altitudeDeg: Double,
        azimuthDeg: Double,
        instrument: ObservationInstrument,
        skyCondition: SkyCondition,
        notes: String?
    ) {
        val loc = _observerLocation.value
        viewModelScope.launch {
            val result = repository.addObservation(
                targetId = targetId,
                targetName = targetName,
                targetType = targetType,
                ra = ra,
                dec = dec,
                altitudeDeg = altitudeDeg,
                azimuthDeg = azimuthDeg,
                observerLat = loc.latitudeDeg,
                observerLon = loc.longitudeDeg,
                instrument = instrument,
                skyCondition = skyCondition,
                notes = notes
            )
            result.onSuccess {
                _toastMessage.emit("Observação registrada no diário.")
            }.onFailure { err ->
                _toastMessage.emit(err.localizedMessage ?: "Erro ao salvar observação.")
            }
        }
    }

    fun updateObservation(
        observationId: String,
        targetName: String,
        instrument: ObservationInstrument,
        skyCondition: SkyCondition,
        notes: String?
    ) {
        viewModelScope.launch {
            val result = repository.updateObservation(
                observationId = observationId,
                targetName = targetName,
                instrument = instrument,
                skyCondition = skyCondition,
                notes = notes
            )
            result.onSuccess {
                _toastMessage.emit("Observação atualizada.")
            }.onFailure { err ->
                _toastMessage.emit(err.localizedMessage ?: "Erro ao atualizar observação.")
            }
        }
    }

    fun deleteObservation(observationId: String) {
        viewModelScope.launch {
            val result = repository.deleteObservation(observationId)
            result.onSuccess {
                _toastMessage.emit("Registro removido.")
            }.onFailure { err ->
                _toastMessage.emit(err.localizedMessage ?: "Erro ao remover registro.")
            }
        }
    }

    fun toggleEventAlert(event: AstroEvent, enabled: Boolean, leadMinutes: Int = 60, onPersisted: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.setEventAlert(
                eventId = event.id,
                eventTitle = event.title,
                eventDateIso = event.dateIso,
                enabled = enabled,
                leadMinutes = leadMinutes
            )
            result.onSuccess {
                onPersisted(enabled)
                _toastMessage.emit(
                    if (enabled) "Alerta ativado para ${event.displayDate}."
                    else "Alerta desativado."
                )
            }.onFailure { err ->
                _toastMessage.emit(err.localizedMessage ?: "Erro ao salvar alerta.")
            }
        }
    }

    private companion object {
        const val TAG = "HadronViewModel"
    }
}
