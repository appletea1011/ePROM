package com.example.postopeprom.domain

import com.example.postopeprom.data.export.CsvExporter
import com.example.postopeprom.data.export.JsonExporter
import com.example.postopeprom.data.local.entity.OutpatientQorVisitEntity
import com.example.postopeprom.ui.layout.OutpatientStartGuard
import com.example.postopeprom.ui.layout.PromFormLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/**
 * 외래 QoR-15K · 7점 만족도 경로에서 병동 태블릿처럼
 * 연속 탭·미완성 제출·내보내기 왜곡이 나지 않는지 봅니다.
 */
class OutpatientWorkflowStressTest {

    private val seoul = ZoneId.of("Asia/Seoul")

    @Test
    fun satisfaction_labels_are_seven_distinct_anchors() {
        assertEquals(7, PainControlSatisfaction.labelsKo.size)
        assertEquals(PainControlSatisfaction.labelsKo.size, PainControlSatisfaction.labelsKo.toSet().size)
        (1..7).forEach { score ->
            assertTrue(PainControlSatisfaction.isValid(score))
            assertEquals(PainControlSatisfaction.labelsKo[score - 1], PainControlSatisfaction.labelKo(score))
        }
        listOf(null, 0, 8, -1).forEach { score ->
            assertFalse(PainControlSatisfaction.isValid(score))
        }
        assertEquals("다소 불만족", PainControlSatisfaction.labelKo(3))
        assertEquals("다소 만족", PainControlSatisfaction.labelKo(5))
    }

    @Test
    fun next_is_blocked_only_by_the_current_qor_page() {
        val scores = MutableList<Int?>(15) { null }
        scores[0] = 8
        scores[1] = 8
        scores[2] = 8
        val afterPage0 = OutpatientFormIncomplete.all(scores, null)
        assertTrue(OutpatientFormIncomplete.onPage(0, afterPage0).isEmpty())
        assertEquals(PatientSurveyPaging.QOR_PER_PAGE, OutpatientFormIncomplete.onPage(1, afterPage0).size)

        scores[3] = 7
        scores[4] = 7
        scores[5] = 7
        val afterPage1 = OutpatientFormIncomplete.all(scores, null)
        assertTrue(OutpatientFormIncomplete.onPage(1, afterPage1).isEmpty())
        assertEquals(PatientSurveyPaging.QOR_PER_PAGE, OutpatientFormIncomplete.onPage(2, afterPage1).size)

        (0 until 15).forEach { scores[it] = 6 }
        val qorDone = OutpatientFormIncomplete.all(scores, null)
        (0 until OutpatientFormIncomplete.QOR_PAGES).forEach { page ->
            assertTrue(OutpatientFormIncomplete.onPage(page, qorDone).isEmpty())
        }
        assertEquals(1, OutpatientFormIncomplete.onPage(OutpatientFormIncomplete.PAGE_SATISFACTION, qorDone).size)
        assertEquals(1, OutpatientFormIncomplete.onPage(OutpatientFormIncomplete.PAGE_BURDEN, qorDone).size)
        assertEquals(
            OutpatientUsability.LIKERT_PER_PAGE,
            OutpatientFormIncomplete.onPage(OutpatientFormIncomplete.PAGE_LIKERT_FIRST, qorDone).size
        )
        assertEquals(
            OutpatientUsability.LIKERT_PER_PAGE,
            OutpatientFormIncomplete.onPage(OutpatientFormIncomplete.TOTAL_PAGES - 1, qorDone).size
        )
        assertEquals(15, OutpatientFormIncomplete.answeredCount(scores, null))
        assertEquals(16, OutpatientFormIncomplete.answeredCount(scores, 4))
    }

    @Test
    fun incomplete_matrix_never_allows_submit_with_a_hole() {
        val full = List(15) { 9 as Int? }
        val completeUsability = OutpatientUsabilityAnswers.complete()
        assertTrue(OutpatientFormIncomplete.all(full, 4, completeUsability).isEmpty())
        repeat(15) { hole ->
            val scores = full.toMutableList()
            scores[hole] = null
            val missing = OutpatientFormIncomplete.all(scores, 4, completeUsability)
            assertEquals(1, missing.size)
            assertEquals(PatientSurveyPaging.qorPageIndex(hole), missing.single().page)
        }
        listOf(null, 0, 8).forEach { sat ->
            val missing = OutpatientFormIncomplete.all(full, sat, completeUsability)
            assertEquals(1, missing.size)
            assertEquals(OutpatientFormIncomplete.ID_PAIN_SATISFACTION, missing.single().id)
        }
        assertEquals(
            1,
            OutpatientFormIncomplete.all(full, 4, completeUsability.copy(burden0to10 = null)).size
        )
        repeat(9) { hole ->
            val likert = completeUsability.paddedLikert().toMutableList()
            likert[hole] = null
            val missing = OutpatientFormIncomplete.all(
                full,
                4,
                completeUsability.copy(likert5 = likert)
            )
            assertEquals(1, missing.size)
            assertEquals(OutpatientUsability.likertId(hole), missing.single().id)
            assertEquals(OutpatientFormIncomplete.likertPage(hole), missing.single().page)
        }
    }

    @Test
    fun qor_total_does_not_double_reverse_part2() {
        assertEquals(150, Qor15Scoring.total(List(15) { 10 }))
        assertEquals(0, Qor15Scoring.total(List(15) { 0 }))
        val mixed = List(15) { index -> if (index < 10) 10 else 0 }
        assertEquals(100, Qor15Scoring.total(mixed))
        assertNull(Qor15Scoring.total(List(14) { 10 }))
    }

    @Test
    fun double_tap_start_guard_lets_the_first_tap_through_only() {
        var preparing = false
        var visitId: String? = null
        var submitted = false
        var current = ""
        var started = 0
        repeat(20) {
            val ignore = OutpatientStartGuard.shouldIgnoreStart(
                requestedRegistration = "12345678",
                preparing = preparing,
                prepareJobActive = false,
                visitId = visitId,
                submitted = submitted,
                currentRegistration = current
            )
            if (!ignore) {
                preparing = true
                started += 1
                visitId = "visit-1"
                current = "12345678"
                preparing = false
            }
        }
        assertEquals(1, started)
        assertTrue(
            OutpatientStartGuard.shouldIgnoreStart(
                requestedRegistration = "12345678",
                preparing = false,
                prepareJobActive = false,
                visitId = visitId,
                submitted = false,
                currentRegistration = current
            )
        )
        submitted = true
        assertFalse(
            OutpatientStartGuard.shouldIgnoreStart(
                requestedRegistration = "12345678",
                preparing = false,
                prepareJobActive = false,
                visitId = visitId,
                submitted = true,
                currentRegistration = current
            )
        )
    }

    @Test
    fun nested_scroll_lock_matches_outpatient_survey_step() {
        assertTrue(PromFormLayout.lockOuterScroll(hostIsSurveyStep = true, fillingSurvey = true))
        assertFalse(PromFormLayout.lockOuterScroll(hostIsSurveyStep = true, fillingSurvey = false))
        assertFalse(PromFormLayout.lockOuterScroll(hostIsSurveyStep = false, fillingSurvey = true))
    }

    @Test
    fun export_keeps_twenty_four_clinic_visits_and_skips_nothing_in_header() {
        val visits = (1..24).map { index ->
            sampleVisit(
                visitId = "v$index",
                registration = "%08d".format(20000000 + index),
                age = 20 + (index % 80),
                sex = if (index % 2 == 0) "M" else "F",
                administeredOnEpochMs = 1_704_067_200_000L + index * 86_400_000L,
                satisfaction = (index % 7) + 1
            )
        }
        val csv = CsvExporter(seoul).export(
            rows = emptyList(),
            outpatientVisits = visits,
            deviceLabel = "외래패드",
            appVersion = "1.39"
        )
        val header = csv.lineSequence().first().removePrefix("\uFEFF").split(',')
        assertTrue(header.contains("age_years"))
        assertTrue(header.contains("pain_control_satisfaction_7"))
        assertTrue(header.contains("usability_global_burden_0_10"))
        assertTrue(header.contains("usability_future_use_5"))
        val body = csv.lineSequence().drop(1).filter { it.isNotBlank() }.toList()
        assertEquals(24, body.size)
        visits.forEach { visit ->
            assertTrue(csv.contains(visit.patientRegistrationNumber))
        }
        val firstLine = body.first().split(',')
        assertEquals(header.size, firstLine.size)
        assertEquals("outpatient", firstLine[header.indexOf("record_kind")])
        assertEquals("", firstLine[header.indexOf("study_id")])
        assertFalse(header.contains("qor15_part2_stored_as"))

        val json = JsonExporter(
            zoneId = seoul,
            appVersion = "1.39",
            exportedAtEpochMs = 1_704_067_200_000L
        ).export(emptyList(), visits, "외래패드")
        assertTrue(json.contains("\"outpatient_visits\""))
        assertEquals(24, "\"visit_id\"".toRegex().findAll(json).count())
        assertTrue(json.contains("\"pain_control_satisfaction_7\""))
        assertTrue(json.contains("\"global_burden_0_10\""))
        assertTrue(json.contains("\"future_use_5\""))
    }

    @Test
    fun age_and_registration_rules_hold_under_repeated_parse() {
        repeat(50) { index ->
            val raw = (index - 5).toString()
            val parsed = OutpatientVisitRules.parseAgeYears(raw)
            if (index - 5 in 1..120) {
                assertEquals(index - 5, parsed)
            } else {
                assertEquals(null, parsed)
            }
        }
        assertEquals("31589189", OutpatientVisitRules.normalizeRegistration("  31589189  "))
        assertEquals(null, OutpatientVisitRules.normalizeRegistration("   "))
    }

    private fun sampleVisit(
        visitId: String,
        registration: String,
        age: Int,
        sex: String,
        administeredOnEpochMs: Long,
        satisfaction: Int
    ): OutpatientQorVisitEntity = OutpatientQorVisitEntity(
        visitId = visitId,
        patientRegistrationNumber = registration,
        ageYears = age,
        sexCode = sex,
        administeredOnEpochMs = administeredOnEpochMs,
        createdAtEpochMs = administeredOnEpochMs,
        qor15Breathing = 10,
        qor15Eating = 10,
        qor15Resting = 10,
        qor15Sleeping = 10,
        qor15Hygiene = 10,
        qor15Communication = 10,
        qor15Support = 10,
        qor15Work = 10,
        qor15EmotionControl = 10,
        qor15Happiness = 10,
        qor15ModeratePain = 10,
        qor15SeverePain = 10,
        qor15NauseaVomiting = 10,
        qor15Anxiety = 10,
        qor15Sadness = 10,
        painControlSatisfaction7 = satisfaction,
        isDraft = false,
        submittedAtEpochMs = administeredOnEpochMs + 2_000L,
        formOpenedAtEpochMs = administeredOnEpochMs,
        timeToCompleteSec = 90
    ).withUsability(OutpatientUsabilityAnswers.complete())
}
