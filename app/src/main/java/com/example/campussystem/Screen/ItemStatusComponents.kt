package com.example.campussystem.Screen

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campussystem.Data.Appointment

data class ItemStatusInfo(
    val label: String,
    val containerColor: Color,
    val contentColor: Color,
    val canBook: Boolean,
    val isReserved: Boolean,
    val isMyAppointment: Boolean,
    val detailBannerText: String = label
) {
    val buttonLabel: String
        get() = when {
            isMyAppointment -> "Your Appointment Scheduled"
            isReserved -> "Schedule Collection (Reserved)"
            else -> "Schedule Collection"
        }
}

fun isCollectedItemStatus(status: String): Boolean =
    status.equals("collected", ignoreCase = true) ||
        status.equals("completed", ignoreCase = true)

fun getItemStatusInfo(
    reportKind: String,
    reportStatus: String,
    reportId: String,
    bookingUserId: String?,
    appointments: List<Appointment>,
    currentUserId: String?
): ItemStatusInfo {
    if (!reportKind.equals("found", ignoreCase = true)) {
        val isLost = reportKind.equals("lost", ignoreCase = true)
        return ItemStatusInfo(
            label = if (isLost) "Lost" else reportStatus,
            containerColor = if (isLost) Color(0xFFFDE9E7) else Color(0xFFE1F3EA),
            contentColor = if (isLost) Color(0xFFB42318) else Color(0xFF167347),
            canBook = false,
            isReserved = false,
            isMyAppointment = false
        )
    }

    // 1. If the item has been collected or completed
    if (isCollectedItemStatus(reportStatus)) {
        return ItemStatusInfo(
            label = "Collected",
            containerColor = Color(0xFFF3F4F6),
            contentColor = Color(0xFF4B5563),
            canBook = false,
            isReserved = true,
            isMyAppointment = false
        )
    }

    // 2. Case-insensitive active appointment search matching reportId
    val activeAppt = appointments.firstOrNull {
        it.reportId == reportId &&
            (it.status.equals("Scheduled", ignoreCase = true) ||
             it.status.equals("Rescheduled", ignoreCase = true))
    }

    val isReserved =
        reportStatus.equals("reserved", ignoreCase = true) ||
                activeAppt != null

    if (isReserved) {
        val apptUserId = activeAppt?.userId?.takeIf { it.isNotBlank() }
        val effectiveBookingUserId = apptUserId ?: bookingUserId?.takeIf { it.isNotBlank() }

        val isMyAppointment = !currentUserId.isNullOrBlank() &&
                !effectiveBookingUserId.isNullOrBlank() &&
                effectiveBookingUserId == currentUserId

        val isReservedByOther = !currentUserId.isNullOrBlank() &&
                !effectiveBookingUserId.isNullOrBlank() &&
                effectiveBookingUserId != currentUserId

        return when {
            isMyAppointment -> ItemStatusInfo(
                label = "Your Appointment Scheduled",
                detailBannerText = "Your Appointment Scheduled",
                containerColor = Color(0xFFE0F2FE),
                contentColor = Color(0xFF0369A1),
                canBook = false,
                isReserved = true,
                isMyAppointment = true
            )
            else -> ItemStatusInfo(
                label = "Reserved",
                detailBannerText = "Reserved",
                containerColor = Color(0xFFFEF08A),
                contentColor = Color(0xFF854D0E),
                canBook = false,
                isReserved = true,
                isMyAppointment = false
            )
        }
    }

    // 3. If no active appointment exists, display "Available"
    return ItemStatusInfo(
        label = "Available",
        containerColor = Color(0xFFE1F3EA),
        contentColor = Color(0xFF167347),
        canBook = true,
        isReserved = false,
        isMyAppointment = false
    )
}

@Composable
fun ItemStatusBadge(
    statusInfo: ItemStatusInfo,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 12.sp,
    padding: PaddingValues = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
) {
    Surface(
        color = statusInfo.containerColor,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = statusInfo.label,
            color = statusInfo.contentColor,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(padding)
        )
    }
}
