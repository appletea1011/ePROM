package com.example.postopeprom.ui.layout

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OutpatientStartGuardTest {

    @Test
    fun blankRegistrationIsIgnored() {
        assertTrue(
            OutpatientStartGuard.shouldIgnoreStart(
                requestedRegistration = "  ",
                preparing = false,
                prepareJobActive = false,
                visitId = null,
                submitted = false,
                currentRegistration = ""
            )
        )
    }

    @Test
    fun firstTapIsNotIgnored() {
        assertFalse(
            OutpatientStartGuard.shouldIgnoreStart(
                requestedRegistration = "12345678",
                preparing = false,
                prepareJobActive = false,
                visitId = null,
                submitted = false,
                currentRegistration = ""
            )
        )
    }

    @Test
    fun preparingBlocksAnotherStart() {
        assertTrue(
            OutpatientStartGuard.shouldIgnoreStart(
                requestedRegistration = "12345678",
                preparing = true,
                prepareJobActive = false,
                visitId = null,
                submitted = false,
                currentRegistration = "12345678"
            )
        )
    }

    @Test
    fun alreadyFillingSameNumberIsIgnored() {
        assertTrue(
            OutpatientStartGuard.shouldIgnoreStart(
                requestedRegistration = "12345678",
                preparing = false,
                prepareJobActive = false,
                visitId = "visit-1",
                submitted = false,
                currentRegistration = "12345678"
            )
        )
    }

    @Test
    fun submittedVisitCanStartAgain() {
        assertFalse(
            OutpatientStartGuard.shouldIgnoreStart(
                requestedRegistration = "12345678",
                preparing = false,
                prepareJobActive = false,
                visitId = "visit-1",
                submitted = true,
                currentRegistration = "12345678"
            )
        )
    }
}
