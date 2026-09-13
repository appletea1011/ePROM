package com.example.postopeprom.data

import androidx.room.Room
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.domain.StudyIds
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
 * P0-3: DND initial 기록 + append-only change history + 재구성 (Room 통합).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DndPolicyHistoryRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: PostOpRepository
    private val studyId = StudyIds.format("Welpass", 811)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        repository = PostOpRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun enroll_records_initial_dnd_baseline() = runBlocking {
        repository.enrollPatient(
            studyId = studyId,
            patientRegistrationNumber = "88100001",
            nowMs = 1_000L,
            isDndEnabled = true,
            dndStartMinuteOfDay = 1380,
            dndEndMinuteOfDay = 420
        )
        val patient = db.patientDao().getByStudyId(studyId)!!
        assertEquals(true, patient.dndInitialEnabled)
        assertEquals(1380, patient.dndInitialStartMinuteOfDay)
        assertEquals(420, patient.dndInitialEndMinuteOfDay)
        assertEquals(1_000L, patient.dndInitialRecordedAtEpochMs)
        // No change events yet.
        assertTrue(db.sessionDao().getPolicyHistoryForStudy(studyId).isEmpty())
    }

    @Test
    fun dnd_changes_are_append_only_with_real_previous_values() = runBlocking {
        repository.enrollPatient(studyId, "88100001", 1_000L, true, 1380, 420)

        repository.updatePatientDnd(
            studyId = studyId, changedBy = "admin", reason = "ward request",
            startMinute = 1320, endMinute = 400, enabled = true, nowMs = 2_000L
        )
        repository.updatePatientDnd(
            studyId = studyId, changedBy = "admin", reason = "patient off",
            startMinute = 0, endMinute = 0, enabled = false, nowMs = 3_000L
        )

        val history = db.sessionDao().getPolicyHistoryForStudy(studyId)
        assertEquals(2, history.size)

        // First change: previous = enrolled values (NOT null), new = 1320/400.
        val first = history[0]
        assertEquals(studyId, first.studyId)
        assertEquals(true, first.prevEnabled)
        assertEquals(1380, first.prevDndStartMinuteOfDay)
        assertEquals(420, first.prevDndEndMinuteOfDay)
        assertEquals(true, first.newEnabled)
        assertEquals(1320, first.newDndStartMinuteOfDay)
        assertEquals(400, first.newDndEndMinuteOfDay)

        // Second change: previous = first change's new values, new disabled.
        val second = history[1]
        assertEquals(true, second.prevEnabled)
        assertEquals(1320, second.prevDndStartMinuteOfDay)
        assertEquals(400, second.prevDndEndMinuteOfDay)
        assertEquals(false, second.newEnabled)

        // Initial baseline untouched by later changes.
        val patient = db.patientDao().getByStudyId(studyId)!!
        assertEquals(1380, patient.dndInitialStartMinuteOfDay)
    }

    @Test
    fun effective_dnd_is_reconstructed_from_history() = runBlocking {
        repository.enrollPatient(studyId, "88100001", 1_000L, true, 1380, 420)
        repository.updatePatientDnd(studyId, "admin", "shift", 1320, 400, true, 2_000L)
        repository.updatePatientDnd(studyId, "admin", "disable", 0, 0, false, 3_000L)

        // Before any change -> initial.
        val atStart = repository.effectiveDndAt(studyId, 1_500L)!!
        assertEquals(1380, atStart.startMinuteOfDay)
        assertEquals(420, atStart.endMinuteOfDay)
        assertTrue(atStart.enabled)

        // After first change.
        val mid = repository.effectiveDndAt(studyId, 2_500L)!!
        assertEquals(1320, mid.startMinuteOfDay)
        assertEquals(400, mid.endMinuteOfDay)

        // After disable.
        val late = repository.effectiveDndAt(studyId, 5_000L)!!
        assertFalse(late.enabled)
    }

    @Test
    fun unknown_study_reconstruction_is_null() = runBlocking {
        assertNull(repository.effectiveDndAt("Welpass-999", 1_000L))
    }
}
