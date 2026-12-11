package com.example.campussystem.Screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import com.example.campussystem.Data.RegisteredAccountRepository
import kotlinx.coroutines.launch

private val FeedbackBackground = Color(0xFFE8EEFA)
private val FeedbackText = Color(0xFF17233A)
private val FeedbackBlue = Color(0xFF2878BB)
private val FeedbackDelete = Color(0xFFC84A3A)

@Composable
fun MyFeedbackScreen(
    userId: String = "",
    userName: String = "",
    userEmail: String = "",
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val currentUserId = userId.ifBlank {
        RegisteredAccountRepository.currentId().orEmpty().ifBlank { "demo-user-id" }
    }
    val currentUserName = userName.ifBlank { "Student" }
    val currentUserEmail = userEmail.ifBlank { RegisteredAccountRepository.currentEmail() }

    var rating by rememberSaveable { mutableIntStateOf(5) }
    var comments by rememberSaveable { mutableStateOf("") }
    var commentError by rememberSaveable { mutableStateOf<String?>(null) }
    var successMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var editingFeedbackId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteCandidate by remember { mutableStateOf<FeedbackItem?>(null) }

    var userFeedbacks by remember(currentUserId) {
        mutableStateOf(FeedbackRepository.getUserFeedbacks(currentUserId))
    }

    LaunchedEffect(currentUserId) {
        scope.launch {
            FeedbackRepository.syncFromSupabase()
            userFeedbacks = FeedbackRepository.getUserFeedbacks(currentUserId)
        }
    }

    fun validateComment(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return "Comment cannot be empty."
        }
        val letterCount = trimmed.count { it.isLetter() }
        val hasWord = Regex("[a-zA-Z]{2,}").containsMatchIn(trimmed)
        if (!hasWord || letterCount < 2) {
            return "Invalid comment. Please enter meaningful text with actual words instead of only symbols or numbers."
        }

        // Reject random keyboard smashing / gibberish:
        // 1) 5 or more consecutive consonants (e.g., "wdfrvsbhdtr", "asdfghjk")
        val consecutiveConsonants = Regex("(?i)[bcdfghjklmnpqrstvwxyz]{5,}")
        if (consecutiveConsonants.containsMatchIn(trimmed)) {
            return "Please enter a valid, readable comment instead of random keyboard typing."
        }

        // 2) Must contain at least one vowel if length >= 4 (e.g. "grh", "wdfrv")
        val hasVowel = Regex("(?i)[aeiouy]").containsMatchIn(trimmed)
        if (!hasVowel && trimmed.length >= 4) {
            return "Please enter a valid, readable comment with actual words."
        }

        // 3) Repeating character spam (e.g. "aaaaaaa", "hhhhhh")
        val repeatingChars = Regex("(?i)(.)\\1{4,}")
        if (repeatingChars.containsMatchIn(trimmed)) {
            return "Please enter meaningful feedback instead of repeated characters."
        }

        return null
    }

    fun refreshList() {
        userFeedbacks = FeedbackRepository.getUserFeedbacks(currentUserId)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FeedbackBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        BackPageHeader("My Feedback", onBack)
        Spacer(Modifier.height(14.dp))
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
            Spacer(Modifier.height(14.dp))
        }
        Text(
            if (editingFeedbackId != null) "Edit your feedback" else "Rate your experience",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = FeedbackText
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..5).forEach { value ->
                Surface(
                    modifier = Modifier
                        .size(42.dp)
                        .clickable { rating = value },
                    shape = CircleShape,
                    color = if (rating == value) FeedbackBlue else Color.White,
                    border = BorderStroke(1.dp, FeedbackBlue)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            "$value",
                            fontSize = 16.sp,
                            color = if (rating == value) Color.White else FeedbackBlue
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Comments", fontSize = 14.sp, color = FeedbackText)
        Spacer(Modifier.height(5.dp))
        OutlinedTextField(
            value = comments,
            onValueChange = {
                comments = it
                commentError = null
            },
            placeholder = { Text("Write your feedback here...") },
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp),
            shape = RoundedCornerShape(8.dp),
            isError = commentError != null,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
                focusedBorderColor = FeedbackBlue,
                cursorColor = FeedbackBlue
            )
        )
        commentError?.let { err ->
            Spacer(Modifier.height(4.dp))
            Text(err, color = Color(0xFFB42318), fontSize = 12.sp)
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    val err = validateComment(comments)
                    if (err != null) {
                        commentError = err
                    } else {
                        val currentComments = comments
                        val currentRating = rating
                        val currentEditingId = editingFeedbackId
                        comments = ""
                        rating = 5
                        commentError = null
                        editingFeedbackId = null

                        scope.launch {
                            if (currentEditingId != null) {
                                FeedbackRepository.updateFeedbackAsync(currentEditingId, currentRating, currentComments)
                                successMessage = "Feedback updated successfully."
                            } else {
                                FeedbackRepository.addFeedbackAsync(
                                    userId = currentUserId,
                                    userName = currentUserName,
                                    userEmail = currentUserEmail,
                                    rating = currentRating,
                                    comment = currentComments
                                )
                                successMessage = "Feedback submitted successfully."
                            }
                            refreshList()
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = FeedbackBlue)
            ) {
                Text(
                    if (editingFeedbackId != null) "Update feedback" else "Submit feedback",
                    fontSize = 16.sp
                )
            }

            if (editingFeedbackId != null) {
                OutlinedButton(
                    onClick = {
                        editingFeedbackId = null
                        comments = ""
                        rating = 5
                        commentError = null
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, FeedbackText)
                ) {
                    Text("Cancel", fontSize = 16.sp, color = FeedbackText)
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        Text(
            "My feedback",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = FeedbackText
        )
        Spacer(Modifier.height(8.dp))

        if (userFeedbacks.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color.White,
                shape = RoundedCornerShape(10.dp)
            ) {
                Box(modifier = Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                    Text("You haven't submitted any feedback yet.", color = Color.Gray, fontSize = 14.sp)
                }
            }
        } else {
            userFeedbacks.forEach { item ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    color = Color.White,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Rating ${item.rating} / 5",
                                color = FeedbackText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                item.createdAt,
                                color = Color.Gray,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(item.comment, color = FeedbackText, fontSize = 14.sp)

                        if (!item.adminReply.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Admin reply: ${item.adminReply}",
                                color = Color(0xFF237455),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    editingFeedbackId = item.id
                                    rating = item.rating
                                    comments = item.comment
                                    commentError = null
                                },
                                modifier = Modifier.weight(1f),
                                border = BorderStroke(1.dp, FeedbackBlue)
                            ) {
                                Text("Edit", color = FeedbackBlue)
                            }
                            OutlinedButton(
                                onClick = { deleteCandidate = item },
                                modifier = Modifier.weight(1f),
                                border = BorderStroke(1.dp, FeedbackDelete)
                            ) {
                                Text("Delete", color = FeedbackDelete)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
    }

    deleteCandidate?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete Feedback?") },
            text = { Text("Are you sure you want to delete this feedback?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val targetId = item.id
                        deleteCandidate = null
                        if (editingFeedbackId == targetId) {
                            editingFeedbackId = null
                            comments = ""
                            rating = 5
                            commentError = null
                        }
                        scope.launch {
                            FeedbackRepository.deleteFeedbackAsync(targetId)
                            refreshList()
                            successMessage = "Feedback deleted."
                        }
                    }
                ) {
                    Text("Delete", color = FeedbackDelete)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("Cancel", color = FeedbackText)
                }
            }
        )
    }
}
