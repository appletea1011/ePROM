package com.example.postopeprom.domain

import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.data.model.AssessmentStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * DND 종료 후·창 만료(미제출)·대기 화면에서 다음 설문으로 넘어가는 시나리오.
 */
class AssessmentProgressionAfterDndTest {

    private val hourMs = TimeUnit.HOURS.toMillis(1)

    private fun snap(hour: Int, surgeryEnd: Long) = AssessmentSnapshot(
        targetHour = hour,
        plannedTimeEpochMs = surgeryEnd + AppConstants.targetOffsetMillis(hour)
    )

    @Test
    fun waitScreen_keepsWaitingWhilePending() {
        assertEquals(
            WaitScreenRefreshAction.KeepWaiting,
            AssessmentProgression.waitScreenRefreshAction(AssessmentStatus.PENDING)
        )
    }

    @Test
    fun waitScreen_fullRefreshWhenActive() {
        assertEquals(
            WaitScreenRefreshAction.FullRefresh,
            AssessmentProgression.waitScreenRefreshAction(AssessmentStatus.ACTIVE)
        )
    }

    @Test
    fun waitScreen_fullRefreshWhenMissed_afterWindowEndsDuringDnd() {
        // DND(야간) 중 입력 창이 지나 MISSED가 되면 대기 화면이 같은 시점에 고이면 안 됨
        assertEquals(
            WaitScreenRefreshAction.FullRefresh,
            AssessmentProgression.waitScreenRefreshAction(AssessmentStatus.MISSED)
        )
    }

    @Test
    fun afterMissed4h_picksNextPending8h() {
        val surgeryEnd = epochAt(dayOffset = 0, hour = 9, minute = 0)
        val assessments = listOf(snap(4, surgeryEnd), snap(8, surgeryEnd), snap(12, surgeryEnd))
        // 4h 창 종료 직후 (목표 13:00, ±1h → 14:00 종료)
        val now = AppConstants.windowEndInclusiveEpochMs(
            assessments[0].plannedTimeEpochMs,
            4
        ) + 1

        assertEquals(AssessmentStatus.MISSED, AssessmentProgression.statusOf(assessments[0], now))
        assertEquals(AssessmentStatus.PENDING, AssessmentProgression.statusOf(assessments[1], now))
        assertNull(AssessmentProgression.pickWritable(assessments, now))
        assertEquals(8, AssessmentProgression.findNextPending(assessments, now)?.targetHour)
    }

    @Test
    fun afterDndEnds_whenNextWindowOpen_picksActiveSurvey() {
        val surgeryEnd = epochAt(dayOffset = 0, hour = 9, minute = 0)
        val assessments = listOf(snap(4, surgeryEnd), snap(8, surgeryEnd))
        // 4h MISSED, 8h ACTIVE (목표 17:00, 창 16:00~18:00)
        val now = assessments[1].plannedTimeEpochMs

        assertEquals(AssessmentStatus.MISSED, AssessmentProgression.statusOf(assessments[0], now))
        assertEquals(AssessmentStatus.ACTIVE, AssessmentProgression.statusOf(assessments[1], now))
        assertEquals(8, AssessmentProgression.pickWritable(assessments, now)?.targetHour)
    }

    @Test
    fun missedWithoutFinalize_doesNotBlockLaterHours() {
        val surgeryEnd = epochAt(dayOffset = 0, hour = 9, minute = 0)
        val assessments = listOf(snap(4, surgeryEnd), snap(8, surgeryEnd))
        val now = assessments[1].plannedTimeEpochMs
        // patientFinalized 없이 MISSED만 → lastFinalized 없음 → 8h 선택 가능
        assertNotNull(AssessmentProgression.pickWritable(assessments, now))
        assertEquals(8, AssessmentProgression.pickWritable(assessments, now)?.targetHour)
    }

    @Test
    fun finalizedEarlierHour_skipsEarlierAndOpensNext() {
        val surgeryEnd = epochAt(dayOffset = 0, hour = 9, minute = 0)
        val assessments = listOf(
            snap(4, surgeryEnd).copy(
                patientFinalized = true,
                actualTimeEpochMs = surgeryEnd + 4 * hourMs
            ),
            snap(8, surgeryEnd)
        )
        val now = assessments[1].plannedTimeEpochMs
        assertEquals(8, AssessmentProgression.pickWritable(assessments, now)?.targetHour)
    }

    @Test
    fun multipleMissed_thenNextPending_advancesToEarliestPending() {
        assumeReleaseSchedule()
        val surgeryEnd = epochAt(dayOffset = 0, hour = 8, minute = 0)
        val hours = listOf(4, 8, 12)
        val assessments = hours.map { snap(it, surgeryEnd) }
        // 12h 창 시작 직전: 4·8 MISSED, 12 PENDING
        val now = AppConstants.windowStartEpochMs(assessments[2].plannedTimeEpochMs, 12) - 1
        assertNull(AssessmentProgression.pickWritable(assessments, now))
        assertEquals(12, AssessmentProgression.findNextPending(assessments, now)?.targetHour)
    }

    @Test
    fun overnightDnd_firedDuringDnd_resumePastWindow_isDropped() {
        // 야간 알람 금지 23:00~07:00, 01:00 발화 → 억제, 재개 시각은 07:00
        val firedAt = epochAt(dayOffset = 0, hour = 1, minute = 0)
        assertTrue(
            ReminderDndAligner.isInDndAt(firedAt, 23 * 60, 7 * 60)
        )
        val resumeAt = ReminderDndAligner.nextDndEndEpochMs(firedAt, 7 * 60)
        assertEquals(epochAt(dayOffset = 0, hour = 7, minute = 0), resumeAt)

        // 입력 창이 02:00에 끝났다면 재개 시각이 창 밖 → 재예약하지 않음
        val windowEnd = epochAt(dayOffset = 0, hour = 2, minute = 0)
        assertTrue(resumeAt > windowEnd)
    }

    @Test
    fun overnightDnd_firedDuringDnd_resumeWithinWindow_isRescheduled() {
        val firedAt = epochAt(dayOffset = 0, hour = 1, minute = 0)
        val resumeAt = ReminderDndAligner.nextDndEndEpochMs(firedAt, 7 * 60)
        // 창이 09:00까지면 금지 시간 종료(07:00)에 재예약 가능
        val windowEnd = epochAt(dayOffset = 0, hour = 9, minute = 0)
        assertTrue(resumeAt <= windowEnd)
    }

    @Test
    fun afterOvernightDnd_missedCurrent_thenNextPendingShown() {
        assumeReleaseSchedule()
        // 수술 18:00 → 4h=22:00 (창 21~23), DND 23~07 중 창 종료 → 다음날 07시 이후에는
        // 4h MISSED, 8h(익일 02:00, 창 01~03)도 이미 MISSED, 12h(익일 06:00, 창 05~07) ACTIVE 가능
        val surgeryEnd = epochAt(dayOffset = 0, hour = 18, minute = 0)
        val assessments = listOf(4, 8, 12).map { snap(it, surgeryEnd) }
        val afterDnd = epochAt(dayOffset = 1, hour = 7, minute = 0)

        assertEquals(AssessmentStatus.MISSED, AssessmentProgression.statusOf(assessments[0], afterDnd))
        assertEquals(AssessmentStatus.MISSED, AssessmentProgression.statusOf(assessments[1], afterDnd))
        // 12h planned = 익일 06:00, ±1h → 05:00~07:00 → 07:00 inclusive ACTIVE
        assertEquals(AssessmentStatus.ACTIVE, AssessmentProgression.statusOf(assessments[2], afterDnd))
        assertEquals(12, AssessmentProgression.pickWritable(assessments, afterDnd)?.targetHour)

        // 대기 화면이 4h에 머물러 있었다면 MISSED → FullRefresh 후 12h ACTIVE로
        assertEquals(
            WaitScreenRefreshAction.FullRefresh,
            AssessmentProgression.waitScreenRefreshAction(
                AssessmentProgression.statusOf(assessments[0], afterDnd)
            )
        )
    }

    @Test
    fun dndDisabled_doesNotSuppress() {
        val firedAt = epochAt(dayOffset = 0, hour = 1, minute = 0)
        assertFalse(
            ReminderDndAligner.isInDndAt(firedAt, 23 * 60, 7 * 60, enabled = false)
        )
    }

    @Test
    fun firedOutsideDnd_notSuppressed() {
        val firedAt = epochAt(dayOffset = 0, hour = 15, minute = 0)
        assertFalse(
            ReminderDndAligner.isInDndAt(firedAt, 23 * 60, 7 * 60)
        )
    }

    private fun assumeReleaseSchedule() {
        org.junit.Assume.assumeFalse(
            "릴리스 시점(시간) 스케줄에서만 의미 있음",
            AppConstants.USE_DEBUG_SHORT_TIMEPOINTS
        )
    }

    /** 로컬 타임존 기준 고정 시각 (테스트 재현용) */
    private fun epochAt(dayOffset: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.JULY)
            set(Calendar.DAY_OF_MONTH, 13 + dayOffset)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
