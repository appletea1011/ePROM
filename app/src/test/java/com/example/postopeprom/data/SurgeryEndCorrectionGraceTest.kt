package com.example.postopeprom.data

import androidx.room.Room
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.local.entity.NotificationJobEntity
import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.data.model.AppConstants
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 2026-10-06 연구자 결정: 수술 종료 시각 입력 실수에 대비해, 첫 설문 창이 이미 열렸더라도
 * 활성화 후 30분 안이고 환자가 수술후 설문에 아무 기록도 남기지 않았으면 고칠 수 있습니다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SurgeryEndCorrectionGraceTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: PostOpRepository
    private val sid = "Welpass-031"
    private val activatedAt = 1_800_000_000_000L
    private val minute = 60_000L
    private val hour = 60 * minute

    /** 수술 종료를 3시간 30분 전으로 넣어, 활성화 때 이미 첫 창(T0 + 3h)이 열린 환자. */
    private val wrongT0 = activatedAt - 3 * hour - 30 * minute

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = PostOpRepository(db)
        runBlocking {
            repo.enrollPatient(sid, "99999999", activatedAt - hour, true, 1380, 420)
            val preop = db.assessmentDao().getByStudyAndHour(sid, AppConstants.PREOP_BASELINE_TARGET_HOUR)!!
            db.assessmentDao().update(preop.copy(patientFinalized = true, firstSubmittedAtEpochMs = activatedAt - 50 * minute))
            repo.recordOnboarding(sid, 1, activatedAt - 40 * minute)
            assertEquals(ActivationResult.Ok, repo.activatePostoperative(sid, wrongT0, activatedAt))
        }
    }

    @After fun tearDown() = db.close()

    private suspend fun firstPostop() = db.assessmentDao().getByStudyAndHour(sid, AppConstants.TARGET_HOURS.min())!!

    @Test fun correction_within_thirty_minutes_moves_every_timepoint_and_reopens_the_alarm_choice() = runBlocking {
        repo.lockReminderSlotSelection(sid, AppConstants.TARGET_HOURS.min())
        val fixedT0 = activatedAt - 2 * hour

        assertEquals(ActivationResult.Ok, repo.updateSurgeryEndForStudy(sid, fixedT0, activatedAt + 29 * minute))

        assertEquals(fixedT0, repo.getPatient(sid)!!.surgeryEndTimeEpochMs)
        db.assessmentDao().listAssessmentsForStudy(sid)
            .filter { it.targetHour != AppConstants.PREOP_BASELINE_TARGET_HOUR }
            .forEach { assertEquals(fixedT0 + AppConstants.targetOffsetMillis(it.targetHour), it.plannedTimeEpochMs) }
        val slot = db.patientReminderSlotDao().get(sid, AppConstants.TARGET_HOURS.min())!!
        assertFalse(slot.selectionLocked)
        assertEquals(
            AppConstants.reminderOptionTriggerEpochMs(firstPostop().plannedTimeEpochMs, slot.targetHour, slot.slotIndex),
            slot.confirmedTriggerEpochMs
        )
        assertEquals(wrongT0, db.patientDao().listSurgeryEndChanges(sid).single().previousSurgeryEndEpochMs)
    }

    /** 환자 화면에 설문이 뜨기만 해도 빈 초안(열린 시각만)이 생깁니다. 답이 없으면 기록으로 보지 않습니다(에뮬레이터 확인). */
    @Test fun an_opened_but_unanswered_form_does_not_block_the_correction() = runBlocking {
        val first = firstPostop()
        db.promResponseDao().upsert(
            PromResponseEntity(
                assessmentId = first.assessmentId,
                freeText = null,
                isDraft = true,
                formOpenedAtEpochMs = activatedAt + minute
            )
        )
        assertFalse(repo.hasPostoperativePatientRecord(sid))
        assertEquals(ActivationResult.Ok, repo.updateSurgeryEndForStudy(sid, activatedAt - 2 * hour, activatedAt + 5 * minute))
        // 새 창에서 다시 열 때 옛 창의 열린 시각이 작성 시간에 섞이지 않게 빈 초안은 지웁니다.
        assertNull(db.promResponseDao().getByAssessmentId(first.assessmentId))
    }

    /** 옛 창에서 울린 알람은 기록에 남지만, 표의 알람 횟수는 지금 창 기준으로만 셉니다. */
    @Test fun alarm_counts_follow_the_current_window_while_old_alarm_rows_stay() = runBlocking {
        val first = firstPostop()
        repo.logNotificationEvent(first.assessmentId, activatedAt, activatedAt + minute, NotificationJobEntity.STATUS_SHOWN)

        assertEquals(ActivationResult.Ok, repo.updateSurgeryEndForStudy(sid, activatedAt - 2 * hour, activatedAt + 5 * minute))
        val moved = firstPostop()
        val newWindowStart = AppConstants.windowStartEpochMs(moved.plannedTimeEpochMs, moved.targetHour)
        repo.logNotificationEvent(first.assessmentId, newWindowStart, newWindowStart, NotificationJobEntity.STATUS_SHOWN)

        val shownRows = db.notificationJobDao().getByAssessmentId(first.assessmentId)
            .filter { it.status == NotificationJobEntity.STATUS_SHOWN }
        assertEquals(2, shownRows.size)
        val row = repo.buildExportRows("test").single { it.assessment.assessmentId == first.assessmentId }
        assertEquals(1, row.alarmShownCount)
    }

    @Test fun locked_after_thirty_minutes() = runBlocking {
        val result = repo.updateSurgeryEndForStudy(sid, activatedAt - 2 * hour, activatedAt + 30 * minute)
        assertTrue(result is ActivationResult.Failed)
        assertEquals(wrongT0, repo.getPatient(sid)!!.surgeryEndTimeEpochMs)
    }

    @Test fun locked_once_the_patient_has_started_or_submitted_a_postoperative_survey() = runBlocking {
        val first = firstPostop()
        db.promResponseDao().upsert(
            PromResponseEntity(assessmentId = first.assessmentId, freeText = null, painRestNrs = 3, isDraft = true)
        )
        assertTrue(repo.hasPostoperativePatientRecord(sid))
        assertTrue(repo.updateSurgeryEndForStudy(sid, activatedAt - 2 * hour, activatedAt + 5 * minute) is ActivationResult.Failed)

        db.promResponseDao().deleteByAssessmentId(first.assessmentId)
        assertFalse(repo.hasPostoperativePatientRecord(sid))
        db.assessmentDao().update(first.copy(patientFinalized = true, firstSubmittedAtEpochMs = activatedAt + minute))
        assertTrue(repo.updateSurgeryEndForStudy(sid, activatedAt - 2 * hour, activatedAt + 5 * minute) is ActivationResult.Failed)
        assertEquals(wrongT0, repo.getPatient(sid)!!.surgeryEndTimeEpochMs)
        assertTrue(db.patientDao().listSurgeryEndChanges(sid).isEmpty())
    }
}
