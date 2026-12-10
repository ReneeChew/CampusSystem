package com.example.campussystem.Screen

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campussystem.Data.SavedItem
import com.example.campussystem.ViewModel.ItemReportUiState
import com.example.campussystem.ViewModel.ItemReportViewModel

private val SavedText = Color(0xFF17233A)
private val SavedBlue = Color(0xFF2878BB)
private val SavedBackground = Color(0xFFE8EEFA)
private val SavedError = Color(0xFFB42318)

@Composable
fun SavedItemsScreen(state: ItemReportUiState, vm: ItemReportViewModel) {
    LaunchedEffect(Unit) {
        vm.refresh()
    }
    var editingItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var noteInput by rememberSaveable(editingItemId) {
        mutableStateOf(editingItemId?.let { id -> state.savedItems.find { it.id == id }?.note }.orEmpty())
    }
    val visibleSavedItems = state.savedItems.filterNot { saved ->
        val currentStatus = state.reports.find { it.id == saved.id }?.status ?: saved.status
        isCollectedItemStatus(currentStatus)
    }

    Box(modifier = Modifier.fillMaxSize().background(SavedBackground)
        .statusBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Saved Watchlist", color = SavedText, fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth().height(36.dp)
                    .wrapContentHeight(Alignment.CenterVertically))

            state.error?.let {
                Text(it, color = SavedError, fontSize = 13.sp)
            }

            if (visibleSavedItems.isEmpty()) {
                Box(Modifier.fillMaxWidth().height(250.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Bookmark, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(48.dp))
                        Text("No saved items yet", color = Color.Gray, fontSize = 16.sp)
                        Text("Search items and add them to your watchlist", color = Color.Gray, fontSize = 13.sp)
                    }
                }
            } else {
                visibleSavedItems.forEach { saved ->
                    val statusInfo = getItemStatusInfo(
                        reportKind = saved.kind,
                        reportStatus = saved.status,
                        reportId = saved.id,
                        bookingUserId = saved.bookingUserId,
                        appointments = state.appointments,
                        currentUserId = state.currentUserId
                    )
                    SavedItemCard(
                        saved = saved,
                        photo = state.reportPhotos[saved.id],
                        statusInfo = statusInfo,
                        onEditNote = {
                            editingItemId = saved.id
                        },
                        onDelete = {
                            deletingItemId = saved.id
                        },
                        onClick = { vm.openReport(saved.id) }
                    )
                }
            }
        }
    }

    if (editingItemId != null) {
        AlertDialog(
            onDismissRequest = { editingItemId = null },
            title = { Text("Edit Watchlist Note") },
            text = {
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Note") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SavedBlue,
                        focusedLabelColor = SavedBlue,
                        cursorColor = SavedBlue
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    editingItemId?.let { vm.updateSavedNote(it, noteInput.trim()) }
                    editingItemId = null
                }) {
                    Text("Save", color = SavedBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingItemId = null }) {
                    Text("Cancel", color = SavedText)
                }
            }
        )
    }

    if (deletingItemId != null) {
        AlertDialog(
            onDismissRequest = { deletingItemId = null },
            title = { Text("Remove from Watchlist?") },
            text = { Text("This item will be removed from your saved watchlist.") },
            confirmButton = {
                TextButton(onClick = {
                    deletingItemId?.let { vm.removeFromSaved(it) }
                    deletingItemId = null
                }) {
                    Text("Remove", color = SavedError)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingItemId = null }) {
                    Text("Cancel", color = SavedText)
                }
            }
        )
    }
}

@Composable
private fun SavedItemCard(
    saved: SavedItem, photo: ByteArray?, statusInfo: ItemStatusInfo,
    onEditNote: () -> Unit, onDelete: () -> Unit, onClick: () -> Unit
) {
    val image = remember(photo) {
        photo?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(modifier = Modifier.size(54.dp), color = Color(0xFFE0E4EC),
                    shape = RoundedCornerShape(8.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        when {
                            image != null -> Image(image, contentDescription = "Item photo",
                                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            else -> MissingPhotoPlaceholder(Modifier.fillMaxSize())
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(saved.itemName, color = SavedText, fontSize = 16.sp,
                        fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(saved.location, color = Color.Gray, fontSize = 14.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(saved.category, color = SavedBlue, fontSize = 12.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val isLost = saved.kind == "lost"
                Surface(color = if (isLost) Color(0xFFFDE9E7) else Color(0xFFE1F3EA),
                    shape = RoundedCornerShape(12.dp)) {
                    Text(if (isLost) "Lost" else "Found",
                        color = if (isLost) SavedError else Color(0xFF167347),
                        fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }

            if (saved.note.isNotBlank()) {
                Surface(
                    color = Color(0xFFF0F4FA),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Note: ${saved.note}",
                        color = SavedText,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (statusInfo.isReserved) {
                Surface(
                    color = statusInfo.containerColor,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        statusInfo.detailBannerText,
                        color = statusInfo.contentColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onEditNote) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp), tint = SavedBlue)
                    Spacer(Modifier.width(4.dp))
                    Text("Edit Note", color = SavedBlue, fontSize = 13.sp)
                }
                TextButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = SavedError)
                    Spacer(Modifier.width(4.dp))
                    Text("Remove", color = SavedError, fontSize = 13.sp)
                }
            }
        }
    }
}
