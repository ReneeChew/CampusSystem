package com.example.campussystem.Screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campussystem.Data.FeedbackRepository
import com.example.campussystem.ViewModel.ItemReportUiState
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val AdminStatsBackground = Color(0xFFE8EEFA)
private val AdminStatsText = Color(0xFF17233A)
private val AdminStatsBlue = Color(0xFF2878BB)
private val AdminStatsMuted = Color(0xFF687386)

@Composable
fun AdminStatsScreen(
    state: ItemReportUiState,
    onNavigateToLost: () -> Unit = {},
    onNavigateToFound: () -> Unit = {},
    onNavigateToVisits: () -> Unit = {},
    onNavigateToCollect: () -> Unit = {},
    onViewAllFeedback: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var feedbacks by remember { mutableStateOf(FeedbackRepository.getAllFeedbacks()) }

    LaunchedEffect(Unit) {
        scope.launch {
            FeedbackRepository.syncFromSupabase()
            feedbacks = FeedbackRepository.getAllFeedbacks()
        }
    }

    val availableMonths = remember {
        val current = YearMonth.now()
        (0..11).map { monthsAgo -> current.minusMonths(monthsAgo.toLong()) }
    }
    var selectedMonth by remember { mutableStateOf(availableMonths.first()) }
    var monthDropdownExpanded by remember { mutableStateOf(false) }

    fun matchesSelectedMonth(dateStr: String?): Boolean {
        if (dateStr.isNullOrBlank()) return false
        val targetPrefix = selectedMonth.format(DateTimeFormatter.ofPattern("yyyy-MM"))
        if (dateStr.startsWith(targetPrefix)) return true
        return runCatching {
            val parts = dateStr.split("-", " ", "/")
            if (parts.size >= 2) {
                val y = parts[0].toIntOrNull()
                val m = parts[1].toIntOrNull()
                if (y != null && m != null) {
                    return y == selectedMonth.year && m == selectedMonth.monthValue
                }
            }
            false
        }.getOrDefault(false)
    }

    val isCurrentMonth = selectedMonth == availableMonths.first()

    val filteredReports = remember(state.reports, selectedMonth) {
        if (isCurrentMonth) state.reports else state.reports.filter {
            matchesSelectedMonth(it.happenedOn) || matchesSelectedMonth(it.createdAt)
        }
    }

    val filteredAppointments = remember(state.appointments, selectedMonth) {
        if (isCurrentMonth) state.appointments else state.appointments.filter {
            matchesSelectedMonth(it.scheduledDate)
        }
    }

    val filteredCollections = remember(state.collectionRecords, selectedMonth) {
        if (isCurrentMonth) state.collectionRecords else state.collectionRecords.filter {
            matchesSelectedMonth(it.collectedAt)
        }
    }

    val filteredFeedbacks = remember(feedbacks, selectedMonth) {
        if (isCurrentMonth) feedbacks else feedbacks.filter {
            matchesSelectedMonth(it.createdAt)
        }
    }

    val lostCount = filteredReports.count { it.kind.equals("lost", ignoreCase = true) }
    val foundCount = filteredReports.count { it.kind.equals("found", ignoreCase = true) }

    val activeAppointmentsCount = filteredAppointments.count {
        it.status.equals("Scheduled", ignoreCase = true) ||
            it.status.equals("Rescheduled", ignoreCase = true)
    }

    val apptCompletedCount = filteredAppointments.count {
        it.status.equals("Completed", ignoreCase = true) ||
            it.status.equals("Collected", ignoreCase = true)
    }
    val collectionsCount = maxOf(filteredCollections.size, apptCompletedCount)
    val feedbackCount = filteredFeedbacks.size

    val itemsAtCounterCount = filteredReports.count {
        it.kind.equals("found", ignoreCase = true) &&
            !it.status.equals("Collected", ignoreCase = true) &&
            !it.status.equals("Completed", ignoreCase = true) &&
            !it.status.equals("Closed", ignoreCase = true)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AdminStatsBackground)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(4.dp))

            // Header Section: Title + Month Dropdown pill (Max ~5 months height)
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Monthly Dashboard",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = AdminStatsText
                )
                Spacer(Modifier.height(4.dp))

                Box {
                    Surface(
                        color = AdminStatsBlue.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.clickable { monthDropdownExpanded = true }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                selectedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)),
                                color = AdminStatsBlue,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.Filled.ArrowDropDown,
                                contentDescription = "Choose month",
                                tint = AdminStatsBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Restricted height to show ~5 items at a time with scrollable list
                    DropdownMenu(
                        expanded = monthDropdownExpanded,
                        onDismissRequest = { monthDropdownExpanded = false },
                        modifier = Modifier.heightIn(max = 230.dp)
                    ) {
                        availableMonths.forEach { month ->
                            val label = month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US))
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        label,
                                        color = if (month == selectedMonth) AdminStatsBlue else AdminStatsText,
                                        fontWeight = if (month == selectedMonth) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    selectedMonth = month
                                    monthDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // 6 Stat Cards Grid (3 Rows of 2 Cards)
            // Row 1: Lost reports | Found reports
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    modifier = Modifier.weight(1f),
                    count = lostCount.toString(),
                    label = "Lost reports",
                    icon = Icons.Filled.Search,
                    badgeBg = Color(0xFFFFF3DC),
                    iconTint = Color(0xFFD97706),
                    onClick = onNavigateToLost
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    count = foundCount.toString(),
                    label = "Found reports",
                    icon = Icons.Filled.FindInPage,
                    badgeBg = Color(0xFFE0F2FE),
                    iconTint = Color(0xFF0284C7),
                    onClick = onNavigateToFound
                )
            }

            // Row 2: Appointments | Collections done
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    modifier = Modifier.weight(1f),
                    count = activeAppointmentsCount.toString(),
                    label = "Appointments",
                    icon = Icons.Filled.CalendarToday,
                    badgeBg = Color(0xFFEEF2FF),
                    iconTint = Color(0xFF4F46E5),
                    onClick = onNavigateToVisits
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    count = collectionsCount.toString(),
                    label = "Collections done",
                    icon = Icons.Filled.CheckCircle,
                    badgeBg = Color(0xFFE6F4EA),
                    iconTint = Color(0xFF167347),
                    onClick = onNavigateToCollect
                )
            }

            // Row 3: Feedback | Items at Counter
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    modifier = Modifier.weight(1f),
                    count = feedbackCount.toString(),
                    label = "Feedback",
                    icon = Icons.Filled.RateReview,
                    badgeBg = Color(0xFFF3E8FF),
                    iconTint = Color(0xFF7C3AED),
                    onClick = onViewAllFeedback
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    count = itemsAtCounterCount.toString(),
                    label = "Pending collect",
                    icon = Icons.Filled.Bookmark,
                    badgeBg = Color(0xFFCCFBF1),
                    iconTint = Color(0xFF0D9488),
                    onClick = onNavigateToFound
                )
            }

            // User Feedback Preview Section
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
                        "User feedbacks",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = AdminStatsText
                    )

                    if (filteredFeedbacks.isEmpty()) {
                        Text(
                            "No user feedback for this month.",
                            fontSize = 14.sp,
                            color = AdminStatsMuted
                        )
                    } else {
                        filteredFeedbacks.take(2).forEach { item ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                color = Color(0xFFF8FAFC)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Rating ${item.rating}/5",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = AdminStatsText
                                        )
                                        if (!item.adminReply.isNullOrBlank()) {
                                            Surface(
                                                color = Color(0xFFE8F5E9),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    "Replied",
                                                    fontSize = 11.sp,
                                                    color = Color(0xFF167347),
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        item.comment,
                                        fontSize = 13.sp,
                                        color = AdminStatsMuted,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onViewAllFeedback,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AdminStatsBlue)
                    ) {
                        Text(
                            "View all feedback",
                            color = AdminStatsBlue,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun StatCard(
    modifier: Modifier = Modifier,
    count: String,
    label: String,
    icon: ImageVector,
    badgeBg: Color,
    iconTint: Color,
    onClick: () -> Unit = {}
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    count,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = AdminStatsText
                )

                Surface(
                    shape = CircleShape,
                    color = badgeBg,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            icon,
                            contentDescription = label,
                            tint = iconTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Text(
                label,
                fontSize = 14.sp,
                color = AdminStatsMuted
            )
        }
    }
}
