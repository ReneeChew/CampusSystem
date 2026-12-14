package com.example.campussystem.Screen

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campussystem.ViewModel.CollectionRecordUiState
import com.example.campussystem.ViewModel.CollectionRecordViewModel
import com.example.campussystem.ViewModel.ItemReportUiState
import com.example.campussystem.ViewModel.ItemReportViewModel

private val CollectionText = Color(0xFF17233A)
private val CollectionBlue = Color(0xFF2878BB)
private val CollectionError = Color(0xFFB42318)
private val CollectionMuted = Color(0xFF687386)

private fun validateCollectorName(name: String): String? {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) {
        return "Collector name is required."
    }
    if (trimmed.any { it.isDigit() }) {
        return "Collector name cannot contain numbers."
    }
    val validNameRegex = Regex("^[a-zA-Z\\s'-/@]{2,50}$")
    if (!validNameRegex.matches(trimmed)) {
        return "Collector name can only contain letters, spaces, hyphens, apostrophes, / or @."
    }
    return null
}

private fun validateCollectorEmail(email: String): String? {
    val trimmed = email.trim()
    if (trimmed.isEmpty()) {
        return "Collector email is required."
    }
    val emailRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    if (!emailRegex.matches(trimmed)) {
        return "Please enter a valid email address (e.g. student@student.tarc.edu.my)."
    }
    return null
}

private fun validateStudentStaffId(id: String): String? {
    val trimmed = id.trim()
    if (trimmed.isEmpty()) {
        return "Student / Staff ID is required."
    }
    if (!trimmed.all { it.isDigit() }) {
        return "Student / Staff ID must contain numbers only."
    }
    if (trimmed.length != 7) {
        return "Student / Staff ID must be exactly 7 digits."
    }
    return null
}

private fun validateRemarks(notes: String): String? {
    val trimmed = notes.trim()
    if (trimmed.isEmpty()) return null

    val letterCount = trimmed.count { it.isLetter() }
    val hasWord = Regex("[a-zA-Z]{2,}").containsMatchIn(trimmed)
    if (!hasWord || (letterCount < 2)) {
        return "Please enter valid, readable remarks instead of symbols or numbers."
    }

    val consecutiveConsonants = Regex("(?i)[bcdfghjklmnpqrstvwxyz]{5,}")
    if (consecutiveConsonants.containsMatchIn(trimmed)) {
        return "Please enter valid, readable remarks instead of random keyboard typing."
    }

    val repeatingChars = Regex("(?i)(.)\\1{4,}")
    if (repeatingChars.containsMatchIn(trimmed)) {
        return "Please enter valid remarks instead of repeated characters."
    }

    return null
}

@Composable
fun AdminNewCollectionScreen(
    reportState: ItemReportUiState,
    reportVm: ItemReportViewModel,
    collectionState: CollectionRecordUiState,
    collectionVm: CollectionRecordViewModel,
    onSuccess: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    var selectedFoundItemId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedFoundItem = remember(selectedFoundItemId, reportState.reports) {
        if (selectedFoundItemId != null) {
            reportState.reports.find { it.id == selectedFoundItemId }
        } else null
    }

    var itemDropdownExpanded by rememberSaveable { mutableStateOf(false) }

    var collectorName by rememberSaveable { mutableStateOf("") }
    var collectorEmail by rememberSaveable { mutableStateOf("") }
    var collectorId by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var idVerified by rememberSaveable { mutableStateOf(false) }

    var nameError by rememberSaveable { mutableStateOf<String?>(null) }
    var emailError by rememberSaveable { mutableStateOf<String?>(null) }
    var idError by rememberSaveable { mutableStateOf<String?>(null) }
    var notesError by rememberSaveable { mutableStateOf<String?>(null) }
    var itemError by rememberSaveable { mutableStateOf<String?>(null) }
    var verifyError by rememberSaveable { mutableStateOf<String?>(null) }

    val availableFoundItems = remember(reportState.reports) {
        reportState.reports.filter {
            it.kind.equals("found", ignoreCase = true) &&
                !it.status.equals("Collected", ignoreCase = true) &&
                !it.status.equals("Completed", ignoreCase = true) &&
                !it.status.equals("Closed", ignoreCase = true)
        }
    }

    val onSubmit = {
        itemError = if (selectedFoundItem == null) "Please select a found item to collect." else null
        nameError = validateCollectorName(collectorName)
        emailError = validateCollectorEmail(collectorEmail)
        idError = validateStudentStaffId(collectorId)
        notesError = validateRemarks(notes)
        verifyError = if (!idVerified) "Please check the identity verification confirmation." else null

        if (itemError == null && nameError == null && emailError == null &&
            idError == null && notesError == null && verifyError == null
        ) {
            collectionVm.createCollectionRecord(
                reportId = selectedFoundItem!!.id,
                collectorName = collectorName.trim(),
                collectorEmail = collectorEmail.trim(),
                collectorId = collectorId.trim(),
                notes = notes.trim(),
                onSuccess = {
                    selectedFoundItemId = null
                    collectorName = ""
                    collectorEmail = ""
                    collectorId = ""
                    notes = ""
                    idVerified = false
                    nameError = null
                    emailError = null
                    idError = null
                    notesError = null
                    itemError = null
                    verifyError = null
                    reportVm.refresh()
                    onSuccess()
                }
            )
        }
    }

    @Composable
    fun ItemSelectionSection() {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("1. Select Found Item", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CollectionText)

            if (availableFoundItems.isEmpty()) {
                Surface(
                    color = Color(0xFFFFFBEB),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "No available found items to collect at this time.",
                        color = Color(0xFFB45309),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = selectedFoundItem?.itemName ?: "Tap to choose a found item...",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Found Item") },
                        trailingIcon = {
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Select Found Item")
                        },
                        isError = itemError != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { itemDropdownExpanded = true },
                        enabled = false,
                        shape = RoundedCornerShape(8.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledTextColor = if (selectedFoundItem != null) CollectionText else CollectionMuted,
                            disabledBorderColor = if (itemError != null) CollectionError else Color(0xFFD3DDEB),
                            disabledContainerColor = Color.White
                        )
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { itemDropdownExpanded = true }
                    )

                    DropdownMenu(
                        expanded = itemDropdownExpanded,
                        onDismissRequest = { itemDropdownExpanded = false },
                        modifier = Modifier.fillMaxWidth(0.9f)
                    ) {
                        availableFoundItems.forEach { item ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(item.itemName, fontWeight = FontWeight.Bold, color = CollectionText)
                                        Text("Category: ${item.category} | Location: ${item.location}", fontSize = 12.sp, color = CollectionMuted)
                                    }
                                },
                                onClick = {
                                    selectedFoundItemId = item.id
                                    itemError = null
                                    itemDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
                itemError?.let { Text(it, color = CollectionError, fontSize = 12.sp) }
            }

            selectedFoundItem?.let { item ->
                Surface(
                    color = Color(0xFFF8FAFC),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Selected Item Details:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CollectionBlue)
                        Text(item.itemName, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CollectionText)
                        Text("Category: ${item.category}", fontSize = 13.sp, color = CollectionMuted)
                        Text("Found at: ${item.location}", fontSize = 13.sp, color = CollectionMuted)
                        Text("Reported on: ${item.happenedOn}", fontSize = 12.sp, color = Color.Gray)
                    }
                }
            }
        }
    }

    @Composable
    fun CollectorInfoSection() {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("2. Collector Information", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CollectionText)

            OutlinedTextField(
                value = collectorName,
                onValueChange = { input ->
                    collectorName = input.filter { it.isLetter() || it == ' ' || it == '-' || it == '\'' || it == '/' || it == '@' }
                    nameError = null
                },
                label = { Text("Collector Full Name *") },
                placeholder = { Text("e.g. Tan Ah Kow") },
                isError = nameError != null,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CollectionBlue,
                    focusedLabelColor = CollectionBlue,
                    cursorColor = CollectionBlue
                )
            )
            nameError?.let { Text(it, color = CollectionError, fontSize = 12.sp) }

            OutlinedTextField(
                value = collectorEmail,
                onValueChange = {
                    collectorEmail = it
                    emailError = null
                },
                label = { Text("Collector Email Address *") },
                placeholder = { Text("e.g. student@student.tarc.edu.my") },
                isError = emailError != null,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CollectionBlue,
                    focusedLabelColor = CollectionBlue,
                    cursorColor = CollectionBlue
                )
            )
            emailError?.let { Text(it, color = CollectionError, fontSize = 12.sp) }

            OutlinedTextField(
                value = collectorId,
                onValueChange = { input ->
                    collectorId = input.filter { it.isDigit() }.take(7)
                    idError = null
                },
                label = { Text("Student / Staff ID *") },
                placeholder = { Text("e.g. 2201234") },
                isError = idError != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CollectionBlue,
                    focusedLabelColor = CollectionBlue,
                    cursorColor = CollectionBlue
                )
            )
            idError?.let { Text(it, color = CollectionError, fontSize = 12.sp) }

            OutlinedTextField(
                value = notes,
                onValueChange = {
                    notes = it
                    notesError = null
                },
                label = { Text("Admin Remarks / Notes (Optional)") },
                placeholder = { Text("e.g. Verified Student / Staff ID card") },
                isError = notesError != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp),
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CollectionBlue,
                    focusedLabelColor = CollectionBlue,
                    cursorColor = CollectionBlue
                )
            )
            notesError?.let { Text(it, color = CollectionError, fontSize = 12.sp) }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        idVerified = !idVerified
                        verifyError = null
                    }
            ) {
                Checkbox(
                    checked = idVerified,
                    onCheckedChange = {
                        idVerified = it
                        verifyError = null
                    },
                    colors = CheckboxDefaults.colors(
                        checkedColor = CollectionBlue,
                        checkmarkColor = Color.White
                    )
                )
                Text(
                    "I confirm that collector identity (Student / Staff ID) has been verified.",
                    fontSize = 13.sp,
                    color = CollectionText,
                    modifier = Modifier.weight(1f)
                )
            }
            verifyError?.let { Text(it, color = CollectionError, fontSize = 12.sp) }

            Spacer(Modifier.height(6.dp))

            Button(
                onClick = onSubmit,
                enabled = availableFoundItems.isNotEmpty() && !collectionState.busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CollectionBlue)
            ) {
                if (collectionState.busy) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text("Complete & Save Collection Record", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Record Item Handover",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = CollectionText
            )

            Surface(
                color = Color(0xFFEAF1FF),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Filled.Info,
                        contentDescription = null,
                        tint = CollectionBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        "Select an item from the Found Items list to complete handover to its owner.",
                        fontSize = 12.sp,
                        color = CollectionBlue,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (isLandscape) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        ItemSelectionSection()
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        CollectorInfoSection()
                    }
                }
            } else {
                ItemSelectionSection()
                HorizontalDivider(color = Color(0xFFE2E8F0))
                CollectorInfoSection()
            }
        }
    }
}
