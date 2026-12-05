package com.callreminder.app

import com.callreminder.app.telephony.CallStateManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class CallDetectionTest {

    @Before
    fun setUp() {
        CallStateManager.resetForTesting()
    }

    @Test
    fun testIncomingCallAnsweredStateTransition() = runBlocking {
        // Step 1: Incoming call starts ringing
        CallStateManager.handleRinging("+15551234567")
        val sessionAfterRinging = CallStateManager.getCurrentSessionForTesting()
        assertNotNull("Session should be active after ringing", sessionAfterRinging)
        assertTrue("Session should indicate call was ringing", sessionAfterRinging!!.wasRinging)
        assertFalse("Call is not answered yet while ringing", sessionAfterRinging.isAnswered)
        assertEquals("+15551234567", sessionAfterRinging.callerNumber)

        // Step 2: User answers call (Phone goes OFFHOOK)
        CallStateManager.handleOffhook()
        val sessionAfterAnswer = CallStateManager.getCurrentSessionForTesting()
        assertNotNull(sessionAfterAnswer)
        assertTrue("CRITICAL: Call session MUST be marked answered when going OFFHOOK after RINGING", sessionAfterAnswer!!.isAnswered)
    }

    @Test
    fun testOutgoingCallDoesNotMarkIncomingSession() = runBlocking {
        // User dials an outgoing call: Line goes OFFHOOK without any prior RINGING
        CallStateManager.handleOffhook()
        val session = CallStateManager.getCurrentSessionForTesting()
        assertNotNull(session)
        assertTrue("Call should be classified as outgoing", session!!.isOutgoing)
        assertFalse("Outgoing call must never be marked as ringing incoming", session.wasRinging)
    }

    @Test
    fun testDuplicateRingingBroadcastSuppression() = runBlocking {
        // First RINGING broadcast
        CallStateManager.handleRinging("+15559876543")
        val session1 = CallStateManager.getCurrentSessionForTesting()
        assertNotNull(session1)
        val initialStartTime = session1!!.ringStartTime

        // Second duplicate RINGING broadcast for the same call
        CallStateManager.handleRinging("+15559876543")
        val session2 = CallStateManager.getCurrentSessionForTesting()
        assertNotNull(session2)
        assertEquals("Duplicate ringing must preserve initial session start time", initialStartTime, session2!!.ringStartTime)
    }

    @Test
    fun testPhoneNumberMatchingVariants() {
        // Exact match
        assertTrue(CallStateManager.numbersMatch("+15551234567", "+15551234567"))

        // International format vs local format
        assertTrue(CallStateManager.numbersMatch("+15551234567", "5551234567"))
        assertTrue(CallStateManager.numbersMatch("+919876543210", "9876543210"))

        // Different numbers
        assertFalse(CallStateManager.numbersMatch("5551112233", "5559998877"))
    }
}
