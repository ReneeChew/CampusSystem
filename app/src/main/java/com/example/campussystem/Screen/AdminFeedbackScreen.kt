package com.example.campussystem.Screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campussystem.Data.FeedbackItem
import com.example.campussystem.Data.FeedbackRepository
import kotlinx.coroutines.launch

private val AdminFeedbackBackground = Color(0xFFE8EEFA)
private val AdminFeedbackText = Color(0xFF17233A)
private val AdminFeedbackBlue = Color(0xFF2878BB)
private val AdminFeedbackDelete = Color(0xFFC84A3A)

@Composable
fun AdminFeedbackScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()
    var feedbacks by remember { mutableStateOf(FeedbackRepository.getAllFeedbacks()) }
    var successMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingCandidateId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedRatingFilter by rememberSaveable { mutableStateOf("All") }
    val ratingFilters = listOf("All", "5 Stars", "4 Stars", "3 Stars", "2 Stars", "1 Star")
    val scrollState = rememberScrollState()

    val deletingRecord = remember(deletingCandidateId, feedbacks) {
        if (deletingCandidateId != null) {
            feedbacks.find { it.id == deletingCandidateId }
        } else null
    }

    val filteredFeedbacks = remember(feedbacks, selectedRatingFilter) {
        when (selectedRatingFilter) {
            "5 Stars" -> feedbacks.filter { it.rating == 5 }
            "4 Stars" -> feedbacks.filter { it.rating == 4 }
            "3 Stars" -> feedbacks.filter { it.rating == 3 }
            "2 Stars" -> feedbacks.filter { it.rating == 2 }
            "1 Star" -> feedbacks.filter { it.rating == 1 }
            else -> feedbacks
        }
    }

    LaunchedEffect(Unit) {
        scope.launch {
            FeedbackRepository.syncFromSupabase()
            feedbacks = FeedbackRepository.getAllFeedbacks()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AdminFeedbackBackground)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            BackPageHeader("User Feedbacks", onBack)

            Text(
                "Feedback History",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = AdminFeedbackText
            )

            successMessage?.let { msg ->
                Surface(
                    color = Color(0xFFE8F5E9),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color(0xFF237455)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        msg,
                        color = Color(0xFF237455),
                        fontSize = 14.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Rating Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ratingFilters.forEach { filter ->
                    val selected = selectedRatingFilter == filter
                    val count = when (filter) {
                        "5 Stars" -> feedbacks.count { it.rating == 5 }
                        "4 Stars" -> feedbacks.count { it.rating == 4 }
                        "3 Stars" -> feedbacks.count { it.rating == 3 }
                        "2 Stars" -> feedbacks.count { it.rating == 2 }
                        "1 Star" -> feedbacks.count { it.rating == 1 }
                        else -> feedbacks.size
                    }
                    Surface(
                        modifier = Modifier.clickable { selectedRatingFilter = filter },
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) AdminFeedbackBlue else Color.White,
                        border = BorderStroke(1.dp, if (selected) AdminFeedbackBlue else Color(0xFFD6DDEA))
                    ) {
                        Text(
                            text = "$filter ($count)",
                            color = if (selected) Color.White else AdminFeedbackText,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            if (feedbacks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No user feedbacks submitted yet.", color = Color.Gray, fontSize = 16.sp)
                }
            } else if (filteredFeedbacks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No feedbacks found for $selectedRatingFilter.", color = Color.Gray, fontSize = 15.sp)
                }
            } else {
                filteredFeedbacks.forEach { item ->
                    AdminFeedbackCard(
                        item = item,
                        onReplySubmitted = { replyText ->
                            val isEditing = !item.adminReply.isNullOrBlank()
                            val updated = FeedbackRepository.replyToFeedbackAsync(item.id, replyText)
                            if (updated != null) {
                                FeedbackRepository.saveReplyDraft(item.id, "")
                                feedbacks = FeedbackRepository.getAllFeedbacks()
                                successMessage = if (isEditing) "Reply updated for ${item.userName}." else "Reply sent to ${item.userName}."
                                true
                            } else {
                                successMessage = null
                                false
                            }
                        },
                        onDelete = {
                            deletingCandidateId = item.id
                        }
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    deletingRecord?.let { item ->
        AlertDialog(
            onDismissRequest = { deletingCandidateId = null },
            title = { Text("Delete User Feedback?") },
            text = {
                Text(
                    "Are you sure you want to delete this user feedback?\n\n\"${item.comment}\"",
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val targetId = item.id
                        deletingCandidateId = null
                        scope.launch {
                            FeedbackRepository.deleteFeedbackAsync(targetId)
                            feedbacks = FeedbackRepository.getAllFeedbacks()
                            successMessage = "User feedback deleted."
                        }
                    }
                ) {
                    Text("Delete", color = Color(0xFFB42318))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingCandidateId = null }) {
                    Text("Cancel", color = AdminFeedbackText)
                }
            }
        )
    }
}

@Composable
private fun AdminFeedbackCard(
    item: FeedbackItem,
    onReplySubmitted: suspend (String) -> Boolean,
    onDelete: () -> Unit
) {
    var replyInput by rememberSaveable(item.id) {
        mutableStateOf(FeedbackRepository.getReplyDraft(item.id).ifBlank { item.adminReply.orEmpty() })
    }
    var replyError by rememberSaveable(item.id) { mutableStateOf<String?>(null) }
    var showReplyBox by rememberSaveable(item.id) { mutableStateOf(false) }
    var isSubmitting by rememberSaveable(item.id) { mutableStateOf(false) }
    val replyScope = rememberCoroutineScope()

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
                    "Rating: ${item.rating} / 5",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = AdminFeedbackBlue
                )
                Text(
                    item.createdAt,
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            }

            Text(
                "From: ${item.userName.ifBlank { "Student" }} (${item.userEmail.ifBlank { "No email" }})",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = AdminFeedbackText
            )

            Text(
                item.comment,
                fontSize = 14.sp,
                color = AdminFeedbackText
            )

            if (!item.adminReply.isNullOrBlank()) {
                Surface(
                    color = Color(0xFFEAF1FF),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Text(
                            "Admin reply:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = AdminFeedbackBlue
                        )
                        Text(
                            item.adminReply,
                            fontSize = 14.sp,
                            color = Color(0xFF237455)
                        )
                    }
                }
            }

            if (showReplyBox) {
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = replyInput,
                    onValueChange = {
                        replyInput = it
                        FeedbackRepository.saveReplyDraft(item.id, it)
                        replyError = null
                    },
                    placeholder = { Text("Write a reply to this user...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(90.dp),
                    shape = RoundedCornerShape(8.dp),
                    isError = replyError != null,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    )
                )

                replyError?.let {
                    Text(it, color = Color(0xFFB42318), fontSize = 12.sp)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val trimmed = replyInput.trim()
                            val letterCount = trimmed.count { it.isLetter() }
                            val hasWord = Regex("[a-zA-Z]{2,}").containsMatchIn(trimmed)
                            if (trimmed.isEmpty()) {
                                replyError = "Reply cannot be empty."
                            } else if (!hasWord || letterCount < 2) {
                                replyError = "Please enter a valid reply with actual words."
                            } else {
                                replyError = null
                                replyScope.launch {
                                    isSubmitting = true
                                    val saved = runCatching { onReplySubmitted(trimmed) }.getOrDefault(false)
                                    isSubmitting = false
                                    if (saved) {
                                        showReplyBox = false
                                    } else {
                                        replyError = "Could not save reply. Please try again."
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AdminFeedbackBlue),
                        enabled = !isSubmitting
                    ) {
                        Text(
                            if (isSubmitting) "Saving..." else
                            if (item.adminReply.isNullOrBlank()) "Send Reply" else "Update Reply",
                            fontSize = 14.sp
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            replyInput = item.adminReply.orEmpty()
                            FeedbackRepository.saveReplyDraft(item.id, "")
                            replyError = null
                            showReplyBox = false
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Cancel", fontSize = 14.sp)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showReplyBox = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, AdminFeedbackBlue)
                    ) {
                        Text(
                            if (item.adminReply.isNullOrBlank()) "Reply" else "Edit Reply",
                            color = AdminFeedbackBlue,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    OutlinedButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, AdminFeedbackDelete)
                    ) {
                        Text(
                            "Delete",
                            color = AdminFeedbackDelete,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
