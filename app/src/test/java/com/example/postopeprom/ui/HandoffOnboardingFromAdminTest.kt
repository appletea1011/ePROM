package com.example.postopeprom.ui

import android.content.Context
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import com.example.postopeprom.data.PostOpRepository
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.model.AppConstants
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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** WP-4: 도움 수준이 빠진 전달 대기 환자는 전달 화면에서 바로 기록하고, 목록이 곧바로 갱신됩니다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HandoffOnboardingFromAdminTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val sid = "ePROM-001"

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun missing_level_is_recorded_from_handoff_with_pin_and_refreshes_candidates() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries().setQueryCoroutineContext(dispatcher).build()
        val repo = PostOpRepository(db)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            val now = System.currentTimeMillis()
            repo.enrollPatient(sid, "99999999", now - 10_000, true, 1380, 420)
            val preop = db.assessmentDao().getByStudyAndHour(sid, AppConstants.PREOP_BASELINE_TARGET_HOUR)!!
            db.assessmentDao().update(preop.copy(patientFinalized = true, firstSubmittedAtEpochMs = now - 9_000))
            val vm = MainViewModel(repo, db, NotificationScheduler(context), PatientReminderSynchronizer(context, db) { now })
            store.put("handoff-onboarding", vm)
            vm.refreshHandoffCandidates()
            advanceUntilIdle()
            assertNull(vm.uiState.value.handoffCandidates.single().onboardingAssistanceLevel)

            vm.recordOnboardingFromAdmin(sid, 1)
            advanceUntilIdle()
            assertNull("PIN 없이 저장하지 않음", repo.getPatient(sid)!!.onboardingAssistanceLevel)

            vm.verifyAdminPin("1234")
            vm.recordOnboardingFromAdmin(sid, 1)
            advanceUntilIdle()
            assertEquals(1, repo.getPatient(sid)!!.onboardingAssistanceLevel)
            assertEquals(1, vm.uiState.value.handoffCandidates.single().onboardingAssistanceLevel)
        } finally {
            store.clear()
            Dispatchers.resetMain()
            db.close()
        }
    }
}
