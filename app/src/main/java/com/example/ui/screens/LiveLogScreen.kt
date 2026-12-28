package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.BridgeConfig
import com.example.data.CallLogEntry
import com.example.data.CallState
import com.example.data.DataUiState
import com.example.data.LanguageMode
import com.example.ui.BridgeRuntimeState
import com.example.ui.components.CallLogBubble
import com.example.ui.components.StatusPill
import com.example.ui.theme.BlueSend
import com.example.ui.theme.BridgeCyan
import com.example.ui.theme.BridgeCyanContainer
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.OnBridgeCyanContainer
import com.example.ui.theme.OnEmeraldContainer
import com.example.ui.theme.RoseError
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun LiveLogScreen(
    config: BridgeConfig,
    runtime: BridgeRuntimeState,
    logsState: DataUiState<List<CallLogEntry>>,
    onSendPhrase: (String) -> Unit,
    onStartCall: () -> Unit,
    onEndCall: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleTtsMute: () -> Unit,
    onClearLogs: () -> Unit,
) {
    val context = LocalContext.current
    var phraseInput by remember { mutableStateOf("") }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onToggleMic()
    }

    val quickPhrases = remember(config.languageMode) {
        when (config.parsedLanguageMode) {
            LanguageMode.TAMIL -> listOf(
                "ஆமாங்க, காய்ச்சலா இருக்கு",
                "என் பேரு ராகுல், வயசு 28",
                "போன் நம்பர் 7010623482",
                "எல்லாமே கரெக்டா இருக்குங்க",
            )
            LanguageMode.ENGLISH -> listOf(
                "Yes, I have a fever and need an appointment",
                "My name is Rahul, age 28",
                "My phone number is 7010623482",
                "Yes, all details are correct",
            )
            LanguageMode.TANGLISH -> listOf(
                "Aamanga, fever irukku, appointment venum",
                "En peru Rahul, age 28",
                "Phone number 7010623482",
                "Ellame correct-a irukkunga",
            )
        }
    }

    val callActive = runtime.callState != CallState.IDLE && runtime.callState != CallState.DISCONNECTED

    Column(modifier = Modifier.fillMaxSize()) {
        // Sticky header with live state + clear/mute/call buttons
        Surface(
            color = ObsidianSurface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.live_log_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    StatusPill(
                        text = runtime.callState.label,
                        dotColor = if (callActive) EmeraldLive else TextTertiary,
                        containerColor = if (callActive) EmeraldContainer else ObsidianSurfaceElevated,
                        contentColor = if (callActive) OnEmeraldContainer else TextSecondary,
                        pulsing = callActive,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleTtsMute) {
                        Icon(
                            imageVector = if (runtime.isTtsMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = stringResource(R.string.cd_tts_toggle),
                            tint = if (runtime.isTtsMuted) TextTertiary else BridgeCyan,
                        )
                    }
                    IconButton(
                        onClick = if (callActive) onEndCall else onStartCall,
                        modifier = Modifier.testTag("log_call_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (callActive) Icons.Rounded.CallEnd else Icons.Rounded.GraphicEq,
                            contentDescription = if (callActive) "End Call" else "Start AI Call",
                            tint = if (callActive) RoseError else EmeraldLive,
                        )
                    }
                    IconButton(
                        onClick = onClearLogs,
                        modifier = Modifier.testTag("log_clear_icon_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = stringResource(R.string.clear_log_btn),
                            tint = TextSecondary,
                        )
                    }
                }
            }
        }

        // Scrollable transcript & SIP events
        Box(modifier = Modifier.weight(1f)) {
            when (logsState) {
                is DataUiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = BridgeCyan)
                    }
                }
                is DataUiState.Error -> {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = logsState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = RoseError,
                        )
                    }
                }
                is DataUiState.Success -> {
                    if (logsState.data.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = ElectricViolet.copy(alpha = 0.65f),
                                modifier = Modifier.size(48.dp),
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.empty_logs_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.empty_logs_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            reverseLayout = true,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(logsState.data, key = { it.id }) { entry ->
                                CallLogBubble(entry = entry)
                            }
                        }
                    }
                }
            }
        }

        // Bottom composer + quick sample Tamil/Tanglish phrases
        Surface(
            color = ObsidianSurface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(quickPhrases) { chip ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(BridgeCyanContainer)
                                .border(1.dp, BridgeCyan.copy(alpha = 0.4f), RoundedCornerShape(50))
                                .clickable(enabled = !runtime.isAiBusy) { onSendPhrase(chip) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = chip,
                                style = MaterialTheme.typography.labelMedium,
                                color = OnBridgeCyanContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) onToggleMic() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (runtime.isMicListening) EmeraldLive else ObsidianSurfaceElevated)
                            .testTag("log_mic_button"),
                    ) {
                        Icon(
                            imageVector = if (runtime.isMicListening) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                            contentDescription = stringResource(R.string.cd_mic_toggle),
                            tint = if (runtime.isMicListening) Color(0xFF022117) else TextPrimary,
                        )
                    }

                    OutlinedTextField(
                        value = phraseInput,
                        onValueChange = { phraseInput = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.send_phrase_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextTertiary,
                                maxLines = 1,
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("log_phrase_input"),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BridgeCyan,
                            unfocusedBorderColor = ObsidianBorder,
                            focusedContainerColor = ObsidianSurfaceElevated,
                            unfocusedContainerColor = ObsidianSurfaceElevated,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                    )

                    Button(
                        onClick = {
                            if (phraseInput.isNotBlank()) {
                                onSendPhrase(phraseInput)
                                phraseInput = ""
                            }
                        },
                        enabled = phraseInput.isNotBlank() && !runtime.isAiBusy,
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("log_send_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BlueSend,
                            contentColor = Color.White,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        if (runtime.isAiBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(R.string.send_btn),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
