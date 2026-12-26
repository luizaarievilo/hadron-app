package com.example.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class HadronRepository(
    private val observationDao: ObservationDao,
    private val eventAlertDao: EventAlertDao
) {
    constructor(context: Context) : this(
        observationDao = HadronDatabase.getInstance(context).observationDao(),
        eventAlertDao = HadronDatabase.getInstance(context).eventAlertDao()
    )

    fun observeObservations(): Flow<List<ObservationRecord>> =
        observationDao.observeAll()

    fun observeEventAlerts(): Flow<List<EventAlertPreference>> =
        eventAlertDao.observeAll()

    suspend fun addObservation(
        targetId: String,
        targetName: String,
        targetType: String,
        ra: String,
        dec: String,
        altitudeDeg: Double,
        azimuthDeg: Double,
        observerLat: Double,
        observerLon: Double,
        instrument: ObservationInstrument,
        skyCondition: SkyCondition,
        notes: String?
    ): Result<Unit> = try {
        val cleanName = targetName.trim().take(120)
        require(cleanName.isNotEmpty()) { "Informe o nome do astro observado." }
        val now = System.currentTimeMillis()
        observationDao.insert(
            ObservationRecord(
                id = UUID.randomUUID().toString(),
                targetId = targetId.trim().take(80).ifBlank { "custom" },
                targetName = cleanName,
                targetType = targetType,
                ra = ra.trim().take(40).ifBlank { "00h 00m 00s" },
                dec = dec.trim().take(40).ifBlank { "+00° 00′ 00″" },
                altitudeDeg = altitudeDeg.coerceIn(-90.0, 90.0),
                azimuthDeg = azimuthDeg.coerceIn(0.0, 360.0),
                observerLat = observerLat.coerceIn(-90.0, 90.0),
                observerLon = observerLon.coerceIn(-180.0, 180.0),
                instrument = instrument.storageValue,
                skyCondition = skyCondition.storageValue,
                notes = notes?.trim()?.take(500)?.ifBlank { null },
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateObservation(
        observationId: String,
        targetName: String,
        instrument: ObservationInstrument,
        skyCondition: SkyCondition,
        notes: String?
    ): Result<Unit> = try {
        val cleanName = targetName.trim().take(120)
        require(observationId.isNotBlank()) { "ID de observação inválido." }
        require(cleanName.isNotEmpty()) { "Informe o nome do astro." }
        observationDao.updateEntry(
            id = observationId,
            targetName = cleanName,
            instrument = instrument.storageValue,
            skyCondition = skyCondition.storageValue,
            notes = notes?.trim()?.take(500)?.ifBlank { null },
            updatedAtMillis = System.currentTimeMillis()
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteObservation(observationId: String): Result<Unit> = try {
        require(observationId.isNotBlank()) { "ID de observação inválido." }
        observationDao.deleteById(observationId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun setEventAlert(
        eventId: String,
        eventTitle: String,
        eventDateIso: String,
        enabled: Boolean,
        leadMinutes: Int = 60
    ): Result<Unit> = try {
        require(eventId.isNotBlank()) { "ID do evento inválido." }
        eventAlertDao.upsert(
            EventAlertPreference(
                eventId = eventId,
                eventTitle = eventTitle.trim().take(140),
                eventDateIso = eventDateIso.trim().take(40),
                enabled = enabled,
                leadMinutes = leadMinutes.coerceIn(15, 10080),
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
