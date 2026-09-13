package com.example.postopeprom.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.postopeprom.data.export.CsvExporter
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.domain.ExportInclusion
import com.example.postopeprom.domain.OutpatientUsabilityAnswers
import com.example.postopeprom.domain.Qor15Scoring
import com.example.postopeprom.domain.SexCode
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class OutpatientQorVisitWorkflowTest {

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
    fun draftIsExcludedFromExportAndSubmitAppears() = runBlocking {
        val started = repository.startOutpatientVisit(
            registrationNumber = "31589189",
            ageYears = 64,
            sexCode = SexCode.Male.code,
            administeredOnEpochMs = 1_704_067_200_000L,
            nowMs = 1_704_067_190_000L
        )
        assertTrue(started is StartOutpatientVisitResult.Ok)
        val visitId = (started as StartOutpatientVisitResult.Ok).session.visitId
        val scores = List(15) { 10 as Int? }
        assertTrue(repository.saveOutpatientVisitDraft(visitId, scores, 6, 1_704_067_191_000L))
        assertEquals(0, repository.countSubmittedOutpatientVisits())
        assertTrue(repository.listSubmittedOutpatientVisits().isEmpty())

        val csvDraft = CsvExporter(ZoneId.of("Asia/Seoul")).export(
            rows = emptyList(),
            outpatientVisits = repository.listSubmittedOutpatientVisits()
        )
        assertFalse(csvDraft.contains("31589189"))

        assertFalse(
            repository.finalizeOutpatientVisit(
                visitId = visitId,
                qor15Scores = List(15) { if (it == 3) null else 8 },
                painControlSatisfaction7 = 6,
                nowMs = 1_704_067_200_000L
            )
        )
        assertTrue(
            repository.finalizeOutpatientVisit(
                visitId = visitId,
                qor15Scores = scores,
                painControlSatisfaction7 = 6,
                nowMs = 1_704_067_202_000L,
                usability = OutpatientUsabilityAnswers.complete()
            )
        )
        assertEquals(1, repository.countSubmittedOutpatientVisits())
        val submitted = repository.listSubmittedOutpatientVisits().single()
        assertFalse(submitted.isDraft)
        assertTrue(ExportInclusion.includeOutpatientVisit(submitted.isDraft))
        assertEquals(150, Qor15Scoring.total(submitted.qor15Scores()))
        assertEquals(6, submitted.painControlSatisfaction7)
        assertEquals(2, submitted.usabilityGlobalBurden0to10)
        assertEquals(4, submitted.usabilityFutureUse5)

        val csv = CsvExporter(ZoneId.of("Asia/Seoul")).export(
            rows = emptyList(),
            outpatientVisits = repository.listSubmittedOutpatientVisits(),
            deviceLabel = "외래패드",
            appVersion = "1.38"
        )
        assertTrue(csv.contains("outpatient,,"))
        assertTrue(csv.contains("31589189"))
        assertTrue(csv.contains(",64,M,2024-01-01,6"))
    }

    @Test
    fun sameRegistrationCanHaveMultipleVisits() = runBlocking {
        repeat(2) { index ->
            val started = repository.startOutpatientVisit(
                registrationNumber = "11112222",
                ageYears = 50,
                sexCode = SexCode.Female.code,
                administeredOnEpochMs = 1_704_067_200_000L + index,
                nowMs = 2_000L + index
            )
            val visitId = (started as StartOutpatientVisitResult.Ok).session.visitId
            assertTrue(
                repository.finalizeOutpatientVisit(
                    visitId = visitId,
                    qor15Scores = List(15) { 7 },
                    painControlSatisfaction7 = 5,
                    nowMs = 3_000L + index,
                    usability = OutpatientUsabilityAnswers.complete()
                )
            )
        }
        assertEquals(2, repository.countSubmittedOutpatientVisits())
        assertEquals(2, repository.listSubmittedOutpatientVisits().count { it.patientRegistrationNumber == "11112222" })
    }

    @Test
    fun deleteAllClearsOutpatientVisits() = runBlocking {
        val started = repository.startOutpatientVisit(
            registrationNumber = "99990000",
            ageYears = 40,
            sexCode = SexCode.Male.code,
            administeredOnEpochMs = 1_704_067_200_000L,
            nowMs = 1_000L
        )
        val visitId = (started as StartOutpatientVisitResult.Ok).session.visitId
        repository.finalizeOutpatientVisit(
            visitId = visitId,
            qor15Scores = List(15) { 9 },
            painControlSatisfaction7 = 7,
            nowMs = 2_000L,
            usability = OutpatientUsabilityAnswers.complete()
        )
        repository.deleteAllStudyPayloadAndClearSessionLock()
        assertEquals(0, repository.countSubmittedOutpatientVisits())
        assertTrue(db.outpatientQorVisitDao().listRecent(10).isEmpty())
    }

    @Test
    fun deleteByVisitIdLeavesOtherVisits() = runBlocking {
        val first = repository.startOutpatientVisit(
            registrationNumber = "11112222",
            ageYears = 50,
            sexCode = SexCode.Female.code,
            administeredOnEpochMs = 1_704_067_200_000L,
            nowMs = 2_000L
        )
        val second = repository.startOutpatientVisit(
            registrationNumber = "33334444",
            ageYears = 61,
            sexCode = SexCode.Male.code,
            administeredOnEpochMs = 1_704_067_200_000L,
            nowMs = 3_000L
        )
        val firstId = (first as StartOutpatientVisitResult.Ok).session.visitId
        val secondId = (second as StartOutpatientVisitResult.Ok).session.visitId
        assertTrue(
            repository.finalizeOutpatientVisit(
                visitId = firstId,
                qor15Scores = List(15) { 7 },
                painControlSatisfaction7 = 5,
                nowMs = 4_000L,
                usability = OutpatientUsabilityAnswers.complete()
            )
        )
        assertTrue(
            repository.finalizeOutpatientVisit(
                visitId = secondId,
                qor15Scores = List(15) { 8 },
                painControlSatisfaction7 = 6,
                nowMs = 5_000L,
                usability = OutpatientUsabilityAnswers.complete()
            )
        )
        assertEquals(2, repository.countSubmittedOutpatientVisits())
        assertTrue(repository.deleteOutpatientVisitById(firstId))
        assertEquals(1, repository.countSubmittedOutpatientVisits())
        val remaining = repository.listOutpatientVisitsForAdmin()
        assertEquals(listOf(secondId), remaining.map { it.visitId })
        assertEquals("33334444", remaining.single().patientRegistrationNumber)
        assertFalse(repository.deleteOutpatientVisitById(firstId))
    }

    @Test
    fun invalidDemographicsAreRejected() = runBlocking {
        val blank = repository.startOutpatientVisit("", 40, "M", 1_704_067_200_000L, 1L)
        assertTrue(blank is StartOutpatientVisitResult.Failed)
        val age = repository.startOutpatientVisit("12345678", 0, "M", 1_704_067_200_000L, 1L)
        assertTrue(age is StartOutpatientVisitResult.Failed)
        val sex = repository.startOutpatientVisit("12345678", 40, "X", 1_704_067_200_000L, 1L)
        assertTrue(sex is StartOutpatientVisitResult.Failed)
    }
}
