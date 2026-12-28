package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.content.ContextCompat
import java.util.Locale
import java.util.UUID

private const val TAG = "AudioBridgeManager"

data class BluetoothBridgeStatus(
    val isBluetoothEnabled: Boolean = false,
    val connectedDeviceName: String? = null,
    val isHfpAudioAvailable: Boolean = false,
    val activeAudioRoute: String = "Internal Mic / Speaker",
)

class AudioBridgeManager(private val context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var textToSpeech: TextToSpeech? = null
    private var isTtsReady = false
    private var speechRecognizer: SpeechRecognizer? = null

    fun initTts(onReady: () -> Unit = {}) {
        if (textToSpeech != null) {
            onReady()
            return
        }
        try {
            textToSpeech = TextToSpeech(context.applicationContext) { status ->
                isTtsReady = status == TextToSpeech.SUCCESS
                if (isTtsReady) {
                    textToSpeech?.setSpeechRate(0.98f)
                }
                onReady()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize TextToSpeech", e)
        }
    }

    fun speak(
        text: String,
        languageMode: LanguageMode,
        onStart: () -> Unit = {},
        onDone: () -> Unit = {},
    ) {
        val tts = textToSpeech
        if (!isTtsReady || tts == null || text.isBlank()) {
            onDone()
            return
        }
        try {
            val preferredLocale = Locale.forLanguageTag(languageMode.localeTag)
            val result = tts.setLanguage(preferredLocale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(Locale.forLanguageTag("en-IN"))
            }
            val utteranceId = UUID.randomUUID().toString()
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {
                    onStart()
                }

                override fun onDone(id: String?) {
                    onDone()
                }

                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    onDone()
                }

                override fun onError(id: String?, errorCode: Int) {
                    onDone()
                }
            })
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        } catch (e: Exception) {
            Log.e(TAG, "TTS speak error", e)
            onDone()
        }
    }

    fun stopSpeaking() {
        try {
            textToSpeech?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "TTS stop warning", e)
        }
    }

    fun startListening(
        languageMode: LanguageMode,
        onResult: (String) -> Unit,
        onError: (String) -> Unit,
        onStateChange: (Boolean) -> Unit,
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("Speech recognition service unavailable on this device. Use the text input box below.")
            return
        }
        stopListening()
        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = onStateChange(true)
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() = onStateChange(false)
                override fun onError(error: Int) {
                    onStateChange(false)
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap mic or send text."
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                        else -> "Voice input paused (code $error)."
                    }
                    onError(msg)
                }

                override fun onResults(results: Bundle?) {
                    onStateChange(false)
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    if (best.isNotEmpty()) {
                        onResult(best)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageMode.localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageMode.localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            recognizer.startListening(intent)
        } catch (e: Exception) {
            onStateChange(false)
            Log.e(TAG, "SpeechRecognizer start failed", e)
            onError(e.localizedMessage ?: "Failed to start microphone.")
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        } catch (e: Exception) {
            Log.w(TAG, "SpeechRecognizer cleanup warning", e)
        } finally {
            speechRecognizer = null
        }
    }

    @SuppressLint("MissingPermission")
    fun applyAudioRouting(bluetoothHfpEnabled: Boolean, speakerFallbackEnabled: Boolean) {
        try {
            val am = audioManager ?: return
            if (bluetoothHfpEnabled) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val scoDevice = am.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                            it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                    }
                    if (scoDevice != null) {
                        am.setCommunicationDevice(scoDevice)
                    } else if (speakerFallbackEnabled) {
                        am.availableCommunicationDevices.firstOrNull {
                            it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                        }?.let { am.setCommunicationDevice(it) }
                    } else {
                        am.clearCommunicationDevice()
                    }
                } else {
                    @Suppress("DEPRECATION")
                    am.isSpeakerphoneOn = speakerFallbackEnabled && !inspectBluetoothStatus().isHfpAudioAvailable
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (speakerFallbackEnabled) {
                        am.availableCommunicationDevices.firstOrNull {
                            it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                        }?.let { am.setCommunicationDevice(it) }
                    } else {
                        am.clearCommunicationDevice()
                    }
                } else {
                    @Suppress("DEPRECATION")
                    am.isSpeakerphoneOn = speakerFallbackEnabled
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Audio routing update warning", e)
        }
    }

    @SuppressLint("MissingPermission")
    fun inspectBluetoothStatus(): BluetoothBridgeStatus {
        return try {
            val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter: BluetoothAdapter? = btManager?.adapter
            val enabled = adapter?.isEnabled == true
            val hasBtPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.BLUETOOTH_CONNECT
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }

            var connectedName: String? = null
            var hfpAvailable = false

            if (enabled && hasBtPermission && adapter != null) {
                val headsetConnected = try {
                    adapter.getProfileConnectionState(BluetoothProfile.HEADSET) == BluetoothProfile.STATE_CONNECTED
                } catch (_: Exception) {
                    false
                }
                val outputs = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
                val btAudioDevice = outputs.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                }
                hfpAvailable = headsetConnected || btAudioDevice != null
                connectedName = btAudioDevice?.productName?.toString()?.takeIf { it.isNotBlank() }
                    ?: if (headsetConnected) "Paired Bluetooth HFP" else null
            }

            val route = when {
                hfpAvailable -> "Bluetooth_Hfp"
                audioManager != null -> "Speaker / Earpiece"
                else -> "Unavailable"
            }

            BluetoothBridgeStatus(
                isBluetoothEnabled = enabled,
                connectedDeviceName = connectedName,
                isHfpAudioAvailable = hfpAvailable,
                activeAudioRoute = route,
            )
        } catch (e: Exception) {
            Log.w(TAG, "Bluetooth inspection failed", e)
            BluetoothBridgeStatus()
        }
    }

    fun release() {
        stopListening()
        stopSpeaking()
        try {
            textToSpeech?.shutdown()
        } catch (_: Exception) {
        }
        textToSpeech = null
        isTtsReady = false
    }
}
