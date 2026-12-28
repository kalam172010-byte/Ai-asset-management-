package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

class CarePulseRepository(
    private val db: FirebaseFirestore,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")
    }

    private fun todayDateIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun currentTimeLabel(): String =
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())

    fun generateAppointmentCode(): String {
        val now = System.currentTimeMillis()
        val suffix = Random.nextInt(1000, 9999)
        return "APT-$now-$suffix"
    }

    fun observeAppointments(): Flow<List<Appointment>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/appointments"
        emitAll(
            db.collection("users").document(uid).collection("appointments")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Appointment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCallLogs(): Flow<List<CallLogEntry>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/callLogs"
        emitAll(
            db.collection("users").document(uid).collection("callLogs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(120)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CallLogEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBridgeConfig(): Flow<BridgeConfig> = flow {
        val uid = requireUserId()
        val path = "users/$uid/bridgeConfig/default"
        emitAll(
            db.collection("users").document(uid).collection("bridgeConfig")
                .document("default")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            BridgeConfig::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: BridgeConfig(userId = uid)
                    } else {
                        BridgeConfig(userId = uid)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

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
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/appointments"
        return try {
            val uid = requireUserId()
            val cleanName = patientName.trim().take(100)
            val cleanPhone = phoneNumber.trim().take(24)
            val cleanHospital = hospital.trim().take(120)
            val cleanReason = reasonForConsultation.trim().take(300)
            val cleanDate = appointmentDate.trim().ifBlank { todayDateIso() }.take(20)
            val safeAge = patientAge.coerceIn(0, 130)
            val safeSession = sessionId.trim().ifBlank { "cell-manual" }.take(64)
            val safeSource = if (bookingSource in setOf("voice_ai", "sip_trunk", "manual")) bookingSource else "manual"
            val safeStyle = if (phoneDigitStyle in setOf("en", "ta")) phoneDigitStyle else "en"

            require(cleanName.isNotEmpty()) { "Patient name is required." }
            require(cleanPhone.length >= 7) { "Enter a valid phone number (at least 7 digits)." }
            require(cleanHospital.isNotEmpty()) { "Hospital name is required." }
            require(cleanReason.isNotEmpty()) { "Reason for consultation is required." }

            val code = generateAppointmentCode()
            val docRef = db.collection("users").document(uid).collection("appointments").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "appointmentId" to code,
                "sessionId" to safeSession,
                "patientName" to cleanName,
                "patientAge" to safeAge,
                "phoneNumber" to cleanPhone,
                "phoneDigitStyle" to safeStyle,
                "thirdParty" to thirdParty,
                "hospital" to cleanHospital,
                "reasonForConsultation" to cleanReason,
                "status" to AppointmentStatus.BOOKED.wireValue,
                "bookingSource" to safeSource,
                "appointmentDate" to cleanDate,
                "requestedAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun rescheduleAppointment(
        docId: String,
        previousDate: String,
        newDate: String,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/appointments/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "Appointment ID missing." }
            val cleanNewDate = newDate.trim().take(20)
            require(cleanNewDate.length >= 8) { "Enter a valid date (YYYY-MM-DD)." }
            val cleanPrevDate = previousDate.trim().ifBlank { todayDateIso() }.take(20)

            val docRef = db.collection("users").document(uid).collection("appointments").document(docId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to AppointmentStatus.RESCHEDULED.wireValue,
                    "previousAppointmentDate" to cleanPrevDate,
                    "appointmentDate" to cleanNewDate,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelAppointment(docId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/appointments/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "Appointment ID missing." }
            val docRef = db.collection("users").document(uid).collection("appointments").document(docId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to AppointmentStatus.CANCELLED.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAppointment(docId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/appointments/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "Appointment ID missing." }
            val docRef = db.collection("users").document(uid).collection("appointments").document(docId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun appendCallLog(
        sessionId: String,
        sender: LogSender,
        stateTag: String,
        message: String,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/callLogs"
        return try {
            val uid = requireUserId()
            val cleanMsg = message.trim().take(2000)
            if (cleanMsg.isEmpty()) return Result.success(Unit)
            val docRef = db.collection("users").document(uid).collection("callLogs").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "sessionId" to sessionId.trim().ifBlank { "bridge-sys" }.take(64),
                "sender" to sender.wireValue,
                "stateTag" to stateTag.trim().take(48),
                "message" to cleanMsg,
                "timestampLabel" to currentTimeLabel(),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearCallLogs(logIds: List<String>): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid/callLogs"
        return try {
            val col = db.collection("users").document(uid).collection("callLogs")
            logIds.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    if (id.isNotBlank()) {
                        batch.delete(col.document(id))
                    }
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveBridgeConfig(config: BridgeConfig): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docRef = db.collection("users").document(uid).collection("bridgeConfig").document("default")
        val docPath = docRef.path
        return try {
            val safeHospital = config.hospitalName.trim().ifBlank { "Ragul Multi Speciality Hospital" }.take(120)
            val safePersona = config.persona.trim().ifBlank { "RECEPTIONIST" }.take(40)
            val safeLanguage = LanguageMode.fromWire(config.languageMode).wireValue
            val safePort = config.sipPort.coerceIn(1024L, 65535L)
            val safeHours = config.hospitalHours.trim().ifBlank { "8:00 AM - 9:00 PM" }.take(80)

            val payload = mapOf(
                "userId" to uid,
                "hospitalName" to safeHospital,
                "persona" to safePersona,
                "languageMode" to safeLanguage,
                "sipPort" to safePort,
                "bluetoothHfpEnabled" to config.bluetoothHfpEnabled,
                "speakerFallbackEnabled" to config.speakerFallbackEnabled,
                "autoAnswerEnabled" to config.autoAnswerEnabled,
                "hospitalHours" to safeHours,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
