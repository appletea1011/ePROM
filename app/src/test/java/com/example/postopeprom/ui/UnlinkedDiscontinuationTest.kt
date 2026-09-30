package com.example.postopeprom.ui

import android.content.Context
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import com.example.postopeprom.data.PostOpRepository
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.domain.StudyDiscontinuationReason
import com.example.postopeprom.notification.NotificationScheduler
import com.example.postopeprom.notification.PatientReminderSynchronizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** WP-6: 「활성 대상 해제」로 연결만 푼 환자를 다시 연결하지 않고 중단합니다. 다른 연결 상태는 건드리지 않습니다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UnlinkedDiscontinuationTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val sid = "ePROM-001"

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun unlinked_active_patient_is_listed_and_discontinued_without_relinking() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries().setQueryCoroutineContext(dispatcher).build()
        val repo = PostOpRepository(db)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            val now = System.currentTimeMillis()
            repo.enrollPatient(sid, "99999999", now - 10_000, true, 1380, 420)
            repo.recordOnboarding(sid, 0, now - 9_000)
            repo.activatePostoperative(sid, now - 3_600_000L, now - 8_000)
            val vm = MainViewModel(repo, db, NotificationScheduler(context), PatientReminderSynchronizer(context, db) { now })
            store.put("unlinked-discontinue", vm)
            vm.verifyAdminPin("1234")
            vm.refreshAdminPatientSummary()
            advanceUntilIdle()
            assertEquals(listOf(sid), vm.uiState.value.relinkCandidates.map { it.studyId })

            var done = false
            vm.discontinueStudyFromStaff(sid, StudyDiscontinuationReason.PatientRequest, onDone = { done = true })
            advanceUntilIdle()
            assertTrue(done)
            assertTrue(repo.getPatient(sid)!!.isWithdrawn)
            assertNull(repo.getLockedStudyId())
            assertTrue(vm.uiState.value.relinkCandidates.isEmpty())
        } finally {
            store.clear()
            Dispatchers.resetMain()
            db.close()
        }
    }
}
