package com.example.postopeprom.domain

import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.data.model.AssessmentStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

/**
 * 병동 태블릿 운영에서 다시 터졌거나, 임상에서 준수율을 왜곡할 수 있는 경계.
 */
class ClinicalWorkflowStressTest {

    private val surgeryEnd = 1_704_067_200_000L // 2024-01-01 09:00 KST-ish epoch used elsewhere

    @Test
    fun release_windows_do_not_overlap() {
        if (AppConstants.USE_DEBUG_SHORT_TIMEPOINTS) return
        val hours = AppConstants.TARGET_HOURS
        for (i in 0 until hours.lastIndex) {
            val a = hours[i]
            val b = hours[i + 1]
            val plannedA = surgeryEnd + AppConstants.targetOffsetMillis(a)
            val plannedB = surgeryEnd + AppConstants.targetOffsetMillis(b)
            val endA = AppConstants.windowEndInclusiveEpochMs(plannedA, a)
            val startB = AppConstants.windowStartEpochMs(plannedB, b)
            assertTrue(
                "${a}h 창 종료($endA)가 ${b}h 창 시작($startB)과 겹치면 환자가 한 화면에 두 시점을 볼 수 있음",
                endA < startB
            )
        }
    }

    @Test
    fun missed_4h_does_not_block_active_8h() {
        val assessments = listOf(4, 8, 12).map { hour ->
            AssessmentSnapshot(
                targetHour = hour,
                plannedTimeEpochMs = surgeryEnd + AppConstants.targetOffsetMillis(hour)
            )
        }
        val now = assessments[1].plannedTimeEpochMs
        assertEquals(AssessmentStatus.MISSED, AssessmentProgression.statusOf(assessments[0], now))
        assertEquals(8, AssessmentProgression.pickWritable(assessments, now)?.targetHour)
    }

    @Test
    fun form_stays_open_at_inclusive_window_end_and_closes_the_next_millisecond() {
        val snap = AssessmentSnapshot(
            targetHour = 4,
            plannedTimeEpochMs = surgeryEnd + AppConstants.targetOffsetMillis(4)
        )
        val end = AppConstants.windowEndInclusiveEpochMs(snap.plannedTimeEpochMs, 4)
        assertEquals(AssessmentStatus.ACTIVE, AssessmentProgression.statusOf(snap, end))
        assertEquals(4, AssessmentProgression.pickWritable(listOf(snap), end)?.targetHour)
        assertEquals(AssessmentStatus.MISSED, AssessmentProgression.statusOf(snap, end + 1))
        assertNull(AssessmentProgression.pickWritable(listOf(snap), end + 1))
    }

    @Test
    fun draft_does_not_protect_surgery_end_reschedule() {
        val a = com.example.postopeprom.data.local.entity.AssessmentEntity(
            assessmentId = "S1-4",
            studyId = "S1",
            targetHour = 4,
            plannedTimeEpochMs = 1000L
        )
        assertFalse(AssessmentSubmissionGuard.isProtected(a, hasPromResponse = true))
        assertTrue(
            AssessmentSubmissionGuard.isProtected(
                a.copy(patientFinalized = true),
                hasPromResponse = true
            )
        )
    }

    @Test
    fun qor15_part2_ui_left_is_ten_already_reversed() {
        val uiPosition = 0
        val stored = 10 - uiPosition
        assertEquals(10, stored)
        val response = sampleQor(List(15) { 10 as Int? })
        assertEquals(150, Qor15Scoring.total(response))
        assertEquals("already_reversed_higher_better", Qor15Scoring.PART2_STORED_AS)
    }

    @Test
    fun qor15_double_reverse_would_break_total() {
        val storedPart2 = listOf(10, 9, 8, 7, 6)
        val wronglyFlippedAgain = storedPart2.map { 10 - it }
        assertNotEquals(storedPart2, wronglyFlippedAgain)
        assertEquals(40, storedPart2.sum())
        assertEquals(10, wronglyFlippedAgain.sum())
    }

    @Test
    fun export_drops_draft_and_preop_orphan() {
        assertFalse(ExportInclusion.includePromResponse(patientFinalized = false, isDraft = true))
        assertFalse(ExportInclusion.includePromResponse(patientFinalized = true, isDraft = true))
        assertTrue(ExportInclusion.includePromResponse(patientFinalized = true, isDraft = false))
        assertTrue(
            ExportInclusion.dropUnsubmittedPreop(
                isPreopOnly = true,
                patientFinalized = false,
                firstSubmittedAtEpochMs = null
            )
        )
        assertFalse(
            ExportInclusion.dropUnsubmittedPreop(
                isPreopOnly = false,
                patientFinalized = false,
                firstSubmittedAtEpochMs = null
            )
        )
    }

    @Test
    fun form_telemetry_clock_skew_and_gap() {
        assertEquals(0, FormTelemetry.timeToCompleteSec(1_000L, 500L))
        assertEquals(12, FormTelemetry.timeToCompleteSec(1_000L, 13_000L))
        assertNull(FormTelemetry.timeToCompleteSec(null, 13_000L))
    }

    @Test
    fun overnight_dnd_does_not_fire_inside_quiet_hours() {
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.YEAR, 2026)
            set(java.util.Calendar.MONTH, java.util.Calendar.JULY)
            set(java.util.Calendar.DAY_OF_MONTH, 13)
            set(java.util.Calendar.HOUR_OF_DAY, 1)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val firedAt = cal.timeInMillis
        cal.set(java.util.Calendar.HOUR_OF_DAY, 9)
        val windowEnd = cal.timeInMillis
        val decision = ReminderFireGate.decide(
            firedAtEpochMs = firedAt,
            windowEndInclusiveEpochMs = windowEnd,
            isDndEnabled = true,
            dndStartMinuteOfDay = 23 * 60,
            dndEndMinuteOfDay = 7 * 60
        )
        assertTrue(decision is ReminderFireDecision.SuppressAndResume)
    }

    @Test
    fun alarm_dedupe_window_is_shorter_than_repeat_interval() {
        val dedupeMs = 10_000L
        val repeatMs = TimeUnit.MINUTES.toMillis(AppConstants.REMINDER_INTERVAL_MINUTES)
        assertTrue(dedupeMs < repeatMs)
    }

    @Test
    fun missing_reason_codes_are_stable_for_paper_arm_join() {
        val codes = MissingReason.entries.map { it.code }
        // other_device는 2026-10-06 두 태블릿 진행으로 끝에 덧붙였습니다. 기존 코드는 그대로입니다.
        assertEquals(listOf("refused", "quiet_hours", "discharged", "other", "other_device"), codes)
        assertEquals(MissingReason.QUIET_HOURS, MissingReason.fromCode("asleep"))
        assertEquals(MissingReason.OTHER, MissingReason.fromCode("procedure"))
        assertEquals(MissingReason.OTHER, MissingReason.fromCode("too_unwell"))
        assertEquals(listOf(MissingReason.DISCHARGED, MissingReason.OTHER), MissingReason.staffEntered)
        assertEquals(codes.size, codes.toSet().size)
    }

    @Test
    fun in_window_refusal_skips_that_hour_but_keeps_later_pending() {
        val assessments = listOf(4, 8, 12).map { hour ->
            AssessmentSnapshot(
                targetHour = hour,
                plannedTimeEpochMs = surgeryEnd + AppConstants.targetOffsetMillis(hour),
                missingReason = if (hour == 8) MissingReason.REFUSED.code else null
            )
        }
        val nowIn8hWindow = assessments[1].plannedTimeEpochMs
        assertNull(AssessmentProgression.pickWritable(assessments, nowIn8hWindow))
        assertEquals(12, AssessmentProgression.findNextPending(assessments, nowIn8hWindow)?.targetHour)
        assertEquals(
            TimepointLane.Declined,
            AssessmentProgression.lane(assessments[1], nowIn8hWindow, writableTargetHour = null)
        )
    }

    @Test
    fun refusal_is_not_finalized_so_later_hours_are_not_skipped() {
        val assessments = listOf(
            AssessmentSnapshot(
                targetHour = 8,
                plannedTimeEpochMs = surgeryEnd + AppConstants.targetOffsetMillis(8),
                missingReason = MissingReason.REFUSED.code
            ),
            AssessmentSnapshot(
                targetHour = 12,
                plannedTimeEpochMs = surgeryEnd + AppConstants.targetOffsetMillis(12)
            )
        )
        val now = assessments[1].plannedTimeEpochMs
        assertEquals(12, AssessmentProgression.pickWritable(assessments, now)?.targetHour)
    }

    @Test
    fun export_keeps_preop_row_when_patient_refused() {
        assertFalse(
            ExportInclusion.dropUnsubmittedPreop(
                isPreopOnly = true,
                patientFinalized = false,
                firstSubmittedAtEpochMs = null,
                missingReason = MissingReason.REFUSED.code
            )
        )
    }

    @Test
    fun default_pin_is_not_stored_plaintext() {
        val hash = AdminPin.hash(AdminPin.DEFAULT_PIN)
        assertFalse(hash.contains("1234"))
        assertEquals(64, hash.length)
    }

    @Test
    fun chained_repeat_stops_at_window_end() {
        val windowEnd = 1_000_000L
        assertNotNull(
            AppConstants.nextChainedRepeatEpochMs(
                lastFiredEpochMs = windowEnd - TimeUnit.MINUTES.toMillis(30),
                windowEndInclusiveEpochMs = windowEnd,
                intervalMinutes = 30
            )
        )
        assertNull(
            AppConstants.nextChainedRepeatEpochMs(
                lastFiredEpochMs = windowEnd - TimeUnit.MINUTES.toMillis(10),
                windowEndInclusiveEpochMs = windowEnd,
                intervalMinutes = 30
            )
        )
    }

    @Test
    fun wait_screen_moves_on_when_window_expires() {
        assertEquals(
            WaitScreenRefreshAction.FullRefresh,
            AssessmentProgression.waitScreenRefreshAction(AssessmentStatus.MISSED)
        )
    }

    @Test
    fun preop_submit_does_not_skip_postop_4h() {
        val assessments = listOf(
            AssessmentSnapshot(
                targetHour = 0,
                plannedTimeEpochMs = surgeryEnd - TimeUnit.HOURS.toMillis(2),
                patientFinalized = true,
                actualTimeEpochMs = surgeryEnd - TimeUnit.HOURS.toMillis(2),
                firstSubmittedAtEpochMs = surgeryEnd - TimeUnit.HOURS.toMillis(2)
            ),
            AssessmentSnapshot(
                targetHour = 4,
                plannedTimeEpochMs = surgeryEnd + AppConstants.targetOffsetMillis(4)
            )
        )
        val now = assessments[1].plannedTimeEpochMs
        assertEquals(4, AssessmentProgression.pickWritable(assessments, now)?.targetHour)
    }

    @Test
    fun late_surgery_end_seven_hours_later_opens_8h() {
        val now = surgeryEnd + TimeUnit.HOURS.toMillis(7)
        val actualEnd = now - TimeUnit.HOURS.toMillis(7)
        val assessments = listOf(4, 8, 12).map { hour ->
            AssessmentSnapshot(
                targetHour = hour,
                plannedTimeEpochMs = actualEnd + AppConstants.targetOffsetMillis(hour)
            )
        }
        assertEquals(AssessmentStatus.MISSED, AssessmentProgression.statusOf(assessments[0], now))
        assertEquals(8, AssessmentProgression.pickWritable(assessments, now)?.targetHour)
    }

    @Test
    fun missed_20h_does_not_block_qor_24h() {
        if (AppConstants.USE_DEBUG_SHORT_TIMEPOINTS) return
        val assessments = listOf(20, 24).map { hour ->
            AssessmentSnapshot(
                targetHour = hour,
                plannedTimeEpochMs = surgeryEnd + AppConstants.targetOffsetMillis(hour)
            )
        }
        val now = assessments[1].plannedTimeEpochMs
        assertEquals(AssessmentStatus.MISSED, AssessmentProgression.statusOf(assessments[0], now))
        assertEquals(24, AssessmentProgression.pickWritable(assessments, now)?.targetHour)
        assertTrue(AppConstants.includesQor15(24))
    }

    private fun sampleQor(scores: List<Int?>) =
        com.example.postopeprom.data.local.entity.PromResponseEntity(
            assessmentId = "A",
            freeText = null,
            qor15Breathing = scores[0],
            qor15Eating = scores[1],
            qor15Resting = scores[2],
            qor15Sleeping = scores[3],
            qor15Hygiene = scores[4],
            qor15Communication = scores[5],
            qor15Support = scores[6],
            qor15Work = scores[7],
            qor15EmotionControl = scores[8],
            qor15Happiness = scores[9],
            qor15ModeratePain = scores[10],
            qor15SeverePain = scores[11],
            qor15NauseaVomiting = scores[12],
            qor15Anxiety = scores[13],
            qor15Sadness = scores[14]
        )
}
