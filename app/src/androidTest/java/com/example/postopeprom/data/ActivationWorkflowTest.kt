package com.example.postopeprom.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.ActivationFailureReason
import com.example.postopeprom.domain.T0ActivationStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ActivationWorkflowTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: PostOpRepository

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PostOpRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun activation_creates_exactly_twelve_postop_assessments() = runBlocking {
        seedPreop("Welpass-101", "11111111")
        assertEquals(0, postopCount("Welpass-101"))
        val activated = repository.activatePostoperative("Welpass-101", 2_000_000L, 3_000L)
        assertTrue(activated is ActivationResult.Ok)
        assertEquals(AppConstants.TARGET_HOURS.size, postopCount("Welpass-101"))
        assertEquals(
            T0ActivationStatus.Activated.code,
            db.patientDao().getByStudyId("Welpass-101")?.t0ActivationStatus
        )
    }

    @Test
    fun not_activated_keeps_preop_and_creates_no_schedule() = runBlocking {
        seedPreop("Welpass-102", "22222222")
        val result = repository.doNotActivatePostoperative(
            "Welpass-102",
            ActivationFailureReason.IcuAdmission,
            null,
            4_000L
        )
        assertTrue(result is ActivationResult.Ok)
        assertEquals(0, postopCount("Welpass-102"))
        assertEquals(1, db.assessmentDao().listAssessmentsForStudy("Welpass-102").size)
        assertTrue(repository.listHandoffCandidates().none { it.studyId == "Welpass-102" })
        val patient = db.patientDao().getByStudyId("Welpass-102")!!
        assertEquals(T0ActivationStatus.NotActivated.code, patient.t0ActivationStatus)
        assertEquals(true, patient.activationScreenFailure)
    }

    @Test
    fun onboarding_level_4_blocks_activate() = runBlocking {
        seedPreop("Welpass-103", "33333333")
        repository.recordOnboarding("Welpass-103", 4, 0, 10, 5_000L)
        val result = repository.activatePostoperative("Welpass-103", 2_000_000L, 6_000L)
        assertTrue(result is ActivationResult.Failed)
        assertEquals(0, postopCount("Welpass-103"))
    }

    @Test
    fun all_failure_reasons_store_optional_other_text() = runBlocking {
        ActivationFailureReason.entries.forEachIndexed { index, reason ->
            val sid = "Welpass-${200 + index}"
            seedPreop(sid, "${40000000 + index}")
            val result = repository.doNotActivatePostoperative(
                sid,
                reason,
                if (reason == ActivationFailureReason.Other) "자유" else null,
                7_000L
            )
            assertTrue(result is ActivationResult.Ok)
            val stored = db.patientDao().getByStudyId(sid)!!
            assertEquals(reason.code, stored.activationFailureReason)
            if (reason == ActivationFailureReason.Other) {
                assertEquals("자유", stored.activationFailureOtherText)
            }
        }
    }

    private suspend fun seedPreop(studyId: String, reg: String) {
        repository.enrollPatient(studyId, reg, 1_000L, true, 1380, 420)
        repository.recordOnboarding(studyId, 1, 0, 30, 1_100L)
        val preop = db.assessmentDao().getByStudyAndHour(studyId, AppConstants.PREOP_BASELINE_TARGET_HOUR)!!
        db.assessmentDao().update(preop.copy(patientFinalized = true, firstSubmittedAtEpochMs = 1_200L))
    }

    private suspend fun postopCount(studyId: String): Int =
        db.assessmentDao().listAssessmentsForStudy(studyId)
            .count { it.targetHour != AppConstants.PREOP_BASELINE_TARGET_HOUR }
}
