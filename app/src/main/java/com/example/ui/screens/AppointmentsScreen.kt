package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Appointment
import com.example.data.AppointmentStatus
import com.example.data.DataUiState
import com.example.ui.components.BridgeCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BridgeCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.OnAmberContainer
import com.example.ui.theme.OnEmeraldContainer
import com.example.ui.theme.OnRoseContainer
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseError
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppointmentsScreen(
    defaultHospital: String,
    appointmentsState: DataUiState<List<Appointment>>,
    onAddManual: (
        patientName: String,
        patientAge: Int,
        phoneNumber: String,
        reason: String,
        hospital: String,
        appointmentDate: String,
        thirdParty: Boolean,
        onDone: () -> Unit,
    ) -> Unit,
    onReschedule: (Appointment, String) -> Unit,
    onCancel: (Appointment) -> Unit,
    onDelete: (Appointment) -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf<AppointmentStatus?>(null) }
    var inspectedAppointment by remember { mutableStateOf<Appointment?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var rescheduleTarget by remember { mutableStateOf<Appointment?>(null) }

    val allAppointments = (appointmentsState as? DataUiState.Success)?.data.orEmpty()
    val bookedCount = allAppointments.count { it.parsedStatus == AppointmentStatus.BOOKED }
    val rescheduledCount = allAppointments.count { it.parsedStatus == AppointmentStatus.RESCHEDULED }
    val cancelledCount = allAppointments.count { it.parsedStatus == AppointmentStatus.CANCELLED }

    val filtered = remember(allAppointments, searchQuery, selectedStatus) {
        val q = searchQuery.trim().lowercase()
        allAppointments.filter { apt ->
            val statusMatches = selectedStatus == null || apt.parsedStatus == selectedStatus
            val queryMatches = q.isEmpty() ||
                apt.appointmentId.lowercase().contains(q) ||
                apt.patientName.lowercase().contains(q) ||
                apt.phoneNumber.lowercase().contains(q) ||
                apt.sessionId.lowercase().contains(q) ||
                apt.reasonForConsultation.lowercase().contains(q) ||
                apt.hospital.lowercase().contains(q)
            statusMatches && queryMatches
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header mirroring CarePulse Ops dashboard
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.appointments_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                            )
                            Text(
                                text = stringResource(R.string.appointments_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        StatusPill(
                            text = "LIVE",
                            dotColor = EmeraldLive,
                            containerColor = EmeraldContainer,
                            contentColor = OnEmeraldContainer,
                            pulsing = true,
                        )
                    }
                }
            }

            // 2x2 Summary KPI cards
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MetricCard("Total", allAppointments.size.toString(), "active view", BridgeCyan, Modifier.weight(1f))
                        MetricCard("Booked", bookedCount.toString(), "confirmed", EmeraldLive, Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MetricCard("Rescheduled", rescheduledCount.toString(), "date moved", AmberWarn, Modifier.weight(1f))
                        MetricCard("Cancelled", cancelledCount.toString(), "closed / locked", RoseError, Modifier.weight(1f))
                    }
                }
            }

            // Search & filter chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.search_appointments_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_clear_search),
                                        tint = TextSecondary,
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_appointments_input"),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BridgeCyan,
                            unfocusedBorderColor = ObsidianBorder,
                            focusedContainerColor = ObsidianSurface,
                            unfocusedContainerColor = ObsidianSurface,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedStatus == null,
                                onClick = { selectedStatus = null },
                                label = { Text("All (${allAppointments.size})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricViolet.copy(alpha = 0.25f),
                                    selectedLabelColor = TextPrimary,
                                ),
                            )
                        }
                        items(AppointmentStatus.entries) { status ->
                            FilterChip(
                                selected = selectedStatus == status,
                                onClick = { selectedStatus = if (selectedStatus == status) null else status },
                                label = { Text(status.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BridgeCyan.copy(alpha = 0.25f),
                                    selectedLabelColor = TextPrimary,
                                ),
                            )
                        }
                    }
                }
            }

            // State-driven list
            when (appointmentsState) {
                is DataUiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = BridgeCyan)
                        }
                    }
                }
                is DataUiState.Error -> {
                    item {
                        BridgeCard(borderColor = RoseError.copy(alpha = 0.5f)) {
                            Text(
                                text = appointmentsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = RoseError,
                            )
                        }
                    }
                }
                is DataUiState.Success -> {
                    if (filtered.isEmpty()) {
                        item {
                            BridgeCard {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EventAvailable,
                                        contentDescription = null,
                                        tint = BridgeCyan.copy(alpha = 0.7f),
                                        modifier = Modifier.size(44.dp),
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = if (allAppointments.isEmpty()) stringResource(R.string.empty_appointments_title) else "No matching records",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (allAppointments.isEmpty()) stringResource(R.string.empty_appointments_desc) else "Try clearing your search or status filter.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                    )
                                }
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { apt ->
                            AppointmentRowCard(
                                appointment = apt,
                                onClick = { inspectedAppointment = apt },
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = ElectricViolet,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_appointment_fab"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.cd_add_appointment),
            )
        }
    }

    // Document Record Detail Sheet (mirrors right-hand laptop panel in reel)
    inspectedAppointment?.let { apt ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { inspectedAppointment = null },
            sheetState = sheetState,
            containerColor = ObsidianSurface,
        ) {
            AppointmentDetailSheet(
                appointment = apt,
                onClose = { inspectedAppointment = null },
                onRescheduleClick = {
                    rescheduleTarget = apt
                    inspectedAppointment = null
                },
                onCancelClick = {
                    onCancel(apt)
                    inspectedAppointment = null
                },
                onDeleteClick = {
                    onDelete(apt)
                    inspectedAppointment = null
                },
            )
        }
    }

    if (showAddDialog) {
        AddAppointmentDialog(
            defaultHospital = defaultHospital,
            onDismiss = { showAddDialog = false },
            onSave = { name, age, phone, reason, hospital, date, thirdParty ->
                onAddManual(name, age, phone, reason, hospital, date, thirdParty) {
                    showAddDialog = false
                }
            },
        )
    }

    rescheduleTarget?.let { target ->
        RescheduleDialog(
            appointment = target,
            onDismiss = { rescheduleTarget = null },
            onConfirm = { newDate ->
                onReschedule(target, newDate)
                rescheduleTarget = null
            },
        )
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    caption: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineLarge,
                color = accent,
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
        }
    }
}

@Composable
private fun AppointmentRowCard(
    appointment: Appointment,
    onClick: () -> Unit,
) {
    val (dotColor, bgColor, fgColor) = when (appointment.parsedStatus) {
        AppointmentStatus.BOOKED -> Triple(EmeraldLive, EmeraldContainer, OnEmeraldContainer)
        AppointmentStatus.RESCHEDULED -> Triple(AmberWarn, AmberContainer, OnAmberContainer)
        AppointmentStatus.CANCELLED -> Triple(RoseError, RoseContainer, OnRoseContainer)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("appointment_card_${appointment.appointmentId}"),
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = appointment.appointmentId,
                    style = MaterialTheme.typography.labelMedium,
                    color = BridgeCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(
                    text = appointment.status,
                    dotColor = dotColor,
                    containerColor = bgColor,
                    contentColor = fgColor,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalHospital,
                    contentDescription = null,
                    tint = ElectricViolet,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${appointment.patientName} (${appointment.patientAge}) • ${appointment.reasonForConsultation}",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = appointment.hospital,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = appointment.appointmentDate,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }
        }
    }
}

@Composable
private fun AppointmentDetailSheet(
    appointment: Appointment,
    onClose: () -> Unit,
    onRescheduleClick: () -> Unit,
    onCancelClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val isCancelled = appointment.parsedStatus == AppointmentStatus.CANCELLED
    val (dotColor, bgColor, fgColor) = when (appointment.parsedStatus) {
        AppointmentStatus.BOOKED -> Triple(EmeraldLive, EmeraldContainer, OnEmeraldContainer)
        AppointmentStatus.RESCHEDULED -> Triple(AmberWarn, AmberContainer, OnAmberContainer)
        AppointmentStatus.CANCELLED -> Triple(RoseError, RoseContainer, OnRoseContainer)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Document Record",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextTertiary,
                )
                Text(
                    text = appointment.appointmentId,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close_sheet), tint = TextSecondary)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusPill(appointment.status, dotColor, bgColor, fgColor)
            StatusPill(
                text = if (appointment.thirdParty) "third-party" else "self",
                dotColor = BridgeCyan,
                containerColor = ObsidianSurfaceElevated,
                contentColor = TextPrimary,
            )
            StatusPill(
                text = appointment.bookingSource,
                dotColor = ElectricViolet,
                containerColor = ObsidianSurfaceElevated,
                contentColor = TextPrimary,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        AuditSectionHeader("IDENTIFIERS")
        AuditKeyValueRow("appointment_id", appointment.appointmentId)
        AuditKeyValueRow("session_id", appointment.sessionId)

        Spacer(modifier = Modifier.height(14.dp))
        AuditSectionHeader("PATIENT & BOOKING")
        AuditKeyValueRow("patient_name", appointment.patientName)
        AuditKeyValueRow("patient_age", appointment.patientAge.toString())
        AuditKeyValueRow("phone_number", appointment.phoneNumber)
        AuditKeyValueRow("phone_digit_style", appointment.phoneDigitStyle)
        AuditKeyValueRow("is_third_party", appointment.thirdParty.toString())
        AuditKeyValueRow("hospital", appointment.hospital)
        AuditKeyValueRow("reason_for_consultation", appointment.reasonForConsultation)

        Spacer(modifier = Modifier.height(14.dp))
        AuditSectionHeader("DATES & AUDIT TRAIL")
        AuditKeyValueRow("appointment_date", appointment.appointmentDate)
        appointment.previousAppointmentDate?.let {
            AuditKeyValueRow("previous_appointment_date", it)
        }
        AuditKeyValueRow("requested_at", formatTimestamp(appointment.requestedAt))
        AuditKeyValueRow("created_at", formatTimestamp(appointment.createdAt))
        AuditKeyValueRow("updated_at", formatTimestamp(appointment.updatedAt))

        Spacer(modifier = Modifier.height(20.dp))
        if (!isCancelled) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onRescheduleClick,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AmberWarn.copy(alpha = 0.6f)),
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = AmberWarn, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reschedule", color = AmberWarn)
                }
                OutlinedButton(
                    onClick = onCancelClick,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, RoseError.copy(alpha = 0.6f)),
                ) {
                    Icon(Icons.Rounded.Cancel, contentDescription = null, tint = RoseError, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cancel", color = RoseError)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        TextButton(
            onClick = onDeleteClick,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Delete record", color = TextTertiary)
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun AuditSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = BridgeCyan,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 6.dp),
    )
    HorizontalDivider(color = ObsidianBorder)
    Spacer(modifier = Modifier.height(6.dp))
}

@Composable
private fun AuditKeyValueRow(key: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = key,
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            modifier = Modifier.weight(0.46f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
            modifier = Modifier.weight(0.54f),
        )
    }
}

@Composable
private fun AddAppointmentDialog(
    defaultHospital: String,
    onDismiss: () -> Unit,
    onSave: (String, Int, String, String, String, String, Boolean) -> Unit,
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var name by remember { mutableStateOf("") }
    var age by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var hospital by remember { mutableStateOf(defaultHospital) }
    var date by remember { mutableStateOf(today) }
    var thirdParty by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = { Text("New Appointment", color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Patient Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = age,
                    onValueChange = { if (it.all { ch -> ch.isDigit() } && it.length <= 3) age = it },
                    label = { Text("Age") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { if (it.length <= 15) phone = it },
                    label = { Text("Phone Number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason / Symptoms") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = hospital,
                    onValueChange = { hospital = it },
                    label = { Text("Hospital") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { thirdParty = !thirdParty },
                ) {
                    Checkbox(checked = thirdParty, onCheckedChange = { thirdParty = it })
                    Text("Third-party booking", color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name.trim(),
                        age.toIntOrNull() ?: 0,
                        phone.trim(),
                        reason.trim(),
                        hospital.trim(),
                        date.trim(),
                        thirdParty,
                    )
                },
                enabled = name.isNotBlank() && phone.filter { it.isDigit() }.length >= 7 && reason.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
            ) {
                Text("Book")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        },
    )
}

@Composable
private fun RescheduleDialog(
    appointment: Appointment,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var newDate by remember { mutableStateOf(appointment.appointmentDate) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = { Text("Reschedule Appointment", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${appointment.appointmentId} • ${appointment.patientName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                OutlinedTextField(
                    value = newDate,
                    onValueChange = { newDate = it },
                    label = { Text("New Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(newDate.trim()) },
                enabled = newDate.trim().length >= 8,
                colors = ButtonDefaults.buttonColors(containerColor = AmberWarn, contentColor = Color(0xFF1F1300)),
            ) {
                Text("Update Date")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        },
    )
}

private fun formatTimestamp(ts: Timestamp?): String {
    if (ts == null) return "pending…"
    return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(ts.toDate())
}
