package com.example.campussystem.Screen

import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.app.DatePickerDialog as AndroidDatePickerDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.SelectableDates
import androidx.compose.ui.platform.LocalConfiguration
import java.time.Instant
import java.util.Calendar
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Search
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campussystem.Data.ItemReport
import com.example.campussystem.ViewModel.AuthUiState
import com.example.campussystem.ViewModel.ItemReportUiState
import com.example.campussystem.ViewModel.ItemReportViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneOffset

private val ItemBackground = Color(0xFFE8EEFA)
private val ItemText = Color(0xFF17233A)
private val ItemBlue = Color(0xFF2878BB)
private val ItemGreen = Color(0xFF4CAF50)
private val ItemError = Color(0xFFB42318)
private val ItemCategories = listOf(
    "Electronics", "ID card", "Wallet", "Keys", "Books & stationery",
    "Clothing & accessories", "Other"
)

@Composable
fun ItemReportScreen(
    state: ItemReportUiState,
    auth: AuthUiState,
    vm: ItemReportViewModel,
    onBack: () -> Unit = vm::showList
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarScope = rememberCoroutineScope()
    LaunchedEffect(state.message) {
        if (state.message in setOf("Report submitted successfully.",
                "Report updated successfully.", "Report deleted.")) {
            val notice = state.message ?: return@LaunchedEffect
            vm.clearFeedback()
            snackbarScope.launch {
                snackbarHostState.showSnackbar(
                    message = notice,
                    duration = SnackbarDuration.Short
                )
            }
        }
    }
    val returnFromPage = if (state.page == "form" && state.selected != null) {
        vm::showSelectedDetail
    } else onBack
    val detailBackCallback = if (state.fromNotifications) {
        vm::showNotificationsList
    } else {
        onBack
    }
    BackHandler(enabled = state.page != "list", onBack = returnFromPage)
    Box(Modifier.fillMaxSize()) {
        when (state.page) {
            "form" -> ItemForm(state, auth, vm, returnFromPage)
            "detail" -> ItemDetail(state, auth, vm, detailBackCallback)
            "notifications" -> MatchNotifications(state, vm, onBack)
            else -> ItemList(state, auth, vm)
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)
        ) { data ->
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                color = ItemText, shape = RoundedCornerShape(10.dp), shadowElevation = 4.dp
            ) {
                Text(data.visuals.message, color = Color.White, fontSize = 15.sp,
                    modifier = Modifier.padding(14.dp))
            }
        }
    }
}

@Composable
private fun Page(title: String, onBack: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().background(ItemBackground)
            .statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (onBack != null) {
            BackPageHeader(title, onBack)
        } else {
            Text(title, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = ItemText,
                modifier = Modifier.height(36.dp).wrapContentHeight(Alignment.CenterVertically))
        }
        content()
    }
}

@Composable
private fun Feedback(state: ItemReportUiState, vm: ItemReportViewModel) {
    state.error?.let { Text(it, color = ItemError, fontSize = 13.sp) }
}

@Composable
private fun ItemList(state: ItemReportUiState, auth: AuthUiState, vm: ItemReportViewModel) {
    val filter = state.listFilter
    var searchQuery by rememberSaveable(filter) { mutableStateOf("") }

    val visible = state.reports.filter { report ->
        val matchesKind = report.kind.equals(filter, ignoreCase = true)
        val matchesQuery = searchQuery.isBlank() ||
            report.itemName.contains(searchQuery, ignoreCase = true) ||
            report.location.contains(searchQuery, ignoreCase = true) ||
            report.category.contains(searchQuery, ignoreCase = true) ||
            report.description.contains(searchQuery, ignoreCase = true)
        matchesKind && matchesQuery
    }

    Box(modifier = Modifier.fillMaxSize().background(ItemBackground)
        .statusBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (auth.isAdmin) "Items" else "Item reports",
            fontSize = 30.sp, fontWeight = FontWeight.Bold, color = ItemText,
            modifier = Modifier.height(36.dp).wrapContentHeight(Alignment.CenterVertically))
        Feedback(state, vm)
        
        // Search Input Bar for Admin / Item Screen
        Surface(
            modifier = Modifier.fillMaxWidth().height(48.dp),
            color = Color.White, shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, Color(0xFFD6DDEA))
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Search, contentDescription = "Search", tint = Color.Gray)
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchQuery.isEmpty()) {
                        Text(if (auth.isAdmin) "Search items..." else "Search reports...", color = Color(0xFF98A2B3), fontSize = 16.sp)
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = ItemText, fontSize = 16.sp),
                        cursorBrush = SolidColor(ItemBlue),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Button(
            onClick = { vm.newReport(if (auth.isAdmin) "found" else "lost") },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ItemBlue, contentColor = Color.White)
        ) {
            Text(if (auth.isAdmin) "Report found item" else "Report lost item", fontSize = 16.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Lost", "Found").forEach { option ->
                val selected = filter == option
                OutlinedButton(
                    onClick = { vm.setListFilter(option) },
                    modifier = Modifier.width(92.dp).height(40.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ItemBlue),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (selected) ItemBlue else Color.White,
                        contentColor = if (selected) Color.White else ItemBlue
                    )
                ) { Text(option, fontSize = 16.sp) }
            }
        }

        visible.forEach { report ->
            val statusInfo = getItemStatusInfo(
                reportKind = report.kind,
                reportStatus = report.status,
                reportId = report.id,
                bookingUserId = report.bookingUserId,
                appointments = state.appointments,
                currentUserId = auth.userId
            )
            ReportCard(
                report = report,
                photo = state.reportPhotos[report.id],
                photoLoading = report.hasPhoto && report.id !in state.photoLoadFinishedIds &&
                    report.id !in state.reportPhotos,
                statusInfo = statusInfo,
                auth = auth,
                onClick = { vm.openReport(report.id) }
            )
        }
    }
    if (state.busy && state.reports.isEmpty()) {
        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = ItemBlue)
    } else if (!state.busy && visible.isEmpty()) {
        Text("No reports yet", modifier = Modifier.align(Alignment.Center),
            color = Color.Gray, fontSize = 16.sp)
    }
    }
}

@Composable
private fun ReportCard(
    report: ItemReport, photo: ByteArray?, photoLoading: Boolean,
    statusInfo: ItemStatusInfo? = null,
    auth: AuthUiState,
    onClick: () -> Unit
) {
    val image = remember(photo) {
        photo?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(modifier = Modifier.size(54.dp), color = Color(0xFFE0E4EC),
                    shape = RoundedCornerShape(8.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        when {
                            image != null -> Image(image, contentDescription = "Item photo",
                                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            photoLoading -> CircularProgressIndicator(
                                modifier = Modifier.size(24.dp), color = ItemBlue, strokeWidth = 2.dp)
                            else -> MissingPhotoPlaceholder(Modifier.fillMaxSize())
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(report.itemName, color = ItemText, fontSize = 16.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(report.location, color = Color.Gray, fontSize = 14.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val isLost = report.kind.equals("lost", ignoreCase = true)
                Surface(color = if (isLost) Color(0xFFFDE9E7) else Color(0xFFE1F3EA),
                    shape = RoundedCornerShape(12.dp)) {
                    Text(if (isLost) "Lost" else "Found",
                        color = if (isLost) ItemError else Color(0xFF167347),
                        fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
            if (report.kind.equals("found", ignoreCase = true) && statusInfo?.isReserved == true) {
                Surface(
                    color = statusInfo.containerColor,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        statusInfo.detailBannerText,
                        color = statusInfo.contentColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ItemForm(
    state: ItemReportUiState, auth: AuthUiState, vm: ItemReportViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val editing = state.selected
    val kind = editing?.kind ?: if (auth.isAdmin) "found" else "lost"
    var name by rememberSaveable(editing?.id, state.page) { mutableStateOf(editing?.itemName.orEmpty()) }
    var category by rememberSaveable(editing?.id, state.page) { mutableStateOf(editing?.category.orEmpty()) }
    var location by rememberSaveable(editing?.id, state.page) { mutableStateOf(editing?.location.orEmpty()) }
    var date by rememberSaveable(editing?.id, state.page) {
        mutableStateOf(editing?.happenedOn.orEmpty())
    }
    var description by rememberSaveable(editing?.id, state.page) {
        mutableStateOf(editing?.description.orEmpty())
    }
    val photo = state.draftPhoto
    val previewPhoto = photo ?: editing?.photo
    var localError by rememberSaveable(editing?.id, state.page) { mutableStateOf<String?>(null) }
    var showFieldErrors by rememberSaveable(editing?.id, state.page) { mutableStateOf(false) }
    var categoryExpanded by remember { mutableStateOf(false) }

    fun clearFormError() {
        localError = null
        vm.clearFeedback()
    }

    LaunchedEffect(state.error) {
        state.error?.let { error ->
            localError = if (error.contains("invalid input syntax for type date", ignoreCase = true)) {
                "Please select a valid date."
            } else error
        }
    }

    fun validateText(input: String, label: String): String? {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return "$label required"
        val letterCount = trimmed.count { it.isLetter() }
        val hasWord = Regex("[a-zA-Z]{2,}").containsMatchIn(trimmed)
        if (!hasWord || letterCount < 2) return "Enter valid $label"
        val consecutiveConsonants = Regex("(?i)[bcdfghjklmnpqrstvwxyz]{5,}")
        if (consecutiveConsonants.containsMatchIn(trimmed)) return "Enter valid $label"
        return null
    }

    val nameValidationError = validateText(name, "Item name")
    val categoryValidationError = if (category.isBlank()) "Category required" else null
    val locationValidationError = validateText(location, "Location")
    val descriptionValidationError = if (description.isNotBlank()) {
        val trimmed = description.trim()
        val letterCount = trimmed.count { it.isLetter() }
        val hasWord = Regex("[a-zA-Z]{2,}").containsMatchIn(trimmed)
        val consecutiveConsonants = Regex("(?i)[bcdfghjklmnpqrstvwxyz]{5,}")
        when {
            !hasWord || letterCount < 2 -> "At least 2 letters"
            consecutiveConsonants.containsMatchIn(trimmed) -> "Check description"
            else -> null
        }
    } else null
    val parsedDate = runCatching { LocalDate.parse(date.trim()) }.getOrNull()
    val dateValidationError = when {
        date.isBlank() -> "Date required"
        parsedDate == null || parsedDate.isAfter(LocalDate.now()) -> "Choose a valid date"
        else -> null
    }
    val nameError = nameValidationError.takeIf { showFieldErrors }
    val categoryError = categoryValidationError.takeIf { showFieldErrors }
    val locationError = locationValidationError.takeIf { showFieldErrors }
    val descriptionError = descriptionValidationError.takeIf { showFieldErrors }
    val dateError = dateValidationError.takeIf { showFieldErrors }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            runCatching { withContext(Dispatchers.IO) { uriToJpeg(context, uri) } }
                .onSuccess { vm.setDraftPhoto(it); clearFormError() }
                .onFailure { localError = it.message ?: "Could not open photo." }
        }
    }

    val formTitle = if (kind == "lost") "Report Lost Item" else "Report Found Item"
    val preview = remember(previewPhoto) {
        previewPhoto?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }
    val openDatePicker = {
        val initial = runCatching { LocalDate.parse(date) }.getOrNull() ?: LocalDate.now()
        AndroidDatePickerDialog(
            context,
            { _, year, month, day ->
                date = LocalDate.of(year, month + 1, day).toString()
                clearFormError()
            },
            initial.year, initial.monthValue - 1, initial.dayOfMonth
        ).apply {
            datePicker.maxDate = System.currentTimeMillis()
        }.show()
    }

    Column(
        modifier = Modifier.fillMaxSize().background(ItemBackground)
            .statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BackPageHeader(formTitle, onBack)
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier.width(240.dp).height(160.dp)
                    .background(Color(0xFFE0E4EC), RoundedCornerShape(4.dp))
                    .clickable {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                contentAlignment = Alignment.Center
            ) {
                if (preview != null) Image(preview, "Selected item photo", Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop)
                else Text("Add photo", color = Color(0xFF63758F), fontSize = 18.sp)
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
        FormField("Item name", name, { name = it; clearFormError() }, error = nameError)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            FieldLabel("Category", categoryError)
            Box {
                Row(
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                        .border(1.dp, if (categoryError != null) ItemError else Color(0xFFBFC8D8),
                            RoundedCornerShape(6.dp))
                        .background(Color.White, RoundedCornerShape(6.dp))
                        .clickable { categoryExpanded = true }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(category.ifEmpty { "Select category" },
                        color = if (category.isEmpty()) Color.Gray else ItemText)
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = "Choose category")
                }
                DropdownMenu(expanded = categoryExpanded, onDismissRequest = { categoryExpanded = false }) {
                    ItemCategories.forEach { option ->
                        DropdownMenuItem(text = { Text(option) }, onClick = {
                            category = option
                            categoryExpanded = false
                            clearFormError()
                        })
                    }
                }
            }
        }
        FormField("Location", location, { location = it; clearFormError() }, error = locationError)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            FieldLabel(if (kind == "lost") "Date lost" else "Date found", dateError)
            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp)
                    .border(1.dp, if (dateError != null) ItemError else Color(0xFFBFC8D8),
                        RoundedCornerShape(6.dp))
                    .background(Color.White, RoundedCornerShape(6.dp))
                    .clickable { openDatePicker() }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(date.ifEmpty { "Select date" }, color = if (date.isEmpty()) Color.Gray else ItemText)
                Icon(Icons.Filled.CalendarMonth, contentDescription = "Open calendar")
            }
        }
        FormField("Description (optional)", description,
            { description = it; clearFormError() }, singleLine = false, error = descriptionError,
            placeholder = "Leave blank or enter a description with at least two letters.")
        localError?.let { Text(it, color = ItemError, fontSize = 12.sp) }
        Button(
            onClick = {
                showFieldErrors = true
                vm.clearFeedback()
                localError = if (photo != null && photo!!.size > 5 * 1024 * 1024)
                    "Photo must be 5 MB or smaller." else null
                if (nameValidationError == null && categoryValidationError == null &&
                    locationValidationError == null && descriptionValidationError == null &&
                    dateValidationError == null && localError == null
                ) vm.saveReport(
                    kind, name.trim(), category.trim(), location.trim(),
                    date.trim(), description.trim(), photo
                )
            },
            enabled = !state.savingReport,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ItemBlue,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(10.dp)
        ) { Text(if (state.savingReport) "Saving..." else if (editing == null) "Submit report" else "Save changes",
            fontSize = 16.sp) }
        }
    }
}

@Composable
private fun FormField(
    label: String, value: String, onChange: (String) -> Unit,
    singleLine: Boolean = true, error: String? = null, placeholder: String? = null
) {
    var focused by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        FieldLabel(label, error)
        Box(
            modifier = Modifier.fillMaxWidth().height(if (singleLine) 48.dp else 100.dp)
                .border(1.dp, when {
                    error != null -> ItemError
                    focused -> ItemBlue
                    else -> Color(0xFFBFC8D8)
                }, RoundedCornerShape(6.dp))
                .background(Color.White, RoundedCornerShape(6.dp))
                .padding(horizontal = 12.dp, vertical = if (singleLine) 0.dp else 12.dp),
            contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
        ) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = singleLine,
                textStyle = TextStyle(color = ItemText, fontSize = 16.sp),
                cursorBrush = SolidColor(ItemBlue),
                modifier = (if (singleLine) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
                    .onFocusChanged { focused = it.isFocused },
                decorationBox = { innerTextField ->
                    Box {
                        if (value.isEmpty() && placeholder != null) {
                            Text(placeholder, color = Color(0xFF98A2B3), fontSize = 14.sp)
                        }
                        innerTextField()
                    }
                }
            )
        }
    }
}

@Composable
private fun FieldLabel(label: String, error: String?) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = ItemText, fontSize = 12.sp)
        if (error != null) Text(error, color = ItemError, fontSize = 12.sp)
    }
}

@Composable
private fun ItemDetail(
    state: ItemReportUiState, auth: AuthUiState, vm: ItemReportViewModel,
    onBack: () -> Unit
) {
    val report = state.selected ?: return
    val isReserved = report.status.equals("reserved", ignoreCase = true) || state.appointments.any {
        it.reportId == report.id && (it.status == "Scheduled" || it.status == "Rescheduled")
    }
    var confirmDelete by rememberSaveable(report.id) { mutableStateOf(false) }
    val isSaved = state.savedItems.any { it.id == report.id }
    var showSaveDialog by rememberSaveable(report.id) { mutableStateOf(false) }
    var showScheduleDialog by rememberSaveable(report.id) { mutableStateOf(false) }
    var selectedDate by rememberSaveable(report.id) { mutableStateOf(getInitialAvailableDate().toString()) }
    var selectedTime by rememberSaveable(report.id) { mutableStateOf("10:00 AM") }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(report.id) {
        if (report.kind.equals("found", ignoreCase = true)) {
            vm.recordRecentlyViewed(context, auth.userId ?: state.currentUserId, report.id)
        }
    }

    LaunchedEffect(showScheduleDialog) {
        if (showScheduleDialog) {
            selectedDate = getInitialAvailableDate().toString()
        }
    }
    var detailNote by rememberSaveable(report.id, showSaveDialog) {
        mutableStateOf(state.savedItems.find { it.id == report.id }?.note.orEmpty())
    }
    val image = remember(report.photo) {
        report.photo?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }
    Page("Item Details", onBack) {
        state.error?.let { Text(it, color = ItemError, fontSize = 13.sp) }
        if (image != null) Image(
            bitmap = image, contentDescription = "Item photo",
            modifier = Modifier.fillMaxWidth().aspectRatio(1.5f).clip(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Crop
        ) else MissingPhotoPlaceholder(
            Modifier.fillMaxWidth().aspectRatio(1.5f).clip(RoundedCornerShape(8.dp))
        )
        FlowRow(modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(report.itemName, color = ItemText, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Text("${report.kind.replaceFirstChar { it.uppercase() }} · ${report.category}",
                color = ItemText, fontSize = 14.sp)
        }
        Card(
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DetailField("Location", report.location)
                DetailField(if (report.kind == "lost") "Date lost" else "Date found", report.happenedOn)
                DetailField("Description", report.description.ifBlank { "No description." })
            }
        }

        if (auth.isAdmin && report.kind.equals("lost", ignoreCase = true)) {
            Card(
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Submitted By", color = ItemText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    DetailField("User Name", report.ownerName.ifBlank { "Unknown" })
                    DetailField("Email", report.ownerEmail.ifBlank { "No email" })
                }
            }
        }

        val statusInfo = getItemStatusInfo(
            reportKind = report.kind,
            reportStatus = report.status,
            reportId = report.id,
            bookingUserId = report.bookingUserId,
            appointments = state.appointments,
            currentUserId = auth.userId
        )

        if (report.kind.equals("found", ignoreCase = true) && !auth.isAdmin) {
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
                        showScheduleDialog = true
                    }
                },
                enabled = statusInfo.canBook,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ItemBlue,
                    disabledContainerColor = Color(0xFFD6DDEA),
                    disabledContentColor = Color(0xFF8B95A5)
                )
            ) {
                Text(
                    statusInfo.buttonLabel,
                    fontSize = 16.sp
                )
            }

            if (isSaved) {
                Button(
                    onClick = { showSaveDialog = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ItemGreen
                    )
                ) {
                    Icon(Icons.Filled.Bookmark, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Edit Watchlist Note", fontSize = 16.sp, color = Color.White)
                }
            } else {
                Button(
                    onClick = { if (statusInfo.canBook) showSaveDialog = true },
                    enabled = statusInfo.canBook,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ItemGreen,
                        disabledContainerColor = Color(0xFFD6DDEA),
                        disabledContentColor = Color(0xFF8B95A5)
                    )
                ) {
                    Icon(Icons.Filled.BookmarkBorder, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (statusInfo.isReserved) "Add to Watchlist (Reserved)" else "Add to Watchlist",
                        fontSize = 16.sp
                    )
                }
            }
        }



        val canEditOrDelete = if (report.kind.equals("lost", ignoreCase = true)) {
            // Admin can view all Lost Item details but CANNOT edit or delete Lost Item reports.
            report.ownerId == auth.userId
        } else {
            report.ownerId == auth.userId || auth.isAdmin
        }

        if (canEditOrDelete) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = vm::editReport,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ItemBlue)) {
                    Text("Edit", fontSize = 16.sp)
                }
                OutlinedButton(onClick = { confirmDelete = true },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ItemError),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White, contentColor = ItemError)) {
                    Text("Delete", fontSize = 16.sp)
                }
            }
        }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete report?") },
        text = { Text("This report will be removed from the item list.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; vm.deleteReport() }) {
            Text("Delete", color = ItemError)
        } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) {
            Text("Cancel", color = ItemText)
        } }
    )

    if (showSaveDialog) AlertDialog(
        onDismissRequest = { showSaveDialog = false },
        title = { Text(if (isSaved) "Update Watchlist Note" else "Add to Watchlist") },
        text = {
            OutlinedTextField(
                value = detailNote,
                onValueChange = { detailNote = it },
                label = { Text("Note (optional)") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp)
            )
        },
        confirmButton = {
            TextButton(onClick = {
                if (!isReserved || isSaved) {
                    vm.saveItemToWatchlist(report, detailNote.trim())
                }
                showSaveDialog = false
            }) {
                Text("Save", color = ItemBlue)
            }
        },
        dismissButton = {
            Row {
                if (isSaved) {
                    TextButton(onClick = {
                        vm.removeFromSaved(report.id)
                        showSaveDialog = false
                    }) {
                        Text("Remove", color = ItemError)
                    }
                }
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Cancel", color = ItemText)
                }
            }
        }
    )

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
            LocalDate.parse(selectedDate)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        }.getOrNull() ?: tomorrowKl.atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        val datePickerState = key(showDatePicker, selectedDate) {
            rememberDatePickerState(
                initialSelectedDateMillis = initialMillis,
                selectableDates = object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                        val date = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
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
                            val chosen = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            selectedDate = chosen.toString()
                            scheduleError = null
                        }
                        showDatePicker = false
                    }) {
                        Text("OK", color = ItemBlue)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDatePicker = false }) {
                        Text("Cancel", color = ItemText)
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
                        Text(scheduleError!!, color = ItemError, fontSize = 13.sp)
                    }
                    if (availabilityError != null) {
                        Text(availabilityError!!, color = ItemError, fontSize = 13.sp)
                    }
                    Text("Select Time Slot:", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    if (slotAvailability.isEmpty() && availabilityError == null) {
                        Box(modifier = Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = ItemBlue)
                        }
                    } else if (availabilityError != null) {
                        Box(modifier = Modifier.fillMaxWidth().height(60.dp), contentAlignment = Alignment.Center) {
                            Text("Unable to load slots.", color = Color.Gray, fontSize = 14.sp)
                        }
                    } else {
                        AppointmentTimeSlotSelector(
                            slotAvailability = slotAvailability,
                            selectedTime = selectedTime,
                            onTimeSelected = { selectedTime = it },
                            isToday = isToday,
                            nowKl = nowKl,
                            primaryColor = ItemBlue,
                            textColor = ItemText,
                            buttonContentPadding = PaddingValues(start = 12.dp, top = 0.dp, end = 6.dp, bottom = 0.dp)
                        )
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
                    Text("Confirm Appointment", color = ItemBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { showScheduleDialog = false }) {
                    Text("Cancel", color = ItemText)
                }
            }
        )
    }
}

@Composable
private fun DetailField(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = ItemText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = ItemText, fontSize = 14.sp)
    }
}

@Composable
private fun MatchNotifications(state: ItemReportUiState, vm: ItemReportViewModel, onBack: () -> Unit) {
    Page("Matches", onBack) {
        Feedback(state, vm)
        if (state.notifications.isEmpty()) Text("No matches yet", color = ItemText)
        state.notifications.forEach { notice ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { vm.openMatch(notice) },
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        "Possible match: ${notice.lostItemName}",
                        fontWeight = if (notice.isRead) FontWeight.Normal else FontWeight.Bold
                    )
                    Text("Found item: ${notice.foundItemName}")
                    Text("Tap to view the found report", color = ItemBlue, fontSize = 12.sp)
                }
            }
        }
    }
}
