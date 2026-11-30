package com.example.campussystem.Screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campussystem.Data.TimeSlotAvailability
import java.time.LocalTime

@Composable
fun AppointmentTimeSlotSelector(
    slotAvailability: List<TimeSlotAvailability>,
    selectedTime: String,
    onTimeSelected: (String) -> Unit,
    isToday: Boolean,
    nowKl: LocalTime,
    primaryColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
    buttonContentPadding: PaddingValues = PaddingValues(start = 12.dp, top = 0.dp, end = 6.dp, bottom = 0.dp)
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        slotAvailability.forEach { slot ->
            val slotStart = getSlotStartTime(slot.time)
            val isStarted = isToday && !nowKl.isBefore(slotStart)
            val isFullyBooked = !slot.available || slot.bookedCount >= 3
            val isSelectable = !isStarted && !isFullyBooked
            val selected = selectedTime == slot.time

            OutlinedButton(
                onClick = { if (isSelectable) onTimeSelected(slot.time) },
                enabled = isSelectable,
                modifier = Modifier.fillMaxWidth().height(60.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (selected) primaryColor else Color.White,
                    contentColor = if (selected) Color.White else if (isSelectable) textColor else Color.Gray
                ),
                border = BorderStroke(1.dp, if (selected) primaryColor else if (isSelectable) Color(0xFFBFC8D8) else Color(0xFFD6DDEA)),
                contentPadding = buttonContentPadding
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 0.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        formatSlotTime(slot.time),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) Color.White else if (isSelectable) textColor else Color.Gray
                    )
                    val countText = if (isFullyBooked) "Fully Booked" else "${slot.bookedCount}/3 Booked"
                    Surface(
                        color = if (selected) Color.White.copy(alpha = 0.2f) else if (isFullyBooked) Color(0xFFFDE9E7) else Color(0xFFE1F3EA),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            countText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color.White else if (isFullyBooked) Color(0xFFB42318) else Color(0xFF167347),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
