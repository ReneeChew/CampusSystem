package com.example.campussystem.Screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campussystem.Data.CollectionRecord
import com.example.campussystem.ViewModel.CollectionRecordUiState
import com.example.campussystem.ViewModel.CollectionRecordViewModel
import com.example.campussystem.ViewModel.ItemReportViewModel

private val CollectionText = Color(0xFF17233A)
private val CollectionBlue = Color(0xFF2878BB)
private val CollectionSuccess = Color(0xFF167347)
private val CollectionError = Color(0xFFB42318)
private val CollectionMuted = Color(0xFF687386)

private fun validateCollectorName(name: String): String? {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return "Collector name is required."
    if (trimmed.any { it.isDigit() }) return "Collector name cannot contain numbers."
    val validNameRegex = Regex("^[a-zA-Z\\s'-]{2,50}$")
    if (!validNameRegex.matches(trimmed)) return "Collector name can only contain letters, spaces, hyphens or apostrophes."
    return null
}

private fun validateCollectorEmail(email: String): String? {
    val trimmed = email.trim()
    if (trimmed.isEmpty()) return "Collector email is required."
    val emailRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    if (!emailRegex.matches(trimmed)) return "Please enter a valid email address (e.g. student@student.tarc.edu.my)."
    return null
}

private fun validateCollectorPhone(phone: String): String? {
    val trimmed = phone.trim()
    if (trimmed.isEmpty()) return null
    val validPhoneIdRegex = Regex("^[+]?[0-9a-zA-Z\\s-]{6,16}$")
    if (!validPhoneIdRegex.matches(trimmed)) return "Please enter a valid phone number (e.g. 012-3456789) or Student ID."
    return null
}

private fun validateRemarks(notes: String): String? {
    val trimmed = notes.trim()
    if (trimmed.isEmpty()) return null
    val letterCount = trimmed.count { it.isLetter() }
    val hasWord = Regex("[a-zA-Z]{2,}").containsMatchIn(trimmed)
    if (!hasWord || letterCount < 2) return "Please enter valid, readable remarks instead of symbols or numbers."
    val consecutiveConsonants = Regex("(?i)[bcdfghjklmnpqrstvwxyz]{5,}")
    if (consecutiveConsonants.containsMatchIn(trimmed)) return "Please enter valid, readable remarks instead of random keyboard typing."
    val repeatingChars = Regex("(?i)(.)\\1{4,}")
    if (repeatingChars.containsMatchIn(trimmed)) return "Please enter valid remarks instead of repeated characters."
    return null
}

@Composable
fun AdminCollectionHistoryScreen(
    reportVm: ItemReportViewModel,
    collectionState: CollectionRecordUiState,
    collectionVm: CollectionRecordViewModel
) {
    var searchQuery by remember { mutableStateOf("") }
    var editingRecord by remember { mutableStateOf<CollectionRecord?>(null) }
    var deletingRecord by remember { mutableStateOf<CollectionRecord?>(null) }

    val filteredRecords = remember(collectionState.records, searchQuery) {
        if (searchQuery.isBlank()) collectionState.records else {
            val q = searchQuery.trim().lowercase()
            collectionState.records.filter {
                it.itemName.lowercase().contains(q) ||
                    it.collectorName.lowercase().contains(q) ||
                    it.collectorEmail.lowercase().contains(q) ||
                    it.location.lowercase().contains(q)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search by item name or collector name/email...") },
            leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = "Search history", tint = CollectionMuted)
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White
            )
        )

        if (filteredRecords.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.History, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(44.dp))
                    Text("No collection records found", color = Color.Gray, fontSize = 15.sp)
                }
            }
        } else {
            filteredRecords.forEach { record ->
                CollectionRecordCard(
                    record = record,
                    onEdit = { editingRecord = record },
                    onDelete = { deletingRecord = record }
                )
            }
        }
    }

    // EDIT COLLECTION RECORD DIALOG
    editingRecord?.let { record ->
        var editName by remember { mutableStateOf(record.collectorName) }
        var editEmail by remember { mutableStateOf(record.collectorEmail) }
        var editPhone by remember { mutableStateOf(record.collectorPhone) }
        var editNotes by remember { mutableStateOf(record.notes) }

        var editNameError by remember { mutableStateOf<String?>(null) }
        var editEmailError by remember { mutableStateOf<String?>(null) }
        var editPhoneError by remember { mutableStateOf<String?>(null) }
        var editNotesError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { editingRecord = null },
            title = { Text("Edit Collection Record", fontSize = 18.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Item: ${record.itemName}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CollectionBlue)

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        OutlinedTextField(
                            value = editName,
                            onValueChange = { editName = it; editNameError = null },
                            label = { Text("Collector Name *") },
                            singleLine = true,
                            isError = editNameError != null,
                            modifier = Modifier.fillMaxWidth()
                        )
                        editNameError?.let { Text(it, color = CollectionError, fontSize = 12.sp) }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        OutlinedTextField(
                            value = editEmail,
                            onValueChange = { editEmail = it; editEmailError = null },
                            label = { Text("Collector Email *") },
                            singleLine = true,
                            isError = editEmailError != null,
                            modifier = Modifier.fillMaxWidth()
                        )
                        editEmailError?.let { Text(it, color = CollectionError, fontSize = 12.sp) }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        OutlinedTextField(
                            value = editPhone,
                            onValueChange = { editPhone = it; editPhoneError = null },
                            label = { Text("Phone / Student ID (Optional)") },
                            singleLine = true,
                            isError = editPhoneError != null,
                            modifier = Modifier.fillMaxWidth()
                        )
                        editPhoneError?.let { Text(it, color = CollectionError, fontSize = 12.sp) }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        OutlinedTextField(
                            value = editNotes,
                            onValueChange = { editNotes = it; editNotesError = null },
                            label = { Text("Remarks / Notes (Optional)") },
                            isError = editNotesError != null,
                            modifier = Modifier.fillMaxWidth().height(80.dp)
                        )
                        editNotesError?.let { Text(it, color = CollectionError, fontSize = 12.sp) }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        editNameError = validateCollectorName(editName)
                        editEmailError = validateCollectorEmail(editEmail)
                        editPhoneError = validateCollectorPhone(editPhone)
                        editNotesError = validateRemarks(editNotes)

                        if (editNameError == null && editEmailError == null &&
                            editPhoneError == null && editNotesError == null
                        ) {
                            collectionVm.updateCollectionRecord(
                                recordId = record.id,
                                collectorName = editName.trim(),
                                collectorEmail = editEmail.trim(),
                                collectorPhone = editPhone.trim(),
                                notes = editNotes.trim(),
                                onSuccess = {
                                    editingRecord = null
                                }
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CollectionBlue)
                ) {
                    Text("Save Changes")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { editingRecord = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // DELETE COLLECTION RECORD DIALOG
    deletingRecord?.let { record ->
        AlertDialog(
            onDismissRequest = { deletingRecord = null },
            title = { Text("Delete Collection Record?") },
            text = {
                Text(
                    "Are you sure you want to delete the collection record for \"${record.itemName}\"?\n\nThis will revert the found item status back to Available.",
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val targetId = record.id
                        deletingRecord = null
                        collectionVm.deleteCollectionRecord(targetId) {
                            collectionVm.loadCollectionRecords()
                            reportVm.refresh()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CollectionError)
                ) {
                    Text("Delete Record")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { deletingRecord = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun CollectionRecordCard(
    record: CollectionRecord,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        record.itemName,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = CollectionText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (record.category.isNotBlank()) {
                        Text(
                            "Category: ${record.category}",
                            fontSize = 12.sp,
                            color = CollectionMuted
                        )
                    }
                    if (record.location.isNotBlank()) {
                        Text(
                            "Found at: ${record.location}",
                            fontSize = 12.sp,
                            color = CollectionMuted
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = CollectionSuccess.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = CollectionSuccess, modifier = Modifier.size(14.dp))
                            Text("Collected", color = CollectionSuccess, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    IconButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                            contentDescription = if (expanded) "Collapse details" else "Expand details",
                            tint = CollectionBlue
                        )
                    }
                }
            }

            if (expanded) {
                HorizontalDivider(color = Color(0xFFF1F5F9), modifier = Modifier.padding(vertical = 4.dp))

                Text("Collected by: ${record.collectorName}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CollectionBlue)
                Text("Email: ${record.collectorEmail}", fontSize = 13.sp, color = CollectionText)

                if (record.collectorPhone.isNotBlank()) {
                    Text("Phone/ID: ${record.collectorPhone}", fontSize = 13.sp, color = CollectionText)
                }

                Text("Collected on: ${record.collectedAt}", fontSize = 12.sp, color = Color.Gray)

                if (record.adminName.isNotBlank()) {
                    Text("Handed over by Admin: ${record.adminName}", fontSize = 12.sp, color = CollectionMuted)
                }

                if (record.notes.isNotBlank()) {
                    Surface(
                        color = Color(0xFFF8FAFC),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                    ) {
                        Text(
                            "Remarks: ${record.notes}",
                            fontSize = 12.sp,
                            color = CollectionText,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onEdit,
                        modifier = Modifier.weight(1f).height(38.dp),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, CollectionBlue)
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, tint = CollectionBlue, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit", color = CollectionBlue, fontSize = 13.sp)
                    }

                    OutlinedButton(
                        onClick = onDelete,
                        modifier = Modifier.weight(1f).height(38.dp),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, CollectionError)
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = CollectionError, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Delete", color = CollectionError, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
