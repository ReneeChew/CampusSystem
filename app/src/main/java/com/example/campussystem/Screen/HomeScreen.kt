package com.example.campussystem.Screen

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campussystem.Data.ItemReport
import com.example.campussystem.ViewModel.AuthUiState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsNone

private val ButtonBlue = Color(0xFF2878BB)

data class HomeItem(
    val id: String,
    val title: String,
    val location: String,
    val photo: ByteArray? = null,
    val photoLoading: Boolean = false,
    val statusInfo: ItemStatusInfo? = null,
    val report: ItemReport? = null
)

@Composable
fun HomeScreen(
    state: AuthUiState,
    recentSearches: List<HomeItem> = emptyList(),
    reportedItems: List<HomeItem> = emptyList(),
    hasUnreadMessages: Boolean = false,
    onSubmitLost: () -> Unit = {},
    onAddFound: () -> Unit = {},
    onViewReports: () -> Unit = {},
    onNotifications: () -> Unit = {},
    onViewItem: (String) -> Unit = {}
) {
    val background = Color(0xFFE8EEFA)
    val textColor = Color(0xFF17233A)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 16.dp)
    ) {
        Text("Home", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = textColor,
            modifier = Modifier.fillMaxWidth().height(36.dp)
                .wrapContentHeight(Alignment.CenterVertically))

        Spacer(Modifier.height(2.dp))

        Row(modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text("What would you like to do?", color = textColor, fontSize = 18.sp)
            Box(modifier = Modifier.offset(y = (-12).dp).size(36.dp)) {
                IconButton(onClick = onNotifications, modifier = Modifier.fillMaxSize()) {
                    Icon(Icons.Filled.NotificationsNone, contentDescription = "Notifications",
                        tint = textColor, modifier = Modifier.size(35.dp))
                }
                if (hasUnreadMessages) {
                    Box(modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 2.dp)
                        .size(8.dp).background(Color.Red, CircleShape))
                }
            }
        }

        Spacer(Modifier.height(15.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = if (state.isAdmin) onAddFound else onSubmitLost,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ButtonBlue
                )
            ) {
                Text(if (state.isAdmin) "Report found item" else "Report lost item", fontSize = 17.sp)
            }

            OutlinedButton(
                onClick = onViewReports,
                modifier = Modifier.weight(1f),
                border = BorderStroke(1.dp, Color(0xFF1769AA)),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFF1769AA)
                )
            ) {
                Text("My Feedback", fontSize = 17.sp)
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("Recently Viewed Found Items", fontSize = 18.sp, fontWeight = FontWeight.Bold,color = textColor)
        Spacer(Modifier.height(8.dp))

        if (recentSearches.isEmpty()) {
            Text("No recently viewed items", color = Color.Gray, fontSize = 16.sp)
        } else {
            recentSearches.forEach { item ->
                if (item.report != null && item.statusInfo != null) {
                    SearchResultCard(
                        report = item.report,
                        photo = item.photo,
                        photoLoading = item.photoLoading,
                        statusInfo = item.statusInfo,
                        onClick = { onViewItem(item.id) }
                    )
                    Spacer(Modifier.height(8.dp))
                } else {
                    HomeItemCard(item) { onViewItem(item.id) }
                }
            }
        }

        if (reportedItems.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text("My Lost Item Reports", fontSize = 18.sp, fontWeight = FontWeight.Bold,color = textColor)
            Spacer(Modifier.height(8.dp))

            reportedItems.forEach { item ->
                HomeItemCard(item) { onViewItem(item.id) }
            }
        }
    }
}

@Composable
private fun HomeItemCard(item: HomeItem, onClick: () -> Unit) {
    val image = remember(item.photo) {
        item.photo?.let { bytes ->
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(54.dp),
                color = Color(0xFFDCE3EF),
                shape = RoundedCornerShape(8.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (image != null) {
                        Image(image, contentDescription = "Item photo",
                            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else if (item.photoLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = ButtonBlue, strokeWidth = 2.dp
                        )
                    } else {
                        MissingPhotoPlaceholder(Modifier.fillMaxSize())
                    }
                }
            }

            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, color = Color(0xFF17233A), fontSize = 16.sp)
                Text(item.location, color = Color.Gray, fontSize = 14.sp)
            }

            if (item.statusInfo != null) {
                Spacer(Modifier.width(8.dp))
                ItemStatusBadge(statusInfo = item.statusInfo)
            }
        }
    }
}
