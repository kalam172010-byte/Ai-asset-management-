package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppointmentStatus(val wireValue: String, val label: String) {
    BOOKED("booked", "Booked"),
    RESCHEDULED("rescheduled", "Rescheduled"),
    CANCELLED("cancelled", "Cancelled");

    companion object {
        fun fromWire(raw: String?): AppointmentStatus =
            entries.firstOrNull { it.wireValue == raw } ?: BOOKED
    }
}

enum class LogSender(val wireValue: String, val label: String) {
    BRIDGE("bridge", "SIP / Bridge"),
    CALLER("caller", "Caller"),
    AI("ai", "AI");

    companion object {
        fun fromWire(raw: String?): LogSender =
            entries.firstOrNull { it.wireValue == raw } ?: BRIDGE
    }
}

enum class LanguageMode(val wireValue: String, val label: String, val localeTag: String) {
    TANGLISH("tanglish", "Tanglish", "en-IN"),
    TAMIL("tamil", "தமிழ் (Tamil)", "ta-IN"),
    ENGLISH("english", "English", "en-IN");

    companion object {
        fun fromWire(raw: String?): LanguageMode =
            entries.firstOrNull { it.wireValue == raw } ?: TANGLISH
    }
}

enum class CallState(val label: String) {
    IDLE("IDLE"),
    RINGING("RINGING"),
    ACTIVE("ACTIVE"),
    PROCESSING("PROCESSING_SPEECH"),
    GENERATING("GENERATING_RESPONSE"),
    SPEAKING("SPEAKING"),
    DISCONNECTED("DISCONNECTED"),
}

@Keep
@IgnoreExtraProperties
data class Appointment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val appointmentId: String = "",
    val sessionId: String = "",
    val patientName: String = "",
    val patientAge: Long = 0L,
    val phoneNumber: String = "",
    val phoneDigitStyle: String = "en",
    val thirdParty: Boolean = false,
    val hospital: String = "",
    val reasonForConsultation: String = "",
    val status: String = AppointmentStatus.BOOKED.wireValue,
    val bookingSource: String = "voice_ai",
    val appointmentDate: String = "",
    val previousAppointmentDate: String? = null,
    @ServerTimestamp val requestedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedStatus: AppointmentStatus
        get() = AppointmentStatus.fromWire(status)
}

@Keep
@IgnoreExtraProperties
data class CallLogEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionId: String = "",
    val sender: String = LogSender.BRIDGE.wireValue,
    val stateTag: String = "",
    val message: String = "",
    val timestampLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val parsedSender: LogSender
        get() = LogSender.fromWire(sender)
}

@Keep
@IgnoreExtraProperties
data class BridgeConfig(
    @DocumentId val id: String = "default",
    val userId: String = "",
    val hospitalName: String = "Ragul Multi Speciality Hospital",
    val persona: String = "RECEPTIONIST",
    val languageMode: String = LanguageMode.TANGLISH.wireValue,
    val sipPort: Long = 5060L,
    val bluetoothHfpEnabled: Boolean = true,
    val speakerFallbackEnabled: Boolean = false,
    val autoAnswerEnabled: Boolean = true,
    val hospitalHours: String = "8:00 AM - 9:00 PM",
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedLanguageMode: LanguageMode
        get() = LanguageMode.fromWire(languageMode)
}

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}
