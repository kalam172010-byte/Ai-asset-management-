package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface CarePulseDao {
    @Query("SELECT * FROM appointments ORDER BY createdAtMs DESC, id DESC")
    fun observeAppointments(): Flow<List<Appointment>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAppointment(appointment: Appointment): Long

    @Query(
        "UPDATE appointments SET status = :status, previousAppointmentDate = :previousDate, appointmentDate = :newDate, updatedAtMs = :updatedAtMs WHERE id = :id AND status != 'cancelled'"
    )
    suspend fun rescheduleAppointment(
        id: Long,
        status: String,
        previousDate: String,
        newDate: String,
        updatedAtMs: Long,
    )

    @Query(
        "UPDATE appointments SET status = :status, updatedAtMs = :updatedAtMs WHERE id = :id AND status != 'cancelled'"
    )
    suspend fun cancelAppointment(
        id: Long,
        status: String,
        updatedAtMs: Long,
    )

    @Query("DELETE FROM appointments WHERE id = :id")
    suspend fun deleteAppointmentById(id: Long)

    @Query("SELECT * FROM call_logs ORDER BY createdAtMs DESC, id DESC LIMIT 120")
    fun observeCallLogs(): Flow<List<CallLogEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCallLog(entry: CallLogEntry): Long

    @Query("DELETE FROM call_logs")
    suspend fun clearCallLogs()

    @Query("SELECT * FROM bridge_config WHERE id = 'default' LIMIT 1")
    fun observeBridgeConfig(): Flow<BridgeConfig?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBridgeConfig(config: BridgeConfig)
}

@Database(
    entities = [Appointment::class, CallLogEntry::class, BridgeConfig::class],
    version = 1,
    exportSchema = false,
)
abstract class CarePulseDatabase : RoomDatabase() {
    abstract fun carePulseDao(): CarePulseDao

    companion object {
        @Volatile
        private var instance: CarePulseDatabase? = null

        fun getInstance(context: Context): CarePulseDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CarePulseDatabase::class.java,
                    "carepulse_local.db",
                ).build().also { instance = it }
            }
        }
    }
}
