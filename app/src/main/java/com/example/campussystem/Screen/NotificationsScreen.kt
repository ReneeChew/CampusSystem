package com.example.campussystem.Screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campussystem.Data.ItemMatchNotification

@Composable
fun NotificationsScreen(
    notifications: List<ItemMatchNotification>,
    onBack: () -> Unit,
    onOpen: (ItemMatchNotification) -> Unit,
    isLoading: Boolean = false,
    error: String? = null
) {
    BackHandler(onBack = onBack)
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xFFE8EEFA))
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 16.dp)
    ) {
        if (notifications.isEmpty()) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center),
                    color = Color(0xFF2878BB))
            } else {
                Text("No notifications yet", color = Color.Gray, fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).fillMaxWidth())
            }
            BackPageHeader("Notifications", onBack)
            error?.let {
                Text(it, color = Color(0xFFB42318), fontSize = 14.sp,
                    modifier = Modifier.align(Alignment.TopStart).padding(top = 48.dp))
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BackPageHeader("Notifications", onBack)
                error?.let { Text(it, color = Color(0xFFB42318), fontSize = 14.sp) }
                notifications.forEach { notice ->
                    Card(modifier = Modifier.fillMaxWidth()
                        .clickable(enabled = !isLoading) { onOpen(notice) },
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(shape = RoundedCornerShape(50),
                                    color = Color(0xFFE8EEFA)) {
                                    Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.NotificationsNone,
                                            contentDescription = null,
                                            tint = Color(0xFF2878BB),
                                            modifier = Modifier.size(21.dp))
                                    }
                                }
                                Column(Modifier.weight(1f)) {
                                    Text("Similar item found", fontSize = 16.sp,
                                        color = Color(0xFF17233A), maxLines = 1,
                                        overflow = TextOverflow.Ellipsis)
                                    Text("A found item, ${notice.foundItemName}, looks similar to your lost report.",
                                        color = Color(0xFF687386), fontSize = 13.sp,
                                        maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (notice.isRead) Color(0xFFF0F2F5)
                                            else Color(0xFFEAF1FF)
                                ) {
                                    Text(if (notice.isRead) "Read" else "Unread",
                                        color = if (notice.isRead) Color(0xFF687386)
                                                else Color(0xFF2878BB),
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = { onOpen(notice) },
                                enabled = !isLoading,
                                modifier = Modifier.fillMaxWidth(),
                                border = BorderStroke(1.dp, Color(0xFF2878BB)),
                                shape = RoundedCornerShape(8.dp)) {
                                Text("View item", color = Color(0xFF2878BB))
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
                    Surface(shape = RoundedCornerShape(12.dp), color = Color.White,
                        shadowElevation = 4.dp) {
                        Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(32.dp),
                                color = Color(0xFF2878BB), strokeWidth = 3.dp
                            )
                        }
                    }
                }
            }
        }
    }
}
