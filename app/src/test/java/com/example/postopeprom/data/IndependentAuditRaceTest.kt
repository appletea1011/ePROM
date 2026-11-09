package com.example.postopeprom.data

import androidx.room.Room
import com.example.postopeprom.data.export.AnalysisProvenance
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.local.entity.AppSessionEntity
import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.OutpatientUsabilityAnswers
import com.example.postopeprom.domain.PatientExperienceAdminContext
import com.example.postopeprom.domain.PatientExperienceCompletionStatus
import com.example.postopeprom.domain.QuestionnaireTelemetryState
import com.example.postopeprom.domain.StudyDiscontinuationReason
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 2026-09-29 독립 감사에서 확인한 읽기→쓰기 경합과 비원자적 상태 전이.
 * 훅으로 읽기와 쓰기 사이를 멈춰 경합 순서를 고정합니다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class IndependentAuditRaceTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: PostOpRepository
    private val now = 1_800_000_000_000L
    private val sid = "ePROM-001"

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = PostOpRepository(db)
    }

    @After fun tearDown() = db.close()

    @Test fun stale_outpatient_autosave_cannot_reopen_a_submitted_visit() = runBlocking {
        val started = repo.startOutpatientVisit("99999999", 60, "F", now, now)
        val visitId = (started as StartOutpatientVisitResult.Ok).session.visitId
        val reached = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        repo.outpatientDraftBeforeWrite = { reached.complete(Unit); gate.await() }
        val autosave = async(Dispatchers.Default) {
            repo.saveOutpatientVisitDraft(visitId, List(15) { 7 }, 8, now + 1)
        }
        reached.await()
        repo.outpatientDraftBeforeWrite = null
        val submit = async(Dispatchers.Default) {
            repo.finalizeOutpatientVisit(
                visitId, List(15) { 7 }, 8, now + 2, OutpatientUsabilityAnswers.complete()
            )
        }
        withTimeoutOrNull(500) { submit.await() }
        gate.complete(Unit)
        autosave.await()
        assertTrue(submit.await())
        val visit = db.outpatientQorVisitDao().getById(visitId)!!
        assertFalse("submitted visit went back to draft", visit.isDraft)
        assertEquals(now + 2, visit.submittedAtEpochMs)
        assertEquals(listOf(visitId), repo.listSubmittedOutpatientVisits().map { it.visitId })
        assertEquals(listOf(visitId), repo.loadPatientListExportSnapshot("test").outpatientVisits.map { it.visitId })
    }

    @Test fun stale_telemetry_write_cannot_undo_a_final_submission() = runBlocking {
        val assessmentId = seedWardDraft(hour = 4)
        val reached = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        repo.telemetryBeforeWrite = { reached.complete(Unit); gate.await() }
        val telemetry = async(Dispatchers.Default) {
            repo.saveQuestionnaireTelemetry(
                assessmentId,
                QuestionnaireTelemetryState(openEpochMs = now - 900, firstResponseEpochMs = now - 800)
            )
        }
        reached.await()
        repo.telemetryBeforeWrite = null
        val submit = async(Dispatchers.Default) { repo.commitFinalProm(assessmentId, now, 500) }
        withTimeoutOrNull(500) { submit.await() }
        gate.complete(Unit)
        telemetry.await()
        assertTrue(submit.await())
        val assessment = db.assessmentDao().getById(assessmentId)!!
        assertTrue("final submission was overwritten", assessment.patientFinalized)
        assertEquals(now - 900, assessment.questionnaireOpenDatetimeEpochMs)
        assertFalse(db.promResponseDao().getByAssessmentId(assessmentId)!!.isDraft)
        assertTrue(repo.loadAnalysisExportSnapshot("test").rows.any { it.assessment.assessmentId == assessmentId })
    }

    @Test fun activation_rolls_back_when_schedule_insert_fails() = runBlocking {
        seedHandoffCandidate()
        db.openHelper.writableDatabase.execSQL(
            """CREATE TRIGGER fail_8h BEFORE INSERT ON assessments WHEN NEW.target_hour = 8
            BEGIN SELECT RAISE(ABORT, 'injected schedule failure'); END"""
        )
        try {
            repo.activatePostoperative(sid, now - 3_600_000, now)
            fail("must throw")
        } catch (_: android.database.sqlite.SQLiteException) { }
        val patient = repo.getPatient(sid)!!
        assertNull(patient.t0ActivationStatus)
        assertEquals(0L, patient.surgeryEndTimeEpochMs)
        assertEquals(
            listOf(AppConstants.PREOP_BASELINE_TARGET_HOUR),
            db.assessmentDao().listAssessmentsForStudy(sid).map { it.targetHour }
        )
        assertNull(db.patientReminderSlotDao().get(sid, 4))
        assertEquals(listOf(sid), repo.listHandoffCandidates().map { it.studyId })

        db.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_8h")
        assertEquals(ActivationResult.Ok, repo.activatePostoperative(sid, now - 3_600_000, now))
        assertEquals(
            listOf(AppConstants.PREOP_BASELINE_TARGET_HOUR) + AppConstants.TARGET_HOURS,
            db.assessmentDao().listAssessmentsForStudy(sid).map { it.targetHour }
        )
    }

    @Test fun dnd_change_rolls_back_patient_row_when_history_insert_fails() = runBlocking {
        repo.enrollPatient(sid, "99999999", now, true, 1380, 420)
        val before = repo.getPatient(sid)!!
        db.openHelper.writableDatabase.execSQL(
            """CREATE TRIGGER fail_history BEFORE INSERT ON notification_policy_history
            BEGIN SELECT RAISE(ABORT, 'injected history failure'); END"""
        )
        try {
            repo.updatePatientDnd(sid, "admin", "daily_visit_adjustment", 1320, 360, true, now + 1)
            fail("must throw")
        } catch (_: android.database.sqlite.SQLiteException) { }
        assertEquals(before, repo.getPatient(sid))
        assertEquals(1, db.sessionDao().listPolicyHistoryForStudy(sid).size)
    }

    @Test fun missing_reason_never_touches_a_final_submission() = runBlocking {
        val assessmentId = seedWardDraft(hour = 4)
        assertTrue(repo.commitFinalProm(assessmentId, now, null))
        val finalized = db.assessmentDao().getById(assessmentId)!!
        repo.setMissingReason(assessmentId, "refused")
        assertEquals(finalized, db.assessmentDao().getById(assessmentId))
    }

    /** 2026-09-29 연구자 확정: 그날 「이번만 거부」한 QoR 시점도 퇴원 구제 대상이다. */
    @Test fun qor_refused_earlier_that_day_is_still_offered_for_discharge_rescue() = runBlocking {
        seedHandoffCandidate()
        val surgeryEnd = now - 30L * 3_600_000
        assertEquals(ActivationResult.Ok, repo.activatePostoperative(sid, surgeryEnd, now))
        db.sessionDao().upsertAppSession(AppSessionEntity(lockedStudyId = sid, isPatientLocked = true))
        val qor24 = db.assessmentDao().getByStudyAndHour(sid, 24)!!
        repo.setMissingReason(qor24.assessmentId, "refused")
        assertEquals(24, repo.findDischargeQorRescueHour(sid, qor24.plannedTimeEpochMs))
        assertEquals(
            StudyDiscontinuationOutcome.Completed,
            repo.confirmStudyDiscontinuation(
                sid, StudyDiscontinuationReason.Discharge, qor24.plannedTimeEpochMs, 24, List(15) { 6 }
            )
        )
        val rescued = db.assessmentDao().getById(qor24.assessmentId)!!
        assertTrue(rescued.preDischargeQorRescue)
        assertFalse(rescued.patientFinalized)
        assertEquals("refused", rescued.missingReason)
        assertEquals(qor24.plannedTimeEpochMs, rescued.qorRescueSubmittedAtEpochMs)
    }

    @Test fun double_tapped_discontinuation_is_recorded_once() = runBlocking {
        seedHandoffCandidate()
        assertEquals(ActivationResult.Ok, repo.activatePostoperative(sid, now - 3_600_000, now))
        db.sessionDao().upsertAppSession(AppSessionEntity(lockedStudyId = sid, isPatientLocked = true))
        val start = CompletableDeferred<Unit>()
        val taps = (0..1).map { i -> async(Dispatchers.Default) {
            start.await()
            repo.confirmStudyDiscontinuation(sid, StudyDiscontinuationReason.PatientRequest, now + i, null, null)
        } }
        start.complete(Unit)
        taps.awaitAll()
        val events = db.feasibilityEventDao().listFollowUp(sid)
        assertEquals("follow_up rows", 1, events.size)
        assertEquals(events.single().eventDatetimeEpochMs, repo.getPatient(sid)!!.withdrawnAtEpochMs)
    }

    @Test fun exported_room_schema_version_matches_the_open_database() {
        val opened = db.openHelper.readableDatabase.version
        assertEquals(opened, AppDatabase.SCHEMA_VERSION)
        assertEquals(opened, AnalysisProvenance("id", "t", "Asia/Seoul", "1.85").roomSchemaVersion)
    }

    @Test fun activation_rejects_t0_typos_without_writing_anything() = runBlocking {
        seedHandoffCandidate()
        val hour = 3_600_000L
        for (badT0 in listOf(now + 5 * hour, now - 80 * hour)) {
            assertTrue(repo.activatePostoperative(sid, badT0, now) is ActivationResult.Failed)
            assertNull(repo.getPatient(sid)!!.t0ActivationStatus)
            assertEquals(0L, repo.getPatient(sid)!!.surgeryEndTimeEpochMs)
        }
        assertEquals(ActivationResult.Ok, repo.activatePostoperative(sid, now + 4 * hour, now))
    }

    /** WP-2: 활성화 뒤 T0 수정도 같은 범위 규칙을 쓰고, 이전·새 값을 기록해 보내기에 남깁니다. */
    @Test fun t0_change_is_range_checked_recorded_exported_and_deleted_with_the_patient() = runBlocking {
        seedHandoffCandidate()
        val hour = 3_600_000L
        val t0 = now - 2 * hour
        assertEquals(ActivationResult.Ok, repo.activatePostoperative(sid, t0, now))

        assertEquals(ActivationResult.Ok, repo.updateSurgeryEndForStudy(sid, t0, now + 1))
        assertTrue("same value is not a change", db.patientDao().listSurgeryEndChanges(sid).isEmpty())

        for (bad in listOf(now + 5 * hour, now - 80 * hour)) {
            assertTrue(repo.updateSurgeryEndForStudy(sid, bad, now + 2) is ActivationResult.Failed)
        }
        assertEquals(t0, repo.getPatient(sid)!!.surgeryEndTimeEpochMs)
        assertTrue(db.patientDao().listSurgeryEndChanges(sid).isEmpty())

        val corrected = t0 - 30 * 60_000L
        assertEquals(ActivationResult.Ok, repo.updateSurgeryEndForStudy(sid, corrected, now + 3))
        val change = db.patientDao().listSurgeryEndChanges(sid).single()
        assertEquals(t0, change.previousSurgeryEndEpochMs)
        assertEquals(corrected, change.newSurgeryEndEpochMs)
        assertEquals(now + 3, change.changedAtEpochMs)
        assertEquals(corrected + 4 * hour, db.assessmentDao().getByStudyAndHour(sid, 4)!!.plannedTimeEpochMs)

        val side = repo.loadAnalysisSideDatasets()
        assertEquals(listOf(change), side.surgeryEndChanges)
        val json = com.example.postopeprom.data.export.JsonExporter(appVersion = "test")
            .export(emptyList(), emptyList(), "", side)
        assertTrue(json.contains("\"surgery_end_changes\""))
        assertTrue(json.contains(change.historyId))

        assertTrue(repo.deleteStudyPayloadAndClearSessionLockIfNeeded(sid))
        assertTrue(db.patientDao().listAllSurgeryEndChanges().isEmpty())
    }

    /**
     * T0 수정은 저장된 T0의 첫 설문 창이 열리기 전까지(2026-09-29), 응답이 없으면 활성화 후 30분까지(2026-10-06) 됩니다.
     * 그 전에는 제출·거부가 없으므로 모든 수술후 시점을 새 T0로 옮깁니다.
     */
    @Test fun t0_change_moves_every_timepoint_and_locks_once_the_first_window_opens() = runBlocking {
        seedHandoffCandidate()
        val hour = 3_600_000L
        val t0 = now - 2 * hour // 첫 창은 now + 1h에 열림
        assertEquals(ActivationResult.Ok, repo.activatePostoperative(sid, t0, now))

        // 새 T0 기준으로는 첫 창이 이미 열렸어도, 저장된 T0 기준으로 열리기 전이면 고칠 수 있습니다.
        val earlier = now - 3 * hour - 30 * 60_000L
        assertEquals(ActivationResult.Ok, repo.updateSurgeryEndForStudy(sid, earlier, now))
        for (h in AppConstants.TARGET_HOURS) {
            assertEquals(earlier + h * hour, db.assessmentDao().getByStudyAndHour(sid, h)!!.plannedTimeEpochMs)
        }

        // 저장된 T0의 첫 창이 열렸고 활성화 후 30분(2026-10-06 유예)도 지나 다시 고칠 수 없고 아무것도 쓰지 않습니다.
        val locked = repo.updateSurgeryEndForStudy(sid, t0, now + 30 * 60_000L)
        assertTrue(locked is ActivationResult.Failed)
        assertEquals(earlier, repo.getPatient(sid)!!.surgeryEndTimeEpochMs)
        assertEquals(earlier + 4 * hour, db.assessmentDao().getByStudyAndHour(sid, 4)!!.plannedTimeEpochMs)
        assertEquals(1, db.patientDao().listSurgeryEndChanges(sid).size)
    }

    @Test fun t0_change_is_refused_after_study_discontinuation() = runBlocking {
        seedHandoffCandidate()
        val t0 = now - 60 * 60_000L
        assertEquals(ActivationResult.Ok, repo.activatePostoperative(sid, t0, now))
        repo.confirmStudyDiscontinuation(sid, StudyDiscontinuationReason.PatientRequest, now + 1, null, null)
        val planned4h = db.assessmentDao().getByStudyAndHour(sid, 4)!!.plannedTimeEpochMs

        assertTrue(repo.updateSurgeryEndForStudy(sid, t0 - 30 * 60_000L, now + 2) is ActivationResult.Failed)
        assertEquals(t0, repo.getPatient(sid)!!.surgeryEndTimeEpochMs)
        assertEquals(planned4h, db.assessmentDao().getByStudyAndHour(sid, 4)!!.plannedTimeEpochMs)
        assertTrue(db.patientDao().listSurgeryEndChanges(sid).isEmpty())
    }

    /**
     * 나가기 확인창의 「저장」은 특이사항·구두의견·방해금지·도움 수준을 한꺼번에 저장합니다.
     * 환자 행을 읽고 다시 쓰는 저장끼리 서로의 변경을 지우면 안 됩니다(에뮬레이터에서 방해금지가 사라진 사례).
     */
    @Test fun concurrent_patient_field_saves_do_not_overwrite_each_other() = runBlocking {
        seedHandoffCandidate()
        repeat(15) { i ->
            val start = CompletableDeferred<Unit>()
            val jobs = listOf(
                async(Dispatchers.Default) { start.await(); repo.updateStaffNote(sid, "note-$i") },
                async(Dispatchers.Default) {
                    start.await()
                    repo.updatePatientDnd(sid, "admin", "test", i, 420, true, now + i)
                },
                async(Dispatchers.Default) {
                    start.await()
                    repo.recordPatientExperience(
                        sid, "px-$i", PatientExperienceCompletionStatus.Completed, null,
                        PatientExperienceAdminContext.entries.first(), now + i
                    )
                },
                async(Dispatchers.Default) { start.await(); repo.recordOnboarding(sid, i % 4, now + i) }
            )
            start.complete(Unit)
            jobs.awaitAll()
            val p = repo.getPatient(sid)!!
            assertEquals("note-$i", p.staffNote)
            assertEquals(i, p.dndStartMinuteOfDay)
            assertEquals("px-$i", p.patientExperienceComment)
            assertEquals(i % 4, p.onboardingAssistanceLevel)
        }
    }

    private suspend fun seedHandoffCandidate() {
        repo.enrollPatient(sid, "99999999", now - 10_000, false, 1380, 420)
        val preop = db.assessmentDao().getByStudyAndHour(sid, AppConstants.PREOP_BASELINE_TARGET_HOUR)!!
        db.assessmentDao().update(preop.copy(patientFinalized = true, firstSubmittedAtEpochMs = now - 9_000))
        assertEquals(ActivationResult.Ok, repo.recordOnboarding(sid, 1, now - 8_000))
    }

    private suspend fun seedWardDraft(hour: Int): String {
        repo.enrollPatient(sid, "99999999", now - 1000, false, 1380, 420)
        val a = AssessmentEntity("$sid-$hour", sid, hour, now)
        db.assessmentDao().upsertAll(listOf(a))
        db.sessionDao().upsertAppSession(AppSessionEntity(lockedStudyId = sid, isPatientLocked = true))
        db.promResponseDao().upsert(
            PromResponseEntity(
                assessmentId = a.assessmentId, freeText = null, isDraft = true,
                painRestNrs = 2, painMovementNrs = 3, nauseaScore = 0, sedationScore = 0,
                dizzinessScore = 0, vomitingAnswered = true, bowelGasAnswered = true,
                formOpenedAtEpochMs = now - 1000
            )
        )
        return a.assessmentId
    }
}
