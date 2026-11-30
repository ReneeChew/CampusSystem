package com.example.campussystem.Screen

import android.graphics.BitmapFactory
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campussystem.Data.ItemReport
import com.example.campussystem.ViewModel.ItemReportViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.DayOfWeek
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

private val SimilarBackground = Color(0xFFE8EEFA)
private val SimilarText = Color(0xFF17233A)
private val SimilarBlue = Color(0xFF2878BB)

@Composable
fun SimilarItemDetailScreen(report: ItemReport, vm: ItemReportViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val state by vm.state.collectAsState()
    val statusInfo = getItemStatusInfo(
        reportKind = report.kind,
        reportStatus = report.status,
        reportId = report.id,
        bookingUserId = report.bookingUserId,
        appointments = state.appointments,
        currentUserId = state.currentUserId
    )
    var showScheduleDialog by rememberSaveable { mutableStateOf(false) }
    var selectedDate by remember { mutableStateOf(getInitialAvailableDate().toString()) }
    var selectedTime by rememberSaveable { mutableStateOf("10:00 AM") }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val image = remember(report.photo) {
        report.photo?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }
    Column(
        modifier = Modifier.fillMaxSize().background(SimilarBackground)
            .statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BackPageHeader("Item Details", onBack)
        state.error?.let { Text(it, color = Color(0xFFB42318), fontSize = 13.sp) }
        if (image != null) {
            Image(
                bitmap = image, contentDescription = "Similar found item photo",
                modifier = Modifier.fillMaxWidth().aspectRatio(1.5f)
                    .clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Crop
            )
        } else {
            MissingPhotoPlaceholder(
                Modifier.fillMaxWidth().aspectRatio(1.5f).clip(RoundedCornerShape(8.dp))
            )
        }
        Text(report.itemName, color = SimilarText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Card(
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SimilarDetailField("Location", report.location)
                SimilarDetailField("Date found", report.happenedOn)
                SimilarDetailField("Description", report.description.ifBlank { "No description" })
            }
        }
        val isAdmin = com.example.campussystem.Data.RegisteredAccountRepository.isAdmin()
        if (!isAdmin) {
            DisplayOnlyAction(if (statusInfo.isReserved) "Save item (Unavailable - Reserved)" else "Save item")

            if (statusInfo.isReserved) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = statusInfo.containerColor,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        statusInfo.detailBannerText,
                        color = statusInfo.contentColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            Button(
                onClick = {
                    if (statusInfo.canBook) {
                        selectedDate = getInitialAvailableDate().toString()
                        android.util.Log.d("ScheduleDebug", "Selected date before opening: $selectedDate")
                        showScheduleDialog = true
                    }
                },
                enabled = statusInfo.canBook,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SimilarBlue,
                    disabledContainerColor = Color(0xFFD6DDEA),
                    disabledContentColor = Color(0xFF8B95A5)
                )
            ) {
                Text(
                    statusInfo.buttonLabel,
                    fontSize = 16.sp
                )
            }
        }
    }

    if (showScheduleDialog) {
        val klZone = ZoneId.of("Asia/Kuala_Lumpur")
        val todayKl = LocalDate.now(klZone)
        val tomorrowKl = todayKl.plusDays(1)
        val nowKl = LocalTime.now(klZone)
        val isToday = selectedDate == todayKl.toString()

        var scheduleError by rememberSaveable(report.id) { mutableStateOf<String?>(null) }
        var availabilityError by rememberSaveable(selectedDate) { mutableStateOf<String?>(null) }
        var slotAvailability by remember { mutableStateOf<List<com.example.campussystem.Data.TimeSlotAvailability>>(emptyList()) }
        var showDatePicker by remember { mutableStateOf(false) }

        val configuration = LocalConfiguration.current
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        LaunchedEffect(selectedDate) {
            availabilityError = null
            slotAvailability = emptyList()
            runCatching {
                vm.getSlotAvailability(selectedDate)
            }.onSuccess {
                slotAvailability = it
            }.onFailure { e ->
                availabilityError = e.message ?: "Failed to load slot availability."
            }
        }

        val initialMillis = runCatching {
            LocalDate.parse(selectedDate).atStartOfDay(klZone).toInstant().toEpochMilli()
        }.getOrNull() ?: tomorrowKl.atStartOfDay(klZone).toInstant().toEpochMilli()

        val datePickerState = key(selectedDate) {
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
                            selectedDate = chosen.toString()
                            scheduleError = null
                        }
                        showDatePicker = false
                    }) {
                        Text("OK", color = SimilarBlue)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDatePicker = false }) {
                        Text("Cancel", color = SimilarText)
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
            if (validSlots.any { it.time == selectedTime }) {
                // keep selectedTime
            } else if (validSlots.isNotEmpty()) {
                selectedTime = validSlots.first().time
            }
        }

        AlertDialog(
            onDismissRequest = { showScheduleDialog = false },
            title = { Text("Schedule Collection") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (isLandscape) Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()) else Modifier),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Item: ${report.itemName}")
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Date: $selectedDate")
                    }
                    if (scheduleError != null) {
                        Text(scheduleError!!, color = Color(0xFFB42318), fontSize = 13.sp)
                    }
                    if (availabilityError != null) {
                        Text(availabilityError!!, color = Color(0xFFB42318), fontSize = 13.sp)
                    }
                    Text("Select Time Slot:", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    if (slotAvailability.isEmpty() && availabilityError == null) {
                        Box(modifier = Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = SimilarBlue)
                        }
                    } else if (availabilityError != null) {
                        Box(modifier = Modifier.fillMaxWidth().height(60.dp), contentAlignment = Alignment.Center) {
                            Text("Unable to load slots.", color = Color.Gray, fontSize = 14.sp)
                        }
                    } else {
                        val rows = slotAvailability.chunked(2)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rows.forEach { rowSlots ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowSlots.forEach { slot ->
                                        val slotStart = getSlotStartTime(slot.time)
                                        val isStarted = isToday && !nowKl.isBefore(slotStart)
                                        val isFullyBooked = !slot.available || slot.bookedCount >= 3
                                        val isSelectable = !isStarted && !isFullyBooked
                                        val selected = selectedTime == slot.time
                                        OutlinedButton(
                                            onClick = { if (isSelectable) selectedTime = slot.time },
                                            enabled = isSelectable,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(68.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                containerColor = if (selected) SimilarBlue else if (!isSelectable) Color(0xFFF2F4F7) else Color.White,
                                                contentColor = if (selected) Color.White else if (isSelectable) SimilarText else Color.Gray,
                                                disabledContainerColor = Color(0xFFF2F4F7),
                                                disabledContentColor = Color(0xFF98A2B3)
                                            ),
                                            border = BorderStroke(
                                                1.dp,
                                                if (selected) SimilarBlue else if (isSelectable) Color(0xFFBFC8D8) else Color(0xFFE4E7EC)
                                            ),
                                            contentPadding = PaddingValues(6.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxSize(),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    formatSlotTime(slot.time),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (selected) Color.White else if (isSelectable) SimilarText else Color(0xFF98A2B3),
                                                    maxLines = 1
                                                )
                                                Spacer(modifier = Modifier.height(3.dp))
                                                val countText = if (isFullyBooked) "Fully Booked" else "${slot.bookedCount}/3 Booked"
                                                Text(
                                                    countText,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (selected) Color.White.copy(alpha = 0.9f) else if (isFullyBooked) Color(0xFFB42318) else Color(0xFF167347),
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                    if (rowSlots.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val chosenDate = LocalDate.parse(selectedDate)
                    val chosenTime = LocalTime.parse(selectedTime, timeFormatter)
                    val chosenDateTime = LocalDateTime.of(chosenDate, chosenTime)
                    val nowKlDateTime = LocalDateTime.now(klZone)
                    if (!chosenDateTime.isAfter(nowKlDateTime)) {
                        scheduleError = "Collection date and time must be after the current date and time."
                        return@TextButton
                    }
                    scheduleError = null
                    scope.launch {
                        try {
                            com.example.campussystem.Data.ItemReportRepository.scheduleAppointment(
                                report.id, report.itemName, report.location, selectedDate, selectedTime
                            )
                            vm.refresh()
                            showScheduleDialog = false
                        } catch (e: Exception) {
                            scheduleError = e.message ?: "Failed to schedule appointment."
                        }
                    }
                }) {
                    Text("Confirm Appointment", color = SimilarBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { showScheduleDialog = false }) {
                    Text("Cancel", color = SimilarText)
                }
            }
        )
    }
}

@Composable
private fun SimilarDetailField(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = SimilarText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = SimilarText, fontSize = 14.sp)
    }
}

@Composable
private fun DisplayOnlyAction(label: String) {
    Surface(
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(10.dp), color = Color.White,
        border = BorderStroke(1.dp, SimilarBlue)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, color = SimilarBlue, fontSize = 16.sp)
        }
    }
}


