package com.example.postopeprom.data

import androidx.room.Room
import com.example.postopeprom.data.export.JsonExporter
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.local.entity.AppSessionEntity
import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.data.model.AppConstants
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 2026-10-01 연구자 결정: 활성화된 환자의 Study ID(연구 이름 포함)는 첫 설문 창이 열리기 전까지 고칠 수 있고,
 * 이전·새 ID를 기록해 분석 JSON `study_id_changes`로 내보냅니다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StudyIdChangeTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: PostOpRepository
    private val old = "Welpass-012"
    private val new = "Maxigesic-021"
    private val now = 1_800_000_000_000L
    private val hour = 3_600_000L

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = PostOpRepository(db)
    }

    @After fun tearDown() = db.close()

    /** 수술전 제출, 도움 수준, 활성화(첫 창은 now + 1h에 열림), 연결까지 마친 환자. */
    private suspend fun seedActivated(sid: String = old, reg: String = "99999999") {
        repo.enrollPatient(sid, reg, now - 10_000, true, 1380, 420)
        val preop = db.assessmentDao().getByStudyAndHour(sid, AppConstants.PREOP_BASELINE_TARGET_HOUR)!!
        db.assessmentDao().update(preop.copy(patientFinalized = true, firstSubmittedAtEpochMs = now - 9_000))
        db.promResponseDao().upsert(
            PromResponseEntity(assessmentId = preop.assessmentId, freeText = null, painRestNrs = 4, isDraft = false)
        )
        repo.recordOnboarding(sid, 1, now - 8_000)
        assertEquals(ActivationResult.Ok, repo.activatePostoperative(sid, now - 2 * hour, now - 7_000))
        db.sessionDao().upsertAppSession(AppSessionEntity(lockedStudyId = sid, isPatientLocked = true))
    }

    @Test fun rename_moves_every_row_and_is_recorded_and_exported() = runBlocking {
        seedActivated()
        val rowsBefore = db.assessmentDao().listAssessmentsForStudy(old).size

        assertEquals(ActivationResult.Ok, repo.changeStudyId(old, new, now))

        assertNull(repo.getPatient(old))
        val p = repo.getPatient(new)!!
        assertEquals("Maxigesic", p.groupName)
        assertEquals("99999999", p.patientRegistrationNumber)
        assertTrue(db.assessmentDao().listAssessmentsForStudy(old).isEmpty())
        val rows = db.assessmentDao().listAssessmentsForStudy(new)
        assertEquals(rowsBefore, rows.size)
        assertTrue(rows.all { it.assessmentId.startsWith("$new-") })
        val preop = rows.single { it.targetHour == AppConstants.PREOP_BASELINE_TARGET_HOUR }
        assertTrue(preop.patientFinalized)
        assertEquals(4, db.promResponseDao().getByAssessmentId(preop.assessmentId)!!.painRestNrs)
        assertNull(db.promResponseDao().getByAssessmentId("$old-${AppConstants.PREOP_BASELINE_TARGET_HOUR}"))
        assertEquals(new, repo.getLockedStudyId())
        assertTrue(db.sessionDao().listAllPolicyHistory().all { it.studyId != old })

        val change = db.patientDao().listStudyIdChanges(new).single()
        assertEquals(old, change.previousStudyId)
        assertEquals(new, change.newStudyId)
        assertEquals("Welpass", change.previousGroupName)
        assertEquals("Maxigesic", change.newGroupName)
        assertEquals(now, change.changedAtEpochMs)

        val json = JsonExporter(appVersion = "test").export(emptyList(), emptyList(), "", repo.loadAnalysisSideDatasets())
        assertTrue(json.contains("\"study_id_changes\""))
        assertTrue(json.contains("\"previous_study_id\": \"$old\""))

        // 환자를 지우면 변경 기록도 함께 지웁니다.
        assertTrue(repo.deleteStudyPayloadAndClearSessionLockIfNeeded(new))
        assertTrue(db.patientDao().listAllStudyIdChanges().isEmpty())
    }

    @Test fun second_rename_keeps_the_whole_chain_under_the_current_id() = runBlocking {
        seedActivated()
        assertEquals(ActivationResult.Ok, repo.changeStudyId(old, new, now))
        assertEquals(ActivationResult.Ok, repo.changeStudyId(new, "Maxigesic-022", now + 1))
        val chain = db.patientDao().listStudyIdChanges("Maxigesic-022")
        assertEquals(listOf(old, new), chain.map { it.previousStudyId })
    }

    @Test fun refused_after_first_window_opens_for_taken_or_retired_ids_and_bad_format() = runBlocking {
        seedActivated()
        seedActivated(sid = "Welpass-013", reg = "99999998")

        assertTrue(repo.changeStudyId(old, "Welpass-013", now) is ActivationResult.Failed)
        assertTrue(repo.changeStudyId(old, "엉터리", now) is ActivationResult.Failed)
        // 첫 창(T0 + 3h = now + 1h)이 열린 뒤에는 고칠 수 없습니다.
        assertTrue(repo.changeStudyId(old, new, now + hour) is ActivationResult.Failed)
        assertNotNull(repo.getPatient(old))
        assertTrue(db.patientDao().listAllStudyIdChanges().isEmpty())

        // 한 번 버린 ID는 다른 환자에게 다시 쓰지 않습니다(예전 보내기 파일과 섞이지 않게).
        assertEquals(ActivationResult.Ok, repo.changeStudyId(old, new, now))
        assertTrue(repo.isRetiredStudyId(old))
        assertTrue(repo.changeStudyId("Welpass-013", old, now) is ActivationResult.Failed)
        assertFalse(repo.nextSerialForStudy("Welpass") == 12)
    }
}
