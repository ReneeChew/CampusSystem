package com.example.campussystem.Screen

import android.graphics.BitmapFactory
import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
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

private val ItemBackground = Color(0xFFE8EEFA)
private val ItemText = Color(0xFF17233A)
private val ItemBlue = Color(0xFF2878BB)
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
    BackHandler(enabled = state.page != "list", onBack = returnFromPage)
    Box(Modifier.fillMaxSize()) {
        when (state.page) {
            "form" -> ItemForm(state, auth, vm, returnFromPage)
            "detail" -> ItemDetail(state, auth, vm, onBack)
        "matchDetail" -> state.selected?.let {
            SimilarItemDetailScreen(it, vm::showNotificationsList)
        }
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
    val visible = state.reports.filter { report ->
        report.kind.equals(filter, ignoreCase = true)
    }

    Box(modifier = Modifier.fillMaxSize().background(ItemBackground)
        .statusBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (auth.isAdmin) "Items" else "Item reports",
            fontSize = 30.sp, fontWeight = FontWeight.Bold, color = ItemText,
            modifier = Modifier.height(36.dp).wrapContentHeight(Alignment.CenterVertically))
        Feedback(state, vm)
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
            ReportCard(
                report = report,
                photo = state.reportPhotos[report.id],
                photoLoading = report.hasPhoto && report.id !in state.photoLoadFinishedIds &&
                    report.id !in state.reportPhotos,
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
                val isLost = report.kind == "lost"
                Surface(color = if (isLost) Color(0xFFFDE9E7) else Color(0xFFE1F3EA),
                    shape = RoundedCornerShape(12.dp)) {
                    Text(if (isLost) "Lost" else "Found",
                        color = if (isLost) ItemError else Color(0xFF167347),
                        fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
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
    val nameError = if (showFieldErrors && name.isBlank()) "Item required" else null
    val categoryError = if (showFieldErrors && category.isBlank()) "Category required" else null
    val locationError = if (showFieldErrors && location.isBlank()) "Location required" else null
    val parsedDate = runCatching { LocalDate.parse(date.trim()) }.getOrNull()
    val dateError = when {
        !showFieldErrors -> null
        date.isBlank() -> "Date required"
        parsedDate == null || parsedDate.isAfter(LocalDate.now()) -> "Choose a valid date"
        else -> null
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            runCatching { withContext(Dispatchers.IO) { uriToJpeg(context, uri) } }
                .onSuccess { vm.setDraftPhoto(it); localError = null }
                .onFailure { localError = it.message ?: "Could not open photo." }
        }
    }

    val formTitle = if (kind == "lost") "Report Lost Item" else "Report Found Item"
    val preview = remember(previewPhoto) {
        previewPhoto?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }
    val openDatePicker = {
        val initial = runCatching { LocalDate.parse(date) }.getOrNull() ?: LocalDate.now()
        DatePickerDialog(
            context,
            { _, year, month, day ->
                date = LocalDate.of(year, month + 1, day).toString()
                localError = null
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
        FormField("Item name", name, { name = it; localError = null }, error = nameError)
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
                            localError = null
                        })
                    }
                }
            }
        }
        FormField("Location", location, { location = it; localError = null }, error = locationError)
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
            { description = it; localError = null }, singleLine = false)
        Feedback(state, vm)
        localError?.let { Text(it, color = ItemError, fontSize = 12.sp) }
        Button(
            onClick = {
                showFieldErrors = true
                localError = if (photo != null && photo!!.size > 5 * 1024 * 1024)
                    "Photo must be 5 MB or smaller." else null
                if (name.isNotBlank() && category.isNotBlank() && location.isNotBlank() &&
                    parsedDate != null && !parsedDate.isAfter(LocalDate.now()) && localError == null
                ) vm.saveReport(
                    kind, name.trim(), category.trim(), location.trim(),
                    date.trim(), description.trim(), photo
                )
            },
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ItemBlue,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(10.dp)
        ) { Text(if (state.busy) "Saving..." else if (editing == null) "Submit report" else "Save changes",
            fontSize = 16.sp) }
        }
    }
}

@Composable
private fun FormField(
    label: String, value: String, onChange: (String) -> Unit,
    singleLine: Boolean = true, error: String? = null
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
                    .onFocusChanged { focused = it.isFocused }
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
    var confirmDelete by remember(report.id) { mutableStateOf(false) }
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
        if (report.ownerId == auth.userId || auth.isAdmin) {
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
