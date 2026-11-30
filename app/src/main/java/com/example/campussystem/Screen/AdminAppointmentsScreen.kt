package com.example.campussystem.Screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campussystem.Data.Appointment
import com.example.campussystem.ViewModel.ItemReportUiState
import com.example.campussystem.ViewModel.ItemReportViewModel
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val AdminApptsText = Color(0xFF17233A)
private val AdminApptsBlue = Color(0xFF2878BB)
private val AdminApptsBackground = Color(0xFFE8EEFA)
private val AdminApptsError = Color(0xFFB42318)
private val AdminApptsSuccess = Color(0xFF167347)

enum class AdminAppointmentGroup(
    val priority: Int,
    val title: String
) {
    TODAY(1, "Today's Appointments"),
    UPCOMING(2, "Upcoming Appointments"),
    COMPLETED(3, "Completed"),
    CANCELLED(4, "Cancelled"),
    EXPIRED(5, "Expired")
}

private data class CategorizedAdminAppt(
    val appt: Appointment,
    val group: AdminAppointmentGroup,
    val dateObj: LocalDate,
    val timeObj: LocalTime
)

fun categorizeAndSortAdminAppointments(
    appointments: List<Appointment>,
    zoneId: ZoneId = ZoneId.of("Asia/Kuala_Lumpur")
): Map<AdminAppointmentGroup, List<Appointment>> {
    val nowInMalaysia = ZonedDateTime.now(zoneId)
    val today = nowInMalaysia.toLocalDate()
    val timeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.US)

    val list = appointments.map { appt ->
        val dateObj = runCatching { LocalDate.parse(appt.scheduledDate) }.getOrDefault(LocalDate.MIN)
        val timeObj = runCatching { LocalTime.parse(appt.scheduledTime, timeFormatter) }.getOrDefault(LocalTime.MIN)
        val status = appt.status.trim()

        val group = when {
            status.equals("Cancelled", ignoreCase = true) -> AdminAppointmentGroup.CANCELLED
            status.equals("Completed", ignoreCase = true) || status.equals("Collected", ignoreCase = true) -> AdminAppointmentGroup.COMPLETED
            status.equals("Expired", ignoreCase = true) -> AdminAppointmentGroup.EXPIRED
            dateObj.isBefore(today) -> AdminAppointmentGroup.EXPIRED
            dateObj == today -> {
                if (status.equals("Scheduled", ignoreCase = true) || status.equals("Rescheduled", ignoreCase = true)) {
                    AdminAppointmentGroup.TODAY
                } else {
                    AdminAppointmentGroup.EXPIRED
                }
            }
            dateObj.isAfter(today) -> {
                if (status.equals("Scheduled", ignoreCase = true) || status.equals("Rescheduled", ignoreCase = true)) {
                    AdminAppointmentGroup.UPCOMING
                } else {
                    AdminAppointmentGroup.EXPIRED
                }
            }
            else -> AdminAppointmentGroup.EXPIRED
        }
        CategorizedAdminAppt(appt, group, dateObj, timeObj)
    }

    return AdminAppointmentGroup.values().associateWith { group ->
        val items = list.filter { it.group == group }
        val sorted = when (group) {
            AdminAppointmentGroup.TODAY -> {
                items.sortedWith(compareBy({ it.timeObj }))
            }
            AdminAppointmentGroup.UPCOMING -> {
                items.sortedWith(compareBy({ it.dateObj }, { it.timeObj }))
            }
            AdminAppointmentGroup.COMPLETED,
            AdminAppointmentGroup.CANCELLED,
            AdminAppointmentGroup.EXPIRED -> {
                items.sortedWith(compareByDescending<CategorizedAdminAppt> { it.dateObj }.thenByDescending { it.timeObj })
            }
        }
        sorted.map { it.appt }
    }.filterValues { it.isNotEmpty() }
}

@Composable
fun AdminAppointmentsScreen(state: ItemReportUiState, vm: ItemReportViewModel) {
    var confirmingApptId by remember { mutableStateOf<String?>(null) }

    val groupedAppts = remember(state.appointments) {
        categorizeAndSortAdminAppointments(state.appointments)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AdminApptsBackground)
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "Appointments",
                color = AdminApptsText,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .wrapContentHeight(Alignment.CenterVertically)
            )

            state.error?.let {
                Text(it, color = AdminApptsError, fontSize = 13.sp)
            }

            if (groupedAppts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Filled.CalendarToday,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(48.dp)
                        )
                        Text("No appointments in the system", color = Color.Gray, fontSize = 16.sp)
                    }
                }
            } else {
                groupedAppts.forEach { (group, apptList) ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                group.title,
                                color = AdminApptsText,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                color = AdminApptsBlue.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    "${apptList.size}",
                                    color = AdminApptsBlue,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        apptList.forEach { appt ->
                            val canConfirm = (group == AdminAppointmentGroup.TODAY || group == AdminAppointmentGroup.UPCOMING) &&
                                (appt.status.equals("Scheduled", ignoreCase = true) || appt.status.equals("Rescheduled", ignoreCase = true))
                            AdminAppointmentCard(
                                appt = appt,
                                group = group,
                                canConfirm = canConfirm,
                                isConfirming = confirmingApptId == appt.id,
                                onConfirm = {
                                    confirmingApptId = appt.id
                                    vm.confirmAppointment(appt.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminAppointmentCard(
    appt: Appointment,
    group: AdminAppointmentGroup,
    canConfirm: Boolean,
    isConfirming: Boolean,
    onConfirm: () -> Unit
) {
    val displayStatus = when (group) {
        AdminAppointmentGroup.TODAY,
        AdminAppointmentGroup.UPCOMING -> appt.status.ifBlank { "Scheduled" }
        AdminAppointmentGroup.COMPLETED -> "Completed"
        AdminAppointmentGroup.CANCELLED -> "Cancelled"
        AdminAppointmentGroup.EXPIRED -> "Expired"
    }

    val statusColor = when {
        displayStatus.equals("Completed", ignoreCase = true) -> AdminApptsSuccess
        displayStatus.equals("Cancelled", ignoreCase = true) -> AdminApptsError
        displayStatus.equals("Expired", ignoreCase = true) -> Color.Gray
        else -> AdminApptsBlue
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    appt.itemName,
                    color = AdminApptsText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    color = statusColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        displayStatus,
                        color = statusColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (appt.userName.isNotBlank() || appt.userEmail.isNotBlank()) {
                Text(
                    "User: ${appt.userName.ifBlank { "Student" }} (${appt.userEmail.ifBlank { "No email" }})",
                    color = AdminApptsBlue,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text("Location: ${appt.location}", color = Color.Gray, fontSize = 14.sp)
            Text(
                "Date & Time: ${appt.scheduledDate} at ${formatSlotTime(appt.scheduledTime)}",
                color = AdminApptsText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )

            if (canConfirm) {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onConfirm,
                    enabled = !isConfirming,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AdminApptsSuccess,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isConfirming) "Completing..." else "Mark as Completed",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
