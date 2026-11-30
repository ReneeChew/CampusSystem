package com.example.campussystem.Screen

import android.content.res.Configuration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campussystem.Data.Appointment
import com.example.campussystem.Data.ItemReportRepository
import com.example.campussystem.ViewModel.ItemReportUiState
import com.example.campussystem.ViewModel.ItemReportViewModel
import java.time.LocalDate
import java.time.ZoneId
import java.time.DayOfWeek
import java.time.Instant
import kotlinx.coroutines.launch

private val ApptsText = Color(0xFF17233A)
private val ApptsBlue = Color(0xFF2878BB)
private val ApptsBackground = Color(0xFFE8EEFA)
private val ApptsError = Color(0xFFB42318)

@Composable
fun AppointmentsScreen(state: ItemReportUiState, vm: ItemReportViewModel) {
    var reschedulingAppt by rememberSaveable { mutableStateOf<Appointment?>(null) }
    var cancellingAppt by rememberSaveable { mutableStateOf<Appointment?>(null) }
    var newDate by rememberSaveable { mutableStateOf(getInitialAvailableDate().toString()) }
    var newTime by rememberSaveable { mutableStateOf("10:00 AM") }

    val scope = rememberCoroutineScope()

    val groupedAppts = remember(state.appointments) {
        categorizeAndSortAdminAppointments(state.appointments)
    }

    Box(modifier = Modifier.fillMaxSize().background(ApptsBackground)
        .statusBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Appointments", color = ApptsText, fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth().height(36.dp)
                    .wrapContentHeight(Alignment.CenterVertically))

            if (groupedAppts.isEmpty()) {
                Box(Modifier.fillMaxWidth().height(250.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.CalendarToday, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(48.dp))
                        Text("No appointments scheduled", color = Color.Gray, fontSize = 16.sp)
                        Text("Schedule collection from found items", color = Color.Gray, fontSize = 13.sp)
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
                                color = ApptsText,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                color = ApptsBlue.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    "${apptList.size}",
                                    color = ApptsBlue,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        apptList.forEach { appt ->
                            AppointmentCard(
                                appt = appt,
                                group = group,
                                onReschedule = {
                                    reschedulingAppt = appt
                                    val apptDate = runCatching { LocalDate.parse(appt.scheduledDate) }.getOrNull()
                                    val klToday = LocalDate.now(ZoneId.of("Asia/Kuala_Lumpur"))
                                    val tomorrowKl = klToday.plusDays(1)
                                    newDate = if (apptDate != null && !apptDate.isBefore(tomorrowKl) && apptDate.dayOfWeek != DayOfWeek.SATURDAY && apptDate.dayOfWeek != DayOfWeek.SUNDAY) {
                                        appt.scheduledDate
                                    } else {
                                        getInitialAvailableDate().toString()
                                    }
                                    newTime = appt.scheduledTime
                                },
                                onCancel = {
                                    cancellingAppt = appt
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (reschedulingAppt != null) {
        val klZone = ZoneId.of("Asia/Kuala_Lumpur")
        val todayKl = LocalDate.now(klZone)
        val tomorrowKl = todayKl.plusDays(1)
        val nowKl = LocalTime.now(klZone)
        val isToday = newDate == todayKl.toString()

        var rescheduleError by rememberSaveable(reschedulingAppt!!.id) { mutableStateOf<String?>(null) }
        var availabilityError by rememberSaveable(newDate) { mutableStateOf<String?>(null) }
        var slotAvailability by remember { mutableStateOf<List<com.example.campussystem.Data.TimeSlotAvailability>>(emptyList()) }
        var showDatePicker by remember { mutableStateOf(false) }

        val configuration = LocalConfiguration.current
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        LaunchedEffect(newDate) {
            availabilityError = null
            slotAvailability = emptyList()
            if (newDate.isNotBlank()) {
                runCatching {
                    vm.getSlotAvailability(newDate)
                }.onSuccess {
                    slotAvailability = it
                }.onFailure { e ->
                    availabilityError = e.message ?: "Failed to load slot availability."
                }
            }
        }

        val initialMillis = runCatching {
            LocalDate.parse(newDate).atStartOfDay(klZone).toInstant().toEpochMilli()
        }.getOrNull() ?: tomorrowKl.atStartOfDay(klZone).toInstant().toEpochMilli()

        val datePickerState = key(newDate) {
            rememberDatePickerState(
                initialSelectedDateMillis = initialMillis,
                selectableDates = object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                        val date = Instant.ofEpochMilli(utcTimeMillis).atZone(klZone).toLocalDate()
                        if (date.isBefore(tomorrowKl)) return false
                        val maxDate = todayKl.plusDays(30)
                        if (date.isAfter(maxDate)) return false
                        val dow = date.dayOfWeek
                        return dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY
                    }
                    override fun isSelectableYear(year: Int): Boolean {
                        val maxDate = todayKl.plusDays(30)
                        return year >= tomorrowKl.year && year <= maxDate.year
                    }
                }
            )
        }

        if (showDatePicker) {
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val chosen = Instant.ofEpochMilli(millis).atZone(klZone).toLocalDate()
                            newDate = chosen.toString()
                            rescheduleError = null
                        }
                        showDatePicker = false
                    }) {
                        Text("OK", color = ApptsBlue)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDatePicker = false }) {
                        Text("Cancel", color = ApptsText)
                    }
                }
            ) {
                DatePicker(state = datePickerState)
            }
        }

        val timeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.US)

        LaunchedEffect(slotAvailability) {
            val validSlots = slotAvailability.filter { slot ->
                val slotStart = getSlotStartTime(slot.time)
                val isStarted = isToday && !nowKl.isBefore(slotStart)
                val isFullyBooked = !slot.available || slot.bookedCount >= 3
                !isStarted && !isFullyBooked
            }
            if (validSlots.any { it.time == newTime }) {
                // keep newTime
            } else if (validSlots.isNotEmpty()) {
                newTime = validSlots.first().time
            }
        }

        AlertDialog(
            onDismissRequest = { reschedulingAppt = null },
            title = { Text("Reschedule Appointment") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (isLandscape) Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()) else Modifier),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Item: ${reschedulingAppt!!.itemName}")
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Date: $newDate")
                    }
                    if (rescheduleError != null) {
                        Text(rescheduleError!!, color = ApptsError, fontSize = 13.sp)
                    }
                    if (availabilityError != null) {
                        Text(availabilityError!!, color = ApptsError, fontSize = 13.sp)
                    }
                    Text("Select Time Slot:", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    if (slotAvailability.isEmpty() && availabilityError == null) {
                        Box(modifier = Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = ApptsBlue)
                        }
                    } else if (availabilityError != null) {
                        Box(modifier = Modifier.fillMaxWidth().height(60.dp), contentAlignment = Alignment.Center) {
                            Text("Unable to load slots.", color = Color.Gray, fontSize = 14.sp)
                        }
                    } else {
                        AppointmentTimeSlotSelector(
                            slotAvailability = slotAvailability,
                            selectedTime = newTime,
                            onTimeSelected = { newTime = it },
                            isToday = isToday,
                            nowKl = nowKl,
                            primaryColor = ApptsBlue,
                            textColor = ApptsText
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newDate.isNotBlank()) {
                        val chosenDate = LocalDate.parse(newDate)
                        val chosenTime = LocalTime.parse(newTime, timeFormatter)
                        val chosenDateTime = LocalDateTime.of(chosenDate, chosenTime)
                        val nowKlDateTime = LocalDateTime.now(klZone)
                        if (!chosenDateTime.isAfter(nowKlDateTime)) {
                            rescheduleError = "Collection date and time must be after the current date and time."
                            return@TextButton
                        }
                        rescheduleError = null
                        scope.launch {
                            try {
                                ItemReportRepository.rescheduleAppointment(reschedulingAppt!!.id, newDate, newTime)
                                vm.refresh()
                                reschedulingAppt = null
                            } catch (e: Exception) {
                                rescheduleError = e.message ?: "Failed to reschedule appointment."
                            }
                        }
                    }
                }) {
                    Text("Confirm Reschedule", color = ApptsBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { reschedulingAppt = null }) {
                    Text("Cancel", color = ApptsText)
                }
            }
        )
    }

    if (cancellingAppt != null) {
        val appt = cancellingAppt!!
        AlertDialog(
            onDismissRequest = { cancellingAppt = null },
            title = { Text("Cancel Appointment?") },
            text = { Text("Are you sure you want to cancel the collection appointment for '${appt.itemName}'?") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        try {
                            ItemReportRepository.cancelAppointment(appt.id)
                            vm.refresh()
                            cancellingAppt = null
                        } catch (_: Exception) {
                            cancellingAppt = null
                        }
                    }
                }) {
                    Text("Confirm Cancel", color = ApptsError)
                }
            },
            dismissButton = {
                TextButton(onClick = { cancellingAppt = null }) {
                    Text("Back", color = ApptsText)
                }
            }
        )
    }
}

@Composable
private fun AppointmentCard(
    appt: Appointment,
    group: AdminAppointmentGroup,
    onReschedule: () -> Unit,
    onCancel: () -> Unit
) {
    val displayStatus = when (group) {
        AdminAppointmentGroup.TODAY,
        AdminAppointmentGroup.UPCOMING -> appt.status.ifBlank { "Scheduled" }
        AdminAppointmentGroup.COMPLETED -> "Completed"
        AdminAppointmentGroup.CANCELLED -> "Cancelled"
        AdminAppointmentGroup.EXPIRED -> "Expired"
    }

    val statusColor = when {
        displayStatus.equals("Completed", ignoreCase = true) -> Color(0xFF167347)
        displayStatus.equals("Cancelled", ignoreCase = true) -> ApptsError
        displayStatus.equals("Expired", ignoreCase = true) -> Color.Gray
        else -> ApptsBlue
    }

    val isEditable = group == AdminAppointmentGroup.TODAY || group == AdminAppointmentGroup.UPCOMING

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(appt.itemName, color = ApptsText, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Surface(
                    modifier = Modifier.heightIn(min = 24.dp),
                    color = statusColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(displayStatus, color = statusColor, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
            Text("Location: ${appt.location}", color = Color.Gray, fontSize = 14.sp)
            Text("Date: ${appt.scheduledDate} at ${formatSlotTime(appt.scheduledTime)}", color = ApptsText, fontSize = 14.sp)

            if (isEditable) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onReschedule) {
                        Text("Reschedule", color = ApptsBlue, fontSize = 13.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = onCancel) {
                        Text("Cancel Appointment", color = ApptsError, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
