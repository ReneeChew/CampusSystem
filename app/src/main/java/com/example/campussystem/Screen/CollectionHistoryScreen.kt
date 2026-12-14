package com.example.campussystem.Screen

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
    val validNameRegex = Regex("^[a-zA-Z\\s'-/@]{2,50}$")
    if (!validNameRegex.matches(trimmed)) return "Collector name can only contain letters, spaces, hyphens, apostrophes, / or @."
    return null
}

private fun validateCollectorEmail(email: String): String? {
    val trimmed = email.trim()
    if (trimmed.isEmpty()) return "Collector email is required."
    val emailRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    if (!emailRegex.matches(trimmed)) return "Please enter a valid email address (e.g. student@student.tarc.edu.my)."
    return null
}

private fun validateStudentStaffId(id: String): String? {
    val trimmed = id.trim()
    if (trimmed.isEmpty()) return "Student / Staff ID is required."
    if (!trimmed.all { it.isDigit() }) return "Student / Staff ID must contain numbers only."
    if (trimmed.length != 7) return "Student / Staff ID must be exactly 7 digits."
    return null
}

private fun validateRemarks(notes: String): String? {
    val trimmed = notes.trim()
    if (trimmed.isEmpty()) return null
    val letterCount = trimmed.count { it.isLetter() }
    val hasWord = Regex("[a-zA-Z]{2,}").containsMatchIn(trimmed)
    if (!hasWord || (letterCount < 2)) return "Please enter valid, readable remarks instead of symbols or numbers."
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
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var editingRecordId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingRecordId by rememberSaveable { mutableStateOf<String?>(null) }
    var expandedRecordId by rememberSaveable { mutableStateOf<String?>(null) }

    val editingRecord = remember(editingRecordId, collectionState.records) {
        if (editingRecordId != null) {
            collectionState.records.find { it.id == editingRecordId }
        } else null
    }

    val deletingRecord = remember(deletingRecordId, collectionState.records) {
        if (deletingRecordId != null) {
            collectionState.records.find { it.id == deletingRecordId }
        } else null
    }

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

    LaunchedEffect(filteredRecords) {
        if (expandedRecordId != null && filteredRecords.none { it.id == expandedRecordId }) {
            expandedRecordId = null
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    "Search by item, collector or date...",
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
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
                key(record.id) {
                    CollectionRecordCard(
                        record = record,
                        isExpanded = expandedRecordId == record.id,
                        onToggleExpand = {
                            expandedRecordId = if (expandedRecordId == record.id) null else record.id
                        },
                        onEdit = { editingRecordId = record.id },
                        onDelete = { deletingRecordId = record.id }
                    )
                }
            }
        }
    }

    editingRecord?.let { record ->
        var editName by rememberSaveable(editingRecordId) { mutableStateOf(record.collectorName) }
        var editEmail by rememberSaveable(editingRecordId) { mutableStateOf(record.collectorEmail) }
        var editId by rememberSaveable(editingRecordId) { mutableStateOf(record.collectorId) }
        var editNotes by rememberSaveable(editingRecordId) { mutableStateOf(record.notes) }

        var editNameError by rememberSaveable(editingRecordId) { mutableStateOf<String?>(null) }
        var editEmailError by rememberSaveable(editingRecordId) { mutableStateOf<String?>(null) }
        var editIdError by rememberSaveable(editingRecordId) { mutableStateOf<String?>(null) }
        var editNotesError by rememberSaveable(editingRecordId) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { editingRecordId = null },
            title = { Text("Edit Collection Record", fontSize = 18.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isLandscape) Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())
                            else Modifier.verticalScroll(rememberScrollState())
                        ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Item: ${record.itemName}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CollectionBlue)

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        OutlinedTextField(
                            value = editName,
                            onValueChange = { input ->
                                editName = input.filter { it.isLetter() || it == ' ' || it == '-' || it == '\'' || it == '/' || it == '@' }
                                editNameError = null
                            },
                            label = { Text("Collector Name *") },
                            singleLine = true,
                            isError = editNameError != null,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CollectionBlue,
                                focusedLabelColor = CollectionBlue,
                                cursorColor = CollectionBlue
                            )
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
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CollectionBlue,
                                focusedLabelColor = CollectionBlue,
                                cursorColor = CollectionBlue
                            )
                        )
                        editEmailError?.let { Text(it, color = CollectionError, fontSize = 12.sp) }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        OutlinedTextField(
                            value = editId,
                            onValueChange = { input ->
                                editId = input.filter { it.isDigit() }.take(7)
                                editIdError = null
                            },
                            label = { Text("Student / Staff ID *") },
                            placeholder = { Text("e.g. 2201234") },
                            singleLine = true,
                            isError = editIdError != null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CollectionBlue,
                                focusedLabelColor = CollectionBlue,
                                cursorColor = CollectionBlue
                            )
                        )
                        editIdError?.let { Text(it, color = CollectionError, fontSize = 12.sp) }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        OutlinedTextField(
                            value = editNotes,
                            onValueChange = { editNotes = it; editNotesError = null },
                            label = { Text("Admin Remarks / Notes (Optional)") },
                            isError = editNotesError != null,
                            modifier = Modifier.fillMaxWidth().height(80.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CollectionBlue,
                                focusedLabelColor = CollectionBlue,
                                cursorColor = CollectionBlue
                            )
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
                        editIdError = validateStudentStaffId(editId)
                        editNotesError = validateRemarks(editNotes)

                        if (editNameError == null && editEmailError == null &&
                            editIdError == null && editNotesError == null
                        ) {
                            collectionVm.updateCollectionRecord(
                                recordId = record.id,
                                collectorName = editName.trim(),
                                collectorEmail = editEmail.trim(),
                                collectorId = editId.trim(),
                                notes = editNotes.trim(),
                                onSuccess = {
                                    editingRecordId = null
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
                OutlinedButton(onClick = { editingRecordId = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    deletingRecord?.let { record ->
        AlertDialog(
            onDismissRequest = { deletingRecordId = null },
            title = { Text("Delete Collection Record?") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isLandscape) Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState())
                            else Modifier
                        )
                ) {
                    Text(
                        "Are you sure you want to delete the collection record for \"${record.itemName}\"?\n\nThis will revert the found item status back to Available.",
                        fontSize = 14.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val targetId = record.id
                        deletingRecordId = null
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
                OutlinedButton(onClick = { deletingRecordId = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun CollectionRecordCard(
    record: CollectionRecord,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleExpand() },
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
                        onClick = onToggleExpand,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            if (isExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                            contentDescription = if (isExpanded) "Collapse details" else "Expand details",
                            tint = CollectionBlue
                        )
                    }
                }
            }

            if (isExpanded) {
                HorizontalDivider(color = Color(0xFFF1F5F9), modifier = Modifier.padding(vertical = 4.dp))

                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Collected by: ${record.collectorName}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CollectionBlue)
                            Text("Email: ${record.collectorEmail}", fontSize = 13.sp, color = CollectionText)

                            if (record.collectorId.isNotBlank()) {
                                Text("Student/Staff ID: ${record.collectorId}", fontSize = 13.sp, color = CollectionText)
                            }

                            Text("Collected on: ${record.collectedAt}", fontSize = 12.sp, color = Color.Gray)

                            if (record.adminName.isNotBlank()) {
                                Text("Handed over by Admin: ${record.adminName}", fontSize = 12.sp, color = CollectionMuted)
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (record.notes.isNotBlank()) {
                                Surface(
                                    color = Color(0xFFF8FAFC),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "Remarks: ${record.notes}",
                                        fontSize = 12.sp,
                                        color = CollectionText,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }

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
                } else {
                    Text("Collected by: ${record.collectorName}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CollectionBlue)
                    Text("Email: ${record.collectorEmail}", fontSize = 13.sp, color = CollectionText)

                    if (record.collectorId.isNotBlank()) {
                        Text("Student/Staff ID: ${record.collectorId}", fontSize = 13.sp, color = CollectionText)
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
}
