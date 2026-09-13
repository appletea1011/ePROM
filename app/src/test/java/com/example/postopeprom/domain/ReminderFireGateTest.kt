package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

/**
 * 발화 시점 방해금지 시간 게이트 판정.
 * 창 만료 > 금지 시간 순으로 판정하며, 금지 시간이어도 화면 상태에는 영향이 없습니다.
 */
class ReminderFireGateTest {

    // ---- 기본 경로 ----

    @Test
    fun show_whenDndDisabled() {
        val decision = ReminderFireGate.decide(
            firedAtEpochMs = cal(0, 1, 0),
            windowEndInclusiveEpochMs = cal(0, 9, 0),
            isDndEnabled = false,
            dndStartMinuteOfDay = 23 * 60,
            dndEndMinuteOfDay = 7 * 60
        )
        assertEquals(ReminderFireDecision.Show, decision)
    }

    @Test
    fun show_whenOutsideDnd() {
        val decision = ReminderFireGate.decide(
            firedAtEpochMs = cal(0, 15, 0),
            windowEndInclusiveEpochMs = cal(0, 18, 0),
            isDndEnabled = true,
            dndStartMinuteOfDay = 23 * 60,
            dndEndMinuteOfDay = 7 * 60
        )
        assertEquals(ReminderFireDecision.Show, decision)
    }

    @Test
    fun dropExpired_whenFiredAfterWindowEnd_evenInsideDnd() {
        val decision = ReminderFireGate.decide(
            firedAtEpochMs = cal(0, 23, 30),
            windowEndInclusiveEpochMs = cal(0, 23, 0),
            isDndEnabled = true,
            dndStartMinuteOfDay = 23 * 60,
            dndEndMinuteOfDay = 7 * 60
        )
        assertEquals(ReminderFireDecision.DropExpired, decision)
    }

    // ---- 억제 + 재예약 ----

    @Test
    fun suppressAndResume_overnightDnd_firedAfterMidnight() {
        // 금지 23:00~07:00, 01:00 발화, 창 09:00까지 → 당일 07:00 재예약
        val decision = ReminderFireGate.decide(
            firedAtEpochMs = cal(0, 1, 0),
            windowEndInclusiveEpochMs = cal(0, 9, 0),
            isDndEnabled = true,
            dndStartMinuteOfDay = 23 * 60,
            dndEndMinuteOfDay = 7 * 60
        )
        assertEquals(
            ReminderFireDecision.SuppressAndResume(cal(0, 7, 0)),
            decision
        )
    }

    @Test
    fun suppressAndResume_overnightDnd_firedBeforeMidnight_resumesNextDay() {
        // 금지 23:00~07:00, 23:30 발화, 창 익일 08:00까지 → 익일 07:00 재예약
        val decision = ReminderFireGate.decide(
            firedAtEpochMs = cal(0, 23, 30),
            windowEndInclusiveEpochMs = cal(1, 8, 0),
            isDndEnabled = true,
            dndStartMinuteOfDay = 23 * 60,
            dndEndMinuteOfDay = 7 * 60
        )
        assertEquals(
            ReminderFireDecision.SuppressAndResume(cal(1, 7, 0)),
            decision
        )
    }

    @Test
    fun suppressAndResume_whenResumeExactlyAtWindowEnd() {
        // 재개 시각 == 창 종료(포함) → 재예약 허용
        val decision = ReminderFireGate.decide(
            firedAtEpochMs = cal(0, 1, 0),
            windowEndInclusiveEpochMs = cal(0, 7, 0),
            isDndEnabled = true,
            dndStartMinuteOfDay = 23 * 60,
            dndEndMinuteOfDay = 7 * 60
        )
        assertEquals(
            ReminderFireDecision.SuppressAndResume(cal(0, 7, 0)),
            decision
        )
    }

    @Test
    fun suppressDrop_whenResumePastWindowEnd() {
        // 금지 중 발화했지만 금지 종료(07:00)가 창(02:00) 밖 → 소리 없이 종료
        val decision = ReminderFireGate.decide(
            firedAtEpochMs = cal(0, 1, 0),
            windowEndInclusiveEpochMs = cal(0, 2, 0),
            isDndEnabled = true,
            dndStartMinuteOfDay = 23 * 60,
            dndEndMinuteOfDay = 7 * 60
        )
        assertEquals(ReminderFireDecision.SuppressDrop, decision)
    }

    // ---- 경계값 ----

    @Test
    fun suppress_whenFiredExactlyAtDndStart() {
        // 시작 시각은 금지 구간에 포함
        val decision = ReminderFireGate.decide(
            firedAtEpochMs = cal(0, 23, 0),
            windowEndInclusiveEpochMs = cal(1, 8, 0),
            isDndEnabled = true,
            dndStartMinuteOfDay = 23 * 60,
            dndEndMinuteOfDay = 7 * 60
        )
        assertEquals(
            ReminderFireDecision.SuppressAndResume(cal(1, 7, 0)),
            decision
        )
    }

    @Test
    fun show_whenFiredExactlyAtDndEnd() {
        // 종료 시각은 금지 구간에서 제외 → 즉시 울림
        val decision = ReminderFireGate.decide(
            firedAtEpochMs = cal(0, 7, 0),
            windowEndInclusiveEpochMs = cal(0, 9, 0),
            isDndEnabled = true,
            dndStartMinuteOfDay = 23 * 60,
            dndEndMinuteOfDay = 7 * 60
        )
        assertEquals(ReminderFireDecision.Show, decision)
    }

    @Test
    fun show_whenDndStartEqualsEnd_emptyWindow() {
        // 시작==종료는 빈 구간으로 취급(현재 DndPolicy 규칙) → 항상 울림
        val decision = ReminderFireGate.decide(
            firedAtEpochMs = cal(0, 3, 0),
            windowEndInclusiveEpochMs = cal(0, 9, 0),
            isDndEnabled = true,
            dndStartMinuteOfDay = 7 * 60,
            dndEndMinuteOfDay = 7 * 60
        )
        assertEquals(ReminderFireDecision.Show, decision)
    }

    @Test
    fun suppressDrop_whenResumeAfterDndDisabled() {
        val decision = ReminderFireGate.decide(
            firedAtEpochMs = cal(0, 1, 0),
            windowEndInclusiveEpochMs = cal(0, 9, 0),
            isDndEnabled = true,
            dndStartMinuteOfDay = 23 * 60,
            dndEndMinuteOfDay = 7 * 60,
            resumeAfterDnd = false
        )
        assertEquals(ReminderFireDecision.SuppressDrop, decision)
    }

    @Test
    fun suppressAndResume_sameDayDnd() {
        // 낮 시간 금지 10:00~15:00 (검사·수면 등), 12:00 발화 → 15:00 재예약
        val decision = ReminderFireGate.decide(
            firedAtEpochMs = cal(0, 12, 0),
            windowEndInclusiveEpochMs = cal(0, 18, 0),
            isDndEnabled = true,
            dndStartMinuteOfDay = 10 * 60,
            dndEndMinuteOfDay = 15 * 60
        )
        assertEquals(
            ReminderFireDecision.SuppressAndResume(cal(0, 15, 0)),
            decision
        )
    }

    private fun cal(dayOffset: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.JULY)
            set(Calendar.DAY_OF_MONTH, 13 + dayOffset)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
