package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Appointment
import com.example.data.AppointmentStatus
import com.example.data.AudioBridgeManager
import com.example.data.BluetoothBridgeStatus
import com.example.data.BridgeConfig
import com.example.data.CallLogEntry
import com.example.data.CallState
import com.example.data.CarePulseRepository
import com.example.data.DataUiState
import com.example.data.LanguageMode
import com.example.data.LogSender
import com.example.data.VoiceAiEngine
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

private const val TAG = "CarePulseViewModel"

data class BridgeRuntimeState(
    val callState: CallState = CallState.IDLE,
    val activeSessionId: String = "",
    val callerLabel: String = "No active call",
    val bridgeStatusText: String = "Standby",
    val isSipTrunkRunning: Boolean = false,
    val sipSocketLabel: String = "Stopped",
    val isAiBusy: Boolean = false,
    val isMicListening: Boolean = false,
    val isTtsMuted: Boolean = false,
    val bluetoothStatus: BluetoothBridgeStatus = BluetoothBridgeStatus(),
    val lastBookedCode: String? = null,
    val lastError: String? = null,
    val bannerMessage: String? = null,
    val collectedName: String = "",
    val collectedAge: Int = 0,
    val collectedPhone: String = "",
    val collectedReason: String = "",
    val collectedDate: String = "",
)

class CarePulseViewModel(
    private val app: Application,
    private val repository: CarePulseRepository,
    private val aiEngine: VoiceAiEngine = VoiceAiEngine(),
) : ViewModel() {

    private val audioBridge = AudioBridgeManager(app.applicationContext)
    private val conversationHistory = mutableListOf<Content>()
    private var sipSocket: DatagramSocket? = null
    private var activeCallJob: Job? = null

    val appointmentsState: StateFlow<DataUiState<List<Appointment>>> =
        repository.observeAppointments()
            .map<List<Appointment>, DataUiState<List<Appointment>>> { DataUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(DataUiState.Error(rootError.message ?: "Failed to load appointments."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = DataUiState.Loading
            )

    val callLogsState: StateFlow<DataUiState<List<CallLogEntry>>> =
        repository.observeCallLogs()
            .map<List<CallLogEntry>, DataUiState<List<CallLogEntry>>> { DataUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(DataUiState.Error(rootError.message ?: "Failed to load call logs."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = DataUiState.Loading
            )

    val bridgeConfigState: StateFlow<BridgeConfig> =
        repository.observeBridgeConfig()
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Bridge config observe fallback", error)
                emit(BridgeConfig())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = BridgeConfig()
            )

    private val _runtime = MutableStateFlow(BridgeRuntimeState())
    val runtime: StateFlow<BridgeRuntimeState> = _runtime.asStateFlow()

    init {
        audioBridge.initTts()
        refreshBluetoothStatus()
    }

    fun refreshBluetoothStatus() {
        val status = audioBridge.inspectBluetoothStatus()
        _runtime.update { it.copy(bluetoothStatus = status) }
    }

    fun dismissBanner() {
        _runtime.update { it.copy(bannerMessage = null) }
    }

    fun dismissError() {
        _runtime.update { it.copy(lastError = null) }
    }

    fun toggleTtsMute() {
        val next = !_runtime.value.isTtsMuted
        if (next) audioBridge.stopSpeaking()
        _runtime.update { it.copy(isTtsMuted = next) }
    }

    fun updateBridgeConfig(transform: (BridgeConfig) -> BridgeConfig) {
        val current = bridgeConfigState.value
        val updated = transform(current)
        audioBridge.applyAudioRouting(
            bluetoothHfpEnabled = updated.bluetoothHfpEnabled,
            speakerFallbackEnabled = updated.speakerFallbackEnabled,
        )
        refreshBluetoothStatus()
        viewModelScope.launch {
            val result = repository.saveBridgeConfig(updated)
            if (result.isFailure) {
                _runtime.update {
                    it.copy(lastError = result.exceptionOrNull()?.message ?: "Failed to save configuration.")
                }
            } else {
                _runtime.update { it.copy(bannerMessage = "Bridge configuration synced to cloud") }
            }
        }
    }

    fun toggleSipTrunk(portText: String) {
        if (_runtime.value.isSipTrunkRunning) {
            stopSipTrunk()
        } else {
            val parsedPort = portText.trim().toIntOrNull()
            if (parsedPort == null || parsedPort !in 1024..65535) {
                _runtime.update { it.copy(lastError = "SIP UDP port must be between 1024 and 65535.") }
                return
            }
            startSipTrunk(parsedPort)
        }
    }

    private fun startSipTrunk(port: Int) {
        viewModelScope.launch {
            val bound = withContext(Dispatchers.IO) {
                try {
                    sipSocket?.close()
                    val socket = DatagramSocket(null).apply {
                        reuseAddress = true
                        bind(InetSocketAddress(port))
                    }
                    sipSocket = socket
                    true to "UDP/$port listening (G.711 PCMU)"
                } catch (e: Exception) {
                    Log.w(TAG, "UDP port bind warning on $port", e)
                    false to "UDP/$port bind failed: ${e.localizedMessage ?: "port busy"}"
                }
            }
            if (bound.first) {
                _runtime.update {
                    it.copy(
                        isSipTrunkRunning = true,
                        sipSocketLabel = bound.second,
                        bannerMessage = "SIP Trunk active on UDP $port",
                    )
                }
                if (bridgeConfigState.value.sipPort != port.toLong()) {
                    repository.saveBridgeConfig(bridgeConfigState.value.copy(sipPort = port.toLong()))
                }
                repository.appendCallLog(
                    sessionId = "sip-$port",
                    sender = LogSender.BRIDGE,
                    stateTag = "SIP_TRUNK_READY",
                    message = "Android SIP Trunk listening on UDP port $port (G.711 PCMU/RTP bridge ready).",
                )
            } else {
                _runtime.update {
                    it.copy(
                        isSipTrunkRunning = false,
                        sipSocketLabel = bound.second,
                        lastError = bound.second,
                    )
                }
            }
        }
    }

    private fun stopSipTrunk() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                sipSocket?.close()
            } catch (_: Exception) {
            }
            sipSocket = null
        }
        val port = bridgeConfigState.value.sipPort
        _runtime.update {
            it.copy(
                isSipTrunkRunning = false,
                sipSocketLabel = "Stopped",
                bannerMessage = "SIP Trunk stopped",
            )
        }
        viewModelScope.launch {
            repository.appendCallLog(
                sessionId = "sip-$port",
                sender = LogSender.BRIDGE,
                stateTag = "SIP_TRUNK_STOPPED",
                message = "SIP Trunk UDP/$port shut down cleanly.",
            )
        }
    }

    fun startTestVoiceBridge(simulateIncomingRing: Boolean = false) {
        val config = bridgeConfigState.value
        activeCallJob?.cancel()
        conversationHistory.clear()

        val sessionId = "cell-${Random.nextInt(0x100000, 0xFFFFFF).toString(16)}"
        audioBridge.applyAudioRouting(config.bluetoothHfpEnabled, config.speakerFallbackEnabled)
        refreshBluetoothStatus()

        activeCallJob = viewModelScope.launch {
            _runtime.update {
                it.copy(
                    activeSessionId = sessionId,
                    callState = if (simulateIncomingRing) CallState.RINGING else CallState.ACTIVE,
                    callerLabel = if (simulateIncomingRing) "SIM Caller (+91)" else "Voice AI Test Caller",
                    bridgeStatusText = if (simulateIncomingRing) "Auto-attending incoming call…" else "Connected (${it.bluetoothStatus.activeAudioRoute})",
                    collectedName = "",
                    collectedAge = 0,
                    collectedPhone = "",
                    collectedReason = "",
                    collectedDate = "",
                    lastBookedCode = null,
                    lastError = null,
                )
            }

            if (simulateIncomingRing) {
                repository.appendCallLog(
                    sessionId = sessionId,
                    sender = LogSender.BRIDGE,
                    stateTag = "AUTO_ATTENDING",
                    message = "Auto-attending incoming call from SIM Caller in 1200ms…",
                )
                delay(1200L)
            }

            val routeLabel = if (config.bluetoothHfpEnabled) "Bluetooth HFP" else "Speakerphone"
            repository.appendCallLog(
                sessionId = sessionId,
                sender = LogSender.BRIDGE,
                stateTag = "CONNECTED",
                message = "Live call bridge active via $routeLabel • ${config.hospitalName}.",
            )

            _runtime.update {
                it.copy(
                    callState = CallState.ACTIVE,
                    bridgeStatusText = "AI Receptionist active ($routeLabel)",
                )
            }

            val greetingPrompt = "A caller just connected on the phone line. Give your opening greeting now."
            runAiTurn(config, sessionId, greetingPrompt, echoCallerLog = false)
        }
    }

    fun sendCallerText(phrase: String) {
        val clean = phrase.trim()
        if (clean.isEmpty()) return
        val currentState = _runtime.value
        val config = bridgeConfigState.value

        if (currentState.callState == CallState.IDLE || currentState.callState == CallState.DISCONNECTED) {
            val sessionId = "cell-${Random.nextInt(0x100000, 0xFFFFFF).toString(16)}"
            conversationHistory.clear()
            _runtime.update {
                it.copy(
                    activeSessionId = sessionId,
                    callState = CallState.ACTIVE,
                    callerLabel = "Caller (Text Phrase)",
                    bridgeStatusText = "Live text-to-AI turn active",
                    lastError = null,
                )
            }
            activeCallJob = viewModelScope.launch {
                runAiTurn(config, sessionId, clean, echoCallerLog = true)
            }
        } else {
            val sessionId = currentState.activeSessionId.ifBlank { "cell-live" }
            activeCallJob = viewModelScope.launch {
                runAiTurn(config, sessionId, clean, echoCallerLog = true)
            }
        }
    }

    fun toggleMicListening() {
        if (_runtime.value.isMicListening) {
            audioBridge.stopListening()
            _runtime.update { it.copy(isMicListening = false) }
            return
        }
        val config = bridgeConfigState.value
        audioBridge.stopSpeaking()
        audioBridge.startListening(
            languageMode = config.parsedLanguageMode,
            onResult = { spokenText ->
                _runtime.update { it.copy(isMicListening = false) }
                sendCallerText(spokenText)
            },
            onError = { message ->
                _runtime.update { it.copy(isMicListening = false, lastError = message) }
            },
            onStateChange = { listening ->
                _runtime.update { it.copy(isMicListening = listening) }
            },
        )
    }

    private suspend fun runAiTurn(
        config: BridgeConfig,
        sessionId: String,
        callerText: String,
        echoCallerLog: Boolean,
    ) {
        if (_runtime.value.isAiBusy) return
        _runtime.update {
            it.copy(
                isAiBusy = true,
                callState = CallState.PROCESSING,
                bridgeStatusText = "Processing speech…",
                lastError = null,
            )
        }

        if (echoCallerLog) {
            repository.appendCallLog(
                sessionId = sessionId,
                sender = LogSender.CALLER,
                stateTag = "PROCESSING_SPEECH",
                message = callerText,
            )
        }

        try {
            _runtime.update {
                it.copy(
                    callState = CallState.GENERATING,
                    bridgeStatusText = "Generating AI reply…",
                )
            }
            val result = aiEngine.sendReceptionistTurn(
                config = config,
                history = conversationHistory.toList(),
                callerMessage = callerText,
            )

            conversationHistory.add(content("user") { text(callerText) })
            conversationHistory.add(content("model") { text(result.replyText) })

            _runtime.update { prev ->
                prev.copy(
                    collectedName = result.patientName.ifBlank { prev.collectedName },
                    collectedAge = if (result.patientAge > 0) result.patientAge else prev.collectedAge,
                    collectedPhone = result.phoneNumber.ifBlank { prev.collectedPhone },
                    collectedReason = result.reasonForConsultation.ifBlank { prev.collectedReason },
                    collectedDate = result.appointmentDate.ifBlank { prev.collectedDate },
                    callState = CallState.SPEAKING,
                    bridgeStatusText = "AI speaking (${result.stateTag})…",
                )
            }

            repository.appendCallLog(
                sessionId = sessionId,
                sender = LogSender.AI,
                stateTag = "SPEAKING",
                message = result.replyText,
            )

            val snap = _runtime.value
            if (result.appointmentReady &&
                snap.collectedName.isNotBlank() &&
                snap.collectedPhone.length >= 7 &&
                snap.collectedReason.isNotBlank() &&
                snap.lastBookedCode == null
            ) {
                val bookResult = repository.createAppointment(
                    sessionId = sessionId,
                    patientName = snap.collectedName,
                    patientAge = snap.collectedAge,
                    phoneNumber = snap.collectedPhone,
                    hospital = config.hospitalName,
                    reasonForConsultation = snap.collectedReason,
                    appointmentDate = snap.collectedDate.ifBlank {
                        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    },
                    bookingSource = if (snap.isSipTrunkRunning) "sip_trunk" else "voice_ai",
                    thirdParty = result.thirdParty,
                    phoneDigitStyle = if (config.parsedLanguageMode == LanguageMode.TAMIL) "ta" else "en",
                )
                bookResult.onSuccess { code ->
                    _runtime.update {
                        it.copy(
                            lastBookedCode = code,
                            bannerMessage = "Appointment Booked by Voice AI • $code",
                        )
                    }
                    repository.appendCallLog(
                        sessionId = sessionId,
                        sender = LogSender.BRIDGE,
                        stateTag = "BOOKED",
                        message = "Saved appointment $code for ${snap.collectedName} (${snap.collectedReason}) to CarePulse Ops.",
                    )
                }.onFailure { err ->
                    _runtime.update {
                        it.copy(lastError = "Failed to save appointment: ${err.message}")
                    }
                }
            }

            if (!_runtime.value.isTtsMuted) {
                audioBridge.speak(
                    text = result.replyText,
                    languageMode = config.parsedLanguageMode,
                    onDone = {
                        viewModelScope.launch {
                            if (result.shouldHangUp) {
                                endCall(reason = "hangup_requested")
                            } else if (_runtime.value.callState == CallState.SPEAKING) {
                                _runtime.update {
                                    it.copy(
                                        callState = CallState.ACTIVE,
                                        bridgeStatusText = "Listening for caller…",
                                    )
                                }
                            }
                        }
                    },
                )
            } else if (result.shouldHangUp) {
                endCall(reason = "hangup_requested")
            } else {
                _runtime.update {
                    it.copy(
                        callState = CallState.ACTIVE,
                        bridgeStatusText = "Ready for next caller turn",
                    )
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI receptionist turn timed out", e)
            _runtime.update {
                it.copy(
                    callState = CallState.ACTIVE,
                    lastError = "AI response timed out. Please try again.",
                    bridgeStatusText = "Ready to retry",
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI receptionist turn failed", e)
            val msg = e.localizedMessage ?: "AI receptionist call failed."
            _runtime.update {
                it.copy(
                    callState = CallState.ACTIVE,
                    lastError = msg,
                    bridgeStatusText = "AI error — check connection",
                )
            }
            repository.appendCallLog(
                sessionId = sessionId,
                sender = LogSender.BRIDGE,
                stateTag = "AI_ERROR",
                message = msg,
            )
        } finally {
            _runtime.update { it.copy(isAiBusy = false) }
        }
    }

    fun endCall(reason: String = "user_hangup") {
        val sessionId = _runtime.value.activeSessionId.ifBlank { "cell-bridge" }
        audioBridge.stopSpeaking()
        audioBridge.stopListening()
        activeCallJob?.cancel()
        conversationHistory.clear()
        _runtime.update {
            it.copy(
                callState = CallState.IDLE,
                isMicListening = false,
                isAiBusy = false,
                callerLabel = "No active call",
                bridgeStatusText = "Standby",
            )
        }
        viewModelScope.launch {
            repository.appendCallLog(
                sessionId = sessionId,
                sender = LogSender.BRIDGE,
                stateTag = "DISCONNECTED",
                message = "Call ended ($reason).",
            )
        }
    }

    fun clearLogs() {
        val current = (callLogsState.value as? DataUiState.Success)?.data.orEmpty()
        val ids = current.map { it.id }
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val res = repository.clearCallLogs(ids)
            if (res.isFailure) {
                _runtime.update {
                    it.copy(lastError = res.exceptionOrNull()?.message ?: "Failed to clear logs.")
                }
            }
        }
    }

    fun addManualAppointment(
        patientName: String,
        patientAge: Int,
        phoneNumber: String,
        reason: String,
        hospital: String,
        appointmentDate: String,
        thirdParty: Boolean,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.createAppointment(
                sessionId = "manual-${Random.nextInt(1000, 9999)}",
                patientName = patientName,
                patientAge = patientAge,
                phoneNumber = phoneNumber,
                hospital = hospital.ifBlank { bridgeConfigState.value.hospitalName },
                reasonForConsultation = reason,
                appointmentDate = appointmentDate,
                bookingSource = "manual",
                thirdParty = thirdParty,
            )
            res.onSuccess { code ->
                _runtime.update { it.copy(bannerMessage = "Booked appointment $code") }
                onDone()
            }.onFailure { err ->
                _runtime.update { it.copy(lastError = err.message ?: "Failed to create appointment.") }
            }
        }
    }

    fun rescheduleAppointment(appointment: Appointment, newDate: String) {
        if (appointment.parsedStatus == AppointmentStatus.CANCELLED) return
        viewModelScope.launch {
            val res = repository.rescheduleAppointment(
                docId = appointment.id,
                previousDate = appointment.appointmentDate,
                newDate = newDate,
            )
            res.onSuccess {
                _runtime.update { it.copy(bannerMessage = "Rescheduled ${appointment.appointmentId} to $newDate") }
            }.onFailure { err ->
                _runtime.update { it.copy(lastError = err.message ?: "Failed to reschedule.") }
            }
        }
    }

    fun cancelAppointment(appointment: Appointment) {
        if (appointment.parsedStatus == AppointmentStatus.CANCELLED) return
        viewModelScope.launch {
            val res = repository.cancelAppointment(appointment.id)
            res.onSuccess {
                _runtime.update { it.copy(bannerMessage = "Cancelled ${appointment.appointmentId}") }
            }.onFailure { err ->
                _runtime.update { it.copy(lastError = err.message ?: "Failed to cancel appointment.") }
            }
        }
    }

    fun deleteAppointment(appointment: Appointment) {
        viewModelScope.launch {
            val res = repository.deleteAppointment(appointment.id)
            res.onSuccess {
                _runtime.update { it.copy(bannerMessage = "Deleted ${appointment.appointmentId}") }
            }.onFailure { err ->
                _runtime.update { it.copy(lastError = err.message ?: "Failed to delete appointment.") }
            }
        }
    }

    fun cleanupBeforeSignOut() {
        activeCallJob?.cancel()
        audioBridge.stopSpeaking()
        audioBridge.stopListening()
        sipSocket?.close()
        sipSocket = null
    }

    override fun onCleared() {
        super.onCleared()
        sipSocket?.close()
        sipSocket = null
        audioBridge.release()
    }
}
