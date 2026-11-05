package com.callreminder.app

import com.callreminder.app.data.model.ReminderSchedule
import com.callreminder.app.telephony.CallHandler
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ScheduleMatchTest {

    @Test
    fun testSameDayScheduleMatching() {
        val schedule = ReminderSchedule(
            title = "Office Hours",
            smsMessage = "In a meeting",
            startHour = 9,
            startMinute = 0,
            endHour = 17,
            endMinute = 0,
            activeDays = listOf(1, 2, 3, 4, 5), // Mon-Fri
            isEnabled = true
        )

        // Monday 10:30 AM -> should match
        val monMorning = LocalDateTime.of(2026, 11, 2, 10, 30) // Monday
        assertTrue("Monday 10:30 AM should match", schedule.matches(monMorning))

        // Monday 8:30 AM -> should NOT match (before start)
        val monEarly = LocalDateTime.of(2026, 11, 2, 8, 30)
        assertFalse("Monday 8:30 AM should not match", schedule.matches(monEarly))

        // Monday 5:30 PM -> should NOT match (after end)
        val monLate = LocalDateTime.of(2026, 11, 2, 17, 30)
        assertFalse("Monday 5:30 PM should not match", schedule.matches(monLate))

        // Sunday 11:00 AM -> should NOT match (inactive weekday)
        val sunMorning = LocalDateTime.of(2026, 11, 8, 11, 0) // Sunday
        assertFalse("Sunday 11:00 AM should not match", schedule.matches(sunMorning))
    }

    @Test
    fun testOvernightScheduleMatching() {
        val overnight = ReminderSchedule(
            title = "Night Rest",
            smsMessage = "Resting now",
            startHour = 22, // 10:00 PM
            startMinute = 0,
            endHour = 6,   // 6:00 AM next day
            endMinute = 0,
            activeDays = listOf(1, 2, 3, 4, 5), // Mon night through Fri night
            isEnabled = true
        )

        // Monday 11:30 PM -> should match
        val monNight = LocalDateTime.of(2026, 11, 2, 23, 30)
        assertTrue("Monday 11:30 PM should match", overnight.matches(monNight))

        // Tuesday 4:00 AM -> should match (part of Monday overnight)
        val tueEarly = LocalDateTime.of(2026, 11, 3, 4, 0)
        assertTrue("Tuesday 4:00 AM should match", overnight.matches(tueEarly))

        // Tuesday 12:00 PM -> should NOT match (daytime)
        val tueNoon = LocalDateTime.of(2026, 11, 3, 12, 0)
        assertFalse("Tuesday 12:00 PM should not match", overnight.matches(tueNoon))
    }

    @Test
    fun testDisabledScheduleDoesNotMatch() {
        val disabled = ReminderSchedule(
            title = "Disabled",
            smsMessage = "Test",
            startHour = 0,
            startMinute = 0,
            endHour = 23,
            endMinute = 59,
            activeDays = listOf(1, 2, 3, 4, 5, 6, 7),
            isEnabled = false
        )
        val now = LocalDateTime.now()
        assertFalse("Disabled schedule must never match", disabled.matches(now))
    }

    @Test
    fun testPrivateAndInvalidNumberDetection() {
        assertTrue(CallHandler.isPrivateOrInvalidNumber(null))
        assertTrue(CallHandler.isPrivateOrInvalidNumber(""))
        assertTrue(CallHandler.isPrivateOrInvalidNumber("   "))
        assertTrue(CallHandler.isPrivateOrInvalidNumber("PRIVATE"))
        assertTrue(CallHandler.isPrivateOrInvalidNumber("Private Number"))
        assertTrue(CallHandler.isPrivateOrInvalidNumber("Unknown"))
        assertTrue(CallHandler.isPrivateOrInvalidNumber("Restricted"))
        assertTrue(CallHandler.isPrivateOrInvalidNumber("Unavailable"))
        assertTrue(CallHandler.isPrivateOrInvalidNumber("12")) // Too short

        assertFalse(CallHandler.isPrivateOrInvalidNumber("+14155552671"))
        assertFalse(CallHandler.isPrivateOrInvalidNumber("9876543210"))
    }
}
