package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SettingsInputAntenna
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.BridgeCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarn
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
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun ManualScreen() {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("manual_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = "Simple User Manual",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
            )
            Text(
                text = "Easy step-by-step guide with simple examples — no technical background needed.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }

        // Card 1: What this app is
        item {
            BridgeCard(borderColor = BridgeCyan.copy(alpha = 0.45f)) {
                SectionTitleRow(
                    icon = Icons.Rounded.Info,
                    tint = BridgeCyan,
                    title = "1. What CarePulse AI Does",
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Think of this app as a smart clinic receptionist on your phone. It talks with callers in Tamil, Tanglish, or English, collects 4 details, confirms them, and automatically saves the appointment in the CarePulse tab.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(10.dp))
                StatusPill(
                    text = "Collects: Reason • Name • Age • Phone Number",
                    dotColor = BridgeCyan,
                    containerColor = BridgeCyanContainer,
                    contentColor = OnBridgeCyanContainer,
                )
            }
        }

        // Card 2: Try it right now on one phone (No extra hardware!)
        item {
            BridgeCard(borderColor = EmeraldLive.copy(alpha = 0.45f)) {
                SectionTitleRow(
                    icon = Icons.Rounded.GraphicEq,
                    tint = EmeraldLive,
                    title = "2. Try It Right Now (No Hardware Needed)",
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Follow these 5 steps on this single phone to see the full AI receptionist in action:",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(12.dp))
                StepItem(
                    number = "1",
                    accent = EmeraldLive,
                    title = "Pick your clinic name & language",
                    detail = "Open the Config tab, type your hospital name (e.g. City Care Clinic), pick Tanglish, Tamil, or English, and tap Save & Sync Configuration.",
                )
                StepItem(
                    number = "2",
                    accent = EmeraldLive,
                    title = "Start the AI Voice Bridge",
                    detail = "Open the Bridge tab and tap Test AI Voice Bridge (or Simulate Auto-Answer Incoming Call). The AI will speak a welcome greeting out loud.",
                )
                StepItem(
                    number = "3",
                    accent = EmeraldLive,
                    title = "Reply as the patient",
                    detail = "Tap the Microphone button and speak, OR open Live Log and tap the quick sample phrases (e.g. \"Aamanga, fever irukku, appointment venum\").",
                )
                StepItem(
                    number = "4",
                    accent = EmeraldLive,
                    title = "Confirm the 4 details",
                    detail = "Once you give Reason, Name, Age, and a 10-digit Phone Number, the AI reads everything back. Say or send \"Yes, correct\" to confirm.",
                )
                StepItem(
                    number = "5",
                    accent = EmeraldLive,
                    title = "View the saved booking",
                    detail = "Open the CarePulse tab. Your new appointment card is saved there! Tap any card to Reschedule, Cancel, or Delete it.",
                    showDivider = false,
                )
            }
        }

        // Card 3: Example conversation
        item {
            BridgeCard {
                SectionTitleRow(
                    icon = Icons.Rounded.ChatBubbleOutline,
                    tint = ElectricViolet,
                    title = "3. Simple Example Conversation",
                )
                Spacer(modifier = Modifier.height(10.dp))
                ExampleLine(
                    speaker = "AI",
                    speakerColor = BridgeCyan,
                    bgColor = BridgeCyanContainer,
                    textColor = OnBridgeCyanContainer,
                    text = "\"Vanakkam! Ragul Multi Speciality Hospital. Appointment book pannanuma?\"",
                )
                ExampleLine(
                    speaker = "Caller",
                    speakerColor = EmeraldLive,
                    bgColor = EmeraldContainer,
                    textColor = OnEmeraldContainer,
                    text = "\"Aama, fever irukku. En peru Rahul, age 28, phone 9876543210.\"",
                )
                ExampleLine(
                    speaker = "AI",
                    speakerColor = BridgeCyan,
                    bgColor = BridgeCyanContainer,
                    textColor = OnBridgeCyanContainer,
                    text = "\"Rahul, age 28, fever, phone 9876543210 — ellam correct-a irukka?\"",
                )
                ExampleLine(
                    speaker = "Caller",
                    speakerColor = EmeraldLive,
                    bgColor = EmeraldContainer,
                    textColor = OnEmeraldContainer,
                    text = "\"Yes, ellam correct.\"",
                )
                ExampleLine(
                    speaker = "Result",
                    speakerColor = AmberWarn,
                    bgColor = AmberContainer,
                    textColor = OnAmberContainer,
                    text = "AI confirms hospital hours, hangs up, and saves APT-... in the CarePulse tab.",
                )
            }
        }

        // Card 4: Bluetooth HFP explained in plain English
        item {
            BridgeCard {
                SectionTitleRow(
                    icon = Icons.Rounded.BluetoothAudio,
                    tint = BridgeCyan,
                    title = "4. How Bluetooth HFP Works (Real Phone Calls)",
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Why is Bluetooth needed for real SIM calls? Android blocks apps from directly playing audio inside a regular phone call (for privacy). So to let a real caller hear the AI clearly, audio goes through a Bluetooth call bridge.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianSurfaceElevated)
                        .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Simple Example Setup:",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Patient Calls -> [SIM Phone] <--Bluetooth HFP--> [CarePulse AI / Audio Bridge]",
                            style = MaterialTheme.typography.bodySmall,
                            color = BridgeCyan,
                        )
                        Text(
                            text = "Note: Ordinary earbuds only play sound to your ears. For two-way caller audio, the paired device must be an HFP audio bridge (such as a PC/laptop or hardware Bluetooth gateway).",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                StepItem(
                    number = "1",
                    accent = BridgeCyan,
                    title = "Pair on Android Settings",
                    detail = "Go to Phone Settings -> Connected devices -> Pair new device. Tap the gear icon next to the device and make sure \"Phone calls\" is ON (this is HFP).",
                )
                StepItem(
                    number = "2",
                    accent = BridgeCyan,
                    title = "Turn ON in CarePulse AI",
                    detail = "In the Bridge tab, switch Bluetooth HFP Digital Bridge ON, tap the Refresh icon at the top-right, and allow Nearby Devices permission.",
                )
                StepItem(
                    number = "3",
                    accent = BridgeCyan,
                    title = "Confirm green badge",
                    detail = "When ready, the top card shows \"Audio Bridge Mode • Bluetooth_Hfp\" and a green BT badge.",
                    showDivider = false,
                )
            }
        }

        // Card 5: What SIP Trunk (Port 5060) means
        item {
            BridgeCard {
                SectionTitleRow(
                    icon = Icons.Rounded.SettingsInputAntenna,
                    tint = ElectricViolet,
                    title = "5. What \"SIP Trunk (Port 5060)\" Means",
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "If a hospital uses an internet/cloud phone system (like Twilio, Exotel, or an office Asterisk PBX) instead of a SIM card, calls travel over Wi-Fi on port 5060.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                StatusPill(
                    text = "Local UDP 5060 listener ready • Full VoIP requires a SIP server",
                    dotColor = ElectricViolet,
                    containerColor = ElectricVioletContainer,
                    contentColor = OnElectricVioletContainer,
                )
            }
        }

        // Card 6: Managing Appointments
        item {
            BridgeCard {
                SectionTitleRow(
                    icon = Icons.Rounded.EventAvailable,
                    tint = EmeraldLive,
                    title = "6. Managing Appointments (CarePulse Tab)",
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "• Tap \"+\" at the bottom-right to add an appointment manually.\n" +
                        "• Use the search bar or chips (All, Booked, Rescheduled, Cancelled) to filter.\n" +
                        "• Tap any appointment card to open its full record, Reschedule the date, Cancel it, or Delete it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun SectionTitleRow(
    icon: ImageVector,
    tint: Color,
    title: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
        )
    }
}

@Composable
private fun StepItem(
    number: String,
    accent: Color,
    title: String,
    detail: String,
    showDivider: Boolean = true,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.2f))
                    .border(1.dp, accent.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = number,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }
        if (showDivider) {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = ObsidianBorder)
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun ExampleLine(
    speaker: String,
    speakerColor: Color,
    bgColor: Color,
    textColor: Color,
    text: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = "$speaker:",
            style = MaterialTheme.typography.labelMedium,
            color = speakerColor,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(56.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = textColor,
            modifier = Modifier.weight(1f),
        )
    }
}
