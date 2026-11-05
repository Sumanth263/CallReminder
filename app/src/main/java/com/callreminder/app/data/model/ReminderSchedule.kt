package com.callreminder.app.data.model

import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID

@Serializable
data class ReminderSchedule(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val smsMessage: String,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val activeDays: List<Int> = listOf(1, 2, 3, 4, 5), // 1=Monday .. 7=Sunday (ISO-8601 DayOfWeek.value)
    val isEnabled: Boolean = true,
    val simSlotIndex: Int = -1 // -1 = System Default SIM, 0 = SIM 1, 1 = SIM 2
) {
    val startTime: LocalTime
        get() = LocalTime.of(startHour, startMinute)

    val endTime: LocalTime
        get() = LocalTime.of(endHour, endMinute)

    /**
     * Determines whether this schedule is active for a given LocalDateTime.
     * Handles both same-day intervals (e.g. 09:00 - 17:00) and overnight intervals (e.g. 22:00 - 06:00).
     */
    fun matches(now: LocalDateTime): Boolean {
        if (!isEnabled) return false

        val currentDay = now.dayOfWeek.value // 1 = Monday ... 7 = Sunday
        val currentTime = now.toLocalTime()

        val isOvernight = endTime.isBefore(startTime)

        return if (!isOvernight) {
            // Normal range within the same day
            val dayMatches = activeDays.contains(currentDay)
            val timeMatches = !currentTime.isBefore(startTime) && !currentTime.isAfter(endTime)
            dayMatches && timeMatches
        } else {
            // Overnight range spanning into the next morning
            // Two cases:
            // 1. Current time is >= startTime: today must be an active day
            // 2. Current time is <= endTime: yesterday must be an active day
            val yesterday = if (currentDay == 1) 7 else currentDay - 1

            if (!currentTime.isBefore(startTime)) {
                activeDays.contains(currentDay)
            } else if (!currentTime.isAfter(endTime)) {
                activeDays.contains(yesterday)
            } else {
                false
            }
        }
    }

    fun formattedTimeRange(): String {
        val formatter = DateTimeFormatter.ofPattern("hh:mm a")
        return "${startTime.format(formatter)} - ${endTime.format(formatter)}"
    }

    fun formattedDays(): String {
        if (activeDays.size == 7) return "Every day"
        if (activeDays.size == 5 && activeDays.containsAll(listOf(1, 2, 3, 4, 5))) return "Weekdays (Mon-Fri)"
        if (activeDays.size == 2 && activeDays.containsAll(listOf(6, 7))) return "Weekends (Sat-Sun)"
        if (activeDays.isEmpty()) return "No days selected"

        val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        return activeDays.sorted().mapNotNull { dayNum ->
            if (dayNum in 1..7) dayNames[dayNum - 1] else null
        }.joinToString(", ")
    }
}
