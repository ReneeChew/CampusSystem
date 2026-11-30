package com.example.campussystem.Screen

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.DayOfWeek

val MalaysiaZone: ZoneId = ZoneId.of("Asia/Kuala_Lumpur")

fun formatSlotTime(time: String): String = when (time.trim().uppercase()) {
    "09:00 AM" -> "09:00 AM – 10:00 AM"
    "11:00 AM" -> "11:00 AM – 12:00 PM"
    "02:00 PM" -> "02:00 PM – 03:00 PM"
    "04:00 PM" -> "04:00 PM – 05:00 PM"
    else -> time
}

fun getSlotStartTime(time: String): LocalTime = when (time.trim().uppercase()) {
    "09:00 AM" -> LocalTime.of(9, 0)
    "11:00 AM" -> LocalTime.of(11, 0)
    "02:00 PM" -> LocalTime.of(14, 0)
    "04:00 PM" -> LocalTime.of(16, 0)
    else -> LocalTime.of(0, 0)
}

fun getInitialAvailableDate(): LocalDate {
    var date = LocalDate.now(MalaysiaZone).plusDays(1)
    while (date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY) {
        date = date.plusDays(1)
    }
    return date
}
