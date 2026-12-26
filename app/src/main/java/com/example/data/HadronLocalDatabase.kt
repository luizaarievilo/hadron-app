package com.example.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import android.content.Context
import kotlinx.coroutines.flow.Flow

enum class ObservationInstrument(val labelPt: String, val storageValue: String) {
    NAKED_EYE("Olho nu", "NAKED_EYE"),
    BINOCULARS("Binóculo", "BINOCULARS"),
    TELESCOPE("Telescópio", "TELESCOPE"),
    CAMERA("Câmera", "CAMERA");

    companion object {
        fun fromStorage(raw: String?): ObservationInstrument =
            entries.firstOrNull { it.storageValue == raw } ?: NAKED_EYE
    }
}

enum class SkyCondition(val labelPt: String, val storageValue: String) {
    CLEAR("Céu limpo", "CLEAR"),
    PARTIAL("Parcial", "PARTIAL"),
    HAZY("Neblina", "HAZY"),
    CLOUDY("Nublado", "CLOUDY");

    companion object {
        fun fromStorage(raw: String?): SkyCondition =
            entries.firstOrNull { it.storageValue == raw } ?: CLEAR
    }
}

@Entity(tableName = "observations")
data class ObservationRecord(
    @PrimaryKey val id: String,
    val targetId: String,
    val targetName: String,
    val targetType: String,
    val ra: String,
    val dec: String,
    val altitudeDeg: Double,
    val azimuthDeg: Double,
    val observerLat: Double,
    val observerLon: Double,
    val instrument: String,
    val skyCondition: String,
    val notes: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "event_alerts")
data class EventAlertPreference(
    @PrimaryKey val eventId: String,
    val eventTitle: String,
    val eventDateIso: String,
    val enabled: Boolean = false,
    val leadMinutes: Int = 60,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface ObservationDao {
    @Query("SELECT * FROM observations ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<ObservationRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: ObservationRecord)

    @Query(
        """
        UPDATE observations
        SET targetName = :targetName,
            instrument = :instrument,
            skyCondition = :skyCondition,
            notes = :notes,
            updatedAtMillis = :updatedAtMillis
        WHERE id = :id
        """
    )
    suspend fun updateEntry(
        id: String,
        targetName: String,
        instrument: String,
        skyCondition: String,
        notes: String?,
        updatedAtMillis: Long
    )

    @Query("DELETE FROM observations WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface EventAlertDao {
    @Query("SELECT * FROM event_alerts")
    fun observeAll(): Flow<List<EventAlertPreference>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(alert: EventAlertPreference)
}

@Database(
    entities = [ObservationRecord::class, EventAlertPreference::class],
    version = 1,
    exportSchema = false
)
abstract class HadronDatabase : RoomDatabase() {
    abstract fun observationDao(): ObservationDao
    abstract fun eventAlertDao(): EventAlertDao

    companion object {
        @Volatile
        private var INSTANCE: HadronDatabase? = null

        fun getInstance(context: Context): HadronDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    HadronDatabase::class.java,
                    "hadron_local.db"
                ).build().also { INSTANCE = it }
            }
    }
}
