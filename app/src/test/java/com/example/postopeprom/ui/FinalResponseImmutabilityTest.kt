package com.example.postopeprom.ui

import androidx.room.Room
import com.example.postopeprom.data.PostOpRepository
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.data.model.AssessmentStatus
import com.example.postopeprom.notification.NotificationScheduler
import com.example.postopeprom.notification.PatientReminderSynchronizer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * P2-1: 환자 최종 제출은 immutable하며 중복 제출로 덮어써지지 않습니다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FinalResponseImmutabilityTest {

    private lateinit var db: AppDatabase
    private lateinit var vm: MainViewModel
    private val sid = "Welpass-821"
    private val assessmentId = "$sid-4"

    @Before
    fun setUp() {
        val app = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java)
            .allowMainThreadQueries().build()
        val repository = PostOpRepository(db)
        vm = MainViewModel(
            repository,
            db,
            NotificationScheduler(app),
            PatientReminderSynchronizer(app)
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun seedActiveAssessmentWithDraft(now: Long) = runBlocking {
        db.patientDao().upsert(
            PatientEntity(
                studyId = sid,
                patientRegistrationNumber = "88100002",
                surgeryEndTimeEpochMs = now - 4 * 60 * 60_000L,
                groupName = "Welpass",
                createdAtEpochMs = now - 4 * 60 * 60_000L,
                isDndEnabled = true
            )
        )
        // Target-hour-4 assessment whose ±1h window contains `now` → ACTIVE/writable.
        db.assessmentDao().upsertAll(
            listOf(
                AssessmentEntity(
                    assessmentId = assessmentId,
                    studyId = sid,
                    targetHour = 4,
                    plannedTimeEpochMs = now,
                    status = AssessmentStatus.ACTIVE,
                    patientFinalized = false
                )
            )
        )
        db.promResponseDao().upsert(
            PromResponseEntity(
                assessmentId = assessmentId,
                painRestNrs = 3,
                painMovementNrs = 4,
                nauseaScore = 1,
                freeText = null,
                isDraft = true,
                formOpenedAtEpochMs = now - 60_000L,
                submittedAtEpochMs = 0L
            )
        )
    }

    @Test
    fun final_submission_is_immutable_against_duplicate_submit() = runBlocking {
        val now = System.currentTimeMillis()
        seedActiveAssessmentWithDraft(now)

        // First finalize succeeds.
        assertTrue(vm.finalizePatientProm(assessmentId))
        val afterFirst = db.assessmentDao().getById(assessmentId)!!
        assertTrue(afterFirst.patientFinalized)
        assertEquals(AssessmentStatus.COMPLETED, afterFirst.status)
        val responseAfterFirst = db.promResponseDao().getByAssessmentId(assessmentId)!!
        assertFalse(responseAfterFirst.isDraft)
        assertNotNull(afterFirst.firstSubmittedAtEpochMs)
        val submittedAt = responseAfterFirst.submittedAtEpochMs
        val firstSubmittedAt = afterFirst.firstSubmittedAtEpochMs
        assertTrue(submittedAt > 0L)

        // Second finalize is a no-op: no re-submission, values unchanged.
        assertTrue(vm.finalizePatientProm(assessmentId))
        val afterSecond = db.assessmentDao().getById(assessmentId)!!
        val responseAfterSecond = db.promResponseDao().getByAssessmentId(assessmentId)!!
        assertEquals(submittedAt, responseAfterSecond.submittedAtEpochMs)
        assertEquals(firstSubmittedAt, afterSecond.firstSubmittedAtEpochMs)
        assertFalse(responseAfterSecond.isDraft)
    }
}
