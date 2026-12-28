package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "VoiceAiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class ReceptionistTurnResult(
    val replyText: String,
    val stateTag: String,
    val shouldHangUp: Boolean,
    val appointmentReady: Boolean,
    val patientName: String = "",
    val patientAge: Int = 0,
    val phoneNumber: String = "",
    val reasonForConsultation: String = "",
    val appointmentDate: String = "",
    val thirdParty: Boolean = false,
)

class VoiceAiEngine {
    private val responseSchema = Schema.obj(
        properties = mapOf(
            "replyText" to Schema.string(description = "Warm, concise spoken receptionist reply in the requested language mode."),
            "stateTag" to Schema.enumeration(
                values = listOf("GREETING", "COLLECTING", "CONFIRMING", "BOOKED", "CLOSING"),
                description = "Current state of the appointment booking flow."
            ),
            "shouldHangUp" to Schema.boolean(description = "True only when the appointment is confirmed and closing hours have been spoken."),
            "appointmentReady" to Schema.boolean(description = "True ONLY after the caller explicitly confirms all collected details are correct."),
            "patientName" to Schema.string(description = "Collected patient name, or empty string if unknown."),
            "patientAge" to Schema.integer(description = "Collected patient age in years, or 0 if unknown."),
            "phoneNumber" to Schema.string(description = "Collected 10-digit phone number (digits only), or empty string if unknown."),
            "reasonForConsultation" to Schema.string(description = "Symptom or reason for visit (e.g. fever), or empty string if unknown."),
            "appointmentDate" to Schema.string(description = "Target appointment date in YYYY-MM-DD format."),
            "thirdParty" to Schema.boolean(description = "True if booking for someone other than the caller."),
        )
    )

    private fun buildSystemPrompt(
        hospitalName: String,
        hospitalHours: String,
        languageMode: LanguageMode,
        todayIso: String,
    ): String {
        val langInstruction = when (languageMode) {
            LanguageMode.TANGLISH -> "Respond in natural polite Tanglish (Tamil written in English letters, e.g., 'Vanakkam! Ragul Multi Speciality Hospital. Appointment book pannanuma?', 'Saringa, unga age ethanainga?', 'Details ellam correct-a irukka?'). Keep it warm, short, and conversational like a real Chennai hospital receptionist."
            LanguageMode.TAMIL -> "Respond strictly in natural polite spoken Tamil script (தமிழ்), e.g., 'வணக்கம்! ராகுல் மல்டி ஸ்பெஷாலிட்டி மருத்துவமனை. அப்பாயிண்ட்மென்ட் பதிவு செய்யலாமா?'. Keep it warm, clear, and concise."
            LanguageMode.ENGLISH -> "Respond in clear, polite, warm Indian English. Keep responses concise and natural for voice playback."
        }
        return """
            You are the AI Phone Receptionist for $hospitalName.
            Operating hours: $hospitalHours.
            Today's date: $todayIso.
            $langInstruction

            Strict appointment booking workflow:
            1. Greet warmly with the hospital name and ask if they want to book an appointment.
            2. Collect these 4 required details naturally, one or two questions at a time (never dump all questions in one huge message unless the caller offers them):
               - Reason for consultation / symptoms (e.g. fever, checkup)
               - Patient name
               - Patient age (integer)
               - 10-digit phone number (digits only)
            3. Once all 4 details are known, read them back clearly and ask the caller to confirm everything is correct (set stateTag = "CONFIRMING", appointmentReady = false).
            4. ONLY after the caller confirms ("correct", "yes", "aama", "ellam correct", "ok book pannunga"), set:
               - appointmentReady = true
               - stateTag = "BOOKED"
               - shouldHangUp = true
               - Confirm that the appointment is booked for today ($todayIso or their requested date) and mention the hospital hours ($hospitalHours).
            5. Extract every detail collected so far into patientName, patientAge, phoneNumber, reasonForConsultation, appointmentDate, and thirdParty. Do not invent missing details; leave unknown strings empty and unknown age as 0.
            6. Keep replyText under 2-3 short spoken sentences.
        """.trimIndent()
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemInstructionText) },
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = this@VoiceAiEngine.responseSchema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun sendReceptionistTurn(
        config: BridgeConfig,
        history: List<Content>,
        callerMessage: String,
    ): ReceptionistTurnResult {
        val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val systemPrompt = buildSystemPrompt(
            hospitalName = config.hospitalName,
            hospitalHours = config.hospitalHours,
            languageMode = config.parsedLanguageMode,
            todayIso = todayIso,
        )
        val primary = createModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemInstructionText = systemPrompt,
        )
        val fallback = createModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemInstructionText = systemPrompt,
        )

        val jsonString = runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(callerMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI returned an empty response.")
        }

        val json = JSONObject(jsonString)
        return ReceptionistTurnResult(
            replyText = json.optString("replyText", ""),
            stateTag = json.optString("stateTag", "COLLECTING"),
            shouldHangUp = json.optBoolean("shouldHangUp", false),
            appointmentReady = json.optBoolean("appointmentReady", false),
            patientName = json.optString("patientName", "").trim(),
            patientAge = json.optInt("patientAge", 0).coerceIn(0, 130),
            phoneNumber = json.optString("phoneNumber", "").filter { it.isDigit() },
            reasonForConsultation = json.optString("reasonForConsultation", "").trim(),
            appointmentDate = json.optString("appointmentDate", todayIso).ifBlank { todayIso },
            thirdParty = json.optBoolean("thirdParty", false),
        )
    }
}
