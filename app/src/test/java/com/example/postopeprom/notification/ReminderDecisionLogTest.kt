package com.example.postopeprom.notification

import android.content.Context
import androidx.room.Room
import com.example.postopeprom.data.PostOpRepository
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.model.AppConstants
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** 화면 복귀마다 알람을 다시 등록해도 같은 예약 결정은 한 번만 기록합니다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderDecisionLogTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private lateinit var db: AppDatabase
    private lateinit var repo: PostOpRepository
    private val sid = "ePROM-001"
    private val t0 = 1_800_000_000_000L
    private var now = t0 + 3_600_000L
    private fun synchronizer() = PatientReminderSynchronizer(context, db) { now }

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = PostOpRepository(db)
    }

    @After fun tearDown() = db.close()

    private suspend fun decisionRows() = db.notificationJobDao().listByStudyId(sid)
        .filter { it.eventType in setOf("scheduled", "intended", "dnd_pre_shift", "dnd_pre_drop") }

    @Test fun repeated_sync_with_the_same_plan_logs_once_and_a_changed_plan_logs_again() = runBlocking {
        repo.enrollPatient(sid, "99999999", t0 - 10_000, false, 1380, 420)
        // 실제 흐름처럼 수술전 설문은 활성화 전에 제출돼 있다.
        val preop = db.assessmentDao().getByStudyAndHour(sid, AppConstants.PREOP_BASELINE_TARGET_HOUR)!!
        db.assessmentDao().update(preop.copy(patientFinalized = true, firstSubmittedAtEpochMs = t0 - 8_000))
        repo.recordOnboarding(sid, 0, t0 - 5_000)
        repo.activatePostoperative(sid, t0, t0)
        repo.lockPatientSession(sid, t0)

        assertTrue(synchronizer().syncForStudy(sid))
        val first = decisionRows()
        assertTrue(first.isNotEmpty())
        repeat(3) {
            now += 10 * 60_000L
            assertTrue(synchronizer().syncForStudy(sid))
        }
        val describe = { rows: List<com.example.postopeprom.data.local.entity.NotificationJobEntity> ->
            rows.joinToString("\n") {
                "${it.assessmentId} ${it.eventType} intended=${it.intendedTimestampEpochMs?.minus(t0)} " +
                    "os=${it.osScheduledTimestampEpochMs?.minus(t0)} rec=${it.eventRecordedTimestampEpochMs?.minus(t0)}"
            }
        }
        assertEquals(describe(decisionRows()), first.map { it.jobId }.toSet(), decisionRows().map { it.jobId }.toSet())

        val current = AppConstants.defaultReminderOptionIndex(4)
        val other = if (current == 0) 1 else 0
        repo.upsertReminderSlot(sid, 4, other)
        assertTrue(synchronizer().syncForStudy(sid))
        val afterChange = decisionRows()
        assertEquals(first.size + 1, afterChange.size)
        assertEquals("scheduled", (afterChange - first.toSet()).single().eventType)
    }
}
