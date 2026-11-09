package com.example.postopeprom.data.export

import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.NotificationPolicyHistoryEntity
import com.example.postopeprom.data.local.entity.OutpatientQorVisitEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.data.model.AssessmentStatus
import com.example.postopeprom.domain.DndChangeEpisodes
import com.example.postopeprom.domain.MissingReason
import com.example.postopeprom.domain.OutpatientUsabilityAnswers
import com.example.postopeprom.domain.Qor15Scoring
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 실제 일정대로 만든 3명 예시. 병동 DB에는 넣지 않습니다.
 * 중단이 없으면 술후 12시점이 모두 있고, 외래는 수술전을 마친 사람이 한 번만 입력합니다.
 */
class ThreeCaseExportExampleTest {
    private val seoul = ZoneId.of("Asia/Seoul")
    private val surgery = at(2026, 9, 1, 9, 0)

    @Test
    fun writes_three_full_courses() {
        val full = patient(
            studyId = "Welpass-901",
            registration = "90000001",
            group = "Welpass",
            staffNote = "12시점까지 제출. 9/10 외래에서 QoR 한 번.",
            comment = null,
            onboarding = 0,
            efficacy = 5,
            withdrawn = false
        )
        val discharged = patient(
            studyId = "Maxigesic-901",
            registration = "90000002",
            group = "Maxigesic",
            staffNote = "4h 창이 방해금지와 겹침. 당일 18시 퇴원으로 중단.",
            comment = "야간 알람이 거슬렸다고 함.",
            onboarding = 2,
            efficacy = 3,
            withdrawn = true
        )
        val refusedOnce = patient(
            studyId = "Welpass-902",
            registration = "90000003",
            group = "Welpass",
            staffNote = "16h만 이번 설문 거부. 연구는 72h까지 진행.",
            comment = null,
            onboarding = 1,
            efficacy = 4,
            withdrawn = false
        )

        val rows = course(full, Slot.DONE, emptySet(), 0) +
            course(discharged, Slot.DONE, emptySet(), 2).map { row ->
                val afterDischarge = row.assessment.plannedTimeEpochMs > at(2026, 9, 1, 18, 0)
                val windowAlreadyClosed = row.assessment.targetHour == 4
                if ((!windowAlreadyClosed && !afterDischarge) || row.assessment.targetHour == 0) {
                    row
                } else if (windowAlreadyClosed) {
                    row.copy(
                        assessment = row.assessment.copy(
                            patientFinalized = false,
                            status = AssessmentStatus.MISSED,
                            missingReason = null,
                            firstSubmittedAtEpochMs = null,
                            questionnaireOpenDatetimeEpochMs = null,
                            firstResponseDatetimeEpochMs = null
                        ),
                        response = null,
                        editableWindowClosed = false,
                        alarmShownCount = 0,
                        alarmSuppressedDndCount = 2,
                        dndUnalertedOpportunity = true,
                        selectedAlarmEpochMs = null,
                        activeFillSec = null,
                        qor15Total = null,
                        missingReason = null,
                        status = ExportStatus.MISSED
                    )
                } else {
                    row.copy(
                        assessment = row.assessment.copy(
                            patientFinalized = false,
                            status = AssessmentStatus.MISSED,
                            missingReason = MissingReason.DISCHARGED.code,
                            firstSubmittedAtEpochMs = null,
                            questionnaireOpenDatetimeEpochMs = null,
                            firstResponseDatetimeEpochMs = null
                        ),
                        response = null,
                        editableWindowClosed = false,
                        alarmShownCount = 0,
                        alarmSuppressedDndCount = if (row.assessment.targetHour == 4) 2 else 0,
                        dndUnalertedOpportunity = row.assessment.targetHour == 4,
                        selectedAlarmEpochMs = null,
                        activeFillSec = null,
                        qor15Total = null,
                        missingReason = MissingReason.DISCHARGED.code,
                        status = ExportStatus.MISSED
                    )
                }
            } +
            course(refusedOnce, Slot.DONE, emptySet(), 0).map { row ->
                if (row.assessment.targetHour == 16) refused(row) else row
            }

        val visit = outpatient()
        val csv = CsvExporter(seoul).exportBundle(rows, listOf(visit))
        val json = JsonExporter(seoul, appVersion = "1.83", exportedAtEpochMs = at(2026, 9, 10, 18, 0)).export(
            rows = rows,
            outpatientVisits = listOf(visit),
            deviceLabel = "예시패드",
            side = AnalysisSideDatasets(dndHistory = dndHistory())
        )
        val linkage = PatientListExporter(seoul).export(
            patients = listOf(full, discharged, refusedOnce),
            rows = rows,
            outpatientVisits = listOf(visit),
            deviceLabel = "예시패드",
            exportedAt = "2026-09-10T18:00:00"
        )

        // export_version 19 모양: 목록(제한) + 분석 폴더(병동 환자별·외래 방문별 파일 + JSON).
        val dir = File(repoRoot(), "docs/sample_three_cases")
        dir.mkdirs()
        File(dir, "ePROM_목록_예시패드.csv").writeText(linkage, Charsets.UTF_8)
        val tag = ExportNames.deviceTag("예시패드")
        val perPatient = CsvExporter(seoul).exportWardPatientFiles(rows, tag) +
            CsvExporter(seoul).exportOutpatientVisitFiles(listOf(visit), tag)
        perPatient.forEach { (path, body) ->
            File(dir, path).apply { parentFile?.mkdirs() }.writeText(body, Charsets.UTF_8)
        }
        File(dir, "analysis.json").writeText(json, Charsets.UTF_8)
        File(dir, "scenarios.txt").writeText(SCENARIOS, Charsets.UTF_8)
        assertEquals(
            setOf(
                "병동/Maxigesic-901_예시패드.csv",
                "병동/Welpass-901_예시패드.csv",
                "병동/Welpass-902_예시패드.csv",
                "외래/Welpass-901_20260910_예시패드.csv"
            ),
            perPatient.keys
        )

        assertEquals(3 * (1 + AppConstants.TARGET_HOURS.size), rows.size)
        assertEquals(1, csv.outpatientVisits.trim().lineSequence().drop(1).count())
        assertFalse(csv.outpatientVisits.contains("opv-901b"))
        assertTrue(csv.patients.contains("Welpass-901"))
        assertFalse(csv.patients.contains("90000001"))
        assertTrue(linkage.contains("opv-901"))
        assertTrue(linkage.contains("90000001"))
        assertFalse(perPatient.values.any { it.contains("90000001") })
        assertFalse(linkage.contains("opv-901b"))
        assertEquals(2, DndChangeEpisodes.count(DndChangeEpisodes.Snapshot(true, 1380, 420), dndEvents()))
        val maxi = csv.assessments.lineSequence().filter { it.startsWith("Maxigesic-901,") }.toList()
        assertTrue(maxi.any { it.contains(",8h,completed,") })
        assertTrue(maxi.any { it.contains(",4h,missed,") })
        assertFalse(csv.assessments.lineSequence().any { it.startsWith("Maxigesic-901,4h,") && it.contains(",discharged,") })
        assertTrue(maxi.any { it.contains(",72h,missed,discharged,") })
        assertTrue(csv.assessments.contains("Welpass-902,16h,missed,refused,"))
        assertTrue(csv.assessments.contains("Welpass-902,72h,completed,"))
        assertTrue(csv.assessments.contains("Welpass-901,72h,completed,"))
    }

    private enum class Slot { DONE }

    private fun course(
        patient: PatientEntity,
        defaultSlot: Slot,
        unsubmittedHours: Set<Int>,
        dndChangeCount: Int
    ): List<ExportRow> {
        val preop = slotRow(patient, 0, done = true, dndChangeCount = dndChangeCount, fullWindowDnd = false)
        val postop = AppConstants.TARGET_HOURS.map { hour ->
            val submitted = hour !in unsubmittedHours && defaultSlot == Slot.DONE
            slotRow(
                patient = patient,
                hour = hour,
                done = submitted && !patient.isWithdrawn || (submitted && hour == 8 && patient.isWithdrawn),
                dndChangeCount = dndChangeCount,
                fullWindowDnd = false
            )
        }
        return listOf(preop) + postop
    }

    private fun slotRow(
        patient: PatientEntity,
        hour: Int,
        done: Boolean,
        dndChangeCount: Int,
        fullWindowDnd: Boolean
    ): ExportRow {
        val planned = if (hour == 0) at(2026, 8, 31, 16, 0) else surgery + hour * 3_600_000L
        val opened = planned + 8 * 60_000L
        val submitted = planned + 15 * 60_000L
        val id = if (hour == 0) "${patient.studyId}-preop" else "${patient.studyId}-${hour}h"
        val qor = done && AppConstants.includesQor15(hour)
        val response = if (done) prom(id, submitted, pain = 3, qor = qor) else null
        return ExportRow(
            patient = patient,
            assessment = AssessmentEntity(
                assessmentId = id,
                studyId = patient.studyId,
                targetHour = hour,
                plannedTimeEpochMs = planned,
                status = if (done) AssessmentStatus.COMPLETED else AssessmentStatus.PENDING,
                patientFinalized = done,
                firstSubmittedAtEpochMs = if (done) submitted else null,
                questionnaireOpenDatetimeEpochMs = if (done) opened else null,
                firstResponseDatetimeEpochMs = if (done) opened + 20_000L else null
            ),
            response = response,
            editableWindowClosed = done,
            selectedAlarmEpochMs = if (done && hour != 0) planned else null,
            alarmShownCount = if (done && hour != 0) 1 else 0,
            alarmSuppressedDndCount = 0,
            dndUnalertedOpportunity = if (hour == 0) null else fullWindowDnd,
            dndChangeCount = dndChangeCount,
            activeFillSec = if (done) 120 else null,
            qor15Total = response?.let { Qor15Scoring.total(it) },
            surgeryEndEpochMs = patient.surgeryEndTimeEpochMs
        )
    }

    private fun refused(row: ExportRow): ExportRow = row.copy(
        assessment = row.assessment.copy(
            patientFinalized = false,
            status = AssessmentStatus.MISSED,
            missingReason = MissingReason.REFUSED.code,
            firstSubmittedAtEpochMs = null,
            questionnaireOpenDatetimeEpochMs = null,
            firstResponseDatetimeEpochMs = null
        ),
        response = null,
        editableWindowClosed = false,
        selectedAlarmEpochMs = null,
        alarmShownCount = 1,
        alarmSuppressedDndCount = 0,
        dndUnalertedOpportunity = false,
        activeFillSec = null,
        qor15Total = null,
        missingReason = MissingReason.REFUSED.code,
        status = ExportStatus.MISSED
    )

    private fun patient(
        studyId: String,
        registration: String,
        group: String,
        staffNote: String,
        comment: String?,
        onboarding: Int,
        efficacy: Int,
        withdrawn: Boolean
    ): PatientEntity = PatientEntity(
        studyId = studyId,
        patientRegistrationNumber = registration,
        surgeryEndTimeEpochMs = surgery,
        groupName = group,
        createdAtEpochMs = at(2026, 8, 31, 15, 0),
        t0ActivationStatus = "activated",
        t0ActivationDatetimeEpochMs = at(2026, 9, 1, 9, 10),
        onboardingAssistanceLevel = onboarding,
        digitalSelfEfficacy1to5 = efficacy,
        dndInitialEnabled = true,
        dndInitialStartMinuteOfDay = 1380,
        dndInitialEndMinuteOfDay = 420,
        staffNote = staffNote,
        patientExperienceComment = comment,
        isWithdrawn = withdrawn,
        withdrawalReasonCode = if (withdrawn) "discharge" else null,
        withdrawnAtEpochMs = if (withdrawn) at(2026, 9, 1, 18, 0) else 0L,
        dischargeDatetimeEpochMs = if (withdrawn) at(2026, 9, 1, 18, 0) else null,
        exitSurveyRefused = withdrawn
    )

    private fun prom(id: String, submitted: Long, pain: Int, qor: Boolean): PromResponseEntity {
        val q = if (qor) 8 else null
        return PromResponseEntity(
            assessmentId = id,
            painRestNrs = pain,
            painMovementNrs = pain + 1,
            nauseaScore = 1,
            vomitingCount = 0,
            vomitingAnswered = true,
            bowelGasPassed = false,
            bowelGasAnswered = true,
            dizzinessScore = 0,
            sedationScore = 0,
            freeText = null,
            submittedAtEpochMs = submitted,
            qor15Breathing = q,
            qor15Eating = q,
            qor15Resting = q,
            qor15Sleeping = q,
            qor15Hygiene = q,
            qor15Communication = q,
            qor15Support = q,
            qor15Work = q,
            qor15EmotionControl = q,
            qor15Happiness = q,
            qor15ModeratePain = q,
            qor15SeverePain = q,
            qor15NauseaVomiting = q,
            qor15Anxiety = q,
            qor15Sadness = q
        )
    }

    private fun outpatient(): OutpatientQorVisitEntity = OutpatientQorVisitEntity(
        visitId = "opv-901",
        studyId = "Welpass-901",
        patientRegistrationNumber = "90000001",
        ageYears = 58,
        sexCode = "F",
        administeredOnEpochMs = at(2026, 9, 10, 14, 0),
        createdAtEpochMs = at(2026, 9, 10, 14, 0),
        qor15Breathing = 9,
        qor15Eating = 9,
        qor15Resting = 9,
        qor15Sleeping = 9,
        qor15Hygiene = 9,
        qor15Communication = 9,
        qor15Support = 9,
        qor15Work = 9,
        qor15EmotionControl = 9,
        qor15Happiness = 9,
        qor15ModeratePain = 9,
        qor15SeverePain = 9,
        qor15NauseaVomiting = 9,
        qor15Anxiety = 9,
        qor15Sadness = 9,
        painControlSatisfaction7 = 8,
        isDraft = false,
        submittedAtEpochMs = at(2026, 9, 10, 14, 12),
        formOpenedAtEpochMs = at(2026, 9, 10, 14, 2),
        activeFillMs = 240_000L
    ).withUsability(OutpatientUsabilityAnswers.complete(burden = 2, likert = 4))

    private fun dndHistory(): List<NotificationPolicyHistoryEntity> {
        val initial = history("dnd-initial", at(2026, 9, 1, 9, 10), 1380, "initial", null)
        return listOf(initial) + listOf(
            history("dnd-1", at(2026, 9, 1, 11, 0), 1320, "change", true),
            history("dnd-2", at(2026, 9, 1, 11, 20), 1260, "change", true),
            history("dnd-3", at(2026, 9, 1, 12, 20), 1140, "change", true)
        )
    }

    private fun history(
        id: String,
        time: Long,
        start: Int,
        kind: String,
        prevEnabled: Boolean?
    ) = NotificationPolicyHistoryEntity(
        historyId = id,
        changedAtEpochMs = time,
        changedBy = if (kind == "initial") "enrollment" else "staff",
        prevDndStartMinuteOfDay = if (kind == "initial") null else 1380,
        prevDndEndMinuteOfDay = if (kind == "initial") null else 420,
        newDndStartMinuteOfDay = start,
        newDndEndMinuteOfDay = 420,
        reason = kind,
        studyId = "Maxigesic-901",
        prevDndEnabled = prevEnabled,
        newDndEnabled = true,
        eventKind = kind
    )

    private fun dndEvents() = dndHistory().map {
        DndChangeEpisodes.Event(
            atEpochMs = it.changedAtEpochMs,
            enabled = it.newDndEnabled,
            startMinuteOfDay = it.newDndStartMinuteOfDay,
            endMinuteOfDay = it.newDndEndMinuteOfDay,
            initial = it.eventKind == "initial"
        )
    }

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, seoul).toInstant().toEpochMilli()

    private fun repoRoot(): File {
        val cwd = File(System.getProperty("user.dir")!!)
        return when {
            File(cwd, "docs").isDirectory && File(cwd, "app").isDirectory -> cwd
            File(cwd.parentFile, "docs").isDirectory -> cwd.parentFile
            else -> cwd
        }
    }

    private companion object {
        val SCENARIOS = """
            합성 예시. 병동 DB에 없는 번호. 앱 1.85 / export_version 18.
            보내기 시각은 2026-09-10 18:00. 수술 종료는 2026-09-01 09:00이라 72h(9/4 09:00)가 지난 뒤입니다.
            분석 파일에는 등록번호가 없고, 연결파일에만 있습니다.

            status는 환자 전체가 아니라 시점 한 칸의 상태입니다.
            - completed: 그 시점을 제출함. 나중에 연구가 중단돼도 이미 낸 칸은 completed로 남음.
            - missed: 제출하지 않음. 창이 지남, 이번 설문만 거부, 연구 중단 후 남은 시점을 모두 포함.
            - 연구 중단 여부는 status가 아니라 환자 행의 is_withdrawn / withdrawal_reason.
            - pending / active: 아직 창 전 / 지금 창 안. 이 예시는 72h가 지난 뒤라 없음.

            1. Welpass-901 (연결파일 등록번호 90000001)
               중단 없음. 수술전 + 술후 12시점 모두 제출.
               같은 사람이 9/10 외래에서 QoR를 한 번만 입력(opv-901). 두 번째 외래 방문은 없음.

            2. Maxigesic-901 (90000002)
               방해금지를 11:00, 11:20, 12:20에 변경. dnd_change_count=2.
               8h(17:00)는 퇴원 전에 제출해서 completed.
               4h는 18:00 퇴원 전에 입력 창이 이미 닫혔다. status=missed 로 남고 missing_reason 은 비운다.
               DND는 missing_reason 이 아니라 full_window_dnd_no_alert=1 이다. quiet_hours 는 넣지 않는다.
               12h–72h는 퇴원 시각에 창이 아직 안 끝나 제출하지 못했다. status=missed, missing_reason=discharged.
               연구 중단 자체는 환자 행의 is_withdrawn / withdrawal_reason=discharge 에 있다.

            3. Welpass-902 (90000003)
               중단 보고 없음. 그래서 72h 행까지 있음.
               16h만 「이번 설문만 거부」라 status=missed, missing_reason=refused.
               나머지 시점은 completed.
        """.trimIndent() + "\n"
    }
}
