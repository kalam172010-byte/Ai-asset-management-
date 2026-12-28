package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PhoneCallback
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.BridgeConfig
import com.example.data.CallLogEntry
import com.example.data.CallState
import com.example.ui.BridgeRuntimeState
import com.example.ui.components.BridgeCard
import com.example.ui.components.CallLogBubble
import com.example.ui.components.LiveVoiceWaveform
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BlueSend
import com.example.ui.theme.BridgeCyan
import com.example.ui.theme.BridgeCyanContainer
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ElectricVioletContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.OnAmberContainer
import com.example.ui.theme.OnBridgeCyanContainer
import com.example.ui.theme.OnElectricVioletContainer
import com.example.ui.theme.OnEmeraldContainer
import com.example.ui.theme.OnRoseContainer
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseError
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BridgeScreen(
    config: BridgeConfig,
    runtime: BridgeRuntimeState,
    recentLogs: List<CallLogEntry>,
    onToggleSipTrunk: (String) -> Unit,
    onToggleBluetoothHfp: (Boolean) -> Unit,
    onToggleSpeakerFallback: (Boolean) -> Unit,
    onRefreshBluetooth: () -> Unit,
    onStartTestCall: () -> Unit,
    onSimulateIncomingCall: () -> Unit,
    onEndCall: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleTtsMute: () -> Unit,
    onSendPhrase: (String) -> Unit,
    onClearLogs: () -> Unit,
    onOpenFullLog: () -> Unit,
) {
    val context = LocalContext.current
    var sipPortText by remember(config.sipPort) { mutableStateOf(config.sipPort.toString()) }
    var phraseInput by remember { mutableStateOf("") }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onToggleMic()
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        onRefreshBluetooth()
    }

    val callActive = runtime.callState != CallState.IDLE && runtime.callState != CallState.DISCONNECTED

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header Bridge Status Card (matching top of left phone in reel)
        item {
            BridgeCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = config.hospitalName,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Audio Bridge Mode • ${runtime.bluetoothStatus.activeAudioRoute}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                    }
                    IconButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
                            ) {
                                btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            } else {
                                onRefreshBluetooth()
                            }
                        },
                        modifier = Modifier.testTag("refresh_bt_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh Bluetooth HFP status",
                            tint = BridgeCyan,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val btText = runtime.bluetoothStatus.connectedDeviceName?.let { "BT: $it" }
                        ?: if (runtime.bluetoothStatus.isBluetoothEnabled) "BT Ready (Unpaired)" else "BT Off"
                    StatusPill(
                        text = btText,
                        dotColor = if (runtime.bluetoothStatus.isHfpAudioAvailable) EmeraldLive else AmberWarn,
                        containerColor = if (runtime.bluetoothStatus.isHfpAudioAvailable) EmeraldContainer else AmberContainer,
                        contentColor = if (runtime.bluetoothStatus.isHfpAudioAvailable) OnEmeraldContainer else OnAmberContainer,
                        pulsing = runtime.bluetoothStatus.isHfpAudioAvailable,
                    )
                    StatusPill(
                        text = config.persona,
                        dotColor = ElectricViolet,
                        containerColor = ElectricVioletContainer,
                        contentColor = OnElectricVioletContainer,
                    )
                    StatusPill(
                        text = config.parsedLanguageMode.label,
                        dotColor = BridgeCyan,
                        containerColor = BridgeCyanContainer,
                        contentColor = OnBridgeCyanContainer,
                    )
                }
            }
        }

        // Card 3. SIP Trunk & Audio Routing
        item {
            BridgeCard(
                borderColor = if (runtime.isSipTrunkRunning) ElectricViolet.copy(alpha = 0.65f) else ObsidianBorder
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.sip_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    StatusPill(
                        text = if (runtime.isSipTrunkRunning) "UDP LIVE" else "OFFLINE",
                        dotColor = if (runtime.isSipTrunkRunning) EmeraldLive else TextTertiary,
                        containerColor = if (runtime.isSipTrunkRunning) EmeraldContainer else ObsidianSurfaceElevated,
                        contentColor = if (runtime.isSipTrunkRunning) OnEmeraldContainer else TextSecondary,
                        pulsing = runtime.isSipTrunkRunning,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.sip_section_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = sipPortText,
                        onValueChange = { next ->
                            if (next.length <= 5 && next.all { it.isDigit() }) {
                                sipPortText = next
                            }
                        },
                        label = { Text(stringResource(R.string.sip_port_label), maxLines = 1) },
                        singleLine = true,
                        enabled = !runtime.isSipTrunkRunning,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = MaterialTheme.typography.labelLarge.copy(color = TextPrimary),
                        modifier = Modifier
                            .weight(0.45f)
                            .testTag("sip_port_input"),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricViolet,
                            unfocusedBorderColor = ObsidianBorder,
                            focusedContainerColor = ObsidianSurfaceElevated,
                            unfocusedContainerColor = ObsidianSurfaceElevated,
                            focusedLabelColor = ElectricViolet,
                            unfocusedLabelColor = TextSecondary,
                        ),
                    )
                    Button(
                        onClick = { onToggleSipTrunk(sipPortText) },
                        modifier = Modifier
                            .weight(0.55f)
                            .height(54.dp)
                            .testTag("sip_trunk_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (runtime.isSipTrunkRunning) RoseError else ElectricViolet,
                            contentColor = Color.White,
                        ),
                    ) {
                        Text(
                            text = if (runtime.isSipTrunkRunning) stringResource(R.string.sip_stop_btn) else stringResource(R.string.sip_start_btn),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }
                }

                if (runtime.sipSocketLabel != "Stopped") {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = runtime.sipSocketLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (runtime.isSipTrunkRunning) EmeraldLive else AmberWarn,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = ObsidianBorder)
                Spacer(modifier = Modifier.height(10.dp))

                RoutingToggleRow(
                    title = stringResource(R.string.bt_hfp_title),
                    subtitle = stringResource(R.string.bt_hfp_desc),
                    checked = config.bluetoothHfpEnabled,
                    onCheckedChange = onToggleBluetoothHfp,
                    accent = EmeraldLive,
                    testTag = "bt_hfp_toggle",
                )

                Spacer(modifier = Modifier.height(10.dp))

                RoutingToggleRow(
                    title = stringResource(R.string.speaker_fallback_title),
                    subtitle = stringResource(R.string.speaker_fallback_desc),
                    checked = config.speakerFallbackEnabled,
                    onCheckedChange = onToggleSpeakerFallback,
                    accent = BridgeCyan,
                    testTag = "speaker_fallback_toggle",
                )
            }
        }

        // Card 4. Live Call & AI Bridge
        item {
            val (pillColor, pillBg, pillFg) = when (runtime.callState) {
                CallState.IDLE, CallState.DISCONNECTED -> Triple(TextTertiary, ObsidianSurfaceElevated, TextSecondary)
                CallState.RINGING, CallState.PROCESSING -> Triple(AmberWarn, AmberContainer, OnAmberContainer)
                CallState.GENERATING -> Triple(ElectricViolet, ElectricVioletContainer, OnElectricVioletContainer)
                CallState.ACTIVE -> Triple(EmeraldLive, EmeraldContainer, OnEmeraldContainer)
                CallState.SPEAKING -> Triple(BridgeCyan, BridgeCyanContainer, OnBridgeCyanContainer)
            }

            BridgeCard(
                borderColor = if (callActive) BridgeCyan.copy(alpha = 0.65f) else ObsidianBorder
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.live_call_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    StatusPill(
                        text = runtime.callState.label,
                        dotColor = pillColor,
                        containerColor = pillBg,
                        contentColor = pillFg,
                        pulsing = callActive,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                LiveVoiceWaveform(
                    active = runtime.callState == CallState.SPEAKING ||
                        runtime.callState == CallState.PROCESSING ||
                        runtime.callState == CallState.GENERATING ||
                        runtime.isMicListening,
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Caller: ${runtime.callerLabel}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Bridge: ${runtime.bridgeStatusText}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    IconButton(onClick = onToggleTtsMute) {
                        Icon(
                            imageVector = if (runtime.isTtsMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = stringResource(R.string.cd_tts_toggle),
                            tint = if (runtime.isTtsMuted) TextTertiary else BridgeCyan,
                        )
                    }
                }

                // Live extracted slots chip strip while booking
                if (runtime.collectedName.isNotBlank() ||
                    runtime.collectedAge > 0 ||
                    runtime.collectedPhone.isNotBlank() ||
                    runtime.collectedReason.isNotBlank()
                ) {
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (runtime.collectedName.isNotBlank()) SlotChip("Name", runtime.collectedName)
                        if (runtime.collectedAge > 0) SlotChip("Age", runtime.collectedAge.toString())
                        if (runtime.collectedPhone.isNotBlank()) SlotChip("Phone", runtime.collectedPhone)
                        if (runtime.collectedReason.isNotBlank()) SlotChip("Reason", runtime.collectedReason)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (!callActive) {
                    Button(
                        onClick = onStartTestCall,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("test_ai_bridge_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BridgeCyan,
                            contentColor = Color(0xFF041C24),
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.test_ai_bridge_btn),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onSimulateIncomingCall,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("simulate_incoming_call_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ObsidianBorder),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneCallback,
                            contentDescription = stringResource(R.string.cd_incoming_sim),
                            tint = EmeraldLive,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Simulate Auto-Answer Incoming Call",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) onToggleMic() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("voice_mic_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (runtime.isMicListening) EmeraldLive else ElectricVioletContainer,
                                contentColor = if (runtime.isMicListening) Color(0xFF022117) else OnElectricVioletContainer,
                            ),
                        ) {
                            Icon(
                                imageVector = if (runtime.isMicListening) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                                contentDescription = stringResource(R.string.cd_mic_toggle),
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (runtime.isMicListening) "Listening…" else "Speak")
                        }
                        Button(
                            onClick = onEndCall,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("end_call_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RoseError,
                                contentColor = Color.White,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CallEnd,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.end_call_btn), maxLines = 1)
                        }
                    }
                }
            }
        }

        // Card 5. Live Call & SIP Log Preview + Quick Phrase Composer
        item {
            BridgeCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.live_log_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = onOpenFullLog,
                            modifier = Modifier.testTag("open_full_log_button"),
                        ) {
                            Text("Expand", color = BridgeCyan)
                        }
                        TextButton(
                            onClick = onClearLogs,
                            modifier = Modifier.testTag("clear_logs_button"),
                        ) {
                            Text(stringResource(R.string.clear_log_btn), color = TextSecondary)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Inline Tamil / Tanglish phrase bar (just like the reel)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = phraseInput,
                        onValueChange = { phraseInput = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.send_phrase_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("phrase_input"),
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
                            .testTag("send_phrase_button"),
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

                Spacer(modifier = Modifier.height(12.dp))

                if (recentLogs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianSurfaceElevated)
                            .padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.empty_logs_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recentLogs.take(4).forEach { log ->
                            CallLogBubble(entry = log)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoutingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accent: Color,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianSurfaceElevated)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (accent == EmeraldLive) Icons.Rounded.BluetoothAudio else Icons.Rounded.Call,
            contentDescription = null,
            tint = if (checked) accent else TextTertiary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accent,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = ObsidianBorder,
            ),
        )
    }
}

@Composable
private fun SlotChip(label: String, value: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianSurfaceElevated)
            .border(1.dp, EmeraldLive.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            color = EmeraldLive,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
