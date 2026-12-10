package com.example.campussystem.Screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val CalendarTeal = Color(0xFF008577)
private val CalendarText = Color(0xFF202124)
private val CalendarDisabled = Color(0xFFBDBDBD)

@Composable
fun ScheduleCalendarDialog(
    initialDate: LocalDate,
    today: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val firstAllowed = today.plusDays(1)
    val lastAllowed = today.plusDays(30)
    var selectedDateText by rememberSaveable(initialDate.toString()) {
        mutableStateOf(initialDate.toString())
    }
    var displayedMonthText by rememberSaveable(initialDate.toString()) {
        mutableStateOf(YearMonth.from(initialDate).toString())
    }
    val selectedDate = LocalDate.parse(selectedDateText)
    val displayedMonth = YearMonth.parse(displayedMonthText)
    val firstMonth = YearMonth.from(firstAllowed)
    val lastMonth = YearMonth.from(lastAllowed)
    val headerFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)
    val monthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.width(255.dp),
            color = Color.White,
            shape = RoundedCornerShape(2.dp),
            shadowElevation = 16.dp
        ) {
            Column {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .background(CalendarTeal)
                        .padding(start = 21.dp, top = 14.dp, bottom = 16.dp)
                ) {
                    Text(selectedDate.year.toString(), color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
                    Text(selectedDate.format(headerFormatter), color = Color.White,
                        fontSize = 28.sp, fontWeight = FontWeight.Medium)
                }

                Row(
                    modifier = Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CalendarArrow("‹", displayedMonth > firstMonth) {
                        displayedMonthText = displayedMonth.minusMonths(1).toString()
                    }
                    Text(displayedMonth.format(monthFormatter), modifier = Modifier.weight(1f),
                        color = CalendarText, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    CalendarArrow("›", displayedMonth < lastMonth) {
                        displayedMonthText = displayedMonth.plusMonths(1).toString()
                    }
                }

                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    listOf("S", "M", "T", "W", "T", "F", "S").forEach { day ->
                        Box(modifier = Modifier.weight(1f).height(30.dp), contentAlignment = Alignment.Center) {
                            Text(day, color = CalendarText, fontSize = 10.sp)
                        }
                    }
                }

                val startOffset = displayedMonth.atDay(1).dayOfWeek.value % 7
                val rowCount = (startOffset + displayedMonth.lengthOfMonth() + 6) / 7
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    repeat(rowCount) { row ->
                        Row(modifier = Modifier.fillMaxWidth().height(38.dp)) {
                            repeat(7) { column ->
                                val dayNumber = row * 7 + column - startOffset + 1
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    if (dayNumber in 1..displayedMonth.lengthOfMonth()) {
                                        val date = displayedMonth.atDay(dayNumber)
                                        val selectable = !date.isBefore(firstAllowed) &&
                                            !date.isAfter(lastAllowed) &&
                                            date.dayOfWeek != DayOfWeek.SATURDAY &&
                                            date.dayOfWeek != DayOfWeek.SUNDAY
                                        val selected = date == selectedDate
                                        Box(
                                            modifier = Modifier.size(32.dp)
                                                .then(if (selected) Modifier.background(CalendarTeal, CircleShape) else Modifier)
                                                .then(if (date == today && !selected) Modifier.border(1.dp, CalendarTeal, CircleShape) else Modifier)
                                                .then(if (selectable) Modifier.clickable { selectedDateText = date.toString() } else Modifier),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(dayNumber.toString(), fontSize = 11.sp,
                                                color = when {
                                                    selected -> Color.White
                                                    selectable -> CalendarText
                                                    else -> CalendarDisabled
                                                })
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(30.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(end = 16.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("CANCEL", color = CalendarTeal, fontSize = 12.sp) }
                    TextButton(onClick = { onConfirm(selectedDate) }) {
                        Text("OK", color = CalendarTeal, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarArrow(symbol: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(32.dp).then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, fontSize = 25.sp, color = if (enabled) CalendarText else CalendarDisabled)
    }
}
