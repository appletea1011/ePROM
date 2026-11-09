package com.example.postopeprom.data

import androidx.room.Room
import com.example.postopeprom.BuildConfig
import com.example.postopeprom.data.export.AnalysisCatalog
import com.example.postopeprom.data.export.CsvExporter
import com.example.postopeprom.data.export.ExportRecordKind
import com.example.postopeprom.data.export.ExportSchema
import com.example.postopeprom.data.export.ExportStatus
import com.example.postopeprom.data.export.ExportNames
import com.example.postopeprom.data.export.PatientListExporter
import com.example.postopeprom.data.export.JsonExporter
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.local.entity.NotificationJobEntity
import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.data.model.AssessmentStatus
import com.example.postopeprom.domain.DeviceUseFrequency
import com.example.postopeprom.domain.FormTelemetry
import com.example.postopeprom.domain.MissingReason
import com.example.postopeprom.domain.OutpatientUsabilityAnswers
import com.example.postopeprom.domain.PatientExperienceAdminContext
import com.example.postopeprom.domain.PatientExperienceCompletionStatus
import com.example.postopeprom.domain.StudyDiscontinuationReason
import com.example.postopeprom.domain.StudyIds
import com.example.postopeprom.domain.T0ActivationStatus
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
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 병동 태블릿 DB는 건드리지 않습니다. in-memory Room에 앱과 같은
 * [PostOpRepository] API로 10명 임상 시나리오를 넣고, 실제 CSV/JSON 산출물을
 * `docs/sample_clinical_export/`에 저장합니다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ClinicalTenPatientExportSampleTest {

    private val zone: ZoneId = ZoneId.of("Asia/Seoul")
    private lateinit var db: AppDatabase
    private lateinit var repository: PostOpRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            AppDatabase::class.java
        )
            .allowMainThreadQueries()
            .build()
        repository = PostOpRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun seed_ten_clinical_patients_and_write_export_files() = runBlocking {
        assertFalse(AppConstants.USE_DEBUG_SHORT_TIMEPOINTS)
        repository.setDeviceLabel("샘플패드")

        seedCompletePlusOutpatient()
        seedRefusedThenContinued()
        seedOvernightQuietHours()
        seedDischargeWithExitSurvey()
        seedDiscontinueExitSurveyRefused()
        seedPreopWaitingForSurgery()
        seedUnsubmittedPreopDraft()
        seedStaffMissingAndPlainMiss()
        seedHighSymptomWithUnsubmittedDraft()
        seedOutpatientOnlyPlusAbandonedDraft()

        val appVersion = BuildConfig.VERSION_NAME
        val rows = repository.buildExportRows(appVersion)
        val outpatient = repository.listSubmittedOutpatientVisits()
        val exportedAt = epoch(2026, 9, 11, 15, 0)
        val bundle = CsvExporter(zone).exportBundle(rows, outpatient)
        val json = JsonExporter(
            zoneId = zone,
            appVersion = appVersion,
            exportedAtEpochMs = exportedAt
        ).export(rows, outpatient, "샘플패드", repository.loadAnalysisSideDatasets())

        val outDir = sampleExportDir()
        writeUtf8(File(outDir, "ANALYST_README.md"), ExportSchema.analystReadme())
        // export_version 19 모양: 목록(등록번호, 제한) + 병동 환자별·외래 방문별 파일.
        val tag = ExportNames.deviceTag("샘플패드")
        writeUtf8(
            File(outDir, "ePROM_목록_샘플패드.csv"),
            PatientListExporter(zone).export(
                patients = repository.listAllPatientsForLinkage(),
                rows = rows,
                outpatientVisits = outpatient,
                deviceLabel = "샘플패드",
                exportedAt = "2026-09-11T15:00:00"
            )
        )
        val perPatient = CsvExporter(zone).exportWardPatientFiles(rows, tag) +
            CsvExporter(zone).exportOutpatientVisitFiles(outpatient, tag)
        perPatient.forEach { (path, body) ->
            writeUtf8(File(outDir, path).apply { parentFile?.mkdirs() }, body)
        }
        assertTrue(perPatient.keys.any { it.startsWith("외래/${SID_COMPLETE}_") })
        assertTrue(perPatient.keys.any { it.startsWith("외래/ID없음_") })
        assertFalse(perPatient.values.any { it.contains("88000001") })
        writeUtf8(File(outDir, "postop_eprom_sample_10patients.json"), json)
        writeUtf8(File(outDir, "data_dictionary.csv"), AnalysisCatalog.dictionaryCsv())
        writeUtf8(File(outDir, "file_map.csv"), AnalysisCatalog.fileMapCsv())
        writeUtf8(File(outDir, "scenarios.txt"), SCENARIOS_TXT)

        val registrations = (rows.map { it.patient.patientRegistrationNumber } +
            outpatient.map { it.patientRegistrationNumber }).toSet()
        assertEquals(
            setOf(
                "88000001", "88000002", "88000003", "88000004", "88000005",
                "88000006", "88000007", "88000008", "88000009", "88000010"
            ),
            registrations
        )

        val p1Preop = rows.single { it.patient.studyId == SID_COMPLETE && it.assessment.targetHour == 0 }
        assertEquals(AssessmentStatus.COMPLETED, p1Preop.assessment.status)
        assertEquals(ExportRecordKind.INPATIENT, p1Preop.recordKind)
        assertEquals(ExportStatus.COMPLETED, p1Preop.status)
        assertNotNull(p1Preop.response)
        assertEquals(135, p1Preop.qor15Total)
        assertEquals(T0ActivationStatus.Activated.code, p1Preop.patient.t0ActivationStatus)
        assertEquals(4, p1Preop.patient.digitalSelfEfficacy1to5)
        assertEquals(0, p1Preop.patient.onboardingAssistanceLevel)
        val header = bundle.assessments.lineSequence().first().removePrefix("\uFEFF").split(',')
        val preopCsv = bundle.assessments.lineSequence().drop(1).first {
            it.startsWith("$SID_COMPLETE,preop,")
        }
        val preopFields = preopCsv.split(',')
        assertEquals("", preopFields[header.indexOf("planned_at")])
        assertEquals("", preopFields[header.indexOf("alarm_shown_count")])
        assertEquals("", preopFields[header.indexOf("alarm_suppressed_dnd_count")])
        assertFalse(header.contains("device_use_frequency"))
        val p1h12 = rows.single { it.patient.studyId == SID_COMPLETE && it.assessment.targetHour == 12 }
        assertNull(p1h12.selectedAlarmEpochMs)
        assertNull(p1h12.submittedBeforeAlarm)
        val p1h4 = rows.single { it.patient.studyId == SID_COMPLETE && it.assessment.targetHour == 4 }
        assertNotNull(p1h4.selectedAlarmEpochMs)
        assertEquals(false, p1h4.submittedBeforeAlarm)
        assertTrue(p1h4.response?.deviceUseFrequency.isNullOrBlank())
        val p1h16 = rows.single { it.patient.studyId == SID_COMPLETE && it.assessment.targetHour == 16 }
        assertNotNull(p1h16.selectedAlarmEpochMs)
        assertEquals(true, p1h16.submittedBeforeAlarm)
        val p1h24 = rows.single { it.patient.studyId == SID_COMPLETE && it.assessment.targetHour == 24 }
        assertEquals(1, p1h24.alarmShownCount)
        assertNotNull(p1h24.response)
        assertTrue(p1h24.response!!.bowelGasPassed)
        val p1h48 = rows.single { it.patient.studyId == SID_COMPLETE && it.assessment.targetHour == 48 }
        assertTrue(p1h48.response!!.bowelGasAnswered)
        assertFalse(p1h48.response!!.bowelGasPassed)

        val refused = rows.single { it.patient.studyId == SID_REFUSED && it.assessment.targetHour == 8 }
        assertEquals(MissingReason.REFUSED.code, refused.missingReason)
        assertEquals(ExportStatus.MISSED, refused.status)
        assertNull(refused.response)
        val afterRefuse = rows.single { it.patient.studyId == SID_REFUSED && it.assessment.targetHour == 12 }
        assertEquals(AssessmentStatus.COMPLETED, afterRefuse.assessment.status)

        val quiet4 = rows.single { it.patient.studyId == SID_DND && it.assessment.targetHour == 4 }
        assertTrue(quiet4.missingReason.isNullOrBlank())
        assertEquals(ExportStatus.MISSED, quiet4.status)
        assertTrue(quiet4.alarmSuppressedDndCount >= 1)
        val dndDay = rows.single { it.patient.studyId == SID_DND && it.assessment.targetHour == 12 }
        assertEquals(AssessmentStatus.COMPLETED, dndDay.assessment.status)

        val discharged = rows.single { it.patient.studyId == SID_DISCHARGE && it.assessment.targetHour == 16 }
        assertEquals(MissingReason.DISCHARGED.code, discharged.missingReason)
        assertEquals(ExportStatus.MISSED, discharged.status)
        assertTrue(discharged.patient.isWithdrawn)
        assertEquals(StudyDiscontinuationReason.Discharge.code, discharged.patient.withdrawalReasonCode)
        assertFalse(discharged.patient.exitSurveyRefused)
        assertNotNull(discharged.patient.dischargeDatetimeEpochMs)

        val refusedExit = rows.single { it.patient.studyId == SID_EXIT_REFUSED && it.assessment.targetHour == 8 }
        assertEquals(MissingReason.OTHER.code, refusedExit.missingReason)
        assertEquals(ExportStatus.MISSED, refusedExit.status)
        assertTrue(refusedExit.patient.exitSurveyRefused)

        val waiting = rows.filter { it.patient.studyId == SID_WAITING }
        assertEquals(1, waiting.size)
        assertTrue(waiting.single().assessment.patientFinalized)
        assertNull(waiting.single().surgeryEndEpochMs)

        val orphan = rows.single { it.patient.studyId == SID_ORPHAN }
        assertNull(orphan.response)
        assertFalse(orphan.assessment.patientFinalized)
        assertEquals(ExportStatus.PENDING, orphan.status)

        val staffOther = rows.single { it.patient.studyId == SID_STAFF && it.assessment.targetHour == 16 }
        assertEquals(MissingReason.OTHER.code, staffOther.missingReason)
        assertEquals(ExportStatus.MISSED, staffOther.status)
        val staffDischarged = rows.single { it.patient.studyId == SID_STAFF && it.assessment.targetHour == 20 }
        assertEquals(MissingReason.DISCHARGED.code, staffDischarged.missingReason)
        val plainMiss = rows.single { it.patient.studyId == SID_STAFF && it.assessment.targetHour == 12 }
        assertTrue(plainMiss.missingReason.isNullOrBlank())
        assertNull(plainMiss.response)

        val draft72 = rows.single { it.patient.studyId == SID_DRAFT && it.assessment.targetHour == 72 }
        assertNull(draft72.response)
        assertNotNull(db.promResponseDao().getByAssessmentId(draft72.assessment.assessmentId))

        assertEquals(2, outpatient.size)
        assertTrue(outpatient.any { it.patientRegistrationNumber == "88000001" })
        assertTrue(outpatient.any { it.patientRegistrationNumber == "88000010" })
        assertEquals(3, repository.listOutpatientVisitsForAdmin().size)

        assertTrue(bundle.assessments.startsWith("\uFEFF"))
        assertTrue(bundle.patients.contains("study_id,group_name"))
        assertFalse(bundle.assessments.contains("patient_registration_number"))
        assertFalse(bundle.patients.contains("patient_registration_number"))
        assertFalse(bundle.assessments.contains("window_closed"))
        assertFalse(bundle.assessments.contains("qor15_part2_stored_as"))
        assertFalse(bundle.assessments.contains("submitted_before_alarm"))
        assertTrue(json.contains("\"export_version\": 19"))
        assertFalse(json.contains("\"routine_visits\""))
        assertFalse(json.contains("\"unscheduled_support\""))
        assertFalse(json.contains("\"technical_events\""))
        assertFalse(json.contains("additional_instruction_count"))
        assertFalse(json.contains("onboarding_duration_sec"))
        assertFalse(bundle.patients.contains("additional_instruction_count"))
        assertFalse(bundle.patients.contains("onboarding_duration_sec"))
        assertFalse(bundle.patients.contains("patient_experience_completion_status"))
        assertFalse(bundle.patients.contains("patient_experience_admin_context"))
        assertTrue(bundle.patients.contains("staff_note"))
        assertTrue(bundle.patients.contains("patient_experience_comment"))
        assertFalse(json.contains("\"patient_experience\":"))
        assertFalse(json.contains("completion_status"))
        assertFalse(json.contains("administration_context"))
        assertTrue(json.contains("\"staff_note\""))
        assertTrue(json.contains("\"patient_experience_comment\""))
        assertFalse(json.contains("dnd_unalerted_opportunity"))
        assertTrue(json.contains("full_window_dnd_no_alert"))
        assertFalse(json.contains("device_use_frequency"))
        assertFalse(json.contains("quiet_hours"))
        assertFalse(json.contains("\"actual_at\""))
        assertFalse(json.contains("first_shown_at"))
        assertTrue(json.contains("\"outpatient_visits\""))
        assertTrue(json.contains("\"discontinuation\""))
        assertTrue(json.contains("\"follow_up_events\""))
        assertTrue(json.contains("\"notification_events\""))
        assertFalse(json.contains("part2_stored_as"))
    }

    private suspend fun seedCompletePlusOutpatient() {
        enroll(SID_COMPLETE, "88000001")
        submitPreop(
            SID_COMPLETE,
            epoch(2026, 8, 31, 8, 20),
            qor15(10, 9, 10, 9, 9, 8, 9, 8, 9, 9, 10, 9, 8, 9, 9),
            pain = 1
        )
        onboardThenActivate(
            studyId = SID_COMPLETE,
            surgeryEndMs = epoch(2026, 9, 1, 9, 0),
            onboardAtMs = epoch(2026, 8, 31, 8, 28),
            level = 0,
            selfEfficacy = 4
        )
        val four = assessment(SID_COMPLETE, 4)
        repository.upsertReminderSlot(SID_COMPLETE, 4, 0)
        val slotAt = db.patientReminderSlotDao().get(SID_COMPLETE, 4)!!.confirmedTriggerEpochMs
        repository.logNotificationEvent(
            four.assessmentId, slotAt, slotAt, NotificationJobEntity.STATUS_SLOT_SELECTED
        )
        val sixteen = assessment(SID_COMPLETE, 16)
        val lateSlot = AppConstants.reminderOptionCount(16) - 1
        repository.upsertReminderSlot(SID_COMPLETE, 16, lateSlot)
        val sixteenSlot = db.patientReminderSlotDao().get(SID_COMPLETE, 16)!!.confirmedTriggerEpochMs
        repository.logNotificationEvent(
            sixteen.assessmentId, sixteenSlot, sixteenSlot, NotificationJobEntity.STATUS_SLOT_SELECTED
        )
        val fills = completeHourFills()
        AppConstants.TARGET_HOURS.forEach { hour ->
            val planned = assessment(SID_COMPLETE, hour).plannedTimeEpochMs
            if (hour == 4) {
                repository.logNotificationEvent(
                    four.assessmentId, slotAt, slotAt, NotificationJobEntity.STATUS_SHOWN
                )
            } else if (hour in setOf(8, 24)) {
                repository.logNotificationEvent(
                    assessment(SID_COMPLETE, hour).assessmentId,
                    planned,
                    planned,
                    NotificationJobEntity.STATUS_SHOWN
                )
            }
            val fill = fills.getValue(hour)
            val askBowel = shouldAskBowel(SID_COMPLETE, hour)
            submitHour(
                studyId = SID_COMPLETE,
                hour = hour,
                atMs = planned + fill.delayMin * 60_000L,
                fillSec = fill.fillSec,
                painRest = fill.painRest,
                painMove = fill.painMove,
                nausea = fill.nausea,
                vomitCount = fill.vomit,
                bowelPassed = when {
                    !askBowel -> null
                    hour >= 24 -> true
                    else -> false
                },
                dizzy = fill.dizzy,
                sedate = fill.sedate,
                qor = fill.qor
            )
        }
        repository.recordPatientExperience(
            studyId = SID_COMPLETE,
            comment = "병동에서 혼자 잘 썼다고 함. 야간 알람은 한 번 껐다가 다시 켰음.",
            completionStatus = PatientExperienceCompletionStatus.Completed,
            noncompletionReason = null,
            adminContext = PatientExperienceAdminContext.PlannedCompletion,
            nowMs = epoch(2026, 9, 4, 10, 40)
        )
        repository.updateStaffNote(SID_COMPLETE, "72h까지 완료. 9/10 외래 QoR.")
        repository.clearActivePatientSession()
        startAndFinishOutpatient(
            registration = "88000001",
            studyId = SID_COMPLETE,
            age = 67,
            sex = "M",
            administeredOn = epoch(2026, 9, 10, 0, 0),
            openedAt = epoch(2026, 9, 10, 10, 5),
            submittedAt = epoch(2026, 9, 10, 10, 18),
            qor = qor15(8, 8, 7, 7, 8, 9, 9, 7, 8, 8, 8, 9, 8, 8, 8),
            satisfaction = 7,
            usability = usability(3, 5, 4, 4, 4, 3, 4, 3, 5, 4)
        )
    }

    private suspend fun seedRefusedThenContinued() {
        enroll(SID_REFUSED, "88000002")
        submitPreop(
            SID_REFUSED,
            epoch(2026, 8, 31, 9, 10),
            qor15(8, 8, 9, 7, 8, 8, 9, 7, 8, 8, 8, 8, 9, 8, 7),
            pain = 2,
            deviceUse = DeviceUseFrequency.Sometimes.code
        )
        onboardThenActivate(
            studyId = SID_REFUSED,
            surgeryEndMs = epoch(2026, 9, 1, 10, 30),
            onboardAtMs = epoch(2026, 8, 31, 9, 18),
            level = 1,
            selfEfficacy = 3
        )
        submitHour(
            SID_REFUSED, 4, assessment(SID_REFUSED, 4).plannedTimeEpochMs + 6 * 60_000L,
            fillSec = 95, painRest = 5, painMove = 7, nausea = 3, vomitCount = 0,
            bowelPassed = false, dizzy = 2, sedate = 1, qor = null
        )
        repository.setMissingReason(
            assessment(SID_REFUSED, 8).assessmentId,
            MissingReason.REFUSED.code
        )
        listOf(12, 16, 20, 24).forEach { hour ->
            submitHour(
                SID_REFUSED, hour, assessment(SID_REFUSED, hour).plannedTimeEpochMs + 10 * 60_000L,
                fillSec = if (hour == 24) 390 else 80,
                painRest = if (hour == 24) 2 else 3,
                painMove = if (hour == 24) 4 else 5,
                nausea = if (hour <= 16) 1 else 0,
                vomitCount = 0,
                bowelPassed = hour == 24,
                dizzy = 0,
                sedate = 0,
                qor = if (hour == 24) qor15(7, 6, 6, 5, 7, 8, 8, 6, 7, 6, 6, 7, 7, 6, 6) else null
            )
        }
        repository.updateStaffNote(SID_REFUSED, "8h 환자가 이번만 거부. 이후 시점 재개.")
        repository.clearActivePatientSession()
    }

    private suspend fun seedOvernightQuietHours() {
        enroll(SID_DND, "88000003")
        submitPreop(
            SID_DND,
            epoch(2026, 8, 31, 16, 40),
            qor15(8, 7, 8, 7, 8, 9, 8, 7, 8, 8, 7, 8, 8, 7, 6),
            pain = 2,
            deviceUse = DeviceUseFrequency.Rarely.code
        )
        onboardThenActivate(
            studyId = SID_DND,
            surgeryEndMs = epoch(2026, 9, 1, 22, 0),
            onboardAtMs = epoch(2026, 8, 31, 16, 50),
            level = 2,
            selfEfficacy = 2,
            decisionMs = epoch(2026, 9, 1, 22, 15)
        )
        val four = assessment(SID_DND, 4)
        repository.logNotificationEvent(
            four.assessmentId,
            four.plannedTimeEpochMs,
            four.plannedTimeEpochMs,
            NotificationJobEntity.STATUS_SUPPRESSED_BY_DND
        )
        submitHour(
            SID_DND, 12, assessment(SID_DND, 12).plannedTimeEpochMs + 18 * 60_000L,
            fillSec = 120, painRest = 4, painMove = 6, nausea = 1, vomitCount = 0,
            bowelPassed = false, dizzy = 1, sedate = 0, qor = null
        )
        submitHour(
            SID_DND, 24, assessment(SID_DND, 24).plannedTimeEpochMs + 25 * 60_000L,
            fillSec = 410, painRest = 2, painMove = 4, nausea = 0, vomitCount = 0,
            bowelPassed = true, dizzy = 0, sedate = 0,
            qor = qor15(7, 7, 6, 6, 7, 8, 8, 6, 7, 7, 7, 8, 8, 7, 6)
        )
        repository.updateStaffNote(SID_DND, "야간 수술. 4h·8h 창이 DND(23–07)와 겹쳐 미제출.")
        repository.clearActivePatientSession()
    }

    private suspend fun seedDischargeWithExitSurvey() {
        enroll(SID_DISCHARGE, "88000004")
        submitPreop(
            SID_DISCHARGE,
            epoch(2026, 8, 31, 7, 50),
            qor15(9, 9, 8, 9, 9, 9, 10, 8, 9, 9, 9, 9, 8, 8, 7),
            pain = 1
        )
        onboardThenActivate(
            studyId = SID_DISCHARGE,
            surgeryEndMs = epoch(2026, 9, 1, 8, 0),
            onboardAtMs = epoch(2026, 8, 31, 8, 0),
            level = 0,
            selfEfficacy = 5
        )
        submitHour(
            SID_DISCHARGE, 4, assessment(SID_DISCHARGE, 4).plannedTimeEpochMs + 4 * 60_000L,
            fillSec = 70, painRest = 4, painMove = 6, nausea = 2, vomitCount = 0,
            bowelPassed = false, dizzy = 1, sedate = 1, qor = null
        )
        submitHour(
            SID_DISCHARGE, 8, assessment(SID_DISCHARGE, 8).plannedTimeEpochMs + 7 * 60_000L,
            fillSec = 65, painRest = 3, painMove = 5, nausea = 1, vomitCount = 0,
            bowelPassed = false, dizzy = 0, sedate = 0, qor = null
        )
        val withdrawnAt = epoch(2026, 9, 1, 18, 0)
        repository.recordPatientExperience(
            studyId = SID_DISCHARGE,
            comment = "당일 퇴원. 태블릿 반납 전에 사용성 설문까지 마침.",
            completionStatus = PatientExperienceCompletionStatus.Completed,
            noncompletionReason = null,
            adminContext = PatientExperienceAdminContext.Discontinuation,
            nowMs = withdrawnAt
        )
        // Legacy ward exit answers must remain exportable after the procedure is removed.
        repository.recordDischargeDatetime(SID_DISCHARGE, withdrawnAt)
        db.patientDao().update(repository.getPatient(SID_DISCHARGE)!!.withExitUsability(
            usability(2, 5, 5, 5, 4, 5, 5, 4, 5, 5)
        ))
        assertTrue(
            repository.discontinueStudy(
                studyId = SID_DISCHARGE,
                reason = StudyDiscontinuationReason.Discharge,
                withdrawnAtEpochMs = withdrawnAt,
            )
        )
    }

    private suspend fun seedDiscontinueExitSurveyRefused() {
        enroll(SID_EXIT_REFUSED, "88000005")
        submitPreop(
            SID_EXIT_REFUSED,
            epoch(2026, 8, 31, 11, 5),
            qor15(7, 6, 7, 6, 7, 8, 8, 6, 7, 6, 6, 7, 6, 7, 8),
            pain = 3
        )
        onboardThenActivate(
            studyId = SID_EXIT_REFUSED,
            surgeryEndMs = epoch(2026, 9, 1, 11, 0),
            onboardAtMs = epoch(2026, 8, 31, 11, 20),
            level = 3,
            selfEfficacy = 2
        )
        submitHour(
            SID_EXIT_REFUSED, 4, assessment(SID_EXIT_REFUSED, 4).plannedTimeEpochMs + 22 * 60_000L,
            fillSec = 140, painRest = 6, painMove = 8, nausea = 4, vomitCount = 2,
            bowelPassed = false, dizzy = 3, sedate = 2, qor = null
        )
        // Seed a historical refusal; current discontinuation no longer asks an exit survey.
        db.patientDao().update(repository.getPatient(SID_EXIT_REFUSED)!!.copy(exitSurveyRefused = true))
        assertTrue(
            repository.discontinueStudy(
                studyId = SID_EXIT_REFUSED,
                reason = StudyDiscontinuationReason.PatientRequest,
                withdrawnAtEpochMs = epoch(2026, 9, 1, 17, 0),
            )
        )
        repository.updateStaffNote(SID_EXIT_REFUSED, "오심·통증으로 연구 중단 요청. 종료설문 거부.")
    }

    private suspend fun seedPreopWaitingForSurgery() {
        enroll(SID_WAITING, "88000006")
        submitPreop(
            SID_WAITING,
            epoch(2026, 9, 11, 7, 40),
            qor15(9, 9, 10, 9, 9, 9, 10, 8, 9, 9, 9, 10, 9, 9, 8),
            pain = 0
        )
        assertEquals(
            ActivationResult.Ok,
            repository.recordOnboarding(SID_WAITING, 0, epoch(2026, 9, 11, 7, 48))
        )
        repository.recordSelfEfficacy(SID_WAITING, 5, epoch(2026, 9, 11, 7, 48))
    }

    private suspend fun seedUnsubmittedPreopDraft() {
        enroll(SID_ORPHAN, "88000007")
        val session = (repository.ensurePreopSurveySession("88000007", epoch(2026, 9, 11, 8, 10))
            as EnsurePreopResult.Ok).session
        saveDraft(
            assessmentId = session.assessmentId,
            atMs = epoch(2026, 9, 11, 8, 12),
            painRest = 2,
            painMove = 3,
            nausea = 0,
            vomitCount = 0,
            bowelPassed = false,
            bowelAnswered = true,
            dizzy = 0,
            sedate = 0,
            qor = qor15(8, 8, 8, 8, 8, 8, 8, 8, 8, 8, 8, 8, 8, 8, 8).toMutableList().also { it[14] = null },
            isPreop = true
        )
    }

    private suspend fun seedStaffMissingAndPlainMiss() {
        enroll(SID_STAFF, "88000008", dndEnabled = false)
        submitPreop(
            SID_STAFF,
            epoch(2026, 8, 31, 13, 20),
            qor15(8, 8, 7, 8, 8, 9, 8, 7, 8, 8, 8, 8, 8, 8, 8),
            pain = 2
        )
        onboardThenActivate(
            studyId = SID_STAFF,
            surgeryEndMs = epoch(2026, 9, 1, 13, 0),
            onboardAtMs = epoch(2026, 8, 31, 13, 28),
            level = 1,
            selfEfficacy = 3
        )
        submitHour(
            SID_STAFF, 4, assessment(SID_STAFF, 4).plannedTimeEpochMs + 3 * 60_000L,
            fillSec = 75, painRest = 4, painMove = 6, nausea = 1, vomitCount = 0,
            bowelPassed = false, dizzy = 0, sedate = 0, qor = null
        )
        submitHour(
            SID_STAFF, 8, assessment(SID_STAFF, 8).plannedTimeEpochMs + 5 * 60_000L,
            fillSec = 60, painRest = 3, painMove = 5, nausea = 1, vomitCount = 0,
            bowelPassed = false, dizzy = 0, sedate = 0, qor = null
        )
        repository.setMissingReason(
            assessment(SID_STAFF, 16).assessmentId,
            MissingReason.OTHER.code
        )
        repository.setMissingReason(
            assessment(SID_STAFF, 20).assessmentId,
            MissingReason.DISCHARGED.code
        )
        repository.updateStaffNote(SID_STAFF, "16h CT 검사실. 20h 병동 이동 후 미작성. 방해금지는 끔.")
        repository.clearActivePatientSession()
    }

    private suspend fun seedHighSymptomWithUnsubmittedDraft() {
        enroll(SID_DRAFT, "88000009", dndEnabled = false)
        submitPreop(
            SID_DRAFT,
            epoch(2026, 8, 31, 6, 55),
            qor15(6, 5, 6, 5, 6, 7, 7, 4, 6, 5, 5, 4, 5, 6, 5),
            pain = 4
        )
        onboardThenActivate(
            studyId = SID_DRAFT,
            surgeryEndMs = epoch(2026, 9, 1, 7, 30),
            onboardAtMs = epoch(2026, 8, 31, 7, 10),
            level = 2,
            selfEfficacy = 3
        )
        val fills = highSymptomHourFills()
        AppConstants.TARGET_HOURS.filter { it != 72 }.forEach { hour ->
            val askBowel = shouldAskBowel(SID_DRAFT, hour)
            val fill = fills.getValue(hour)
            submitHour(
                SID_DRAFT, hour, assessment(SID_DRAFT, hour).plannedTimeEpochMs + fill.delayMin * 60_000L,
                fillSec = fill.fillSec,
                painRest = fill.painRest,
                painMove = fill.painMove,
                nausea = fill.nausea,
                vomitCount = fill.vomit,
                bowelPassed = when {
                    !askBowel -> null
                    hour >= 48 -> true
                    else -> false
                },
                dizzy = fill.dizzy,
                sedate = fill.sedate,
                qor = fill.qor
            )
        }
        saveDraft(
            assessmentId = assessment(SID_DRAFT, 72).assessmentId,
            atMs = assessment(SID_DRAFT, 72).plannedTimeEpochMs + 8 * 60_000L,
            painRest = 4,
            painMove = 6,
            nausea = 3,
            vomitCount = 0,
            bowelPassed = false,
            bowelAnswered = true,
            dizzy = 2,
            sedate = 1,
            qor = qor15(5, 4, 5, 4, 5, 6, 6, 3, 5, 4, 4, 3, 4, 5, 4)
        )
        repository.updateStaffNote(SID_DRAFT, "고증상. 72h는 초안만 남고 제출 못 함.")
        repository.clearActivePatientSession()
    }

    private suspend fun seedOutpatientOnlyPlusAbandonedDraft() {
        startAndFinishOutpatient(
            registration = "88000010",
            age = 54,
            sex = "F",
            administeredOn = epoch(2026, 9, 11, 0, 0),
            openedAt = epoch(2026, 9, 11, 14, 2),
            submittedAt = epoch(2026, 9, 11, 14, 16),
            qor = qor15(9, 8, 8, 8, 9, 9, 10, 8, 9, 9, 8, 9, 8, 8, 8),
            satisfaction = 8,
            usability = usability(1, 5, 5, 4, 4, 5, 5, 5, 5, 5)
        )
        val draft = repository.startOutpatientVisit(
            registrationNumber = "88000010",
            ageYears = 54,
            sexCode = "F",
            administeredOnEpochMs = epoch(2026, 9, 11, 0, 0),
            nowMs = epoch(2026, 9, 11, 14, 40)
        ) as StartOutpatientVisitResult.Ok
        repository.saveOutpatientVisitDraft(
            visitId = draft.session.visitId,
            qor15Scores = qor15(6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6),
            painControlSatisfaction7 = null,
            nowMs = epoch(2026, 9, 11, 14, 45),
            usability = OutpatientUsabilityAnswers.EMPTY
        )
    }

    private suspend fun enroll(studyId: String, registration: String, dndEnabled: Boolean = true) {
        repository.enrollPatient(
            studyId = studyId,
            patientRegistrationNumber = registration,
            nowMs = epoch(2026, 8, 31, 8, 0),
            isDndEnabled = dndEnabled,
            dndStartMinuteOfDay = 23 * 60,
            dndEndMinuteOfDay = 7 * 60
        )
    }

    private suspend fun onboardThenActivate(
        studyId: String,
        surgeryEndMs: Long,
        onboardAtMs: Long,
        level: Int,
        selfEfficacy: Int,
        decisionMs: Long = surgeryEndMs + 15 * 60_000L
    ) {
        assertEquals(
            ActivationResult.Ok,
            repository.recordOnboarding(studyId, level, onboardAtMs)
        )
        repository.recordSelfEfficacy(studyId, selfEfficacy, onboardAtMs)
        assertEquals(
            ActivationResult.Ok,
            repository.activatePostoperative(studyId, surgeryEndMs, decisionMs)
        )
        repository.lockPatientSession(studyId, decisionMs)
    }

    private suspend fun submitPreop(
        studyId: String,
        atMs: Long,
        qor: List<Int?>,
        pain: Int,
        deviceUse: String = DeviceUseFrequency.Daily.code
    ) {
        val patient = repository.getPatient(studyId)!!
        val session = (repository.ensurePreopSurveySession(patient.patientRegistrationNumber, atMs)
            as EnsurePreopResult.Ok).session
        submitFinal(
            assessmentId = session.assessmentId,
            atMs = atMs,
            fillSec = 380,
            painRest = pain,
            painMove = pain + 1,
            nausea = 0,
            vomitCount = 0,
            bowelPassed = false,
            bowelAnswered = true,
            dizzy = 0,
            sedate = 0,
            qor = qor,
            deviceUseFrequency = deviceUse
        )
    }

    private suspend fun submitHour(
        studyId: String,
        hour: Int,
        atMs: Long,
        fillSec: Int,
        painRest: Int,
        painMove: Int,
        nausea: Int,
        vomitCount: Int,
        bowelPassed: Boolean?,
        dizzy: Int,
        sedate: Int,
        qor: List<Int?>?
    ) {
        val a = assessment(studyId, hour)
        val answered = bowelPassed != null
        submitFinal(
            assessmentId = a.assessmentId,
            atMs = atMs,
            fillSec = fillSec,
            painRest = painRest,
            painMove = painMove,
            nausea = nausea,
            vomitCount = vomitCount,
            bowelPassed = bowelPassed ?: false,
            bowelAnswered = if (bowelPassed == null) true else answered,
            dizzy = dizzy,
            sedate = sedate,
            qor = qor
        )
    }

    private suspend fun submitFinal(
        assessmentId: String,
        atMs: Long,
        fillSec: Int,
        painRest: Int,
        painMove: Int,
        nausea: Int,
        vomitCount: Int,
        bowelPassed: Boolean,
        bowelAnswered: Boolean,
        dizzy: Int,
        sedate: Int,
        qor: List<Int?>?,
        deviceUseFrequency: String? = null
    ) {
        val opened = atMs - fillSec * 1_000L
        val entity = promEntity(
            assessmentId = assessmentId,
            atMs = atMs,
            opened = opened,
            fillSec = fillSec,
            painRest = painRest,
            painMove = painMove,
            nausea = nausea,
            vomitCount = vomitCount,
            bowelPassed = bowelPassed,
            bowelAnswered = bowelAnswered,
            dizzy = dizzy,
            sedate = sedate,
            qor = qor,
            isDraft = false,
            deviceUseFrequency = deviceUseFrequency
        )
        db.promResponseDao().upsert(entity)
        val assessment = db.assessmentDao().getById(assessmentId)!!
        db.assessmentDao().update(
            assessment.copy(
                patientFinalized = true,
                status = AssessmentStatus.COMPLETED,
                actualTimeEpochMs = atMs,
                firstSubmittedAtEpochMs = atMs,
                firstResponseDatetimeEpochMs = opened + 18_000L,
                lateFlag = false
            )
        )
    }

    private suspend fun saveDraft(
        assessmentId: String,
        atMs: Long,
        painRest: Int,
        painMove: Int,
        nausea: Int,
        vomitCount: Int,
        bowelPassed: Boolean,
        bowelAnswered: Boolean,
        dizzy: Int,
        sedate: Int,
        qor: List<Int?>?,
        isPreop: Boolean = false
    ) {
        db.promResponseDao().upsert(
            promEntity(
                assessmentId = assessmentId,
                atMs = atMs,
                opened = atMs,
                fillSec = 0,
                painRest = painRest,
                painMove = painMove,
                nausea = nausea,
                vomitCount = vomitCount,
                bowelPassed = if (isPreop) false else bowelPassed,
                bowelAnswered = bowelAnswered,
                dizzy = dizzy,
                sedate = sedate,
                qor = qor,
                isDraft = true
            )
        )
    }

    private fun promEntity(
        assessmentId: String,
        atMs: Long,
        opened: Long,
        fillSec: Int,
        painRest: Int,
        painMove: Int,
        nausea: Int,
        vomitCount: Int,
        bowelPassed: Boolean,
        bowelAnswered: Boolean,
        dizzy: Int,
        sedate: Int,
        qor: List<Int?>?,
        isDraft: Boolean,
        deviceUseFrequency: String? = null
    ): PromResponseEntity {
        val scores = qor?.let { it + List(15 - it.size) { null } }
        return PromResponseEntity(
            assessmentId = assessmentId,
            painRestNrs = painRest,
            painMovementNrs = painMove,
            nauseaScore = nausea,
            vomitingCount = vomitCount.coerceIn(0, 3),
            vomitingAnswered = true,
            bowelGasPassed = bowelPassed,
            bowelGasAnswered = bowelAnswered,
            dizzinessScore = dizzy,
            sedationScore = sedate,
            satisfactionScore = 0,
            freeText = null,
            submittedAtEpochMs = if (isDraft) 0L else atMs,
            updatedAtEpochMs = atMs,
            qor15Breathing = scores?.getOrNull(0),
            qor15Eating = scores?.getOrNull(1),
            qor15Resting = scores?.getOrNull(2),
            qor15Sleeping = scores?.getOrNull(3),
            qor15Hygiene = scores?.getOrNull(4),
            qor15Communication = scores?.getOrNull(5),
            qor15Support = scores?.getOrNull(6),
            qor15Work = scores?.getOrNull(7),
            qor15EmotionControl = scores?.getOrNull(8),
            qor15Happiness = scores?.getOrNull(9),
            qor15ModeratePain = scores?.getOrNull(10),
            qor15SeverePain = scores?.getOrNull(11),
            qor15NauseaVomiting = scores?.getOrNull(12),
            qor15Anxiety = scores?.getOrNull(13),
            qor15Sadness = scores?.getOrNull(14),
            isDraft = isDraft,
            formOpenedAtEpochMs = opened,
            timeToCompleteSec = if (isDraft) null else FormTelemetry.timeToCompleteSec(opened, atMs),
            activeFillMs = if (isDraft) null else fillSec * 700L,
            deviceUseFrequency = deviceUseFrequency
        )
    }

    private suspend fun startAndFinishOutpatient(
        registration: String,
        studyId: String? = null,
        age: Int,
        sex: String,
        administeredOn: Long,
        openedAt: Long,
        submittedAt: Long,
        qor: List<Int?>,
        satisfaction: Int,
        usability: OutpatientUsabilityAnswers
    ) {
        val started = repository.startOutpatientVisit(
            registrationNumber = registration,
            ageYears = age,
            sexCode = sex,
            administeredOnEpochMs = administeredOn,
            nowMs = openedAt,
            studyId = studyId
        ) as StartOutpatientVisitResult.Ok
        assertTrue(
            repository.finalizeOutpatientVisit(
                visitId = started.session.visitId,
                qor15Scores = qor,
                painControlSatisfaction7 = satisfaction,
                nowMs = submittedAt,
                usability = usability,
                activeFillMs = (submittedAt - openedAt) * 7 / 10
            )
        )
    }

    private suspend fun assessment(studyId: String, hour: Int) =
        db.assessmentDao().getByStudyAndHour(studyId, hour)!!

    private suspend fun shouldAskBowel(studyId: String, hour: Int): Boolean =
        !db.promResponseDao().hasPriorBowelGasPassed(studyId, hour)

    private fun qor15(vararg items: Int): List<Int?> {
        require(items.size == 15) { "QoR-15K는 15문항" }
        return items.map { it.coerceIn(0, 10) }
    }

    private fun usability(burden: Int, vararg likert: Int): OutpatientUsabilityAnswers {
        require(likert.size == 9) { "사용성 Likert 9문항" }
        return OutpatientUsabilityAnswers(burden0to10 = burden, likert5 = likert.toList())
    }

    private data class HourFill(
        val delayMin: Int,
        val fillSec: Int,
        val painRest: Int,
        val painMove: Int,
        val nausea: Int,
        val vomit: Int,
        val dizzy: Int,
        val sedate: Int,
        val qor: List<Int?>? = null
    )

    private fun completeHourFills(): Map<Int, HourFill> = mapOf(
        4 to HourFill(12, 110, 6, 8, 3, 1, 2, 2),
        8 to HourFill(8, 85, 5, 7, 2, 0, 2, 1),
        12 to HourFill(15, 90, 4, 6, 2, 0, 1, 0),
        16 to HourFill(-20, 70, 3, 5, 1, 0, 1, 0),
        20 to HourFill(6, 75, 3, 5, 1, 0, 0, 0),
        24 to HourFill(10, 430, 2, 4, 0, 0, 0, 0, qor15(7, 6, 6, 5, 7, 8, 8, 5, 7, 6, 6, 7, 8, 7, 7)),
        32 to HourFill(9, 80, 2, 4, 0, 0, 0, 0),
        40 to HourFill(11, 75, 1, 3, 0, 0, 0, 0),
        48 to HourFill(14, 400, 1, 3, 0, 0, 0, 0, qor15(8, 7, 7, 7, 8, 8, 9, 6, 8, 7, 7, 8, 8, 8, 8)),
        56 to HourFill(8, 70, 1, 2, 0, 0, 0, 0),
        64 to HourFill(10, 72, 1, 2, 0, 0, 0, 0),
        72 to HourFill(16, 390, 1, 2, 0, 0, 0, 0, qor15(9, 8, 8, 8, 9, 9, 9, 7, 8, 8, 8, 9, 9, 8, 8))
    )

    private fun highSymptomHourFills(): Map<Int, HourFill> = mapOf(
        4 to HourFill(14, 130, 7, 9, 6, 3, 5, 3),
        8 to HourFill(11, 125, 7, 9, 6, 3, 5, 3),
        12 to HourFill(16, 118, 7, 8, 5, 3, 4, 3),
        16 to HourFill(9, 110, 6, 8, 5, 2, 4, 2),
        20 to HourFill(13, 105, 6, 8, 5, 2, 4, 2),
        24 to HourFill(18, 480, 6, 8, 4, 2, 4, 2, qor15(5, 3, 4, 2, 4, 6, 7, 2, 4, 3, 2, 1, 2, 3, 2)),
        32 to HourFill(12, 100, 5, 7, 4, 1, 3, 2),
        40 to HourFill(10, 98, 5, 7, 3, 1, 3, 1),
        48 to HourFill(15, 450, 5, 7, 3, 1, 3, 1, qor15(5, 4, 4, 3, 5, 6, 7, 3, 5, 4, 3, 2, 4, 4, 3)),
        56 to HourFill(8, 95, 4, 6, 2, 0, 2, 1),
        64 to HourFill(11, 92, 4, 6, 2, 0, 2, 1)
    )

    private fun qor(part1: Int, part2: Int): List<Int?> =
        List(10) { part1.coerceIn(0, 10) } + List(5) { part2.coerceIn(0, 10) }

    private fun epoch(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    private fun sampleExportDir(): File {
        val cwd = File(System.getProperty("user.dir")!!)
        val root = when {
            File(cwd, "docs").isDirectory && File(cwd, "app").isDirectory -> cwd
            File(cwd.parentFile, "docs").isDirectory -> cwd.parentFile
            else -> cwd
        }
        return File(root, "docs/sample_clinical_export").apply { mkdirs() }
    }

    private fun writeUtf8(file: File, text: String) {
        file.writeText(text, Charsets.UTF_8)
        check(file.readText(Charsets.UTF_8) == text) { "failed to write ${file.name}" }
    }

    companion object {
        private val SID_COMPLETE = StudyIds.format("Welpass", 801)
        private val SID_REFUSED = StudyIds.format("Maxigesic", 801)
        private val SID_DND = StudyIds.format("Welpass", 802)
        private val SID_DISCHARGE = StudyIds.format("Maxigesic", 802)
        private val SID_EXIT_REFUSED = StudyIds.format("Welpass", 803)
        private val SID_WAITING = StudyIds.format("Maxigesic", 803)
        private val SID_ORPHAN = StudyIds.format("Welpass", 804)
        private val SID_STAFF = StudyIds.format("Maxigesic", 804)
        private val SID_DRAFT = StudyIds.format("Welpass", 805)

        private val SCENARIOS_TXT = """
            SNUBH ePROM 샘플 보내기 (10명) — 병동 태블릿 DB에 넣지 않은 in-memory 시드.
            경로: 등록 → 수술전 제출 → 온보딩 0–4 + 자기효능 → (해당 시) 수술종료·활성화 → 시점 설문.
            기기 이름 샘플패드. 수술 종료는 2026-09-01 전후. 보내기 시각 2026-09-11 15:00.

            88000001  Welpass-801   표준 설명만으로 사용(온보딩 0). 전 시점 제출. 통증은 6→1로 감소. 24h 가스 통과. 4h는 알람 후, 16h는 알람 전 제출. 환자경험 기록. 9/10 외래 QoR.
            88000002  Maxigesic-801 추가 구두 설명 1회(온보딩 1). 4h 제출 후 8h 「이번만 거부」, 12–24h 재개. 32h 이후는 창 지나 missed.
            88000003  Welpass-802   야간 수술 22:00. 온보딩 2. DND 23–07. 4h·8h missed(이유 없음, 4h DND 억제 로그). 12h·24h만 제출.
            88000004  Maxigesic-802 당일 퇴원. 4h·8h 제출 후 18:00 연구 중단(퇴원). 퇴원 시각·종료 사용성 설문·follow_up JSON.
            88000005  Welpass-803   온보딩 3(조작 도움). 4h 고증상 제출 후 환자 요청 중단. 종료설문 거부.
            88000006  Maxigesic-803 수술전+온보딩까지 마침. 수술 종료·활성화 없음(수술실 대기). 술후 행 없음.
            88000007  Welpass-804   등록 후 수술전 초안만. 온보딩 없음. 초안 PROM은 보내기에 없음.
            88000008  Maxigesic-804 방해금지 끔. 4h·8h 제출, 12h 이유 없는 미제출, 16h 연구진 other(CT), 20h 연구진 discharged.
            88000009  Welpass-805   고증상(구토 3, 가스 48h). 64h까지 제출, 72h는 초안만 → PROM 제외.
            88000010  (외래만)      외래 QoR+만족도 8+사용성. 같은 번호 두 번째 방문 초안은 안 보냄.

            CSV는 patients / assessments / outpatient_visits. LLM 원본은 JSON(알람·DND·추적 종료 배열).
            status: completed=제출, missed=미제출(거부·창 지남·연구 중단 후 남은 시점), pending=아직 등록 중이고 창 전.
            컬럼: ANALYST_README.md, data_dictionary.csv, docs/export_spec.md.
        """.trimIndent()
    }
}
