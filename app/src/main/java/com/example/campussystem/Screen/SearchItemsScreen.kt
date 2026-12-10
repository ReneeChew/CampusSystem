package com.example.campussystem.Screen

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campussystem.Data.ItemReport
import com.example.campussystem.ViewModel.ItemReportUiState
import com.example.campussystem.ViewModel.ItemReportViewModel

private val SearchText = Color(0xFF17233A)
private val SearchBlue = Color(0xFF2878BB)
private val SearchBackground = Color(0xFFE8EEFA)
private val SearchError = Color(0xFFB42318)

@Composable
fun SearchItemsScreen(state: ItemReportUiState, vm: ItemReportViewModel) {
    LaunchedEffect(Unit) {
        vm.refresh()
    }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("All") }

    var saveDialogReportId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteConfirmReportId by rememberSaveable { mutableStateOf<String?>(null) }
    var saveNoteInput by rememberSaveable(saveDialogReportId) {
        mutableStateOf(saveDialogReportId?.let { id -> state.savedItems.find { it.id == id }?.note }.orEmpty())
    }

    val categories = listOf("All", "Electronics", "ID card", "Wallet", "Keys", "Books & stationery", "Clothing & accessories", "Other")

    val results = state.reports.filter { report ->
        val isFound = report.kind.equals("found", ignoreCase = true)
        val matchesQuery = query.isBlank() ||
            report.itemName.contains(query, ignoreCase = true) ||
            report.location.contains(query, ignoreCase = true) ||
            report.description.contains(query, ignoreCase = true) ||
            report.category.contains(query, ignoreCase = true)

        val matchesCategory = selectedCategory == "All" ||
            report.category.equals(selectedCategory, ignoreCase = true)

        isFound && !isCollectedItemStatus(report.status) && matchesQuery && matchesCategory
    }

    Box(modifier = Modifier.fillMaxSize().background(SearchBackground)
        .statusBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Search Found Items", color = SearchText, fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth().height(36.dp)
                    .wrapContentHeight(Alignment.CenterVertically))

            state.error?.let {
                Text(it, color = SearchError, fontSize = 13.sp)
            }

            // Search Input Bar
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
                        if (query.isEmpty()) {
                            Text("Search by keyword, location...", color = Color(0xFF98A2B3), fontSize = 16.sp)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(color = SearchText, fontSize = 16.sp),
                            cursorBrush = SolidColor(SearchBlue),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Category Filter Row
            Text("Categories", color = SearchText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { cat ->
                    val selected = selectedCategory == cat
                    Surface(
                        modifier = Modifier.clickable { selectedCategory = cat },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) SearchBlue else Color.White,
                        border = BorderStroke(1.dp, if (selected) SearchBlue else Color(0xFFD6DDEA))
                    ) {
                        Text(
                            cat,
                            color = if (selected) Color.White else SearchText,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            if (results.isEmpty()) {
                Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                    Text("No matching found items", color = Color.Gray, fontSize = 16.sp)
                }
            } else {
                results.forEach { report ->
                    val isSaved = state.savedItems.any { it.id == report.id }
                    val statusInfo = getItemStatusInfo(
                        reportKind = report.kind,
                        reportStatus = report.status,
                        reportId = report.id,
                        bookingUserId = report.bookingUserId,
                        appointments = state.appointments,
                        currentUserId = state.currentUserId
                    )
                    SearchResultCard(
                        report = report,
                        photo = state.reportPhotos[report.id],
                        photoLoading = report.hasPhoto && report.id !in state.photoLoadFinishedIds &&
                            report.id !in state.reportPhotos,
                        isSaved = isSaved,
                        statusInfo = statusInfo,
                        onToggleSave = {
                            if (!statusInfo.canBook && !isSaved) {
                                // Prevent adding reserved items to watchlist
                            } else if (isSaved) {
                                deleteConfirmReportId = report.id
                            } else {
                                saveDialogReportId = report.id
                            }
                        },
                        onClick = { vm.openReport(report.id) }
                    )
                }
            }
        }
        if (state.busy && state.reports.isEmpty()) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = SearchBlue)
        }
    }

    if (saveDialogReportId != null) {
        val targetReport = state.reports.find { it.id == saveDialogReportId }
        val targetStatusInfo = targetReport?.let {
            getItemStatusInfo(
                reportKind = it.kind,
                reportStatus = it.status,
                reportId = it.id,
                bookingUserId = it.bookingUserId,
                appointments = state.appointments,
                currentUserId = state.currentUserId
            )
        }
        val cannotAdd = targetStatusInfo != null && !targetStatusInfo.canBook
        AlertDialog(
            onDismissRequest = { saveDialogReportId = null },
            title = { Text("Add to Watchlist") },
            text = {
                if (cannotAdd) {
                    Text("This item is ${targetStatusInfo?.label?.lowercase()} and cannot be added to your watchlist.", color = SearchError)
                } else {
                    OutlinedTextField(
                        value = saveNoteInput,
                        onValueChange = { saveNoteInput = it },
                        label = { Text("Note (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SearchBlue,
                            focusedLabelColor = SearchBlue,
                            cursorColor = SearchBlue
                        )
                    )
                }
            },
            confirmButton = {
                if (!cannotAdd) {
                    TextButton(onClick = {
                        targetReport?.let { vm.saveItemToWatchlist(it, saveNoteInput.trim()) }
                        saveDialogReportId = null
                    }) {
                        Text("Save", color = SearchBlue)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { saveDialogReportId = null }) {
                    Text("Cancel", color = SearchText)
                }
            }
        )
    }

    if (deleteConfirmReportId != null) {
        AlertDialog(
            onDismissRequest = { deleteConfirmReportId = null },
            title = { Text("Remove from Watchlist?") },
            text = { Text("This item will be removed from your saved watchlist.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteConfirmReportId?.let { vm.removeFromSaved(it) }
                    deleteConfirmReportId = null
                }) {
                    Text("Remove", color = SearchError)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmReportId = null }) {
                    Text("Cancel", color = SearchText)
                }
            }
        )
    }
}

@Composable
fun SearchResultCard(
    report: ItemReport, photo: ByteArray?, photoLoading: Boolean,
    isSaved: Boolean = false, statusInfo: ItemStatusInfo, onToggleSave: (() -> Unit)? = null,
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
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(modifier = Modifier.size(54.dp), color = Color(0xFFE0E4EC),
                    shape = RoundedCornerShape(8.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        when {
                            image != null -> Image(image, contentDescription = "Item photo",
                                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            photoLoading -> CircularProgressIndicator(
                                modifier = Modifier.size(24.dp), color = SearchBlue, strokeWidth = 2.dp)
                            else -> MissingPhotoPlaceholder(Modifier.fillMaxSize())
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(report.itemName, color = SearchText, fontSize = 16.sp,
                        fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(report.location, color = Color.Gray, fontSize = 14.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(report.category, color = SearchBlue, fontSize = 12.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (onToggleSave != null) {
                    IconButton(onClick = onToggleSave, enabled = statusInfo.canBook || isSaved) {
                        Icon(
                            if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = "Save to watchlist",
                            tint = if (!statusInfo.canBook && !isSaved) Color.LightGray else if (isSaved) SearchBlue else Color.Gray
                        )
                    }
                }
            }
            if (report.kind.equals("found", ignoreCase = true)) {
                ItemStatusBadge(statusInfo = statusInfo, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
