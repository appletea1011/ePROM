package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 외래 방문 정보의 병동 Study ID(2026-11-09): 저장값, 고르지 않음, 이 태블릿 병동 기록과의 대조. */
class OutpatientStudyIdRulesTest {
    private val ward = listOf(
        WardIdentity("Welpass-101", "99999999"),
        WardIdentity("Maxigesic-102", "99999998")
    )

    @Test fun resolve_formats_choice_and_maps_no_study_id_to_null() {
        assertEquals("Welpass-007", OutpatientStudyIdRules.resolve("Welpass", 7))
        assertEquals("해당없음-003", OutpatientStudyIdRules.resolve(StudyIds.NONE_STUDY, 3))
        assertNull(OutpatientStudyIdRules.resolve(StudyIds.NO_STUDY_ID, 7))
        assertNull(OutpatientStudyIdRules.resolve("", 7))
    }

    @Test fun choosing_nothing_is_a_problem_but_no_study_id_is_a_choice() {
        assertNotNull(OutpatientStudyIdRules.choiceProblem(""))
        assertNull(OutpatientStudyIdRules.choiceProblem(StudyIds.NO_STUDY_ID))
        assertNull(OutpatientStudyIdRules.choiceProblem("Welpass"))
    }

    @Test fun matching_ward_record_or_unknown_patient_passes() {
        assertNull(OutpatientStudyIdRules.mismatchWarning("99999999", "Welpass-101", ward))
        assertNull(OutpatientStudyIdRules.mismatchWarning("12345678", "Welpass-555", ward))
        assertNull(OutpatientStudyIdRules.mismatchWarning("12345678", null, ward))
    }

    @Test fun study_id_of_another_registration_warns() {
        val warning = OutpatientStudyIdRules.mismatchWarning("12345678", "Welpass-101", ward)
        assertNotNull(warning)
        assertTrue(warning!!.contains("Welpass-101"))
    }

    @Test fun registration_known_under_another_study_id_warns_even_without_id() {
        val wrongId = OutpatientStudyIdRules.mismatchWarning("99999999", "Welpass-105", ward)
        assertTrue(wrongId!!.contains("Welpass-101"))
        val noId = OutpatientStudyIdRules.mismatchWarning("99999999", null, ward)
        assertTrue(noId!!.contains("Welpass-101"))
    }

    @Test fun suggestion_uses_newest_ward_record_for_the_registration() {
        val newestFirst = listOf(WardIdentity("Welpass-120", "99999999")) + ward
        assertEquals("Welpass-120", OutpatientStudyIdRules.suggestedStudyId(" 99999999 ", newestFirst))
        assertNull(OutpatientStudyIdRules.suggestedStudyId("", newestFirst))
        assertNull(OutpatientStudyIdRules.suggestedStudyId("11111111", newestFirst))
    }
}
