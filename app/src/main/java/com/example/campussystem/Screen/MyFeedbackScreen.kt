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

private val FeedbackBackground = Color(0xFFE8EEFA)
private val FeedbackText = Color(0xFF17233A)
private val FeedbackBlue = Color(0xFF2878BB)

@Composable
fun MyFeedbackScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var rating by rememberSaveable { mutableIntStateOf(4) }
    var comments by rememberSaveable { mutableStateOf("") }

    Column(Modifier.fillMaxSize().background(FeedbackBackground)
        .statusBarsPadding().verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp)) {
        BackPageHeader("My Feedback", onBack)
        Spacer(Modifier.height(14.dp))
        Text("Rate your experience", fontSize = 18.sp,
            fontWeight = FontWeight.Bold, color = FeedbackText)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..5).forEach { value ->
                Surface(modifier = Modifier.size(42.dp).clickable { rating = value },
                    shape = CircleShape,
                    color = if (rating == value) FeedbackBlue else Color.White,
                    border = BorderStroke(1.dp, FeedbackBlue)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("$value", fontSize = 16.sp,
                            color = if (rating == value) Color.White else FeedbackBlue)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Comments", fontSize = 14.sp, color = FeedbackText)
        Spacer(Modifier.height(5.dp))
        OutlinedTextField(value = comments, onValueChange = { comments = it },
            modifier = Modifier.fillMaxWidth().height(110.dp),
            shape = RoundedCornerShape(8.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White))
        Spacer(Modifier.height(10.dp))
        Button(onClick = {}, modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = FeedbackBlue)) {
            Text("Submit feedback", fontSize = 16.sp)
        }
        Spacer(Modifier.height(20.dp))
        Text("My feedback", fontSize = 18.sp, fontWeight = FontWeight.Bold,
            color = FeedbackText)
        Spacer(Modifier.height(8.dp))
        Surface(modifier = Modifier.fillMaxWidth(), color = Color.White,
            shape = RoundedCornerShape(10.dp)) {
            Column(Modifier.padding(14.dp)) {
                Text("Rating 4 / 5", color = FeedbackText, fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold)
                Text("Easy to use", color = FeedbackText, fontSize = 14.sp)
                Text("Admin reply: Thank you for your feedback.",
                    color = Color(0xFF237455), fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {}, modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, FeedbackBlue)) {
                        Text("Edit", color = FeedbackBlue)
                    }
                    OutlinedButton(onClick = {}, modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, Color(0xFFC84A3A))) {
                        Text("Delete", color = Color(0xFFC84A3A))
                    }
                }
            }
        }
    }
}
