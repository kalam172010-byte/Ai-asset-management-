package com.example.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

class CarePulseRepository(
    private val dao: CarePulseDao,
) {
    constructor(context: Context) : this(
        CarePulseDatabase.getInstance(context.applicationContext).carePulseDao()
    )

    private fun todayDateIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun currentTimeLabel(): String =
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())

    fun generateAppointmentCode(): String {
        val now = System.currentTimeMillis()
        val suffix = Random.nextInt(1000, 9999)
        return "APT-$now-$suffix"
    }

    fun observeAppointments(): Flow<List<Appointment>> = dao.observeAppointments()

    fun observeCallLogs(): Flow<List<CallLogEntry>> = dao.observeCallLogs()

    fun observeBridgeConfig(): Flow<BridgeConfig> =
        dao.observeBridgeConfig().map { it ?: BridgeConfig() }

    suspend fun createAppointment(
        sessionId: String,
        patientName: String,
        patientAge: Int,
        phoneNumber: String,
        hospital: String,
        reasonForConsultation: String,
        appointmentDate: String = todayDateIso(),
        bookingSource: String = "voice_ai",
        thirdParty: Boolean = false,
        phoneDigitStyle: String = "en",
    ): Result<String> {
        return try {
            val cleanName = patientName.trim().take(100)
            val cleanPhone = phoneNumber.trim().take(24)
            val cleanHospital = hospital.trim().take(120)
            val cleanReason = reasonForConsultation.trim().take(300)
            val cleanDate = appointmentDate.trim().ifBlank { todayDateIso() }.take(20)
            val safeAge = patientAge.coerceIn(0, 130).toLong()
            val safeSession = sessionId.trim().ifBlank { "cell-manual" }.take(64)
            val safeSource = if (bookingSource in setOf("voice_ai", "sip_trunk", "manual")) bookingSource else "manual"
            val safeStyle = if (phoneDigitStyle in setOf("en", "ta")) phoneDigitStyle else "en"

            require(cleanName.isNotEmpty()) { "Patient name is required." }
            require(cleanPhone.length >= 7) { "Enter a valid phone number (at least 7 digits)." }
            require(cleanHospital.isNotEmpty()) { "Hospital name is required." }
            require(cleanReason.isNotEmpty()) { "Reason for consultation is required." }

            val code = generateAppointmentCode()
            val now = System.currentTimeMillis()
            dao.insertAppointment(
                Appointment(
                    appointmentId = code,
                    sessionId = safeSession,
                    patientName = cleanName,
                    patientAge = safeAge,
                    phoneNumber = cleanPhone,
                    phoneDigitStyle = safeStyle,
                    thirdParty = thirdParty,
                    hospital = cleanHospital,
                    reasonForConsultation = cleanReason,
                    status = AppointmentStatus.BOOKED.wireValue,
                    bookingSource = safeSource,
                    appointmentDate = cleanDate,
                    requestedAtMs = now,
                    createdAtMs = now,
                    updatedAtMs = now,
                )
            )
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun rescheduleAppointment(
        docId: Long,
        previousDate: String,
        newDate: String,
    ): Result<Unit> {
        return try {
            require(docId > 0L) { "Appointment ID missing." }
            val cleanNewDate = newDate.trim().take(20)
            require(cleanNewDate.length >= 8) { "Enter a valid date (YYYY-MM-DD)." }
            val cleanPrevDate = previousDate.trim().ifBlank { todayDateIso() }.take(20)
            dao.rescheduleAppointment(
                id = docId,
                status = AppointmentStatus.RESCHEDULED.wireValue,
                previousDate = cleanPrevDate,
                newDate = cleanNewDate,
                updatedAtMs = System.currentTimeMillis(),
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun cancelAppointment(docId: Long): Result<Unit> {
        return try {
            require(docId > 0L) { "Appointment ID missing." }
            dao.cancelAppointment(
                id = docId,
                status = AppointmentStatus.CANCELLED.wireValue,
                updatedAtMs = System.currentTimeMillis(),
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAppointment(docId: Long): Result<Unit> {
        return try {
            require(docId > 0L) { "Appointment ID missing." }
            dao.deleteAppointmentById(docId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun appendCallLog(
        sessionId: String,
        sender: LogSender,
        stateTag: String,
        message: String,
    ): Result<Unit> {
        return try {
            val cleanMsg = message.trim().take(2000)
            if (cleanMsg.isEmpty()) return Result.success(Unit)
            dao.insertCallLog(
                CallLogEntry(
                    sessionId = sessionId.trim().ifBlank { "bridge-sys" }.take(64),
                    sender = sender.wireValue,
                    stateTag = stateTag.trim().take(48),
                    message = cleanMsg,
                    timestampLabel = currentTimeLabel(),
                    createdAtMs = System.currentTimeMillis(),
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearCallLogs(): Result<Unit> {
        return try {
            dao.clearCallLogs()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveBridgeConfig(config: BridgeConfig): Result<Unit> {
        return try {
            val safeHospital = config.hospitalName.trim().ifBlank { "Ragul Multi Speciality Hospital" }.take(120)
            val safePersona = config.persona.trim().ifBlank { "RECEPTIONIST" }.take(40)
            val safeLanguage = LanguageMode.fromWire(config.languageMode).wireValue
            val safePort = config.sipPort.coerceIn(1024L, 65535L)
            val safeHours = config.hospitalHours.trim().ifBlank { "8:00 AM - 9:00 PM" }.take(80)

            dao.upsertBridgeConfig(
                config.copy(
                    id = "default",
                    hospitalName = safeHospital,
                    persona = safePersona,
                    languageMode = safeLanguage,
                    sipPort = safePort,
                    hospitalHours = safeHours,
                    updatedAtMs = System.currentTimeMillis(),
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
