package com.example.postopeprom.data

import androidx.room.Room
import com.example.postopeprom.data.export.ExportStatus
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.data.model.AssessmentStatus
import com.example.postopeprom.domain.MissingReason
import com.example.postopeprom.domain.OutpatientUsabilityAnswers
import com.example.postopeprom.domain.StudyDiscontinuationReason
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 퇴원 화면이 호출하는 [PostOpRepository.discontinueStudy]만 실행합니다.
 * 병동 태블릿 DB는 사용하지 않습니다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DischargeMissingReasonPathTest {
    private val seoul = ZoneId.of("Asia/Seoul")
    private lateinit var db: AppDatabase
    private lateinit var repository: PostOpRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PostOpRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun discharge_after_8h_stamps_discharged_on_unsubmitted_4h() = runBlocking {
        val studyId = "Maxigesic-901"
        val surgeryEnd = at(2026, 9, 1, 9, 0)
        val dischargeAt = at(2026, 9, 1, 18, 0)
        repository.enrollPatient(
            studyId = studyId,
            patientRegistrationNumber = "90000002",
            nowMs = at(2026, 8, 31, 16, 0),
            isDndEnabled = true,
            dndStartMinuteOfDay = 23 * 60,
            dndEndMinuteOfDay = 7 * 60
        )
        val patient = repository.getPatient(studyId)!!
        val preop = repository.ensurePreopSurveySession(patient.patientRegistrationNumber, at(2026, 8, 31, 16, 10))
            as EnsurePreopResult.Ok
        finalize(preop.session.assessmentId, at(2026, 8, 31, 16, 20))
        assertEquals(ActivationResult.Ok, repository.recordOnboarding(studyId, 0, at(2026, 8, 31, 16, 25)))
        repository.recordSelfEfficacy(studyId, 4, at(2026, 8, 31, 16, 25))
        assertEquals(
            ActivationResult.Ok,
            repository.activatePostoperative(studyId, surgeryEnd, at(2026, 9, 1, 9, 10))
        )
        val hour8 = db.assessmentDao().getByStudyAndHour(studyId, 8)!!
        finalize(hour8.assessmentId, at(2026, 9, 1, 17, 15))

        val ok = repository.discontinueStudy(
            studyId = studyId,
            reason = StudyDiscontinuationReason.Discharge,
            withdrawnAtEpochMs = dischargeAt,
            exitSurveyRefused = true,
            usability = OutpatientUsabilityAnswers.EMPTY,
            dischargeEpochMs = dischargeAt
        )
        assertTrue(ok)

        val four = db.assessmentDao().getByStudyAndHour(studyId, 4)!!
        val eight = db.assessmentDao().getByStudyAndHour(studyId, 8)!!
        val twelve = db.assessmentDao().getByStudyAndHour(studyId, 12)!!
        assertEquals(null, four.missingReason)
        assertEquals(MissingReason.DISCHARGED.code, twelve.missingReason)
        assertNull(eight.missingReason)
        assertTrue(eight.patientFinalized)

        val exportedAt = at(2026, 9, 4, 12, 0)
        val rows = repository.buildExportRows("1.83")
        fun status(hour: Int) = rows.single {
            it.patient.studyId == studyId && it.assessment.targetHour == hour
        }.let { ExportStatus.of(it.patient, it.assessment, exportedAt) to it.missingReason }
        assertEquals(ExportStatus.MISSED to null, status(4))
        assertEquals(ExportStatus.COMPLETED to null, status(8))
        assertEquals(ExportStatus.MISSED to MissingReason.DISCHARGED.code, status(12))
        assertTrue(AppConstants.TARGET_HOURS.contains(72))
    }

    private suspend fun finalize(assessmentId: String, atMs: Long) {
        db.promResponseDao().upsert(
            PromResponseEntity(
                assessmentId = assessmentId,
                painRestNrs = 3,
                painMovementNrs = 4,
                nauseaScore = 1,
                vomitingCount = 0,
                vomitingAnswered = true,
                bowelGasPassed = false,
                bowelGasAnswered = true,
                dizzinessScore = 0,
                sedationScore = 0,
                freeText = null,
                submittedAtEpochMs = atMs,
                isDraft = false
            )
        )
        val assessment = db.assessmentDao().getById(assessmentId)!!
        db.assessmentDao().update(
            assessment.copy(
                patientFinalized = true,
                status = AssessmentStatus.COMPLETED,
                actualTimeEpochMs = atMs,
                firstSubmittedAtEpochMs = atMs
            )
        )
    }

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, seoul).toInstant().toEpochMilli()
}
