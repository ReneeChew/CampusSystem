package com.example.campussystem.Screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campussystem.Data.FeedbackNotification
import com.example.campussystem.Data.FeedbackRepository
import com.example.campussystem.Data.ItemMatchNotification
import com.example.campussystem.Data.RegisteredAccountRepository
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private data class NotificationRow(
    val time: Instant,
    val feedback: FeedbackNotification? = null,
    val item: ItemMatchNotification? = null
)

private fun notificationTime(value: String): Instant =
    runCatching { Instant.parse(value) }.getOrNull()
        ?: runCatching { OffsetDateTime.parse(value).toInstant() }.getOrNull()
        ?: runCatching {
            LocalDateTime.parse(value, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                .atZone(ZoneId.of("Asia/Kuala_Lumpur")).toInstant()
        }.getOrDefault(Instant.MIN)

@Composable
fun NotificationsScreen(
    notifications: List<ItemMatchNotification>,
    userId: String = "",
    onBack: () -> Unit,
    onOpen: (ItemMatchNotification) -> Unit,
    onOpenFeedback: () -> Unit = {},
    isLoading: Boolean = false,
    error: String? = null
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val currentUserId = userId.ifBlank {
        RegisteredAccountRepository.currentId().orEmpty().ifBlank { "demo-user-id" }
    }
    var feedbackNotices by remember(currentUserId) {
        mutableStateOf(FeedbackRepository.getUserNotifications(currentUserId))
    }

    LaunchedEffect(currentUserId) {
        scope.launch {
            FeedbackRepository.syncFromSupabase()
            feedbackNotices = FeedbackRepository.getUserNotifications(currentUserId)
        }
    }

    val totalEmpty = notifications.isEmpty() && feedbackNotices.isEmpty()
    val orderedNotifications = remember(notifications, feedbackNotices) {
        (feedbackNotices.map { NotificationRow(notificationTime(it.createdAt), feedback = it) } +
            notifications.map { NotificationRow(notificationTime(it.createdAt), item = it) })
            .sortedByDescending { it.time }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFE8EEFA))
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 16.dp)
    ) {
        if (totalEmpty) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = Color(0xFF2878BB)
                )
            } else {
                Text(
                    "No notifications yet",
                    color = Color.Gray,
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                )
            }
            BackPageHeader("Notifications", onBack)
            error?.let {
                Text(
                    it,
                    color = Color(0xFFB42318),
                    fontSize = 14.sp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 48.dp)
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BackPageHeader("Notifications", onBack)
                error?.let { Text(it, color = Color(0xFFB42318), fontSize = 14.sp) }

                orderedNotifications.forEach { entry ->
                entry.feedback?.let { notice ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch {
                                    FeedbackRepository.markNotificationReadAsync(notice.id)
                                    feedbackNotices = FeedbackRepository.getUserNotifications(currentUserId)
                                }
                                onOpenFeedback()
                            },
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0xFFE8EEFA)
                                ) {
                                    Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.NotificationsNone,
                                            contentDescription = null,
                                            tint = Color(0xFF2878BB),
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }
                                Column(Modifier.weight(1f).padding(start = 5.dp)) {
                                    Text(
                                        notice.title,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1E3A5F),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        notice.message,
                                        color = Color(0xFF687386),
                                        fontSize = 13.sp,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (notice.isRead) Color(0xFFF0F2F5) else Color(0xFFEAF1FF)
                                ) {
                                    Text(
                                        if (notice.isRead) "Read" else "Unread",
                                        color = if (notice.isRead) Color(0xFF687386) else Color(0xFF2878BB),
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        FeedbackRepository.markNotificationReadAsync(notice.id)
                                        feedbackNotices = FeedbackRepository.getUserNotifications(currentUserId)
                                    }
                                    onOpenFeedback()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                border = BorderStroke(1.dp, Color(0xFF2878BB)),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("View feedback", color = Color(0xFF2878BB))
                            }
                        }
                    }
                }

                entry.item?.let { notice ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isLoading) { onOpen(notice) },
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0xFFE8EEFA)
                                ) {
                                    Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.NotificationsNone,
                                            contentDescription = null,
                                            tint = Color(0xFF2878BB),
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }
                                Column(Modifier.weight(1f).padding(start = 5.dp)) {
                                    Text(
                                        notice.matchLabel,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = when (notice.matchedFields.size) {
                                            1 -> Color(0xFF9A5700)
                                            2 -> Color(0xFF2878BB)
                                            3 -> Color(0xFF167347)
                                            else -> Color(0xFF17233A)
                                        },
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        notice.matchDescription,
                                        color = Color(0xFF687386),
                                        fontSize = 13.sp
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (notice.isRead) Color(0xFFF0F2F5) else Color(0xFFEAF1FF)
                                ) {
                                    Text(
                                        if (notice.isRead) "Read" else "Unread",
                                        color = if (notice.isRead) Color(0xFF687386) else Color(0xFF2878BB),
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { onOpen(notice) },
                                enabled = !isLoading,
                                modifier = Modifier.fillMaxWidth(),
                                border = BorderStroke(1.dp, Color(0xFF2878BB)),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("View item", color = Color(0xFF2878BB))
                            }
                        }
                    }
                }
                }
            }
            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        shadowElevation = 4.dp
                    ) {
                        Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(32.dp),
                                color = Color(0xFF2878BB),
                                strokeWidth = 3.dp
                            )
                        }
                    }
                }
            }
        }
    }
}
