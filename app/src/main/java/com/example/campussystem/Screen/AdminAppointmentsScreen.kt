package com.example.campussystem.Screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
private val AdminApptsMuted = Color(0xFF687386)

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

fun isAppointmentExpired(dateObj: LocalDate, timeStr: String, now: ZonedDateTime): Boolean {
    val today = now.toLocalDate()
    val currentTime = now.toLocalTime()

    if (dateObj.isBefore(today)) return true
    if (dateObj.isAfter(today)) return false

    val slotEndTime = when (timeStr.trim().uppercase()) {
        "09:00 AM" -> LocalTime.of(10, 0)
        "11:00 AM" -> LocalTime.of(12, 0)
        "02:00 PM" -> LocalTime.of(15, 0)
        "04:00 PM" -> LocalTime.of(17, 0)
        else -> LocalTime.of(18, 0)
    }
    return currentTime.isAfter(slotEndTime) || currentTime == slotEndTime
}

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

        val isActuallyExpired = status.equals("Expired", ignoreCase = true) ||
            ((status.equals("Scheduled", ignoreCase = true) || status.equals("Rescheduled", ignoreCase = true)) &&
             isAppointmentExpired(dateObj, appt.scheduledTime, nowInMalaysia))

        val group = when {
            status.equals("Cancelled", ignoreCase = true) ->
                AdminAppointmentGroup.CANCELLED

            status.equals("Completed", ignoreCase = true) ||
                    status.equals("Collected", ignoreCase = true) ->
                AdminAppointmentGroup.COMPLETED

            isActuallyExpired ->
                AdminAppointmentGroup.EXPIRED

            status.equals("Scheduled", ignoreCase = true) ||
                    status.equals("Rescheduled", ignoreCase = true) -> {
                if (dateObj.isAfter(today)) {
                    AdminAppointmentGroup.UPCOMING
                } else {
                    AdminAppointmentGroup.TODAY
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
    LaunchedEffect(Unit) {
        vm.refresh()
    }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedYear by rememberSaveable { mutableStateOf("All Years") }
    var selectedStatus by rememberSaveable { mutableStateOf("All Status") }

    var yearDropdownExpanded by rememberSaveable { mutableStateOf(false) }
    var statusDropdownExpanded by rememberSaveable { mutableStateOf(false) }

    var confirmingApptId by rememberSaveable { mutableStateOf<String?>(null) }

    val availableYears = remember(state.appointments) {
        state.appointments.mapNotNull { appt ->
            runCatching { LocalDate.parse(appt.scheduledDate).year.toString() }.getOrNull()
                ?: appt.scheduledDate.split("-").firstOrNull()?.takeIf { it.length == 4 }
        }.distinct().sortedDescending()
    }

    val filteredAppointments = remember(state.appointments, searchQuery, selectedYear, selectedStatus) {
        val query = searchQuery.trim().lowercase()

        state.appointments.filter { appt ->
            // Search keyword match (Student Name, Email, or Item Name)
            val matchesSearch = query.isBlank() ||
                appt.userName.lowercase().contains(query) ||
                appt.userEmail.lowercase().contains(query) ||
                appt.itemName.lowercase().contains(query)

            // Year filter match
            val apptYear = runCatching {
                LocalDate.parse(appt.scheduledDate).year.toString()
            }.getOrElse { appt.scheduledDate.split("-").firstOrNull() ?: "" }

            val matchesYear = selectedYear == "All Years" || apptYear == selectedYear

            // Status filter match strictly based on database status
            val rawStatus = appt.status.trim()
            val matchesStatus = when (selectedStatus) {
                "All Status" -> true
                "Scheduled" -> rawStatus.equals("Scheduled", ignoreCase = true)
                "Rescheduled" -> rawStatus.equals("Rescheduled", ignoreCase = true)
                "Completed" -> rawStatus.equals("Completed", ignoreCase = true) || rawStatus.equals("Collected", ignoreCase = true)
                "Cancelled" -> rawStatus.equals("Cancelled", ignoreCase = true)
                "Expired" -> rawStatus.equals("Expired", ignoreCase = true)
                else -> true
            }

            matchesSearch && matchesYear && matchesStatus
        }
    }

    val groupedAppts = remember(filteredAppointments) {
        categorizeAndSortAdminAppointments(filteredAppointments)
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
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

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        "Search by item, user or status...",
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = "Search appointments", tint = AdminApptsMuted)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear search", tint = AdminApptsMuted)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = AdminApptsBlue,
                    cursorColor = AdminApptsBlue
                )
            )

            // Filters: Year and Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Year Filter
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = selectedYear,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Year") },
                        trailingIcon = {
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Filter by Year")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { yearDropdownExpanded = true },
                        enabled = false,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledTextColor = AdminApptsText,
                            disabledBorderColor = Color(0xFFD3DDEB),
                            disabledContainerColor = Color.White,
                            disabledLabelColor = AdminApptsMuted
                        )
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { yearDropdownExpanded = true }
                    )
                    DropdownMenu(
                        expanded = yearDropdownExpanded,
                        onDismissRequest = { yearDropdownExpanded = false }
                    ) {
                        (listOf("All Years") + availableYears).forEach { year ->
                            DropdownMenuItem(
                                text = { Text(year, fontWeight = if (year == selectedYear) FontWeight.Bold else FontWeight.Normal) },
                                onClick = {
                                    selectedYear = year
                                    yearDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                // Status Filter
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = selectedStatus,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Status") },
                        trailingIcon = {
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Filter by Status")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { statusDropdownExpanded = true },
                        enabled = false,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledTextColor = AdminApptsText,
                            disabledBorderColor = Color(0xFFD3DDEB),
                            disabledContainerColor = Color.White,
                            disabledLabelColor = AdminApptsMuted
                        )
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { statusDropdownExpanded = true }
                    )
                    DropdownMenu(
                        expanded = statusDropdownExpanded,
                        onDismissRequest = { statusDropdownExpanded = false }
                    ) {
                        val statusOptions = listOf("All Status", "Scheduled", "Rescheduled", "Completed", "Cancelled", "Expired")
                        statusOptions.forEach { status ->
                            DropdownMenuItem(
                                text = { Text(status, fontWeight = if (status == selectedStatus) FontWeight.Bold else FontWeight.Normal) },
                                onClick = {
                                    selectedStatus = status
                                    statusDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            state.error?.let {
                Text(it, color = AdminApptsError, fontSize = 13.sp)
            }

            if (groupedAppts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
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
                        Text(
                            if (searchQuery.isNotBlank() || selectedYear != "All Years" || selectedStatus != "All Status")
                                "No appointments match your search or filter criteria"
                            else
                                "No appointments in the system",
                            color = Color.Gray,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center
                        )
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
                            key(appt.id) {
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
