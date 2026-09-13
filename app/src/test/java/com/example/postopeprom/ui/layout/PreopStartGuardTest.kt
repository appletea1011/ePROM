package com.example.postopeprom.ui.layout

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreopStartGuardTest {

    @Test
    fun blank_registration_is_ignored_before_session_start() {
        assertTrue(
            PreopStartGuard.shouldIgnoreStart(
                requestedRegistration = "   ",
                preparing = false,
                prepareJobActive = false,
                assessmentId = null,
                submitted = false,
                declined = false,
                currentRegistration = ""
            )
        )
    }

    @Test
    fun first_tap_is_not_ignored() {
        assertFalse(
            PreopStartGuard.shouldIgnoreStart(
                requestedRegistration = "12345678",
                preparing = false,
                prepareJobActive = false,
                assessmentId = null,
                submitted = false,
                declined = false,
                currentRegistration = ""
            )
        )
    }

    @Test
    fun double_tap_while_prepare_job_runs_is_ignored() {
        assertTrue(
            PreopStartGuard.shouldIgnoreStart(
                requestedRegistration = "12345678",
                preparing = true,
                prepareJobActive = true,
                assessmentId = null,
                submitted = false,
                declined = false,
                currentRegistration = "12345678"
            )
        )
    }

    @Test
    fun begin_sets_preparing_before_job_so_first_confirm_still_runs() {
        assertFalse(
            PreopStartGuard.shouldIgnoreStart(
                requestedRegistration = "12345678",
                preparing = true,
                prepareJobActive = false,
                assessmentId = null,
                submitted = false,
                declined = false,
                currentRegistration = "12345678"
            )
        )
    }

    @Test
    fun already_filling_same_number_is_ignored() {
        assertTrue(
            PreopStartGuard.shouldIgnoreStart(
                requestedRegistration = "12345678",
                preparing = false,
                prepareJobActive = false,
                assessmentId = "Welpass-001-0",
                submitted = false,
                declined = false,
                currentRegistration = "12345678"
            )
        )
    }

    @Test
    fun different_number_can_start_after_previous_session() {
        assertFalse(
            PreopStartGuard.shouldIgnoreStart(
                requestedRegistration = "87654321",
                preparing = false,
                prepareJobActive = false,
                assessmentId = "Welpass-001-0",
                submitted = false,
                declined = false,
                currentRegistration = "12345678"
            )
        )
    }
}
